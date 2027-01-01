package com.example.feature.session

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.NepalTime
import com.example.core.datastore.AccentPreset
import com.example.core.datastore.ThemeMode
import com.example.core.datastore.UserPreferencesDataStore
import com.example.core.datastore.UserSettings
import com.example.core.network.ConnectivityMonitor
import com.example.core.network.SyncWorker
import com.example.data.di.AppContainer
import com.example.domain.model.AccessControlEvaluator
import com.example.domain.model.AccessEvaluation
import com.example.domain.model.AccountStatus
import com.example.domain.model.DashboardStatistics
import com.example.domain.model.ExamModule
import com.example.domain.model.UserProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionState(
    val uid: String = "",
    val profile: UserProfile = UserProfile(),
    val access: AccessEvaluation = AccessControlEvaluator.evaluate(UserProfile()),
    val selectedModule: ExamModule = ExamModule.NMCLE,
    val settings: UserSettings = UserSettings(),
    val stats: DashboardStatistics = DashboardStatistics(),
    val isOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val profileLoaded: Boolean = false,
    val needsCourseSelection: Boolean = false,
    val actionMessage: String? = null,
    val profileError: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModel(
    private val container: AppContainer,
    private val appContext: Context,
    private val currentUserId: String
) : ViewModel() {

    private val preferences: UserPreferencesDataStore = container.preferences
    private val connectivity: ConnectivityMonitor = container.connectivityMonitor
    private val _isSyncing = MutableStateFlow(false)
    private val _actionMessage = MutableStateFlow<String?>(null)

    private val profileFlow = container.authRepository.observeUserProfile(currentUserId)

    private val statsFlow = preferences.settingsFlow
        .map { it.selectedModule }
        .flatMapLatest { module ->
            container.analyticsRepository.observeDashboardStats(currentUserId, module)
        }

    val state: StateFlow<SessionState> = combine(
        profileFlow,
        preferences.settingsFlow,
        statsFlow,
        connectivity.isOnlineFlow,
        _isSyncing,
        _actionMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val profileResult = values[0] as Result<UserProfile>
        val settings = values[1] as UserSettings
        val stats = values[2] as DashboardStatistics
        val isOnline = values[3] as Boolean
        val syncing = values[4] as Boolean
        val actionMsg = values[5] as String?

        val profile = profileResult.getOrElse {
            UserProfile(uid = currentUserId, selectedModule = settings.selectedModule)
        }
        val access = AccessControlEvaluator.evaluate(profile)
        val profileLoaded = profileResult.isSuccess
        val needsCourse = profileLoaded && !profile.hasSelectedCourseOnServer && !settings.hasSelectedCourse
        SessionState(
            uid = currentUserId,
            profile = profile,
            access = access,
            selectedModule = settings.selectedModule,
            settings = settings,
            stats = stats,
            isOnline = isOnline,
            isSyncing = syncing,
            profileLoaded = profileLoaded,
            needsCourseSelection = needsCourse,
            actionMessage = actionMsg,
            profileError = profileResult.exceptionOrNull()?.localizedMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = SessionState(uid = currentUserId)
    )

    init {
        viewModelScope.launch {
            val currentUser = container.firebaseService.auth.currentUser
            if (currentUser != null && currentUser.uid == currentUserId) {
                container.authRepository.ensureUserDocumentOnLogin(
                    uid = currentUser.uid,
                    email = currentUser.email.orEmpty(),
                    displayName = currentUser.displayName.orEmpty(),
                    photoUrl = currentUser.photoUrl?.toString().orEmpty()
                )
            }
        }
        syncModuleAndProgress(forceQuestions = false)
    }

    fun selectModule(module: ExamModule) {
        viewModelScope.launch {
            preferences.setSelectedModule(module, markChosen = true)
            container.authRepository.updateSelectedModule(currentUserId, module)
            syncModuleAndProgress(forceQuestions = false, overrideModule = module)
        }
    }

    fun syncNow() {
        syncModuleAndProgress(forceQuestions = true)
    }

    fun updatePublicName(newName: String) {
        viewModelScope.launch {
            val res = container.authRepository.updatePublicName(currentUserId, newName)
            _actionMessage.value = res.fold(
                onSuccess = { "Public leaderboard name updated." },
                onFailure = { it.localizedMessage ?: "Could not update public name." }
            )
        }
    }

    fun deleteAccount(onError: (String) -> Unit) {
        viewModelScope.launch {
            val res = container.authRepository.deleteUserAccountData(currentUserId)
            res.onFailure {
                onError(it.localizedMessage ?: "Could not delete account data.")
            }
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    private fun syncModuleAndProgress(forceQuestions: Boolean, overrideModule: ExamModule? = null) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val module = overrideModule ?: state.value.selectedModule
                container.progressRepository.syncPendingActions(currentUserId)
                container.progressRepository.pullUserProgress(currentUserId, module)
                container.mockExamRepository.syncHistoryFromRemote(currentUserId, module)
                container.mcqRepository.refreshModuleQuestions(module, force = forceQuestions)
                container.studyCardRepository.refreshStudyCards(
                    force = forceQuestions,
                    customPath = state.value.settings.studyCardsPathOverride
                )
                container.studyCardRepository.syncStudentStudyProgress(currentUserId)
                preferences.setLastSyncedAt(System.currentTimeMillis())
                SyncWorker.enqueueImmediateSync(appContext)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun toggleQuickTheme() {
        val next = when (state.value.settings.themeMode) {
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.SYSTEM -> ThemeMode.DARK
        }
        setThemeMode(next)
    }

    fun setAccentPreset(preset: AccentPreset) {
        viewModelScope.launch { preferences.setAccentPreset(preset) }
    }

    fun setReaderFontScale(scale: Float) {
        viewModelScope.launch { preferences.setReaderFontScale(scale) }
    }

    fun setNotificationPreference(
        dailyPyq: Boolean? = null,
        examSchedule: Boolean? = null,
        subscription: Boolean? = null,
        announcements: Boolean? = null
    ) {
        viewModelScope.launch {
            preferences.setNotificationPreference(dailyPyq, examSchedule, subscription, announcements)
        }
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoSyncEnabled(enabled) }
    }

    fun setStudyCardsPathOverride(path: String) {
        viewModelScope.launch { preferences.setStudyCardsPathOverride(path) }
    }

    fun formattedLastSynced(): String {
        val ts = state.value.settings.lastSyncedAtMillis
        return if (ts <= 0L) "Not synced yet" else NepalTime.formatDateTime(ts)
    }

    fun isBlocked(): Boolean = state.value.access.status == AccountStatus.BLOCKED
}

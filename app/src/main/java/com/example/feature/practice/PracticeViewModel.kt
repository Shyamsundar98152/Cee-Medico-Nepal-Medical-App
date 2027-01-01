package com.example.feature.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.example.data.di.AppContainer
import com.example.domain.model.ExamModule
import com.example.domain.model.McqQuestion
import com.example.domain.model.PracticeMode
import com.example.domain.model.PracticeOrder
import com.example.domain.model.PracticeSessionConfig
import com.example.domain.model.SubjectSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ActivePracticeState(
    val config: PracticeSessionConfig,
    val questions: List<McqQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedAnswers: Map<String, Int> = emptyMap(),
    val revealedQuestionIds: Set<String> = emptySet(),
    val eliminatedOptions: Map<String, Set<Int>> = emptyMap(),
    val bookmarkedIds: Set<String> = emptySet(),
    val flaggedIds: Set<String> = emptySet(),
    val notesByQuestion: Map<String, String> = emptyMap(),
    val isCompleted: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class PracticeViewModel(
    private val container: AppContainer,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedModule = MutableStateFlow(ExamModule.NMCLE)
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _refreshError = MutableStateFlow<String?>(null)
    val refreshError: StateFlow<String?> = _refreshError.asStateFlow()

    private val _activeSession = MutableStateFlow<ActivePracticeState?>(null)
    val activeSession: StateFlow<ActivePracticeState?> = _activeSession.asStateFlow()

    private val _flagMessage = MutableStateFlow<String?>(null)
    val flagMessage: StateFlow<String?> = _flagMessage.asStateFlow()

    private val _browseFilter = MutableStateFlow<Triple<String?, String?, Boolean>>(Triple(null, null, false))

    val subjects: StateFlow<List<SubjectSummary>> = _selectedModule
        .flatMapLatest { module ->
            container.mcqRepository.observeSubjectHierarchy(module, currentUserId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val bookmarkedMcqIds: StateFlow<Set<String>> = _selectedModule
        .flatMapLatest { module ->
            container.progressRepository.observeBookmarks(currentUserId, module)
        }
        .combine(_selectedModule) { bookmarks, _ ->
            bookmarks.filter { it.targetType == "mcq" }.map { it.targetId }.toSet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val pagedQuestions: Flow<PagingData<McqQuestion>> = combine(
        _selectedModule,
        _browseFilter
    ) { module, filter -> module to filter }
        .flatMapLatest { (module, filter) ->
            container.mcqRepository.pagingMcqs(
                module = module,
                subject = filter.first,
                chapter = filter.second,
                pyqOnly = filter.third
            )
        }
        .cachedIn(viewModelScope)

    fun setModule(module: ExamModule) {
        if (_selectedModule.value != module) {
            _selectedModule.value = module
            refresh(module, force = false)
        }
    }

    fun setBrowseFilter(subject: String?, chapter: String?, pyqOnly: Boolean = false) {
        _browseFilter.value = Triple(subject, chapter, pyqOnly)
    }

    fun refresh(module: ExamModule = _selectedModule.value, force: Boolean = true) {
        viewModelScope.launch {
            _isRefreshing.value = true
            _refreshError.value = null
            val res = container.mcqRepository.refreshModuleQuestions(module, force = force)
            if (res.isFailure) {
                _refreshError.value = res.exceptionOrNull()?.localizedMessage
                    ?: "Failed to fetch questions from Firebase."
            }
            _isRefreshing.value = false
        }
    }

    fun startPracticeSession(
        config: PracticeSessionConfig,
        onReady: () -> Unit,
        onEmpty: (String) -> Unit
    ) {
        viewModelScope.launch {
            val all = container.mcqRepository.getFilteredQuestions(
                module = config.module,
                subject = config.subject,
                chapter = config.chapter,
                topic = config.topic,
                pyqOnly = config.pyqOnly,
                yearFilter = config.yearFilter
            )
            if (all.isEmpty()) {
                onEmpty("No questions cached yet for this filter. Sync while online first.")
                return@launch
            }
            val ordered = if (config.order == PracticeOrder.RANDOM) all.shuffled() else all
            val limited = if (config.questionCount > 0) ordered.take(config.questionCount) else ordered
            _activeSession.value = ActivePracticeState(
                config = config,
                questions = limited,
                bookmarkedIds = bookmarkedMcqIds.value
            )
            onReady()
        }
    }

    fun startSessionWithQuestions(
        config: PracticeSessionConfig,
        questions: List<McqQuestion>,
        onReady: () -> Unit
    ) {
        if (questions.isEmpty()) return
        _activeSession.value = ActivePracticeState(
            config = config,
            questions = questions,
            bookmarkedIds = bookmarkedMcqIds.value
        )
        onReady()
    }

    fun selectAnswer(question: McqQuestion, optionIndex: Int) {
        val current = _activeSession.value ?: return
        val newAnswers = current.selectedAnswers + (question.id to optionIndex)
        val newRevealed = if (current.config.mode == PracticeMode.INSTANT_FEEDBACK) {
            current.revealedQuestionIds + question.id
        } else {
            current.revealedQuestionIds
        }
        _activeSession.value = current.copy(
            selectedAnswers = newAnswers,
            revealedQuestionIds = newRevealed
        )
        viewModelScope.launch {
            container.progressRepository.recordMcqAttempt(
                uid = currentUserId,
                question = question,
                selectedIndex = optionIndex,
                isSkipped = false
            )
        }
    }

    fun revealAnswer(questionId: String) {
        val current = _activeSession.value ?: return
        _activeSession.value = current.copy(
            revealedQuestionIds = current.revealedQuestionIds + questionId
        )
    }

    fun toggleStrikeOption(questionId: String, optionIndex: Int) {
        val current = _activeSession.value ?: return
        val existing = current.eliminatedOptions[questionId].orEmpty()
        val updated = if (optionIndex in existing) existing - optionIndex else existing + optionIndex
        _activeSession.value = current.copy(
            eliminatedOptions = current.eliminatedOptions + (questionId to updated)
        )
    }

    fun jumpToQuestion(index: Int) {
        val current = _activeSession.value ?: return
        if (index !in current.questions.indices || index == current.currentIndex) return
        val prevQ = current.questions.getOrNull(current.currentIndex)
        if (index > current.currentIndex && prevQ != null && !current.selectedAnswers.containsKey(prevQ.id)) {
            viewModelScope.launch {
                container.progressRepository.recordMcqAttempt(
                    uid = currentUserId,
                    question = prevQ,
                    selectedIndex = null,
                    isSkipped = true
                )
            }
        }
        _activeSession.value = current.copy(currentIndex = index)
    }

    fun nextQuestion() {
        val current = _activeSession.value ?: return
        val q = current.questions.getOrNull(current.currentIndex)
        if (q != null && !current.selectedAnswers.containsKey(q.id)) {
            viewModelScope.launch {
                container.progressRepository.recordMcqAttempt(
                    uid = currentUserId,
                    question = q,
                    selectedIndex = null,
                    isSkipped = true
                )
            }
        }
        if (current.currentIndex < current.questions.lastIndex) {
            _activeSession.value = current.copy(currentIndex = current.currentIndex + 1)
        } else {
            finishSession()
        }
    }

    fun previousQuestion() {
        val current = _activeSession.value ?: return
        if (current.currentIndex > 0) {
            _activeSession.value = current.copy(currentIndex = current.currentIndex - 1)
        }
    }

    fun toggleFlag(question: McqQuestion) {
        val current = _activeSession.value ?: return
        val nextFlag = question.id !in current.flaggedIds
        val updatedFlags = if (nextFlag) current.flaggedIds + question.id else current.flaggedIds - question.id
        _activeSession.value = current.copy(flaggedIds = updatedFlags)
        viewModelScope.launch {
            val res = container.progressRepository.flagQuestion(currentUserId, question, nextFlag)
            _flagMessage.value = res.fold(
                onSuccess = { flagged ->
                    if (flagged) "Question flagged for admin review." else "Question flag removed."
                },
                onFailure = { err -> err.localizedMessage ?: "Unable to update flag status." }
            )
        }
    }

    fun clearFlagMessage() {
        _flagMessage.value = null
    }

    fun finishSession() {
        val current = _activeSession.value ?: return
        val allRevealed = current.questions.map { it.id }.toSet()
        _activeSession.value = current.copy(
            revealedQuestionIds = allRevealed,
            isCompleted = true
        )
    }

    fun toggleBookmark(question: McqQuestion) {
        viewModelScope.launch {
            val module = ExamModule.fromId(question.moduleId)
            val isNowBookmarked = container.progressRepository.toggleBookmark(
                uid = currentUserId,
                module = module,
                targetType = "mcq",
                targetId = question.id,
                title = question.question,
                subject = question.subject,
                chapter = question.chapter
            )
            val current = _activeSession.value ?: return@launch
            val updatedIds = if (isNowBookmarked) {
                current.bookmarkedIds + question.id
            } else {
                current.bookmarkedIds - question.id
            }
            _activeSession.value = current.copy(bookmarkedIds = updatedIds)
        }
    }

    fun savePersonalNote(question: McqQuestion, note: String) {
        val current = _activeSession.value ?: return
        _activeSession.value = current.copy(
            notesByQuestion = current.notesByQuestion + (question.id to note)
        )
        viewModelScope.launch {
            val module = ExamModule.fromId(question.moduleId)
            val bookmarkId = "${currentUserId}_${module.id}_mcq_${question.id}"
            if (!bookmarkedMcqIds.value.contains(question.id)) {
                container.progressRepository.toggleBookmark(
                    uid = currentUserId,
                    module = module,
                    targetType = "mcq",
                    targetId = question.id,
                    title = question.question,
                    subject = question.subject,
                    chapter = question.chapter
                )
            }
            container.progressRepository.updateBookmarkNote(currentUserId, bookmarkId, note)
        }
    }
}

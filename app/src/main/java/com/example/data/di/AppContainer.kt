package com.example.data.di

import android.content.Context
import com.example.core.database.AppDatabase
import com.example.core.datastore.UserPreferencesDataStore
import com.example.core.firebase.FirebaseService
import com.example.core.network.ConnectivityMonitor
import com.example.data.analytics.AnalyticsRepositoryImpl
import com.example.data.auth.AuthRepositoryImpl
import com.example.data.leaderboard.LeaderboardRepositoryImpl
import com.example.data.leaderboard.ScheduleRepositoryImpl
import com.example.data.mcq.McqRepositoryImpl
import com.example.data.mcq.MockExamRepositoryImpl
import com.example.data.progress.ProgressRepositoryImpl
import com.example.data.study.StudyCardRepositoryImpl
import com.example.data.subscription.SubscriptionRepositoryImpl
import com.example.domain.repository.AnalyticsRepository
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.LeaderboardRepository
import com.example.domain.repository.McqRepository
import com.example.domain.repository.MockExamRepository
import com.example.domain.repository.ProgressRepository
import com.example.domain.repository.ScheduleRepository
import com.example.domain.repository.StudyCardRepository
import com.example.domain.repository.SubscriptionRepository
import kotlinx.serialization.json.Json

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val firebaseService: FirebaseService = FirebaseService()
    val database: AppDatabase = AppDatabase.getInstance(appContext)
    val preferences: UserPreferencesDataStore = UserPreferencesDataStore(appContext)
    val connectivityMonitor: ConnectivityMonitor = ConnectivityMonitor(appContext)

    val authRepository: AuthRepository = AuthRepositoryImpl(firebaseService)
    val mcqRepository: McqRepository = McqRepositoryImpl(
        firebaseService = firebaseService,
        mcqDao = database.mcqDao(),
        progressDao = database.progressDao(),
        mockExamDao = database.mockExamDao(),
        json = json
    )
    val mockExamRepository: MockExamRepository = MockExamRepositoryImpl(
        firebaseService = firebaseService,
        mockExamDao = database.mockExamDao(),
        json = json
    )
    val studyCardRepository: StudyCardRepository = StudyCardRepositoryImpl(
        firebaseService = firebaseService,
        studyCardDao = database.studyCardDao(),
        json = json
    )
    val progressRepository: ProgressRepository = ProgressRepositoryImpl(
        firebaseService = firebaseService,
        progressDao = database.progressDao(),
        json = json
    )
    val analyticsRepository: AnalyticsRepository = AnalyticsRepositoryImpl(
        mockExamDao = database.mockExamDao(),
        progressDao = database.progressDao(),
        json = json
    )
    val leaderboardRepository: LeaderboardRepository = LeaderboardRepositoryImpl(firebaseService)
    val scheduleRepository: ScheduleRepository = ScheduleRepositoryImpl(firebaseService)
    val subscriptionRepository: SubscriptionRepository = SubscriptionRepositoryImpl(firebaseService)
    val appUpdateRepository: com.example.data.update.AppUpdateRepository =
        com.example.data.update.AppUpdateRepository(firebaseService)
}

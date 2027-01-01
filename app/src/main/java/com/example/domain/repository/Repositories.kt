package com.example.domain.repository

import android.net.Uri
import androidx.paging.PagingData
import com.example.domain.model.ActiveMockExamState
import com.example.domain.model.AnalyticsReport
import com.example.domain.model.BookmarkRecord
import com.example.domain.model.DailyPyqQuiz
import com.example.domain.model.DashboardStatistics
import com.example.domain.model.ExamModule
import com.example.domain.model.ExamScheduleItem
import com.example.domain.model.LeaderboardBoard
import com.example.domain.model.LeaderboardEntry
import com.example.domain.model.LeaderboardPeriod
import com.example.domain.model.McqQuestion
import com.example.domain.model.MockExamConfig
import com.example.domain.model.MockExamResult
import com.example.domain.model.PaymentConfig
import com.example.domain.model.PaymentRequestRecord
import com.example.domain.model.StudyCard
import com.example.domain.model.SubjectSummary
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.UserProfile
import com.example.domain.model.WrongQuestionRecord
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val authUserIdFlow: Flow<String?>
    fun observeUserProfile(uid: String): Flow<Result<UserProfile>>
    suspend fun ensureUserDocumentOnLogin(
        uid: String,
        email: String,
        displayName: String,
        photoUrl: String
    ): Result<Unit>
    suspend fun updateSelectedModule(uid: String, module: ExamModule): Result<Unit>
    suspend fun updatePublicName(uid: String, publicName: String): Result<Unit>
    suspend fun deleteUserAccountData(uid: String): Result<Unit>
    suspend fun signOut()
}

interface McqRepository {
    fun observeQuestions(module: ExamModule): Flow<List<McqQuestion>>
    fun observeSubjectHierarchy(module: ExamModule, uid: String): Flow<List<SubjectSummary>>
    fun pagingMcqs(
        module: ExamModule,
        subject: String?,
        chapter: String?,
        pyqOnly: Boolean
    ): Flow<PagingData<McqQuestion>>
    suspend fun refreshModuleQuestions(module: ExamModule, force: Boolean = false): Result<Int>
    suspend fun getFilteredQuestions(
        module: ExamModule,
        subject: String? = null,
        chapter: String? = null,
        topic: String? = null,
        pyqOnly: Boolean = false,
        yearFilter: String? = null
    ): List<McqQuestion>
    suspend fun getDailyPyq(module: ExamModule, uid: String): Result<DailyPyqQuiz>
}

interface MockExamRepository {
    fun observeActiveExam(uid: String, module: ExamModule): Flow<ActiveMockExamState?>
    suspend fun startMockExam(uid: String, config: MockExamConfig, questions: List<McqQuestion>): ActiveMockExamState
    suspend fun saveExamProgress(uid: String, state: ActiveMockExamState)
    suspend fun submitMockExam(uid: String, profile: UserProfile, state: ActiveMockExamState): Result<MockExamResult>
    suspend fun discardActiveExam(uid: String, sessionId: String, module: ExamModule)
    fun observeExamHistory(uid: String, module: ExamModule): Flow<List<MockExamResult>>
    suspend fun getResultById(attemptId: String): MockExamResult?
    suspend fun syncHistoryFromRemote(uid: String, module: ExamModule): Result<Unit>
}

interface StudyCardRepository {
    fun observeStudyCards(): Flow<List<StudyCard>>
    suspend fun refreshStudyCards(force: Boolean = false, customPath: String = ""): Result<Int>
    suspend fun syncStudentStudyProgress(uid: String)
    suspend fun getLastReadCard(): StudyCard?
    suspend fun markCardOpened(uid: String, card: StudyCard)
    suspend fun setCardCompleted(uid: String, card: StudyCard, completed: Boolean)
    suspend fun saveCardNote(uid: String, card: StudyCard, note: String)
    suspend fun isCardCompleted(compositeId: String): Boolean
    suspend fun getCardNote(compositeId: String): String
}

interface ProgressRepository {
    fun observeBookmarks(uid: String, module: ExamModule): Flow<List<BookmarkRecord>>
    fun observeWrongQuestions(uid: String, module: ExamModule): Flow<List<WrongQuestionRecord>>
    suspend fun recordMcqAttempt(
        uid: String,
        question: McqQuestion,
        selectedIndex: Int?,
        isSkipped: Boolean
    )
    suspend fun toggleBookmark(
        uid: String,
        module: ExamModule,
        targetType: String,
        targetId: String,
        title: String,
        subject: String,
        chapter: String
    ): Boolean
    suspend fun updateBookmarkNote(uid: String, bookmarkId: String, note: String)
    suspend fun removeBookmark(uid: String, module: ExamModule, bookmarkId: String)
    suspend fun updateWrongQuestionNote(uid: String, wrongId: String, note: String)
    suspend fun markWrongQuestionResolved(uid: String, module: ExamModule, wrongId: String)
    suspend fun flagQuestion(uid: String, question: McqQuestion, flagged: Boolean): Result<Boolean>
    suspend fun syncPendingActions(uid: String)
    suspend fun pullUserProgress(uid: String, module: ExamModule)
}

interface AnalyticsRepository {
    fun observeDashboardStats(uid: String, module: ExamModule): Flow<DashboardStatistics>
    fun observeAnalyticsReport(uid: String, module: ExamModule): Flow<AnalyticsReport>
}

interface LeaderboardRepository {
    suspend fun fetchLeaderboardBoard(
        module: ExamModule?,
        period: LeaderboardPeriod,
        currentUserId: String,
        dateKey: String,
        forceRefresh: Boolean = false
    ): Result<LeaderboardBoard>
}

interface ScheduleRepository {
    suspend fun fetchSchedules(module: ExamModule? = null): Result<List<ExamScheduleItem>>
}

interface SubscriptionRepository {
    suspend fun fetchPaymentConfig(): Result<PaymentConfig>
    fun observeUserPaymentRequests(uid: String): Flow<List<PaymentRequestRecord>>
    suspend fun submitPaymentRequest(
        uid: String,
        email: String,
        plan: SubscriptionPlan,
        referenceCode: String,
        screenshotUri: Uri?
    ): Result<PaymentRequestRecord>
}

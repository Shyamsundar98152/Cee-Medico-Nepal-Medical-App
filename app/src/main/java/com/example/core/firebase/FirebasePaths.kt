package com.example.core.firebase

import com.example.domain.model.ExamModule

object FirebasePaths {
    const val DATABASE_URL = "https://nmcle-94a3d-default-rtdb.asia-southeast1.firebasedatabase.app"

    // Existing MCQ paths per examination module
    const val NMCLE_MCQ_SETS = "mcq_sets"
    const val PGCEE_MCQ_SETS = "neetpg_mcq_sets"
    const val NURSING_MCQ_SETS = "nursing_license_mcq_sets"

    // Existing Daily PYQ & Schedules paths
    const val DAILY_CONFIG = "dailyConfig"
    const val DAILY_QUIZZES = "dailyQuizzes"
    const val DAILY_INDEX = "dailyIndex"
    const val DAILY_HISTORY = "dailyHistory"
    const val EXAM_SCHEDULES = "examSchedules"

    // Student & access control paths (compatible with web admin panel)
    const val USERS = "users"
    const val PAYMENT_REQUESTS = "paymentRequests"
    const val PAYMENT_CONFIG = "paymentConfig"
    const val LEADERBOARDS = "leaderboards"

    // Configurable study cards base path (supports path override when backend adds/updates path)
    const val DEFAULT_STUDY_CARDS_PATH = "study_cards"

    fun mcqSetPath(module: ExamModule): String = module.rtdbPath

    fun dailyQuizPath(module: ExamModule, dateKey: String): String =
        "$DAILY_QUIZZES/${module.dailyModuleKey}/$dateKey"

    fun dailyIndexPath(module: ExamModule, dateKey: String): String =
        "$DAILY_INDEX/${module.dailyModuleKey}/$dateKey"

    fun dailyHistoryUserPath(module: ExamModule, dateKey: String, uid: String): String =
        "$DAILY_HISTORY/${module.dailyModuleKey}/$dateKey/$uid"

    fun userRootPath(uid: String): String = "$USERS/$uid"
    fun userProfilePath(uid: String): String = "$USERS/$uid/profile"
    fun userSelectedCoursePath(uid: String): String = "$USERS/$uid/profile/selectedCourse"
    fun userAccessPath(uid: String): String = "$USERS/$uid/access"
    fun userBookmarksPath(uid: String, module: ExamModule): String = "$USERS/$uid/bookmarks/${module.id}"
    fun userPersonalNotesPath(uid: String, module: ExamModule): String = "$USERS/$uid/personalNotes/${module.id}"
    fun userWrongQuestionsPath(uid: String, module: ExamModule): String = "$USERS/$uid/revisionQuestions/${module.id}"
    fun userAttemptedPath(uid: String, module: ExamModule): String = "$USERS/$uid/attempted/${module.id}"
    fun userExamHistoryPath(uid: String, module: ExamModule): String = "$USERS/$uid/examResults/${module.id}"
    fun userReviewsPath(uid: String, module: ExamModule): String = "$USERS/$uid/reviews/${module.id}"
}

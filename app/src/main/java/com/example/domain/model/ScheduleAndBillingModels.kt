package com.example.domain.model

data class DailyPyqQuiz(
    val dateKey: String = "",
    val module: ExamModule = ExamModule.NMCLE,
    val title: String = "Daily PYQ Challenge",
    val description: String = "",
    val questions: List<McqQuestion> = emptyList(),
    val durationMinutes: Int = 15,
    val markingScheme: MarkingScheme = MarkingScheme(),
    val singleAttemptOnly: Boolean = true,
    val availableFromMillis: Long = 0L,
    val availableUntilMillis: Long = 0L,
    val isConfigured: Boolean = false,
    val isAttemptedByUser: Boolean = false,
    val userResult: MockExamResult? = null
)

data class ExamScheduleItem(
    val id: String = "",
    val title: String = "",
    val module: ExamModule = ExamModule.NMCLE,
    val subjectFilter: String = "",
    val dateDisplay: String = "",
    val startTimeMillis: Long = 0L,
    val endTimeMillis: Long = 0L,
    val durationMinutes: Int = 120,
    val questionCount: Int = 200,
    val instructions: String = "",
    val isWeeklyMock: Boolean = false,
    val allowReattempt: Boolean = false,
    val markingScheme: MarkingScheme = MarkingScheme()
)

enum class LeaderboardPeriod(val label: String) {
    DAILY("Today"),
    WEEKLY("This Week"),
    MONTHLY("This Month"),
    OVERALL("Overall")
}

data class LeaderboardEntry(
    val rank: Int = 0,
    val userId: String = "",
    val displayName: String = "",
    val moduleId: String = ExamModule.NMCLE.id,
    val photoUrl: String = "",
    val score: Double = 0.0,
    val maxScore: Double = 0.0,
    val attemptsCount: Int = 1,
    val percentile: Int = 100,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val unansweredCount: Int = 0,
    val timeTakenSeconds: Long = 0L,
    val submittedAtMillis: Long = 0L,
    val isCurrentUser: Boolean = false
)

data class DailyLeaderboardSummary(
    val dateKey: String = "",
    val totalParticipants: Int = 0,
    val myRank: Int? = null,
    val myMarks: Double = 0.0,
    val myAccuracyPercent: Int = 0,
    val topMarks: Double = 0.0,
    val averageMarks: Double = 0.0,
    val myPercentile: Int? = null,
    val dailyEntries: List<LeaderboardEntry> = emptyList()
)

data class LeaderboardBoard(
    val periodEntries: List<LeaderboardEntry> = emptyList(),
    val dailySummary: DailyLeaderboardSummary = DailyLeaderboardSummary()
)

enum class SubscriptionPlan(
    val id: String,
    val title: String,
    val durationLabel: String,
    val durationDays: Int,
    val priceNpr: Int,
    val originalPriceNpr: Int? = null,
    val badge: String? = null
) {
    MONTHLY("monthly", "Monthly Plan", "1 Month", 30, 199, null, "Starter"),
    THREE_MONTHS("3_months", "3 Months Plan", "3 Months", 90, 499, 597, "Popular"),
    SIX_MONTHS("6_months", "6 Months Plan", "6 Months", 180, 799, 1194, "Best Value"),
    TWELVE_MONTHS("12_months", "12 Months Plan", "1 Year", 365, 1499, 2388, "Maximum Savings")
}

data class PaymentConfig(
    val esewaId: String = "9800000000",
    val accountName: String = "CEE Medico Nepal",
    val qrImageUrl: String = "",
    val whatsappNumber: String = "9779812240229",
    val instructions: String = "Tap Activate via WhatsApp for instant plan activation, or send via eSewa wallet transfer and upload your transaction reference."
)

data class PaymentRequestRecord(
    val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val planId: String = "",
    val planName: String = "",
    val amountNpr: Int = 0,
    val referenceCode: String = "",
    val screenshotUrl: String = "",
    val status: String = "pending",
    val submittedAtMillis: Long = 0L,
    val adminNotes: String = ""
)

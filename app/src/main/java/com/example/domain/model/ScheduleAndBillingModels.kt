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
    val dateDisplay: String = "",
    val startTimeMillis: Long = 0L,
    val endTimeMillis: Long = 0L,
    val durationMinutes: Int = 120,
    val questionCount: Int = 200,
    val instructions: String = "",
    val isWeeklyMock: Boolean = false,
    val markingScheme: MarkingScheme = MarkingScheme()
)

enum class LeaderboardPeriod(val label: String) {
    DAILY("Today"),
    WEEKLY("Weekly"),
    MOCK("Mock Exams")
}

data class LeaderboardEntry(
    val rank: Int = 0,
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val score: Double = 0.0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val unansweredCount: Int = 0,
    val timeTakenSeconds: Long = 0L,
    val submittedAtMillis: Long = 0L,
    val isCurrentUser: Boolean = false
)

enum class SubscriptionPlan(
    val id: String,
    val title: String,
    val durationLabel: String,
    val durationDays: Int,
    val priceNpr: Int,
    val badge: String? = null
) {
    MONTHLY("monthly", "Monthly Plan", "1 Month", 30, 199),
    THREE_MONTHS("3_months", "3 Months Plan", "3 Months", 90, 499, "Popular"),
    SIX_MONTHS("6_months", "6 Months Plan", "6 Months", 180, 799, "Best Value"),
    TWELVE_MONTHS("12_months", "12 Months Plan", "1 Year", 365, 1499, "Save 37%")
}

data class PaymentConfig(
    val esewaId: String = "9800000000",
    val accountName: String = "CEE Medico Nepal",
    val qrImageUrl: String = "",
    val instructions: String = "Send the exact plan amount via eSewa wallet transfer, enter your transaction reference ID, and upload a clear payment screenshot. Admin approval typically takes a few hours."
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

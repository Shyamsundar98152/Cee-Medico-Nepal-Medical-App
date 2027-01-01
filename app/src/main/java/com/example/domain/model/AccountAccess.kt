package com.example.domain.model

import com.example.core.common.SystemTimeProvider
import com.example.core.common.TimeProvider

enum class AccountStatus(val label: String) {
    DEMO("1-Day Free Demo"),
    PREMIUM("Approved / Premium"),
    PENDING("Pending Approval"),
    BLOCKED("Account Blocked"),
    EXPIRED("Subscription Expired")
}

data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val publicName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val selectedModule: ExamModule = ExamModule.NMCLE,
    val hasSelectedCourseOnServer: Boolean = false,
    val role: String = "student",
    val isBlocked: Boolean = false,
    val blockedReason: String = "",
    val isApproved: Boolean = false,
    val subscriptionStatus: String = "none",
    val subscriptionPlan: String = "",
    val subscriptionExpiresAtMillis: Long = 0L,
    val demoStartedAtMillis: Long = 0L,
    val demoExpiresAtMillis: Long = 0L,
    val createdAtMillis: Long = 0L,
    val lastActiveAtMillis: Long = 0L,
    val pendingPaymentId: String = "",
    val pendingPlanName: String = ""
) {
    fun effectivePublicName(): String {
        val chosen = publicName.trim()
        val fallback = name.trim()
        val candidate = chosen.ifBlank { fallback }.ifBlank { "Student" }
        val sanitized = if (candidate.contains("@")) {
            candidate.substringBefore("@").ifBlank { "Student" }
        } else {
            candidate
        }
        return sanitized.take(24)
    }
}

data class AccessEvaluation(
    val status: AccountStatus,
    val canAccessPremiumContent: Boolean,
    val canAccessApp: Boolean,
    val statusBannerTitle: String,
    val statusBannerMessage: String,
    val expiresAtMillis: Long = 0L,
    val remainingDemoMillis: Long = 0L
)

object AccessControlEvaluator {
    const val ONE_DAY_MILLIS: Long = 24L * 60L * 60L * 1000L

    fun evaluate(
        profile: UserProfile,
        timeProvider: TimeProvider = SystemTimeProvider
    ): AccessEvaluation {
        val now = timeProvider.nowMillis()

        if (profile.isBlocked || profile.subscriptionStatus.equals("blocked", ignoreCase = true)) {
            val reason = profile.blockedReason.ifBlank {
                "Your account has been restricted by the administrator. Contact support@ceemediconepal.xyz for assistance."
            }
            return AccessEvaluation(
                status = AccountStatus.BLOCKED,
                canAccessPremiumContent = false,
                canAccessApp = false,
                statusBannerTitle = "Access Restricted",
                statusBannerMessage = reason
            )
        }

        val normalizedSub = profile.subscriptionStatus.lowercase()
        val hasActiveApprovedSub = (profile.isApproved || normalizedSub in setOf("approved", "active", "premium")) &&
            (profile.subscriptionExpiresAtMillis == 0L || profile.subscriptionExpiresAtMillis > now)

        if (hasActiveApprovedSub) {
            return AccessEvaluation(
                status = AccountStatus.PREMIUM,
                canAccessPremiumContent = true,
                canAccessApp = true,
                statusBannerTitle = "Premium Active",
                statusBannerMessage = if (profile.subscriptionPlan.isNotBlank()) {
                    "${profile.subscriptionPlan} plan active"
                } else {
                    "Full access unlocked"
                },
                expiresAtMillis = profile.subscriptionExpiresAtMillis
            )
        }

        if (normalizedSub == "pending" || profile.pendingPaymentId.isNotBlank()) {
            return AccessEvaluation(
                status = AccountStatus.PENDING,
                canAccessPremiumContent = false,
                canAccessApp = true,
                statusBannerTitle = "Payment Verification Pending",
                statusBannerMessage = "Your eSewa payment request is under admin review. Access unlocks automatically once approved."
            )
        }

        val wasPreviouslySubscribed = profile.subscriptionExpiresAtMillis in 1..now ||
            normalizedSub == "expired"

        val effectiveDemoEnd = when {
            profile.demoExpiresAtMillis > 0L -> profile.demoExpiresAtMillis
            profile.demoStartedAtMillis > 0L -> profile.demoStartedAtMillis + ONE_DAY_MILLIS
            profile.createdAtMillis > 0L -> profile.createdAtMillis + ONE_DAY_MILLIS
            else -> 0L
        }

        if (!wasPreviouslySubscribed && effectiveDemoEnd > now) {
            val remaining = (effectiveDemoEnd - now).coerceAtLeast(0L)
            return AccessEvaluation(
                status = AccountStatus.DEMO,
                canAccessPremiumContent = true,
                canAccessApp = true,
                statusBannerTitle = "1-Day Free Demo Active",
                statusBannerMessage = "Explore MCQs, mocks, and study cards during your 24-hour trial.",
                expiresAtMillis = effectiveDemoEnd,
                remainingDemoMillis = remaining
            )
        }

        return AccessEvaluation(
            status = AccountStatus.EXPIRED,
            canAccessPremiumContent = false,
            canAccessApp = true,
            statusBannerTitle = if (wasPreviouslySubscribed) "Subscription Expired" else "Free Demo Ended",
            statusBannerMessage = "Renew your plan via eSewa to unlock full mock exams, PYQs, and study cards.",
            expiresAtMillis = profile.subscriptionExpiresAtMillis.takeIf { it > 0L } ?: effectiveDemoEnd
        )
    }
}

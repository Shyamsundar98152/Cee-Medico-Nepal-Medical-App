package com.example

import com.example.core.common.TimeProvider
import com.example.domain.model.AccessControlEvaluator
import com.example.domain.model.AccountStatus
import com.example.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessControlEvaluatorTest {

    private class FixedTimeProvider(private val now: Long) : TimeProvider {
        override fun nowMillis(): Long = now
    }

    @Test
    fun `blocked account denies all app access even if previously approved`() {
        val profile = UserProfile(
            uid = "u1",
            isBlocked = true,
            isApproved = true,
            blockedReason = "Violation detected"
        )
        val eval = AccessControlEvaluator.evaluate(profile, FixedTimeProvider(1_000_000L))
        assertEquals(AccountStatus.BLOCKED, eval.status)
        assertFalse(eval.canAccessApp)
        assertFalse(eval.canAccessPremiumContent)
    }

    @Test
    fun `approved premium user with future expiry gets full access`() {
        val now = 1_000_000L
        val profile = UserProfile(
            uid = "u2",
            isApproved = true,
            subscriptionStatus = "approved",
            subscriptionPlan = "3 Months Plan",
            subscriptionExpiresAtMillis = now + 86_400_000L
        )
        val eval = AccessControlEvaluator.evaluate(profile, FixedTimeProvider(now))
        assertEquals(AccountStatus.PREMIUM, eval.status)
        assertTrue(eval.canAccessApp)
        assertTrue(eval.canAccessPremiumContent)
    }

    @Test
    fun `pending payment request shows pending status and blocks unverified premium`() {
        val profile = UserProfile(
            uid = "u3",
            subscriptionStatus = "pending",
            pendingPaymentId = "req_123"
        )
        val eval = AccessControlEvaluator.evaluate(profile, FixedTimeProvider(1_000_000L))
        assertEquals(AccountStatus.PENDING, eval.status)
        assertTrue(eval.canAccessApp)
        assertFalse(eval.canAccessPremiumContent)
    }

    @Test
    fun `new user gets 1-day free demo and expires after 24 hours`() {
        val start = 10_000_000L
        val profile = UserProfile(
            uid = "u4",
            demoStartedAtMillis = start,
            demoExpiresAtMillis = start + AccessControlEvaluator.ONE_DAY_MILLIS
        )

        val duringDemo = AccessControlEvaluator.evaluate(profile, FixedTimeProvider(start + 3_600_000L))
        assertEquals(AccountStatus.DEMO, duringDemo.status)
        assertTrue(duringDemo.canAccessPremiumContent)

        val afterDemo = AccessControlEvaluator.evaluate(
            profile,
            FixedTimeProvider(start + AccessControlEvaluator.ONE_DAY_MILLIS + 1000L)
        )
        assertEquals(AccountStatus.EXPIRED, afterDemo.status)
        assertFalse(afterDemo.canAccessPremiumContent)
    }

    @Test
    fun `expired subscription never auto-renews on client`() {
        val now = 5_000_000_000L
        val profile = UserProfile(
            uid = "u5",
            isApproved = true,
            subscriptionStatus = "approved",
            subscriptionExpiresAtMillis = now - 10_000L
        )
        val eval = AccessControlEvaluator.evaluate(profile, FixedTimeProvider(now))
        assertEquals(AccountStatus.EXPIRED, eval.status)
        assertFalse(eval.canAccessPremiumContent)
    }

    @Test
    fun `access status approved without explicit expiry grants lifetime premium access`() {
        val profile = UserProfile(
            uid = "u6",
            isApproved = true,
            subscriptionStatus = "approved",
            subscriptionExpiresAtMillis = 0L
        )
        val eval = AccessControlEvaluator.evaluate(profile, FixedTimeProvider(1_000_000L))
        assertEquals(AccountStatus.PREMIUM, eval.status)
        assertTrue(eval.canAccessApp)
        assertTrue(eval.canAccessPremiumContent)
    }

    @Test
    fun `access status blocked restricts access even without boolean flag`() {
        val profile = UserProfile(
            uid = "u7",
            subscriptionStatus = "blocked",
            demoStartedAtMillis = 1_000_000L,
            demoExpiresAtMillis = 90_000_000L
        )
        val eval = AccessControlEvaluator.evaluate(profile, FixedTimeProvider(2_000_000L))
        assertEquals(AccountStatus.BLOCKED, eval.status)
        assertFalse(eval.canAccessApp)
        assertFalse(eval.canAccessPremiumContent)
    }
}

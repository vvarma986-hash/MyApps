package com.shreejewellers.app

import com.shreejewellers.app.util.DailyRateConfirmationPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyRateConfirmationPolicyTest {
    @Test
    fun sameLocalDateDoesNotPromptAgainAfterRestart() {
        val today = LocalDate.of(2026, 12, 25)
        assertFalse(DailyRateConfirmationPolicy.requiresConfirmation(true, today.toString(), today))
    }

    @Test
    fun nextLocalDateRequiresConfirmation() {
        val today = LocalDate.of(2026, 12, 26)
        assertTrue(DailyRateConfirmationPolicy.requiresConfirmation(true, "2026-12-25", today))
    }

    @Test
    fun disabledConfirmationDoesNotPrompt() {
        assertFalse(
            DailyRateConfirmationPolicy.requiresConfirmation(
                enabled = false,
                lastConfirmedLocalDate = null,
                today = LocalDate.of(2026, 12, 25),
            ),
        )
    }
}

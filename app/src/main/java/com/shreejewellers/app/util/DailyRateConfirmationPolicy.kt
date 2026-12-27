package com.shreejewellers.app.util

import java.time.LocalDate

object DailyRateConfirmationPolicy {
    fun requiresConfirmation(
        enabled: Boolean,
        lastConfirmedLocalDate: String?,
        today: LocalDate,
    ): Boolean = enabled && lastConfirmedLocalDate != today.toString()
}

package com.shreejewellers.app.reminders

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.shreejewellers.app.data.entity.LoanEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

class LoanReminderScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val workManager = WorkManager.getInstance(appContext)

    fun reconcile(loans: List<LoanEntity>, reminderFrequency: String = "DAILY") {
        loans.forEach { loan ->
            if (loan.status == "ACTIVE" && !loan.isArchived) {
                schedule(loan.loanId, loan.maturityDateEpoch, reminderFrequency)
            } else {
                cancel(loan.loanId)
            }
        }
    }

    fun schedule(loanId: Long, maturityEpoch: Long, reminderFrequency: String = "DAILY") {
        cancel(loanId)
        val maturityDate = Instant.ofEpochMilli(maturityEpoch).atZone(ZoneOffset.UTC).toLocalDate()
        scheduleOneTime(loanId, "7-day", maturityDate.minusDays(7))
        scheduleOneTime(loanId, "1-day", maturityDate.minusDays(1))
        scheduleOneTime(loanId, "due", maturityDate)

        val overdueDate = maturityDate.plusDays(1)
        val overdueStart = reminderTime(overdueDate)
        val delay = (overdueStart - System.currentTimeMillis()).coerceAtLeast(0L)
        val overdueIntervalDays = if (reminderFrequency == "WEEKLY") 7L else 1L
        val request = PeriodicWorkRequestBuilder<LoanReminderWorker>(overdueIntervalDays, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(LoanReminderWorker.KEY_LOAN_ID to loanId, LoanReminderWorker.KEY_TYPE to "overdue"))
            .addTag(tag(loanId))
            .build()
        workManager.enqueueUniquePeriodicWork(
            name(loanId, "overdue"),
            ExistingPeriodicWorkPolicy.REPLACE,
            request,
        )
        scheduleRiskAlert(loanId)
    }

    fun cancel(loanId: Long) {
        workManager.cancelAllWorkByTag(tag(loanId))
    }

    fun requestRiskCheck(loanId: Long) {
        val request = OneTimeWorkRequestBuilder<LoanRiskAlertWorker>()
            .setInputData(workDataOf(LoanReminderWorker.KEY_LOAN_ID to loanId))
            .addTag(tag(loanId))
            .build()
        workManager.enqueueUniqueWork(
            "loan-risk-alert-now-$loanId",
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    private fun scheduleOneTime(loanId: Long, type: String, date: LocalDate) {
        val delay = (reminderTime(date) - System.currentTimeMillis()).coerceAtLeast(0L)
        if (delay == 0L && date.isBefore(LocalDate.now(ZoneId.systemDefault()))) return
        val request = OneTimeWorkRequestBuilder<LoanReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(LoanReminderWorker.KEY_LOAN_ID to loanId, LoanReminderWorker.KEY_TYPE to type))
            .addTag(tag(loanId))
            .build()
        workManager.enqueueUniqueWork(name(loanId, type), ExistingWorkPolicy.REPLACE, request)
    }

    private fun scheduleRiskAlert(loanId: Long) {
        val request = PeriodicWorkRequestBuilder<LoanRiskAlertWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(1, TimeUnit.HOURS)
            .setInputData(workDataOf(LoanReminderWorker.KEY_LOAN_ID to loanId))
            .addTag(tag(loanId))
            .build()
        workManager.enqueueUniquePeriodicWork(
            "loan-risk-alert-$loanId",
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    private fun reminderTime(date: LocalDate): Long =
        date.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun name(loanId: Long, type: String) = "loan-reminder-$loanId-$type"

    private fun tag(loanId: Long) = "loan-reminder-$loanId"
}

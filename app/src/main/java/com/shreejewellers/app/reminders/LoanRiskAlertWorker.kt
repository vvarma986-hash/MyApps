package com.shreejewellers.app.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.shreejewellers.app.MainActivity
import com.shreejewellers.app.R
import com.shreejewellers.app.data.repository.AppRepository

class LoanRiskAlertWorker(
    appContext: android.content.Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val loanId = inputData.getLong(LoanReminderWorker.KEY_LOAN_ID, -1L)
        if (loanId <= 0L) return Result.failure()
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return Result.success()
        }
        val notifications = NotificationManagerCompat.from(applicationContext)
        if (!notifications.areNotificationsEnabled()) return Result.success()

        val repository = AppRepository(applicationContext)
        if (
            repository.getAppSetting(AppRepository.SETTING_LOCAL_RISK_NOTIFICATIONS_ENABLED) == "false"
        ) {
            notifications.cancel(loanId.hashCode())
            return Result.success()
        }
        val update = repository.evaluateAndRecordRiskAlert(loanId)
        val notificationId = loanId.hashCode()
        if (!update.changed || update.severity == "NONE") {
            if (update.severity == "NONE") notifications.cancel(notificationId)
            return Result.success()
        }
        val loan = repository.getLoan(loanId) ?: return Result.success()
        createNotificationChannel()
        val businessName = repository.getAppSetting(AppRepository.SETTING_BUSINESS_NAME)
            ?.takeIf(String::isNotBlank) ?: AppRepository.DEFAULT_BUSINESS_NAME
        val message = when (update.severity) {
            "CRITICAL" -> update.message
                ?: "Loan ${loan.loanCode} has reached critical exposure or the maturity date."
            "RED" -> update.message
                ?: "Loan ${loan.loanCode} has reached the configured high-risk exposure threshold."
            "YELLOW" -> "Loan ${loan.loanCode} has reached the configured early-warning threshold."
            else -> "Loan ${loan.loanCode} has no complete accepted jewellery valuation."
        }
        val openApp = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$businessName loan alert")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        notifications.notify(notificationId, notification)
        return Result.success()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Loan risk alerts",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Private local alerts for loan exposure and missing valuations."
            }
            applicationContext.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "loan_risk_alerts"
    }
}

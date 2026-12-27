package com.shreejewellers.app.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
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

class LoanReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val loanId = inputData.getLong(KEY_LOAN_ID, -1L)
        if (loanId <= 0L) return Result.failure()
        val repository = AppRepository(applicationContext)
        val loan = repository.getLoan(loanId) ?: return Result.success()
        if (loan.status != "ACTIVE" || loan.isArchived) return Result.success()
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return Result.success()
        }
        if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) return Result.success()

        createNotificationChannel()
        val type = inputData.getString(KEY_TYPE) ?: "due"
        val businessName = repository.getAppSetting(AppRepository.SETTING_BUSINESS_NAME)
            ?.takeIf(String::isNotBlank) ?: AppRepository.DEFAULT_BUSINESS_NAME
        val content = when (type) {
            "7-day" -> "A loan maturity is coming up in seven days."
            "1-day" -> "A loan maturity is coming up tomorrow."
            "overdue" -> "An active loan is past its maturity date."
            else -> "An active loan is due today."
        }
        val openApp = PendingIntent.getActivity(
            applicationContext,
            loanId.hashCode(),
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$businessName reminder")
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(loanId.hashCode(), notification)
        return Result.success()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Loan reminders",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Private reminders for upcoming and overdue loan maturities."
            }
            applicationContext.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    companion object {
        const val KEY_LOAN_ID = "loan_id"
        const val KEY_TYPE = "reminder_type"
        private const val CHANNEL_ID = "loan_maturity_reminders"
    }
}

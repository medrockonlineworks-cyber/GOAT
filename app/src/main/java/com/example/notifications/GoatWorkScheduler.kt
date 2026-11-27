package com.example.notifications

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.Calendar
import java.util.concurrent.TimeUnit

object GoatWorkScheduler {
    private const val UNIQUE_DAILY_REMINDER_WORK = "goat_daily_task_reminder_periodic"
    private const val UNIQUE_TEST_REMINDER_WORK = "goat_daily_task_reminder_test"

    /**
     * Schedules or cancels the daily WorkManager periodic reminder at the user's preferred hour.
     */
    fun syncDailyTaskReminder(
        context: Context,
        enabled: Boolean,
        reminderHour: Int,
    ) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_DAILY_REMINDER_WORK)
            return
        }

        val initialDelayMs = computeInitialDelayMillis(reminderHour.coerceIn(0, 23))
        val request = PeriodicWorkRequestBuilder<DailyTaskReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            .addTag("goat_daily_reminders")
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_DAILY_REMINDER_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    /**
     * Triggers a one-time WorkManager daily task reminder immediately so users can test alerts.
     */
    fun triggerTestDailyReminder(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val request = OneTimeWorkRequestBuilder<DailyTaskReminderWorker>()
            .setInputData(workDataOf(DailyTaskReminderWorker.KEY_FORCE_NOTIFY to true))
            .addTag("goat_daily_reminders_test")
            .build()

        workManager.enqueueUniqueWork(
            UNIQUE_TEST_REMINDER_WORK,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    /**
     * Enqueues a WorkManager OneTimeWorkRequest to process & notify the user about a
     * Coin Exchange, Wallet Recharge, or Bank/Universal Transfer request.
     */
    fun enqueueTransactionNotification(
        context: Context,
        txId: Int,
        txType: String,
        referenceCode: String,
        methodLabel: String,
        amountSummary: String,
        delaySeconds: Long,
        markCompleted: Boolean,
    ) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val request = OneTimeWorkRequestBuilder<TransactionNotificationWorker>()
            .setInitialDelay(delaySeconds.coerceAtLeast(0L), TimeUnit.SECONDS)
            .setInputData(
                workDataOf(
                    TransactionNotificationWorker.KEY_TX_ID to txId,
                    TransactionNotificationWorker.KEY_TX_TYPE to txType,
                    TransactionNotificationWorker.KEY_REFERENCE_CODE to referenceCode,
                    TransactionNotificationWorker.KEY_METHOD_LABEL to methodLabel,
                    TransactionNotificationWorker.KEY_AMOUNT_SUMMARY to amountSummary,
                    TransactionNotificationWorker.KEY_MARK_COMPLETED to markCompleted,
                )
            )
            .addTag("goat_tx_notification")
            .build()

        workManager.enqueueUniqueWork(
            "goat_tx_notify_$txId",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    private fun computeInitialDelayMillis(targetHour: Int): Long {
        val now = Calendar.getInstance()
        val nextRun = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, targetHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (nextRun.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }
}

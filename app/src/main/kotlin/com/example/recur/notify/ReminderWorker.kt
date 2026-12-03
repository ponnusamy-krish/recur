package com.example.recur.notify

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
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.recur.MainActivity
import com.example.recur.R
import com.example.recur.data.Store
import com.example.recur.domain.Reminder
import com.example.recur.domain.dueReminders
import java.io.File
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/** Looks at the saved data once a day (and shortly after edits) and posts renewal / trial / low-credit alerts. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val data = Store.read(File(ctx.filesDir, Store.FILE_NAME)) ?: return Result.success()
        if (!data.settings.remindersEnabled || !canNotify(ctx)) return Result.success()

        val prefs = ctx.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        val sent = prefs.getStringSet(KEY_SENT, emptySet()).orEmpty().toMutableList()
        val fresh = dueReminders(data, LocalDate.now()).filter { it.key !in sent }
        fresh.forEach { post(ctx, it) }
        if (fresh.isNotEmpty()) {
            prefs.edit().putStringSet(KEY_SENT, (sent + fresh.map { it.key }).takeLast(300).toSet()).apply()
        }
        return Result.success()
    }

    companion object {
        const val CHANNEL = "renewals"
        private const val KEY_SENT = "sent"
        private const val DAILY = "reminders-daily"
        private const val SOON = "reminders-soon"

        fun createChannel(ctx: Context) {
            val ch = NotificationChannel(CHANNEL, "Renewals and credits", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Upcoming renewals, trials ending and low credit balances"
            }
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }

        fun scheduleDaily(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, req)
        }

        /** Re-check a few seconds after an edit, once the change is safely on disk. */
        fun checkSoon(ctx: Context) {
            val req = OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(3, TimeUnit.SECONDS).build()
            WorkManager.getInstance(ctx).enqueueUniqueWork(SOON, ExistingWorkPolicy.REPLACE, req)
        }

        fun canNotify(ctx: Context): Boolean =
            (Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
                NotificationManagerCompat.from(ctx).areNotificationsEnabled()

        @Suppress("MissingPermission") // checked by canNotify()
        private fun post(ctx: Context, r: Reminder) {
            val open = PendingIntent.getActivity(
                ctx, 0,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val n = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(r.title)
                .setContentText(r.text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(ctx).notify(r.key.hashCode(), n)
        }
    }
}

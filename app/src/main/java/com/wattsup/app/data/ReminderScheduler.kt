package com.wattsup.app.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.wattsup.app.MainActivity
import com.wattsup.app.R
import com.wattsup.app.WattsApplication
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

const val NOTIFICATION_CHANNEL_ID = "daily_nudge"
const val REMINDER_NOTIFICATION_ID = 1001
private const val REMINDER_REQUEST_CODE = 2001

/**
 * Schedules the optional once-a-day local reminder with an inexact repeating alarm (no special
 * exact-alarm permission needed). Turning reminders off cancels the PendingIntent. [BootReceiver]
 * restores the alarm after a reboot because alarms do not survive process restarts.
 */
class ReminderScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager: AlarmManager? = appContext.getSystemService(AlarmManager::class.java)

    fun schedule(minutesOfDay: Int) {
        val manager = alarmManager ?: return
        val normalized = ((minutesOfDay % 1440) + 1440) % 1440
        val now = ZonedDateTime.now()
        var next = now
            .withHour(normalized / 60)
            .withMinute(normalized % 60)
            .withSecond(0)
            .withNano(0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val triggerAtMs = next.toInstant().toEpochMilli()
        val pendingIntent = reminderPendingIntent(appContext)
        manager.cancel(pendingIntent)
        manager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            triggerAtMs,
            AlarmManager.INTERVAL_DAY,
            pendingIntent,
        )
    }

    fun cancel() {
        val manager = alarmManager ?: return
        val pendingIntent = reminderPendingIntent(appContext)
        manager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun reminderPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            REMINDER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_REMINDER = "com.wattsup.app.action.DAILY_NUDGE"
    }
}

/** Creates the notification channel once on app start. Safe to call repeatedly. */
fun createNotificationChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    val channel = NotificationChannel(
        NOTIFICATION_CHANNEL_ID,
        context.getString(R.string.notification_channel_name),
        NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
        description = context.getString(R.string.notification_channel_description)
        enableVibration(true)
    }
    manager.createNotificationChannel(channel)
}

/** Fired by AlarmManager at the chosen time: posts a single local, non-promotional nudge. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ReminderScheduler.ACTION_REMINDER) return
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val manager = NotificationManagerCompat.from(appContext)
        if (!manager.areNotificationsEnabled()) return

        val openApp = PendingIntent.getActivity(
            appContext,
            0,
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(appContext, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("time for a set.")
            .setContentText("one minute of push-ups keeps the streak alive.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        try {
            manager.notify(REMINDER_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and notify; nothing else to do.
        }
    }
}

/** Restores the daily reminder after reboot or an app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val application = appContext as? WattsApplication ?: return@launch
                val container = application.container
                val settings = container.settingsRepository.settings.first()
                if (settings.remindersEnabled) {
                    container.reminderScheduler.schedule(settings.reminderMinutes)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

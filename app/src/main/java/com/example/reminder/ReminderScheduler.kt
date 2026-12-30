package com.example.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

enum class ReminderFrequency(val label: String, val intervalMillis: Long) {
    DAILY("Daily", AlarmManager.INTERVAL_DAY),
    WEEKLY("Weekly", AlarmManager.INTERVAL_DAY * 7L);

    companion object {
        fun fromRaw(raw: String?): ReminderFrequency =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

object ReminderScheduler {
    const val CHANNEL_ID = "my_story_reminders"
    private const val REQUEST_CODE = 4201

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Gentle writing invitations",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Optional daily or weekly prompt reminders from My Story."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun schedule(
        context: Context,
        frequency: ReminderFrequency,
        hourOfDay: Int = 20,
        minute: Int = 0
    ) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = buildPendingIntent(context)

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 60_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        // Play-Policy compliant inexact repeating alarm (no SCHEDULE_EXACT_ALARM needed).
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            frequency.intervalMillis,
            pendingIntent
        )
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = buildPendingIntent(context)
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context.applicationContext, ReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context.applicationContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

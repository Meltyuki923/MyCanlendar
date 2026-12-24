package com.meltyuki.mycanlendar.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.meltyuki.mycanlendar.domain.ScheduledReminder

object ReminderAlarmIntents {
    const val ACTION_REMINDER = "com.meltyuki.mycanlendar.action.REMINDER"
    const val EXTRA_TITLE = "reminder_title"
    const val EXTRA_IS_ALL_DAY = "reminder_is_all_day"
    const val EXTRA_NOTIFICATION_ID = "reminder_notification_id"

    private fun reminderUri(reminderId: Long, occurrenceDateEpochDay: Long): Uri =
        Uri.parse("mycanlendar://reminder/$reminderId/$occurrenceDateEpochDay")

    private fun baseIntent(
        context: Context,
        reminderId: Long,
        occurrenceDateEpochDay: Long,
    ): Intent = Intent(context, ReminderReceiver::class.java).apply {
        action = ACTION_REMINDER
        data = reminderUri(reminderId, occurrenceDateEpochDay)
    }

    fun pendingIntent(context: Context, reminder: ScheduledReminder): PendingIntent {
        val intent = baseIntent(context, reminder.reminderId, reminder.occurrenceDateEpochDay).apply {
            putExtra(EXTRA_TITLE, reminder.title)
            putExtra(EXTRA_IS_ALL_DAY, reminder.isAllDay)
            putExtra(EXTRA_NOTIFICATION_ID, reminder.notificationId)
        }
        return PendingIntent.getBroadcast(
            context,
            reminder.notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun cancel(context: Context, alarmManager: AlarmManager, scheduleKey: String) {
        val parts = scheduleKey.split(':')
        if (parts.size != 2) return
        val reminderId = parts[0].toLongOrNull() ?: return
        val date = parts[1].toLongOrNull() ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            scheduleKey.hashCode(),
            baseIntent(context, reminderId, date),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }
}

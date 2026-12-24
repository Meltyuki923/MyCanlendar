package com.meltyuki.mycanlendar.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderAlarmIntents.ACTION_REMINDER) return

        NotificationHelper.showReminder(
            context = context,
            notificationId = intent.getIntExtra(ReminderAlarmIntents.EXTRA_NOTIFICATION_ID, 0),
            title = intent.getStringExtra(ReminderAlarmIntents.EXTRA_TITLE).orEmpty(),
            isAllDay = intent.getBooleanExtra(ReminderAlarmIntents.EXTRA_IS_ALL_DAY, false),
        )
    }
}

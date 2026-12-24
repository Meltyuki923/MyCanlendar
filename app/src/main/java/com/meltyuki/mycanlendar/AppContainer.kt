package com.meltyuki.mycanlendar

import android.content.Context
import com.meltyuki.mycanlendar.data.CalendarDatabase
import com.meltyuki.mycanlendar.data.EventRepository
import com.meltyuki.mycanlendar.reminders.AndroidReminderScheduler

class AppContainer(context: Context) {
    val database: CalendarDatabase = CalendarDatabase.create(context)
    val scheduler: AndroidReminderScheduler = AndroidReminderScheduler(context, database)
    val repository: EventRepository = EventRepository(database, scheduler)
}

package com.meltyuki.mycanlendar

import android.app.Application
import com.meltyuki.mycanlendar.reminders.NotificationHelper
import com.meltyuki.mycanlendar.reminders.ReminderRefreshWorker

class MyCanlendarApplication : Application() {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannel(this)
        ReminderRefreshWorker.schedule(this)
    }
}

package com.meltyuki.mycanlendar.reminders

interface ReminderRescheduler {
    suspend fun rescheduleAll()
}

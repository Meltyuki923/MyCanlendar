package com.meltyuki.mycanlendar.reminders

import android.app.AlarmManager
import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.meltyuki.mycanlendar.data.CalendarDatabase
import com.meltyuki.mycanlendar.domain.OccurrenceKey
import com.meltyuki.mycanlendar.domain.ReminderPlanBuilder
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AndroidReminderScheduler(
    context: Context,
    private val database: CalendarDatabase,
) : ReminderRescheduler {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val mutex = Mutex()

    override suspend fun rescheduleAll() {
        mutex.withLock {
            val (events, exceptionEntities) = database.withTransaction {
                database.calendarDao().getEvents() to database.calendarDao().getExceptions()
            }
            val exceptions = exceptionEntities.mapTo(mutableSetOf()) {
                OccurrenceKey(it.eventId, it.occurrenceDateEpochDay)
            }
            val plan = ReminderPlanBuilder.build(
                events = events,
                exceptions = exceptions,
                nowMillis = System.currentTimeMillis(),
                zone = ZoneId.systemDefault(),
            )

            withContext(Dispatchers.IO) {
                val alarmManager = appContext.getSystemService(AlarmManager::class.java)
                val previousKeys = preferences.getStringSet(KEY_SCHEDULED_KEYS, emptySet())
                    ?.toSet()
                    .orEmpty()
                for (key in previousKeys) {
                    runCatching { ReminderAlarmIntents.cancel(appContext, alarmManager, key) }
                }

                val newKeys = mutableSetOf<String>()
                for (item in plan) {
                    val scheduled = runCatching {
                        val pendingIntent = ReminderAlarmIntents.pendingIntent(appContext, item)
                        if (alarmManager.canScheduleExactAlarms()) {
                            alarmManager.setExactAndAllowWhileIdle(
                                AlarmManager.RTC_WAKEUP,
                                item.triggerAtMillis,
                                pendingIntent,
                            )
                        } else {
                            alarmManager.setAndAllowWhileIdle(
                                AlarmManager.RTC_WAKEUP,
                                item.triggerAtMillis,
                                pendingIntent,
                            )
                        }
                    }.onFailure {
                        Log.w(TAG, "Could not schedule reminder ${item.scheduleKey}", it)
                    }.isSuccess
                    if (scheduled) newKeys += item.scheduleKey
                }
                preferences.edit().putStringSet(KEY_SCHEDULED_KEYS, newKeys).commit()
            }
        }
    }

    private companion object {
        const val TAG = "ReminderScheduler"
        const val PREFERENCES_NAME = "scheduled_reminders"
        const val KEY_SCHEDULED_KEYS = "scheduled_keys"
    }
}

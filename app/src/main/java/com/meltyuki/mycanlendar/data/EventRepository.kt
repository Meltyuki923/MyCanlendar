package com.meltyuki.mycanlendar.data

import android.util.Log
import androidx.room.withTransaction
import com.meltyuki.mycanlendar.domain.CalendarData
import com.meltyuki.mycanlendar.domain.EventDraft
import com.meltyuki.mycanlendar.domain.OccurrenceKey
import com.meltyuki.mycanlendar.domain.RecurrenceType
import com.meltyuki.mycanlendar.domain.recurrence
import com.meltyuki.mycanlendar.reminders.ReminderRescheduler
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class EventRepository(
    private val database: CalendarDatabase,
    private val scheduler: ReminderRescheduler,
) {
    private val dao = database.calendarDao()

    fun observeCalendar(): Flow<CalendarData> = combine(
        dao.observeEvents(),
        dao.observeExceptions(),
    ) { events, exceptions ->
        CalendarData(
            events = events,
            exceptions = exceptions.mapTo(mutableSetOf()) {
                OccurrenceKey(it.eventId, it.occurrenceDateEpochDay)
            },
        )
    }

    suspend fun createEvent(draft: EventDraft, zone: ZoneId): Long {
        val cleanDraft = draft.copy(id = null, seriesId = null)
        val id = database.withTransaction {
            cleanDraft.toEventEntity(zone = zone, id = 0, seriesId = null).let { event ->
                val newId = dao.insertEvent(event)
                dao.insertReminders(cleanDraft.toReminderEntities(newId))
                newId
            }
        }
        rescheduleQuietly()
        return id
    }

    suspend fun updateSeries(draft: EventDraft, zone: ZoneId) {
        val id = requireNotNull(draft.id) { "Cannot update an event without an id" }
        val entity = draft.toEventEntity(zone = zone, id = id, seriesId = draft.seriesId)
        database.withTransaction {
            dao.updateEvent(entity)
            dao.deleteReminders(id)
            dao.insertReminders(draft.toReminderEntities(id))
        }
        rescheduleQuietly()
    }

    suspend fun editOccurrence(
        masterId: Long,
        occurrenceDate: LocalDate,
        draft: EventDraft,
        zone: ZoneId,
    ): Long {
        val master = requireNotNull(dao.getEvent(masterId)) { "Repeating event no longer exists" }
        require(master.recurrence() != RecurrenceType.NONE) { "Event is not repeating" }
        val overrideDraft = draft.copy(
            id = null,
            seriesId = masterId,
            recurrenceType = RecurrenceType.NONE,
            recurrenceUntil = null,
        )
        val newId = database.withTransaction {
            dao.insertException(
                RecurrenceExceptionEntity(
                    eventId = masterId,
                    occurrenceDateEpochDay = occurrenceDate.toEpochDay(),
                ),
            )
            val id = dao.insertEvent(overrideDraft.toEventEntity(zone = zone, id = 0, seriesId = masterId))
            dao.insertReminders(overrideDraft.toReminderEntities(id))
            id
        }
        rescheduleQuietly()
        return newId
    }

    suspend fun deleteOccurrence(masterId: Long, occurrenceDate: LocalDate) {
        dao.insertException(
            RecurrenceExceptionEntity(
                eventId = masterId,
                occurrenceDateEpochDay = occurrenceDate.toEpochDay(),
            ),
        )
        rescheduleQuietly()
    }

    suspend fun deleteSeries(masterId: Long) {
        database.withTransaction {
            val overrideIds = dao.getSeriesOverrideIds(masterId)
            if (overrideIds.isNotEmpty()) dao.deleteEvents(overrideIds)
            dao.deleteEvent(masterId)
        }
        rescheduleQuietly()
    }

    suspend fun deleteEvent(id: Long) {
        dao.deleteEvent(id)
        rescheduleQuietly()
    }

    suspend fun rescheduleAll() {
        rescheduleQuietly()
    }

    private suspend fun rescheduleQuietly() {
        runCatching { scheduler.rescheduleAll() }
            .onFailure { Log.w(TAG, "Could not reschedule reminders", it) }
    }

    private companion object {
        const val TAG = "EventRepository"
    }
}

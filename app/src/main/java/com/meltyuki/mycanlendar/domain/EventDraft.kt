package com.meltyuki.mycanlendar.domain

import com.meltyuki.mycanlendar.data.EventEntity
import com.meltyuki.mycanlendar.data.EventWithReminders
import com.meltyuki.mycanlendar.data.ReminderEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

enum class DraftError {
    EMPTY_TITLE,
    INVALID_END_TIME,
    INVALID_END_DATE,
    INVALID_RECURRENCE_UNTIL,
    INVALID_REMINDER,
}

sealed interface ReminderDraft {
    val isValid: Boolean

    data class Timed(val minutesBefore: Int) : ReminderDraft {
        override val isValid: Boolean
            get() = minutesBefore in 0..MAX_TIMED_REMINDER_MINUTES
    }

    data class AllDay(
        val daysBefore: Int,
        val minuteOfDay: Int = DEFAULT_ALL_DAY_MINUTE,
    ) : ReminderDraft {
        override val isValid: Boolean
            get() = daysBefore in 0..MAX_ALL_DAY_REMINDER_DAYS && minuteOfDay in 0 until MINUTES_PER_DAY
    }

    companion object {
        const val DEFAULT_TIMED_MINUTES_BEFORE = 15
        const val DEFAULT_ALL_DAY_MINUTE = 9 * 60
        const val MAX_TIMED_REMINDER_MINUTES = 7 * 24 * 60
        const val MAX_ALL_DAY_REMINDER_DAYS = 30
        const val MINUTES_PER_DAY = 24 * 60

        fun defaultFor(isAllDay: Boolean): ReminderDraft =
            if (isAllDay) AllDay(daysBefore = 0) else Timed(DEFAULT_TIMED_MINUTES_BEFORE)
    }
}

data class EventDraft(
    val id: Long? = null,
    val seriesId: Long? = null,
    val title: String = "",
    val isAllDay: Boolean = false,
    val startDate: LocalDate,
    val startTime: LocalTime,
    val endDate: LocalDate,
    val endTime: LocalTime,
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val recurrenceUntil: LocalDate? = null,
    val reminders: List<ReminderDraft> = emptyList(),
) {
    fun validationError(): DraftError? {
        if (title.isBlank()) return DraftError.EMPTY_TITLE

        if (isAllDay) {
            if (endDate.isBefore(startDate)) return DraftError.INVALID_END_DATE
        } else {
            val start = LocalDateTime.of(startDate, startTime)
            val end = LocalDateTime.of(endDate, endTime)
            if (!end.isAfter(start)) return DraftError.INVALID_END_TIME
        }

        if (recurrenceType != RecurrenceType.NONE) {
            val until = recurrenceUntil
            if (until != null && until.isBefore(startDate)) return DraftError.INVALID_RECURRENCE_UNTIL
        }

        val reminderTypeMatches = reminders.all { reminder ->
            when (reminder) {
                is ReminderDraft.Timed -> !isAllDay
                is ReminderDraft.AllDay -> isAllDay
            }
        }
        if (!reminderTypeMatches || reminders.any { !it.isValid }) return DraftError.INVALID_REMINDER

        return null
    }

    fun toEventEntity(
        zone: ZoneId,
        id: Long = this.id ?: 0,
        seriesId: Long? = this.seriesId,
    ): EventEntity {
        require(validationError() == null) { "Invalid event draft: ${validationError()}" }

        return if (isAllDay) {
            EventEntity(
                id = id,
                title = title.trim(),
                isAllDay = true,
                startDate = startDate.toEpochDay(),
                endDate = endDate.toEpochDay(),
                recurrenceType = recurrenceType.name,
                recurrenceUntil = recurrenceUntil?.takeIf { recurrenceType != RecurrenceType.NONE }?.toEpochDay(),
                seriesId = seriesId,
            )
        } else {
            val startInstant = LocalDateTime.of(startDate, startTime).atZone(zone).toInstant().toEpochMilli()
            val endInstant = LocalDateTime.of(endDate, endTime).atZone(zone).toInstant().toEpochMilli()
            EventEntity(
                id = id,
                title = title.trim(),
                isAllDay = false,
                startAt = startInstant,
                endAt = endInstant,
                recurrenceType = recurrenceType.name,
                recurrenceUntil = recurrenceUntil?.takeIf { recurrenceType != RecurrenceType.NONE }?.toEpochDay(),
                seriesId = seriesId,
            )
        }
    }

    fun toReminderEntities(eventId: Long): List<ReminderEntity> = reminders.map { reminder ->
        when (reminder) {
            is ReminderDraft.Timed -> ReminderEntity(
                eventId = eventId,
                minutesBefore = reminder.minutesBefore,
            )

            is ReminderDraft.AllDay -> ReminderEntity(
                eventId = eventId,
                daysBefore = reminder.daysBefore,
                minuteOfDay = reminder.minuteOfDay,
            )
        }
    }
}

fun EventEntity.recurrence(): RecurrenceType = RecurrenceType.fromStored(recurrenceType)

fun EventWithReminders.toDraft(zone: ZoneId): EventDraft {
    val draftReminders = reminders.map { reminder ->
        if (event.isAllDay) {
            ReminderDraft.AllDay(
                daysBefore = reminder.daysBefore,
                minuteOfDay = reminder.minuteOfDay,
            )
        } else {
            ReminderDraft.Timed(minutesBefore = reminder.minutesBefore)
        }
    }

    return if (event.isAllDay) {
        EventDraft(
            id = event.id,
            seriesId = event.seriesId,
            title = event.title,
            isAllDay = true,
            startDate = LocalDate.ofEpochDay(requireNotNull(event.startDate)),
            startTime = LocalTime.of(9, 0),
            endDate = LocalDate.ofEpochDay(requireNotNull(event.endDate)),
            endTime = LocalTime.of(10, 0),
            recurrenceType = event.recurrence(),
            recurrenceUntil = event.recurrenceUntil?.let(LocalDate::ofEpochDay),
            reminders = draftReminders,
        )
    } else {
        val start = Instant.ofEpochMilli(requireNotNull(event.startAt)).atZone(zone)
        val end = Instant.ofEpochMilli(requireNotNull(event.endAt)).atZone(zone)
        EventDraft(
            id = event.id,
            seriesId = event.seriesId,
            title = event.title,
            isAllDay = false,
            startDate = start.toLocalDate(),
            startTime = start.toLocalTime(),
            endDate = end.toLocalDate(),
            endTime = end.toLocalTime(),
            recurrenceType = event.recurrence(),
            recurrenceUntil = event.recurrenceUntil?.let(LocalDate::ofEpochDay),
            reminders = draftReminders,
        )
    }
}

fun Occurrence.toDraft(zone: ZoneId): EventDraft {
    val draftReminders = reminders.map { reminder ->
        if (event.isAllDay) {
            ReminderDraft.AllDay(
                daysBefore = reminder.daysBefore,
                minuteOfDay = reminder.minuteOfDay,
            )
        } else {
            ReminderDraft.Timed(minutesBefore = reminder.minutesBefore)
        }
    }

    return if (event.isAllDay) {
        EventDraft(
            id = null,
            seriesId = event.id,
            title = event.title,
            isAllDay = true,
            startDate = occurrenceDate,
            startTime = LocalTime.of(9, 0),
            endDate = requireNotNull(allDayEndDate),
            endTime = LocalTime.of(10, 0),
            reminders = draftReminders,
        )
    } else {
        val start = requireNotNull(startInstant).atZone(zone)
        val end = requireNotNull(endInstant).atZone(zone)
        EventDraft(
            id = null,
            seriesId = event.id,
            title = event.title,
            isAllDay = false,
            startDate = start.toLocalDate(),
            startTime = start.toLocalTime(),
            endDate = end.toLocalDate(),
            endTime = end.toLocalTime(),
            reminders = draftReminders,
        )
    }
}

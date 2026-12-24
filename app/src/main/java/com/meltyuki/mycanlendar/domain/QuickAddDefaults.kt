package com.meltyuki.mycanlendar.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Defaults for the quick-add form.
 *
 * For today, "next full hour" can cross midnight (for example at 23:30); in that
 * case the start date moves to the next day so the default is never in the past.
 * For a date the user explicitly selected in the calendar, keep that date and
 * use the next full hour's time-of-day.
 */
fun quickAddStart(baseDate: LocalDate, now: ZonedDateTime): LocalDateTime {
    val nextFullHour = now.toLocalDateTime().truncatedTo(ChronoUnit.HOURS).plusHours(1)
    return if (baseDate == now.toLocalDate()) {
        nextFullHour
    } else {
        LocalDateTime.of(baseDate, nextFullHour.toLocalTime())
    }
}

fun newEventDraft(baseDate: LocalDate, now: ZonedDateTime): EventDraft {
    val start = quickAddStart(baseDate, now)
    val end = start.plusHours(1)
    return EventDraft(
        startDate = start.toLocalDate(),
        startTime = start.toLocalTime(),
        endDate = end.toLocalDate(),
        endTime = end.toLocalTime(),
        reminders = listOf(ReminderDraft.Timed(ReminderDraft.DEFAULT_TIMED_MINUTES_BEFORE)),
    )
}

package com.meltyuki.mycanlendar.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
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

/**
 * Detailed new-todo defaults: keep the timed next-full-hour start, but start
 * with an empty reminder list. Reminders are added explicitly by the user.
 */
fun newDetailedTodoDraft(
    baseDate: LocalDate,
    now: ZonedDateTime,
    title: String = "",
): EventDraft = newEventDraft(baseDate = baseDate, now = now).copy(
    title = title.trim(),
    reminders = emptyList(),
)

/**
 * The shortest new-todo path: a title and one date, stored as a single-day
 * all-day schedule with no reminder.
 */
fun newSimpleTodoDraft(date: LocalDate, title: String): EventDraft = EventDraft(
    title = title.trim(),
    isAllDay = true,
    startDate = date,
    startTime = LocalTime.of(9, 0),
    endDate = date,
    endTime = LocalTime.of(10, 0),
    reminders = emptyList(),
)

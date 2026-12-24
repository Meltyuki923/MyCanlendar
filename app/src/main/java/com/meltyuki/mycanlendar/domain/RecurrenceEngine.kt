package com.meltyuki.mycanlendar.domain

import com.meltyuki.mycanlendar.data.EventWithReminders
import com.meltyuki.mycanlendar.data.ReminderEntity
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class Occurrence(
    val event: com.meltyuki.mycanlendar.data.EventEntity,
    val reminders: List<ReminderEntity>,
    /** The date identifying this occurrence inside its series (the candidate date). */
    val occurrenceDate: LocalDate,
    /** The local date on which this occurrence is shown. */
    val displayStartDate: LocalDate,
    val startInstant: Instant? = null,
    val endInstant: Instant? = null,
    /** Inclusive final day for an all-day event, including multi-day occurrences. */
    val allDayEndDate: LocalDate? = null,
) {
    val isAllDay: Boolean get() = event.isAllDay

    fun covers(date: LocalDate): Boolean =
        if (isAllDay) {
            val end = allDayEndDate ?: return false
            !date.isBefore(occurrenceDate) && !date.isAfter(end)
        } else {
            displayStartDate == date
        }
}

object RecurrenceEngine {
    private val occurrenceOrder = compareBy<Occurrence>(
        { if (it.isAllDay) 0 else 1 },
        { if (it.isAllDay) it.occurrenceDate.toEpochDay() else it.startInstant?.toEpochMilli() ?: 0L },
        { it.event.id },
    )

    fun occurrencesInRange(
        events: List<EventWithReminders>,
        exceptions: Set<OccurrenceKey>,
        from: LocalDate,
        toInclusive: LocalDate,
        zone: ZoneId,
    ): List<Occurrence> {
        if (toInclusive.isBefore(from)) return emptyList()
        val result = mutableListOf<Occurrence>()

        for (item in events) {
            val event = item.event
            if (event.isAllDay) {
                val baseStart = event.startDate?.let(LocalDate::ofEpochDay) ?: continue
                val baseEnd = event.endDate?.let(LocalDate::ofEpochDay) ?: continue
                val spanDays = ChronoUnit.DAYS.between(baseStart, baseEnd).coerceAtLeast(0)
                val recurrence = event.recurrence()
                val until = event.recurrenceUntil?.let(LocalDate::ofEpochDay)
                val candidates = if (recurrence == RecurrenceType.NONE) {
                    listOf(baseStart)
                } else {
                    generateOccurrenceDates(
                        baseStart = baseStart,
                        type = recurrence,
                        until = until,
                        from = from.minusDays(spanDays),
                        to = toInclusive,
                    )
                }

                for (candidate in candidates) {
                    val endDate = candidate.plusDays(spanDays)
                    if (candidate.isAfter(toInclusive) || endDate.isBefore(from)) continue
                    if (OccurrenceKey(event.id, candidate.toEpochDay()) in exceptions) continue
                    result += Occurrence(
                        event = event,
                        reminders = item.reminders,
                        occurrenceDate = candidate,
                        displayStartDate = candidate,
                        allDayEndDate = endDate,
                    )
                }
            } else {
                val startMillis = event.startAt ?: continue
                val endMillis = event.endAt ?: continue
                val baseStart = Instant.ofEpochMilli(startMillis).atZone(zone)
                val baseDate = baseStart.toLocalDate()
                val startTime = baseStart.toLocalTime()
                val durationMillis = (endMillis - startMillis).coerceAtLeast(1)
                val recurrence = event.recurrence()
                val until = event.recurrenceUntil?.let(LocalDate::ofEpochDay)
                // A time-zone rule can move an instant across midnight, so inspect one
                // extra candidate day on each side and filter using the displayed date.
                val candidates = if (recurrence == RecurrenceType.NONE) {
                    listOf(baseDate)
                } else {
                    generateOccurrenceDates(
                        baseStart = baseDate,
                        type = recurrence,
                        until = until,
                        from = from.minusDays(1),
                        to = toInclusive.plusDays(1),
                    )
                }

                for (candidate in candidates) {
                    val startInstant = candidate.atTime(startTime).atZone(zone).toInstant()
                    val displayDate = startInstant.atZone(zone).toLocalDate()
                    if (displayDate.isBefore(from) || displayDate.isAfter(toInclusive)) continue
                    if (OccurrenceKey(event.id, candidate.toEpochDay()) in exceptions) continue
                    val endInstant = startInstant.plusMillis(durationMillis)
                    result += Occurrence(
                        event = event,
                        reminders = item.reminders,
                        occurrenceDate = candidate,
                        displayStartDate = displayDate,
                        startInstant = startInstant,
                        endInstant = endInstant,
                    )
                }
            }
        }

        return result.sortedWith(occurrenceOrder)
    }

    fun occurrencesOnDay(
        events: List<EventWithReminders>,
        exceptions: Set<OccurrenceKey>,
        date: LocalDate,
        zone: ZoneId,
    ): List<Occurrence> = occurrencesInRange(
        events = events,
        exceptions = exceptions,
        from = date,
        toInclusive = date,
        zone = zone,
    ).filter { it.covers(date) }.sortedWith(occurrenceOrder)

    /**
     * Returns every calendar date in the range that has at least one occurrence,
     * including each covered day of a multi-day all-day occurrence.
     */
    fun datesWithEvents(
        events: List<EventWithReminders>,
        exceptions: Set<OccurrenceKey>,
        from: LocalDate,
        toInclusive: LocalDate,
        zone: ZoneId,
    ): Set<LocalDate> {
        val dates = mutableSetOf<LocalDate>()
        for (occurrence in occurrencesInRange(events, exceptions, from, toInclusive, zone)) {
            if (occurrence.isAllDay) {
                var day = maxOf(occurrence.occurrenceDate, from)
                val last = minOf(occurrence.allDayEndDate ?: continue, toInclusive)
                while (!day.isAfter(last)) {
                    dates += day
                    day = day.plusDays(1)
                }
            } else if (!occurrence.displayStartDate.isBefore(from) && !occurrence.displayStartDate.isAfter(toInclusive)) {
                dates += occurrence.displayStartDate
            }
        }
        return dates
    }

    internal fun generateOccurrenceDates(
        baseStart: LocalDate,
        type: RecurrenceType,
        until: LocalDate?,
        from: LocalDate,
        to: LocalDate,
    ): List<LocalDate> {
        if (type == RecurrenceType.NONE) {
            return if (!baseStart.isBefore(from) && !baseStart.isAfter(to)) listOf(baseStart) else emptyList()
        }

        val lower = maxOf(baseStart, from)
        val upper = minOf(to, until ?: to)
        if (upper.isBefore(lower)) return emptyList()

        val dates = mutableListOf<LocalDate>()
        when (type) {
            RecurrenceType.NONE -> Unit

            RecurrenceType.DAILY -> {
                var day = lower
                while (!day.isAfter(upper)) {
                    dates += day
                    day = day.plusDays(1)
                }
            }

            RecurrenceType.WEEKLY -> {
                val daysSinceStart = ChronoUnit.DAYS.between(baseStart, lower)
                val offset = ((daysSinceStart + 6) / 7) * 7
                var day = baseStart.plusDays(offset)
                while (!day.isAfter(upper)) {
                    dates += day
                    day = day.plusWeeks(1)
                }
            }

            RecurrenceType.MONTHLY -> {
                var month = YearMonth.from(lower)
                val lastMonth = YearMonth.from(upper)
                while (!month.isAfter(lastMonth)) {
                    if (baseStart.dayOfMonth <= month.lengthOfMonth()) {
                        val day = month.atDay(baseStart.dayOfMonth)
                        if (day >= baseStart && day >= lower && day <= upper) {
                            dates += day
                        }
                    }
                    month = month.plusMonths(1)
                }
            }

            RecurrenceType.YEARLY -> {
                for (year in lower.year..upper.year) {
                    val day = try {
                        LocalDate.of(year, baseStart.monthValue, baseStart.dayOfMonth)
                    } catch (_: DateTimeException) {
                        continue
                    }
                    if (day >= baseStart && day >= lower && day <= upper) {
                        dates += day
                    }
                }
            }
        }
        return dates
    }
}

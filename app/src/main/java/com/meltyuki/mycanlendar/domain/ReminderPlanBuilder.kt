package com.meltyuki.mycanlendar.domain

import com.meltyuki.mycanlendar.data.EventWithReminders
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

data class ScheduledReminder(
    val reminderId: Long,
    val eventId: Long,
    val occurrenceDateEpochDay: Long,
    val triggerAtMillis: Long,
    val title: String,
    val isAllDay: Boolean,
    val notificationId: Int,
    val scheduleKey: String,
)

object ReminderPlanBuilder {
    const val DEFAULT_HORIZON_DAYS = 90L
    const val DEFAULT_MAX_ALARMS = 250

    fun build(
        events: List<EventWithReminders>,
        exceptions: Set<OccurrenceKey>,
        nowMillis: Long,
        zone: ZoneId,
        horizonDays: Long = DEFAULT_HORIZON_DAYS,
        maxAlarms: Int = DEFAULT_MAX_ALARMS,
    ): List<ScheduledReminder> {
        if (events.isEmpty() || maxAlarms <= 0) return emptyList()

        val now = Instant.ofEpochMilli(nowMillis)
        val today = now.atZone(zone).toLocalDate()
        val horizonEnd = now.plus(horizonDays, ChronoUnit.DAYS)
        val horizonEndMillis = horizonEnd.toEpochMilli()
        val horizonEndDate = horizonEnd.atZone(zone).toLocalDate()
        val maxLeadDays = events.asSequence()
            .flatMap { item ->
                item.reminders.asSequence().map { reminder ->
                    if (item.event.isAllDay) {
                        reminder.daysBefore
                    } else {
                        ceil(reminder.minutesBefore / ReminderDraft.MINUTES_PER_DAY.toDouble()).toInt()
                    }
                }
            }
            .maxOrNull()
            ?.plus(2)
            ?: 0

        val occurrences = RecurrenceEngine.occurrencesInRange(
            events = events,
            exceptions = exceptions,
            from = today.minusDays(1),
            toInclusive = horizonEndDate.plusDays(maxLeadDays.toLong()),
            zone = zone,
        )

        val triggers = mutableListOf<ScheduledReminder>()
        for (occurrence in occurrences) {
            for (reminder in occurrence.reminders) {
                val trigger = if (occurrence.isAllDay) {
                    val date = occurrence.occurrenceDate.minusDays(reminder.daysBefore.coerceAtLeast(0).toLong())
                    val minute = reminder.minuteOfDay.coerceIn(0, ReminderDraft.MINUTES_PER_DAY - 1)
                    val time = LocalTime.of(minute / 60, minute % 60)
                    date.atTime(time).atZone(zone).toInstant().toEpochMilli()
                } else {
                    val start = occurrence.startInstant ?: continue
                    start.toEpochMilli() - reminder.minutesBefore.coerceAtLeast(0) * 60_000L
                }

                if (trigger <= nowMillis || trigger > horizonEndMillis) continue

                val scheduleKey = "${reminder.id}:${occurrence.occurrenceDate.toEpochDay()}"
                triggers += ScheduledReminder(
                    reminderId = reminder.id,
                    eventId = occurrence.event.id,
                    occurrenceDateEpochDay = occurrence.occurrenceDate.toEpochDay(),
                    triggerAtMillis = trigger,
                    title = occurrence.event.title,
                    isAllDay = occurrence.isAllDay,
                    notificationId = scheduleKey.hashCode(),
                    scheduleKey = scheduleKey,
                )
            }
        }

        return triggers
            .sortedWith(
                compareBy<ScheduledReminder> { it.triggerAtMillis }
                    .thenBy { it.reminderId }
                    .thenBy { it.occurrenceDateEpochDay },
            )
            .distinctBy { it.scheduleKey }
            .take(maxAlarms)
    }
}

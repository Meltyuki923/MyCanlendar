package com.meltyuki.mycanlendar.domain

import com.meltyuki.mycanlendar.data.EventEntity
import com.meltyuki.mycanlendar.data.EventWithReminders
import com.meltyuki.mycanlendar.data.ReminderEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderPlanBuilderTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun timed(
        id: Long = 1,
        start: LocalDateTime,
        end: LocalDateTime = start.plusHours(1),
        recurrence: RecurrenceType = RecurrenceType.NONE,
        until: LocalDate? = null,
        seriesId: Long? = null,
        reminders: List<ReminderEntity> = emptyList(),
    ): EventWithReminders = EventWithReminders(
        event = EventEntity(
            id = id,
            title = "日程",
            isAllDay = false,
            startAt = start.atZone(zone).toInstant().toEpochMilli(),
            endAt = end.atZone(zone).toInstant().toEpochMilli(),
            recurrenceType = recurrence.name,
            recurrenceUntil = until?.toEpochDay(),
            seriesId = seriesId,
        ),
        reminders = reminders,
    )

    private fun allDay(
        id: Long = 1,
        start: LocalDate,
        end: LocalDate = start,
        until: LocalDate? = null,
        reminders: List<ReminderEntity> = emptyList(),
    ): EventWithReminders = EventWithReminders(
        event = EventEntity(
            id = id,
            title = "全天",
            isAllDay = true,
            startDate = start.toEpochDay(),
            endDate = end.toEpochDay(),
            recurrenceType = if (until == null) RecurrenceType.NONE.name else RecurrenceType.DAILY.name,
            recurrenceUntil = until?.toEpochDay(),
        ),
        reminders = reminders,
    )

    private fun reminder(
        id: Long,
        eventId: Long,
        minutesBefore: Int = 0,
        daysBefore: Int = 0,
        minuteOfDay: Int = 540,
    ) = ReminderEntity(
        id = id,
        eventId = eventId,
        minutesBefore = minutesBefore,
        daysBefore = daysBefore,
        minuteOfDay = minuteOfDay,
    )

    @Test
    fun timedReminderUsesMinutesBeforeStart() {
        val event = timed(
            start = LocalDateTime.of(2026, 12, 24, 10, 0),
            reminders = listOf(reminder(id = 7, eventId = 1, minutesBefore = 15)),
        )

        val plan = ReminderPlanBuilder.build(
            events = listOf(event),
            exceptions = emptySet(),
            nowMillis = at(2026, 12, 24, 8, 0),
            zone = zone,
        )

        assertEquals(1, plan.size)
        assertEquals(at(2026, 12, 24, 9, 45), plan.single().triggerAtMillis)
        assertEquals(7L, plan.single().reminderId)
    }

    @Test
    fun multipleRemindersAreScheduledInChronologicalOrder() {
        val event = timed(
            start = LocalDateTime.of(2026, 12, 24, 11, 0),
            reminders = listOf(
                reminder(id = 1, eventId = 1, minutesBefore = 15),
                reminder(id = 2, eventId = 1, minutesBefore = 60),
            ),
        )

        val plan = ReminderPlanBuilder.build(
            events = listOf(event),
            exceptions = emptySet(),
            nowMillis = at(2026, 12, 24, 9, 0),
            zone = zone,
        )

        assertEquals(listOf(2L, 1L), plan.map { it.reminderId })
        assertEquals(at(2026, 12, 24, 10, 0), plan[0].triggerAtMillis)
        assertEquals(at(2026, 12, 24, 10, 45), plan[1].triggerAtMillis)
    }

    @Test
    fun pastTriggersAreNotScheduled() {
        val event = timed(
            start = LocalDateTime.of(2026, 12, 24, 10, 0),
            reminders = listOf(reminder(id = 1, eventId = 1, minutesBefore = 15)),
        )

        val plan = ReminderPlanBuilder.build(
            events = listOf(event),
            exceptions = emptySet(),
            nowMillis = at(2026, 12, 24, 9, 50),
            zone = zone,
        )

        assertTrue(plan.isEmpty())
    }

    @Test
    fun dailyRecurrenceSchedulesEachOccurrenceAndHonoursUntil() {
        val event = timed(
            start = LocalDateTime.of(2026, 12, 24, 10, 0),
            recurrence = RecurrenceType.DAILY,
            until = LocalDate.of(2026, 12, 26),
            reminders = listOf(reminder(id = 1, eventId = 1, minutesBefore = 15)),
        )

        val plan = ReminderPlanBuilder.build(
            events = listOf(event),
            exceptions = emptySet(),
            nowMillis = at(2026, 12, 24, 9, 0),
            zone = zone,
        )

        assertEquals(
            listOf(
                at(2026, 12, 24, 9, 45),
                at(2026, 12, 25, 9, 45),
                at(2026, 12, 26, 9, 45),
            ),
            plan.map { it.triggerAtMillis },
        )
    }

    @Test
    fun allDayDefaultReminderFiresAtNineOnStartDate() {
        val event = allDay(
            start = LocalDate.of(2026, 12, 25),
            end = LocalDate.of(2026, 12, 27),
            reminders = listOf(reminder(id = 1, eventId = 1, daysBefore = 0, minuteOfDay = 540)),
        )

        val plan = ReminderPlanBuilder.build(
            events = listOf(event),
            exceptions = emptySet(),
            nowMillis = at(2026, 12, 24, 8, 0),
            zone = zone,
        )

        assertEquals(1, plan.size)
        assertEquals(at(2026, 12, 25, 9, 0), plan.single().triggerAtMillis)
        assertTrue(plan.single().isAllDay)
    }

    @Test
    fun allDayReminderCanFireOnAnEarlierDay() {
        val event = allDay(
            start = LocalDate.of(2026, 12, 25),
            reminders = listOf(reminder(id = 1, eventId = 1, daysBefore = 1, minuteOfDay = 540)),
        )

        val plan = ReminderPlanBuilder.build(
            events = listOf(event),
            exceptions = emptySet(),
            nowMillis = at(2026, 12, 24, 8, 0),
            zone = zone,
        )

        assertEquals(at(2026, 12, 24, 9, 0), plan.single().triggerAtMillis)
    }

    @Test
    fun exceptedOccurrenceHasNoReminder() {
        val event = timed(
            start = LocalDateTime.of(2026, 12, 24, 10, 0),
            recurrence = RecurrenceType.DAILY,
            until = LocalDate.of(2026, 12, 26),
            reminders = listOf(reminder(id = 1, eventId = 1, minutesBefore = 15)),
        )

        val plan = ReminderPlanBuilder.build(
            events = listOf(event),
            exceptions = setOf(OccurrenceKey(1, LocalDate.of(2026, 12, 25).toEpochDay())),
            nowMillis = at(2026, 12, 24, 9, 0),
            zone = zone,
        )

        assertEquals(
            listOf(at(2026, 12, 24, 9, 45), at(2026, 12, 26, 9, 45)),
            plan.map { it.triggerAtMillis },
        )
    }

    @Test
    fun singleOccurrenceOverrideGetsItsOwnReminderInsteadOfOriginal() {
        val master = timed(
            id = 1,
            start = LocalDateTime.of(2026, 12, 24, 10, 0),
            recurrence = RecurrenceType.DAILY,
            until = LocalDate.of(2026, 12, 26),
            reminders = listOf(reminder(id = 11, eventId = 1, minutesBefore = 15)),
        )
        val overrideEvent = timed(
            id = 2,
            start = LocalDateTime.of(2026, 12, 25, 12, 0),
            seriesId = 1,
            reminders = listOf(reminder(id = 22, eventId = 2, minutesBefore = 15)),
        )

        val plan = ReminderPlanBuilder.build(
            events = listOf(master, overrideEvent),
            exceptions = setOf(OccurrenceKey(1, LocalDate.of(2026, 12, 25).toEpochDay())),
            nowMillis = at(2026, 12, 24, 9, 0),
            zone = zone,
        )

        assertEquals(listOf(11L, 22L, 11L), plan.map { it.reminderId })
        assertEquals(
            listOf(
                at(2026, 12, 24, 9, 45),
                at(2026, 12, 25, 11, 45),
                at(2026, 12, 26, 9, 45),
            ),
            plan.map { it.triggerAtMillis },
        )
    }

    @Test
    fun planIsSortedAndCappedToMaximumNumberOfAlarms() {
        val event = timed(
            start = LocalDateTime.of(2026, 12, 24, 10, 0),
            recurrence = RecurrenceType.DAILY,
            reminders = listOf(reminder(id = 1, eventId = 1, minutesBefore = 15)),
        )

        val plan = ReminderPlanBuilder.build(
            events = listOf(event),
            exceptions = emptySet(),
            nowMillis = at(2026, 12, 24, 9, 0),
            zone = zone,
            horizonDays = 30,
            maxAlarms = 3,
        )

        assertEquals(3, plan.size)
        assertEquals(
            listOf(
                at(2026, 12, 24, 9, 45),
                at(2026, 12, 25, 9, 45),
                at(2026, 12, 26, 9, 45),
            ),
            plan.map { it.triggerAtMillis },
        )
    }

    @Test
    fun longLeadReminderForEventOutsideHorizonIsStillFound() {
        val event = timed(
            start = LocalDateTime.of(2027, 1, 4, 10, 0),
            reminders = listOf(reminder(id = 1, eventId = 1, minutesBefore = 7 * 24 * 60)),
        )

        val plan = ReminderPlanBuilder.build(
            events = listOf(event),
            exceptions = emptySet(),
            nowMillis = at(2026, 12, 28, 8, 0),
            zone = zone,
            horizonDays = 1,
        )

        assertEquals(1, plan.size)
        assertEquals(at(2026, 12, 28, 10, 0), plan.single().triggerAtMillis)
    }
}

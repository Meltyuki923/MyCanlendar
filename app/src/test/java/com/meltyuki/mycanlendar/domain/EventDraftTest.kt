package com.meltyuki.mycanlendar.domain

import com.meltyuki.mycanlendar.data.EventWithReminders
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventDraftTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun draft(
        title: String = "测试",
        isAllDay: Boolean = false,
        startDate: LocalDate = LocalDate.of(2026, 12, 24),
        startTime: LocalTime = LocalTime.of(9, 0),
        endDate: LocalDate = startDate,
        endTime: LocalTime = LocalTime.of(10, 0),
        recurrence: RecurrenceType = RecurrenceType.NONE,
        until: LocalDate? = null,
        reminders: List<ReminderDraft> = emptyList(),
    ) = EventDraft(
        title = title,
        isAllDay = isAllDay,
        startDate = startDate,
        startTime = startTime,
        endDate = endDate,
        endTime = endTime,
        recurrenceType = recurrence,
        recurrenceUntil = until,
        reminders = reminders,
    )

    @Test
    fun newDraftAtLateNightRollsStartIntoTomorrow() {
        val now = ZonedDateTime.of(2026, 12, 24, 23, 30, 0, 0, zone)

        val result = newEventDraft(baseDate = now.toLocalDate(), now = now)

        assertEquals(LocalDate.of(2026, 12, 25), result.startDate)
        assertEquals(LocalTime.of(0, 0), result.startTime)
        assertEquals(LocalDate.of(2026, 12, 25), result.endDate)
        assertEquals(LocalTime.of(1, 0), result.endTime)
        assertEquals(listOf<ReminderDraft>(ReminderDraft.Timed(15)), result.reminders)
    }

    @Test
    fun newDraftForFutureDateKeepsDateAndUsesNextFullHourTime() {
        val now = ZonedDateTime.of(2026, 12, 24, 10, 15, 0, 0, zone)
        val selectedDate = LocalDate.of(2026, 12, 30)

        val result = newEventDraft(baseDate = selectedDate, now = now)

        assertEquals(selectedDate, result.startDate)
        assertEquals(LocalTime.of(11, 0), result.startTime)
        assertEquals(selectedDate, result.endDate)
        assertEquals(LocalTime.of(12, 0), result.endTime)
    }

    @Test
    fun simpleTodoDraftIsSingleDayAllDayWithoutReminder() {
        val date = LocalDate.of(2026, 12, 25)

        val result = newSimpleTodoDraft(date = date, title = "  买牛奶  ")

        assertEquals("买牛奶", result.title)
        assertTrue(result.isAllDay)
        assertEquals(date, result.startDate)
        assertEquals(date, result.endDate)
        assertTrue(result.reminders.isEmpty())
        assertEquals(null, result.validationError())
        val entity = result.toEventEntity(zone)
        assertTrue(entity.isAllDay)
        assertEquals(null, entity.startAt)
        assertEquals(null, entity.endAt)
    }

    @Test
    fun detailedTodoDraftKeepsTimedDefaultsButStartsWithNoReminder() {
        val now = ZonedDateTime.of(2026, 12, 24, 10, 15, 0, 0, zone)
        val date = LocalDate.of(2026, 12, 25)

        val result = newDetailedTodoDraft(baseDate = date, now = now, title = "  读书  ")

        assertEquals("读书", result.title)
        assertFalse(result.isAllDay)
        assertEquals(date, result.startDate)
        assertEquals(LocalTime.of(11, 0), result.startTime)
        assertEquals(date, result.endDate)
        assertEquals(LocalTime.of(12, 0), result.endTime)
        assertTrue(result.reminders.isEmpty())
        assertEquals(null, result.validationError())
    }

    @Test
    fun validationRejectsEmptyTitleAndInvalidTimes() {
        assertEquals(DraftError.EMPTY_TITLE, draft(title = "   ").validationError())
        assertEquals(
            DraftError.INVALID_END_TIME,
            draft(startTime = LocalTime.of(10, 0), endTime = LocalTime.of(9, 0)).validationError(),
        )
        assertEquals(
            DraftError.INVALID_END_DATE,
            draft(
                isAllDay = true,
                startDate = LocalDate.of(2026, 12, 25),
                endDate = LocalDate.of(2026, 12, 24),
            ).validationError(),
        )
    }

    @Test
    fun validationRejectsInvalidRecurrenceEndAndMismatchedReminderType() {
        assertEquals(
            DraftError.INVALID_RECURRENCE_UNTIL,
            draft(
                recurrence = RecurrenceType.WEEKLY,
                until = LocalDate.of(2026, 12, 23),
            ).validationError(),
        )
        assertEquals(
            DraftError.INVALID_REMINDER,
            draft(
                isAllDay = true,
                reminders = listOf(ReminderDraft.Timed(15)),
            ).validationError(),
        )
        assertEquals(
            DraftError.INVALID_REMINDER,
            draft(
                reminders = listOf(ReminderDraft.Timed(10_081)),
            ).validationError(),
        )
    }

    @Test
    fun allDayDraftMapsInclusiveDatesAndRecurrenceToEntity() {
        val source = draft(
            title = "  旅行  ",
            isAllDay = true,
            startDate = LocalDate.of(2026, 12, 24),
            endDate = LocalDate.of(2026, 12, 26),
            recurrence = RecurrenceType.WEEKLY,
            until = LocalDate.of(2027, 2, 1),
            reminders = listOf(ReminderDraft.AllDay(daysBefore = 1)),
        )

        val entity = source.toEventEntity(zone)
        val reminders = source.toReminderEntities(entity.id)

        assertTrue(entity.isAllDay)
        assertEquals("旅行", entity.title)
        assertEquals(LocalDate.of(2026, 12, 24).toEpochDay(), entity.startDate)
        assertEquals(LocalDate.of(2026, 12, 26).toEpochDay(), entity.endDate)
        assertNull(entity.startAt)
        assertNull(entity.endAt)
        assertEquals("WEEKLY", entity.recurrenceType)
        assertEquals(LocalDate.of(2027, 2, 1).toEpochDay(), entity.recurrenceUntil)
        assertEquals(1, reminders.single().daysBefore)
        assertEquals(540, reminders.single().minuteOfDay)
    }

    @Test
    fun timedDraftRoundTripsThroughEntityAndReminderEntities() {
        val source = draft(
            title = "开会",
            startDate = LocalDate.of(2026, 12, 24),
            startTime = LocalTime.of(14, 30),
            endDate = LocalDate.of(2026, 12, 24),
            endTime = LocalTime.of(15, 45),
            recurrence = RecurrenceType.MONTHLY,
            until = LocalDate.of(2027, 6, 24),
            reminders = listOf(ReminderDraft.Timed(15), ReminderDraft.Timed(60)),
        )

        val entity = source.toEventEntity(zone).copy(id = 42)
        val reminderEntities = source.toReminderEntities(entity.id)
        val restored = EventWithReminders(entity, reminderEntities).toDraft(zone)

        assertEquals(source.copy(id = 42), restored)
        assertEquals(
            LocalDateTime.of(2026, 12, 24, 14, 30).atZone(zone).toInstant().toEpochMilli(),
            entity.startAt,
        )
        assertEquals(
            LocalDateTime.of(2026, 12, 24, 15, 45).atZone(zone).toInstant().toEpochMilli(),
            entity.endAt,
        )
    }
}

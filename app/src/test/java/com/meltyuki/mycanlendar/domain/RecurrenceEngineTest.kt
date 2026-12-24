package com.meltyuki.mycanlendar.domain

import com.meltyuki.mycanlendar.data.EventEntity
import com.meltyuki.mycanlendar.data.EventWithReminders
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurrenceEngineTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun timed(
        id: Long = 1,
        title: String = "日程",
        start: LocalDateTime,
        end: LocalDateTime = start.plusHours(1),
        recurrence: RecurrenceType = RecurrenceType.NONE,
        until: LocalDate? = null,
        seriesId: Long? = null,
    ): EventWithReminders = EventWithReminders(
        event = EventEntity(
            id = id,
            title = title,
            isAllDay = false,
            startAt = start.atZone(zone).toInstant().toEpochMilli(),
            endAt = end.atZone(zone).toInstant().toEpochMilli(),
            recurrenceType = recurrence.name,
            recurrenceUntil = until?.toEpochDay(),
            seriesId = seriesId,
        ),
    )

    private fun allDay(
        id: Long = 1,
        title: String = "全天",
        start: LocalDate,
        end: LocalDate = start,
        recurrence: RecurrenceType = RecurrenceType.NONE,
        until: LocalDate? = null,
        seriesId: Long? = null,
    ): EventWithReminders = EventWithReminders(
        event = EventEntity(
            id = id,
            title = title,
            isAllDay = true,
            startDate = start.toEpochDay(),
            endDate = end.toEpochDay(),
            recurrenceType = recurrence.name,
            recurrenceUntil = until?.toEpochDay(),
            seriesId = seriesId,
        ),
    )

    private fun day(year: Int, month: Int, day: Int): LocalDate = LocalDate.of(year, month, day)

    @Test
    fun singleTimedOccurrenceHasExpectedInstants() {
        val item = timed(start = LocalDateTime.of(2026, 12, 24, 9, 0))

        val occurrences = RecurrenceEngine.occurrencesOnDay(
            events = listOf(item),
            exceptions = emptySet(),
            date = day(2026, 12, 24),
            zone = zone,
        )

        assertEquals(1, occurrences.size)
        val start = occurrences.single().startInstant!!.atZone(zone)
        val end = occurrences.single().endInstant!!.atZone(zone)
        assertEquals(LocalDateTime.of(2026, 12, 24, 9, 0), start.toLocalDateTime())
        assertEquals(LocalDateTime.of(2026, 12, 24, 10, 0), end.toLocalDateTime())
    }

    @Test
    fun dailyRecurrenceIncludesUntilDateAndStopsAfterIt() {
        val item = timed(
            start = LocalDateTime.of(2026, 12, 24, 9, 0),
            recurrence = RecurrenceType.DAILY,
            until = day(2026, 12, 26),
        )

        val dates = RecurrenceEngine.datesWithEvents(
            events = listOf(item),
            exceptions = emptySet(),
            from = day(2026, 12, 23),
            toInclusive = day(2026, 12, 28),
            zone = zone,
        )

        assertEquals(
            setOf(day(2026, 12, 24), day(2026, 12, 25), day(2026, 12, 26)),
            dates,
        )
    }

    @Test
    fun weeklyRecurrenceSkipsOnlyTheExceptedOccurrence() {
        val item = timed(
            start = LocalDateTime.of(2026, 12, 24, 9, 0), // Thursday
            recurrence = RecurrenceType.WEEKLY,
            until = day(2027, 1, 14),
        )
        val exception = OccurrenceKey(1, day(2026, 12, 31).toEpochDay())

        val dates = RecurrenceEngine.datesWithEvents(
            events = listOf(item),
            exceptions = setOf(exception),
            from = day(2026, 12, 20),
            toInclusive = day(2027, 1, 20),
            zone = zone,
        )

        assertEquals(
            setOf(
                day(2026, 12, 24),
                day(2027, 1, 7),
                day(2027, 1, 14),
            ),
            dates,
        )
    }

    @Test
    fun monthlyRecurrenceSkipsMonthsWithoutTheStartDay() {
        val item = timed(
            start = LocalDateTime.of(2026, 1, 31, 9, 0),
            recurrence = RecurrenceType.MONTHLY,
            until = day(2026, 5, 31),
        )

        val dates = RecurrenceEngine.datesWithEvents(
            events = listOf(item),
            exceptions = emptySet(),
            from = day(2026, 1, 1),
            toInclusive = day(2026, 6, 30),
            zone = zone,
        )

        assertEquals(
            setOf(day(2026, 1, 31), day(2026, 3, 31), day(2026, 5, 31)),
            dates,
        )
    }

    @Test
    fun yearlyRecurrenceSkipsNonLeapYearsForFebruary29() {
        val item = timed(
            start = LocalDateTime.of(2024, 2, 29, 9, 0),
            recurrence = RecurrenceType.YEARLY,
            until = day(2032, 3, 1),
        )

        val dates = RecurrenceEngine.datesWithEvents(
            events = listOf(item),
            exceptions = emptySet(),
            from = day(2024, 1, 1),
            toInclusive = day(2032, 12, 31),
            zone = zone,
        )

        assertEquals(
            setOf(day(2024, 2, 29), day(2028, 2, 29), day(2032, 2, 29)),
            dates,
        )
    }

    @Test
    fun multiDayAllDayOccurrenceCoversEveryDayInRange() {
        val item = allDay(
            start = day(2026, 12, 30),
            end = day(2027, 1, 2),
        )

        for (date in listOf(day(2026, 12, 30), day(2026, 12, 31), day(2027, 1, 1), day(2027, 1, 2))) {
            val occurrences = RecurrenceEngine.occurrencesOnDay(
                events = listOf(item),
                exceptions = emptySet(),
                date = date,
                zone = zone,
            )
            assertEquals("Expected an occurrence on $date", 1, occurrences.size)
            assertEquals(day(2026, 12, 30), occurrences.single().occurrenceDate)
            assertEquals(day(2027, 1, 2), occurrences.single().allDayEndDate)
        }

        assertTrue(
            RecurrenceEngine.occurrencesOnDay(
                events = listOf(item),
                exceptions = emptySet(),
                date = day(2027, 1, 3),
                zone = zone,
            ).isEmpty(),
        )
    }

    @Test
    fun recurringMultiDayAllDayKeepsDurationAndIsVisibleOnOverlapDays() {
        val item = allDay(
            start = day(2026, 12, 30),
            end = day(2027, 1, 1),
            recurrence = RecurrenceType.DAILY,
            until = day(2026, 12, 31),
        )

        val onJanuarySecond = RecurrenceEngine.occurrencesOnDay(
            events = listOf(item),
            exceptions = emptySet(),
            date = day(2027, 1, 2),
            zone = zone,
        )

        assertEquals(1, onJanuarySecond.size)
        assertEquals(day(2026, 12, 31), onJanuarySecond.single().occurrenceDate)
        assertEquals(day(2027, 1, 2), onJanuarySecond.single().allDayEndDate)
    }

    @Test
    fun dayListPlacesAllDayEventsBeforeTimedEventsAndSortsByStart() {
        val late = timed(id = 1, start = LocalDateTime.of(2026, 12, 24, 18, 0))
        val allDayItem = allDay(id = 2, start = day(2026, 12, 24))
        val early = timed(id = 3, start = LocalDateTime.of(2026, 12, 24, 9, 0))

        val occurrences = RecurrenceEngine.occurrencesOnDay(
            events = listOf(late, allDayItem, early),
            exceptions = emptySet(),
            date = day(2026, 12, 24),
            zone = zone,
        )

        assertEquals(listOf(2L, 3L, 1L), occurrences.map { it.event.id })
    }

    @Test
    fun dailyRecurrenceAcrossDstKeepsLocalClockTime() {
        val newYork = ZoneId.of("America/New_York")
        val start = LocalDateTime.of(2026, 3, 7, 9, 0)
        val item = EventWithReminders(
            EventEntity(
                id = 1,
                title = "DST",
                isAllDay = false,
                startAt = start.atZone(newYork).toInstant().toEpochMilli(),
                endAt = start.plusHours(1).atZone(newYork).toInstant().toEpochMilli(),
                recurrenceType = RecurrenceType.DAILY.name,
            ),
        )

        val occurrences = RecurrenceEngine.occurrencesInRange(
            events = listOf(item),
            exceptions = emptySet(),
            from = day(2026, 3, 7),
            toInclusive = day(2026, 3, 9),
            zone = newYork,
        )

        assertEquals(3, occurrences.size)
        assertEquals(
            listOf(9, 9, 9),
            occurrences.map { it.startInstant!!.atZone(newYork).hour },
        )
        assertEquals(
            23L,
            Duration.between(occurrences[0].startInstant, occurrences[1].startInstant).toHours(),
        )
    }
}

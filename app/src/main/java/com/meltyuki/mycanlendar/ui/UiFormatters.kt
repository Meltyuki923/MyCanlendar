package com.meltyuki.mycanlendar.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.meltyuki.mycanlendar.R
import com.meltyuki.mycanlendar.domain.Occurrence
import com.meltyuki.mycanlendar.domain.RecurrenceType
import com.meltyuki.mycanlendar.domain.ReminderDraft
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val todayHeadingFormatter = DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.SIMPLIFIED_CHINESE)
private val monthDayFormatter = DateTimeFormatter.ofPattern("M月d日", Locale.SIMPLIFIED_CHINESE)
private val fieldDateFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.SIMPLIFIED_CHINESE)
private val weekdayFormatter = DateTimeFormatter.ofPattern("EEEE", Locale.SIMPLIFIED_CHINESE)

fun formatTodayHeading(date: LocalDate): String = date.format(todayHeadingFormatter)

fun formatMonthDay(date: LocalDate): String = date.format(monthDayFormatter)

fun formatFieldDate(date: LocalDate): String = date.format(fieldDateFormatter)

fun formatWeekday(date: LocalDate): String = date.format(weekdayFormatter)

fun formatPickerDate(date: LocalDate): String = "${date.year}年${date.monthValue}月${date.dayOfMonth}日"

fun formatYearMonth(month: YearMonth): String = "${month.year}年${month.monthValue}月"

fun formatTimeOfDay(minuteOfDay: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60)

@Composable
fun recurrenceTag(type: RecurrenceType): String? = when (type) {
    RecurrenceType.NONE -> null
    RecurrenceType.DAILY -> stringResource(R.string.recurrence_tag_daily)
    RecurrenceType.WEEKLY -> stringResource(R.string.recurrence_tag_weekly)
    RecurrenceType.MONTHLY -> stringResource(R.string.recurrence_tag_monthly)
    RecurrenceType.YEARLY -> stringResource(R.string.recurrence_tag_yearly)
}

@Composable
fun reminderLabel(reminder: ReminderDraft): String = when (reminder) {
    is ReminderDraft.Timed -> when (reminder.minutesBefore) {
        0 -> stringResource(R.string.reminder_on_time)
        60 -> stringResource(R.string.reminder_one_hour_before)
        else -> stringResource(R.string.reminder_minutes_before, reminder.minutesBefore)
    }

    is ReminderDraft.AllDay -> {
        if (reminder.daysBefore == 0) {
            stringResource(R.string.reminder_same_day)
        } else {
            stringResource(
                R.string.reminder_days_before_at,
                reminder.daysBefore,
                formatTimeOfDay(reminder.minuteOfDay),
            )
        }
    }
}

@Composable
fun occurrenceTimeText(occurrence: Occurrence, zone: ZoneId): String {
    if (occurrence.isAllDay) {
        val end = occurrence.allDayEndDate
        return if (end == null || end == occurrence.occurrenceDate) {
            stringResource(R.string.all_day)
        } else {
            stringResource(R.string.all_day_until, formatMonthDay(end))
        }
    }

    val start = requireNotNull(occurrence.startInstant).atZone(zone)
    val end = requireNotNull(occurrence.endInstant).atZone(zone)
    val startText = formatTimeOfDay(start.hour * 60 + start.minute)
    val endText = formatTimeOfDay(end.hour * 60 + end.minute)
    return if (start.toLocalDate() == end.toLocalDate()) {
        "$startText – $endText"
    } else {
        "$startText – ${formatMonthDay(end.toLocalDate())} $endText"
    }
}

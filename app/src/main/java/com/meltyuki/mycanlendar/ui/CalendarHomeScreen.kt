package com.meltyuki.mycanlendar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kizitonwose.calendar.compose.HorizontalCalendar
import com.kizitonwose.calendar.compose.rememberCalendarState
import com.kizitonwose.calendar.core.CalendarDay
import com.kizitonwose.calendar.core.DayPosition
import com.kizitonwose.calendar.core.daysOfWeek
import com.meltyuki.mycanlendar.R
import com.meltyuki.mycanlendar.domain.CalendarData
import com.meltyuki.mycanlendar.domain.Occurrence
import com.meltyuki.mycanlendar.domain.RecurrenceEngine
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun CalendarHomeScreen(
    data: CalendarData,
    today: LocalDate,
    selectedDate: LocalDate,
    zone: ZoneId,
    onSelectDate: (LocalDate) -> Unit,
    onOccurrenceClick: (Occurrence) -> Unit,
    onDeleteRequest: (Occurrence) -> Unit,
    onNewTodoForDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val anchorMonth = remember(today) { YearMonth.from(today) }
    val startMonth = remember(anchorMonth) { anchorMonth.minusMonths(120) }
    val endMonth = remember(anchorMonth) { anchorMonth.plusMonths(120) }
    val daysOfWeek = remember { daysOfWeek(DayOfWeek.MONDAY) }
    val state = rememberCalendarState(
        startMonth = startMonth,
        endMonth = endMonth,
        firstVisibleMonth = YearMonth.from(selectedDate),
        firstDayOfWeek = daysOfWeek.first(),
    )
    // Read the calendar state's derived value directly. Caching it in remember {}
    // would keep a reference to an older state instance after rememberCalendarState
    // is recreated with a new firstVisibleMonth.
    val visibleMonth = state.firstVisibleMonth.yearMonth
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(visibleMonth) {
        if (YearMonth.from(selectedDate) != visibleMonth) {
            val day = minOf(selectedDate.dayOfMonth, visibleMonth.lengthOfMonth())
            onSelectDate(visibleMonth.atDay(day))
        }
    }

    val datesWithEvents = remember(data, visibleMonth, zone) {
        RecurrenceEngine.datesWithEvents(
            events = data.events,
            exceptions = data.exceptions,
            from = visibleMonth.atDay(1),
            toInclusive = visibleMonth.atEndOfMonth(),
            zone = zone,
        )
    }
    val occurrences = remember(data, selectedDate, zone) {
        RecurrenceEngine.occurrencesOnDay(
            events = data.events,
            exceptions = data.exceptions,
            date = selectedDate,
            zone = zone,
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item(key = "date-header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 14.dp, top = 8.dp, bottom = 2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = {
                            onSelectDate(today)
                            coroutineScope.launch { state.scrollToMonth(YearMonth.from(today)) }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(stringResource(R.string.back_to_today))
                    }
                }
                Text(
                    text = formatPickerDate(selectedDate),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatWeekday(selectedDate),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = stringResource(R.string.events_count, occurrences.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "weekday-header") {
            WeekdayHeader(daysOfWeek = daysOfWeek)
        }

        item(key = "month-calendar") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            ) {
                HorizontalCalendar(
                    state = state,
                    calendarScrollPaged = true,
                    dayContent = { day ->
                        MonthDay(
                            day = day,
                            isSelected = day.date == selectedDate && day.position == DayPosition.MonthDate,
                            isToday = day.date == today,
                            hasEvents = day.position == DayPosition.MonthDate && day.date in datesWithEvents,
                            onClick = { onSelectDate(day.date) },
                            onDoubleClick = {
                                onSelectDate(day.date)
                                onNewTodoForDate(day.date)
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item(key = "permission-banner") {
            ReminderPermissionBanner(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
            )
        }

        if (occurrences.isEmpty()) {
            item(key = "empty-day") {
                EmptyEventsState(
                    title = stringResource(R.string.day_empty_title),
                    message = stringResource(R.string.day_empty_message),
                    modifier = Modifier.padding(top = 16.dp, bottom = 12.dp),
                )
            }
        } else {
            items(
                items = occurrences,
                key = { occurrence ->
                    "event:${occurrence.event.id}:${occurrence.occurrenceDate.toEpochDay()}"
                },
            ) { occurrence ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 5.dp),
                ) {
                    SwipeToDeleteEventCard(
                        occurrence = occurrence,
                        zone = zone,
                        onClick = { onOccurrenceClick(occurrence) },
                        onDeleteRequest = { onDeleteRequest(occurrence) },
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekdayHeader(daysOfWeek: List<DayOfWeek>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
    ) {
        for (dayOfWeek in daysOfWeek) {
            Text(
                text = dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.SIMPLIFIED_CHINESE),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MonthDay(
    day: CalendarDay,
    isSelected: Boolean,
    isToday: Boolean,
    hasEvents: Boolean,
    onClick: () -> Unit,
    onDoubleClick: () -> Unit,
) {
    if (day.position != DayPosition.MonthDate) {
        // Keep the grid cell so weekday columns stay aligned, but do not show
        // dates from the previous or next month.
        Box(modifier = Modifier.aspectRatio(1f).padding(3.dp))
        return
    }

    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        hasEvents -> MaterialTheme.colorScheme.onPrimaryContainer
        isToday -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val background = when {
        isSelected -> MaterialTheme.colorScheme.primary
        hasEvents -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
        else -> Color.Transparent
    }
    val borderModifier = if (isToday && !isSelected) {
        Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .padding(3.dp)
            .clip(CircleShape)
            .background(background)
            .then(borderModifier)
            .combinedClickable(
                onClick = onClick,
                onDoubleClick = onDoubleClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = day.date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
                fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
            )
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            !hasEvents -> Color.Transparent
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.primary
                        },
                    ),
            )
        }
    }
}

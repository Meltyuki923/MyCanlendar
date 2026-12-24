package com.meltyuki.mycanlendar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CalendarHomeScreen(
    data: CalendarData,
    today: LocalDate,
    selectedDate: LocalDate,
    zone: ZoneId,
    onSelectDate: (LocalDate) -> Unit,
    onOccurrenceClick: (Occurrence) -> Unit,
    onQuickAdd: suspend (String) -> Boolean,
    onOpenNewDetails: (String) -> Unit,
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
    val focusManager = LocalFocusManager.current
    val quickFocusRequester = remember { FocusRequester() }
    var quickTitle by rememberSaveable { mutableStateOf("") }
    var isQuickSaving by remember { mutableStateOf(false) }
    var focusRequest by remember { mutableIntStateOf(0) }

    LaunchedEffect(visibleMonth) {
        if (YearMonth.from(selectedDate) != visibleMonth) {
            val day = minOf(selectedDate.dayOfMonth, visibleMonth.lengthOfMonth())
            onSelectDate(visibleMonth.atDay(day))
        }
    }

    LaunchedEffect(selectedDate) {
        quickTitle = ""
    }

    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) {
            delay(90)
            runCatching { quickFocusRequester.requestFocus() }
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

    fun submitQuickAdd() {
        val text = quickTitle.trim()
        if (text.isEmpty() || isQuickSaving) return
        isQuickSaving = true
        coroutineScope.launch {
            val saved = try {
                onQuickAdd(text)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
            isQuickSaving = false
            if (saved) quickTitle = ""
        }
    }

    fun openDetails() {
        val typedTitle = quickTitle.trim()
        quickTitle = ""
        focusManager.clearFocus()
        onOpenNewDetails(typedTitle)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item(key = "month-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 14.dp, top = 22.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatYearMonth(visibleMonth),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                TextButton(
                    onClick = {
                        focusManager.clearFocus()
                        onSelectDate(today)
                        coroutineScope.launch { state.scrollToMonth(YearMonth.from(today)) }
                    },
                ) {
                    Text(stringResource(R.string.back_to_today))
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
                            onClick = {
                                onSelectDate(day.date)
                                focusRequest += 1
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item(key = "selected-day-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatTodayHeading(selectedDate),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.events_count, occurrences.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "quick-add") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = quickTitle,
                        onValueChange = { quickTitle = it },
                        modifier = Modifier.weight(1f).focusRequester(quickFocusRequester),
                        placeholder = {
                            Text(stringResource(R.string.quick_add_placeholder, formatMonthDay(selectedDate)))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitQuickAdd() }),
                    )
                    Button(
                        onClick = ::submitQuickAdd,
                        enabled = quickTitle.isNotBlank() && !isQuickSaving,
                        modifier = Modifier.height(56.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    ) {
                        if (isQuickSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text(stringResource(R.string.quick_add_save))
                        }
                    }
                }
                TextButton(
                    onClick = ::openDetails,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(stringResource(R.string.quick_add_details))
                }
            }
        }

        item(key = "permission-banner") {
            ReminderPermissionBanner(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }

        if (occurrences.isEmpty()) {
            item(key = "empty-day") {
                EmptyEventsState(
                    title = stringResource(R.string.day_empty_title),
                    message = stringResource(R.string.day_empty_message),
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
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
                    EventCard(
                        occurrence = occurrence,
                        zone = zone,
                        onClick = { onOccurrenceClick(occurrence) },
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

@Composable
private fun MonthDay(
    day: CalendarDay,
    isSelected: Boolean,
    isToday: Boolean,
    hasEvents: Boolean,
    onClick: () -> Unit,
) {
    val inMonth = day.position == DayPosition.MonthDate
    val textColor = when {
        !inMonth -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
        isSelected -> MaterialTheme.colorScheme.onPrimary
        hasEvents -> MaterialTheme.colorScheme.onPrimaryContainer
        isToday -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val background = when {
        isSelected -> MaterialTheme.colorScheme.primary
        inMonth && hasEvents -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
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
            .clickable(enabled = inMonth, onClick = onClick),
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
                            !inMonth || !hasEvents -> Color.Transparent
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.primary
                        },
                    ),
            )
        }
    }
}

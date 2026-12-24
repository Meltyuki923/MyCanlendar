package com.meltyuki.mycanlendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meltyuki.mycanlendar.R
import com.meltyuki.mycanlendar.domain.CalendarData
import com.meltyuki.mycanlendar.domain.Occurrence
import com.meltyuki.mycanlendar.domain.RecurrenceEngine
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun TodayScreen(
    data: CalendarData,
    today: LocalDate,
    zone: ZoneId,
    onOccurrenceClick: (Occurrence) -> Unit,
    modifier: Modifier = Modifier,
) {
    val occurrences = remember(data, today, zone) {
        RecurrenceEngine.occurrencesOnDay(
            events = data.events,
            exceptions = data.exceptions,
            date = today,
            zone = zone,
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "today-header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.today_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = formatTodayHeading(today),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = stringResource(R.string.events_count, occurrences.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "permission-banner") {
            ReminderPermissionBanner(modifier = Modifier.padding(top = 4.dp))
        }

        if (occurrences.isEmpty()) {
            item(key = "today-empty") {
                EmptyEventsState(
                    title = stringResource(R.string.today_empty_title),
                    message = stringResource(R.string.today_empty_message),
                    modifier = Modifier.padding(top = 28.dp),
                )
            }
        } else {
            items(
                items = occurrences,
                key = { occurrence ->
                    "${occurrence.event.id}:${occurrence.occurrenceDate.toEpochDay()}"
                },
            ) { occurrence ->
                EventCard(
                    occurrence = occurrence,
                    zone = zone,
                    onClick = { onOccurrenceClick(occurrence) },
                )
            }
        }
    }
}

package com.meltyuki.mycanlendar.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.meltyuki.mycanlendar.R
import com.meltyuki.mycanlendar.domain.EventDraft
import com.meltyuki.mycanlendar.domain.RecurrenceType
import com.meltyuki.mycanlendar.domain.ReminderDraft
import com.meltyuki.mycanlendar.domain.newDetailedTodoDraft
import com.meltyuki.mycanlendar.domain.newSimpleTodoDraft
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Small dialog opened by double-tapping a calendar date.
 *
 * The initial stage asks only for a title. Saving there creates a date-only
 * all-day todo with no reminder. Tapping "详细" reveals the complete schedule
 * fields in the same dialog, starting from the standard timed defaults.
 */
@Composable
internal fun NewTodoDialog(
    date: LocalDate,
    now: ZonedDateTime,
    onDismiss: () -> Unit,
    onSave: suspend (EventDraft) -> Unit,
) {
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val titleFocusRequester = remember { FocusRequester() }

    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf<EventDraft?>(null) }
    var detailsExpanded by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var datePickerField by remember { mutableStateOf<DateField?>(null) }
    var timePickerField by remember { mutableStateOf<TimeField?>(null) }
    var showReminderPicker by remember { mutableStateOf(false) }
    var editingReminderIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { titleFocusRequester.requestFocus() }
    }

    fun setDetails(value: EventDraft) {
        details = value
        if (errorMessage != null) errorMessage = null
    }

    fun ensureEndAfterStart(draft: EventDraft): EventDraft {
        if (draft.isAllDay) {
            return if (draft.endDate.isBefore(draft.startDate)) draft.copy(endDate = draft.startDate) else draft
        }
        val start = LocalDateTime.of(draft.startDate, draft.startTime)
        val end = LocalDateTime.of(draft.endDate, draft.endTime)
        if (end.isAfter(start)) return draft
        val adjustedEnd = start.plusHours(1)
        return draft.copy(
            endDate = adjustedEnd.toLocalDate(),
            endTime = adjustedEnd.toLocalTime(),
        )
    }

    fun changeAllDay(newValue: Boolean) {
        val draft = details ?: return
        val remindersMatch = draft.reminders.all { reminder ->
            if (newValue) reminder is ReminderDraft.AllDay else reminder is ReminderDraft.Timed
        }
        val normalizedReminders = when {
            remindersMatch -> draft.reminders
            draft.reminders.isEmpty() -> emptyList()
            else -> listOf(ReminderDraft.defaultFor(newValue))
        }
        val next = ensureEndAfterStart(
            draft.copy(isAllDay = newValue, reminders = normalizedReminders),
        )
        setDetails(next)
    }

    fun buildDraft(): EventDraft {
        val detailedDraft = details
        if (detailedDraft != null) return detailedDraft.copy(title = title.trim())
        // The quick path is intentionally a date-only todo without time or reminder.
        return newSimpleTodoDraft(date = date, title = title)
    }

    fun save() {
        if (isSaving) return
        val draft = buildDraft()
        val validationError = draft.validationError()
        if (validationError != null) {
            errorMessage = resources.getString(validationError.messageRes())
            return
        }
        isSaving = true
        errorMessage = null
        coroutineScope.launch {
            try {
                onSave(draft)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                isSaving = false
                errorMessage = resources.getString(R.string.error_save_failed)
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .imePadding(),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
            ) {
                Column(modifier = Modifier.padding(vertical = 20.dp)) {
                    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.new_todo_title),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    if (detailsExpanded) {
                                        detailsExpanded = false
                                    } else {
                                        if (details == null) {
                                            details = newDetailedTodoDraft(
                                                baseDate = date,
                                                now = now,
                                                title = title,
                                            )
                                        }
                                        detailsExpanded = true
                                    }
                                },
                                enabled = !isSaving,
                            ) {
                                Text(
                                    stringResource(
                                        if (detailsExpanded) {
                                            R.string.todo_details_collapse
                                        } else {
                                            R.string.todo_details_button
                                        },
                                    ),
                                )
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = formatFieldDate(date),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = title,
                            onValueChange = { value ->
                                title = value
                                if (errorMessage != null) errorMessage = null
                                details?.let { draft -> details = draft.copy(title = value) }
                            },
                            modifier = Modifier.fillMaxWidth().focusRequester(titleFocusRequester),
                            label = { Text(stringResource(R.string.todo_title_label)) },
                            placeholder = { Text(stringResource(R.string.todo_title_placeholder)) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        )
                    }

                    val detailed = details.takeIf { detailsExpanded }
                    if (detailed != null) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.label_all_day),
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                Switch(
                                    checked = detailed.isAllDay,
                                    onCheckedChange = ::changeAllDay,
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                PickerField(
                                    label = stringResource(R.string.label_start_date),
                                    value = formatPickerDate(detailed.startDate),
                                    onClick = { datePickerField = DateField.START },
                                    modifier = Modifier.weight(1f),
                                )
                                PickerField(
                                    label = stringResource(R.string.label_end_date),
                                    value = formatPickerDate(detailed.endDate),
                                    onClick = { datePickerField = DateField.END },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            if (!detailed.isAllDay) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    PickerField(
                                        label = stringResource(R.string.label_start_time),
                                        value = formatTimeOfDay(detailed.startTime.hour * 60 + detailed.startTime.minute),
                                        onClick = { timePickerField = TimeField.START },
                                        modifier = Modifier.weight(1f),
                                    )
                                    PickerField(
                                        label = stringResource(R.string.label_end_time),
                                        value = formatTimeOfDay(detailed.endTime.hour * 60 + detailed.endTime.minute),
                                        onClick = { timePickerField = TimeField.END },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            Text(
                                text = stringResource(R.string.label_repeat),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                RecurrenceType.entries.forEach { option ->
                                    FilterChip(
                                        selected = detailed.recurrenceType == option,
                                        onClick = {
                                            setDetails(
                                                detailed.copy(
                                                    recurrenceType = option,
                                                    recurrenceUntil = if (option == RecurrenceType.NONE) {
                                                        null
                                                    } else {
                                                        detailed.recurrenceUntil
                                                    },
                                                ),
                                            )
                                        },
                                        label = { Text(recurrenceOptionLabel(option)) },
                                    )
                                }
                            }

                            if (detailed.recurrenceType != RecurrenceType.NONE) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = detailed.recurrenceUntil == null,
                                        onClick = { setDetails(detailed.copy(recurrenceUntil = null)) },
                                        label = { Text(stringResource(R.string.repeat_never_ends)) },
                                    )
                                    FilterChip(
                                        selected = detailed.recurrenceUntil != null,
                                        onClick = {
                                            setDetails(
                                                detailed.copy(
                                                    recurrenceUntil = detailed.recurrenceUntil ?: detailed.startDate,
                                                ),
                                            )
                                        },
                                        label = { Text(stringResource(R.string.repeat_until)) },
                                    )
                                }
                                if (detailed.recurrenceUntil != null) {
                                    PickerField(
                                        label = stringResource(R.string.label_repeat_until_date),
                                        value = formatPickerDate(detailed.recurrenceUntil),
                                        onClick = { datePickerField = DateField.RECURRENCE_UNTIL },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                            Text(
                                text = stringResource(R.string.label_reminders),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )

                            if (detailed.reminders.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.no_reminders),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                detailed.reminders.forEachIndexed { index, reminder ->
                                    Surface(
                                        onClick = {
                                            editingReminderIndex = index
                                            showReminderPicker = true
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = reminderLabel(reminder),
                                                style = MaterialTheme.typography.bodyLarge,
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(
                                                onClick = {
                                                    val updated = detailed.reminders.toMutableList().also { it.removeAt(index) }
                                                    setDetails(detailed.copy(reminders = updated))
                                                },
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = stringResource(R.string.remove_reminder),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            TextButton(
                                onClick = {
                                    editingReminderIndex = null
                                    showReminderPicker = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.add_reminder))
                            }

                            Spacer(Modifier.height(2.dp))
                        }
                    }

                    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                        errorMessage?.let { message ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = onDismiss,
                                enabled = !isSaving,
                            ) {
                                Text(stringResource(R.string.cancel))
                            }
                            Spacer(Modifier.width(4.dp))
                            Button(
                                onClick = ::save,
                                enabled = title.isNotBlank() && !isSaving,
                                modifier = Modifier.height(48.dp),
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Text(stringResource(R.string.save))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    datePickerField?.let { field ->
        val draft = details
        val initialDate = when (field) {
            DateField.START -> draft?.startDate ?: date
            DateField.END -> draft?.endDate ?: date
            DateField.RECURRENCE_UNTIL -> draft?.recurrenceUntil ?: draft?.startDate ?: date
        }
        DatePickerModal(
            initialDate = initialDate,
            onDismiss = { datePickerField = null },
            onConfirm = { selected ->
                datePickerField = null
                val current = details ?: return@DatePickerModal
                when (field) {
                    DateField.START -> {
                        var next = current.copy(startDate = selected)
                        if (next.endDate.isBefore(selected)) next = next.copy(endDate = selected)
                        if (next.recurrenceUntil?.isBefore(selected) == true) next = next.copy(recurrenceUntil = selected)
                        setDetails(ensureEndAfterStart(next))
                    }

                    DateField.END -> {
                        setDetails(current.copy(endDate = maxOf(selected, current.startDate)))
                    }

                    DateField.RECURRENCE_UNTIL -> {
                        setDetails(current.copy(recurrenceUntil = maxOf(selected, current.startDate)))
                    }
                }
            },
        )
    }

    timePickerField?.let { field ->
        val draft = details
        if (draft != null) {
            val initialMinutes = when (field) {
                TimeField.START -> draft.startTime.hour * 60 + draft.startTime.minute
                TimeField.END -> draft.endTime.hour * 60 + draft.endTime.minute
            }
            TimePickerModal(
                initialMinuteOfDay = initialMinutes,
                onDismiss = { timePickerField = null },
                onConfirm = { selectedMinutes ->
                    timePickerField = null
                    val current = details ?: return@TimePickerModal
                    val time = LocalTime.of(selectedMinutes / 60, selectedMinutes % 60)
                    if (field == TimeField.START) {
                        setDetails(ensureEndAfterStart(current.copy(startTime = time)))
                    } else {
                        setDetails(current.copy(endTime = time))
                    }
                },
            )
        }
    }

    if (showReminderPicker) {
        val draft = details
        if (draft != null) {
            val editingIndex = editingReminderIndex
            val existing = draft.reminders
                .filterIndexed { index, _ -> index != editingIndex }
                .toSet()
            AddReminderDialog(
                isAllDay = draft.isAllDay,
                existing = existing,
                onDismiss = {
                    showReminderPicker = false
                    editingReminderIndex = null
                },
                onPick = { reminder ->
                    val updated = draft.reminders.toMutableList()
                    if (editingIndex != null && editingIndex in updated.indices) {
                        updated[editingIndex] = reminder
                    } else {
                        updated += reminder
                    }
                    setDetails(draft.copy(reminders = updated))
                    showReminderPicker = false
                    editingReminderIndex = null
                },
            )
        }
    }
}

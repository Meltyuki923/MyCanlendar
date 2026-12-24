package com.meltyuki.mycanlendar.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.meltyuki.mycanlendar.R
import com.meltyuki.mycanlendar.domain.DraftError
import com.meltyuki.mycanlendar.domain.EventDraft
import com.meltyuki.mycanlendar.domain.RecurrenceType
import com.meltyuki.mycanlendar.domain.ReminderDraft
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class DateField { START, END, RECURRENCE_UNTIL }

internal enum class TimeField { START, END }

private val ReminderListSaver = listSaver<List<ReminderDraft>, String>(
    save = { list -> list.map(::encodeReminder) },
    restore = { saved -> saved.mapNotNull(::decodeReminder) },
)

private fun encodeReminder(reminder: ReminderDraft): String = when (reminder) {
    is ReminderDraft.Timed -> "T:${reminder.minutesBefore}"
    is ReminderDraft.AllDay -> "D:${reminder.daysBefore}:${reminder.minuteOfDay}"
}

private fun decodeReminder(value: String): ReminderDraft? {
    val parts = value.split(':')
    return when (parts.firstOrNull()) {
        "T" -> parts.getOrNull(1)?.toIntOrNull()?.let(ReminderDraft::Timed)
        "D" -> {
            val days = parts.getOrNull(1)?.toIntOrNull() ?: return null
            val minute = parts.getOrNull(2)?.toIntOrNull() ?: return null
            ReminderDraft.AllDay(daysBefore = days, minuteOfDay = minute)
        }

        else -> null
    }
}

internal fun DraftError.messageRes(): Int = when (this) {
    DraftError.EMPTY_TITLE -> R.string.error_title_required
    DraftError.INVALID_END_TIME -> R.string.error_end_before_start
    DraftError.INVALID_END_DATE -> R.string.error_end_date_before_start
    DraftError.INVALID_RECURRENCE_UNTIL -> R.string.error_repeat_until_before_start
    DraftError.INVALID_REMINDER -> R.string.error_invalid_reminder
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventEditorScreen(
    initialDraft: EventDraft,
    @StringRes titleRes: Int,
    @StringRes deleteConfirmTitleRes: Int = R.string.delete_event_confirm_title,
    @StringRes deleteConfirmMessageRes: Int = R.string.delete_event_confirm_message,
    allowRecurrence: Boolean = true,
    autoFocusTitle: Boolean = false,
    onDismiss: () -> Unit,
    onSave: suspend (EventDraft) -> Unit,
    onDelete: (suspend () -> Unit)? = null,
    onFinished: (messageRes: Int) -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            EventEditorContent(
                initialDraft = initialDraft,
                titleRes = titleRes,
                deleteConfirmTitleRes = deleteConfirmTitleRes,
                deleteConfirmMessageRes = deleteConfirmMessageRes,
                allowRecurrence = allowRecurrence,
                autoFocusTitle = autoFocusTitle,
                onDismiss = onDismiss,
                onSave = onSave,
                onDelete = onDelete,
                onFinished = onFinished,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventEditorContent(
    initialDraft: EventDraft,
    @StringRes titleRes: Int,
    @StringRes deleteConfirmTitleRes: Int,
    @StringRes deleteConfirmMessageRes: Int,
    allowRecurrence: Boolean,
    autoFocusTitle: Boolean,
    onDismiss: () -> Unit,
    onSave: suspend (EventDraft) -> Unit,
    onDelete: (suspend () -> Unit)?,
    onFinished: (messageRes: Int) -> Unit,
) {
    val resources = LocalResources.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val titleFocusRequester = remember { FocusRequester() }

    var title by rememberSaveable { mutableStateOf(initialDraft.title) }
    var isAllDay by rememberSaveable { mutableStateOf(initialDraft.isAllDay) }
    var startDateEpochDay by rememberSaveable { mutableLongStateOf(initialDraft.startDate.toEpochDay()) }
    var endDateEpochDay by rememberSaveable { mutableLongStateOf(initialDraft.endDate.toEpochDay()) }
    var startMinuteOfDay by rememberSaveable { mutableIntStateOf(initialDraft.startTime.hour * 60 + initialDraft.startTime.minute) }
    var endMinuteOfDay by rememberSaveable { mutableIntStateOf(initialDraft.endTime.hour * 60 + initialDraft.endTime.minute) }
    var recurrenceName by rememberSaveable {
        mutableStateOf(if (allowRecurrence) initialDraft.recurrenceType.name else RecurrenceType.NONE.name)
    }
    var recurrenceHasEnd by rememberSaveable { mutableStateOf(initialDraft.recurrenceUntil != null) }
    var recurrenceUntilEpochDay by rememberSaveable {
        mutableLongStateOf(initialDraft.recurrenceUntil?.toEpochDay() ?: initialDraft.startDate.toEpochDay())
    }
    var reminders by rememberSaveable(stateSaver = ReminderListSaver) {
        mutableStateOf(initialDraft.reminders)
    }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showReminderPicker by remember { mutableStateOf(false) }
    var editingReminderIndex by remember { mutableStateOf<Int?>(null) }
    var datePickerField by remember { mutableStateOf<DateField?>(null) }
    var timePickerField by remember { mutableStateOf<TimeField?>(null) }

    val recurrenceType = RecurrenceType.fromStored(recurrenceName)
    val startDate = LocalDate.ofEpochDay(startDateEpochDay)
    val endDate = LocalDate.ofEpochDay(endDateEpochDay)
    val recurrenceUntil = LocalDate.ofEpochDay(recurrenceUntilEpochDay)

    LaunchedEffect(Unit) {
        if (autoFocusTitle) {
            delay(180)
            runCatching { titleFocusRequester.requestFocus() }
        }
    }
    LaunchedEffect(errorMessage) {
        if (errorMessage != null) scrollState.animateScrollTo(0)
    }

    fun buildDraft(): EventDraft {
        val selectedRecurrence = if (allowRecurrence) recurrenceType else RecurrenceType.NONE
        return initialDraft.copy(
            title = title,
            isAllDay = isAllDay,
            startDate = startDate,
            startTime = LocalTime.of(startMinuteOfDay / 60, startMinuteOfDay % 60),
            endDate = endDate,
            endTime = LocalTime.of(endMinuteOfDay / 60, endMinuteOfDay % 60),
            recurrenceType = selectedRecurrence,
            recurrenceUntil = if (
                allowRecurrence &&
                selectedRecurrence != RecurrenceType.NONE &&
                recurrenceHasEnd
            ) {
                recurrenceUntil
            } else {
                null
            },
            reminders = reminders,
        )
    }

    fun ensureEndAfterStart() {
        if (isAllDay) {
            if (endDateEpochDay < startDateEpochDay) endDateEpochDay = startDateEpochDay
            return
        }
        val start = LocalDate.ofEpochDay(startDateEpochDay).atTime(startMinuteOfDay / 60, startMinuteOfDay % 60)
        val end = LocalDate.ofEpochDay(endDateEpochDay).atTime(endMinuteOfDay / 60, endMinuteOfDay % 60)
        if (!end.isAfter(start)) {
            val adjustedEnd = start.plusHours(1)
            endDateEpochDay = adjustedEnd.toLocalDate().toEpochDay()
            endMinuteOfDay = adjustedEnd.hour * 60 + adjustedEnd.minute
        }
    }

    fun changeAllDay(newValue: Boolean) {
        isAllDay = newValue
        val remindersMatch = reminders.all { reminder ->
            if (newValue) reminder is ReminderDraft.AllDay else reminder is ReminderDraft.Timed
        }
        if (!remindersMatch) {
            reminders = listOf(ReminderDraft.defaultFor(newValue))
        }
        ensureEndAfterStart()
    }

    fun selectStartDate(date: LocalDate) {
        startDateEpochDay = date.toEpochDay()
        if (recurrenceHasEnd && recurrenceUntilEpochDay < startDateEpochDay) {
            recurrenceUntilEpochDay = startDateEpochDay
        }
        ensureEndAfterStart()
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
                onFinished(R.string.saved)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                isSaving = false
                errorMessage = resources.getString(R.string.error_save_failed)
            }
        }
    }

    fun delete() {
        val action = onDelete ?: return
        if (isSaving) return
        isSaving = true
        errorMessage = null
        coroutineScope.launch {
            try {
                action()
                onFinished(R.string.deleted)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                isSaving = false
                errorMessage = resources.getString(R.string.error_delete_failed)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(titleRes),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.close),
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = ::save,
                        enabled = !isSaving,
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.save),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            errorMessage?.let { message ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = message,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (errorMessage != null) errorMessage = null
                },
                modifier = Modifier.fillMaxWidth().focusRequester(titleFocusRequester),
                label = { Text(stringResource(R.string.label_title)) },
                placeholder = { Text(stringResource(R.string.placeholder_title)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            )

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
                    checked = isAllDay,
                    onCheckedChange = ::changeAllDay,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PickerField(
                    label = stringResource(R.string.label_start_date),
                    value = formatPickerDate(startDate),
                    onClick = { datePickerField = DateField.START },
                    modifier = Modifier.weight(1f),
                )
                PickerField(
                    label = stringResource(R.string.label_end_date),
                    value = formatPickerDate(endDate),
                    onClick = { datePickerField = DateField.END },
                    modifier = Modifier.weight(1f),
                )
            }

            if (!isAllDay) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PickerField(
                        label = stringResource(R.string.label_start_time),
                        value = formatTimeOfDay(startMinuteOfDay),
                        onClick = { timePickerField = TimeField.START },
                        modifier = Modifier.weight(1f),
                    )
                    PickerField(
                        label = stringResource(R.string.label_end_time),
                        value = formatTimeOfDay(endMinuteOfDay),
                        onClick = { timePickerField = TimeField.END },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (allowRecurrence) {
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
                            selected = recurrenceType == option,
                            onClick = {
                                recurrenceName = option.name
                            },
                            label = { Text(recurrenceOptionLabel(option)) },
                        )
                    }
                }

                if (recurrenceType != RecurrenceType.NONE) {
                    Text(
                        text = stringResource(R.string.label_repeat_end),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !recurrenceHasEnd,
                            onClick = { recurrenceHasEnd = false },
                            label = { Text(stringResource(R.string.repeat_never_ends)) },
                        )
                        FilterChip(
                            selected = recurrenceHasEnd,
                            onClick = {
                                recurrenceHasEnd = true
                                if (recurrenceUntilEpochDay < startDateEpochDay) {
                                    recurrenceUntilEpochDay = startDateEpochDay
                                }
                            },
                            label = { Text(stringResource(R.string.repeat_until)) },
                        )
                    }
                    if (recurrenceHasEnd) {
                        PickerField(
                            label = stringResource(R.string.label_repeat_until_date),
                            value = formatPickerDate(recurrenceUntil),
                            onClick = { datePickerField = DateField.RECURRENCE_UNTIL },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Text(
                text = stringResource(R.string.label_reminders),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )

            if (reminders.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_reminders),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                reminders.forEachIndexed { index, reminder ->
                    Surface(
                        onClick = {
                            editingReminderIndex = index
                            showReminderPicker = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        ),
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
                                    reminders = reminders.toMutableList().also { it.removeAt(index) }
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

            if (onDelete != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    enabled = !isSaving,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.delete))
                }
            }
        }
    }

    datePickerField?.let { field ->
        val initialDate = when (field) {
            DateField.START -> startDate
            DateField.END -> endDate
            DateField.RECURRENCE_UNTIL -> recurrenceUntil
        }
        DatePickerModal(
            initialDate = initialDate,
            onDismiss = { datePickerField = null },
            onConfirm = { selected ->
                datePickerField = null
                when (field) {
                    DateField.START -> selectStartDate(selected)
                    DateField.END -> {
                        endDateEpochDay = maxOf(selected.toEpochDay(), startDateEpochDay)
                    }

                    DateField.RECURRENCE_UNTIL -> {
                        recurrenceUntilEpochDay = maxOf(selected.toEpochDay(), startDateEpochDay)
                    }
                }
            },
        )
    }

    timePickerField?.let { field ->
        TimePickerModal(
            initialMinuteOfDay = if (field == TimeField.START) startMinuteOfDay else endMinuteOfDay,
            onDismiss = { timePickerField = null },
            onConfirm = { selected ->
                timePickerField = null
                if (field == TimeField.START) {
                    startMinuteOfDay = selected
                    ensureEndAfterStart()
                } else {
                    endMinuteOfDay = selected
                }
            },
        )
    }

    if (showReminderPicker) {
        val editingIndex = editingReminderIndex
        val existing = reminders.filterIndexed { index, _ -> index != editingIndex }.toSet()
        AddReminderDialog(
            isAllDay = isAllDay,
            existing = existing,
            onDismiss = {
                showReminderPicker = false
                editingReminderIndex = null
            },
            onPick = { reminder ->
                reminders = if (editingIndex != null && editingIndex in reminders.indices) {
                    reminders.toMutableList().also { it[editingIndex] = reminder }
                } else {
                    reminders + reminder
                }
                showReminderPicker = false
                editingReminderIndex = null
            },
        )
    }

    if (showDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showDeleteConfirm = false },
            title = { Text(stringResource(deleteConfirmTitleRes)) },
            text = { Text(stringResource(deleteConfirmMessageRes)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        delete()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.confirm_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
internal fun RecurrenceType.label(): String = when (this) {
    RecurrenceType.NONE -> stringResource(R.string.repeat_none)
    RecurrenceType.DAILY -> stringResource(R.string.repeat_daily)
    RecurrenceType.WEEKLY -> stringResource(R.string.repeat_weekly)
    RecurrenceType.MONTHLY -> stringResource(R.string.repeat_monthly)
    RecurrenceType.YEARLY -> stringResource(R.string.repeat_yearly)
}

@Composable
internal fun recurrenceOptionLabel(type: RecurrenceType): String = type.label()

@Composable
internal fun PickerField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DatePickerModal(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                },
                enabled = state.selectedDateMillis != null,
            ) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    ) {
        DatePicker(state = state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimePickerModal(
    initialMinuteOfDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour = initialMinuteOfDay / 60,
        initialMinute = initialMinuteOfDay % 60,
        is24Hour = true,
    )
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.time_picker_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                TimePicker(state = state)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    TextButton(
                        onClick = { onConfirm(state.hour * 60 + state.minute) },
                    ) {
                        Text(stringResource(R.string.ok))
                    }
                }
            }
        }
    }
}

@Composable
internal fun AddReminderDialog(
    isAllDay: Boolean,
    existing: Set<ReminderDraft>,
    onDismiss: () -> Unit,
    onPick: (ReminderDraft) -> Unit,
) {
    var showCustom by remember { mutableStateOf(false) }

    when {
        isAllDay -> {
            val options = listOf(
                ReminderDraft.AllDay(daysBefore = 0),
                ReminderDraft.AllDay(daysBefore = 1),
                ReminderDraft.AllDay(daysBefore = 2),
                ReminderDraft.AllDay(daysBefore = 7),
            )
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.reminder_picker_all_day_title)) },
                text = {
                    Column {
                        options.forEach { option ->
                            TextButton(
                                onClick = { onPick(option) },
                                enabled = option !in existing,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = reminderLabel(option),
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start,
                                )
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        showCustom -> {
            val existingMinutes = existing.filterIsInstance<ReminderDraft.Timed>()
                .mapTo(mutableSetOf()) { it.minutesBefore }
            CustomMinutesDialog(
                existingMinutes = existingMinutes,
                onDismiss = onDismiss,
                onPick = { minutes -> onPick(ReminderDraft.Timed(minutes)) },
            )
        }

        else -> {
            val options = listOf(
                ReminderDraft.Timed(0),
                ReminderDraft.Timed(5),
                ReminderDraft.Timed(15),
                ReminderDraft.Timed(30),
                ReminderDraft.Timed(60),
            )
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.reminder_picker_timed_title)) },
                text = {
                    Column {
                        options.forEach { option ->
                            TextButton(
                                onClick = { onPick(option) },
                                enabled = option !in existing,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = reminderLabel(option),
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start,
                                )
                            }
                        }
                        TextButton(
                            onClick = { showCustom = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.reminder_custom),
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun CustomMinutesDialog(
    existingMinutes: Set<Int>,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    val minutes = input.toIntOrNull()
    val invalid = input.isNotBlank() && (minutes == null || minutes !in 1..ReminderDraft.MAX_TIMED_REMINDER_MINUTES)
    val duplicate = minutes != null && minutes in existingMinutes
    val valid = minutes != null &&
        minutes in 1..ReminderDraft.MAX_TIMED_REMINDER_MINUTES &&
        !duplicate

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reminder_custom_title)) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { value ->
                    if (value.length <= 5 && value.all(Char::isDigit)) input = value
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.reminder_custom_hint)) },
                singleLine = true,
                isError = invalid || duplicate,
                supportingText = {
                    when {
                        invalid -> Text(stringResource(R.string.reminder_custom_invalid))
                        duplicate -> Text(stringResource(R.string.reminder_duplicate))
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { minutes?.let(onPick) },
                enabled = valid,
            ) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

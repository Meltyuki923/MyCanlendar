package com.meltyuki.mycanlendar.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meltyuki.mycanlendar.R
import com.meltyuki.mycanlendar.domain.EditScope
import com.meltyuki.mycanlendar.domain.EventDraft
import com.meltyuki.mycanlendar.domain.Occurrence
import com.meltyuki.mycanlendar.domain.RecurrenceType
import com.meltyuki.mycanlendar.domain.recurrence
import com.meltyuki.mycanlendar.domain.toDraft
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class EditTarget(
    val masterId: Long,
    val occurrenceDate: LocalDate?,
    val scope: EditScope,
    val initialDraft: EventDraft,
)

private data class PendingDelete(
    val occurrence: Occurrence,
    val recurring: Boolean,
)

@Composable
fun MyCanlendarApp(viewModel: CalendarViewModel) {
    val data by viewModel.calendarData.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val zone = viewModel.zoneId
    val resources = LocalResources.current
    val appScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedDateEpochDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var editTarget by remember { mutableStateOf<EditTarget?>(null) }
    var pendingRecurringEdit by remember { mutableStateOf<Occurrence?>(null) }
    var pendingDelete by remember { mutableStateOf<PendingDelete?>(null) }
    var isDeleting by remember { mutableStateOf(false) }
    var newTodoDate by remember { mutableStateOf<LocalDate?>(null) }
    val selectedDate = LocalDate.ofEpochDay(selectedDateEpochDay)

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            viewModel.refreshTodayIfNeeded()
        }
    }

    fun showMessage(@StringRes messageRes: Int) {
        appScope.launch { snackbarHostState.showSnackbar(resources.getString(messageRes)) }
    }

    fun runDelete(action: suspend () -> Unit) {
        if (isDeleting) return
        isDeleting = true
        pendingDelete = null
        appScope.launch {
            try {
                action()
                showMessage(R.string.deleted)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                showMessage(R.string.error_delete_failed)
            } finally {
                isDeleting = false
            }
        }
    }

    fun requestDelete(occurrence: Occurrence) {
        if (isDeleting) return
        pendingDelete = PendingDelete(
            occurrence = occurrence,
            recurring = occurrence.event.recurrence() != RecurrenceType.NONE,
        )
    }

    fun openOccurrenceForEdit(occurrence: Occurrence, scope: EditScope) {
        val master = data.events.firstOrNull { it.event.id == occurrence.event.id } ?: return
        editTarget = EditTarget(
            masterId = master.event.id,
            occurrenceDate = if (scope == EditScope.THIS_OCCURRENCE) occurrence.occurrenceDate else null,
            scope = scope,
            initialDraft = if (scope == EditScope.THIS_OCCURRENCE) {
                occurrence.toDraft(zone)
            } else {
                master.toDraft(zone)
            },
        )
    }

    fun handleOccurrenceClick(occurrence: Occurrence) {
        val master = data.events.firstOrNull { it.event.id == occurrence.event.id } ?: return
        if (master.event.recurrence() != RecurrenceType.NONE) {
            pendingRecurringEdit = occurrence
        } else {
            openOccurrenceForEdit(occurrence, EditScope.ENTIRE_SERIES)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                CalendarHomeScreen(
                    data = data,
                    today = today,
                    selectedDate = selectedDate,
                    zone = zone,
                    onSelectDate = { selectedDateEpochDay = it.toEpochDay() },
                    onOccurrenceClick = ::handleOccurrenceClick,
                    onDeleteRequest = ::requestDelete,
                    onNewTodoForDate = { date -> newTodoDate = date },
                )
            }
        }

        newTodoDate?.let { date ->
            key(date) {
                NewTodoDialog(
                    date = date,
                    now = viewModel.now(),
                    onDismiss = { newTodoDate = null },
                    onSave = { draft ->
                        viewModel.createEvent(draft)
                        newTodoDate = null
                        showMessage(R.string.saved)
                    },
                )
            }
        }

        editTarget?.let { target ->
            val masterData = data.events.firstOrNull { it.event.id == target.masterId }
            val masterRecurring = masterData?.event?.recurrence()?.let { it != RecurrenceType.NONE } == true
            val isThisOccurrence = target.scope == EditScope.THIS_OCCURRENCE

            val titleRes = when {
                isThisOccurrence -> R.string.editor_edit_occurrence
                masterRecurring -> R.string.editor_edit_series
                else -> R.string.editor_edit
            }
            val saveAction: suspend (EventDraft) -> Unit = if (isThisOccurrence) {
                { draft ->
                    viewModel.editOccurrence(
                        masterId = target.masterId,
                        occurrenceDate = requireNotNull(target.occurrenceDate),
                        draft = draft,
                    )
                }
            } else {
                { draft -> viewModel.updateSeries(draft) }
            }
            val deleteAction: (suspend () -> Unit) = when {
                isThisOccurrence -> {
                    {
                        viewModel.deleteOccurrence(
                            masterId = target.masterId,
                            occurrenceDate = requireNotNull(target.occurrenceDate),
                        )
                    }
                }

                masterRecurring -> {
                    { viewModel.deleteSeries(target.masterId) }
                }

                else -> {
                    { viewModel.deleteEvent(target.masterId) }
                }
            }
            val deleteTitleRes = when {
                isThisOccurrence -> R.string.delete_occurrence_confirm_title
                masterRecurring -> R.string.delete_series_confirm_title
                else -> R.string.delete_event_confirm_title
            }
            val deleteMessageRes = when {
                isThisOccurrence -> R.string.delete_occurrence_confirm_message
                masterRecurring -> R.string.delete_series_confirm_message
                else -> R.string.delete_event_confirm_message
            }

            key(target) {
                EventEditorScreen(
                    initialDraft = target.initialDraft,
                    titleRes = titleRes,
                    deleteConfirmTitleRes = deleteTitleRes,
                    deleteConfirmMessageRes = deleteMessageRes,
                    allowRecurrence = !isThisOccurrence,
                    autoFocusTitle = false,
                    onDismiss = { editTarget = null },
                    onSave = saveAction,
                    onDelete = deleteAction,
                    onFinished = { messageRes ->
                        editTarget = null
                        showMessage(messageRes)
                    },
                )
            }
        }

        pendingRecurringEdit?.let { occurrence ->
            AlertDialog(
                onDismissRequest = { pendingRecurringEdit = null },
                title = { Text(stringResource(R.string.scope_dialog_title)) },
                text = { Text(stringResource(R.string.scope_dialog_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingRecurringEdit = null
                            openOccurrenceForEdit(occurrence, EditScope.THIS_OCCURRENCE)
                        },
                    ) {
                        Text(stringResource(R.string.scope_this))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            pendingRecurringEdit = null
                            openOccurrenceForEdit(occurrence, EditScope.ENTIRE_SERIES)
                        },
                    ) {
                        Text(stringResource(R.string.scope_series))
                    }
                },
            )
        }

        pendingDelete?.let { pending ->
            if (pending.recurring) {
                AlertDialog(
                    onDismissRequest = { if (!isDeleting) pendingDelete = null },
                    title = { Text(stringResource(R.string.delete_recurring_title)) },
                    text = {
                        Column {
                            Text(stringResource(R.string.delete_recurring_message))
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                onClick = {
                                    runDelete {
                                        viewModel.deleteOccurrence(
                                            masterId = pending.occurrence.event.id,
                                            occurrenceDate = pending.occurrence.occurrenceDate,
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.scope_this),
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start,
                                )
                            }
                            TextButton(
                                onClick = {
                                    runDelete {
                                        viewModel.deleteSeries(pending.occurrence.event.id)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.scope_series),
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start,
                                )
                            }
                            TextButton(
                                onClick = { pendingDelete = null },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.cancel),
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start,
                                )
                            }
                        }
                    },
                    confirmButton = {},
                )
            } else {
                AlertDialog(
                    onDismissRequest = { if (!isDeleting) pendingDelete = null },
                    title = { Text(stringResource(R.string.delete_event_confirm_title)) },
                    text = { Text(stringResource(R.string.delete_event_confirm_message)) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                runDelete { viewModel.deleteEvent(pending.occurrence.event.id) }
                            },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Text(stringResource(R.string.confirm_delete))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingDelete = null }) {
                            Text(stringResource(R.string.cancel))
                        }
                    },
                )
            }
        }
    }
}

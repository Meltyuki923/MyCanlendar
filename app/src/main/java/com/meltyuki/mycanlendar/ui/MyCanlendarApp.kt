package com.meltyuki.mycanlendar.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meltyuki.mycanlendar.R
import com.meltyuki.mycanlendar.domain.EditScope
import com.meltyuki.mycanlendar.domain.EventDraft
import com.meltyuki.mycanlendar.domain.Occurrence
import com.meltyuki.mycanlendar.domain.RecurrenceType
import com.meltyuki.mycanlendar.domain.newEventDraft
import com.meltyuki.mycanlendar.domain.recurrence
import com.meltyuki.mycanlendar.domain.toDraft
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface EditorTarget {
    val initialDraft: EventDraft

    data class New(override val initialDraft: EventDraft) : EditorTarget

    data class Edit(
        val masterId: Long,
        val occurrenceDate: LocalDate?,
        val scope: EditScope,
        override val initialDraft: EventDraft,
    ) : EditorTarget
}

private data class BottomTab(
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
)

@Composable
fun MyCanlendarApp(viewModel: CalendarViewModel) {
    val data by viewModel.calendarData.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val zone = viewModel.zoneId
    val resources = LocalResources.current
    val appScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedDateEpochDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var editorTarget by remember { mutableStateOf<EditorTarget?>(null) }
    var pendingRecurringEdit by remember { mutableStateOf<Occurrence?>(null) }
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

    fun openOccurrence(occurrence: Occurrence, scope: EditScope) {
        val master = data.events.firstOrNull { it.event.id == occurrence.event.id } ?: return
        editorTarget = EditorTarget.Edit(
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
            openOccurrence(occurrence, EditScope.ENTIRE_SERIES)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    val tabs = listOf(
                        BottomTab(R.string.nav_today, Icons.AutoMirrored.Filled.List),
                        BottomTab(R.string.nav_calendar, Icons.Filled.DateRange),
                    )
                    tabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                        )
                    }
                }
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        val baseDate = if (selectedTab == 0) today else selectedDate
                        editorTarget = EditorTarget.New(
                            newEventDraft(baseDate = baseDate, now = viewModel.now()),
                        )
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                        )
                    },
                    text = { Text(stringResource(R.string.add_event)) },
                )
            },
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                when (selectedTab) {
                    0 -> TodayScreen(
                        data = data,
                        today = today,
                        zone = zone,
                        onOccurrenceClick = ::handleOccurrenceClick,
                    )

                    else -> MonthScreen(
                        data = data,
                        today = today,
                        selectedDate = selectedDate,
                        zone = zone,
                        onSelectDate = { selectedDateEpochDay = it.toEpochDay() },
                        onOccurrenceClick = ::handleOccurrenceClick,
                    )
                }
            }
        }

        val currentTarget = editorTarget
        if (currentTarget != null) {
            val masterData = if (currentTarget is EditorTarget.Edit) {
                data.events.firstOrNull { it.event.id == currentTarget.masterId }
            } else {
                null
            }
            val masterRecurring = masterData?.event?.recurrence()?.let { it != RecurrenceType.NONE } == true
            val isThisOccurrence = currentTarget is EditorTarget.Edit &&
                currentTarget.scope == EditScope.THIS_OCCURRENCE

            val titleRes = when {
                currentTarget is EditorTarget.New -> R.string.editor_new
                isThisOccurrence -> R.string.editor_edit_occurrence
                masterRecurring -> R.string.editor_edit_series
                else -> R.string.editor_edit
            }
            val saveAction: suspend (EventDraft) -> Unit = when (currentTarget) {
                is EditorTarget.New -> { draft -> viewModel.createEvent(draft) }
                is EditorTarget.Edit -> {
                    if (isThisOccurrence) {
                        { draft ->
                            viewModel.editOccurrence(
                                masterId = currentTarget.masterId,
                                occurrenceDate = requireNotNull(currentTarget.occurrenceDate),
                                draft = draft,
                            )
                        }
                    } else {
                        { draft -> viewModel.updateSeries(draft) }
                    }
                }
            }
            val deleteAction: (suspend () -> Unit)? = when (currentTarget) {
                is EditorTarget.New -> null
                is EditorTarget.Edit -> {
                    when {
                        isThisOccurrence -> {
                            {
                                viewModel.deleteOccurrence(
                                    masterId = currentTarget.masterId,
                                    occurrenceDate = requireNotNull(currentTarget.occurrenceDate),
                                )
                            }
                        }

                        masterRecurring -> {
                            { viewModel.deleteSeries(currentTarget.masterId) }
                        }

                        else -> {
                            { viewModel.deleteEvent(currentTarget.masterId) }
                        }
                    }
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

            val target = currentTarget
            key(target) {
                EventEditorScreen(
                    initialDraft = target.initialDraft,
                    titleRes = titleRes,
                    deleteConfirmTitleRes = deleteTitleRes,
                    deleteConfirmMessageRes = deleteMessageRes,
                    allowRecurrence = !isThisOccurrence,
                    autoFocusTitle = target is EditorTarget.New,
                    onDismiss = { editorTarget = null },
                    onSave = saveAction,
                    onDelete = deleteAction,
                    onFinished = { messageRes ->
                        editorTarget = null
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
                            openOccurrence(occurrence, EditScope.THIS_OCCURRENCE)
                        },
                    ) {
                        Text(stringResource(R.string.scope_this))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            pendingRecurringEdit = null
                            openOccurrence(occurrence, EditScope.ENTIRE_SERIES)
                        },
                    ) {
                        Text(stringResource(R.string.scope_series))
                    }
                },
            )
        }
    }
}

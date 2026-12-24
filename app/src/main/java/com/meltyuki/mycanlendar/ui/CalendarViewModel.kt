package com.meltyuki.mycanlendar.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.meltyuki.mycanlendar.data.EventRepository
import com.meltyuki.mycanlendar.domain.CalendarData
import com.meltyuki.mycanlendar.domain.EventDraft
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CalendarViewModel(
    private val repository: EventRepository,
) : ViewModel() {
    val calendarData: StateFlow<CalendarData> = repository.observeCalendar()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CalendarData(),
        )

    private val _today = MutableStateFlow(LocalDate.now())
    val today: StateFlow<LocalDate> = _today.asStateFlow()

    val zoneId: ZoneId
        get() = ZoneId.systemDefault()

    init {
        viewModelScope.launch { repository.rescheduleAll() }
    }

    fun now(): ZonedDateTime = ZonedDateTime.now()

    /**
     * Called when the Activity resumes, so a day rollover, manual clock change,
     * time-zone change, or newly granted alarm permission is reflected.
     */
    fun refreshOnResume() {
        val currentDate = LocalDate.now()
        if (_today.value != currentDate) _today.value = currentDate
        viewModelScope.launch { repository.rescheduleAll() }
    }

    fun refreshTodayIfNeeded() {
        val currentDate = LocalDate.now()
        if (_today.value == currentDate) return
        _today.value = currentDate
        viewModelScope.launch { repository.rescheduleAll() }
    }

    suspend fun createEvent(draft: EventDraft) {
        repository.createEvent(draft, zoneId)
    }

    suspend fun updateSeries(draft: EventDraft) {
        repository.updateSeries(draft, zoneId)
    }

    suspend fun editOccurrence(
        masterId: Long,
        occurrenceDate: LocalDate,
        draft: EventDraft,
    ) {
        repository.editOccurrence(masterId, occurrenceDate, draft, zoneId)
    }

    suspend fun deleteOccurrence(masterId: Long, occurrenceDate: LocalDate) {
        repository.deleteOccurrence(masterId, occurrenceDate)
    }

    suspend fun deleteSeries(masterId: Long) {
        repository.deleteSeries(masterId)
    }

    suspend fun deleteEvent(id: Long) {
        repository.deleteEvent(id)
    }

    companion object {
        fun factory(repository: EventRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { CalendarViewModel(repository) }
        }
    }
}

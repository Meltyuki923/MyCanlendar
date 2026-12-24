package com.meltyuki.mycanlendar.domain

import com.meltyuki.mycanlendar.data.EventWithReminders

enum class RecurrenceType {
    NONE,
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY;

    companion object {
        fun fromStored(value: String): RecurrenceType =
            entries.firstOrNull { it.name == value.uppercase() } ?: NONE
    }
}

enum class EditScope {
    THIS_OCCURRENCE,
    ENTIRE_SERIES,
}

data class OccurrenceKey(
    val eventId: Long,
    val dateEpochDay: Long,
)

data class CalendarData(
    val events: List<EventWithReminders> = emptyList(),
    val exceptions: Set<OccurrenceKey> = emptySet(),
)

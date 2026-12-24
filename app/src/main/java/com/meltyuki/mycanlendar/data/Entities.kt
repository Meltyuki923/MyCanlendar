package com.meltyuki.mycanlendar.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "events",
    indices = [Index("seriesId")],
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val isAllDay: Boolean,
    val startAt: Long? = null,
    val endAt: Long? = null,
    val startDate: Long? = null,
    val endDate: Long? = null,
    val recurrenceType: String = "NONE",
    val recurrenceUntil: Long? = null,
    /**
     * Set when this event is a single-occurrence override created from a repeating series.
     */
    val seriesId: Long? = null,
)

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = EventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("eventId")],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    /** Timed events: minutes before the start; 0 means at the start. */
    val minutesBefore: Int = 0,
    /** All-day events: whole days before the start date. */
    val daysBefore: Int = 0,
    /** All-day events: notification time as minutes from local midnight (540 = 09:00). */
    val minuteOfDay: Int = 540,
)

@Entity(
    tableName = "recurrence_exceptions",
    primaryKeys = ["eventId", "occurrenceDateEpochDay"],
    foreignKeys = [
        ForeignKey(
            entity = EventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class RecurrenceExceptionEntity(
    val eventId: Long,
    val occurrenceDateEpochDay: Long,
)

data class EventWithReminders(
    @Embedded val event: EventEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "eventId",
    )
    val reminders: List<ReminderEntity> = emptyList(),
)

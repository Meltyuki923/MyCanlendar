package com.meltyuki.mycanlendar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CalendarDao {
    @Transaction
    @Query("SELECT * FROM events ORDER BY id")
    fun observeEvents(): Flow<List<EventWithReminders>>

    @Transaction
    @Query("SELECT * FROM events ORDER BY id")
    suspend fun getEvents(): List<EventWithReminders>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun getEvent(id: Long): EventEntity?

    @Query("SELECT * FROM recurrence_exceptions")
    fun observeExceptions(): Flow<List<RecurrenceExceptionEntity>>

    @Query("SELECT * FROM recurrence_exceptions")
    suspend fun getExceptions(): List<RecurrenceExceptionEntity>

    @Insert
    suspend fun insertEvent(event: EventEntity): Long

    @Update
    suspend fun updateEvent(event: EventEntity)

    @Insert
    suspend fun insertReminders(reminders: List<ReminderEntity>)

    @Query("DELETE FROM reminders WHERE eventId = :eventId")
    suspend fun deleteReminders(eventId: Long)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteEvent(id: Long)

    @Query("SELECT id FROM events WHERE seriesId = :seriesId")
    suspend fun getSeriesOverrideIds(seriesId: Long): List<Long>

    @Query("DELETE FROM events WHERE id IN (:ids)")
    suspend fun deleteEvents(ids: List<Long>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertException(exception: RecurrenceExceptionEntity)
}

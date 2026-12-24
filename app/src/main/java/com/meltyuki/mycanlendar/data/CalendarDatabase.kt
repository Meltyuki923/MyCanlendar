package com.meltyuki.mycanlendar.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        EventEntity::class,
        ReminderEntity::class,
        RecurrenceExceptionEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class CalendarDatabase : RoomDatabase() {
    abstract fun calendarDao(): CalendarDao

    companion object {
        const val DATABASE_NAME = "mycanlendar.db"

        fun create(context: Context): CalendarDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                CalendarDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}

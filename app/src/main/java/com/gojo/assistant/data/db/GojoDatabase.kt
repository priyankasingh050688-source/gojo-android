package com.gojo.assistant.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationMessageEntity::class,
        MemoryItemEntity::class,
        ActivityLogEntity::class,
        ReminderEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class GojoDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun memoryDao(): MemoryDao
    abstract fun activityDao(): ActivityDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        @Volatile
        private var instance: GojoDatabase? = null

        fun getInstance(context: Context): GojoDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GojoDatabase::class.java,
                    "gojo_assistant.db",
                ).build().also { instance = it }
            }
        }
    }
}

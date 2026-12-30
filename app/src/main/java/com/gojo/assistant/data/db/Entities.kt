package com.gojo.assistant.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversation_messages")
data class ConversationMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user", "assistant", "system"
    val content: String,
    val providerLabel: String = "",
    val timestampMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "memory_items")
data class MemoryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val category: String, // "preference", "goal", "task", "workflow", "context"
    val source: String, // "user_command", "manual", "assistant_suggestion"
    val confidence: Float,
    val confirmed: Boolean,
    val timestampMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // "HOLLOW_PURPLE", "PROFILE", "VOICE", "PHONE_ACTION", "PRIVACY", "SYSTEM"
    val title: String,
    val detail: String,
    val status: String, // "VERIFIED", "LIMITED", "BLOCKED", "PENDING_USER"
    val timestampMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val triggerAtMillis: Long,
    val status: String, // "SCHEDULED", "FIRED", "CANCELED"
    val createdAtMillis: Long = System.currentTimeMillis(),
)

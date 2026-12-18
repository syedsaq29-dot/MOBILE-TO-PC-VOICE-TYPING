package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sent_history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageId: String,
    val content: String,
    val source: String,
    val targetPcName: String,
    val languageTag: String = "en",
    val delivered: Boolean = true,
    val timestampMs: Long = System.currentTimeMillis()
)

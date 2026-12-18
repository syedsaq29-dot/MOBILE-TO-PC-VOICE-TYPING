package com.example.data.local

import kotlinx.coroutines.flow.Flow

class HistoryRepository(private val historyDao: HistoryDao) {
    val allHistory: Flow<List<HistoryEntity>> = historyDao.observeAll()

    suspend fun recordMessage(
        messageId: String,
        content: String,
        source: String,
        targetPcName: String,
        languageTag: String = "en",
        delivered: Boolean = true
    ) {
        historyDao.insert(
            HistoryEntity(
                messageId = messageId,
                content = content,
                source = source,
                targetPcName = targetPcName,
                languageTag = languageTag,
                delivered = delivered,
                timestampMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun markDelivered(messageId: String, delivered: Boolean) {
        historyDao.markDelivered(messageId, delivered)
    }

    suspend fun deleteItem(id: Long) {
        historyDao.deleteById(id)
    }

    suspend fun clearAll() {
        historyDao.clearAll()
    }
}

package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM sent_history ORDER BY timestampMs DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: HistoryEntity)

    @Query("UPDATE sent_history SET delivered = :delivered WHERE messageId = :messageId")
    suspend fun markDelivered(messageId: String, delivered: Boolean)

    @Query("DELETE FROM sent_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM sent_history")
    suspend fun clearAll()
}

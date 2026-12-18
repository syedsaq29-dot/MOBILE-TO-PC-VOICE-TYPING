package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [HistoryEntity::class], version = 1, exportSchema = false)
abstract class Phone2PcDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao

    companion object {
        @Volatile
        private var INSTANCE: Phone2PcDatabase? = null

        fun getInstance(context: Context): Phone2PcDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    Phone2PcDatabase::class.java,
                    "phone2pc.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

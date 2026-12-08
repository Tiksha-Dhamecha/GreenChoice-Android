package com.greenchoice.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [ScanHistoryEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(ScanConverters::class)
abstract class ScanHistoryDatabase : RoomDatabase() {

    abstract fun scanHistoryDao(): ScanHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: ScanHistoryDatabase? = null

        fun getInstance(context: Context): ScanHistoryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ScanHistoryDatabase::class.java,
                    "greenchoice_history.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

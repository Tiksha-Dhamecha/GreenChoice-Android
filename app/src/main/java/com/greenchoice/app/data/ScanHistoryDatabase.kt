package com.greenchoice.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ScanHistoryEntity::class],
    version = 2,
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
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE scan_history ADD COLUMN materialsScore REAL")
                db.execSQL("ALTER TABLE scan_history ADD COLUMN lifespanScore REAL")
                db.execSQL("ALTER TABLE scan_history ADD COLUMN endOfLifeScore REAL")
                db.execSQL("ALTER TABLE scan_history ADD COLUMN evidenceScore REAL")
                db.execSQL("ALTER TABLE scan_history ADD COLUMN carbonKg REAL")
                db.execSQL("ALTER TABLE scan_history ADD COLUMN waterLiters REAL")
            }
        }
    }
}

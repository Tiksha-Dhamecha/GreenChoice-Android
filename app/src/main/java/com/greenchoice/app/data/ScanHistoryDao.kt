// ScanHistoryDao.kt
package com.greenchoice.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanHistoryDao {

    @Query("SELECT * FROM scan_history ORDER BY scannedAt DESC, id DESC")
    fun observeAllScans(): Flow<List<ScanHistoryEntity>>

    @Query("SELECT * FROM scan_history ORDER BY scannedAt DESC, id DESC LIMIT :limit")
    fun observeRecentScans(limit: Int): Flow<List<ScanHistoryEntity>>

    @Query("SELECT * FROM scan_history WHERE id = :id LIMIT 1")
    suspend fun getScanById(id: Long): ScanHistoryEntity?

    @Query("SELECT * FROM scan_history WHERE identityKey = :identityKey LIMIT 1")
    suspend fun findByIdentityKey(identityKey: String): ScanHistoryEntity?

    @Insert
    suspend fun insertScan(scan: ScanHistoryEntity): Long

    @Update
    suspend fun updateScan(scan: ScanHistoryEntity)

    @Query("DELETE FROM scan_history WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM scan_history")
    suspend fun deleteAll(): Int
}

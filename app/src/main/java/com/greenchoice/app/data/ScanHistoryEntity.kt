package com.greenchoice.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "scan_history",
    indices = [
        Index(value = ["identityKey"], unique = true),
        Index(value = ["scannedAt"])
    ]
)
data class ScanHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val grade: String,
    val numericScore: Double,
    val materials: List<String>,
    val explanation: String,
    val confidence: String? = null,
    val retailer: String? = null,
    val productUrl: String? = null,
    val retailerProductId: String? = null,
    val identityKey: String? = null,
    val scannedAt: Long,
    val materialsScore: Double? = null,
    val lifespanScore: Double? = null,
    val endOfLifeScore: Double? = null,
    val evidenceScore: Double? = null,
    val carbonKg: Double? = null,
    val waterLiters: Double? = null
)

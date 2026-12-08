// scanHistoryRepository.kt
package com.greenchoice.app.data
 
import android.content.Context
import androidx.room.withTransaction
import com.greenchoice.app.network.AnalysisResult
import kotlinx.coroutines.flow.Flow

/**
 * In-memory snapshot of a completed single-product analysis ready for local persistence.
 * Keeps `savedRecordId` once saved so repeated attempts for the same scan cannot duplicate rows.
 */
data class PendingScanSave(
    val title: String,
    val grade: String,
    val numericScore: Double,
    val materials: List<String>,
    val explanation: String,
    val confidence: String?,
    val retailer: String?,
    val productUrl: String?,
    val retailerProductId: String?,
    val identityKey: String?,
    val scannedAt: Long,
    val materialsScore: Double? = null,
    val lifespanScore: Double? = null,
    val endOfLifeScore: Double? = null,
    val evidenceScore: Double? = null,
    val carbonKg: Double? = null,
    val waterLiters: Double? = null,
    var savedRecordId: Long? = null
) {
    companion object {
        fun fromAnalysis(
            analysis: AnalysisResult,
            identity: ProductIdentity = ProductIdentity(),
            scannedAt: Long = System.currentTimeMillis()
        ): PendingScanSave? {
            val cleanTitle = analysis.detectedTitle.trim()
            val cleanGrade = analysis.grade.trim()
            if (cleanTitle.isEmpty() || cleanGrade.isEmpty() || analysis.score.isNaN()) {
                return null
            }
            return PendingScanSave(
                title = cleanTitle,
                grade = cleanGrade,
                numericScore = analysis.score,
                materials = analysis.materials.map { it.trim() }.filter { it.isNotEmpty() },
                explanation = analysis.explanation.trim(),
                confidence = analysis.confidence.trim().takeIf { it.isNotEmpty() },
                retailer = identity.retailer,
                productUrl = identity.productUrl,
                retailerProductId = identity.retailerProductId,
                identityKey = identity.identityKey,
                scannedAt = scannedAt,
                materialsScore = analysis.materialsScore,
                lifespanScore = analysis.lifespanScore,
                endOfLifeScore = analysis.endOfLifeScore,
                evidenceScore = analysis.evidenceScore,
                carbonKg = analysis.carbonKg,
                waterLiters = analysis.waterLiters
            )
        }
    }
}

class ScanHistoryRepository(
    private val database: ScanHistoryDatabase,
    private val dao: ScanHistoryDao = database.scanHistoryDao()
) {
    fun observeAllScans(): Flow<List<ScanHistoryEntity>> = dao.observeAllScans()

    fun observeRecentScans(limit: Int = 3): Flow<List<ScanHistoryEntity>> =
        dao.observeRecentScans(limit)

    suspend fun getScanById(id: Long): ScanHistoryEntity? = dao.getScanById(id)

    suspend fun saveScan(pending: PendingScanSave): Result<Long> {
        return try {
            val recordId = database.withTransaction {
                val alreadySavedId = pending.savedRecordId
                if (alreadySavedId != null) {
                    val existingById = dao.getScanById(alreadySavedId)
                    if (existingById != null) {
                        return@withTransaction existingById.id
                    }
                }

                val key = pending.identityKey
                val existingByIdentity = if (key != null) dao.findByIdentityKey(key) else null
                if (existingByIdentity != null) {
                    val updated = existingByIdentity.copy(
                        title = pending.title,
                        grade = pending.grade,
                        numericScore = pending.numericScore,
                        materials = pending.materials,
                        explanation = pending.explanation,
                        confidence = pending.confidence,
                        retailer = pending.retailer ?: existingByIdentity.retailer,
                        productUrl = pending.productUrl ?: existingByIdentity.productUrl,
                        retailerProductId = pending.retailerProductId ?: existingByIdentity.retailerProductId,
                        scannedAt = pending.scannedAt,
                        materialsScore = pending.materialsScore,
                        lifespanScore = pending.lifespanScore,
                        endOfLifeScore = pending.endOfLifeScore,
                        evidenceScore = pending.evidenceScore,
                        carbonKg = pending.carbonKg,
                        waterLiters = pending.waterLiters
                    )
                    dao.updateScan(updated)
                    existingByIdentity.id
                } else {
                    dao.insertScan(
                        ScanHistoryEntity(
                            title = pending.title,
                            grade = pending.grade,
                            numericScore = pending.numericScore,
                            materials = pending.materials,
                            explanation = pending.explanation,
                            confidence = pending.confidence,
                            retailer = pending.retailer,
                            productUrl = pending.productUrl,
                            retailerProductId = pending.retailerProductId,
                            identityKey = key,
                            scannedAt = pending.scannedAt,
                            materialsScore = pending.materialsScore,
                            lifespanScore = pending.lifespanScore,
                            endOfLifeScore = pending.endOfLifeScore,
                            evidenceScore = pending.evidenceScore,
                            carbonKg = pending.carbonKg,
                            waterLiters = pending.waterLiters
                        )
                    )
                }
            }
            pending.savedRecordId = recordId
            Result.success(recordId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteById(id: Long): Boolean = dao.deleteById(id) > 0

    suspend fun clearAll(): Int = dao.deleteAll()

    companion object {
        @Volatile
        private var INSTANCE: ScanHistoryRepository? = null

        fun getInstance(context: Context): ScanHistoryRepository {
            return INSTANCE ?: synchronized(this) {
                val db = ScanHistoryDatabase.getInstance(context.applicationContext)
                INSTANCE ?: ScanHistoryRepository(db).also { INSTANCE = it }
            }
        }
    }
}

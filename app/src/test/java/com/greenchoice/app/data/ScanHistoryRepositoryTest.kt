// screenHistoryRepository.kt
package com.greenchoice.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.greenchoice.app.network.AnalysisResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScanHistoryRepositoryTest {

    private lateinit var db: ScanHistoryDatabase
    private lateinit var repository: ScanHistoryRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ScanHistoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ScanHistoryRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun ordering_newestFirstAndRecentLimitedToThree() = runBlocking {
        for (i in 1..4) {
            val pending = PendingScanSave.fromAnalysis(
                AnalysisResult(
                    score = 6.0 + i,
                    grade = "A",
                    materials = listOf("Bamboo"),
                    explanation = "Scan $i",
                    confidence = "High",
                    detectedTitle = "Product $i"
                ),
                scannedAt = 1_000L * i
            )!!
            assertTrue(repository.saveScan(pending).isSuccess)
        }

        val all = repository.observeAllScans().first()
        val recent = repository.observeRecentScans(3).first()

        assertEquals(listOf("Product 4", "Product 3", "Product 2", "Product 1"), all.map { it.title })
        assertEquals(listOf("Product 4", "Product 3", "Product 2"), recent.map { it.title })
    }

    @Test
    fun duplicateIdentity_updatesExistingVariantAndMovesToTop() = runBlocking {
        val firstScan = PendingScanSave.fromAnalysis(
            AnalysisResult(7.0, "B", listOf("Cotton"), "Initial", "Medium", "Eco Shirt"),
            ProductIdentityExtractor.fromSharedText("https://www.amazon.in/dp/B001122334"),
            scannedAt = 1_000L
        )!!
        val otherScan = PendingScanSave.fromAnalysis(
            AnalysisResult(8.5, "A", listOf("Bamboo"), "Other", "High", "Bamboo Cup"),
            scannedAt = 2_000L
        )!!
        val rescanSameVariant = PendingScanSave.fromAnalysis(
            AnalysisResult(7.8, "B", listOf("Organic Cotton"), "Updated", "High", "Eco Shirt V2"),
            ProductIdentityExtractor.fromSharedText("https://www.amazon.in/dp/B001122334?tag=ref"),
            scannedAt = 3_000L
        )!!

        val firstId = repository.saveScan(firstScan).getOrThrow()
        repository.saveScan(otherScan).getOrThrow()
        val updatedId = repository.saveScan(rescanSameVariant).getOrThrow()

        assertEquals(firstId, updatedId)
        val all = repository.observeAllScans().first()
        assertEquals(2, all.size)
        assertEquals("Eco Shirt V2", all.first().title)
        assertEquals(3_000L, all.first().scannedAt)
        assertEquals(listOf("Organic Cotton"), all.first().materials)
    }

    @Test
    fun noReliableIdentity_sameTitleNeverMerges() = runBlocking {
        val scan1 = PendingScanSave.fromAnalysis(
            AnalysisResult(8.0, "A", emptyList(), "First OCR", "High", "Stainless Bottle"),
            ProductIdentity(retailer = "Amazon"),
            scannedAt = 1_000L
        )!!
        val scan2 = PendingScanSave.fromAnalysis(
            AnalysisResult(8.0, "A", emptyList(), "Second OCR", "High", "Stainless Bottle"),
            ProductIdentity(retailer = "Amazon"),
            scannedAt = 2_000L
        )!!

        val id1 = repository.saveScan(scan1).getOrThrow()
        val id2 = repository.saveScan(scan2).getOrThrow()

        assertNotEquals(id1, id2)
        assertEquals(2, repository.observeAllScans().first().size)
    }

    @Test
    fun unidentifiableAnalysis_createsNoPendingSave() {
        val emptyTitle = PendingScanSave.fromAnalysis(
            AnalysisResult(7.0, "B", emptyList(), "desc", "Low", "")
        )
        val emptyGrade = PendingScanSave.fromAnalysis(
            AnalysisResult(7.0, "", emptyList(), "desc", "Low", "Some Item")
        )
        assertNull(emptyTitle)
        assertNull(emptyGrade)
    }

    @Test
    fun retrySave_doesNotCreateDuplicates() = runBlocking {
        val pending = PendingScanSave.fromAnalysis(
            AnalysisResult(9.0, "A", listOf("Glass"), "Durable", "High", "Glass Jar"),
            scannedAt = 5_000L
        )!!

        val idFirst = repository.saveScan(pending).getOrThrow()
        val idRetry = repository.saveScan(pending).getOrThrow()

        assertEquals(idFirst, idRetry)
        assertEquals(1, repository.observeAllScans().first().size)
    }

    @Test
    fun lookupPreservesTimestamp_andDeletionUpdatesDatabase() = runBlocking {
        val p1 = PendingScanSave.fromAnalysis(
            AnalysisResult(6.5, "C", emptyList(), "Expl 1", "Low", "Item 1"),
            scannedAt = 1_000L
        )!!
        val p2 = PendingScanSave.fromAnalysis(
            AnalysisResult(8.5, "A", listOf("Cork"), "Expl 2", "High", "Item 2"),
            scannedAt = 2_000L
        )!!

        val id1 = repository.saveScan(p1).getOrThrow()
        val id2 = repository.saveScan(p2).getOrThrow()

        val loaded = repository.getScanById(id1)
        assertNotNull(loaded)
        assertEquals(1_000L, loaded!!.scannedAt)

        assertTrue(repository.deleteById(id1))
        val afterDelete = repository.observeAllScans().first()
        assertEquals(1, afterDelete.size)
        assertEquals(id2, afterDelete.first().id)

        repository.clearAll()
        assertTrue(repository.observeAllScans().first().isEmpty())
    }
}

package io.github.kurdojotaro.picadoosh.feature.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LocalVectorIndexTest {
    @Test
    fun evaluatesTenThousandCandidatesAndRejectsStaleRevisionsBeforeTopK() {
        val entries = (1L..10_000L).map { entry(it, 1, vector(1f, 0f)) }
        store.replaceBatch(entries)
        var checked = 0
        val hits = index.searchCurrent(vector(1f, 0f), entries.map { it.identity.stableKey }.toSet(), 1) {
            checked++
            it.mediaStoreId == 10_000L
        }
        assertEquals(10_000, checked)
        assertEquals(listOf(10_000L), hits.map { it.identity.mediaStoreId })
        assertEquals(10_000, store.loadAll().size)
    }

    private val store = InMemoryVectorIndexStore("space", 2)
    private val index = LocalVectorIndex(store)

    @Test
    fun ranksByCosineAndReplacesMatchingMediaRevision() {
        index.upsert(entry(1, 1, vector(1f, 0f)))
        index.upsert(entry(2, 1, vector(0f, 1f)))
        index.upsert(entry(1, 2, vector(0.8f, 0.6f)))

        val hits = index.search(vector(1f, 0f), 2)

        assertEquals(listOf(1L, 2L), hits.map { it.identity.mediaStoreId })
        assertEquals(2L, store.loadAll().first { it.identity.mediaStoreId == 1L }.identity.modifiedEpochSeconds)
    }

    @Test
    fun equalCosineScoresUseStableMediaIdentityAsDeterministicTieBreaker() {
        index.upsert(entry(2, 1, vector(1f, 0f)))
        index.upsert(entry(1, 1, vector(1f, 0f)))

        val hits = index.search(vector(1f, 0f), 2)

        assertEquals(listOf(1L, 2L), hits.map { it.identity.mediaStoreId })
        assertEquals(listOf(1f, 1f), hits.map { it.cosineScore })
    }

    @Test
    fun rejectsMixedVectorSpacesAndDimensions() {
        assertThrows(IllegalArgumentException::class.java) {
            index.upsert(entry(1, 1, vector(1f, 0f), vectorSpaceId = "other"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            index.search(EmbeddingVector.checked(floatArrayOf(1f), 1, VectorNormalization.L2), 1)
        }
    }

    @Test
    fun filtersStaleIdentitiesBeforeApplyingTheSearchLimit() {
        repeat(100) { offset ->
            val id = offset.toLong() + 1
            index.upsert(entry(id, 1, vector(1f, 0f)))
        }
        index.upsert(entry(101, 1, vector(0f, 1f)))

        val hits = index.searchCurrent(
            query = vector(0f, 1f),
            currentStableKeys = setOf("external_primary:101"),
            limit = 1,
        )

        assertEquals(listOf(101L), hits.map { it.identity.mediaStoreId })
    }

    @Test
    fun currentCatalogFilteringDoesNotDeleteEntriesOutsideTheBoundedWindow() {
        index.upsert(entry(1, 1, vector(1f, 0f)))
        index.upsert(entry(2, 1, vector(0f, 1f)))

        val hits = index.searchCurrent(
            query = vector(0f, 1f),
            currentStableKeys = setOf("external_primary:2"),
            limit = 1,
        )

        assertEquals(listOf(2L), hits.map { it.identity.mediaStoreId })
        assertEquals(listOf(1L, 2L), store.loadAll().map { it.identity.mediaStoreId }.sorted())
    }

    @Test
    fun incrementalPlanSkipsExactIdentityAndKeepsNewOrRevisedMedia() {
        index.upsert(entry(1, 1, vector(1f, 0f)))
        index.upsert(entry(2, 1, vector(0f, 1f)))
        val unchanged = identity(id = 1, revision = 1)
        val revised = identity(id = 2, revision = 2)
        val newItem = identity(id = 3, revision = 1)

        val pending = index.pendingIdentities(listOf(unchanged, revised, newItem))

        assertEquals(listOf(revised, newItem), pending)
    }

    @Test
    fun ranksFiveHundredDeterministicEntriesWithoutMixingIdentity() {
        val largeStore = InMemoryVectorIndexStore("large-space", 2)
        val largeIndex = LocalVectorIndex(largeStore)
        repeat(500) { offset ->
            val id = offset.toLong() + 1
            val angle = (offset + 1) / 501.0 * (Math.PI / 2.0)
            largeIndex.upsert(
                entry(
                    id = id,
                    revision = 1,
                    vector = vector(Math.cos(angle).toFloat(), Math.sin(angle).toFloat()),
                    vectorSpaceId = "large-space",
                ),
            )
        }

        val hits = largeIndex.search(vector(1f, 0f), 100)

        assertEquals(100, hits.size)
        assertEquals((1L..100L).toList(), hits.map { it.identity.mediaStoreId })
        assertEquals(500, largeStore.loadAll().size)
    }

    private fun entry(
        id: Long,
        revision: Long,
        vector: EmbeddingVector,
        vectorSpaceId: String = "space",
    ) = VectorIndexEntry(
        identity = identity(id, revision),
        vectorSpaceId = vectorSpaceId,
        vector = vector,
    )

    private fun identity(id: Long, revision: Long) = MediaIndexIdentity(
        contentUri = "content://media/external_primary/images/media/$id",
        volumeName = "external_primary",
        mediaStoreId = id,
        modifiedEpochSeconds = revision,
        sizeBytes = 100,
    )

    private fun vector(x: Float, y: Float): EmbeddingVector =
        EmbeddingVector.checked(floatArrayOf(x, y), 2, VectorNormalization.L2)
}

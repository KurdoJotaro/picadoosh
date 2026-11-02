package io.github.kurdojotaro.picadoosh.feature.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LocalVectorIndexTest {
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
    fun rejectsMixedVectorSpacesAndDimensions() {
        assertThrows(IllegalArgumentException::class.java) {
            index.upsert(entry(1, 1, vector(1f, 0f), vectorSpaceId = "other"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            index.search(EmbeddingVector.checked(floatArrayOf(1f), 1, VectorNormalization.L2), 1)
        }
    }

    @Test
    fun removesOnlyEntriesMissingFromCurrentCatalog() {
        index.upsert(entry(1, 1, vector(1f, 0f)))
        index.upsert(entry(2, 1, vector(0f, 1f)))

        index.removeMissing(setOf("external_primary:2"))

        assertEquals(listOf(2L), store.loadAll().map { it.identity.mediaStoreId })
    }

    private fun entry(
        id: Long,
        revision: Long,
        vector: EmbeddingVector,
        vectorSpaceId: String = "space",
    ) = VectorIndexEntry(
        identity = MediaIndexIdentity(
            contentUri = "content://media/external_primary/images/media/$id",
            volumeName = "external_primary",
            mediaStoreId = id,
            modifiedEpochSeconds = revision,
            sizeBytes = 100,
        ),
        vectorSpaceId = vectorSpaceId,
        vector = vector,
    )

    private fun vector(x: Float, y: Float): EmbeddingVector =
        EmbeddingVector.checked(floatArrayOf(x, y), 2, VectorNormalization.L2)
}

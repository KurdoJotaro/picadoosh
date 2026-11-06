package io.github.kurdojotaro.picadoosh.feature.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class IncrementalIndexSessionTest {
    private val store = InMemoryVectorIndexStore("space", 2)
    private val session = IncrementalIndexSession("space", 2, LocalVectorIndex(store))

    @Test
    fun indexesOnlyAfterExplicitStartAndSupportsUserPauseResume() {
        assertThrows(IllegalStateException::class.java) { session.nextCandidate() }
        val first = candidate(1)
        val second = candidate(2)
        session.startByUser(listOf(first, second))

        assertEquals(first, session.nextCandidate())
        session.acceptEmbedding(first, vector(1f, 0f))
        session.pauseByUser()
        assertEquals(IndexSessionState.PAUSED, session.progress().state)
        session.resumeByUser()
        assertEquals(second, session.nextCandidate())
        session.acceptEmbedding(second, vector(0f, 1f))

        assertEquals(IndexSessionState.COMPLETED, session.progress().state)
        assertEquals(2, store.loadAll().size)
    }

    @Test
    fun failureStopsWithoutAutomaticRetry() {
        val item = candidate(1)
        session.startByUser(listOf(item))
        assertEquals(item, session.nextCandidate())
        session.failCurrent(item)

        assertEquals(IndexSessionState.FAILED, session.progress().state)
        assertEquals(item.identity.stableKey, session.progress().failedStableKey)
        assertThrows(IllegalStateException::class.java) { session.nextCandidate() }
        assertEquals(0, store.loadAll().size)
    }

    @Test
    fun rejectsVideosDuplicatesAndLateEmbeddings() {
        assertThrows(IllegalArgumentException::class.java) {
            session.startByUser(listOf(candidate(1, IndexableMediaKind.VIDEO)))
        }

        val other = IncrementalIndexSession("space", 2, LocalVectorIndex(store))
        val item = candidate(1)
        assertThrows(IllegalArgumentException::class.java) {
            other.startByUser(listOf(item, item))
        }
        other.startByUser(listOf(item))
        other.nextCandidate()
        assertThrows(IllegalStateException::class.java) {
            other.acceptEmbedding(candidate(2), vector(1f, 0f))
        }
    }

    @Test
    fun emptyExplicitSessionCompletesWithoutWork() {
        session.startByUser(emptyList())
        assertEquals(IndexSessionState.COMPLETED, session.progress().state)
        assertNull(session.progress().failedStableKey)
    }

    private fun candidate(
        id: Long,
        kind: IndexableMediaKind = IndexableMediaKind.IMAGE,
    ) = IndexCandidate(
        MediaIndexIdentity(
            contentUri = "content://media/external_primary/images/media/$id",
            volumeName = "external_primary",
            mediaStoreId = id,
            modifiedEpochSeconds = 1,
            sizeBytes = 100,
        ),
        kind,
    )

    private fun vector(x: Float, y: Float): EmbeddingVector =
        EmbeddingVector.checked(floatArrayOf(x, y), 2, VectorNormalization.L2)
}

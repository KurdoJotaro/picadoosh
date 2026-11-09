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

    @Test
    fun checkpointsInBoundedBatchesAndFlushesBeforePauseAndCancel() {
        val recordingStore = RecordingVectorIndexStore("space", 2)
        val batched = IncrementalIndexSession(
            vectorSpaceId = "space",
            expectedDimension = 2,
            index = LocalVectorIndex(recordingStore),
            checkpointSize = 3,
        )
        val candidates = (1L..7L).map(::candidate)
        batched.startByUser(candidates)

        repeat(2) {
            val item = batched.nextCandidate()!!
            batched.acceptEmbedding(item, vector(1f, 0f))
            assertEquals(0, batched.progress().completed)
        }
        batched.pauseByUser()
        assertEquals(2, batched.progress().completed)
        assertEquals(listOf(2), recordingStore.batchSizes)

        batched.resumeByUser()
        repeat(2) {
            val item = batched.nextCandidate()!!
            batched.acceptEmbedding(item, vector(1f, 0f))
        }
        batched.cancelByUser()

        assertEquals(IndexSessionState.CANCELLED, batched.progress().state)
        assertEquals(4, batched.progress().completed)
        assertEquals(listOf(2, 2), recordingStore.batchSizes)
        assertEquals(4, recordingStore.loadAll().size)
    }

    @Test
    fun cancellationDropsOnlyTheUnacceptedInFlightEmbeddingAndKeepsCheckpointedWork() {
        val recordingStore = RecordingVectorIndexStore("space", 2)
        val batched = IncrementalIndexSession(
            vectorSpaceId = "space",
            expectedDimension = 2,
            index = LocalVectorIndex(recordingStore),
            checkpointSize = 3,
        )
        val first = candidate(1)
        val second = candidate(2)
        batched.startByUser(listOf(first, second))
        batched.nextCandidate()
        batched.acceptEmbedding(first, vector(1f, 0f))
        assertEquals(second, batched.nextCandidate())

        batched.cancelByUser()

        assertEquals(IndexSessionState.CANCELLED, batched.progress().state)
        assertEquals(1, batched.progress().completed)
        assertEquals(listOf(1L), recordingStore.loadAll().map { it.identity.mediaStoreId })
    }

    @Test
    fun tenThousandItemsUseBoundedCheckpointsInsteadOfTenThousandRewrites() {
        val recordingStore = RecordingVectorIndexStore("space", 2)
        val batched = IncrementalIndexSession(
            vectorSpaceId = "space",
            expectedDimension = 2,
            index = LocalVectorIndex(recordingStore),
        )
        val candidates = (1L..10_000L).map(::candidate)
        batched.startByUser(candidates)

        while (batched.progress().state == IndexSessionState.RUNNING) {
            val item = batched.nextCandidate() ?: break
            batched.acceptEmbedding(item, vector(1f, 0f))
        }

        assertEquals(IndexSessionState.COMPLETED, batched.progress().state)
        assertEquals(10_000, batched.progress().completed)
        assertEquals(79, recordingStore.batchSizes.size)
        assertEquals(List(78) { 128 } + 16, recordingStore.batchSizes)
        assertEquals(10_000, recordingStore.loadAll().size)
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

    private class RecordingVectorIndexStore(
        override val vectorSpaceId: String,
        override val dimension: Int,
    ) : VectorIndexStore {
        private val entries = linkedMapOf<String, VectorIndexEntry>()
        val batchSizes = mutableListOf<Int>()

        override fun loadAll(): List<VectorIndexEntry> = entries.values.toList()

        override fun replaceBatch(entries: List<VectorIndexEntry>): Int {
            batchSizes += entries.size
            entries.forEach { entry -> this.entries[entry.identity.stableKey] = entry }
            return this.entries.size
        }

        override fun remove(stableKey: String) {
            entries.remove(stableKey)
        }
    }
}

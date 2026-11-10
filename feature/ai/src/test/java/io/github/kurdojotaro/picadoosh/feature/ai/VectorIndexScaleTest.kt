package io.github.kurdojotaro.picadoosh.feature.ai

import java.io.File
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.system.measureNanoTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VectorIndexScaleTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun persistsReopensAndSearchesTwoThousandOneFiveThousandAndTenThousandEntries() {
        listOf(2_001, 5_000, 10_000).forEach(::measureScale)
    }

    @Test
    fun measuresTenThousandEntryCheckpointWriteAmplification() {
        val file = temporaryFolder.newFolder("checkpoint-10000").resolve("vectors.bin")
        val measuringStore = MeasuringVectorIndexStore(
            delegate = AtomicVectorIndexFile(file, VECTOR_SPACE, DIMENSION),
            file = file,
        )
        val session = IncrementalIndexSession(
            vectorSpaceId = VECTOR_SPACE,
            expectedDimension = DIMENSION,
            index = LocalVectorIndex(measuringStore),
        )
        val candidates = (1L..10_000L).map { id ->
            IndexCandidate(identity(id), IndexableMediaKind.IMAGE)
        }
        val vector = unitVector(angle = 0.0)
        session.startByUser(candidates)

        val elapsedNanos = measureNanoTime {
            while (session.progress().state == IndexSessionState.RUNNING) {
                val candidate = session.nextCandidate() ?: break
                session.acceptEmbedding(candidate, vector)
            }
        }

        assertEquals(IndexSessionState.COMPLETED, session.progress().state)
        assertEquals(10_000, session.progress().succeeded)
        assertEquals(10_000, session.progress().persisted)
        assertEquals(79, measuringStore.writeCount)
        assertEquals(10_000, measuringStore.loadAll().size)
        println(
            "ARCHIVE_SCALE_CHECKPOINT_METRIC count=10000 " +
                "checkpointSize=128 writes=${measuringStore.writeCount} " +
                "bytesRewritten=${measuringStore.bytesRewritten} " +
                "elapsedMillis=${elapsedNanos / 1_000_000}",
        )
    }

    private fun measureScale(count: Int) {
        val file = temporaryFolder.newFolder("scale-$count").resolve("vectors.bin")
        val store = AtomicVectorIndexFile(file, VECTOR_SPACE, DIMENSION)
        forceGc()
        val heapBeforeWrite = usedHeapBytes()
        var generated: List<VectorIndexEntry>? = syntheticEntries(count)
        val writeNanos = measureNanoTime {
            assertEquals(count, store.replaceBatch(checkNotNull(generated)))
        }
        val heapAfterWrite = usedHeapBytes()
        generated = null
        forceGc()

        val heapBeforeRead = usedHeapBytes()
        var reopened: List<VectorIndexEntry>? = null
        val readNanos = measureNanoTime {
            reopened = AtomicVectorIndexFile(file, VECTOR_SPACE, DIMENSION).loadAll()
        }
        val heapAfterRead = usedHeapBytes()
        val loaded = checkNotNull(reopened)
        assertEquals(count, loaded.size)
        assertEquals(count, loaded.map { it.identity.stableKey }.distinct().size)
        assertEquals(1L, loaded.minOf { it.identity.mediaStoreId })
        assertEquals(count.toLong(), loaded.maxOf { it.identity.mediaStoreId })
        reopened = null
        forceGc()

        val index = LocalVectorIndex(AtomicVectorIndexFile(file, VECTOR_SPACE, DIMENSION))
        val searchNanos = measureNanoTime {
            val hits = index.search(unitVector(angle = 0.0), limit = 100)
            assertEquals(100, hits.size)
            assertEquals((1L..100L).toList(), hits.map { it.identity.mediaStoreId })
        }

        assertTrue(file.length() in 1 until 64L * 1024L * 1024L)
        println(
            "ARCHIVE_SCALE_METRIC count=$count " +
                "fileBytes=${file.length()} " +
                "writeMillis=${writeNanos / 1_000_000} " +
                "readMillis=${readNanos / 1_000_000} " +
                "searchMillis=${searchNanos / 1_000_000} " +
                "writeHeapDeltaBytes=${max(0, heapAfterWrite - heapBeforeWrite)} " +
                "readHeapDeltaBytes=${max(0, heapAfterRead - heapBeforeRead)}",
        )
    }

    private fun syntheticEntries(count: Int): List<VectorIndexEntry> =
        (1..count).map { value ->
            val id = value.toLong()
            val angle = value.toDouble() / (count + 1).toDouble() * (Math.PI / 2.0)
            VectorIndexEntry(
                identity = identity(id),
                vectorSpaceId = VECTOR_SPACE,
                vector = unitVector(angle),
            )
        }

    private fun identity(id: Long) = MediaIndexIdentity(
        contentUri = "content://media/external_primary/images/media/$id",
        volumeName = "external_primary",
        mediaStoreId = id,
        modifiedEpochSeconds = 1_700_000_000L + id,
        sizeBytes = 100_000L + id,
    )

    private fun unitVector(angle: Double): EmbeddingVector {
        val values = FloatArray(DIMENSION)
        values[0] = cos(angle).toFloat()
        values[1] = sin(angle).toFloat()
        return EmbeddingVector.checked(values, DIMENSION, VectorNormalization.L2)
    }

    private fun forceGc() {
        repeat(2) {
            System.gc()
            Thread.sleep(20)
        }
    }

    private fun usedHeapBytes(): Long {
        val runtime = Runtime.getRuntime()
        return runtime.totalMemory() - runtime.freeMemory()
    }

    private class MeasuringVectorIndexStore(
        private val delegate: VectorIndexStore,
        private val file: File,
    ) : VectorIndexStore {
        override val vectorSpaceId: String = delegate.vectorSpaceId
        override val dimension: Int = delegate.dimension
        var writeCount: Int = 0
            private set
        var bytesRewritten: Long = 0
            private set

        override fun loadAll(): List<VectorIndexEntry> = delegate.loadAll()

        override fun replaceBatch(entries: List<VectorIndexEntry>): Int {
            val count = delegate.replaceBatch(entries)
            writeCount += 1
            bytesRewritten += file.length()
            return count
        }

        override fun remove(stableKey: String) {
            delegate.remove(stableKey)
        }
    }

    private companion object {
        const val VECTOR_SPACE = "archive-scale-02-space"
        const val DIMENSION = 256
    }
}

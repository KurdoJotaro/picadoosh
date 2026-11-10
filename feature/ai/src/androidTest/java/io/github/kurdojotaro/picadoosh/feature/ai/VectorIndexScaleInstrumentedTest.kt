package io.github.kurdojotaro.picadoosh.feature.ai

import android.os.Build
import android.os.Debug
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VectorIndexScaleInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var testRoot: File

    @Before
    fun createIsolatedTestRoot() {
        assertEquals(35, Build.VERSION.SDK_INT)
        assertEquals(TEST_PACKAGE, context.packageName)
        assertTrue(context.packageName != PRODUCT_PACKAGE)
        testRoot = File(context.noBackupFilesDir, "$TEST_DIRECTORY_PREFIX${UUID.randomUUID()}")
        check(testRoot.mkdirs())
    }

    @After
    fun removeOnlyIsolatedTestRoot() {
        if (!::testRoot.isInitialized) return
        val canonicalRoot = testRoot.canonicalFile
        val noBackupRoot = context.noBackupFilesDir.canonicalFile
        check(canonicalRoot.parentFile == noBackupRoot)
        check(canonicalRoot.name.startsWith(TEST_DIRECTORY_PREFIX))
        check(canonicalRoot.deleteRecursively())
    }

    @Test
    fun persistsReopensAndSearchesTwoThousandOneFiveThousandAndTenThousandEntries() {
        listOf(2_001, 5_000, 10_000).forEach(::measureScale)
    }

    @Test
    fun tenThousandEntriesUseBoundedCheckpointsOnAndroid() {
        val file = File(newDirectory("checkpoint-10000"), TEST_INDEX_FILE)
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
        val vector = unitVector(0.0)
        val before = RuntimeSnapshot.capture()
        val started = SystemClock.elapsedRealtimeNanos()
        session.startByUser(candidates)
        while (session.progress().state == IndexSessionState.RUNNING) {
            val candidate = session.nextCandidate() ?: break
            session.acceptEmbedding(candidate, vector)
        }
        val elapsedMillis = nanosToMillis(SystemClock.elapsedRealtimeNanos() - started)
        val after = RuntimeSnapshot.capture()

        assertEquals(IndexSessionState.COMPLETED, session.progress().state)
        assertEquals(10_000, session.progress().succeeded)
        assertEquals(10_000, session.progress().persisted)
        assertEquals(79, measuringStore.writeCount)
        val reopened = AtomicVectorIndexFile(file, VECTOR_SPACE, DIMENSION).loadAll()
        assertEquals(10_000, reopened.size)
        assertEquals(100, LocalVectorIndex(AtomicVectorIndexFile(file, VECTOR_SPACE, DIMENSION))
            .search(unitVector(0.0), 100).size)

        println(
            "ARCHIVE_SCALE_ANDROID_CHECKPOINT_METRIC api=${Build.VERSION.SDK_INT} " +
                "abi=${Build.SUPPORTED_ABIS.firstOrNull()} count=10000 checkpointSize=128 " +
                "checkpointWrites=${measuringStore.writeCount} " +
                "bytesRewritten=${measuringStore.bytesRewritten} " +
                "fileBytes=${file.length()} elapsedMillis=$elapsedMillis ${after.deltaFrom(before)}",
        )
    }

    @Test
    fun tenThousandOneIsRejectedWithoutDamagingPriorIndex() {
        val file = File(newDirectory("limit"), TEST_INDEX_FILE)
        val store = AtomicVectorIndexFile(file, VECTOR_SPACE, DIMENSION)
        store.replaceBatch(syntheticEntries(3))
        val before = file.readBytes()

        assertFails<IllegalArgumentException> {
            store.replaceBatch(syntheticEntries(10_001))
        }

        assertArrayEquals(before, file.readBytes())
        assertEquals(3, AtomicVectorIndexFile(file, VECTOR_SPACE, DIMENSION).loadAll().size)
    }

    @Test
    fun stagingFailureLeavesPreviousChecksumValidIndexUntouched() {
        val directory = newDirectory("staging-failure")
        val file = File(directory, TEST_INDEX_FILE)
        val store = AtomicVectorIndexFile(file, VECTOR_SPACE, DIMENSION)
        store.replaceBatch(syntheticEntries(3))
        val before = file.readBytes()
        val staging = File(directory, ".$TEST_INDEX_FILE.partial")
        check(staging.mkdir())

        assertFails<Exception> {
            store.replaceBatch(listOf(entry(4, unitVector(0.4))))
        }

        assertArrayEquals(before, file.readBytes())
        assertEquals(3, AtomicVectorIndexFile(file, VECTOR_SPACE, DIMENSION).loadAll().size)
    }

    private fun measureScale(count: Int) {
        val file = File(newDirectory("scale-$count"), TEST_INDEX_FILE)
        val store = AtomicVectorIndexFile(file, VECTOR_SPACE, DIMENSION)
        forceGc()
        val before = RuntimeSnapshot.capture()
        var generated: List<VectorIndexEntry>? = syntheticEntries(count)
        val writeStarted = SystemClock.elapsedRealtimeNanos()
        assertEquals(count, store.replaceBatch(checkNotNull(generated)))
        val writeMillis = nanosToMillis(SystemClock.elapsedRealtimeNanos() - writeStarted)
        generated = null
        forceGc()

        val reopenStarted = SystemClock.elapsedRealtimeNanos()
        var reopened: List<VectorIndexEntry>? = AtomicVectorIndexFile(
            file,
            VECTOR_SPACE,
            DIMENSION,
        ).loadAll()
        val reopenMillis = nanosToMillis(SystemClock.elapsedRealtimeNanos() - reopenStarted)
        val loaded = checkNotNull(reopened)
        assertEquals(count, loaded.size)
        assertEquals(count, loaded.map { it.identity.stableKey }.distinct().size)
        assertEquals(1L, loaded.first { it.identity.mediaStoreId == 1L }.identity.mediaStoreId)
        assertEquals(count.toLong(), loaded.first { it.identity.mediaStoreId == count.toLong() }.identity.mediaStoreId)
        assertArrayEquals(
            unitVector(count.toDouble() / (count + 1).toDouble() * (Math.PI / 2.0)).copyValues(),
            loaded.first { it.identity.mediaStoreId == count.toLong() }.vector.copyValues(),
            0f,
        )
        reopened = null
        forceGc()

        val searchStarted = SystemClock.elapsedRealtimeNanos()
        val hits = LocalVectorIndex(AtomicVectorIndexFile(file, VECTOR_SPACE, DIMENSION))
            .search(unitVector(0.0), 100)
        val searchMillis = nanosToMillis(SystemClock.elapsedRealtimeNanos() - searchStarted)
        assertEquals((1L..100L).toList(), hits.map { it.identity.mediaStoreId })
        assertTrue(file.length() in 1 until 64L * 1024L * 1024L)
        assertFails<VectorIndexFormatException> {
            AtomicVectorIndexFile(file, "$VECTOR_SPACE-wrong", DIMENSION).loadAll()
        }
        assertFails<VectorIndexFormatException> {
            AtomicVectorIndexFile(file, VECTOR_SPACE, DIMENSION + 1).loadAll()
        }
        val after = RuntimeSnapshot.capture()

        println(
            "ARCHIVE_SCALE_ANDROID_METRIC api=${Build.VERSION.SDK_INT} " +
                "abi=${Build.SUPPORTED_ABIS.firstOrNull()} count=$count fileBytes=${file.length()} " +
                "writeMillis=$writeMillis reopenMillis=$reopenMillis " +
                "searchTop100Millis=$searchMillis ${after.deltaFrom(before)}",
        )
    }

    private fun syntheticEntries(count: Int): List<VectorIndexEntry> =
        (1..count).map { value ->
            val angle = value.toDouble() / (count + 1).toDouble() * (Math.PI / 2.0)
            entry(value.toLong(), unitVector(angle))
        }

    private fun entry(id: Long, vector: EmbeddingVector) = VectorIndexEntry(
        identity = identity(id),
        vectorSpaceId = VECTOR_SPACE,
        vector = vector,
    )

    private fun identity(id: Long) = MediaIndexIdentity(
        contentUri = "content://picadoosh.synthetic.archive/images/$id",
        volumeName = "synthetic_test_volume",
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

    private fun newDirectory(name: String): File = File(testRoot, name).also { directory ->
        check(directory.mkdir())
    }

    private fun forceGc() {
        repeat(2) {
            System.gc()
            Thread.sleep(20)
        }
    }

    private fun nanosToMillis(nanos: Long): Long = nanos / 1_000_000L

    private inline fun <reified T : Throwable> assertFails(block: () -> Unit) {
        try {
            block()
            error("Expected ${T::class.java.simpleName}")
        } catch (failure: Throwable) {
            if (failure !is T) throw failure
        }
    }

    private data class RuntimeSnapshot(
        val javaHeapBytes: Long,
        val nativeHeapBytes: Long,
        val pssKb: Long,
        val gcCount: Long?,
        val gcTimeMillis: Long?,
    ) {
        fun deltaFrom(before: RuntimeSnapshot): String =
            "javaHeapDeltaBytes=${max(0, javaHeapBytes - before.javaHeapBytes)} " +
                "nativeHeapDeltaBytes=${max(0, nativeHeapBytes - before.nativeHeapBytes)} " +
                "pssKbBefore=${before.pssKb} pssKbAfter=$pssKb " +
                "gcCountDelta=${nullableDelta(gcCount, before.gcCount)} " +
                "gcTimeMillisDelta=${nullableDelta(gcTimeMillis, before.gcTimeMillis)}"

        companion object {
            fun capture(): RuntimeSnapshot {
                val runtime = Runtime.getRuntime()
                return RuntimeSnapshot(
                    javaHeapBytes = runtime.totalMemory() - runtime.freeMemory(),
                    nativeHeapBytes = Debug.getNativeHeapAllocatedSize(),
                    pssKb = Debug.getPss(),
                    gcCount = Debug.getRuntimeStat("art.gc.gc-count")?.toLongOrNull(),
                    gcTimeMillis = Debug.getRuntimeStat("art.gc.gc-time")?.toLongOrNull(),
                )
            }

            private fun nullableDelta(after: Long?, before: Long?): String =
                if (after == null || before == null) "UNAVAILABLE" else max(0, after - before).toString()
        }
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
        const val TEST_PACKAGE = "io.github.kurdojotaro.picadoosh.feature.ai.test"
        const val PRODUCT_PACKAGE = "io.github.kurdojotaro.picadoosh"
        const val TEST_DIRECTORY_PREFIX = "archive-scale-02-test-"
        const val TEST_INDEX_FILE = "synthetic-vectors.index"
        const val VECTOR_SPACE = "archive-scale-02-android-space"
        const val DIMENSION = 256
    }
}

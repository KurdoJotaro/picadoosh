package io.github.kurdojotaro.picadoosh

import android.content.Context
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionScope
import io.github.kurdojotaro.picadoosh.feature.ai.AtomicVectorIndexFile
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingVector
import io.github.kurdojotaro.picadoosh.feature.ai.MediaIndexIdentity
import io.github.kurdojotaro.picadoosh.feature.ai.VectorIndexEntry
import io.github.kurdojotaro.picadoosh.feature.ai.VectorNormalization
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The two methods are intentionally run in separate instrumentation invocations with an
 * `am force-stop` between them. This distinguishes real process recreation from Activity recreate.
 */
@RunWith(AndroidJUnit4::class)
class QaProcessPersistenceInstrumentedTest {
    @Test
    fun prepareDurableStateBeforeRealProcessStop() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("qa01ProcessPhase") == "prepare")
        assertEquals(35, Build.VERSION.SDK_INT)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        cleanup(context.filesDir)

        val snapshot = AppStatusSnapshot(
            permissionScope = MediaPermissionScope.FULL,
            catalogStatus = CatalogDiagnosticStatus.READY,
            catalogLoadedCount = 12_000,
            catalogTotalCount = 12_000,
            modelStatus = LocalAiModelStatus.READY,
            aiTaskStatus = LocalAiTaskStatus.PAUSED,
            aiProgressPercent = 73,
            indexedCount = 10_000,
            backupStatus = BackupDiagnosticStatus.VERIFIED,
        )
        AppStatusStore(
            context = context,
            preferenceName = PREFERENCE_NAME,
            now = { FIXED_TIME },
            notifyWidgets = {},
        ).publish(snapshot)
        assertTrue(
            context.getSharedPreferences(PREFERENCE_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(FLUSH_SENTINEL, true)
                .commit(),
        )

        val store = indexStore(context.filesDir)
        assertEquals(INDEX_COUNT, store.replaceBatch((1L..INDEX_COUNT.toLong()).map(::entry)))
        assertEquals(INDEX_COUNT, store.loadAll().size)
        assertTrue(indexFile(context.filesDir).isFile)
    }

    @Test
    fun verifyDurableStateAfterRealProcessStopAndCleanTestOnlyFiles() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("qa01ProcessPhase") == "verify")
        assertEquals(35, Build.VERSION.SDK_INT)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val snapshot = AppStatusStore(
            context = context,
            preferenceName = PREFERENCE_NAME,
            notifyWidgets = {},
        ).read()
        assertEquals(12_000, snapshot.catalogLoadedCount)
        assertEquals(12_000, snapshot.catalogTotalCount)
        assertEquals(10_000, snapshot.indexedCount)
        assertEquals(LocalAiTaskStatus.PAUSED, snapshot.aiTaskStatus)
        assertEquals(FIXED_TIME, snapshot.updatedAtEpochMillis)

        val reopened = indexStore(context.filesDir).loadAll()
        assertEquals(INDEX_COUNT, reopened.size)
        assertEquals(
            (1L..INDEX_COUNT.toLong()).map(::entry).map { it.identity.stableKey }.sorted(),
            reopened.map { it.identity.stableKey },
        )

        cleanup(context.filesDir)
        assertFalse(indexFile(context.filesDir).exists())
        assertTrue(context.deleteSharedPreferences(PREFERENCE_NAME))
    }

    private fun indexStore(filesDir: File) = AtomicVectorIndexFile(
        file = indexFile(filesDir),
        vectorSpaceId = VECTOR_SPACE,
        dimension = DIMENSION,
    )

    private fun indexFile(filesDir: File) = File(filesDir, INDEX_FILE_NAME)

    private fun cleanup(filesDir: File) {
        val file = indexFile(filesDir)
        if (file.exists()) check(file.delete())
        File(filesDir, "$INDEX_FILE_NAME.tmp").takeIf(File::exists)?.let { check(it.delete()) }
        InstrumentationRegistry.getInstrumentation().targetContext.deleteSharedPreferences(PREFERENCE_NAME)
    }

    private fun entry(id: Long): VectorIndexEntry {
        val values = FloatArray(DIMENSION)
        values[(id % DIMENSION).toInt()] = 1f
        return VectorIndexEntry(
            identity = MediaIndexIdentity(
                contentUri = "content://picadoosh.qa01/image/$id",
                volumeName = "external_primary",
                mediaStoreId = id,
                modifiedEpochSeconds = id,
                sizeBytes = 1,
            ),
            vectorSpaceId = VECTOR_SPACE,
            vector = EmbeddingVector.checked(values, DIMENSION, VectorNormalization.L2),
        )
    }

    private companion object {
        const val PREFERENCE_NAME = "qa01-process-persistence"
        const val INDEX_FILE_NAME = "qa01-process-persistence.index"
        const val FLUSH_SENTINEL = "qa01-flush-sentinel"
        const val VECTOR_SPACE = "qa01-process-space"
        const val DIMENSION = 8
        const val INDEX_COUNT = 32
        const val FIXED_TIME = 1_800_000_000_000L
    }
}

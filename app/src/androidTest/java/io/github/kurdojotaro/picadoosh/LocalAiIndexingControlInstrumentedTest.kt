package io.github.kurdojotaro.picadoosh

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MediaUriReadability
import io.github.kurdojotaro.picadoosh.feature.ai.AtomicVectorIndexFile
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingGemma2ProductConfig
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingInput
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingVector
import io.github.kurdojotaro.picadoosh.feature.ai.InMemoryVectorIndexStore
import io.github.kurdojotaro.picadoosh.feature.ai.ModelArtifactVerification
import io.github.kurdojotaro.picadoosh.feature.ai.ModelSpaceManifest
import io.github.kurdojotaro.picadoosh.feature.ai.OfflineEmbeddingRuntime
import io.github.kurdojotaro.picadoosh.feature.ai.LocalVectorIndex
import io.github.kurdojotaro.picadoosh.feature.ai.MediaIndexIdentity
import io.github.kurdojotaro.picadoosh.feature.ai.VectorIndexEntry
import io.github.kurdojotaro.picadoosh.feature.ai.VectorNormalization
import java.io.File
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalAiIndexingControlInstrumentedTest {
    @Test
    fun unavailableExternalModelDirectoryReportsMissingWithoutCreatingRuntime() {
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        val directoryLookups = AtomicInteger()
        val context = object : ContextWrapper(targetContext) {
            override fun getExternalFilesDir(type: String?): File? {
                directoryLookups.incrementAndGet()
                return null
            }
        }
        val runtimeCreations = AtomicInteger()
        val modelCheckFinished = CountDownLatch(1)
        val states = CopyOnWriteArrayList<LocalAiSearchUiState>()
        LocalAiSearchController(
            context = context,
            contentResolver = context.contentResolver,
            permissionProvider = { MediaPermissionSnapshot(fullImageAccess = true) },
            readabilityProvider = { MediaUriReadability.READABLE },
            postToMain = { it() },
            publishState = { state ->
                states.add(state)
                if (state.failure != null) modelCheckFinished.countDown()
            },
            runtimeFactory = {
                runtimeCreations.incrementAndGet()
                error("A missing model cannot create a runtime")
            },
            indexStore = InMemoryVectorIndexStore(
                vectorSpaceId = EmbeddingGemma2ProductConfig.manifest.vectorSpaceId,
                dimension = EmbeddingGemma2ProductConfig.EMBEDDING_DIMENSION,
            ),
        ).use { controller ->
            assertEquals(0, directoryLookups.get())
            controller.verifyModelByUser()
            assertTrue(modelCheckFinished.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            assertEquals(LocalAiModelStatus.MISSING, states.last().modelStatus)
            assertEquals(LocalAiFailure.MODEL_UNAVAILABLE, states.last().failure)
            assertEquals(1, directoryLookups.get())
            assertEquals(0, runtimeCreations.get())
        }
    }

    @Test
    fun editingDuringNativeSearchDiscardsOldResultWithoutStartingOverlappingInference() {
        val runtime = BlockingRuntime(blockFirstEmbedding = true)
        withHarness(runtime) { harness ->
            val photo = item(204)
            val dimension = EmbeddingGemma2ProductConfig.EMBEDDING_DIMENSION
            LocalVectorIndex(harness.indexStore).upsert(VectorIndexEntry(
                identity = MediaIndexIdentity(
                    photo.contentUri, photo.volumeName, photo.mediaStoreId,
                    photo.modifiedEpochSeconds, photo.sizeBytes,
                ),
                vectorSpaceId = harness.indexStore.vectorSpaceId,
                vector = EmbeddingVector.checked(
                    FloatArray(dimension).apply { this[0] = 1f },
                    dimension,
                    VectorNormalization.L2,
                ),
            ))
            harness.controller.searchByUser("deniz", listOf(photo))
            assertTrue(runtime.embeddingStarted.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            harness.controller.clearSearchResultsByUser()
            assertEquals(LocalAiTaskStatus.CANCELLING, harness.latest().taskStatus)
            assertEquals(null, harness.latest().submittedQuery)
            harness.controller.searchByUser("eski ara istek", listOf(photo))
            assertEquals(1, runtime.embedCalls.get())

            runtime.allowEmbedding.countDown()
            val cleared = harness.await(LocalAiTaskStatus.IDLE)
            assertEquals(null, cleared.resultItems)
            assertTrue(harness.states.none { it.resultItems != null })

            val started = SystemClock.elapsedRealtimeNanos()
            harness.controller.searchByUser("dağ", listOf(photo))
            val completed = harness.await(LocalAiTaskStatus.COMPLETED)
            val millis = (SystemClock.elapsedRealtimeNanos() - started) / 1_000_000
            assertEquals(2, runtime.embedCalls.get())
            assertEquals("dağ", completed.submittedQuery)
            assertEquals(listOf(photo), completed.resultItems?.map { it.item })
            android.util.Log.i("PicadooshTest", "Controlled one-vector search completed in ${millis}ms")
        }
    }

    @Test
    fun cancelDuringRuntimeInitializationAcknowledgesImmediatelyAndStartsNoInference() {
        val runtime = BlockingRuntime(blockInitialize = true)
        withHarness(runtime) { harness ->
            harness.controller.startIndexingByUser(listOf(item(1)))
            assertTrue(runtime.initializeStarted.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            assertEquals(LocalAiModelStatus.INITIALIZING, harness.latest().modelStatus)

            harness.controller.cancelByUser()
            harness.controller.cancelByUser()
            assertEquals(LocalAiTaskStatus.CANCELLING, harness.latest().taskStatus)
            assertEquals(
                1,
                harness.states.count { it.taskStatus == LocalAiTaskStatus.CANCELLING },
            )

            runtime.allowInitialize.countDown()
            val cancelled = harness.await(LocalAiTaskStatus.CANCELLED)

            assertEquals(0, runtime.embedCalls.get())
            assertEquals(0, cancelled.completed)
            assertEquals(0, cancelled.succeededThisRun)
            assertEquals(0, cancelled.failedThisRun)
            assertEquals(0, cancelled.persistedThisRun)
            assertEquals(LocalAiModelStatus.READY, cancelled.modelStatus)
            assertEquals(0, harness.indexStore.loadAll().size)
            assertTrue(
                harness.states.map(LocalAiSearchUiState::modelStatus).containsAll(
                    listOf(
                        LocalAiModelStatus.VERIFYING,
                        LocalAiModelStatus.VERIFIED,
                        LocalAiModelStatus.INITIALIZING,
                        LocalAiModelStatus.READY,
                    ),
                ),
            )
        }
    }

    @Test
    fun cancelDuringInferenceFinishesCurrentNativeCallButDoesNotAcceptItsResult() {
        val runtime = BlockingRuntime(blockFirstEmbedding = true)
        withHarness(runtime) { harness ->
            harness.controller.startIndexingByUser(listOf(item(1), item(2)))
            assertTrue(runtime.embeddingStarted.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))

            harness.controller.cancelByUser()
            assertEquals(LocalAiTaskStatus.CANCELLING, harness.latest().taskStatus)
            runtime.allowEmbedding.countDown()
            val cancelled = harness.await(LocalAiTaskStatus.CANCELLED)

            assertEquals(1, runtime.embedCalls.get())
            assertEquals(0, cancelled.completed)
            assertEquals(0, cancelled.succeededThisRun)
            assertEquals(0, cancelled.failedThisRun)
            assertEquals(0, cancelled.persistedThisRun)
            assertEquals(0, harness.indexStore.loadAll().size)
        }
    }

    @Test
    fun pauseWaitsForCurrentInferenceThenResumeProcessesOnlyRemainingCandidate() {
        val runtime = BlockingRuntime(blockFirstEmbedding = true)
        withHarness(runtime) { harness ->
            harness.controller.startIndexingByUser(listOf(item(1), item(2)))
            assertTrue(runtime.embeddingStarted.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))

            harness.controller.pauseByUser()
            assertEquals(LocalAiTaskStatus.PAUSING, harness.latest().taskStatus)
            runtime.allowEmbedding.countDown()
            val paused = harness.await(LocalAiTaskStatus.PAUSED)

            assertEquals(1, runtime.embedCalls.get())
            assertEquals(1, paused.completed)
            assertEquals(1, paused.succeededThisRun)
            assertEquals(0, paused.failedThisRun)
            assertEquals(1, paused.persistedThisRun)
            assertEquals(1, harness.indexStore.loadAll().size)

            harness.controller.resumeByUser()
            val completed = harness.await(LocalAiTaskStatus.COMPLETED)

            assertEquals(2, runtime.embedCalls.get())
            assertEquals(2, completed.completed)
            assertEquals(2, completed.succeededThisRun)
            assertEquals(0, completed.failedThisRun)
            assertEquals(2, completed.persistedThisRun)
            assertEquals(2, harness.indexStore.loadAll().size)
        }
    }

    @Test
    fun cancelFromPausedStateFlushesOnceAndDoesNotResumeWork() {
        val runtime = BlockingRuntime(blockFirstEmbedding = true)
        withHarness(runtime) { harness ->
            harness.controller.startIndexingByUser(listOf(item(1), item(2)))
            assertTrue(runtime.embeddingStarted.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))

            harness.controller.pauseByUser()
            runtime.allowEmbedding.countDown()
            val paused = harness.await(LocalAiTaskStatus.PAUSED)
            assertEquals(1, paused.completed)
            assertEquals(1, harness.indexStore.loadAll().size)

            harness.controller.cancelByUser()
            assertEquals(LocalAiTaskStatus.CANCELLING, harness.latest().taskStatus)
            val cancelled = harness.await(LocalAiTaskStatus.CANCELLED)

            assertEquals(1, runtime.embedCalls.get())
            assertEquals(1, cancelled.completed)
            assertEquals(1, cancelled.succeededThisRun)
            assertEquals(1, cancelled.persistedThisRun)
            assertEquals(1, harness.indexStore.loadAll().size)
        }
    }

    @Test
    fun recreatedControllerProcessesOnlyCandidatesMissingFromCheckpoint() {
        val firstRuntime = BlockingRuntime(blockFirstEmbedding = true)
        withHarness(firstRuntime) { harness ->
            val candidates = listOf(item(1), item(2))
            harness.controller.startIndexingByUser(candidates)
            assertTrue(firstRuntime.embeddingStarted.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            harness.controller.pauseByUser()
            firstRuntime.allowEmbedding.countDown()
            harness.await(LocalAiTaskStatus.PAUSED)
            harness.controller.cancelByUser()
            harness.await(LocalAiTaskStatus.CANCELLED)
            assertEquals(1, harness.indexStore.loadAll().size)
            harness.controller.close()

            val secondRuntime = BlockingRuntime()
            val secondStates = CopyOnWriteArrayList<LocalAiSearchUiState>()
            val secondController = createController(
                context = harness.context,
                modelFile = harness.modelFile,
                indexStore = harness.indexStore,
                runtime = secondRuntime,
                states = secondStates,
            )
            try {
                val secondHarness = Harness(
                    context = harness.context,
                    modelFile = harness.modelFile,
                    controller = secondController,
                    runtime = secondRuntime,
                    indexStore = harness.indexStore,
                    states = secondStates,
                )
                secondController.startIndexingByUser(candidates)
                val completed = secondHarness.await(LocalAiTaskStatus.COMPLETED)

                assertEquals(1, secondRuntime.embedCalls.get())
                assertEquals(1, completed.completed)
                assertEquals(1, completed.succeededThisRun)
                assertEquals(1, completed.persistedThisRun)
                assertEquals(1, completed.existingIndexedCount)
                assertEquals(2, completed.indexedCount)
                assertEquals(2, harness.indexStore.loadAll().size)
            } finally {
                secondController.close()
            }
        }
    }

    private fun withHarness(runtime: BlockingRuntime, block: (Harness) -> Unit) {
        assertEquals(35, Build.VERSION.SDK_INT)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.cacheDir, "$TEST_DIRECTORY_PREFIX${UUID.randomUUID()}")
        check(root.mkdirs())
        val modelFile = File(root, EmbeddingGemma2ProductConfig.MODEL_FILE_NAME).apply {
            writeBytes(byteArrayOf(1))
        }
        val indexStore = AtomicVectorIndexFile(
            file = File(root, TEST_INDEX_FILE),
            vectorSpaceId = EmbeddingGemma2ProductConfig.manifest.vectorSpaceId,
            dimension = EmbeddingGemma2ProductConfig.EMBEDDING_DIMENSION,
        )
        val states = CopyOnWriteArrayList<LocalAiSearchUiState>()
        val controller = createController(
            context = context,
            modelFile = modelFile,
            indexStore = indexStore,
            runtime = runtime,
            states = states,
        )
        try {
            block(Harness(context, modelFile, controller, runtime, indexStore, states))
        } finally {
            runtime.allowInitialize.countDown()
            runtime.allowEmbedding.countDown()
            controller.close()
            val canonicalRoot = root.canonicalFile
            val cacheRoot = context.cacheDir.canonicalFile
            check(canonicalRoot.parentFile == cacheRoot)
            check(canonicalRoot.name.startsWith(TEST_DIRECTORY_PREFIX))
            check(canonicalRoot.deleteRecursively())
        }
    }

    private fun createController(
        context: Context,
        modelFile: File,
        indexStore: AtomicVectorIndexFile,
        runtime: BlockingRuntime,
        states: CopyOnWriteArrayList<LocalAiSearchUiState>,
    ) = LocalAiSearchController(
        context = context,
        contentResolver = context.contentResolver,
        permissionProvider = { MediaPermissionSnapshot(fullImageAccess = true) },
        readabilityProvider = { MediaUriReadability.READABLE },
        postToMain = { action -> action() },
        publishState = states::add,
        runtimeFactory = { runtime },
        modelFile = modelFile,
        indexStore = indexStore,
        artifactVerifier = { ModelArtifactVerification.Verified(it, "synthetic-test") },
        imageBytesReader = { ByteArray(it.sizeBytes.toInt()) { 7 } },
        embeddingInputPreparer = { it },
    )

    private fun item(id: Long) = MediaCatalogItem(
        mediaStoreId = id,
        volumeName = "external_primary",
        contentUri = "content://picadoosh.synthetic/image/$id",
        kind = MediaKind.IMAGE,
        displayName = "synthetic-$id.jpg",
        mimeType = "image/jpeg",
        sizeBytes = 4,
        modifiedEpochSeconds = id,
    )

    private data class Harness(
        val context: Context,
        val modelFile: File,
        val controller: LocalAiSearchController,
        val runtime: BlockingRuntime,
        val indexStore: AtomicVectorIndexFile,
        val states: CopyOnWriteArrayList<LocalAiSearchUiState>,
    ) {
        fun latest(): LocalAiSearchUiState = states.last()

        fun await(status: LocalAiTaskStatus): LocalAiSearchUiState {
            val deadline = SystemClock.uptimeMillis() + TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS)
            while (SystemClock.uptimeMillis() < deadline) {
                states.lastOrNull { it.taskStatus == status }?.let { return it }
                Thread.sleep(10)
            }
            error("Timed out waiting for $status; latest=${states.lastOrNull()}")
        }
    }

    private class BlockingRuntime(
        blockInitialize: Boolean = false,
        blockFirstEmbedding: Boolean = false,
    ) : OfflineEmbeddingRuntime {
        override val manifest: ModelSpaceManifest = EmbeddingGemma2ProductConfig.manifest
        val initializeStarted = CountDownLatch(1)
        val allowInitialize = CountDownLatch(if (blockInitialize) 1 else 0)
        val embeddingStarted = CountDownLatch(1)
        val allowEmbedding = CountDownLatch(if (blockFirstEmbedding) 1 else 0)
        val embedCalls = AtomicInteger(0)

        override fun initialize(
            verifiedModel: ModelArtifactVerification.Verified,
            cacheDirectory: File,
        ) {
            initializeStarted.countDown()
            check(allowInitialize.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
        }

        override fun embed(input: EmbeddingInput): EmbeddingVector {
            embedCalls.incrementAndGet()
            embeddingStarted.countDown()
            check(allowEmbedding.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            val values = FloatArray(EmbeddingGemma2ProductConfig.EMBEDDING_DIMENSION)
            values[0] = 1f
            return EmbeddingVector.checked(
                values,
                EmbeddingGemma2ProductConfig.EMBEDDING_DIMENSION,
                VectorNormalization.L2,
            )
        }

        override fun close() = Unit
    }

    private companion object {
        const val TIMEOUT_SECONDS = 20L
        const val TEST_DIRECTORY_PREFIX = "archive-scale-02-control-test-"
        const val TEST_INDEX_FILE = "control-test.index"
    }
}

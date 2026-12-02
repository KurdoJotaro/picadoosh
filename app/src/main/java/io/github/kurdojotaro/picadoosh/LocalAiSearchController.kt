package io.github.kurdojotaro.picadoosh

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MediaUriReadability
import io.github.kurdojotaro.picadoosh.feature.ai.AtomicVectorIndexFile
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingGemma2ProductConfig
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingInput
import io.github.kurdojotaro.picadoosh.feature.ai.IncrementalIndexSession
import io.github.kurdojotaro.picadoosh.feature.ai.IndexCandidate
import io.github.kurdojotaro.picadoosh.feature.ai.IndexSessionState
import io.github.kurdojotaro.picadoosh.feature.ai.IndexableMediaKind
import io.github.kurdojotaro.picadoosh.feature.ai.LocalVectorIndex
import io.github.kurdojotaro.picadoosh.feature.ai.MediaIndexIdentity
import io.github.kurdojotaro.picadoosh.feature.ai.ModelArtifactVerification
import io.github.kurdojotaro.picadoosh.feature.ai.ModelArtifactVerifier
import io.github.kurdojotaro.picadoosh.feature.ai.OfflineEmbeddingRuntime
import io.github.kurdojotaro.picadoosh.feature.ai.VectorIndexStore
import io.github.kurdojotaro.picadoosh.feature.ai.runtime.LiteRtOfflineEmbeddingRuntime
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

internal class LocalAiSearchController(
    private val context: Context,
    private val contentResolver: ContentResolver,
    private val permissionProvider: () -> MediaPermissionSnapshot,
    private val readabilityProvider: (MediaCatalogItem) -> MediaUriReadability,
    private val postToMain: (() -> Unit) -> Unit,
    private val publishState: (LocalAiSearchUiState) -> Unit,
    private val executor: ExecutorService = Executors.newSingleThreadExecutor(),
    private val runtimeFactory: () -> OfflineEmbeddingRuntime = {
        LiteRtOfflineEmbeddingRuntime(EmbeddingGemma2ProductConfig.manifest)
    },
    private val modelFile: File? = null,
    private val indexStore: VectorIndexStore = AtomicVectorIndexFile(
        file = File(context.noBackupFilesDir, "ai/embeddinggemma2-256.index"),
        vectorSpaceId = EmbeddingGemma2ProductConfig.manifest.vectorSpaceId,
        dimension = EmbeddingGemma2ProductConfig.EMBEDDING_DIMENSION,
    ),
    private val artifactVerifier: (File) -> ModelArtifactVerification = { file ->
        ModelArtifactVerifier.verify(file, EmbeddingGemma2ProductConfig.artifactExpectation)
    },
    private val imageBytesReader: ((MediaCatalogItem) -> ByteArray)? = null,
    private val embeddingInputPreparer: (ByteArray) -> ByteArray = AndroidAiImageInputPreparer::prepare,
) : AutoCloseable {
    private val generation = AtomicLong(0)
    private val generationPublisher = LocalAiGenerationPublisher(
        generation = generation,
        isClosed = { closed },
        postToMain = postToMain,
    )
    private val controlLock = Object()
    private val index = LocalVectorIndex(indexStore)

    @Volatile
    private var pauseRequested = false

    @Volatile
    private var cancelRequested = false

    @Volatile
    private var closed = false

    private var runtime: OfflineEmbeddingRuntime? = null
    private var state = LocalAiSearchUiState()

    fun verifyModelByUser() {
        if (state.busy || state.modelStatus == LocalAiModelStatus.VERIFYING || closed) return
        val taskGeneration = generation.incrementAndGet()
        publish { copy(modelStatus = LocalAiModelStatus.VERIFYING, failure = null) }
        executor.execute {
            try {
                when (verifyModelArtifact()) {
                    is ModelArtifactVerification.Verified -> {
                        val indexedCount = safeIndexCount()
                        publishIfCurrent(taskGeneration) {
                            copy(
                                modelStatus = if (runtime == null) {
                                    LocalAiModelStatus.VERIFIED
                                } else {
                                    LocalAiModelStatus.READY
                                },
                                indexedCount = indexedCount,
                                failure = null,
                            )
                        }
                    }
                    ModelArtifactVerification.Missing -> publishIfCurrent(taskGeneration) {
                        copy(modelStatus = LocalAiModelStatus.MISSING, failure = LocalAiFailure.MODEL_UNAVAILABLE)
                    }
                    else -> publishIfCurrent(taskGeneration) {
                        copy(modelStatus = LocalAiModelStatus.INVALID, failure = LocalAiFailure.MODEL_UNAVAILABLE)
                    }
                }
            } catch (failure: Throwable) {
                publishIfCurrent(taskGeneration) {
                    copy(
                        modelStatus = LocalAiModelStatus.INVALID,
                        taskStatus = LocalAiTaskStatus.FAILED,
                        failure = classify(failure),
                    )
                }
            }
        }
    }

    fun startIndexingByUser(items: List<MediaCatalogItem>) {
        startIndexingByUser { _, _ ->
            IndexCandidateInventoryResult.Complete(items.filter { it.kind == MediaKind.IMAGE })
        }
    }

    fun startIndexingByUser(
        candidateSource: (MediaPermissionSnapshot, () -> Boolean) -> IndexCandidateInventoryResult,
    ) {
        if (state.busy || state.modelStatus == LocalAiModelStatus.VERIFYING || closed) return
        val permissionAtStart = permissionProvider()
        if (!permissionAtStart.fullImageAccess && !permissionAtStart.selectedVisualAccess) {
            publish {
                copy(
                    taskStatus = LocalAiTaskStatus.FAILED,
                    completed = 0,
                    total = 0,
                    succeededThisRun = 0,
                    failedThisRun = 0,
                    persistedThisRun = 0,
                    existingIndexedCount = 0,
                    failure = LocalAiFailure.PERMISSION_CHANGED,
                )
            }
            return
        }
        cancelRequested = false
        pauseRequested = false
        val taskGeneration = generation.incrementAndGet()
        publish {
            copy(
                taskStatus = LocalAiTaskStatus.INDEXING,
                completed = 0,
                total = 0,
                succeededThisRun = 0,
                failedThisRun = 0,
                persistedThisRun = 0,
                existingIndexedCount = 0,
                resultItems = null,
                searchAttempted = false,
                submittedQuery = null,
                failure = null,
            )
        }
        executor.execute {
            when (val inventory = candidateSource(permissionAtStart) { taskIsCancelled(taskGeneration) }) {
                is IndexCandidateInventoryResult.Complete -> {
                    if (inventory.items.isEmpty()) {
                        publishFailure(taskGeneration, LocalAiFailure.MEDIA_UNAVAILABLE)
                    } else {
                        runIndexing(taskGeneration, permissionAtStart, inventory.items)
                    }
                }
                IndexCandidateInventoryResult.PermissionChanged ->
                    publishFailure(taskGeneration, LocalAiFailure.PERMISSION_CHANGED)
                IndexCandidateInventoryResult.RefreshRequired ->
                    publishFailure(taskGeneration, LocalAiFailure.CATALOG_CHANGED)
                IndexCandidateInventoryResult.QueryFailed ->
                    publishFailure(taskGeneration, LocalAiFailure.MEDIA_UNAVAILABLE)
                IndexCandidateInventoryResult.CapacityExceeded ->
                    publishFailure(taskGeneration, LocalAiFailure.CAPACITY_EXCEEDED)
                IndexCandidateInventoryResult.Cancelled -> publishIfCurrent(taskGeneration) {
                    copy(taskStatus = LocalAiTaskStatus.CANCELLED, failure = null)
                }
            }
        }
    }

    fun pauseByUser() {
        if (state.taskStatus != LocalAiTaskStatus.INDEXING) return
        pauseRequested = true
        publish { copy(taskStatus = LocalAiTaskStatus.PAUSING) }
    }

    fun resumeByUser() {
        if (state.taskStatus != LocalAiTaskStatus.PAUSED) return
        synchronized(controlLock) {
            pauseRequested = false
            controlLock.notifyAll()
        }
        publish { copy(taskStatus = LocalAiTaskStatus.INDEXING) }
    }

    fun cancelByUser() {
        if (!state.busy || state.taskStatus == LocalAiTaskStatus.CANCELLING) return
        val cancellingSearch = state.taskStatus == LocalAiTaskStatus.SEARCHING
        cancelRequested = true
        publish {
            copy(
                taskStatus = LocalAiTaskStatus.CANCELLING,
                resultItems = if (cancellingSearch) null else resultItems,
                searchAttempted = cancellingSearch || searchAttempted,
                failure = null,
            )
        }
        synchronized(controlLock) {
            pauseRequested = false
            controlLock.notifyAll()
        }
    }

    fun clearSearchResultsByUser() {
        if (state.submittedQuery == null || closed) return
        if (state.taskStatus == LocalAiTaskStatus.SEARCHING) cancelByUser()
        publish {
            copy(
                taskStatus = if (busy) taskStatus else LocalAiTaskStatus.IDLE,
                resultItems = null,
                searchAttempted = false,
                submittedQuery = null,
                failure = null,
            )
        }
    }

    fun hideUnavailableSearchResult(item: MediaCatalogItem) {
        publish { copy(resultItems = resultItems?.filterNot { it.item == item }) }
    }

    fun searchByUser(query: String, currentCatalog: List<MediaCatalogItem>) {
        searchByUser(query) { _, _, _ -> IndexCandidateInventoryResult.Complete(currentCatalog) }
    }

    fun searchByUser(
        query: String,
        candidateSource: (
            MediaPermissionSnapshot,
            Set<String>,
            () -> Boolean,
        ) -> IndexCandidateInventoryResult,
    ) {
        val submitted = query.trim()
        if (state.busy || state.modelStatus == LocalAiModelStatus.VERIFYING || closed ||
            submitted.isEmpty()
        ) return
        val taskGeneration = generation.incrementAndGet()
        val permissionAtStart = permissionProvider()
        if (!permissionAtStart.fullImageAccess && !permissionAtStart.selectedVisualAccess) {
            publish {
                copy(
                    taskStatus = LocalAiTaskStatus.FAILED,
                    resultItems = null,
                    searchAttempted = true,
                    submittedQuery = submitted,
                    failure = LocalAiFailure.PERMISSION_CHANGED,
                )
            }
            return
        }
        publish {
            copy(
                taskStatus = LocalAiTaskStatus.SEARCHING,
                resultItems = null,
                searchAttempted = true,
                submittedQuery = submitted,
                failure = null,
            )
        }
        cancelRequested = false
        executor.execute {
            try {
                val indexedStableKeys = indexStore.loadAll()
                    .mapTo(hashSetOf()) { entry -> entry.identity.stableKey }
                val currentCatalog = when (
                    val inventory = candidateSource(
                        permissionAtStart,
                        indexedStableKeys,
                    ) { taskIsCancelled(taskGeneration) }
                ) {
                    is IndexCandidateInventoryResult.Complete -> inventory.items
                    IndexCandidateInventoryResult.PermissionChanged -> throw PermissionChangedException()
                    IndexCandidateInventoryResult.RefreshRequired -> throw CatalogChangedException()
                    IndexCandidateInventoryResult.QueryFailed -> throw MediaUnavailableException()
                    IndexCandidateInventoryResult.CapacityExceeded -> throw CapacityExceededException()
                    IndexCandidateInventoryResult.Cancelled -> throw TaskCancelledException()
                }
                val activeRuntime = ensureRuntime(taskGeneration)
                requireTaskActive(taskGeneration)
                if (permissionProvider() != permissionAtStart) throw PermissionChangedException()
                val vector = activeRuntime.embed(EmbeddingInput.Text(submitted))
                requireTaskActive(taskGeneration)
                if (permissionProvider() != permissionAtStart) throw PermissionChangedException()
                val currentImageKeys = currentCatalog.asSequence()
                    .filter { item -> item.kind == MediaKind.IMAGE }
                    .map { item -> "${item.volumeName}:${item.mediaStoreId}" }
                    .toSet()
                val currentByKey = currentCatalog.associateBy { "${it.volumeName}:${it.mediaStoreId}" }
                val hits = index.searchCurrent(vector, currentImageKeys, SEARCH_LIMIT) { identity ->
                    requireTaskActive(taskGeneration)
                    requirePermissionUnchanged(permissionAtStart)
                    val item = currentByKey[identity.stableKey]
                    item != null && item.toIndexIdentity() == identity &&
                        readabilityProvider(item) == MediaUriReadability.READABLE
                }
                val resolved = LocalAiSearchPresentation.resolveCurrentImages(
                    hits = hits,
                    currentCatalog = currentCatalog,
                    isReadable = { item ->
                        readabilityProvider(item) == MediaUriReadability.READABLE
                    },
                )
                requireTaskActive(taskGeneration)
                requirePermissionUnchanged(permissionAtStart)
                publishSearchCompletion(taskGeneration) {
                    copy(
                        taskStatus = LocalAiTaskStatus.COMPLETED,
                        indexedCount = indexedStableKeys.size,
                        resultItems = resolved,
                        failure = null,
                    )
                }
            } catch (_: TaskCancelledException) {
                publishIfCurrent(taskGeneration) { searchCancelled() }
            } catch (failure: Throwable) {
                publishSearchCompletion(taskGeneration) {
                    copy(taskStatus = LocalAiTaskStatus.FAILED, failure = classify(failure))
                }
            }
        }
    }

    fun invalidateCatalog() {
        generation.incrementAndGet()
        cancelRequested = true
        synchronized(controlLock) {
            pauseRequested = false
            controlLock.notifyAll()
        }
        publish {
            copy(
                taskStatus = if (busy) LocalAiTaskStatus.CANCELLED else LocalAiTaskStatus.IDLE,
                modelStatus = modelStatus.afterInterruptedInitialization(),
                completed = 0,
                total = 0,
                succeededThisRun = 0,
                failedThisRun = 0,
                persistedThisRun = 0,
                existingIndexedCount = 0,
                resultItems = null,
                searchAttempted = false,
                submittedQuery = null,
                failure = null,
            )
        }
    }

    private fun runIndexing(
        taskGeneration: Long,
        permissionAtStart: MediaPermissionSnapshot,
        items: List<MediaCatalogItem>,
    ) {
        try {
            val candidatesByStableKey = items.associateBy { item -> "${item.volumeName}:${item.mediaStoreId}" }
            val pendingIdentities = index.pendingIdentities(items.map { item -> item.toIndexIdentity() })
            val candidates = pendingIdentities.map { identity ->
                IndexCandidate(identity, IndexableMediaKind.IMAGE)
            }
            val projectedStableKeys = indexStore.loadAll()
                .mapTo(hashSetOf()) { it.identity.stableKey }
                .apply { addAll(candidates.map { it.identity.stableKey }) }
            if (projectedStableKeys.size > MAX_INDEX_ENTRIES) {
                publishFailure(taskGeneration, LocalAiFailure.CAPACITY_EXCEEDED)
                return
            }
            val session = IncrementalIndexSession(
                vectorSpaceId = EmbeddingGemma2ProductConfig.manifest.vectorSpaceId,
                expectedDimension = EmbeddingGemma2ProductConfig.EMBEDDING_DIMENSION,
                index = index,
            )
            session.startByUser(candidates)
            var persistedIndexCount = safeIndexCount()
            val existingIndexCount = persistedIndexCount
            publishIfCurrent(taskGeneration) {
                copy(
                    taskStatus = if (candidates.isEmpty()) {
                        LocalAiTaskStatus.COMPLETED
                    } else {
                        LocalAiTaskStatus.INDEXING
                    },
                    completed = 0,
                    total = candidates.size,
                    succeededThisRun = 0,
                    failedThisRun = 0,
                    persistedThisRun = 0,
                    existingIndexedCount = existingIndexCount,
                    indexedCount = persistedIndexCount,
                    failure = null,
                )
            }
            if (candidates.isEmpty()) return
            requireTaskActive(taskGeneration)
            val activeRuntime = ensureRuntime(taskGeneration)
            requireTaskActive(taskGeneration)
            while (session.progress().state == IndexSessionState.RUNNING) {
                if (pauseRequested) {
                    session.pauseByUser()
                    val paused = session.progress()
                    persistedIndexCount = paused.storedEntryCount ?: persistedIndexCount
                    publishIfCurrent(taskGeneration) {
                        copy(
                            taskStatus = LocalAiTaskStatus.PAUSED,
                            completed = paused.processed,
                            succeededThisRun = paused.succeeded,
                            failedThisRun = paused.failed,
                            persistedThisRun = paused.persisted,
                            indexedCount = persistedIndexCount,
                        )
                    }
                    awaitUserControl(taskGeneration)
                    if (!cancelRequested && generation.get() == taskGeneration && !closed) {
                        session.resumeByUser()
                    }
                } else {
                    awaitUserControl(taskGeneration)
                }
                if (cancelRequested || generation.get() != taskGeneration || closed) {
                    finishIndexCancellation(taskGeneration, session, persistedIndexCount)
                    return
                }
                requirePermissionUnchanged(permissionAtStart)
                val candidate = session.nextCandidate() ?: break
                try {
                    val item = checkNotNull(candidatesByStableKey[candidate.identity.stableKey])
                    val bytes = embeddingInputPreparer(readExactImage(item))
                    requirePermissionUnchanged(permissionAtStart)
                    requireTaskActive(taskGeneration)
                    val vector = activeRuntime.embed(EmbeddingInput.ImageBytes(bytes))
                    if (cancelRequested || generation.get() != taskGeneration || closed) {
                        finishIndexCancellation(taskGeneration, session, persistedIndexCount)
                        return
                    }
                    requirePermissionUnchanged(permissionAtStart)
                    session.acceptEmbedding(candidate, vector)
                } catch (_: TaskCancelledException) {
                    finishIndexCancellation(taskGeneration, session, persistedIndexCount)
                    return
                } catch (_: MediaTooLargeException) {
                    session.rejectCurrent(candidate)
                    publishIndexProgress(taskGeneration, session, persistedIndexCount)
                    continue
                } catch (_: MediaUnavailableException) {
                    session.rejectCurrent(candidate)
                    publishIndexProgress(taskGeneration, session, persistedIndexCount)
                    continue
                } catch (_: AndroidAiImageInputPreparer.ImageDecodeException) {
                    session.rejectCurrent(candidate)
                    publishIndexProgress(taskGeneration, session, persistedIndexCount)
                    continue
                } catch (failure: Throwable) {
                    session.failCurrent(candidate)
                    val failed = session.progress()
                    persistedIndexCount = failed.storedEntryCount ?: persistedIndexCount
                    publishIndexFailure(
                        taskGeneration = taskGeneration,
                        failure = classify(failure),
                        progress = failed,
                        persistedIndexCount = persistedIndexCount,
                    )
                    return
                }
                val progress = session.progress()
                persistedIndexCount = progress.storedEntryCount ?: persistedIndexCount
                publishIfCurrent(taskGeneration) {
                    copy(
                        taskStatus = if (pauseRequested) {
                            LocalAiTaskStatus.PAUSING
                        } else {
                            LocalAiTaskStatus.INDEXING
                        },
                        completed = progress.processed,
                        total = progress.total,
                        succeededThisRun = progress.succeeded,
                        failedThisRun = progress.failed,
                        persistedThisRun = progress.persisted,
                        indexedCount = persistedIndexCount,
                    )
                }
            }
            val completed = session.progress()
            persistedIndexCount = completed.storedEntryCount ?: persistedIndexCount
            publishIfCurrent(taskGeneration) {
                copy(
                    taskStatus = LocalAiTaskStatus.COMPLETED,
                    completed = completed.processed,
                    total = completed.total,
                    succeededThisRun = completed.succeeded,
                    failedThisRun = completed.failed,
                    persistedThisRun = completed.persisted,
                    indexedCount = persistedIndexCount,
                    failure = null,
                )
            }
        } catch (_: TaskCancelledException) {
            publishIfCurrent(taskGeneration) {
                copy(taskStatus = LocalAiTaskStatus.CANCELLED, failure = null)
            }
        } catch (failure: Throwable) {
            publishFailure(taskGeneration, classify(failure))
        }
    }

    private fun ensureRuntime(taskGeneration: Long): OfflineEmbeddingRuntime {
        runtime?.let { return it }
        requireTaskActive(taskGeneration)
        publishIfCurrent(taskGeneration) { copy(modelStatus = LocalAiModelStatus.VERIFYING) }
        val verification = try {
            verifyModelArtifact()
        } catch (failure: Throwable) {
            publishIfCurrent(taskGeneration) { copy(modelStatus = LocalAiModelStatus.INVALID) }
            throw failure
        }
        if (verification !is ModelArtifactVerification.Verified) {
            publishIfCurrent(taskGeneration) {
                copy(
                    modelStatus = if (verification == ModelArtifactVerification.Missing) {
                        LocalAiModelStatus.MISSING
                    } else {
                        LocalAiModelStatus.INVALID
                    },
                )
            }
            throw ModelUnavailableException()
        }
        publishIfCurrent(taskGeneration) { copy(modelStatus = LocalAiModelStatus.VERIFIED) }
        requireTaskActive(taskGeneration)
        publishIfCurrent(taskGeneration) { copy(modelStatus = LocalAiModelStatus.INITIALIZING) }
        val created = try {
            val cacheDirectory = File(context.codeCacheDir, "embeddinggemma2-runtime")
            initializeLocalAiRuntime(
                runtime = runtimeFactory(),
                verifiedModel = verification,
                cacheDirectory = cacheDirectory,
            ) {
                if (closed || generation.get() != taskGeneration) throw TaskCancelledException()
            }
        } catch (failure: Throwable) {
            publishIfCurrent(taskGeneration) { copy(modelStatus = LocalAiModelStatus.VERIFIED) }
            throw failure
        }
        runtime = created
        publishIfCurrent(taskGeneration) { copy(modelStatus = LocalAiModelStatus.READY) }
        requireTaskActive(taskGeneration)
        return created
    }

    private fun verifyModelArtifact(): ModelArtifactVerification {
        val file = modelFile ?: context.getExternalFilesDir("models")?.let { directory ->
            File(directory, EmbeddingGemma2ProductConfig.MODEL_FILE_NAME)
        } ?: return ModelArtifactVerification.Missing
        return artifactVerifier(file)
    }

    private fun readExactImage(item: MediaCatalogItem): ByteArray {
        if (item.kind != MediaKind.IMAGE) throw MediaUnavailableException()
        if (item.sizeBytes !in 1..MAX_IMAGE_BYTES.toLong()) throw MediaTooLargeException()
        if (readabilityProvider(item) != MediaUriReadability.READABLE) throw MediaUnavailableException()
        val uri = Uri.parse(item.contentUri)
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) throw MediaUnavailableException()
        val bytes = imageBytesReader?.invoke(item) ?: contentResolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream(item.sizeBytes.toInt())
            val buffer = ByteArray(64 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_IMAGE_BYTES) throw MediaTooLargeException()
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        } ?: throw MediaUnavailableException()
        if (bytes.size.toLong() != item.sizeBytes) throw MediaUnavailableException()
        if (readabilityProvider(item) != MediaUriReadability.READABLE) throw MediaUnavailableException()
        return bytes
    }

    private fun requirePermissionUnchanged(expected: MediaPermissionSnapshot) {
        if (permissionProvider() != expected) throw PermissionChangedException()
    }

    private fun requireTaskActive(taskGeneration: Long) {
        if (taskIsCancelled(taskGeneration)) {
            throw TaskCancelledException()
        }
    }

    private fun taskIsCancelled(taskGeneration: Long): Boolean =
        cancelRequested || generation.get() != taskGeneration || closed

    private fun awaitUserControl(taskGeneration: Long) {
        synchronized(controlLock) {
            while (pauseRequested && !cancelRequested && generation.get() == taskGeneration && !closed) {
                controlLock.wait()
            }
        }
    }

    private fun safeIndexCount(): Int = indexStore.loadAll().size

    private fun finishIndexCancellation(
        taskGeneration: Long,
        session: IncrementalIndexSession,
        previousIndexCount: Int,
    ) {
        session.cancelByUser()
        val cancelled = session.progress()
        publishIfCurrent(taskGeneration) {
            copy(
                taskStatus = LocalAiTaskStatus.CANCELLED,
                completed = cancelled.processed,
                total = cancelled.total,
                succeededThisRun = cancelled.succeeded,
                failedThisRun = cancelled.failed,
                persistedThisRun = cancelled.persisted,
                indexedCount = cancelled.storedEntryCount ?: previousIndexCount,
                failure = null,
            )
        }
    }

    private fun publishIndexFailure(
        taskGeneration: Long,
        failure: LocalAiFailure,
        progress: io.github.kurdojotaro.picadoosh.feature.ai.IndexProgress,
        persistedIndexCount: Int,
    ) {
        publishIfCurrent(taskGeneration) {
            copy(
                taskStatus = LocalAiTaskStatus.FAILED,
                completed = progress.processed,
                total = progress.total,
                succeededThisRun = progress.succeeded,
                failedThisRun = progress.failed,
                persistedThisRun = progress.persisted,
                indexedCount = persistedIndexCount,
                failure = failure,
            )
        }
    }

    private fun publishIndexProgress(
        taskGeneration: Long,
        session: IncrementalIndexSession,
        previousIndexCount: Int,
    ) {
        val progress = session.progress()
        publishIfCurrent(taskGeneration) {
            copy(
                taskStatus = if (progress.state == IndexSessionState.COMPLETED) {
                    LocalAiTaskStatus.COMPLETED
                } else {
                    LocalAiTaskStatus.INDEXING
                },
                completed = progress.processed,
                total = progress.total,
                succeededThisRun = progress.succeeded,
                failedThisRun = progress.failed,
                persistedThisRun = progress.persisted,
                indexedCount = progress.storedEntryCount ?: previousIndexCount,
                failure = null,
            )
        }
    }

    private fun MediaCatalogItem.toIndexIdentity() = MediaIndexIdentity(
        contentUri = contentUri,
        volumeName = volumeName,
        mediaStoreId = mediaStoreId,
        modifiedEpochSeconds = modifiedEpochSeconds,
        sizeBytes = sizeBytes,
    )

    private fun classify(failure: Throwable): LocalAiFailure = when (failure) {
        is ModelUnavailableException -> LocalAiFailure.MODEL_UNAVAILABLE
        is PermissionChangedException -> LocalAiFailure.PERMISSION_CHANGED
        is MediaTooLargeException -> LocalAiFailure.MEDIA_TOO_LARGE
        is MediaUnavailableException -> LocalAiFailure.MEDIA_UNAVAILABLE
        is CatalogChangedException -> LocalAiFailure.CATALOG_CHANGED
        is CapacityExceededException -> LocalAiFailure.CAPACITY_EXCEEDED
        is io.github.kurdojotaro.picadoosh.feature.ai.VectorIndexFormatException ->
            LocalAiFailure.INDEX_UNAVAILABLE
        else -> LocalAiFailure.RUNTIME_ERROR
    }

    private fun publishFailure(taskGeneration: Long, failure: LocalAiFailure) {
        publishIfCurrent(taskGeneration) {
            copy(taskStatus = LocalAiTaskStatus.FAILED, failure = failure)
        }
    }

    private fun publishSearchCompletion(
        taskGeneration: Long,
        transform: LocalAiSearchUiState.() -> LocalAiSearchUiState,
    ) {
        publishIfCurrent(taskGeneration) {
            if (cancelRequested) searchCancelled() else transform()
        }
    }

    private fun LocalAiSearchUiState.searchCancelled() = copy(
        taskStatus = if (submittedQuery == null) LocalAiTaskStatus.IDLE else LocalAiTaskStatus.CANCELLED,
        modelStatus = modelStatus.afterInterruptedInitialization(),
        resultItems = null,
        searchAttempted = submittedQuery != null,
        failure = null,
    )

    private fun LocalAiModelStatus.afterInterruptedInitialization() = when (this) {
        LocalAiModelStatus.VERIFYING -> LocalAiModelStatus.UNCHECKED
        LocalAiModelStatus.INITIALIZING -> LocalAiModelStatus.VERIFIED
        else -> this
    }

    private fun publishIfCurrent(
        taskGeneration: Long,
        transform: LocalAiSearchUiState.() -> LocalAiSearchUiState,
    ) {
        generationPublisher.postIfCurrent(taskGeneration) {
            state = state.transform()
            publishState(state)
        }
    }

    private fun publish(transform: LocalAiSearchUiState.() -> LocalAiSearchUiState) {
        postToMain {
            if (closed) return@postToMain
            state = state.transform()
            publishState(state)
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        generation.incrementAndGet()
        cancelRequested = true
        synchronized(controlLock) {
            pauseRequested = false
            controlLock.notifyAll()
        }
        executor.execute {
            val activeRuntime = runtime
            runtime = null
            activeRuntime?.close()
        }
        executor.shutdown()
    }

    private class ModelUnavailableException : Exception()
    private class TaskCancelledException : Exception()
    private class PermissionChangedException : Exception()
    private class MediaUnavailableException : Exception()
    private class MediaTooLargeException : Exception()
    private class CatalogChangedException : Exception()
    private class CapacityExceededException : Exception()

    private companion object {
        const val MAX_IMAGE_BYTES = 24 * 1024 * 1024
        const val MAX_INDEX_ENTRIES = 10_000
        const val SEARCH_LIMIT = 500
    }
}

internal fun initializeLocalAiRuntime(
    runtime: OfflineEmbeddingRuntime,
    verifiedModel: ModelArtifactVerification.Verified,
    cacheDirectory: File,
    requireCurrentOwner: () -> Unit,
): OfflineEmbeddingRuntime {
    try {
        runtime.initialize(verifiedModel, cacheDirectory)
        requireCurrentOwner()
        return runtime
    } catch (failure: Throwable) {
        try {
            runtime.close()
        } catch (cleanupFailure: Throwable) {
            if (failure !== cleanupFailure) failure.addSuppressed(cleanupFailure)
        }
        throw failure
    }
}

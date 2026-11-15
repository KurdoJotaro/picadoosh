package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecisionKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategory
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategorySnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryStore
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryWriteResult
import io.github.kurdojotaro.picadoosh.feature.ai.CategorySuggestionEngine
import io.github.kurdojotaro.picadoosh.feature.ai.EmbeddingVector
import io.github.kurdojotaro.picadoosh.feature.ai.InMemoryVectorIndexStore
import io.github.kurdojotaro.picadoosh.feature.ai.MediaIndexIdentity
import io.github.kurdojotaro.picadoosh.feature.ai.VectorIndexEntry
import io.github.kurdojotaro.picadoosh.feature.ai.VectorNormalization
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryControllerTest {
    @Test
    fun completeCategoryInventoryKeepsAllSourceFoldersBeyondGalleryFirstPage() {
        val states = mutableListOf<CategoryUiState>()
        val controller = controller(FakeCategoryStore(), emptyIndex(), states)
        val items = (1L..200L).map { item(it, relativePath = "Pictures/First/") } +
            (201L..611L).map { item(it, relativePath = "Pictures/Later/") }

        controller.refresh(items, isComplete = true)

        val state = states.last()
        assertEquals(611, state.loadedMediaCount)
        assertEquals(
            mapOf("Pictures/First" to 200, "Pictures/Later" to 411),
            state.sourceFolders.associate { it.displayName to it.items.size },
        )
        controller.close()
    }

    @Test
    fun sourceFoldersUseRealMetadataAndDoNotClaimCompleteCatalog() {
        val states = mutableListOf<CategoryUiState>()
        val controller = controller(FakeCategoryStore(), emptyIndex(), states)

        controller.refresh(
            items = listOf(
                item(1, relativePath = "Pictures/Trips/"),
                item(2, relativePath = "Pictures/Trips/"),
                item(3, relativePath = "DCIM/Camera/", kind = MediaKind.VIDEO),
            ),
            isComplete = false,
        )

        val state = states.last()
        assertFalse(state.catalogComplete)
        assertEquals(3, state.loadedMediaCount)
        assertEquals(listOf("Pictures/Trips", "DCIM/Camera"), state.sourceFolders.map { it.displayName })
        controller.close()
    }

    @Test
    fun createAcceptAndRejectAreDurableHumanDecisionsNotAutomaticLabels() {
        val store = FakeCategoryStore()
        val index = InMemoryVectorIndexStore(VECTOR_SPACE, 8).apply {
            replace(entry(item(1), vector(1f, 0f)))
            replace(entry(item(2), vector(0.9f, 0.1f)))
            replace(entry(item(3), vector(0.2f, 0.8f)))
        }
        val states = mutableListOf<CategoryUiState>()
        val controller = controller(store, index, states)
        val catalog = listOf(item(1), item(2), item(3))
        controller.refresh(catalog, isComplete = true)

        controller.createCategory("Kediler", catalog.first())
        var content = states.last().userCategories.single()
        assertEquals(listOf(1L), content.acceptedItems.map { it.mediaStoreId })
        assertEquals(listOf(2L, 3L), content.suggestions.map { it.item.mediaStoreId })

        controller.accept(content.category.id, catalog[1])
        content = states.last().userCategories.single()
        assertEquals(listOf(1L, 2L), content.acceptedItems.map { it.mediaStoreId })
        assertEquals(listOf(3L), content.suggestions.map { it.item.mediaStoreId })

        controller.reject(content.category.id, catalog[2])
        content = states.last().userCategories.single()
        assertTrue(content.suggestions.isEmpty())
        assertEquals(3, store.snapshot.decisions.size)
        controller.close()
    }

    @Test
    fun bulkAcceptAndRejectAffectOnlySelectedCurrentSuggestionsAndAreIdempotent() {
        val store = FakeCategoryStore()
        val index = InMemoryVectorIndexStore(VECTOR_SPACE, 8).apply {
            replace(entry(item(1), vector(1f, 0f)))
            replace(entry(item(2), vector(0.9f, 0.1f)))
            replace(entry(item(3), vector(0.8f, 0.2f)))
            replace(entry(item(4), vector(0.7f, 0.3f)))
        }
        val states = mutableListOf<CategoryUiState>()
        val controller = controller(store, index, states)
        val catalog = listOf(item(1), item(2), item(3), item(4))
        controller.refresh(catalog, isComplete = true)
        controller.createCategory("Kediler", catalog.first())
        val categoryId = states.last().userCategories.single().category.id

        controller.acceptSelected(categoryId, listOf(catalog[1], catalog[3]))
        var content = states.last().userCategories.single()
        assertEquals(listOf(1L, 2L, 4L), content.acceptedItems.map { it.mediaStoreId })
        assertEquals(listOf(3L), content.suggestions.map { it.item.mediaStoreId })

        controller.acceptSelected(categoryId, listOf(catalog[1], catalog[3]))
        assertEquals(CategoryUiFailure.DECISION_CONFLICT, states.last().failure)
        assertEquals(3, store.snapshot.decisions.size)

        controller.rejectSelected(categoryId, listOf(catalog[2]))
        content = states.last().userCategories.single()
        assertTrue(content.suggestions.isEmpty())
        assertEquals(4, store.snapshot.decisions.size)
        controller.close()
    }

    @Test
    fun disappearedSuggestionBlocksWholeBatchEvenWhenMediaIdentityIsStillCurrent() {
        val store = FakeCategoryStore()
        val index = InMemoryVectorIndexStore(VECTOR_SPACE, 8).apply {
            replace(entry(item(1), vector(1f, 0f)))
            replace(entry(item(2), vector(0.9f, 0.1f)))
            replace(entry(item(3), vector(0.8f, 0.2f)))
        }
        val states = mutableListOf<CategoryUiState>()
        val controller = controller(store, index, states)
        val catalog = listOf(item(1), item(2), item(3))
        controller.refresh(catalog, isComplete = true)
        controller.createCategory("Kediler", catalog.first())
        val categoryId = states.last().userCategories.single().category.id
        controller.accept(categoryId, catalog[1])

        controller.acceptSelected(categoryId, listOf(catalog[1], catalog[2]))

        assertEquals(CategoryUiFailure.DECISION_CONFLICT, states.last().failure)
        assertEquals(listOf(1L, 2L), store.snapshot.decisions.map { it.media.mediaStoreId })
        controller.close()
    }

    @Test
    fun staleItemInBulkSelectionFailsClosedWithoutPartialDecisionWrites() {
        val store = FakeCategoryStore()
        val index = InMemoryVectorIndexStore(VECTOR_SPACE, 8).apply {
            replace(entry(item(1), vector(1f, 0f)))
            replace(entry(item(2), vector(0.9f, 0.1f)))
            replace(entry(item(3), vector(0.8f, 0.2f)))
        }
        val states = mutableListOf<CategoryUiState>()
        val controller = controller(store, index, states)
        val catalog = listOf(item(1), item(2), item(3))
        controller.refresh(catalog, isComplete = true)
        controller.createCategory("Kediler", catalog.first())
        val categoryId = states.last().userCategories.single().category.id

        controller.acceptSelected(categoryId, listOf(catalog[1], item(3, modified = 99)))

        assertEquals(CategoryUiFailure.STALE_MEDIA, states.last().failure)
        assertEquals(listOf(1L), store.snapshot.decisions.map { it.media.mediaStoreId })
        controller.close()
    }

    @Test
    fun partialCatalogPreservesUnavailableDecisionAndNeverRebindsSameIdRevision() {
        val category = UserCategory(UserCategoryId("category-1"), "Belgeler", createdAtEpochMillis = 1)
        val original = item(7, modified = 10)
        val store = FakeCategoryStore(
            UserCategorySnapshot(
                listOf(category),
                listOf(decision(category.id, original, CategoryDecisionKind.POSITIVE_EXAMPLE)),
            ),
        )
        val index = InMemoryVectorIndexStore(VECTOR_SPACE, 8).apply {
            replace(entry(original, vector(1f, 0f)))
        }
        val states = mutableListOf<CategoryUiState>()
        val controller = controller(store, index, states)

        controller.refresh(listOf(item(7, modified = 11)), isComplete = false)

        val content = states.last().userCategories.single()
        assertEquals(1, content.unavailableDecisionCount)
        assertTrue(content.acceptedItems.isEmpty())
        assertEquals(1, store.snapshot.decisions.size)
        controller.close()
    }

    @Test
    fun permissionInvalidationHidesMediaButKeepsStoredCategoryAndDecision() {
        val category = UserCategory(UserCategoryId("category-1"), "Aile", createdAtEpochMillis = 1)
        val image = item(4)
        val store = FakeCategoryStore(
            UserCategorySnapshot(
                listOf(category),
                listOf(decision(category.id, image, CategoryDecisionKind.POSITIVE_EXAMPLE)),
            ),
        )
        val states = mutableListOf<CategoryUiState>()
        val controller = controller(store, emptyIndex(), states)
        controller.refresh(listOf(image), isComplete = true)

        controller.invalidateCatalog()

        val state = states.last()
        assertFalse(state.catalogLoaded)
        assertEquals(listOf("Aile"), state.userCategories.map { it.category.displayName })
        assertEquals(1, state.userCategories.single().unavailableDecisionCount)
        assertEquals(1, store.snapshot.decisions.size)
        controller.close()
    }

    @Test
    fun lateLifecycleCallbacksAfterCloseAreIgnoredWithoutSchedulingWork() {
        val states = mutableListOf<CategoryUiState>()
        val controller = controller(FakeCategoryStore(), emptyIndex(), states)
        controller.refresh(listOf(item(1)), isComplete = false)
        val publishedBeforeClose = states.size

        controller.close()
        controller.refresh(listOf(item(2)), isComplete = true)
        controller.invalidateCatalog()
        controller.close()

        assertEquals(publishedBeforeClose, states.size)
    }

    @Test
    fun providerVisibleDownloadWebpCanBeAnExplicitCategoryExample() {
        val store = FakeCategoryStore()
        val states = mutableListOf<CategoryUiState>()
        val controller = controller(store, emptyIndex(), states)
        val download = item(42, relativePath = "Download/").copy(
            displayName = "downloaded.webp",
            mimeType = "image/webp",
        )
        controller.refresh(listOf(download), isComplete = false)

        controller.createCategory("İndirilenler", download)

        val content = states.last().userCategories.single()
        assertEquals(listOf(download.contentUri), content.acceptedItems.map { it.contentUri })
        assertEquals("İndirilenler", content.category.displayName)
        controller.close()
    }

    private fun controller(
        store: FakeCategoryStore,
        index: InMemoryVectorIndexStore,
        states: MutableList<CategoryUiState>,
    ) = CategoryController(
        store = store,
        suggestionEngine = CategorySuggestionEngine(index),
        vectorSpaceId = VECTOR_SPACE,
        postToMain = { it() },
        publishState = states::add,
        executor = DirectExecutorService(),
        now = { 100 },
        newId = { "category-new" },
    )

    private fun emptyIndex() = InMemoryVectorIndexStore(VECTOR_SPACE, 8)

    private fun item(
        id: Long,
        modified: Long = 10,
        relativePath: String = "Pictures/Test/",
        kind: MediaKind = MediaKind.IMAGE,
    ) = MediaCatalogItem(
        mediaStoreId = id,
        volumeName = "external_primary",
        contentUri = "content://media/external_primary/${kind.name.lowercase()}/media/$id",
        kind = kind,
        displayName = "item-$id",
        mimeType = if (kind == MediaKind.IMAGE) "image/jpeg" else "video/mp4",
        sizeBytes = 100,
        modifiedEpochSeconds = modified,
        relativePath = relativePath,
    )

    private fun entry(item: MediaCatalogItem, vector: EmbeddingVector) = VectorIndexEntry(
        identity = MediaIndexIdentity(
            item.contentUri,
            item.volumeName,
            item.mediaStoreId,
            item.modifiedEpochSeconds,
            item.sizeBytes,
        ),
        vectorSpaceId = VECTOR_SPACE,
        vector = vector,
    )

    private fun vector(x: Float, y: Float): EmbeddingVector {
        val values = floatArrayOf(x, y, 0f, 0f, 0f, 0f, 0f, 0f)
        val norm = kotlin.math.sqrt(values.sumOf { it.toDouble() * it.toDouble() }).toFloat()
        values.indices.forEach { values[it] /= norm }
        return EmbeddingVector.checked(values, 8, VectorNormalization.L2)
    }

    private fun decision(
        categoryId: UserCategoryId,
        item: MediaCatalogItem,
        kind: CategoryDecisionKind,
    ) = CategoryDecision(
        categoryId,
        io.github.kurdojotaro.picadoosh.core.contracts.CategoryMediaIdentity(
            item.volumeName,
            item.mediaStoreId,
            item.contentUri,
            item.kind,
            item.modifiedEpochSeconds,
            item.sizeBytes,
        ),
        kind,
        VECTOR_SPACE,
        100,
    )

    private companion object {
        const val VECTOR_SPACE = "space-a"
    }
}

private class FakeCategoryStore(
    var snapshot: UserCategorySnapshot = UserCategorySnapshot(emptyList(), emptyList()),
) : UserCategoryStore {
    override fun readAll() = UserCategoryReadResult.Success(snapshot)

    override fun createWithPositiveExample(
        category: UserCategory,
        positiveExample: CategoryDecision,
    ): UserCategoryWriteResult {
        if (snapshot.categories.any { it.id == category.id || it.normalizedName == category.normalizedName }) {
            return UserCategoryWriteResult.Conflict
        }
        snapshot = UserCategorySnapshot(
            snapshot.categories + category,
            snapshot.decisions + positiveExample,
        )
        return UserCategoryWriteResult.Applied
    }

    override fun recordDecision(decision: CategoryDecision): UserCategoryWriteResult {
        return recordDecisions(listOf(decision))
    }

    override fun recordDecisions(decisions: List<CategoryDecision>): UserCategoryWriteResult {
        if (decisions.isEmpty()) return UserCategoryWriteResult.NoChanges
        val categoryId = decisions.first().categoryId
        if (decisions.any { it.categoryId != categoryId }) return UserCategoryWriteResult.Failure
        if (decisions.map { it.media.stableKey }.distinct().size != decisions.size) {
            return UserCategoryWriteResult.Failure
        }
        if (snapshot.categories.none { it.id == categoryId }) {
            return UserCategoryWriteResult.MissingCategory
        }
        val pending = mutableListOf<CategoryDecision>()
        decisions.forEach { decision ->
            val existing = snapshot.decisions.firstOrNull {
                it.categoryId == decision.categoryId && it.media.stableKey == decision.media.stableKey
            }
            if (
                existing != null &&
                existing.categoryId == decision.categoryId &&
                existing.media == decision.media &&
                existing.kind == decision.kind
            ) return@forEach
            if (existing != null) return if (existing.media == decision.media) {
                UserCategoryWriteResult.Conflict
            } else {
                UserCategoryWriteResult.IdentityConflict
            }
            pending += decision
        }
        if (pending.isEmpty()) return UserCategoryWriteResult.NoChanges
        snapshot = UserCategorySnapshot(snapshot.categories, snapshot.decisions + pending)
        return UserCategoryWriteResult.Applied
    }

    override fun close() = Unit
}

private class DirectExecutorService : AbstractExecutorService() {
    private var shutdown = false

    override fun execute(command: Runnable) {
        if (shutdown) throw RejectedExecutionException("executor is shut down")
        command.run()
    }
    override fun shutdown() { shutdown = true }
    override fun shutdownNow(): MutableList<Runnable> { shutdown = true; return mutableListOf() }
    override fun isShutdown(): Boolean = shutdown
    override fun isTerminated(): Boolean = shutdown
    override fun awaitTermination(timeout: Long, unit: TimeUnit): Boolean = shutdown
}

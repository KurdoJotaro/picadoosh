package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecision
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryDecisionKind
import io.github.kurdojotaro.picadoosh.core.contracts.CategoryMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategory
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategorySnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryStore
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryWriteResult
import io.github.kurdojotaro.picadoosh.core.contracts.normalizeCategoryName
import io.github.kurdojotaro.picadoosh.feature.ai.CategorySuggestionEngine
import io.github.kurdojotaro.picadoosh.feature.ai.CategorySuggestionPreparation
import io.github.kurdojotaro.picadoosh.feature.ai.CategorySuggestionResult
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

internal class CategoryController(
    private val store: UserCategoryStore,
    private val suggestionEngine: CategorySuggestionEngine,
    private val vectorSpaceId: String,
    private val postToMain: (() -> Unit) -> Unit,
    private val publishState: (CategoryUiState) -> Unit,
    private val executor: ExecutorService = Executors.newSingleThreadExecutor(),
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val isCurrentPhoto: (MediaCatalogItem) -> Boolean = { false },
    private val publishPhotoEditor: (PhotoCategoryEditor?) -> Unit = {},
    private val onDurableDataChanged: () -> Unit = {},
) : AutoCloseable {
    private val generation = AtomicLong(0)
    private val writeInFlight = AtomicBoolean(false)
    private val photoEditorGeneration = AtomicLong(0)
    private var photoEditor: PhotoCategoryEditor? = null

    private val closed = AtomicBoolean(false)

    @Volatile
    private var state = CategoryUiState()

    @Volatile
    private var catalog: List<MediaCatalogItem> = emptyList()

    @Volatile
    private var catalogComplete: Boolean = false

    @Volatile
    private var catalogLoaded: Boolean = false

    @Volatile
    private var suggestionScope: (MediaCatalogItem) -> Boolean = { true }

    fun refresh(
        items: List<MediaCatalogItem>,
        isComplete: Boolean,
        suggestionScope: (MediaCatalogItem) -> Boolean = { true },
    ) {
        if (closed.get()) return
        catalog = items.toList()
        catalogComplete = isComplete
        catalogLoaded = true
        this.suggestionScope = suggestionScope
        refreshAsync()
    }

    fun invalidateCatalog() {
        if (closed.get()) return
        closePhotoEditor()
        catalog = emptyList()
        catalogComplete = false
        catalogLoaded = false
        refreshAsync()
    }

    fun refreshCurrentCatalog() {
        if (closed.get()) return
        refreshAsync()
    }

    fun reportCatalogFailure(failure: CategoryUiFailure) {
        require(
            failure == CategoryUiFailure.CATALOG_REFRESH_REQUIRED ||
                failure == CategoryUiFailure.CATALOG_QUERY_FAILED ||
                failure == CategoryUiFailure.CATALOG_CAPACITY_EXCEEDED,
        )
        if (closed.get()) return
        catalog = emptyList()
        catalogComplete = false
        catalogLoaded = false
        refreshAsync(failure)
    }

    fun createCategory(name: String, positiveExample: MediaCatalogItem) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_CATEGORY_NAME_LENGTH ||
            trimmed.any(Char::isISOControl)
        ) {
            publishCurrentFailure(CategoryUiFailure.INVALID_NAME)
            return
        }
        val current = findCurrentExact(positiveExample)
        if (current == null || current.kind != MediaKind.IMAGE) {
            publishCurrentFailure(CategoryUiFailure.STALE_MEDIA)
            return
        }
        val timestamp = now()
        val category = UserCategory(
            id = UserCategoryId(newId()),
            displayName = trimmed,
            normalizedName = normalizeCategoryName(trimmed),
            createdAtEpochMillis = timestamp,
        )
        val decision = decision(
            categoryId = category.id,
            item = current,
            kind = CategoryDecisionKind.POSITIVE_EXAMPLE,
            timestamp = timestamp,
        )
        submitWrite(CategoryUiFailure.DUPLICATE_CATEGORY) {
            store.createWithPositiveExample(category, decision)
        }
    }

    fun accept(categoryId: UserCategoryId, item: MediaCatalogItem) {
        record(categoryId, item, CategoryDecisionKind.ACCEPTED_LABEL)
    }

    fun reject(categoryId: UserCategoryId, item: MediaCatalogItem) {
        record(categoryId, item, CategoryDecisionKind.REJECTED_SUGGESTION)
    }

    fun acceptSelected(categoryId: UserCategoryId, items: List<MediaCatalogItem>) {
        recordSelected(categoryId, items, CategoryDecisionKind.ACCEPTED_LABEL)
    }

    fun rejectSelected(categoryId: UserCategoryId, items: List<MediaCatalogItem>) {
        recordSelected(categoryId, items, CategoryDecisionKind.REJECTED_SUGGESTION)
    }

    fun openPhotoEditor(item: MediaCatalogItem) {
        if (closed.get() || item.kind != MediaKind.IMAGE) return
        val request = photoEditorGeneration.incrementAndGet()
        val editor = PhotoCategoryEditor(item)
        setPhotoEditor(editor)
        executor.execute {
            if (!isPhotoEditorCurrent(request)) return@execute
            publishPhotoEditor(request, loadPhotoEditor(editor))
        }
    }

    fun closePhotoEditor() {
        photoEditorGeneration.incrementAndGet()
        if (photoEditor != null) setPhotoEditor(null)
    }

    fun savePhotoCategories(categoryIds: Set<UserCategoryId>) {
        val editor = photoEditor ?: return
        if (closed.get() || editor.loading || editor.saved || categoryIds.isEmpty()) return
        val availableIds = editor.choices.asSequence()
            .filter { it.membership == PhotoCategoryMembership.AVAILABLE }
            .mapTo(hashSetOf()) { it.category.id }
        if (!availableIds.containsAll(categoryIds)) return
        val timestamp = now()
        val decisions = categoryIds.map { id ->
            CategoryDecision(
                categoryId = id,
                media = editor.item.toIdentity(),
                kind = CategoryDecisionKind.ACCEPTED_LABEL,
                evidenceVectorSpaceId = null,
                createdAtEpochMillis = timestamp,
            )
        }
        if (!writeInFlight.compareAndSet(false, true)) return
        val request = photoEditorGeneration.incrementAndGet()
        setPhotoEditor(editor.copy(loading = true, failure = null))
        executor.execute {
            try {
                if (!isPhotoEditorCurrent(request)) return@execute
                if (!isCurrentPhoto(editor.item)) {
                    publishPhotoEditor(request, editor.unavailable())
                    return@execute
                }
                if (!isPhotoEditorCurrent(request)) return@execute
                val writeResult = store.recordDecisions(decisions)
                when (writeResult) {
                    UserCategoryWriteResult.Applied,
                    UserCategoryWriteResult.NoChanges,
                    -> {
                        if (writeResult == UserCategoryWriteResult.Applied) {
                            onDurableDataChanged()
                        }
                        val choices = editor.choices.map { choice ->
                            if (choice.category.id in categoryIds) {
                                choice.copy(membership = PhotoCategoryMembership.MEMBER)
                            } else {
                                choice
                            }
                        }
                        publishPhotoEditor(
                            request, editor.copy(choices = choices, failure = null, saved = true),
                        )
                        refreshOnWorker()
                    }
                    UserCategoryWriteResult.Conflict,
                    UserCategoryWriteResult.IdentityConflict,
                    UserCategoryWriteResult.MissingCategory,
                    -> publishPhotoEditor(
                        request,
                        loadPhotoEditor(editor).let { current ->
                            current.copy(failure = current.failure ?: CategoryUiFailure.DECISION_CONFLICT)
                        },
                    )
                    UserCategoryWriteResult.Failure -> publishPhotoEditor(
                        request,
                        editor.copy(failure = CategoryUiFailure.STORE_UNAVAILABLE),
                    )
                }
            } finally {
                writeInFlight.set(false)
            }
        }
    }

    private fun loadPhotoEditor(editor: PhotoCategoryEditor): PhotoCategoryEditor {
        if (!isCurrentPhoto(editor.item)) return editor.unavailable()
        return when (val result = store.readAll()) {
            is UserCategoryReadResult.Success -> editor.copy(
                choices = result.snapshot.choicesFor(editor.item),
                loading = false,
                failure = null,
            )
            else -> editor.copy(
                choices = emptyList(),
                loading = false,
                failure = CategoryUiFailure.STORE_UNAVAILABLE,
            )
        }
    }

    private fun PhotoCategoryEditor.unavailable() = copy(
        choices = emptyList(),
        loading = false,
        failure = CategoryUiFailure.STALE_MEDIA,
    )

    private fun isPhotoEditorCurrent(request: Long) =
        !closed.get() && photoEditorGeneration.get() == request

    private fun publishPhotoEditor(request: Long, editor: PhotoCategoryEditor) {
        postToMain {
            if (isPhotoEditorCurrent(request)) setPhotoEditor(editor)
        }
    }

    private fun setPhotoEditor(editor: PhotoCategoryEditor?) {
        photoEditor = editor
        publishPhotoEditor(editor)
    }

    private fun record(
        categoryId: UserCategoryId,
        item: MediaCatalogItem,
        kind: CategoryDecisionKind,
    ) {
        val current = findCurrentExact(item)
        if (current == null || current.kind != MediaKind.IMAGE) {
            publishCurrentFailure(CategoryUiFailure.STALE_MEDIA)
            return
        }
        if (state.loading || !isCurrentSuggestion(categoryId, current)) {
            publishCurrentFailure(CategoryUiFailure.DECISION_CONFLICT)
            return
        }
        val expectedGeneration = generation.get()
        val timestamp = now()
        submitWrite(CategoryUiFailure.DECISION_CONFLICT) {
            if (generation.get() != expectedGeneration) {
                UserCategoryWriteResult.Conflict
            } else {
                store.recordDecision(decision(categoryId, current, kind, timestamp))
            }
        }
    }

    private fun recordSelected(
        categoryId: UserCategoryId,
        items: List<MediaCatalogItem>,
        kind: CategoryDecisionKind,
    ) {
        if (items.isEmpty()) return
        val currentItems = items.map { findCurrentExact(it) }
        if (currentItems.any { it == null || it.kind != MediaKind.IMAGE }) {
            publishCurrentFailure(CategoryUiFailure.STALE_MEDIA)
            return
        }
        val uniqueItems = currentItems.filterNotNull().distinctBy { it.toIdentity().stableKey }
        if (state.loading || uniqueItems.any { !isCurrentSuggestion(categoryId, it) }) {
            publishCurrentFailure(CategoryUiFailure.DECISION_CONFLICT)
            return
        }
        val expectedGeneration = generation.get()
        val timestamp = now()
        submitWrite(CategoryUiFailure.DECISION_CONFLICT) {
            if (generation.get() != expectedGeneration) {
                UserCategoryWriteResult.Conflict
            } else {
                store.recordDecisions(
                    uniqueItems.map { current -> decision(categoryId, current, kind, timestamp) },
                )
            }
        }
    }

    private fun submitWrite(
        conflictFailure: CategoryUiFailure,
        action: () -> UserCategoryWriteResult,
    ) {
        if (closed.get()) return
        if (!writeInFlight.compareAndSet(false, true)) return
        publish(state.copy(loading = true, failure = null))
        executor.execute {
            try {
                when (action()) {
                    UserCategoryWriteResult.Applied -> {
                        onDurableDataChanged()
                        refreshOnWorker()
                    }
                    UserCategoryWriteResult.NoChanges -> refreshOnWorker()

                    UserCategoryWriteResult.Conflict -> publishCurrentFailure(conflictFailure)

                    UserCategoryWriteResult.IdentityConflict,
                    UserCategoryWriteResult.MissingCategory,
                    -> publishCurrentFailure(CategoryUiFailure.DECISION_CONFLICT)

                    UserCategoryWriteResult.Failure ->
                        publishCurrentFailure(CategoryUiFailure.STORE_UNAVAILABLE)
                }
            } finally {
                writeInFlight.set(false)
            }
        }
    }

    private fun refreshAsync(failure: CategoryUiFailure? = null) {
        val request = generation.incrementAndGet()
        publish(currentLoadingState())
        executor.execute {
            if (closed.get()) return@execute
            val state = buildState().let { built ->
                if (failure == null) built else built.copy(failure = failure)
            }
            postToMain {
                if (!closed.get() && generation.get() == request) {
                    this.state = state
                    publishState(state)
                }
            }
        }
    }

    private fun refreshOnWorker() {
        val request = generation.incrementAndGet()
        val state = buildState()
        postToMain {
            if (!closed.get() && generation.get() == request) {
                this.state = state
                publishState(state)
            }
        }
    }

    private fun buildState(): CategoryUiState {
        val items = catalog
        val snapshot = when (val result = store.readAll()) {
            is UserCategoryReadResult.Success -> result.snapshot
            UserCategoryReadResult.Corrupt,
            UserCategoryReadResult.Failure,
            -> return baseState(items).copy(failure = CategoryUiFailure.STORE_UNAVAILABLE)
        }
        if (!catalogLoaded) {
            return baseState(items).copy(
                userCategories = snapshot.categories.map { category ->
                    val decisions = snapshot.decisions.filter { it.categoryId == category.id }
                    UserCategoryContent(
                        category = category,
                        acceptedItems = emptyList(),
                        suggestions = emptyList(),
                        scope = null,
                        unavailableDecisionCount = decisions.count {
                            it.kind == CategoryDecisionKind.POSITIVE_EXAMPLE ||
                                it.kind == CategoryDecisionKind.ACCEPTED_LABEL
                        },
                        status = CategorySuggestionStatus.WAITING_FOR_INDEX,
                    )
                },
            )
        }
        val suggestionItems = items.filter { it.kind == MediaKind.IMAGE && suggestionScope(it) }
        val identities = suggestionItems.map { it.toIdentity() }
        val preparation = suggestionEngine.prepare(identities)
        val contents = snapshot.categories.map { category ->
            buildCategoryContent(category, snapshot, items, suggestionItems, preparation)
        }
        return baseState(items).copy(
            userCategories = contents,
            indexedCurrentImageCount = (preparation as? CategorySuggestionPreparation.Ready)
                ?.scope?.indexedCurrentCount ?: 0,
        )
    }

    private fun buildCategoryContent(
        category: UserCategory,
        snapshot: UserCategorySnapshot,
        items: List<MediaCatalogItem>,
        suggestionItems: List<MediaCatalogItem>,
        preparation: CategorySuggestionPreparation,
    ): UserCategoryContent {
        val decisions = snapshot.decisions.filter { it.categoryId == category.id }
        val acceptedDecisions = decisions.filter {
            it.kind == CategoryDecisionKind.POSITIVE_EXAMPLE ||
                it.kind == CategoryDecisionKind.ACCEPTED_LABEL
        }
        val accepted = acceptedDecisions.mapNotNull { decision ->
            items.firstOrNull(decision::matches)
        }
        val unavailable = acceptedDecisions.size - accepted.size
        return when (
            val result = if (preparation is CategorySuggestionPreparation.Ready) {
                suggestionEngine.suggest(
                    categoryId = category.id,
                    preparation = preparation,
                    decisions = decisions,
                    limit = MAX_VISIBLE_SUGGESTIONS,
                )
            } else {
                CategorySuggestionResult.IndexFailure
            }
        ) {
            is CategorySuggestionResult.Available -> UserCategoryContent(
                category,
                accepted,
                result.hits.mapNotNull { hit ->
                    suggestionItems.firstOrNull { item -> hit.media == item.toIdentity() }
                        ?.let { CategorySuggestionItem(it, hit.relativeScore) }
                },
                result.scope,
                unavailable,
                CategorySuggestionStatus.AVAILABLE,
            )

            is CategorySuggestionResult.WaitingForIndex -> UserCategoryContent(
                category, accepted, emptyList(), result.scope, unavailable,
                CategorySuggestionStatus.WAITING_FOR_INDEX,
            )

            is CategorySuggestionResult.MissingPositiveExample -> UserCategoryContent(
                category, accepted, emptyList(), result.scope, unavailable,
                CategorySuggestionStatus.MISSING_POSITIVE_EXAMPLE,
            )

            CategorySuggestionResult.IndexFailure -> UserCategoryContent(
                category, accepted, emptyList(), null, unavailable,
                CategorySuggestionStatus.INDEX_FAILURE,
            )
        }
    }

    private fun baseState(items: List<MediaCatalogItem>) = CategoryUiState(
        catalogLoaded = catalogLoaded,
        catalogComplete = catalogComplete,
        loadedMediaCount = items.size,
        loadedImageCount = items.count { it.kind == MediaKind.IMAGE },
        sourceFolders = items
            .groupBy { item -> item.volumeName to normalizeRelativePath(item.relativePath) }
            .map { (key, folderItems) ->
                SourceFolderCategory(
                    key = "${key.first.length}:${key.first}${key.second}",
                    displayName = key.second.toDisplayPath(),
                    items = folderItems,
                )
            }
            .sortedWith(compareByDescending<SourceFolderCategory> { it.items.size }.thenBy { it.displayName }),
    )

    private fun currentLoadingState() = baseState(catalog).copy(loading = true)

    private fun findCurrentExact(candidate: MediaCatalogItem): MediaCatalogItem? =
        catalog.firstOrNull { it.toIdentity() == candidate.toIdentity() }

    private fun isCurrentSuggestion(
        categoryId: UserCategoryId,
        item: MediaCatalogItem,
    ): Boolean = state.userCategories
        .firstOrNull { it.category.id == categoryId }
        ?.suggestions
        ?.any { it.item.toIdentity() == item.toIdentity() } == true

    private fun decision(
        categoryId: UserCategoryId,
        item: MediaCatalogItem,
        kind: CategoryDecisionKind,
        timestamp: Long,
    ) = CategoryDecision(
        categoryId = categoryId,
        media = item.toIdentity(),
        kind = kind,
        evidenceVectorSpaceId = vectorSpaceId,
        createdAtEpochMillis = timestamp,
    )

    private fun publishCurrentFailure(failure: CategoryUiFailure) {
        postToMain {
            if (!closed.get()) publish(state.copy(loading = false, failure = failure))
        }
    }

    private fun publish(state: CategoryUiState) {
        this.state = state
        postToMain { if (!closed.get()) publishState(state) }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        generation.incrementAndGet()
        executor.execute { store.close() }
        executor.shutdown()
    }

    private fun MediaCatalogItem.toIdentity() = CategoryMediaIdentity(
        volumeName = volumeName,
        mediaStoreId = mediaStoreId,
        contentUri = contentUri,
        kind = kind,
        modifiedEpochSeconds = modifiedEpochSeconds,
        sizeBytes = sizeBytes,
    )

    private fun normalizeRelativePath(path: String?): String = path
        ?.trim()
        ?.trim('/')
        .orEmpty()

    private fun String.toDisplayPath(): String = when {
        isEmpty() -> "Klasör bilgisi yok"
        length <= MAX_RELATIVE_PATH_DISPLAY_LENGTH -> this
        else -> take(MAX_RELATIVE_PATH_DISPLAY_LENGTH - 1) + "…"
    }

    private companion object {
        const val MAX_CATEGORY_NAME_LENGTH = 80
        const val MAX_VISIBLE_SUGGESTIONS = 24
        const val MAX_RELATIVE_PATH_DISPLAY_LENGTH = 160
    }
}

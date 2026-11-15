package io.github.kurdojotaro.picadoosh.feature.ai

data class MediaIndexIdentity(
    val contentUri: String,
    val volumeName: String,
    val mediaStoreId: Long,
    val modifiedEpochSeconds: Long,
    val sizeBytes: Long,
) {
    init {
        require(contentUri.startsWith("content://")) { "Only content URIs are accepted" }
        require(volumeName.isNotBlank()) { "volumeName must not be blank" }
        require(mediaStoreId >= 0) { "mediaStoreId must not be negative" }
        require(modifiedEpochSeconds >= 0) { "modifiedEpochSeconds must not be negative" }
        require(sizeBytes >= 0) { "sizeBytes must not be negative" }
    }

    val stableKey: String
        get() = "$volumeName:$mediaStoreId"
}

data class VectorIndexEntry(
    val identity: MediaIndexIdentity,
    val vectorSpaceId: String,
    val vector: EmbeddingVector,
)

data class SearchHit(
    val identity: MediaIndexIdentity,
    val cosineScore: Float,
)

interface VectorIndexStore {
    val vectorSpaceId: String
    val dimension: Int

    fun loadAll(): List<VectorIndexEntry>

    fun replace(entry: VectorIndexEntry) {
        replaceBatch(listOf(entry))
    }

    /** Atomically upserts one checkpoint and returns the resulting entry count. */
    fun replaceBatch(entries: List<VectorIndexEntry>): Int

    fun remove(stableKey: String)
}

class LocalVectorIndex(private val store: VectorIndexStore) {
    fun upsert(entry: VectorIndexEntry) {
        validate(entry)
        store.replace(entry)
    }

    fun upsertBatch(entries: List<VectorIndexEntry>): Int {
        require(entries.isNotEmpty()) { "An index checkpoint must not be empty" }
        entries.forEach(::validate)
        require(entries.map { it.identity.stableKey }.distinct().size == entries.size) {
            "An index checkpoint must contain unique media identities"
        }
        return store.replaceBatch(entries)
    }

    fun pendingIdentities(candidates: List<MediaIndexIdentity>): List<MediaIndexIdentity> {
        val existingByStableKey = store.loadAll()
            .onEach(::validate)
            .associateBy { entry -> entry.identity.stableKey }
        return candidates.filter { candidate ->
            existingByStableKey[candidate.stableKey]?.identity != candidate
        }
    }

    fun search(query: EmbeddingVector, limit: Int): List<SearchHit> {
        return searchEntries(query, limit) { true }
    }

    fun searchCurrent(
        query: EmbeddingVector,
        currentStableKeys: Set<String>,
        limit: Int,
        isCurrent: (MediaIndexIdentity) -> Boolean = { true },
    ): List<SearchHit> {
        return searchEntries(query, limit) { entry ->
            entry.identity.stableKey in currentStableKeys && isCurrent(entry.identity)
        }
    }

    private fun searchEntries(
        query: EmbeddingVector,
        limit: Int,
        include: (VectorIndexEntry) -> Boolean,
    ): List<SearchHit> {
        require(query.dimension == store.dimension) { "Query dimension does not match the index" }
        require(limit in 1..MAX_SEARCH_LIMIT) { "Search limit is outside the accepted range" }
        return store.loadAll()
            .onEach(::validate)
            .filter(include)
            .map { entry -> SearchHit(entry.identity, query.dot(entry.vector)) }
            .sortedWith(
                compareByDescending<SearchHit> { it.cosineScore }
                    .thenBy { it.identity.stableKey },
            )
            .take(limit)
    }

    private fun validate(entry: VectorIndexEntry) {
        require(entry.vectorSpaceId == store.vectorSpaceId) { "Vector spaces must not be mixed" }
        require(entry.vector.dimension == store.dimension) { "Entry dimension does not match the index" }
    }

    private companion object {
        const val MAX_SEARCH_LIMIT = 500
    }
}

class InMemoryVectorIndexStore(
    override val vectorSpaceId: String,
    override val dimension: Int,
) : VectorIndexStore {
    private val entries = linkedMapOf<String, VectorIndexEntry>()

    override fun loadAll(): List<VectorIndexEntry> = entries.values.toList()

    override fun replaceBatch(entries: List<VectorIndexEntry>): Int {
        entries.forEach { entry -> this.entries[entry.identity.stableKey] = entry }
        return this.entries.size
    }

    override fun remove(stableKey: String) {
        entries.remove(stableKey)
    }
}

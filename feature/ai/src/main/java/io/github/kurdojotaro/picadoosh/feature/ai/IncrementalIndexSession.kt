package io.github.kurdojotaro.picadoosh.feature.ai

enum class IndexableMediaKind {
    IMAGE,
    VIDEO,
}

data class IndexCandidate(
    val identity: MediaIndexIdentity,
    val kind: IndexableMediaKind,
)

enum class IndexSessionState {
    IDLE,
    RUNNING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED,
}

data class IndexProgress(
    val state: IndexSessionState,
    val total: Int,
    val processed: Int,
    val succeeded: Int,
    val failed: Int,
    val skipped: Int,
    val persisted: Int,
    val failedStableKey: String? = null,
    val storedEntryCount: Int? = null,
)

class IncrementalIndexSession(
    private val vectorSpaceId: String,
    private val expectedDimension: Int,
    private val index: LocalVectorIndex,
    private val checkpointSize: Int = DEFAULT_CHECKPOINT_SIZE,
) {
    private var candidates: List<IndexCandidate> = emptyList()
    private var cursor = 0
    private var state = IndexSessionState.IDLE
    private var activeCandidate: IndexCandidate? = null
    private var failedStableKey: String? = null
    private var rejectedCount = 0
    private val pendingEntries = mutableListOf<VectorIndexEntry>()
    private var persistedCursor = 0
    private var storedEntryCount: Int? = null

    init {
        require(checkpointSize in 1..MAX_CHECKPOINT_SIZE) {
            "checkpointSize is outside the accepted range"
        }
    }

    fun startByUser(candidates: List<IndexCandidate>) {
        check(state == IndexSessionState.IDLE) { "Indexing can only start from IDLE" }
        require(candidates.all { it.kind == IndexableMediaKind.IMAGE }) {
            "Video AI indexing is not enabled"
        }
        require(candidates.map { it.identity.stableKey }.distinct().size == candidates.size) {
            "Index candidates must be unique"
        }
        this.candidates = candidates.toList()
        state = if (candidates.isEmpty()) IndexSessionState.COMPLETED else IndexSessionState.RUNNING
    }

    fun nextCandidate(): IndexCandidate? {
        check(state == IndexSessionState.RUNNING) { "Indexing is not running" }
        check(activeCandidate == null) { "The current candidate has not been resolved" }
        if (cursor >= candidates.size) {
            state = IndexSessionState.COMPLETED
            return null
        }
        return candidates[cursor].also { activeCandidate = it }
    }

    fun acceptEmbedding(candidate: IndexCandidate, vector: EmbeddingVector) {
        check(state == IndexSessionState.RUNNING && activeCandidate == candidate) {
            "Embedding does not belong to the active candidate"
        }
        require(vector.dimension == expectedDimension) { "Unexpected embedding dimension" }
        pendingEntries += VectorIndexEntry(candidate.identity, vectorSpaceId, vector)
        cursor += 1
        activeCandidate = null
        if (pendingEntries.size >= checkpointSize || cursor >= candidates.size) checkpoint()
        if (cursor >= candidates.size) state = IndexSessionState.COMPLETED
    }

    fun failCurrent(candidate: IndexCandidate) {
        check(state == IndexSessionState.RUNNING && activeCandidate == candidate) {
            "Failure does not belong to the active candidate"
        }
        checkpoint()
        failedStableKey = candidate.identity.stableKey
        activeCandidate = null
        state = IndexSessionState.FAILED
    }

    /** Records an item-local failure without producing an embedding or retrying automatically. */
    fun rejectCurrent(candidate: IndexCandidate) {
        check(state == IndexSessionState.RUNNING && activeCandidate == candidate) {
            "Rejection does not belong to the active candidate"
        }
        failedStableKey = candidate.identity.stableKey
        rejectedCount += 1
        cursor += 1
        activeCandidate = null
        if (pendingEntries.size >= checkpointSize || cursor >= candidates.size) checkpoint()
        if (cursor >= candidates.size) state = IndexSessionState.COMPLETED
    }

    fun pauseByUser() {
        check(state == IndexSessionState.RUNNING && activeCandidate == null) {
            "Indexing can only pause between items"
        }
        checkpoint()
        state = IndexSessionState.PAUSED
    }

    fun resumeByUser() {
        check(state == IndexSessionState.PAUSED) { "Only a paused session can resume" }
        state = IndexSessionState.RUNNING
    }

    fun cancelByUser() {
        check(state == IndexSessionState.RUNNING || state == IndexSessionState.PAUSED) {
            "Only an active session can be cancelled"
        }
        activeCandidate = null
        checkpoint()
        state = IndexSessionState.CANCELLED
    }

    fun progress(): IndexProgress = IndexProgress(
        state = state,
        total = candidates.size,
        processed = cursor + if (state == IndexSessionState.FAILED) 1 else 0,
        succeeded = cursor - rejectedCount,
        failed = rejectedCount + if (state == IndexSessionState.FAILED) 1 else 0,
        skipped = 0,
        persisted = persistedCursor,
        failedStableKey = failedStableKey,
        storedEntryCount = storedEntryCount,
    )

    private fun checkpoint() {
        if (pendingEntries.isEmpty()) return
        storedEntryCount = index.upsertBatch(pendingEntries.toList())
        pendingEntries.clear()
        persistedCursor = cursor
    }

    private companion object {
        const val DEFAULT_CHECKPOINT_SIZE = 128
        const val MAX_CHECKPOINT_SIZE = 1_024
    }
}

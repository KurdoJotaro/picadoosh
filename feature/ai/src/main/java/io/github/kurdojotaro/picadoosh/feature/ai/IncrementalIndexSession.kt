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
    val completed: Int,
    val total: Int,
    val failedStableKey: String? = null,
)

class IncrementalIndexSession(
    private val vectorSpaceId: String,
    private val expectedDimension: Int,
    private val index: LocalVectorIndex,
) {
    private var candidates: List<IndexCandidate> = emptyList()
    private var cursor = 0
    private var state = IndexSessionState.IDLE
    private var activeCandidate: IndexCandidate? = null
    private var failedStableKey: String? = null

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
        index.upsert(VectorIndexEntry(candidate.identity, vectorSpaceId, vector))
        cursor += 1
        activeCandidate = null
        if (cursor >= candidates.size) state = IndexSessionState.COMPLETED
    }

    fun failCurrent(candidate: IndexCandidate) {
        check(state == IndexSessionState.RUNNING && activeCandidate == candidate) {
            "Failure does not belong to the active candidate"
        }
        failedStableKey = candidate.identity.stableKey
        activeCandidate = null
        state = IndexSessionState.FAILED
    }

    fun pauseByUser() {
        check(state == IndexSessionState.RUNNING && activeCandidate == null) {
            "Indexing can only pause between items"
        }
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
        check(activeCandidate == null) { "An in-flight item must finish before cancellation" }
        state = IndexSessionState.CANCELLED
    }

    fun progress(): IndexProgress = IndexProgress(
        state = state,
        completed = cursor,
        total = candidates.size,
        failedStableKey = failedStableKey,
    )
}

package io.github.kurdojotaro.picadoosh.core.contracts

import java.util.Locale

@JvmInline
value class UserCategoryId(val value: String) {
    init {
        require(value.isNotBlank() && value.length <= MAX_CATEGORY_ID_LENGTH) {
            "Category ID is outside the accepted range"
        }
    }
}

data class UserCategory(
    val id: UserCategoryId,
    val displayName: String,
    val normalizedName: String = normalizeCategoryName(displayName),
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long = createdAtEpochMillis,
    val revision: Long = 0,
) {
    init {
        require(displayName == displayName.trim()) { "Category name must be trimmed" }
        require(displayName.length in 1..MAX_CATEGORY_NAME_LENGTH) {
            "Category name is outside the accepted range"
        }
        require(displayName.none(Char::isISOControl)) { "Category name contains control characters" }
        require(normalizedName == normalizeCategoryName(displayName)) {
            "Normalized category name does not match"
        }
        require(createdAtEpochMillis >= 0 && updatedAtEpochMillis >= createdAtEpochMillis)
        require(revision >= 0) { "Category revision must not be negative" }
    }
}

data class CategoryMediaIdentity(
    val volumeName: String,
    val mediaStoreId: Long,
    val contentUri: String,
    val kind: MediaKind,
    val modifiedEpochSeconds: Long,
    val sizeBytes: Long,
) {
    init {
        require(volumeName.isNotBlank()) { "Volume name must not be blank" }
        require(mediaStoreId >= 0) { "MediaStore ID must not be negative" }
        require(contentUri.startsWith("content://")) { "Only content URIs are accepted" }
        require(modifiedEpochSeconds >= 0) { "Modified time must not be negative" }
        require(sizeBytes >= 0) { "Media size must not be negative" }
    }

    val stableKey: String
        get() = "$volumeName:$mediaStoreId"
}

enum class CategoryDecisionKind {
    POSITIVE_EXAMPLE,
    ACCEPTED_LABEL,
    REJECTED_SUGGESTION,
}

/**
 * A human-owned decision. It remains separate from the reproducible embedding index. A recorded
 * vector space is evidence about the proposal that was reviewed, not a validity requirement for
 * the user's decision.
 */
data class CategoryDecision(
    val categoryId: UserCategoryId,
    val media: CategoryMediaIdentity,
    val kind: CategoryDecisionKind,
    val evidenceVectorSpaceId: String?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long = createdAtEpochMillis,
    val revision: Long = 0,
) {
    init {
        require(evidenceVectorSpaceId == null || evidenceVectorSpaceId.isNotBlank())
        require(evidenceVectorSpaceId == null || evidenceVectorSpaceId.length <= MAX_VECTOR_SPACE_ID_LENGTH)
        require(createdAtEpochMillis >= 0 && updatedAtEpochMillis >= createdAtEpochMillis)
        require(revision >= 0) { "Decision revision must not be negative" }
        require(media.kind == MediaKind.IMAGE) {
            "Semantic category decisions currently support images only"
        }
    }
}

data class UserCategorySnapshot(
    val categories: List<UserCategory>,
    val decisions: List<CategoryDecision>,
) {
    init {
        require(categories.map { it.id }.distinct().size == categories.size) {
            "Category snapshot contains duplicate IDs"
        }
        require(categories.map { it.normalizedName }.distinct().size == categories.size) {
            "Category snapshot contains duplicate names"
        }
        val categoryIds = categories.mapTo(hashSetOf()) { it.id }
        require(decisions.all { it.categoryId in categoryIds }) {
            "Category decision references a missing category"
        }
        require(
            decisions.map { it.categoryId to it.media.stableKey }.distinct().size == decisions.size,
        ) { "Category snapshot contains duplicate media decisions" }
    }
}

sealed interface UserCategoryReadResult {
    data class Success(val snapshot: UserCategorySnapshot) : UserCategoryReadResult

    data object Corrupt : UserCategoryReadResult

    data object Failure : UserCategoryReadResult
}

sealed interface UserCategoryWriteResult {
    data object Applied : UserCategoryWriteResult

    data object NoChanges : UserCategoryWriteResult

    data object Conflict : UserCategoryWriteResult

    data object MissingCategory : UserCategoryWriteResult

    data object IdentityConflict : UserCategoryWriteResult

    data object Failure : UserCategoryWriteResult
}

interface UserCategoryStore : AutoCloseable {
    fun readAll(): UserCategoryReadResult

    /** Atomically creates a category and its first explicit positive example. */
    fun createWithPositiveExample(
        category: UserCategory,
        positiveExample: CategoryDecision,
    ): UserCategoryWriteResult

    /**
     * Records one explicit human decision. Repeating the same decision intent is idempotent even
     * when the new request has a later timestamp. Existing decisions and changed identities are
     * never silently replaced.
     */
    fun recordDecision(decision: CategoryDecision): UserCategoryWriteResult

    /**
     * Atomically records an explicit set of human decisions for one category. Same-intent replays
     * are idempotent. If any item conflicts, none of the new decisions may be persisted.
     */
    fun recordDecisions(decisions: List<CategoryDecision>): UserCategoryWriteResult
}

fun normalizeCategoryName(value: String): String = value.trim()
    .lowercase(Locale.ROOT)
    // Unicode lowercasing turns U+0130 (Turkish capital dotted I) into `i` + U+0307.
    // Removing only that case-mapping mark keeps Turkish category names idempotent without
    // broadly folding unrelated accents or changing their user-visible spelling.
    .replace(COMBINING_DOT_ABOVE.toString(), "")
    .replace(WHITESPACE_PATTERN, " ")

private val WHITESPACE_PATTERN = Regex("\\s+")
private const val COMBINING_DOT_ABOVE = '\u0307'
private const val MAX_CATEGORY_ID_LENGTH = 128
private const val MAX_CATEGORY_NAME_LENGTH = 80
private const val MAX_VECTOR_SPACE_ID_LENGTH = 256

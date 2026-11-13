package io.github.kurdojotaro.picadoosh.core.contracts

enum class MediaKind {
    IMAGE,
    VIDEO,
}

enum class MediaCatalogSort {
    NEWEST_FIRST,
    OLDEST_FIRST,
    ;

    fun opposite(): MediaCatalogSort = when (this) {
        NEWEST_FIRST -> OLDEST_FIRST
        OLDEST_FIRST -> NEWEST_FIRST
    }
}

enum class MediaCatalogFilter {
    ALL,
    IMAGES,
    VIDEOS,
}

data class MediaCatalogItem(
    val mediaStoreId: Long,
    val volumeName: String,
    val contentUri: String,
    val kind: MediaKind,
    val displayName: String,
    val mimeType: String?,
    val sizeBytes: Long,
    val modifiedEpochSeconds: Long,
    /** MediaStore-owned metadata used only for source-folder grouping; never a raw filesystem path. */
    val relativePath: String? = null,
)

data class MediaCatalogStreamKey(
    val volumeName: String,
    val kind: MediaKind,
)

data class MediaCatalogPagePosition(
    val modifiedEpochSeconds: Long,
    val mediaStoreId: Long,
)

data class MediaCatalogStreamPosition(
    val stream: MediaCatalogStreamKey,
    val position: MediaCatalogPagePosition,
)

data class MediaCatalogVolumeRevision(
    val volumeName: String,
    val version: String,
    val generation: Long,
)

data class MediaCatalogPageToken(
    val streamPositions: List<MediaCatalogStreamPosition>,
    val volumeRevisions: List<MediaCatalogVolumeRevision>,
    val sort: MediaCatalogSort = MediaCatalogSort.NEWEST_FIRST,
    val filter: MediaCatalogFilter = MediaCatalogFilter.ALL,
) {
    init {
        require(streamPositions.map { it.stream }.distinct().size == streamPositions.size) {
            "Media catalog page token contains duplicate streams"
        }
        require(volumeRevisions.map { it.volumeName }.distinct().size == volumeRevisions.size) {
            "Media catalog page token contains duplicate volumes"
        }
    }

    fun positionFor(stream: MediaCatalogStreamKey): MediaCatalogPagePosition? =
        streamPositions.firstOrNull { it.stream == stream }?.position

}

sealed interface MediaCatalogResult {
    data class Available(
        val items: List<MediaCatalogItem>,
        val nextPageToken: MediaCatalogPageToken? = null,
        val previousPageToken: MediaCatalogPageToken? = null,
        val windowLimit: Int? = null,
    ) : MediaCatalogResult {
        val isTruncated: Boolean
            get() = nextPageToken != null || previousPageToken != null
    }

    data object PermissionRequired : MediaCatalogResult

    data object AccessRevokedOrMissing : MediaCatalogResult

    data object RefreshRequired : MediaCatalogResult

    data object QueryFailed : MediaCatalogResult
}

enum class MediaUriReadability {
    READABLE,
    ACCESS_REVOKED_OR_MISSING,
}

interface ReadOnlyMediaCatalog {
    fun readVisibleMedia(
        permission: MediaPermissionSnapshot,
        limit: Int,
        after: MediaCatalogPageToken? = null,
        sort: MediaCatalogSort = MediaCatalogSort.NEWEST_FIRST,
        filter: MediaCatalogFilter = MediaCatalogFilter.ALL,
    ): MediaCatalogResult

    fun checkReadability(item: MediaCatalogItem): MediaUriReadability
}

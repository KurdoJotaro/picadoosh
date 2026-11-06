package io.github.kurdojotaro.picadoosh.core.contracts

enum class MediaKind {
    IMAGE,
    VIDEO,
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
)

sealed interface MediaCatalogResult {
    data class Available(
        val items: List<MediaCatalogItem>,
        val isTruncated: Boolean = false,
        val windowLimit: Int? = null,
    ) : MediaCatalogResult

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
    ): MediaCatalogResult

    fun checkReadability(item: MediaCatalogItem): MediaUriReadability
}

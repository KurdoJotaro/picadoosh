package io.github.kurdojotaro.picadoosh.core.contracts

enum class MediaPermissionScope {
    NONE,
    SELECTED,
    IMAGES_ONLY,
    VIDEOS_ONLY,
    MIXED,
    FULL,
}

enum class MediaPermissionChange {
    INITIAL,
    UNCHANGED,
    GRANTED,
    REVOKED,
    SCOPE_CHANGED,
}

data class MediaPermissionSnapshot(
    val fullImageAccess: Boolean = false,
    val fullVideoAccess: Boolean = false,
    val selectedVisualAccess: Boolean = false,
) {
    val scope: MediaPermissionScope
        get() = when {
            fullImageAccess && fullVideoAccess -> MediaPermissionScope.FULL
            selectedVisualAccess && (fullImageAccess || fullVideoAccess) -> MediaPermissionScope.MIXED
            selectedVisualAccess -> MediaPermissionScope.SELECTED
            fullImageAccess -> MediaPermissionScope.IMAGES_ONLY
            fullVideoAccess -> MediaPermissionScope.VIDEOS_ONLY
            else -> MediaPermissionScope.NONE
        }

    val canReadVisualMedia: Boolean
        get() = scope != MediaPermissionScope.NONE

    fun changeFrom(previous: MediaPermissionSnapshot?): MediaPermissionChange = when {
        previous == null -> MediaPermissionChange.INITIAL
        previous == this -> MediaPermissionChange.UNCHANGED
        previous.canReadVisualMedia && !canReadVisualMedia -> MediaPermissionChange.REVOKED
        !previous.canReadVisualMedia && canReadVisualMedia -> MediaPermissionChange.GRANTED
        else -> MediaPermissionChange.SCOPE_CHANGED
    }
}

package io.github.kurdojotaro.picadoosh.core.storage

import android.app.PendingIntent
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.MediaStore
import io.github.kurdojotaro.picadoosh.core.contracts.ExactRelativePathUpdater
import io.github.kurdojotaro.picadoosh.core.contracts.ExactUpdateResult
import io.github.kurdojotaro.picadoosh.core.contracts.M0SyntheticMovePolicy
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MoveApprovalEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveQueryVisibility
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetQuery
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveVolumeReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.MoveWriteAccessChecker
import io.github.kurdojotaro.picadoosh.core.contracts.ReadOnlyMoveMetadataSource
import io.github.kurdojotaro.picadoosh.core.contracts.SyntheticFixtureCandidate
import io.github.kurdojotaro.picadoosh.core.contracts.SyntheticMoveFixture

/** Creates a one-shot OS consent request for exactly one already-validated fixture URI. */
class AndroidMoveWriteRequestFactory(
    private val contentResolver: ContentResolver,
) {
    fun create(approval: MoveApprovalEvidence): PendingIntent {
        require(M0SyntheticMovePolicy.isAllowed(approval))
        val uri = approval.request.source.exactMediaStoreItemUri(approval.mediaKind)
        return MediaStore.createWriteRequest(contentResolver, listOf(uri))
    }
}

/** Checks the temporary write grant on the exact URI immediately before dispatch. */
class AndroidMoveWriteAccessChecker(
    private val context: Context,
) : MoveWriteAccessChecker {
    override fun hasExactWriteAccess(contentUri: String): Boolean {
        val uri = Uri.parse(contentUri)
        return context.checkUriPermission(
            uri,
            Process.myPid(),
            Process.myUid(),
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        ) == PackageManager.PERMISSION_GRANTED
    }
}

/** The only production mutation adapter in M0-02D: one exact RELATIVE_PATH update. */
class AndroidExactRelativePathUpdater(
    private val contentResolver: ContentResolver,
) : ExactRelativePathUpdater {
    override fun update(approval: MoveApprovalEvidence): ExactUpdateResult {
        if (!M0SyntheticMovePolicy.isAllowed(approval)) return ExactUpdateResult.Threw
        return try {
            val uri = approval.request.source.exactMediaStoreItemUri(approval.mediaKind)
            val values = ContentValues(1).apply {
                put(MediaStore.MediaColumns.RELATIVE_PATH, approval.request.target.relativePath)
            }
            ExactUpdateResult.Returned(contentResolver.update(uri, values, null, null))
        } catch (_: SecurityException) {
            ExactUpdateResult.Threw
        } catch (_: RuntimeException) {
            ExactUpdateResult.Threw
        }
    }
}

sealed interface SyntheticFixtureDiscoveryResult {
    data class Found(val candidate: SyntheticFixtureCandidate) : SyntheticFixtureDiscoveryResult

    data object Missing : SyntheticFixtureDiscoveryResult

    data object Ambiguous : SyntheticFixtureDiscoveryResult

    data object InsufficientVisibility : SyntheticFixtureDiscoveryResult

    data object InvalidFixture : SyntheticFixtureDiscoveryResult

    data object Error : SyntheticFixtureDiscoveryResult
}

/**
 * Looks up only a locked fixture name/path. It never enumerates or returns unrelated media.
 */
class AndroidSyntheticFixtureDiscovery(
    private val source: ReadOnlyMoveMetadataSource,
) {
    fun findSource(
        fixture: SyntheticMoveFixture,
        permission: MediaPermissionSnapshot,
    ): SyntheticFixtureDiscoveryResult {
        val hasFullVisibility = when (fixture.mediaKind) {
            MediaKind.IMAGE -> permission.fullImageAccess
            MediaKind.VIDEO -> permission.fullVideoAccess
        }
        if (!hasFullVisibility) return SyntheticFixtureDiscoveryResult.InsufficientVisibility
        val target = MoveTarget(
            volumeName = M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME,
            relativePath = fixture.sourceRelativePath,
            displayName = fixture.displayName,
        )
        val matches = when (
            val result = source.readTarget(MoveTargetQuery(fixture.mediaKind, target, permission))
        ) {
            is MoveTargetReadResult.Available -> {
                if (result.visibility != MoveQueryVisibility.COMPLETE) {
                    return SyntheticFixtureDiscoveryResult.InsufficientVisibility
                }
                result.items
            }
            MoveTargetReadResult.AccessDenied ->
                return SyntheticFixtureDiscoveryResult.InsufficientVisibility
            MoveTargetReadResult.Error -> return SyntheticFixtureDiscoveryResult.Error
        }
        if (matches.isEmpty()) return SyntheticFixtureDiscoveryResult.Missing
        if (matches.size != 1) return SyntheticFixtureDiscoveryResult.Ambiguous
        val item = matches.single()
        val ownerPackageName = item.ownerPackageName
        if (
            item.mimeType != fixture.mimeType ||
            item.sizeBytes != fixture.sizeBytes ||
            item.syntheticContentSha256?.equals(fixture.sha256, true) != true ||
            ownerPackageName != M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID ||
            item.generationModified == null
        ) {
            return SyntheticFixtureDiscoveryResult.InvalidFixture
        }
        val volume = when (val result = source.readVolume(item.volumeName)) {
            is MoveVolumeReadResult.Available -> result.snapshot
            else -> return SyntheticFixtureDiscoveryResult.Error
        }
        return SyntheticFixtureDiscoveryResult.Found(
            SyntheticFixtureCandidate(
                fixture = fixture,
                source = MoveSourceIdentity(
                    itemId = MoveItemId("${item.volumeName}:${item.mediaStoreId}"),
                    contentUri = item.contentUri,
                    volumeName = item.volumeName,
                    mediaStoreId = item.mediaStoreId,
                ),
                revision = MoveSourceRevision(
                    displayName = item.displayName,
                    relativePath = item.relativePath,
                    sizeBytes = item.sizeBytes,
                    modifiedEpochSeconds = item.modifiedEpochSeconds,
                    generationModified = item.generationModified,
                ),
                volume = volume,
                ownerPackageName = ownerPackageName,
            ),
        )
    }
}

private fun MoveSourceIdentity.exactMediaStoreItemUri(mediaKind: MediaKind): Uri {
    val uri = Uri.parse(contentUri)
    require(uri.scheme == ContentResolver.SCHEME_CONTENT && uri.authority == MediaStore.AUTHORITY)
    require(MediaStore.getVolumeName(uri) == volumeName)
    require(uri.lastPathSegment?.toLongOrNull() == mediaStoreId)
    val expectedCollection = when (mediaKind) {
        MediaKind.IMAGE -> MediaStore.Images.Media.getContentUri(volumeName)
        MediaKind.VIDEO -> MediaStore.Video.Media.getContentUri(volumeName)
    }
    require(uri.toString() == "$expectedCollection/$mediaStoreId")
    return uri
}

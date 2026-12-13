package io.github.kurdojotaro.picadoosh.core.storage

import android.app.PendingIntent
import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import io.github.kurdojotaro.picadoosh.core.contracts.ExactRelativePathUpdater
import io.github.kurdojotaro.picadoosh.core.contracts.ExactUpdateResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MoveApprovalEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.ProductionMovePolicy

/** Separate from the synthetic fixture allowlist. No app/release caller activates this adapter. */
class AndroidProductionMoveWriteRequestFactory internal constructor(
    private val policy: ProductionMovePolicy,
    private val request: (List<Uri>) -> PendingIntent,
) {
    constructor(resolver: ContentResolver, policy: ProductionMovePolicy) : this(
        policy,
        { uris -> MediaStore.createWriteRequest(resolver, uris) },
    )

    fun create(approval: MoveApprovalEvidence): PendingIntent {
        require(policy.policyFor(approval) != null) { "Production move approval is invalid" }
        return request(listOf(approval.exactProductionItemUri()))
    }
}

/** Performs at most one exact RELATIVE_PATH update; the coordinator owns journal and postflight. */
class AndroidProductionExactRelativePathUpdater internal constructor(
    private val policy: ProductionMovePolicy,
    private val update: (Uri, ContentValues) -> Int,
) : ExactRelativePathUpdater {
    constructor(resolver: ContentResolver, policy: ProductionMovePolicy) : this(
        policy,
        { uri, values -> resolver.update(uri, values, null, null) },
    )

    override fun update(approval: MoveApprovalEvidence): ExactUpdateResult {
        if (policy.policyFor(approval) == null) return ExactUpdateResult.Threw
        return try {
            val uri = approval.exactProductionItemUri()
            val values = ContentValues(1).apply {
                put(MediaStore.MediaColumns.RELATIVE_PATH, approval.request.target.relativePath)
            }
            ExactUpdateResult.Returned(update(uri, values))
        } catch (_: SecurityException) {
            ExactUpdateResult.Threw
        } catch (_: RuntimeException) {
            ExactUpdateResult.Threw
        }
    }
}

private fun MoveApprovalEvidence.exactProductionItemUri(): Uri {
    val source = request.source
    val uri = Uri.parse(source.contentUri)
    require(uri.scheme == ContentResolver.SCHEME_CONTENT && uri.authority == MediaStore.AUTHORITY)
    require(MediaStore.getVolumeName(uri) == source.volumeName)
    require(uri.lastPathSegment?.toLongOrNull() == source.mediaStoreId)
    val collection = when (mediaKind) {
        MediaKind.IMAGE -> MediaStore.Images.Media.getContentUri(source.volumeName)
        MediaKind.VIDEO -> MediaStore.Video.Media.getContentUri(source.volumeName)
    }
    require(uri.toString() == "$collection/${source.mediaStoreId}")
    return uri
}

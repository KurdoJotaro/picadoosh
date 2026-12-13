package io.github.kurdojotaro.picadoosh.fixtureowner

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Process
import android.provider.MediaStore
import io.github.kurdojotaro.picadoosh.core.contracts.M0SyntheticMovePolicy
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.SyntheticFixtureKey
import io.github.kurdojotaro.picadoosh.core.contracts.SyntheticMoveFixture
import java.security.MessageDigest

sealed interface FixtureCreateResult {
    data class Created(
        val uri: String,
        val ownerPackageName: String,
        val sha256: String,
    ) : FixtureCreateResult

    data object DifferentUidNotProven : FixtureCreateResult

    data object Collision : FixtureCreateResult

    data object FailedBeforeInsert : FixtureCreateResult

    /** The exact pending URI is retained for human review; this helper never auto-deletes it. */
    data class PendingAfterFailure(val uri: String) : FixtureCreateResult
}

/**
 * Test-only writer restricted to the two embedded fixtures. There is intentionally no arbitrary
 * path, byte array, update, delete, trash, or cleanup API.
 */
class FixtureMediaStoreWriter(
    private val context: Context,
    private val peerApplicationId: String = FixtureAssetCatalog.PICADOOSH_APPLICATION_ID,
) {
    init {
        require(peerApplicationId in FixtureAssetCatalog.allowedPeerApplicationIds)
    }

    private val resolver = context.contentResolver

    fun create(key: SyntheticFixtureKey): FixtureCreateResult {
        if (!differentUidIsProven()) return FixtureCreateResult.DifferentUidNotProven
        val fixture = M0SyntheticMovePolicy.fixture(key)
        val collection = fixture.collectionUri()
        if (hasCollision(collection, fixture)) return FixtureCreateResult.Collision

        val bytes = try {
            context.assets.open(fixture.assetFileName).use { it.readBytes() }
        } catch (_: RuntimeException) {
            return FixtureCreateResult.FailedBeforeInsert
        }
        if (bytes.size.toLong() != fixture.sizeBytes || sha256(bytes) != fixture.sha256) {
            return FixtureCreateResult.FailedBeforeInsert
        }

        val uri = try {
            resolver.insert(
                collection,
                ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fixture.displayName)
                    put(MediaStore.MediaColumns.MIME_TYPE, fixture.mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, fixture.sourceRelativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                },
            )
        } catch (_: RuntimeException) {
            null
        } ?: return FixtureCreateResult.FailedBeforeInsert

        return try {
            resolver.openOutputStream(uri, "w")?.use { it.write(bytes) }
                ?: return FixtureCreateResult.PendingAfterFailure(uri.toString())
            val finalized = resolver.update(
                uri,
                ContentValues(1).apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null,
            )
            if (finalized != 1) return FixtureCreateResult.PendingAfterFailure(uri.toString())
            verifyCreated(uri, fixture)
                ?: FixtureCreateResult.PendingAfterFailure(uri.toString())
        } catch (_: RuntimeException) {
            FixtureCreateResult.PendingAfterFailure(uri.toString())
        }
    }

    private fun differentUidIsProven(): Boolean = try {
        context.packageName == FixtureAssetCatalog.OWNER_APPLICATION_ID &&
            context.applicationInfo.uid == Process.myUid() &&
            context.packageManager.getPackageUid(peerApplicationId, 0) !=
            Process.myUid()
    } catch (_: RuntimeException) {
        false
    }

    private fun hasCollision(collection: Uri, fixture: SyntheticMoveFixture): Boolean = try {
        resolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND " +
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
            arrayOf(fixture.sourceRelativePath, fixture.displayName),
            null,
        )?.use { it.count != 0 } ?: true
    } catch (_: RuntimeException) {
        true
    }

    private fun verifyCreated(uri: Uri, fixture: SyntheticMoveFixture): FixtureCreateResult.Created? {
        val metadataMatches = resolver.query(
            uri,
            arrayOf(
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.RELATIVE_PATH,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.OWNER_PACKAGE_NAME,
                MediaStore.MediaColumns.IS_PENDING,
            ),
            null,
            null,
            null,
        )?.use { cursor ->
            cursor.moveToFirst() && cursor.count == 1 &&
                cursor.getString(0) == fixture.displayName &&
                cursor.getString(1) == fixture.mimeType &&
                cursor.getString(2) == fixture.sourceRelativePath &&
                cursor.getLong(3) == fixture.sizeBytes &&
                cursor.getString(4) == FixtureAssetCatalog.OWNER_APPLICATION_ID &&
                cursor.getInt(5) == 0
        } == true
        if (!metadataMatches) return null
        val observedHash = resolver.openInputStream(uri)?.use { sha256(it.readBytes()) } ?: return null
        if (observedHash != fixture.sha256) return null
        return FixtureCreateResult.Created(
            uri = uri.toString(),
            ownerPackageName = FixtureAssetCatalog.OWNER_APPLICATION_ID,
            sha256 = observedHash,
        )
    }

    private fun SyntheticMoveFixture.collectionUri(): Uri = when (mediaKind) {
        MediaKind.IMAGE -> MediaStore.Images.Media.getContentUri(
            M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME,
        )
        MediaKind.VIDEO -> MediaStore.Video.Media.getContentUri(
            M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME,
        )
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString("") { "%02X".format(it) }
}

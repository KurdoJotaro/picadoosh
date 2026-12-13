package io.github.kurdojotaro.picadoosh.core.storage

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.ExactUpdateResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaStoreVolumeSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MoveApprovalEvidence
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationLink
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.MoveSourceRevision
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTarget
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetOptionId
import io.github.kurdojotaro.picadoosh.core.contracts.ProductionMovePolicy
import io.github.kurdojotaro.picadoosh.core.contracts.SafeMoveRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

/** Intercepted adapter calls only. This test does not mutate a real MediaStore item. */
@RunWith(AndroidJUnit4::class)
class AndroidProductionMoveAdaptersInstrumentedTest {
    private val policy = ProductionMovePolicy { null }
    private val approval = approval()

    @Test
    fun exactSingleItemRequestAndSingleRelativePathUpdate() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var requested = emptyList<Uri>()
        val factory = AndroidProductionMoveWriteRequestFactory(policy) { uris ->
            requested = uris
            PendingIntent.getActivity(
                context, 0, Intent("io.github.kurdojotaro.picadoosh.TEST_ONLY"),
                PendingIntent.FLAG_IMMUTABLE,
            )
        }
        factory.create(approval)
        assertEquals(listOf(Uri.parse(approval.request.source.contentUri)), requested)

        var updated = 0
        val updater = AndroidProductionExactRelativePathUpdater(policy) { uri, values ->
            updated++
            assertEquals(requested.single(), uri)
            assertEquals(setOf(MediaStore.MediaColumns.RELATIVE_PATH), values.keySet())
            assertEquals(ProductionMovePolicy.TARGET_PATH, values.getAsString(MediaStore.MediaColumns.RELATIVE_PATH))
            1
        }
        assertEquals(ExactUpdateResult.Returned(1), updater.update(approval))
        assertEquals(1, updated)
    }

    @Test
    fun syntheticEvidenceAndWrongTargetNeverReachAndroidCalls() {
        var requests = 0
        var updates = 0
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val factory = AndroidProductionMoveWriteRequestFactory(policy) {
            requests++
            PendingIntent.getActivity(
                context, 1, Intent("io.github.kurdojotaro.picadoosh.TEST_ONLY"),
                PendingIntent.FLAG_IMMUTABLE,
            )
        }
        val updater = AndroidProductionExactRelativePathUpdater(policy) { _, _ ->
            updates++
            1
        }
        val synthetic = approval.copy(
            syntheticContentSha256 = "A".repeat(64),
            syntheticFingerprintVerified = true,
        )
        val wrongTarget = approval.copy(request = approval.request.copy(
            target = approval.request.target.copy(relativePath = "Pictures/Other/"),
        ))
        listOf(synthetic, wrongTarget).forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) { factory.create(invalid) }
            assertEquals(ExactUpdateResult.Threw, updater.update(invalid))
        }
        assertEquals(0, requests)
        assertEquals(0, updates)
    }

    private fun approval(): MoveApprovalEvidence {
        val source = MoveSourceIdentity(
            MoveItemId("external_primary:7"),
            "content://media/external_primary/images/media/7", "external_primary", 7,
        )
        return MoveApprovalEvidence(
            request = SafeMoveRequest(
                operation = MoveOperationLink(MoveOperationId("test")),
                source = source,
                approvedRevision = MoveSourceRevision("sample.jpg", "Pictures/Source/", 120, 12, 5),
                target = MoveTarget("external_primary", ProductionMovePolicy.TARGET_PATH, "sample.jpg"),
            ),
            approvedTargetOptionId = MoveTargetOptionId(ProductionMovePolicy.FORWARD_OPTION),
            mediaKind = MediaKind.IMAGE,
            mimeType = "image/jpeg",
            approvedVolume = MediaStoreVolumeSnapshot("external_primary", "v1", 10),
            expectedOwnerPackageName = "owner.app",
        )
    }
}

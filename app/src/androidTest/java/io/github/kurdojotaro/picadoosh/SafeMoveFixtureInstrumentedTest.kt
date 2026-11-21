package io.github.kurdojotaro.picadoosh

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.M0SyntheticMovePolicy
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MoveOperationId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveQueryVisibility
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetOptionId
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetQuery
import io.github.kurdojotaro.picadoosh.core.contracts.MoveTargetReadResult
import io.github.kurdojotaro.picadoosh.core.contracts.SyntheticFixtureKey
import io.github.kurdojotaro.picadoosh.core.storage.AndroidReadOnlyMoveMetadataSource
import io.github.kurdojotaro.picadoosh.core.storage.AndroidSyntheticFixtureDiscovery
import io.github.kurdojotaro.picadoosh.core.storage.SyntheticFixtureDiscoveryResult
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Reads only the two locked D1 fixtures and approved A/B target metadata; it never mutates media. */
@RunWith(AndroidJUnit4::class)
class SafeMoveFixtureInstrumentedTest {
    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun lockedFixturesHaveSeparateOwnerAndClearApprovedTargets() {
        assumeTrue(hasFullMediaAccess())
        val metadata = AndroidReadOnlyMoveMetadataSource(context)
        val discovery = AndroidSyntheticFixtureDiscovery(metadata)
        val permission = MediaPermissionSnapshot(
            fullImageAccess = true,
            fullVideoAccess = true,
        )
        val appUid = context.applicationInfo.uid
        val ownerUid = context.packageManager.getApplicationInfo(
            M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID,
            0,
        ).uid
        assertNotEquals(appUid, ownerUid)

        SyntheticFixtureKey.entries.forEach { key ->
            val fixture = M0SyntheticMovePolicy.fixture(key)
            val found = discovery.findSource(fixture, permission)
                as SyntheticFixtureDiscoveryResult.Found
            assertEquals(fixture.sourceRelativePath, found.candidate.revision.relativePath)
            assertEquals(fixture.sha256, found.candidate.fixture.sha256)
            assertEquals(
                M0SyntheticMovePolicy.FIXTURE_OWNER_APPLICATION_ID,
                found.candidate.ownerPackageName,
            )

            listOf("ST-01-A", "ST-01-B").forEach { optionId ->
                val approval = found.candidate.approvalFor(
                    operationId = MoveOperationId(UUID.randomUUID().toString()),
                    targetOptionId = MoveTargetOptionId(optionId),
                )
                val target = metadata.readTarget(
                    MoveTargetQuery(
                        mediaKind = fixture.mediaKind,
                        target = approval.request.target,
                        permission = permission,
                    ),
                ) as MoveTargetReadResult.Available
                assertEquals(MoveQueryVisibility.COMPLETE, target.visibility)
                assertTrue("Approved target must be collision-free", target.items.isEmpty())
            }
        }
    }

    private fun hasFullMediaAccess(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) ==
            PackageManager.PERMISSION_GRANTED &&
            context.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) ==
            PackageManager.PERMISSION_GRANTED
}

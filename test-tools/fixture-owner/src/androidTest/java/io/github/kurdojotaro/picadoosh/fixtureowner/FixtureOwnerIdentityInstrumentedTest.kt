package io.github.kurdojotaro.picadoosh.fixtureowner

import android.os.Process
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FixtureOwnerIdentityInstrumentedTest {
    @Test
    fun selfInstrumentationRunsAsFixtureOwnerProcess() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val targetContext = instrumentation.targetContext
        val testContext = instrumentation.context

        assertEquals(FixtureAssetCatalog.OWNER_APPLICATION_ID, targetContext.packageName)
        assertEquals(targetContext.applicationInfo.uid, Process.myUid())
        assertNotEquals(testContext.packageName, targetContext.packageName)
        assertNotEquals(testContext.applicationInfo.uid, Process.myUid())
    }

    @Test
    fun configuredSt01PeerIsInstalledUnderADifferentUid() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val peerApplicationId = InstrumentationRegistry.getArguments()
            .getString(PEER_APPLICATION_ID_ARGUMENT)
        assumeTrue(peerApplicationId != null)
        assertTrue(peerApplicationId in FixtureAssetCatalog.allowedPeerApplicationIds)

        val peerUid = instrumentation.targetContext.packageManager.getPackageUid(
            requireNotNull(peerApplicationId),
            0,
        )
        assertNotEquals(Process.myUid(), peerUid)
    }

    private companion object {
        const val PEER_APPLICATION_ID_ARGUMENT = "picadoosh.peerApplicationId"
    }
}

package io.github.kurdojotaro.picadoosh

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QaActivityLifecycleInstrumentedTest {
    @Test
    fun recreationBackgroundReturnAndOrientationChangeRemainHealthy() {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            val initialIdentity = activityIdentity(scenario)
            scenario.recreate()
            val recreatedIdentity = activityIdentity(scenario)
            assertNotEquals(initialIdentity, recreatedIdentity)

            scenario.moveToState(Lifecycle.State.STARTED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            assertEquals(Lifecycle.State.RESUMED, activityState(scenario))

            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            awaitOrientation(scenario, Configuration.ORIENTATION_LANDSCAPE)
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
            awaitOrientation(scenario, Configuration.ORIENTATION_PORTRAIT)
        } finally {
            scenario.close()
        }
    }

    private fun activityIdentity(scenario: ActivityScenario<MainActivity>): Int {
        val identity = AtomicInteger()
        scenario.onActivity { activity ->
            assertEquals(Lifecycle.State.RESUMED, activity.lifecycle.currentState)
            identity.set(System.identityHashCode(activity))
        }
        return identity.get()
    }

    private fun activityState(scenario: ActivityScenario<MainActivity>): Lifecycle.State {
        var state = Lifecycle.State.DESTROYED
        scenario.onActivity { state = it.lifecycle.currentState }
        return state
    }

    private fun awaitOrientation(scenario: ActivityScenario<MainActivity>, expected: Int) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (System.nanoTime() < deadline) {
            var observed = Configuration.ORIENTATION_UNDEFINED
            scenario.onActivity { observed = it.resources.configuration.orientation }
            if (observed == expected) return
            Thread.sleep(100)
        }
        throw AssertionError("Orientation did not reach expected value $expected")
    }
}

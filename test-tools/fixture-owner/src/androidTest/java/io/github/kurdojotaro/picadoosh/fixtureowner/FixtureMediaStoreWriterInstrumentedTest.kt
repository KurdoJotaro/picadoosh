package io.github.kurdojotaro.picadoosh.fixtureowner

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kurdojotaro.picadoosh.core.contracts.SyntheticFixtureKey
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FixtureMediaStoreWriterInstrumentedTest {
    @Test
    fun createExactlyOneExplicitFixture_whenMutationGateIsEnabled() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue(arguments.getString(ALLOW_MUTATION_ARGUMENT) == "true")
        val key = SyntheticFixtureKey.valueOf(
            requireNotNull(arguments.getString(FIXTURE_KEY_ARGUMENT)) {
                "Explicit IMAGE or VIDEO fixture key is required"
            },
        )

        val result = FixtureMediaStoreWriter(instrumentation.targetContext).create(key)

        assertTrue("Fixture creation failed closed: $result", result is FixtureCreateResult.Created)
    }

    private companion object {
        const val ALLOW_MUTATION_ARGUMENT = "picadoosh.allowFixtureMutation"
        const val FIXTURE_KEY_ARGUMENT = "picadoosh.fixtureKey"
    }
}

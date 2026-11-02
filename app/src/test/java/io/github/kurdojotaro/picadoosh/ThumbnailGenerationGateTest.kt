package io.github.kurdojotaro.picadoosh

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbnailGenerationGateTest {
    @Test
    fun `permission invalidation rejects late thumbnail delivery`() {
        val gate = ThumbnailGenerationGate()
        val oldRequest = gate.capture()

        gate.invalidate()

        assertFalse(gate.isCurrent(oldRequest))
        assertTrue(gate.isCurrent(gate.capture()))
    }
}

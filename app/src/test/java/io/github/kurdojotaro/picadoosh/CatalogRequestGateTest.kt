package io.github.kurdojotaro.picadoosh

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogRequestGateTest {
    @Test
    fun `scope reevaluation rejects an older result`() {
        val gate = CatalogRequestGate()
        val requestA = gate.beginRequest()

        gate.invalidate()

        assertFalse(gate.isCurrent(requestA))
    }

    @Test
    fun `new request wins even when the older request completes later`() {
        val gate = CatalogRequestGate()
        val requestA = gate.beginRequest()
        val requestB = gate.beginRequest()
        var visibleResult = "none"

        gate.publishIfCurrent(requestB) { visibleResult = "B" }
        gate.publishIfCurrent(requestA) { visibleResult = "A" }

        assertEquals("B", visibleResult)
    }

    @Test
    fun `permission revocation keeps an in flight result from restoring the catalog`() {
        val gate = CatalogRequestGate()
        val request = gate.beginRequest()
        var visibleResult = "safe-empty"

        gate.invalidate()
        gate.publishIfCurrent(request) { visibleResult = "stale-catalog" }

        assertEquals("safe-empty", visibleResult)
    }

    @Test
    fun `partial selection change invalidates a request even when permission booleans match`() {
        val gate = CatalogRequestGate()
        val request = gate.beginRequest()
        val permissionBefore = Triple(false, false, true)
        val permissionAfter = Triple(false, false, true)

        gate.invalidate()

        assertEquals(permissionBefore, permissionAfter)
        assertFalse(gate.isCurrent(request))
    }

    @Test
    fun `late failure cannot replace a newer successful result`() {
        val gate = CatalogRequestGate()
        val oldRequest = gate.beginRequest()
        val newRequest = gate.beginRequest()
        var visibleResult = "none"

        gate.publishIfCurrent(newRequest) { visibleResult = "success" }
        gate.publishIfCurrent(oldRequest) { visibleResult = "late-error" }

        assertTrue(gate.isCurrent(newRequest))
        assertEquals("success", visibleResult)
    }
}

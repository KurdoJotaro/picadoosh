package io.github.kurdojotaro.picadoosh

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class St01MoveEntryTest {
    @Test
    fun onlyDebuggableIsolatedSt01PackageGetsSyntheticViewerEntry() {
        assertTrue(st01MoveEntryEnabled("io.github.kurdojotaro.picadoosh.st01", true))
        assertFalse(st01MoveEntryEnabled("io.github.kurdojotaro.picadoosh.st01", false))
        assertFalse(st01MoveEntryEnabled("io.github.kurdojotaro.picadoosh", true))
        assertFalse(st01MoveEntryEnabled("io.github.kurdojotaro.picadoosh", false))
    }
}

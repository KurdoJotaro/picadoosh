package io.github.kurdojotaro.picadoosh

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategorySuggestionSelectionTest {
    @Test
    fun `suggestions start selected and can be removed or added`() {
        var state = CategorySuggestionSelection.initial(listOf("one", "two", "three"))

        assertEquals(setOf("one", "two", "three"), state.selectedKeys)
        state = state.toggle("two")
        assertFalse("two" in state.selectedKeys)
        state = state.toggle("two")
        assertTrue("two" in state.selectedKeys)
    }

    @Test
    fun `reconcile preserves deselection and selects only newly proposed items`() {
        val initial = CategorySuggestionSelection.initial(listOf("one", "two"))
            .toggle("two")

        val reconciled = initial.reconcile(listOf("two", "three"))

        assertEquals(setOf("three"), reconciled.selectedKeys)
        assertEquals(setOf("two", "three"), reconciled.knownKeys)
    }

    @Test
    fun `unknown keys cannot be toggled or submitted`() {
        val state = CategorySuggestionSelection.initial(listOf("one"))

        assertEquals(state, state.toggle("missing"))
        assertEquals(listOf("one"), state.selectedFrom(listOf("missing", "one")))
    }
}

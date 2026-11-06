package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.AppDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class AppNavigationTest {
    @Test
    fun `all approved main areas are reachable without changing gallery start`() {
        val initial = AppNavigationState()

        assertEquals(AppDestination.GALLERY, initial.current)
        assertEquals(
            listOf(
                AppDestination.GALLERY,
                AppDestination.SMART,
                AppDestination.CATEGORIES,
                AppDestination.PEOPLE,
            ),
            AppNavigation.topLevelDestinations,
        )
    }

    @Test
    fun `top-level selection and back return safely to gallery`() {
        AppNavigation.topLevelDestinations.drop(1).forEach { destination ->
            val selected = AppNavigation.selectTopLevel(AppNavigationState(), destination)

            assertEquals(destination, selected.current)
            assertEquals(AppDestination.GALLERY, AppNavigation.back(selected).current)
        }
    }

    @Test
    fun `settings returns to the top-level area that opened it`() {
        val people = AppNavigation.selectTopLevel(
            AppNavigationState(),
            AppDestination.PEOPLE,
        )
        val settings = AppNavigation.openSettings(people)

        assertEquals(AppDestination.SETTINGS, settings.current)
        assertEquals(AppDestination.PEOPLE, settings.returnDestination)
        assertEquals(AppDestination.PEOPLE, AppNavigation.back(settings).current)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `settings cannot be selected as a main area`() {
        AppNavigation.selectTopLevel(AppNavigationState(), AppDestination.SETTINGS)
    }

    @Test
    fun `back on gallery is a no-op`() {
        val state = AppNavigationState()

        assertSame(state, AppNavigation.back(state))
    }
}

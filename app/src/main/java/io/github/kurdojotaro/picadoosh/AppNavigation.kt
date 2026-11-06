package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.AppDestination

data class AppNavigationState(
    val current: AppDestination = AppDestination.GALLERY,
    val returnDestination: AppDestination = AppDestination.GALLERY,
)

object AppNavigation {
    val topLevelDestinations: List<AppDestination> = listOf(
        AppDestination.GALLERY,
        AppDestination.SMART,
        AppDestination.CATEGORIES,
        AppDestination.PEOPLE,
    )

    fun selectTopLevel(
        state: AppNavigationState,
        destination: AppDestination,
    ): AppNavigationState {
        require(destination in topLevelDestinations) { "Destination is not top-level" }
        return state.copy(current = destination, returnDestination = destination)
    }

    fun openSettings(state: AppNavigationState): AppNavigationState {
        val parent = state.current.takeIf { it in topLevelDestinations }
            ?: state.returnDestination.takeIf { it in topLevelDestinations }
            ?: AppDestination.GALLERY
        return state.copy(current = AppDestination.SETTINGS, returnDestination = parent)
    }

    fun back(state: AppNavigationState): AppNavigationState = when (state.current) {
        AppDestination.SETTINGS -> selectTopLevel(state, state.returnDestination)
        AppDestination.GALLERY -> state
        else -> selectTopLevel(state, AppDestination.GALLERY)
    }
}

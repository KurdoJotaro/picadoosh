package io.github.kurdojotaro.picadoosh.core.contracts

enum class AppDestination {
    GALLERY,
    SMART,
    CATEGORIES,
    PEOPLE,
    SETTINGS,
}

object AppLaunchContract {
    val initialDestination: AppDestination = AppDestination.GALLERY
}

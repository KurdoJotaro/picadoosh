package io.github.kurdojotaro.picadoosh

internal data class CategorySuggestionSelection(
    val knownKeys: Set<String>,
    val selectedKeys: Set<String>,
) {
    init {
        require(selectedKeys.all(knownKeys::contains))
    }

    fun toggle(key: String): CategorySuggestionSelection {
        if (key !in knownKeys) return this
        return copy(
            selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key,
        )
    }

    fun reconcile(availableKeys: Collection<String>): CategorySuggestionSelection {
        val available = availableKeys.toSet()
        val newKeys = available - knownKeys
        return CategorySuggestionSelection(
            knownKeys = available,
            selectedKeys = (selectedKeys intersect available) + newKeys,
        )
    }

    fun selectedFrom(availableKeys: Collection<String>): List<String> =
        availableKeys.filter(selectedKeys::contains)

    companion object {
        fun initial(keys: Collection<String>): CategorySuggestionSelection {
            val distinct = keys.toSet()
            return CategorySuggestionSelection(distinct, distinct)
        }
    }
}

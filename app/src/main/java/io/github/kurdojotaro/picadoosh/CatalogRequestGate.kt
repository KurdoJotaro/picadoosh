package io.github.kurdojotaro.picadoosh

/**
 * Main-thread request generation gate. Invalidating the gate makes every previously issued
 * generation stale, even when the observable permission booleans remain unchanged.
 */
internal class CatalogRequestGate {
    private var currentGeneration = 0L

    fun beginRequest(): Long = advance()

    fun invalidate() {
        advance()
    }

    fun isCurrent(generation: Long): Boolean = generation == currentGeneration

    fun publishIfCurrent(generation: Long, publish: () -> Unit): Boolean {
        if (!isCurrent(generation)) {
            return false
        }
        publish()
        return true
    }

    private fun advance(): Long {
        check(currentGeneration != Long.MAX_VALUE) { "Catalog request generation exhausted" }
        currentGeneration += 1
        return currentGeneration
    }
}

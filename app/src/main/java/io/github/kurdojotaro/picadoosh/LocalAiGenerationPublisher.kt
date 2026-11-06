package io.github.kurdojotaro.picadoosh

import java.util.concurrent.atomic.AtomicLong

/** Drops a queued AI result if its catalog/task generation became stale before UI publication. */
internal class LocalAiGenerationPublisher(
    private val generation: AtomicLong,
    private val isClosed: () -> Boolean,
    private val postToMain: (() -> Unit) -> Unit,
) {
    fun postIfCurrent(expectedGeneration: Long, action: () -> Unit) {
        if (isClosed() || generation.get() != expectedGeneration) return
        postToMain {
            if (!isClosed() && generation.get() == expectedGeneration) action()
        }
    }
}

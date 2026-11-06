package io.github.kurdojotaro.picadoosh

import java.util.concurrent.atomic.AtomicLong
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalAiGenerationPublisherTest {
    @Test
    fun queuedResultIsDroppedWhenGenerationChangesBeforeMainThreadRuns() {
        val generation = AtomicLong(7)
        val queued = mutableListOf<() -> Unit>()
        var publications = 0
        val publisher = LocalAiGenerationPublisher(
            generation = generation,
            isClosed = { false },
            postToMain = queued::add,
        )

        publisher.postIfCurrent(7) { publications++ }
        generation.incrementAndGet()
        queued.single().invoke()

        assertEquals(0, publications)
    }

    @Test
    fun currentQueuedResultPublishesExactlyOnce() {
        val generation = AtomicLong(7)
        val queued = mutableListOf<() -> Unit>()
        var publications = 0
        val publisher = LocalAiGenerationPublisher(
            generation = generation,
            isClosed = { false },
            postToMain = queued::add,
        )

        publisher.postIfCurrent(7) { publications++ }
        queued.single().invoke()

        assertEquals(1, publications)
    }
}

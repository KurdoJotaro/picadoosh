package io.github.kurdojotaro.picadoosh.feature.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class RetrievalMetricsTest {
    @Test
    fun calculatesDeterministicRetrievalMetrics() {
        val metrics = RetrievalMetricCalculator.calculate(
            listOf(
                RetrievalJudgement("q1", setOf("a"), listOf("a", "b", "c")),
                RetrievalJudgement("q2", setOf("c"), listOf("a", "c", "b")),
            ),
        )

        assertEquals(0.5, metrics.recallAt1, 0.00001)
        assertEquals(1.0, metrics.recallAt5, 0.00001)
        assertEquals(1.0, metrics.recallAt10, 0.00001)
        assertEquals(0.75, metrics.meanReciprocalRank, 0.00001)
        assertEquals((1.0 + 1.0 / (kotlin.math.ln(3.0) / kotlin.math.ln(2.0))) / 2.0, metrics.ndcgAt10, 0.00001)
    }
}

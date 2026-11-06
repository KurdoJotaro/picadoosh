package io.github.kurdojotaro.picadoosh.feature.ai

import kotlin.math.ln

data class RetrievalJudgement(
    val queryId: String,
    val relevantIds: Set<String>,
    val rankedIds: List<String>,
) {
    init {
        require(queryId.isNotBlank()) { "queryId must not be blank" }
        require(relevantIds.isNotEmpty()) { "Each benchmark query needs at least one relevant item" }
        require(rankedIds.distinct().size == rankedIds.size) { "rankedIds must be unique" }
    }
}

data class RetrievalMetrics(
    val recallAt1: Double,
    val recallAt5: Double,
    val recallAt10: Double,
    val meanReciprocalRank: Double,
    val ndcgAt10: Double,
)

object RetrievalMetricCalculator {
    fun calculate(judgements: List<RetrievalJudgement>): RetrievalMetrics {
        require(judgements.isNotEmpty()) { "Benchmark must contain at least one query" }
        return RetrievalMetrics(
            recallAt1 = judgements.map { it.recallAt(1) }.average(),
            recallAt5 = judgements.map { it.recallAt(5) }.average(),
            recallAt10 = judgements.map { it.recallAt(10) }.average(),
            meanReciprocalRank = judgements.map { it.reciprocalRank() }.average(),
            ndcgAt10 = judgements.map { it.ndcgAt(10) }.average(),
        )
    }

    private fun RetrievalJudgement.recallAt(k: Int): Double {
        val found = rankedIds.take(k).count(relevantIds::contains)
        return found.toDouble() / relevantIds.size.toDouble()
    }

    private fun RetrievalJudgement.reciprocalRank(): Double {
        val rank = rankedIds.indexOfFirst(relevantIds::contains)
        return if (rank < 0) 0.0 else 1.0 / (rank + 1).toDouble()
    }

    private fun RetrievalJudgement.ndcgAt(k: Int): Double {
        val actual = rankedIds.take(k).mapIndexed { index, id ->
            if (id in relevantIds) 1.0 / log2(index + 2.0) else 0.0
        }.sum()
        val ideal = (0 until minOf(k, relevantIds.size)).sumOf { index ->
            1.0 / log2(index + 2.0)
        }
        return if (ideal == 0.0) 0.0 else actual / ideal
    }

    private fun log2(value: Double): Double = ln(value) / ln(2.0)
}

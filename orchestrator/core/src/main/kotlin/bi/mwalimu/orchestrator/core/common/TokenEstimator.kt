package bi.mwalimu.orchestrator.core.common

/**
 * Estimation volontairement simple, indépendante du tokenizer du modèle.
 * Elle sert aux budgets de contexte et de preuves, pas à facturer des tokens.
 */
object TokenEstimator {
    const val CHARACTERS_PER_TOKEN: Int = 4

    fun estimate(text: String): Int {
        if (text.isBlank()) return 0
        return ((text.length + CHARACTERS_PER_TOKEN - 1) / CHARACTERS_PER_TOKEN)
            .coerceAtLeast(1)
    }

    fun estimateAll(texts: Iterable<String?>): Int =
        texts.sumOf { text -> if (text == null) 0 else estimate(text) }
}

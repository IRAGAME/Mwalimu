package bi.mwalimu.app.domain

import java.text.Normalizer
import java.util.Locale

/**
 * Normalisation légère pour la recherche hors ligne :
 * minuscules, suppression des accents, découpage en mots, stopwords français.
 */
object TextNormalizer {

    private val accentMarks = Regex("\\p{M}+")
    private val separators = Regex("[^a-z0-9]+")

    private val stopwords = setOf(
        "les", "des", "une", "est", "que", "qui", "quoi", "comment", "pourquoi",
        "dans", "pour", "avec", "sur", "pas", "plus", "moi", "mon", "ma", "mes",
        "ton", "ta", "tes", "son", "sa", "ses", "ce", "cette", "ces", "du", "de",
        "la", "le", "un", "et", "ou", "au", "aux", "en", "il", "elle", "on",
        "nous", "vous", "ils", "elles", "je", "tu", "se", "sont", "etre", "avoir",
        "fait", "faire", "donne", "donner", "explique", "expliquer", "aider",
        "aide", "svp", "stp", "peux", "veux", "sais", "comprends", "comprendre",
        "the", "and", "with", "this", "that", "how", "what", "why",
    )

    fun fold(input: String): String =
        Normalizer.normalize(input.lowercase(Locale.FRENCH), Normalizer.Form.NFD)
            .replace(accentMarks, "")

    fun tokens(input: String): List<String> =
        fold(input)
            .split(separators)
            .filter { it.length >= 3 && it !in stopwords }
            .distinct()

    fun containsWord(haystackFolded: String, word: String): Boolean {
        if (word.isBlank()) return false
        return Regex("(^|[^a-z0-9])${Regex.escape(word)}([^a-z0-9]|$)")
            .containsMatchIn(haystackFolded)
    }
}

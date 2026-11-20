package bi.mwalimu.orchestrator.core.common

import java.text.Normalizer
import java.util.Locale

/**
 * Normalisation commune aux composants déterministes.
 *
 * Le texte normalisé conserve les accents pour l'affichage et la génération.
 * La forme de recherche (`forMatching`) retire les accents et la ponctuation.
 */
internal object TextNormalizer {
    private val whitespace = Regex("\\s+")
    private val controlCharacters = Regex("[\\u0000-\\u001F\\u007F]")
    private val diacritics = Regex("\\p{M}+")
    private val nonAlphanumeric = Regex("[^a-z0-9]+")

    private val commandPrefixes = listOf(
        "pause",
        "stop",
        "arrete",
        "suivant",
        "precedent",
        "continue",
        "repete",
        "recommence",
        "recommencer",
        "simplifie",
        "plus simple",
        "exemple",
        "donne moi un exemple",
        "indice",
        "aide moi",
        "corrige",
        "resume",
        "quiz",
        "exercice",
        "change de lecon",
        "va au chapitre",
    )

    fun normalize(raw: String): String = raw
        .replace('\u00A0', ' ')
        .replace('’', '\'')
        .replace('–', '-')
        .replace('—', '-')
        .replace(controlCharacters, " ")
        .replace(whitespace, " ")
        .trim()

    fun forMatching(raw: String): String {
        val normalized = normalize(raw).lowercase(Locale.ROOT)
        val withoutDiacritics = Normalizer
            .normalize(normalized, Normalizer.Form.NFD)
            .replace(diacritics, "")
        return withoutDiacritics
            .replace(nonAlphanumeric, " ")
            .replace(whitespace, " ")
            .trim()
    }

    fun isCommand(raw: String): Boolean {
        if (normalize(raw).startsWith("/")) return true
        val matching = forMatching(raw)
        return commandPrefixes.any { prefix -> matching == prefix || matching.startsWith("$prefix ") }
    }
}

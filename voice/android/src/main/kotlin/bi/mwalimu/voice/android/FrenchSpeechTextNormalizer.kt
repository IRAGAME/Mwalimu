package bi.mwalimu.voice.android

/**
 * Petites corrections orthographiques avant la synthèse Supertonic.
 *
 * Supertonic n'utilise pas de phonémiseur : il lit directement les caractères.
 * Les nombres français `dix`, `six` et `huit` changent de prononciation selon
 * le mot suivant. Une graphie explicitement vocalique aide le modèle à choisir
 * la bonne réalisation, sans ajouter de dépendance ni de service réseau.
 *
 * Ce traitement ne modifie jamais le texte affiché à l'élève : il est appliqué
 * uniquement au texte envoyé au moteur TTS.
 */
internal fun normalizeFrenchForSpeech(text: String): String {
    var normalized = text

    // Formes composées : la consonne finale de `dix` dépend du nombre qui suit.
    normalized = DIX_BEFORE_HUIT_OR_NEUF.replace(normalized) { match ->
        matchCase(match.value, "diz")
    }
    normalized = DIX_BEFORE_SEPT.replace(normalized) { match ->
        matchCase(match.value, "diss")
    }

    // `dix` devant une pause ou en fin d'énoncé : /dis/.
    normalized = DIX_BEFORE_PAUSE.replace(normalized) { match ->
        matchCase(match.value, "dis")
    }
    // `dix` devant une voyelle ou un h muet : /diz/.
    normalized = DIX_BEFORE_VOWEL.replace(normalized) { match ->
        matchCase(match.value, "diz")
    }
    // `dix` devant une consonne : /di/.
    normalized = DIX_BEFORE_CONSONANT.replace(normalized) { match ->
        matchCase(match.value, "di")
    }

    // `six` suit les mêmes règles de liaison que `dix`.
    normalized = SIX_BEFORE_PAUSE.replace(normalized) { match ->
        matchCase(match.value, "sis")
    }
    normalized = SIX_BEFORE_VOWEL.replace(normalized) { match ->
        matchCase(match.value, "siz")
    }
    normalized = SIX_BEFORE_CONSONANT.replace(normalized) { match ->
        matchCase(match.value, "si")
    }

    // `huit` perd son t devant une consonne : huit questions → /ɥi/.
    // Le lookbehind exclut les composés (`dix-huit`, `vingt-huit`).
    normalized = HUIT_BEFORE_CONSONANT.replace(normalized) { match ->
        matchCase(match.value, "hui")
    }

    // `nid` / `nids` : le d final est muet en français courant. On conserve le
    // mot composé `nid-de-poule`, où le d se prononce.
    normalized = NID_WORD.replace(normalized) { match ->
        matchCase(match.value, "ni")
    }

    // Lettre « s » isolée (sans s, avec un s, le s de « leurs »). Supertonic
    // lit les caractères ; « esse » force la prononciation du nom de la lettre.
    normalized = STANDALONE_LETTER_S.replace(normalized) { match ->
        if (match.value.first().isUpperCase()) "Esse" else "esse"
    }

    return normalized
}

private const val LETTER = "[\\p{L}\\p{M}]"
private const val VOWEL = "[aeiouàâäéèêëîïôöùûüÿœæh]"
private const val CONSONANT = "[bcdfgjklmnpqrstvwxz]"
private const val PAUSE = "[.!?…,;:»”\"'()\\[\\]\\-–—]"

private val DIX_BEFORE_HUIT_OR_NEUF = Regex(
    "(?iu)(?<!$LETTER)dix(?=-huit(?:ième|ièmes)?\\b|-neuf(?:ième|ièmes)?\\b)",
)
private val DIX_BEFORE_SEPT = Regex(
    "(?iu)(?<!$LETTER)dix(?=-sept(?:ième|ièmes)?\\b)",
)
private val DIX_BEFORE_PAUSE = Regex(
    "(?iu)(?<!$LETTER)dix(?=\\s*(?:$PAUSE|$))",
)
private val DIX_BEFORE_VOWEL = Regex(
    "(?iu)(?<!$LETTER)dix(?=\\s+$VOWEL)",
)
private val DIX_BEFORE_CONSONANT = Regex(
    "(?iu)(?<!$LETTER)dix(?=\\s+$CONSONANT)",
)

private val SIX_BEFORE_PAUSE = Regex(
    "(?iu)(?<!$LETTER)six(?=\\s*(?:$PAUSE|$))",
)
private val SIX_BEFORE_VOWEL = Regex(
    "(?iu)(?<!$LETTER)six(?=\\s+$VOWEL)",
)
private val SIX_BEFORE_CONSONANT = Regex(
    "(?iu)(?<!$LETTER)six(?=\\s+$CONSONANT)",
)

private val HUIT_BEFORE_CONSONANT = Regex(
    "(?iu)(?<![$LETTER-])huit(?=\\s+$CONSONANT)",
)

private val NID_WORD = Regex(
    "(?iu)(?<![\\p{L}\\p{M}])nids?(?![\\p{L}\\p{M}-])",
)

private val STANDALONE_LETTER_S = Regex(
    "(?iu)(?<![\\p{L}\\p{M}'’])s(?![\\p{L}\\p{M}'’])",
)

private fun matchCase(original: String, replacement: String): String = when {
    original.all { !it.isLetter() || it.isUpperCase() } -> replacement.uppercase()
    original.first().isUpperCase() -> replacement.replaceFirstChar { it.uppercaseChar() }
    else -> replacement
}

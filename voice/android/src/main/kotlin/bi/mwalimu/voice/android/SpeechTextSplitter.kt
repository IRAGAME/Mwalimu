package bi.mwalimu.voice.android

import java.util.Locale

/**
 * Découpe un texte en phrases pour permettre une lecture progressive.
 *
 * Le premier segment est synthétisé avant la lecture ; les suivants sont
 * préparés pendant que le segment courant est joué. On évite de couper après
 * une abréviation courante (`M.`, `Mme`, `ex.`, etc.).
 */
internal fun splitForSpeech(text: String): List<String> {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return emptyList()

    val sentences = mutableListOf<String>()
    var start = 0
    for (match in SENTENCE_BOUNDARY.findAll(trimmed)) {
        val punctuation = match.groupValues[1]
        val end = match.range.first + punctuation.length
        val candidate = trimmed.substring(start, end).trim()
        if (candidate.isEmpty()) continue
        val lastWord = candidate
            .substringAfterLast(' ')
            .lowercase(Locale.ROOT)
            .trim('.', '!', '?', '…')
        if (lastWord in ABBREVIATIONS) continue
        sentences += candidate
        start = match.range.last + 1
    }

    val tail = trimmed.substring(start).trim()
    if (tail.isNotEmpty()) sentences += tail
    val result = if (sentences.isEmpty()) listOf(trimmed) else sentences
    return result.flatMap(::splitLongSentence)
}

/**
 * Les phrases très longues (listes, énumérations) sont découpées aux
 * ponctuations faibles. Supertonic reste plus stable sur des blocs courts et
 * l'élève entend une pause naturelle entre les éléments d'une liste.
 */
private fun splitLongSentence(sentence: String): List<String> {
    if (sentence.length <= MAX_SENTENCE_CHARS) return listOf(sentence)

    val parts = mutableListOf<String>()
    var start = 0
    for (match in CLAUSE_BOUNDARY.findAll(sentence)) {
        val part = sentence.substring(start, match.range.last + 1).trim()
        if (part.isNotEmpty()) parts += part
        start = match.range.last + 1
    }
    val tail = sentence.substring(start).trim()
    if (tail.isNotEmpty()) parts += tail
    if (parts.size <= 1) return splitAtWordBoundary(sentence, MAX_SENTENCE_CHARS)

    val chunks = mutableListOf<String>()
    val current = StringBuilder()
    for (part in parts) {
        if (current.isNotEmpty() && current.length + 1 + part.length > MAX_SENTENCE_CHARS) {
            chunks += current.toString()
            current.clear()
        }
        if (current.isNotEmpty()) current.append(' ')
        current.append(part)
    }
    if (current.isNotEmpty()) chunks += current.toString()
    return chunks.flatMap { chunk ->
        if (chunk.length <= MAX_SENTENCE_CHARS) listOf(chunk)
        else splitAtWordBoundary(chunk, MAX_SENTENCE_CHARS)
    }
}

private fun splitAtWordBoundary(text: String, maxChars: Int): List<String> {
    val chunks = mutableListOf<String>()
    val current = StringBuilder()
    for (word in text.split(' ')) {
        if (current.isNotEmpty() && current.length + 1 + word.length > maxChars) {
            chunks += current.toString()
            current.clear()
        }
        if (current.isNotEmpty()) current.append(' ')
        current.append(word)
    }
    if (current.isNotEmpty()) chunks += current.toString()
    return chunks
}

/**
 * Un morceau de texte à synthétiser, rattaché au segment d'origine.
 *
 * L'index du segment permet à l'interface de mettre à jour le sous-titre une
 * seule fois, même si une partie est lue en plusieurs phrases.
 */
internal data class SpeechChunk(
    val text: String,
    val segmentIndex: Int,
)

/**
 * Découpe chaque segment en phrases sans perdre l'association avec le segment
 * d'origine. Les phrases sont lues par petits blocs, ce qui limite les
 * répétitions et les mots avalés du modèle sur les longues explications.
 */
internal fun buildSpeechChunks(
    texts: List<String>,
    startIndex: Int = 0,
): List<SpeechChunk>? {
    if (texts.isEmpty() || startIndex !in texts.indices) return null
    val chunks = mutableListOf<SpeechChunk>()
    for (index in startIndex until texts.size) {
        val text = texts[index].trim()
        if (text.isEmpty()) return null
        splitForSpeech(text).forEach { sentence ->
            chunks += SpeechChunk(text = sentence, segmentIndex = index)
        }
    }
    return chunks.ifEmpty { null }
}

private const val MAX_SENTENCE_CHARS = 180

private val SENTENCE_BOUNDARY = Regex("([.!?…]+)(\\s+)")
private val CLAUSE_BOUNDARY = Regex("[,;:]\\s+")

private val ABBREVIATIONS = setOf(
    "m",
    "mm",
    "mme",
    "mlle",
    "dr",
    "pr",
    "ex",
    "etc",
    "cf",
    "p",
    "pp",
    "no",
)

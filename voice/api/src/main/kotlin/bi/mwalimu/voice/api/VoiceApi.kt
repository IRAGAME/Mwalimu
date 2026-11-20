package bi.mwalimu.voice.api

/**
 * Audio mono, normalisé dans l'intervalle [-1, 1].
 *
 * Le moteur vocal de MWALIMU travaille en mémoire : aucun fichier ni service
 * réseau n'est nécessaire pour la reconnaissance ou la synthèse.
 */
data class SpeechAudio(
    val samples: FloatArray,
    val sampleRate: Int,
) {
    init {
        require(sampleRate > 0) { "sampleRate must be positive" }
        require(samples.isNotEmpty()) { "samples must not be empty" }
    }

    val durationSeconds: Double
        get() = samples.size.toDouble() / sampleRate.toDouble()
}

data class SpeechTranscript(
    val text: String,
    val language: String? = null,
    /**
     * Confiance acoustique moyenne par token, dans [0, 1].
     *
     * `null` signifie que le moteur ne fournit pas cette information. Cette
     * valeur sert uniquement à signaler une transcription incertaine ; elle ne
     * mesure pas la prononciation de l'élève.
     */
    val confidence: Float? = null,
) {
    val isBlank: Boolean get() = text.isBlank()
}

/**
 * Reconnaissance vocale embarquée (STT).
 */
interface SpeechRecognizerEngine {
    suspend fun transcribe(audio: SpeechAudio): SpeechTranscript

    fun close()
}

/**
 * Synthèse vocale embarquée (TTS).
 */
interface SpeechSynthesizer {
    suspend fun synthesize(text: String): SpeechAudio

    fun close()
}

class VoiceEngineException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

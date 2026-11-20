package bi.mwalimu.voice.android

import bi.mwalimu.voice.api.SpeechAudio
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Résultat du nettoyage d'une capture micro avant reconnaissance.
 *
 * [audio] est le signal réellement envoyé au modèle : silences de début et de
 * fin retirés, volume ramené dans une plage exploitable, sans écrasement.
 */
internal data class ConditionedSpeech(
    val audio: SpeechAudio,
    val trimmedMillis: Int,
    val peak: Float,
)

/**
 * Prépare une capture audio pour le reconnaisseur.
 *
 * Le modèle ASR est entraîné sur des phrases relativement propres. Une capture
 * contenant plusieurs secondes de silence, un niveau très faible ou un signal
 * saturé dégrade fortement le décodage. Ce traitement reste volontairement
 * déterministe et sans dépendance Android pour être testable sur JVM.
 */
internal object AudioConditioning {
    private const val FRAME_MILLIS = 20
    private const val EDGE_PADDING_MILLIS = 120
    private const val MIN_SPEECH_MILLIS = 200
    private const val MIN_PEAK = 0.008f
    private const val TARGET_PEAK = 0.85f
    private const val MAX_GAIN = 8f
    private const val FADE_MILLIS = 10

    /** Retourne `null` quand la capture ne contient pas de parole exploitable. */
    fun condition(audio: SpeechAudio): ConditionedSpeech? {
        val samples = audio.samples
        val sampleRate = audio.sampleRate
        if (samples.isEmpty() || sampleRate <= 0) return null

        val peak = samples.maxOf { abs(it) }
        if (peak < MIN_PEAK) return null

        val frameSize = max(1, sampleRate * FRAME_MILLIS / 1_000)
        val frameCount = (samples.size + frameSize - 1) / frameSize
        val frameEnergies = FloatArray(frameCount)
        for (frame in 0 until frameCount) {
            val start = frame * frameSize
            val end = min(samples.size, start + frameSize)
            var sum = 0.0
            for (index in start until end) {
                val value = samples[index].toDouble()
                sum += value * value
            }
            frameEnergies[frame] = kotlin.math.sqrt(sum / (end - start)).toFloat()
        }

        // Le seuil est relatif au pic : il s'adapte à un micro faible sans
        // confondre le bruit de fond avec de la parole. On garde un plancher
        // absolu pour éviter de "détecter" du silence numérique.
        val threshold = max(0.0025f, peak * 0.02f)
        val firstVoiced = frameEnergies.indexOfFirst { it >= threshold }
        val lastVoiced = frameEnergies.indexOfLast { it >= threshold }
        if (firstVoiced < 0 || lastVoiced < firstVoiced) return null

        val voicedMillis = (lastVoiced - firstVoiced + 1) * FRAME_MILLIS
        if (voicedMillis < MIN_SPEECH_MILLIS) return null

        val padding = sampleRate * EDGE_PADDING_MILLIS / 1_000
        val start = max(0, firstVoiced * frameSize - padding)
        val end = min(samples.size, (lastVoiced + 1) * frameSize + padding)

        val trimmed = samples.copyOfRange(start, end)
        val trimmedPeak = trimmed.maxOf { abs(it) }
        if (trimmedPeak < MIN_PEAK) return null

        val gain = when {
            trimmedPeak > 0.98f -> 0.89f / trimmedPeak
            trimmedPeak < TARGET_PEAK -> min(MAX_GAIN, TARGET_PEAK / trimmedPeak)
            else -> 1f
        }
        if (gain != 1f) {
            for (index in trimmed.indices) {
                trimmed[index] = (trimmed[index] * gain).coerceIn(-0.98f, 0.98f)
            }
        }

        applyFade(trimmed, sampleRate)
        return ConditionedSpeech(
            audio = SpeechAudio(samples = trimmed, sampleRate = sampleRate),
            trimmedMillis = (samples.size - trimmed.size) * 1_000 / sampleRate,
            peak = trimmed.maxOf { abs(it) },
        )
    }

    private fun applyFade(samples: FloatArray, sampleRate: Int) {
        val fadeSamples = min(samples.size / 2, sampleRate * FADE_MILLIS / 1_000)
        if (fadeSamples <= 0) return
        for (index in 0 until fadeSamples) {
            val factor = index.toFloat() / fadeSamples
            samples[index] *= factor
            samples[samples.lastIndex - index] *= factor
        }
    }
}

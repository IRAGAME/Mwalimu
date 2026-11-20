package bi.mwalimu.voice.android

import bi.mwalimu.voice.api.SpeechAudio
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Retire le silence ajouté en début et en fin par le vocodeur.
 *
 * Supertonic produit environ 0,6 s de silence de chaque côté. Sans ce
 * nettoyage, une lecture découpée en phrases accumule plus d'une seconde de
 * silence entre deux phrases. On garde une petite marge pour ne pas couper une
 * consonne douce et un fondu court pour éviter un clic au démarrage.
 */
internal fun trimSpeechEdges(
    audio: SpeechAudio,
    leadingPaddingMillis: Int = 30,
    trailingPaddingMillis: Int = 150,
): SpeechAudio {
    val samples = audio.samples
    val sampleRate = audio.sampleRate
    if (samples.isEmpty()) return audio

    val peak = samples.maxOf { abs(it) }
    if (peak <= 0f) return audio

    val frameSize = max(1, sampleRate * 10 / 1_000)
    val frameCount = (samples.size + frameSize - 1) / frameSize
    val threshold = max(0.0015f, peak * 0.02f)
    var firstVoiced = -1
    var lastVoiced = -1
    for (frame in 0 until frameCount) {
        val start = frame * frameSize
        val end = min(samples.size, start + frameSize)
        var sum = 0.0
        for (index in start until end) {
            val value = samples[index].toDouble()
            sum += value * value
        }
        val rms = kotlin.math.sqrt(sum / (end - start)).toFloat()
        if (rms >= threshold) {
            if (firstVoiced < 0) firstVoiced = frame
            lastVoiced = frame
        }
    }
    if (firstVoiced < 0 || lastVoiced < firstVoiced) return audio

    val leadingPadding = sampleRate * leadingPaddingMillis / 1_000
    val trailingPadding = sampleRate * trailingPaddingMillis / 1_000
    val start = max(0, firstVoiced * frameSize - leadingPadding)
    val end = min(samples.size, (lastVoiced + 1) * frameSize + trailingPadding)
    if (end - start < sampleRate / 20) return audio

    val trimmed = samples.copyOfRange(start, end)
    applyEdgeFade(trimmed, sampleRate)
    return SpeechAudio(samples = trimmed, sampleRate = sampleRate)
}

private fun applyEdgeFade(samples: FloatArray, sampleRate: Int) {
    val fadeSamples = min(samples.size / 2, sampleRate * 5 / 1_000)
    if (fadeSamples <= 0) return
    for (index in 0 until fadeSamples) {
        val factor = index.toFloat() / fadeSamples
        samples[index] *= factor
        samples[samples.lastIndex - index] *= factor
    }
}

package bi.mwalimu.voice.android

import kotlin.math.max
import kotlin.math.sqrt

/**
 * Détection légère de fin de parole, sans dépendance Android.
 *
 * Le détecteur est volontairement conservateur : il ne déclenche une fin que
 * lorsqu'il a observé assez de parole puis un silence continu. S'il n'est pas
 * sûr, il ne coupe pas : l'élève peut toujours arrêter manuellement.
 *
 * Le niveau de bruit est estimé uniquement sur les trames non voisées avant le
 * début de la parole. Cela évite qu'une phrase forte fasse monter le seuil et
 * se coupe elle-même.
 */
internal class SpeechEndpointDetector(
    private val sampleRate: Int = 16_000,
    private val frameMillis: Int = 20,
    private val minSpeechMillis: Int = 300,
    private val silenceMillis: Int = 1_500,
    private val maxInitialSilenceMillis: Int = 12_000,
    private val maxUtteranceMillis: Int = 30_000,
    private val minSpeechRms: Float = 0.012f,
    private val noiseMultiplier: Float = 3.0f,
) {
    init {
        require(sampleRate > 0) { "sampleRate must be positive" }
        require(frameMillis > 0) { "frameMillis must be positive" }
        require(minSpeechMillis > 0) { "minSpeechMillis must be positive" }
        require(silenceMillis > 0) { "silenceMillis must be positive" }
        require(maxInitialSilenceMillis > 0) { "maxInitialSilenceMillis must be positive" }
        require(maxUtteranceMillis > 0) { "maxUtteranceMillis must be positive" }
        require(minSpeechRms > 0f) { "minSpeechRms must be positive" }
    }

    private val frameSize = (sampleRate * frameMillis / 1_000).coerceAtLeast(1)
    private val frame = ShortArray(frameSize)
    private var frameFill = 0

    private var noiseFloor = 0.004f
    private var elapsedFrames = 0
    private var speechFrames = 0
    private var silenceFrames = 0
    private var speechStarted = false
    private var endpoint = false

    val isEndpoint: Boolean get() = endpoint
    val hasSpeech: Boolean get() = speechStarted

    /**
     * Ajoute des échantillons PCM 16 bits. Retourne `true` exactement une fois,
     * au moment où la fin de parole est détectée.
     */
    fun accept(samples: ShortArray, read: Int = samples.size): Boolean {
        if (endpoint || read <= 0) return false
        var offset = 0
        while (offset < read && !endpoint) {
            val copy = minOf(frameSize - frameFill, read - offset)
            samples.copyInto(frame, frameFill, offset, offset + copy)
            frameFill += copy
            offset += copy
            if (frameFill == frameSize) {
                processFrame()
                frameFill = 0
            }
        }
        return endpoint
    }

    private fun processFrame() {
        if (endpoint) return
        var sum = 0.0
        for (value in frame) {
            val normalized = value / 32_768.0
            sum += normalized * normalized
        }
        val rms = sqrt(sum / frame.size).toFloat()
        val threshold = max(minSpeechRms, noiseFloor * noiseMultiplier)
        val voiced = rms >= threshold

        if (!speechStarted && !voiced) {
            // Moyenne lente : une toux ou un clic isolé ne relève pas le seuil.
            noiseFloor = noiseFloor * 0.9f + rms * 0.1f
        }

        elapsedFrames += 1
        if (!speechStarted) {
            if (voiced) {
                speechFrames += 1
                if (speechFrames * frameMillis >= minSpeechMillis) {
                    speechStarted = true
                    silenceFrames = 0
                }
            } else {
                speechFrames = 0
            }
            if (!speechStarted && elapsedFrames * frameMillis >= maxInitialSilenceMillis) {
                endpoint = true
            }
            return
        }

        if (voiced) {
            silenceFrames = 0
        } else {
            silenceFrames += 1
            if (silenceFrames * frameMillis >= silenceMillis) {
                endpoint = true
                return
            }
        }
        if (elapsedFrames * frameMillis >= maxUtteranceMillis) {
            endpoint = true
        }
    }
}

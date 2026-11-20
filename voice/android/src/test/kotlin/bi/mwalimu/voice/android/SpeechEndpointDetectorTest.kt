package bi.mwalimu.voice.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class SpeechEndpointDetectorTest {
    private val sampleRate = 16_000

    @Test
    fun endsAfterTrailingSilence() {
        val detector = SpeechEndpointDetector(sampleRate = sampleRate)

        assertFalse(feed(detector, speech(millis = 500)))
        assertFalse(feed(detector, silence(millis = 1_000)))
        assertTrue(detector.hasSpeech)
        assertFalse(detector.isEndpoint)

        assertTrue(feed(detector, silence(millis = 700)))
        assertTrue(detector.isEndpoint)
    }

    @Test
    fun doesNotEndDuringShortPause() {
        val detector = SpeechEndpointDetector(sampleRate = sampleRate)

        feed(detector, speech(millis = 500))
        feed(detector, silence(millis = 900))
        feed(detector, speech(millis = 300))
        feed(detector, silence(millis = 1_200))

        assertFalse(detector.isEndpoint)

        assertTrue(feed(detector, silence(millis = 400)))
    }

    @Test
    fun requiresEnoughSpeechBeforeEndpointing() {
        val detector = SpeechEndpointDetector(sampleRate = sampleRate)

        feed(detector, speech(millis = 120))
        feed(detector, silence(millis = 2_000))

        assertFalse(detector.hasSpeech)
        assertFalse(detector.isEndpoint)
    }

    @Test
    fun reportsEndpointOnlyOnce() {
        val detector = SpeechEndpointDetector(sampleRate = sampleRate)

        assertTrue(feed(detector, speech(millis = 500) + silence(millis = 1_600)))
        assertFalse(feed(detector, speech(millis = 500)))
        assertTrue(detector.isEndpoint)
    }

    @Test
    fun endsAtMaximumUtterance() {
        val detector = SpeechEndpointDetector(sampleRate = sampleRate)

        assertTrue(feed(detector, speech(millis = 31_000)))
        assertTrue(detector.isEndpoint)
    }

    @Test
    fun timesOutWhenNoSpeechIsDetected() {
        val detector = SpeechEndpointDetector(sampleRate = sampleRate)

        assertFalse(feed(detector, silence(millis = 11_900)))
        assertFalse(detector.hasSpeech)
        assertTrue(feed(detector, silence(millis = 200)))
        assertTrue(detector.isEndpoint)
    }

    @Test
    fun handlesArbitraryChunkBoundaries() {
        val detector = SpeechEndpointDetector(sampleRate = sampleRate)

        val samples = speech(millis = 500) + silence(millis = 1_600)
        var offset = 0
        var endpoint = false
        while (offset < samples.size && !endpoint) {
            val size = minOf(137, samples.size - offset)
            endpoint = detector.accept(samples.copyOfRange(offset, offset + size))
            offset += size
        }

        assertTrue(endpoint)
        assertTrue(detector.isEndpoint)
    }

    private fun feed(detector: SpeechEndpointDetector, samples: ShortArray): Boolean {
        var endpoint = false
        var offset = 0
        while (offset < samples.size && !endpoint) {
            val size = minOf(1_024, samples.size - offset)
            endpoint = detector.accept(samples.copyOfRange(offset, offset + size))
            offset += size
        }
        return endpoint
    }

    private fun speech(millis: Int, amplitude: Float = 0.1f): ShortArray {
        val count = sampleRate * millis / 1_000
        return ShortArray(count) { index ->
            val value = sin(2.0 * PI * 440.0 * index / sampleRate) * amplitude * 32_767.0
            value.toInt().toShort()
        }
    }

    private fun silence(millis: Int): ShortArray = ShortArray(sampleRate * millis / 1_000)
}

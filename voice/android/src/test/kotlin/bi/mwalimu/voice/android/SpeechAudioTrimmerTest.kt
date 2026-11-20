package bi.mwalimu.voice.android

import bi.mwalimu.voice.api.SpeechAudio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class SpeechAudioTrimmerTest {
    @Test
    fun removesLongSilenceAtBothEnds() {
        val sampleRate = 1_000
        val silence = FloatArray(100)
        val tone = FloatArray(200) { index ->
            (0.4 * sin(2.0 * PI * 200.0 * index / sampleRate)).toFloat()
        }
        val audio = SpeechAudio(
            samples = silence + tone + FloatArray(300),
            sampleRate = sampleRate,
        )

        val trimmed = trimSpeechEdges(audio)

        assertTrue("Le silence de début n'a pas été retiré.", trimmed.samples.size < audio.samples.size)
        assertTrue("L'audio utile a été coupé.", trimmed.samples.size >= 300)
        assertTrue("Le silence de fin n'a pas été retiré.", trimmed.durationSeconds < 0.55)
        assertTrue("Le début doit être presque silencieux.", kotlin.math.abs(trimmed.samples.first()) < 0.01f)
    }

    @Test
    fun leavesAnAudioWithoutSpeechUnchanged() {
        val audio = SpeechAudio(samples = FloatArray(500), sampleRate = 1_000)
        assertEquals(audio.samples.size, trimSpeechEdges(audio).samples.size)
    }
}

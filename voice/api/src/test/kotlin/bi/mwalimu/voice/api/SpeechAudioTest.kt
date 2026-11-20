package bi.mwalimu.voice.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechAudioTest {
    @Test
    fun `duration is computed from sample count`() {
        val audio = SpeechAudio(samples = FloatArray(16_000), sampleRate = 16_000)

        assertEquals(1.0, audio.durationSeconds, 0.0001)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty audio is rejected`() {
        SpeechAudio(samples = FloatArray(0), sampleRate = 16_000)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid sample rate is rejected`() {
        SpeechAudio(samples = floatArrayOf(0.0f), sampleRate = 0)
    }

    @Test
    fun `blank transcript is detected`() {
        assertTrue(SpeechTranscript("  ").isBlank)
        assertFalse(SpeechTranscript("Bonjour").isBlank)
    }

    @Test
    fun `confidence is optional to keep engines without scores compatible`() {
        assertEquals(null, SpeechTranscript("Bonjour").confidence)
        assertEquals(0.8f, SpeechTranscript("Bonjour", confidence = 0.8f).confidence)
    }
}

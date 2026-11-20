package bi.mwalimu.voice.android

import bi.mwalimu.voice.api.SpeechAudio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AudioConditioningTest {
    private val sampleRate = 16_000

    @Test
    fun `silence is rejected before recognition`() {
        val silence = SpeechAudio(FloatArray(sampleRate), sampleRate)

        assertNull(AudioConditioning.condition(silence))
    }

    @Test
    fun `a short click is not mistaken for speech`() {
        val click = SpeechAudio(
            samples = silence(200) + tone(40, amplitude = 0.8f) + silence(200),
            sampleRate = sampleRate,
        )

        assertNull(AudioConditioning.condition(click))
    }

    @Test
    fun `leading and trailing silence are trimmed`() {
        val audio = SpeechAudio(
            samples = silence(400) + tone(600, amplitude = 0.5f) + silence(400),
            sampleRate = sampleRate,
        )

        val conditioned = AudioConditioning.condition(audio)

        assertNotNull(conditioned)
        assertTrue(conditioned!!.trimmedMillis > 500)
        assertTrue(conditioned.audio.durationSeconds in 0.55..0.95)
        assertTrue(conditioned.peak > 0.5f)
        assertEquals(0f, conditioned.audio.samples.first(), 0.0001f)
    }

    @Test
    fun `quiet speech is boosted without unbounded amplification`() {
        val conditioned = AudioConditioning.condition(
            SpeechAudio(tone(500, amplitude = 0.05f), sampleRate),
        )!!

        assertTrue(conditioned.peak > 0.04f)
        assertTrue(conditioned.audio.samples.maxOf { kotlin.math.abs(it) } <= 0.98f)
    }

    @Test
    fun `loud speech is attenuated to avoid clipping`() {
        val conditioned = AudioConditioning.condition(
            SpeechAudio(tone(500, amplitude = 1.5f), sampleRate),
        )!!

        assertTrue(conditioned.audio.samples.maxOf { kotlin.math.abs(it) } <= 0.98f)
    }

    private fun silence(millis: Int): FloatArray =
        FloatArray(sampleRate * millis / 1_000)

    private fun tone(millis: Int, amplitude: Float): FloatArray {
        val count = sampleRate * millis / 1_000
        return FloatArray(count) { index ->
            (amplitude * sin(2.0 * PI * 220.0 * index / sampleRate)).toFloat()
        }
    }
}

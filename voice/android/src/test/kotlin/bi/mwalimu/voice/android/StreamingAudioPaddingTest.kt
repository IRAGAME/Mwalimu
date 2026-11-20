package bi.mwalimu.voice.android

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class StreamingAudioPaddingTest {
    @Test
    fun addsSilenceOnBothSides() {
        val input = FloatArray(100) { 0.5f }
        val padded = padForStreamingRecognition(
            input,
            sampleRate = 1_000,
            leadingMillis = 50,
            trailingMillis = 100,
        )
        assertEquals(250, padded.size)
        assertArrayEquals(input, padded.copyOfRange(50, 150), 0f)
        assertArrayEquals(FloatArray(50), padded.copyOfRange(0, 50), 0f)
        assertArrayEquals(FloatArray(100), padded.copyOfRange(150, 250), 0f)
    }

    @Test
    fun leavesEmptyAudioUntouched() {
        val input = FloatArray(0)
        assertSame(input, padForStreamingRecognition(input, 16_000))
    }
}

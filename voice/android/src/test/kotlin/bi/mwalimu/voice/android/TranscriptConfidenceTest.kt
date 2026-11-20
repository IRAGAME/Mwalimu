package bi.mwalimu.voice.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.exp

class TranscriptConfidenceTest {
    @Test
    fun `negative log probabilities are averaged geometrically`() {
        val confidence = confidenceFromTokenLogProbs(floatArrayOf(-0.1f, -0.2f))

        assertEquals(exp(-0.15).toFloat(), confidence!!, 0.0001f)
    }

    @Test
    fun `already normalised probabilities are accepted`() {
        val confidence = confidenceFromTokenLogProbs(floatArrayOf(0.9f, 0.7f))

        assertEquals(exp((kotlin.math.ln(0.9) + kotlin.math.ln(0.7)) / 2).toFloat(), confidence!!, 0.0001f)
    }

    @Test
    fun `empty or missing probabilities produce no confidence`() {
        assertNull(confidenceFromTokenLogProbs(null))
        assertNull(confidenceFromTokenLogProbs(floatArrayOf()))
        assertNull(confidenceFromTokenLogProbs(floatArrayOf(Float.NaN, Float.POSITIVE_INFINITY)))
    }
}

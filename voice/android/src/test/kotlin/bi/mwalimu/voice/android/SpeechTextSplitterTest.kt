package bi.mwalimu.voice.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechTextSplitterTest {
    @Test
    fun returnsNoSegmentForBlankText() {
        assertTrue(splitForSpeech("   ").isEmpty())
    }

    @Test
    fun keepsASingleSentence() {
        assertEquals(
            listOf("Bonjour, aujourd'hui nous allons apprendre les fractions."),
            splitForSpeech("Bonjour, aujourd'hui nous allons apprendre les fractions."),
        )
    }

    @Test
    fun splitsSeveralFrenchSentences() {
        assertEquals(
            listOf(
                "La phrase déclarative donne une information.",
                "La phrase interrogative pose une question !",
                "La phrase exclamative exprime un sentiment.",
            ),
            splitForSpeech(
                "La phrase déclarative donne une information. " +
                    "La phrase interrogative pose une question ! " +
                    "La phrase exclamative exprime un sentiment.",
            ),
        )
    }

    @Test
    fun doesNotSplitAfterAnAbbreviation() {
        assertEquals(
            listOf(
                "M. Dupont explique la leçon.",
                "Écoute bien.",
            ),
            splitForSpeech("M. Dupont explique la leçon. Écoute bien."),
        )
    }
}

package bi.mwalimu.voice.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechTextChunksTest {
    @Test
    fun keepsSegmentIndicesWhenASegmentHasSeveralSentences() {
        assertEquals(
            listOf(
                SpeechChunk("Une phrase.", 0),
                SpeechChunk("Deux phrases.", 0),
                SpeechChunk("Trois.", 1),
            ),
            buildSpeechChunks(
                listOf("Une phrase. Deux phrases.", "Trois."),
            ),
        )
    }

    @Test
    fun startsAtTheRequestedSegment() {
        assertEquals(
            listOf(SpeechChunk("Trois.", 1)),
            buildSpeechChunks(
                listOf("Une phrase. Deux phrases.", "Trois."),
                startIndex = 1,
            ),
        )
    }

    @Test
    fun rejectsInvalidInput() {
        assertNull(buildSpeechChunks(emptyList()))
        assertNull(buildSpeechChunks(listOf("Une phrase."), startIndex = 1))
        assertNull(buildSpeechChunks(listOf("Une phrase.", "   ")))
    }

    @Test
    fun splitsLongListSentencesAtClauseBoundaries() {
        val sentence =
            "Il développe la créativité, la remise en question, la vision, " +
                "la détermination, l'organisation, la patience, la confiance en soi, " +
                "la compréhension, la responsabilité et le leadership."
        val chunks = splitForSpeech(sentence)

        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 180 })
        assertEquals(sentence, chunks.joinToString(" "))
    }

    @Test
    fun splitsVeryLongUnpunctuatedSentencesAtWordBoundaries() {
        val sentence = List(90) { "qualité" }.joinToString(" ")
        val chunks = splitForSpeech(sentence)

        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 180 })
        assertEquals(sentence, chunks.joinToString(" "))
    }

    @Test
    fun keepsShortSentencesIntact() {
        assertEquals(
            listOf("Une phrase courte."),
            splitForSpeech("Une phrase courte."),
        )
    }
}

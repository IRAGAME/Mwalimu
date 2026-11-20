package bi.mwalimu.orchestrator.core.validation

import bi.mwalimu.orchestrator.core.failureOrFail
import bi.mwalimu.orchestrator.core.valueOrFail
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.model.DraftConfidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorDraftParserTest {

    private val parser = JsonTutorDraftParser()

    @Test
    fun `parses a complete tutor draft`() {
        val raw = """
            {
              "answer": "Une explication simple.",
              "steps": ["Première étape", "Deuxième étape"],
              "citations": [
                {
                  "resourceId": "resource-demo",
                  "passageId": "passage-demo",
                  "quote": "Extrait neutre utilisé par les tests."
                }
              ],
              "followUpQuestion": "As-tu compris ?",
              "confidence": "HIGH"
            }
        """.trimIndent()

        val draft = parser.parse(raw).valueOrFail()

        assertEquals("Une explication simple.", draft.answer)
        assertEquals(2, draft.steps.size)
        assertEquals("resource-demo", draft.citations.single().resourceId)
        assertEquals("passage-demo", draft.citations.single().passageId)
        assertEquals("As-tu compris ?", draft.followUpQuestion)
        assertEquals(DraftConfidence.HIGH, draft.confidence)
    }

    @Test
    fun `parses a fenced json response`() {
        val raw = """
            ```json
            {"answer": "Réponse.", "steps": [], "confidence": "medium"}
            ```
        """.trimIndent()

        val draft = parser.parse(raw).valueOrFail()

        assertEquals("Réponse.", draft.answer)
        assertEquals(DraftConfidence.MEDIUM, draft.confidence)
        assertTrue(draft.citations.isEmpty())
    }

    @Test
    fun `extracts json from surrounding text`() {
        val raw = "Voici le brouillon : {\"answer\": \"Réponse.\"} Fin."

        val draft = parser.parse(raw).valueOrFail()

        assertEquals("Réponse.", draft.answer)
        assertNull(draft.followUpQuestion)
    }

    @Test
    fun `defaults missing collections`() {
        val draft = parser.parse("""{"answer":"Réponse."}""").valueOrFail()

        assertTrue(draft.steps.isEmpty())
        assertTrue(draft.citations.isEmpty())
        assertEquals(DraftConfidence.MEDIUM, draft.confidence)
    }

    @Test
    fun `rejects a draft without answer`() {
        val error = parser.parse("""{"steps":["Étape"]}""").failureOrFail()

        assertEquals(OrchestratorErrorCode.RESPONSE_INVALID, error.code)
    }

    @Test
    fun `rejects malformed json`() {
        val error = parser.parse("""{"answer":""").failureOrFail()

        assertEquals(OrchestratorErrorCode.RESPONSE_INVALID, error.code)
        assertTrue(error.recoverable)
    }

    @Test
    fun `rejects empty content`() {
        val error = parser.parse("   ").failureOrFail()

        assertEquals(OrchestratorErrorCode.RESPONSE_INVALID, error.code)
    }
}

package bi.mwalimu.ai.engine

import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.PromptBundle
import bi.mwalimu.orchestrator.model.PromptMessage
import bi.mwalimu.orchestrator.model.PromptRole
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.model.TutorDraftContract
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeterministicSourceAiEngineTest {

    private val engine = DeterministicSourceAiEngine()

    @Test
    fun `source engine advertises the tutor draft contract`() = runTest {
        val capabilities = success(engine.capabilities())

        assertTrue(capabilities.supportsJsonMode)
        assertTrue(TutorDraftContract.SCHEMA_ID in capabilities.supportedResponseSchemas)
    }

    @Test
    fun `source engine copies the first evidence and its citation`() = runTest {
        val result = success(
            engine.generate(
                GenerationRequest(
                    requestId = RequestId("request-1"),
                    prompt = promptWithEvidence(),
                    locale = LanguageCode.FRENCH,
                ),
            ),
        )
        val payload = Json.parseToJsonElement(result.rawText).jsonObject

        assertTrue(payload["answer"]!!.jsonPrimitive.content.contains("Extrait source"))
        assertEquals(
            "RES-DEMO",
            payload["citations"]!!.jsonArray.first().jsonObject["resourceId"]!!.jsonPrimitive.content,
        )
        assertEquals(
            "PASS-DEMO",
            payload["citations"]!!.jsonArray.first().jsonObject["passageId"]!!.jsonPrimitive.content,
        )
    }

    @Test
    fun `source engine refuses to invent when no evidence is present`() = runTest {
        val result = success(
            engine.generate(
                GenerationRequest(
                    requestId = RequestId("request-2"),
                    prompt = PromptBundle(
                        system = "Réponds en 3 phrases maximum et 40 mots maximum.",
                        messages = listOf(
                            PromptMessage(PromptRole.USER, "Explique les fractions."),
                            PromptMessage(PromptRole.SYSTEM, "PREUVES\nAucune preuve validée."),
                        ),
                        templateId = "test",
                        templateVersion = "1",
                    ),
                    locale = LanguageCode.FRENCH,
                ),
            ),
        )
        val payload = Json.parseToJsonElement(result.rawText).jsonObject

        assertTrue(payload["answer"]!!.jsonPrimitive.content.contains("source vérifiée"))
        assertTrue(payload["citations"]!!.jsonArray.isEmpty())
    }

    private fun promptWithEvidence() = PromptBundle(
        system = "Réponds en 4 phrases maximum et 90 mots maximum. " +
            "Termine par une question courte pour vérifier la compréhension.",
        messages = listOf(
            PromptMessage(PromptRole.USER, "Explique les fractions."),
            PromptMessage(
                PromptRole.SYSTEM,
                """
                    PREUVES
                    [P1] resource=RES-DEMO passage=PASS-DEMO
                    Titre : Les fractions
                    Statut : VALIDATED
                    Localisation : page 4
                    Extrait : Extrait source qui explique qu'une fraction représente une part d'un tout.

                    Utilise uniquement ces extraits.
                """.trimIndent(),
            ),
        ),
        templateId = "test",
        templateVersion = "1",
    )

    private fun <T> success(result: OrchestratorResult<T>): T = when (result) {
        is OrchestratorResult.Success -> result.value
        is OrchestratorResult.Failure -> throw AssertionError(
            "Expected success, got ${result.error.code}: ${result.error.debugMessage}",
        )
    }
}

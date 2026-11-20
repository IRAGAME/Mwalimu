package bi.mwalimu.orchestrator.core

import bi.mwalimu.orchestrator.core.ai.CoroutineAiGateway
import bi.mwalimu.orchestrator.core.board.DeterministicBlackboardController
import bi.mwalimu.orchestrator.core.context.BudgetedContextManager
import bi.mwalimu.orchestrator.core.input.DeterministicInputProcessor
import bi.mwalimu.orchestrator.core.intent.DeterministicIntentManager
import bi.mwalimu.orchestrator.core.pedagogy.DeterministicPedagogicalController
import bi.mwalimu.orchestrator.core.pedagogy.PedagogicalRequest
import bi.mwalimu.orchestrator.core.prompt.VersionedPromptBuilder
import bi.mwalimu.orchestrator.core.retrieval.EducationCoreRetrievalManager
import bi.mwalimu.orchestrator.core.validation.DeterministicResponseValidator
import bi.mwalimu.orchestrator.core.validation.JsonTutorDraftParser
import bi.mwalimu.orchestrator.model.BoardAction
import bi.mwalimu.orchestrator.model.FinishReason
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.model.GenerationResponse
import bi.mwalimu.orchestrator.model.IntentType
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.testing.FakeAiEnginePort
import bi.mwalimu.orchestrator.testing.FakeEducationCorePort
import bi.mwalimu.orchestrator.testing.FixedClock
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import bi.mwalimu.orchestrator.testing.SequentialIdGenerator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PedagogicalTurnPipelineTest {

    @Test
    fun `validates a generated answer and builds board actions`() = runTest {
        val inputProcessor = DeterministicInputProcessor()
        val intentManager = DeterministicIntentManager()
        val contextManager = BudgetedContextManager()
        val core = FakeEducationCorePort()
        val retrievalManager = EducationCoreRetrievalManager(core)
        val controller = DeterministicPedagogicalController()
        val promptBuilder = VersionedPromptBuilder()
        val aiEngine = FakeAiEnginePort(
            response = GenerationResponse(
                requestId = NeutralFixtures.requestId,
                rawText = """
                    {
                      "answer": "La démonstration est une notion importante. Par exemple, elle aide à expliquer une idée.",
                      "steps": ["Observer l'exemple", "Expliquer la règle"],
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
                """.trimIndent(),
                finishReason = FinishReason.STOP,
                modelId = "fake-local-model",
            ),
        )
        val gateway = CoroutineAiGateway(aiEngine, timeoutMillis = 1_000, maxAttempts = 1)
        val parser = JsonTutorDraftParser()
        val validator = DeterministicResponseValidator()
        val board = DeterministicBlackboardController(
            idGenerator = SequentialIdGenerator(),
            clock = FixedClock(),
        )

        val normalized = inputProcessor.process(
            NeutralFixtures.studentInput.copy(content = "Explique-moi cette notion."),
        ).valueOrFail()
        val intent = intentManager.detect(normalized, NeutralFixtures.session).valueOrFail()
        val context = contextManager.build(
            input = normalized,
            intent = intent,
            profile = NeutralFixtures.learnerProfile,
            session = NeutralFixtures.session,
            lesson = NeutralFixtures.lesson,
        ).valueOrFail()
        val evidence = retrievalManager.retrieve(context).valueOrFail()
        val decision = controller.decide(PedagogicalRequest(context)).valueOrFail()
        val prompt = promptBuilder.build(context, evidence, decision).valueOrFail()
        val generation = gateway.generate(
            GenerationRequest(
                requestId = RequestId("request-pedagogical-pipeline"),
                prompt = prompt,
                locale = normalized.language,
            ),
        ).valueOrFail()
        val draft = parser.parse(generation.rawText).valueOrFail()
        val validation = validator.validate(
            draft = draft,
            evidence = evidence,
            decision = decision,
            language = normalized.language,
        )
        val batch = board.build(
            session = NeutralFixtures.session,
            lesson = NeutralFixtures.lesson,
            decision = decision,
            response = validation.validatedResponse!!,
        ).valueOrFail()

        assertEquals("Explique-moi cette notion.", normalized.normalizedContent)
        assertEquals(IntentType.EXPLAIN_CONCEPT, intent.intent)
        assertEquals(1, evidence.passages.size)
        assertTrue(validation.report.passed)
        assertEquals(1, validation.validatedResponse?.citations?.size)
        assertTrue(batch.actions.any { action -> action is BoardAction.ShowStep })
        assertTrue(batch.actions.any { action -> action is BoardAction.WaitForStudent })
        assertEquals(1, aiEngine.generateCalls)
    }
}

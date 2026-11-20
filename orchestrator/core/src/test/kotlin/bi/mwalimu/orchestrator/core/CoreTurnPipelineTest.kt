package bi.mwalimu.orchestrator.core

import bi.mwalimu.orchestrator.core.ai.CoroutineAiGateway
import bi.mwalimu.orchestrator.core.context.BudgetedContextManager
import bi.mwalimu.orchestrator.core.input.DeterministicInputProcessor
import bi.mwalimu.orchestrator.core.intent.DeterministicIntentManager
import bi.mwalimu.orchestrator.core.prompt.VersionedPromptBuilder
import bi.mwalimu.orchestrator.core.retrieval.EducationCoreRetrievalManager
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.model.PedagogicalConstraints
import bi.mwalimu.orchestrator.model.PedagogicalDecision
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.testing.FakeAiEnginePort
import bi.mwalimu.orchestrator.testing.FakeEducationCorePort
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTurnPipelineTest {

    @Test
    fun `simulates a complete core turn with fakes`() = runTest {
        val inputProcessor = DeterministicInputProcessor()
        val intentManager = DeterministicIntentManager()
        val contextManager = BudgetedContextManager()
        val educationCore = FakeEducationCorePort()
        val retrievalManager = EducationCoreRetrievalManager(educationCore)
        val promptBuilder = VersionedPromptBuilder()
        val aiEngine = FakeAiEnginePort()
        val gateway = CoroutineAiGateway(aiEngine, timeoutMillis = 1_000, maxAttempts = 1)

        val input = NeutralFixtures.studentInput.copy(
            content = "Explique-moi cette notion.",
        )
        val normalized = inputProcessor.process(input).valueOrFail()
        val intent = intentManager.detect(normalized, NeutralFixtures.session).valueOrFail()
        val context = contextManager.build(
            input = normalized,
            intent = intent,
            profile = NeutralFixtures.learnerProfile,
            session = NeutralFixtures.session,
            lesson = NeutralFixtures.lesson,
        ).valueOrFail()
        val evidence = retrievalManager.retrieve(context).valueOrFail()
        val prompt = promptBuilder.build(
            context = context,
            evidence = evidence,
            decision = PedagogicalDecision(
                strategy = PedagogicalStrategy.EXPLAIN,
                reasonCode = "pipeline_test",
                constraints = PedagogicalConstraints(requireCitation = true),
            ),
        ).valueOrFail()
        val response = gateway.generate(
            GenerationRequest(
                requestId = RequestId("request-pipeline"),
                prompt = prompt,
                locale = normalized.language,
            ),
        ).valueOrFail()

        assertEquals("Explique-moi cette notion.", normalized.normalizedContent)
        assertEquals(bi.mwalimu.orchestrator.model.IntentType.EXPLAIN_CONCEPT, intent.intent)
        assertEquals(normalized.inputId, context.normalizedInput.inputId)
        assertEquals(1, evidence.passages.size)
        assertTrue(prompt.messages.any { message -> message.content.contains("[P1]") })
        assertEquals(normalized.normalizedContent, prompt.messages.last().content)
        assertTrue(response.rawText.isNotBlank())
        assertEquals(1, aiEngine.generateCalls)
        assertTrue((educationCore.lastSearchRequest?.limit ?: 0) > 0)
    }
}

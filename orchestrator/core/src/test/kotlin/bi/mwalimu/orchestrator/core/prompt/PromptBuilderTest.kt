package bi.mwalimu.orchestrator.core.prompt

import bi.mwalimu.orchestrator.core.CoreTestData
import bi.mwalimu.orchestrator.core.failureOrFail
import bi.mwalimu.orchestrator.core.valueOrFail
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.model.ConversationRole
import bi.mwalimu.orchestrator.model.ConversationTurn
import bi.mwalimu.orchestrator.model.EvidenceBundle
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.PedagogicalConstraints
import bi.mwalimu.orchestrator.model.PedagogicalDecision
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.PromptRole
import bi.mwalimu.orchestrator.model.ResponseFormat
import bi.mwalimu.orchestrator.model.TutorDraftContract
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {

    private val decision = PedagogicalDecision(
        strategy = PedagogicalStrategy.EXPLAIN,
        reasonCode = "test_decision",
        constraints = PedagogicalConstraints(
            maxSentences = 3,
            maxWords = 60,
            includeExample = true,
            requireCitation = true,
            askFollowUp = true,
        ),
    )

    @Test
    fun `builds a versioned prompt with evidence and constraints`() {
        val builder = VersionedPromptBuilder(OrchestratorConfig(promptVersion = "1.2"))

        val prompt = builder.build(
            context = CoreTestData.turnContext(),
            evidence = NeutralFixtures.evidence,
            decision = decision,
        ).valueOrFail()

        assertEquals("tutor-answer", prompt.templateId)
        assertEquals("1.2", prompt.templateVersion)
        assertTrue(prompt.system.contains("MWALIMU"))
        assertTrue(prompt.system.contains("3 phrases"))
        assertTrue(prompt.system.contains("exemple"))
        assertTrue(prompt.system.contains("tous les éléments pertinents"))
        assertTrue(prompt.system.contains(TutorDraftContract.SCHEMA_ID))
        assertTrue(prompt.system.contains("\"answer\""))
        assertTrue(prompt.system.contains("\"citations\""))
        assertTrue(prompt.system.contains("\"confidence\""))
        assertTrue(prompt.messages.any { message -> message.content.contains("[P1]") })
        assertTrue(prompt.messages.any { message -> message.content.contains("Extrait neutre") })
        assertTrue(prompt.messages.last().content.contains("Pourquoi cette notion"))
        assertEquals(PromptRole.USER, prompt.messages.last().role)
        assertTrue(prompt.responseFormat is ResponseFormat.Json)
        assertEquals(
            "tutor-draft-v1",
            (prompt.responseFormat as ResponseFormat.Json).schemaId,
        )
        assertTrue(prompt.estimatedInputTokens > 0)
    }

    @Test
    fun `adds an explicit no-evidence instruction`() {
        val prompt = VersionedPromptBuilder().build(
            context = CoreTestData.turnContext(),
            evidence = EvidenceBundle(query = "question"),
            decision = decision,
        ).valueOrFail()

        assertTrue(prompt.messages.any { message -> message.content.contains("Aucune preuve validée") })
    }

    @Test
    fun `includes recent conversation with mapped roles`() {
        val context = CoreTestData.turnContext(
            recentConversation = listOf(
                ConversationTurn(
                    role = ConversationRole.STUDENT,
                    text = "Question précédente",
                    occurredAt = NeutralFixtures.now,
                ),
                ConversationTurn(
                    role = ConversationRole.TUTOR,
                    text = "Réponse précédente",
                    occurredAt = NeutralFixtures.now,
                ),
            ),
        )

        val prompt = VersionedPromptBuilder().build(
            context = context,
            evidence = NeutralFixtures.evidence,
            decision = decision,
        ).valueOrFail()

        assertTrue(prompt.messages.any { it.role == PromptRole.USER && it.content == "Question précédente" })
        assertTrue(prompt.messages.any { it.role == PromptRole.ASSISTANT && it.content == "Réponse précédente" })
    }

    @Test
    fun `refuses free kirundi generation by default`() {
        val input = CoreTestData.normalizedInput("Kuki iyi ntungamubiri ari ngirakamaro ?")
            .copy(language = LanguageCode.KIRUNDI)
        val context = CoreTestData.turnContext(input = input)

        val error = VersionedPromptBuilder().build(
            context = context,
            evidence = NeutralFixtures.evidence,
            decision = decision,
        ).failureOrFail()

        assertEquals(OrchestratorErrorCode.LANGUAGE_NOT_SUPPORTED, error.code)
    }

    @Test
    fun `fails when the prompt exceeds the input budget`() {
        val builder = VersionedPromptBuilder(OrchestratorConfig(maxInputTokens = 20))

        val error = builder.build(
            context = CoreTestData.turnContext(),
            evidence = NeutralFixtures.evidence,
            decision = decision,
        ).failureOrFail()

        assertEquals(OrchestratorErrorCode.CONTEXT_LIMIT_EXCEEDED, error.code)
    }
}

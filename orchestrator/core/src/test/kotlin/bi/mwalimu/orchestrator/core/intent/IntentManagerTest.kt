package bi.mwalimu.orchestrator.core.intent

import bi.mwalimu.orchestrator.core.valueOrFail
import bi.mwalimu.orchestrator.core.input.DeterministicInputProcessor
import bi.mwalimu.orchestrator.model.InputType
import bi.mwalimu.orchestrator.model.IntentSource
import bi.mwalimu.orchestrator.model.IntentType
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentManagerTest {

    private val inputProcessor = DeterministicInputProcessor()
    private val manager = DeterministicIntentManager()

    @Test
    fun `detects a question without calling a model`() = runTest {
        val result = detect("Pourquoi cette fraction est-elle égale ?")

        assertEquals(IntentType.ASK_QUESTION, result.intent)
        assertEquals(IntentSource.RULE, result.source)
        assertFalse(result.clarificationNeeded)
    }

    @Test
    fun `detects explicit explain intent`() = runTest {
        val result = detect("Explique-moi les fractions")

        assertEquals(IntentType.EXPLAIN_CONCEPT, result.intent)
    }

    @Test
    fun `detects hint and simplify commands`() = runTest {
        assertEquals(IntentType.REQUEST_HINT, detect("Donne-moi un indice").intent)
        assertEquals(IntentType.SIMPLIFY_EXPLANATION, detect("Plus simple").intent)
        assertEquals(IntentType.REPEAT_EXPLANATION, detect("Peux-tu répéter ?").intent)
    }

    @Test
    fun `detects navigation and greeting`() = runTest {
        assertEquals(IntentType.NAVIGATE_LESSON, detect("suivant").intent)
        assertEquals(IntentType.GENERAL_CONVERSATION, detect("Bonjour").intent)
    }

    @Test
    fun `uses exercise context for an answer`() = runTest {
        val session = NeutralFixtures.session.copy(currentExerciseId = NeutralFixtures.exerciseId)

        val result = detect("b", session = session)

        assertEquals(IntentType.SUBMIT_ANSWER, result.intent)
        assertTrue(result.confidence >= 0.7f)
    }

    @Test
    fun `explicit exercise answer wins over text heuristics`() = runTest {
        val result = detect(
            content = "je pense que c'est b",
            session = NeutralFixtures.session.copy(currentExerciseId = NeutralFixtures.exerciseId),
            type = InputType.EXERCISE_ANSWER,
        )

        assertEquals(IntentType.SUBMIT_ANSWER, result.intent)
        assertTrue(result.confidence >= 0.9f)
    }

    @Test
    fun `unknown input asks for clarification`() = runTest {
        val result = detect("xyzabc")

        assertEquals(IntentType.UNKNOWN, result.intent)
        assertTrue(result.clarificationNeeded)
        assertNotNull(result.clarificationQuestion)
    }

    @Test
    fun `respects the configured confidence threshold`() = runTest {
        val strictManager = DeterministicIntentManager(
            config = OrchestratorConfig(intentConfidenceThreshold = 0.99f),
        )
        val input = inputProcessor.process(NeutralFixtures.studentInput.copy(content = "Bonjour")).valueOrFail()

        val result = strictManager.detect(input, NeutralFixtures.session).valueOrFail()

        assertEquals(IntentType.UNKNOWN, result.intent)
        assertTrue(result.clarificationNeeded)
    }

    private suspend fun detect(
        content: String,
        session: SessionSnapshot = NeutralFixtures.session,
        type: InputType = InputType.TEXT,
    ): bi.mwalimu.orchestrator.model.IntentResult {
        val input = inputProcessor.process(
            NeutralFixtures.studentInput.copy(content = content, type = type),
        ).valueOrFail()
        return manager.detect(input, session).valueOrFail()
    }
}

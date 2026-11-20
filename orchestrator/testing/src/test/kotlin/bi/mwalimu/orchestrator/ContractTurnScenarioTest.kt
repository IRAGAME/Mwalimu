package bi.mwalimu.orchestrator

import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.event.OrchestratorEvent
import bi.mwalimu.orchestrator.event.OrchestratorEventType
import bi.mwalimu.orchestrator.model.BoardAction
import bi.mwalimu.orchestrator.model.BoardActionId
import bi.mwalimu.orchestrator.model.BoardActionSource
import bi.mwalimu.orchestrator.model.Citation
import bi.mwalimu.orchestrator.model.ConversationRole
import bi.mwalimu.orchestrator.model.ConversationTurn
import bi.mwalimu.orchestrator.model.DraftCitation
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.model.IntentType
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.PromptMessage
import bi.mwalimu.orchestrator.model.PromptRole
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.model.TurnId
import bi.mwalimu.orchestrator.model.TutorDraft
import bi.mwalimu.orchestrator.model.TutorTurn
import bi.mwalimu.orchestrator.model.ValidatedResponse
import bi.mwalimu.orchestrator.testing.FakeAiEnginePort
import bi.mwalimu.orchestrator.testing.FakeEducationCorePort
import bi.mwalimu.orchestrator.testing.FixedClock
import bi.mwalimu.orchestrator.testing.InMemoryLearnerProfileStorePort
import bi.mwalimu.orchestrator.testing.InMemorySessionStorePort
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import bi.mwalimu.orchestrator.testing.RecordingLogger
import bi.mwalimu.orchestrator.testing.SequentialIdGenerator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContractTurnScenarioTest {

    @Test
    fun `neutral fake ports support a contract level turn`() = runTest {
        val educationCore = FakeEducationCorePort()
        val aiEngine = FakeAiEnginePort()
        val sessions = InMemorySessionStorePort(listOf(NeutralFixtures.session))
        val profiles = InMemoryLearnerProfileStorePort(listOf(NeutralFixtures.learnerProfile))
        val logger = RecordingLogger()
        val clock = FixedClock()
        val ids = SequentialIdGenerator()

        val lesson = educationCore
            .getLesson(NeutralFixtures.lessonId, NeutralFixtures.language)
            .valueOrFail()
        val plan = educationCore
            .getLessonPlan(NeutralFixtures.lessonId, NeutralFixtures.language)
            .valueOrFail()
        val search = educationCore
            .search(NeutralFixtures.searchRequest())
            .valueOrFail()
        val profile = profiles
            .get(NeutralFixtures.studentId)
            .valueOrFail()

        val requestId = RequestId(ids.newId("request"))
        val prompt = NeutralFixtures.prompt.copy(
            messages = listOf(
                PromptMessage(
                    role = PromptRole.USER,
                    content = "Leçon : ${lesson.title}. Question : explique la notion.",
                ),
            ),
        )
        val generation = aiEngine
            .generate(
                GenerationRequest(
                    requestId = requestId,
                    prompt = prompt,
                    locale = NeutralFixtures.language,
                ),
            )
            .valueOrFail()

        val draft = TutorDraft(
            answer = generation.rawText,
            citations = listOf(
                DraftCitation(
                    resourceId = NeutralFixtures.resourceId.value,
                    passageId = NeutralFixtures.passageId.value,
                    quote = NeutralFixtures.searchHit.excerpt,
                ),
            ),
        )
        val validated = ValidatedResponse(
            draft = draft,
            citations = listOf(
                Citation(
                    resourceId = NeutralFixtures.resourceId,
                    passageId = NeutralFixtures.passageId,
                    title = NeutralFixtures.searchHit.title,
                    locator = NeutralFixtures.searchHit.locator,
                    validationStatus = NeutralFixtures.searchHit.validationStatus,
                    quote = NeutralFixtures.searchHit.excerpt,
                ),
            ),
        )

        val turn = TutorTurn(
            turnId = TurnId(ids.newId("turn")),
            sessionId = NeutralFixtures.sessionId,
            assistantText = validated.draft.answer,
            speechText = validated.draft.answer,
            strategy = PedagogicalStrategy.EXPLAIN,
            citations = validated.citations,
            boardActions = listOf(
                BoardAction.ShowText(
                    actionId = BoardActionId(ids.newId("board-action")),
                    order = 1,
                    source = BoardActionSource.LESSON_CONTENT,
                    text = lesson.title,
                ),
            ),
            generatedAt = clock.now(),
        )

        val updatedSession = NeutralFixtures.session.copy(
            updatedAt = clock.now(),
            lastInteractionAt = clock.now(),
            recentTurns = listOf(
                ConversationTurn(
                    turnId = turn.turnId,
                    role = ConversationRole.TUTOR,
                    text = turn.assistantText,
                    intent = IntentType.EXPLAIN_CONCEPT,
                    occurredAt = clock.now(),
                ),
            ),
            lastBoardActions = turn.boardActions,
        )

        sessions.save(updatedSession).valueOrFail()
        logger.log(
            OrchestratorEvent(
                eventId = ids.newId("event"),
                type = OrchestratorEventType.GENERATION_COMPLETED,
                sessionId = NeutralFixtures.sessionId,
                requestId = requestId,
                occurredAt = clock.now(),
                attributes = mapOf("model" to generation.modelId),
            ),
        )

        val reloaded = sessions
            .load(NeutralFixtures.studentId, NeutralFixtures.sessionId)
            .valueOrFail()

        assertEquals(NeutralFixtures.lessonId, lesson.lessonId)
        assertEquals(2, plan.activities.size)
        assertEquals("demo-core-1.0", search.coreVersion)
        assertEquals(NeutralFixtures.studentId, profile?.studentId)
        assertTrue(aiEngine.lastRequest?.prompt?.messages?.single()?.content?.contains(lesson.title) == true)
        assertEquals(turn.assistantText, reloaded.recentTurns.single().text)
        assertEquals(1, logger.events.size)
        assertEquals(1, reloaded.lastBoardActions.size)
    }

    private fun <T> OrchestratorResult<T>.valueOrFail(): T = when (this) {
        is OrchestratorResult.Success -> value
        is OrchestratorResult.Failure -> throw AssertionError(
            "Expected success but got ${error.code}: ${error.debugMessage}",
        )
    }
}

package bi.mwalimu.orchestrator.runtime

import bi.mwalimu.orchestrator.core.session.DeterministicSessionManager
import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.ActivityCompletionRequest
import bi.mwalimu.orchestrator.model.CreateSessionRequest
import bi.mwalimu.orchestrator.model.ExerciseNextAction
import bi.mwalimu.orchestrator.model.FinishReason
import bi.mwalimu.orchestrator.model.GenerationResponse
import bi.mwalimu.orchestrator.model.GradeLevel
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.StartExerciseRequest
import bi.mwalimu.orchestrator.model.StartLessonRequest
import bi.mwalimu.orchestrator.model.SubmitAnswerRequest
import bi.mwalimu.orchestrator.model.TutorTurn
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultMwalimuOrchestratorTest {

    private val clock = FixedClock()
    private val ids = SequentialIdGenerator()
    private val sessionStore = InMemorySessionStorePort()
    private val profileStore = InMemoryLearnerProfileStorePort(
        listOf(NeutralFixtures.learnerProfile),
    )
    private val logger = RecordingLogger()
    private val education = FakeEducationCorePort()
    private val ai = FakeAiEnginePort(
        response = fakeResponse(CONCEPT_DRAFT),
    )
    private val config = OrchestratorConfig()

    private fun manager(
        store: InMemorySessionStorePort = sessionStore,
    ) = DeterministicSessionManager(
        store = store,
        clock = clock,
        idGenerator = ids,
        profileStore = profileStore,
        config = config,
        logger = logger,
    )

    private fun orchestrator(
        selectedManager: DeterministicSessionManager = manager(),
        selectedAi: FakeAiEnginePort = ai,
        selectedEducation: FakeEducationCorePort = education,
    ) = DefaultMwalimuOrchestrator(
        educationCore = selectedEducation,
        aiEngine = selectedAi,
        sessionManager = selectedManager,
        profileStore = profileStore,
        clock = clock,
        idGenerator = ids,
        config = config,
        logger = logger,
    )

    @Test
    fun `conversation processes the full pipeline and persists both turns`() = runTest {
        val orchestrator = orchestrator()
        val session = success(
            orchestrator.sessions.create(
                CreateSessionRequest(
                    studentId = NeutralFixtures.studentId,
                    language = NeutralFixtures.language,
                    grade = GradeLevel("8e"),
                    initialLessonId = NeutralFixtures.lessonId,
                    moduleId = NeutralFixtures.moduleId,
                ),
            ),
        )
        val turn = success(
            orchestrator.conversation.process(
                NeutralFixtures.studentInput.copy(sessionId = session.sessionId),
            ),
        )

        assertEquals("Une fraction est une part d'un tout.", turn.assistantText)
        assertEquals(1, turn.citations.size)
        assertTrue(turn.boardActions.isNotEmpty())

        val stored = success(orchestrator.sessions.getSession(session.sessionId))
        assertEquals(2, stored.recentTurns.size)
        assertTrue(stored.lastBoardActions.isNotEmpty())
        assertTrue(logger.events.any { event -> event.type.name == "RESPONSE_VALIDATED" })
    }

    @Test
    fun `lesson exercise and deterministic correction work end to end`() = runTest {
        val orchestrator = orchestrator()
        val session = createSession(orchestrator)
        val lesson = success(
            orchestrator.learning.startLesson(
                StartLessonRequest(
                    studentId = NeutralFixtures.studentId,
                    lessonId = NeutralFixtures.lessonId,
                    language = NeutralFixtures.language,
                ),
            ),
        )
        assertEquals(NeutralFixtures.lessonId, lesson.session.currentLessonId)
        assertNotNull(lesson.turn)

        val exercise = success(
            orchestrator.exercises.startExercise(
                StartExerciseRequest(
                    sessionId = session.sessionId,
                    lessonId = NeutralFixtures.lessonId,
                    language = NeutralFixtures.language,
                ),
            ),
        )
        assertEquals(NeutralFixtures.exerciseId, exercise.session.currentExerciseId)

        val wrong = success(
            orchestrator.exercises.submitAnswer(
                SubmitAnswerRequest(
                    sessionId = session.sessionId,
                    exerciseId = NeutralFixtures.exerciseId,
                    answer = "a",
                    language = NeutralFixtures.language,
                ),
            ),
        )
        assertEquals(1, wrong.evaluation.attemptNumber)
        assertEquals(ExerciseNextAction.SHOW_HINT, wrong.nextAction)
        assertEquals(1, wrong.session.learningState.lastAnswer?.attemptNumber)
        assertNotNull(wrong.session.learningState.lastAnswer)
        assertTrue(wrong.session.recentTurns.size >= 2)

        val correct = success(
            orchestrator.exercises.submitAnswer(
                SubmitAnswerRequest(
                    sessionId = session.sessionId,
                    exerciseId = NeutralFixtures.exerciseId,
                    answer = "b",
                    language = NeutralFixtures.language,
                ),
            ),
        )
        assertEquals(2, correct.evaluation.attemptNumber)
        assertTrue(correct.evaluation.correct)
        assertEquals(ExerciseNextAction.NEXT_ACTIVITY, correct.nextAction)
        assertNotNull(correct.feedback)
    }

    @Test
    fun `continueLesson follows activity completion to the end`() = runTest {
        val orchestrator = orchestrator()
        val session = createSession(orchestrator)
        val started = success(
            orchestrator.learning.startLesson(
                StartLessonRequest(
                    studentId = NeutralFixtures.studentId,
                    lessonId = NeutralFixtures.lessonId,
                    language = NeutralFixtures.language,
                ),
            ),
        )
        val first = started.plan.activities.first()
        val second = started.plan.activities.last()

        val advanced = success(
            orchestrator.learning.completeActivity(
                ActivityCompletionRequest(
                    sessionId = session.sessionId,
                    activityId = first.activityId,
                ),
            ),
        )
        assertEquals(second.activityId, advanced.nextActivityId)

        val middle = success(orchestrator.learning.continueLesson(session.sessionId))
        assertTrue(middle.assistantText.contains(second.title))

        val completed = success(
            orchestrator.learning.completeActivity(
                ActivityCompletionRequest(
                    sessionId = session.sessionId,
                    activityId = second.activityId,
                ),
            ),
        )
        assertTrue(completed.lessonCompleted)
        assertTrue(completed.nextActivityId == null)

        val end = success(orchestrator.learning.continueLesson(session.sessionId))
        assertTrue(end.assistantText.contains("La leçon est terminée"))
    }

    @Test
    fun `three wrong answers lead to correction`() = runTest {
        ai.response = fakeResponse(FEEDBACK_DRAFT)
        val orchestrator = orchestrator()
        val session = createSession(orchestrator)
        startExercise(orchestrator, session.sessionId)

        val first = success(
            orchestrator.exercises.submitAnswer(
                SubmitAnswerRequest(
                    sessionId = session.sessionId,
                    exerciseId = NeutralFixtures.exerciseId,
                    answer = "a",
                    language = NeutralFixtures.language,
                ),
            ),
        )
        assertEquals(ExerciseNextAction.SHOW_HINT, first.nextAction)

        val second = success(
            orchestrator.exercises.submitAnswer(
                SubmitAnswerRequest(
                    sessionId = session.sessionId,
                    exerciseId = NeutralFixtures.exerciseId,
                    answer = "a",
                    language = NeutralFixtures.language,
                ),
            ),
        )
        assertEquals(ExerciseNextAction.RETRY, second.nextAction)

        val third = success(
            orchestrator.exercises.submitAnswer(
                SubmitAnswerRequest(
                    sessionId = session.sessionId,
                    exerciseId = NeutralFixtures.exerciseId,
                    answer = "a",
                    language = NeutralFixtures.language,
                ),
            ),
        )
        assertEquals(ExerciseNextAction.SHOW_CORRECTION, third.nextAction)
        assertEquals(3, third.evaluation.attemptNumber)
    }

    @Test
    fun `unavailable AI engine falls back to the retrieved source`() = runTest {
        ai.error = OrchestratorError(
            code = OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE,
            recoverable = true,
            userMessageKey = "error.ai_engine_unavailable",
        )
        val orchestrator = orchestrator()
        val session = createSession(orchestrator)

        val turn = success(
            orchestrator.conversation.process(
                NeutralFixtures.studentInput.copy(sessionId = session.sessionId),
            ),
        )

        assertTrue(turn.assistantText.contains("Extrait neutre"))
        assertTrue(turn.warnings.any { warning -> warning.code == "FALLBACK_TO_SOURCE" })
        assertTrue(turn.citations.isNotEmpty())
        val stored = success(orchestrator.sessions.getSession(session.sessionId))
        assertEquals(2, stored.recentTurns.size)
    }

    @Test
    fun `missing source and unavailable generation return a safe fallback`() = runTest {
        education.searchResult = bi.mwalimu.orchestrator.model.CurriculumSearchResult(
            hits = emptyList(),
            coreVersion = "demo-core-1.0",
        )
        ai.error = OrchestratorError(
            code = OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE,
            recoverable = true,
            userMessageKey = "error.ai_engine_unavailable",
        )
        val orchestrator = orchestrator()
        val session = createSession(orchestrator)

        val turn = success(
            orchestrator.conversation.process(
                NeutralFixtures.studentInput.copy(sessionId = session.sessionId),
            ),
        )

        assertTrue(turn.assistantText.contains("source vérifiée"))
        assertTrue(turn.warnings.any { warning -> warning.code == "SOURCE_UNAVAILABLE" })
        assertTrue(turn.citations.isEmpty())
    }

    @Test
    fun `a new orchestrator recovers the persisted exercise and attempts`() = runTest {
        val first = orchestrator()
        val session = createSession(first)
        startExercise(first, session.sessionId)
        success(
            first.exercises.submitAnswer(
                SubmitAnswerRequest(
                    sessionId = session.sessionId,
                    exerciseId = NeutralFixtures.exerciseId,
                    answer = "a",
                    language = NeutralFixtures.language,
                ),
            ),
        )

        val secondManager = manager()
        val second = orchestrator(selectedManager = secondManager)
        val recovered = success(second.sessions.latestSession(NeutralFixtures.studentId))
        assertNotNull(recovered)
        assertEquals(session.sessionId, recovered?.sessionId)
        assertEquals(NeutralFixtures.exerciseId, recovered?.currentExerciseId)
        assertEquals(1, recovered?.learningState?.lastAnswer?.attemptNumber)

        val next = success(
            second.exercises.submitAnswer(
                SubmitAnswerRequest(
                    sessionId = session.sessionId,
                    exerciseId = NeutralFixtures.exerciseId,
                    answer = "b",
                    language = NeutralFixtures.language,
                ),
            ),
        )
        assertEquals(2, next.evaluation.attemptNumber)
        assertTrue(next.evaluation.correct)
    }

    private suspend fun createSession(
        orchestrator: DefaultMwalimuOrchestrator,
    ) = success(
        orchestrator.sessions.create(
            CreateSessionRequest(
                studentId = NeutralFixtures.studentId,
                language = NeutralFixtures.language,
                grade = GradeLevel("8e"),
                initialLessonId = NeutralFixtures.lessonId,
                moduleId = NeutralFixtures.moduleId,
            ),
        ),
    )

    private suspend fun startExercise(
        orchestrator: DefaultMwalimuOrchestrator,
        sessionId: bi.mwalimu.orchestrator.model.SessionId,
    ) {
        success(
            orchestrator.learning.startLesson(
                StartLessonRequest(
                    studentId = NeutralFixtures.studentId,
                    lessonId = NeutralFixtures.lessonId,
                    language = NeutralFixtures.language,
                ),
            ),
        )
        success(
            orchestrator.exercises.startExercise(
                StartExerciseRequest(
                    sessionId = sessionId,
                    lessonId = NeutralFixtures.lessonId,
                    language = NeutralFixtures.language,
                ),
            ),
        )
    }

    private fun <T> success(result: OrchestratorResult<T>): T = when (result) {
        is OrchestratorResult.Success -> result.value
        is OrchestratorResult.Failure -> throw AssertionError(
            "Expected success, got ${result.error.code}: ${result.error.debugMessage}",
        )
    }

    private companion object {
        val CONCEPT_DRAFT = """
            {
              "answer": "Une fraction est une part d'un tout.",
              "steps": [],
              "citations": [
                {"resourceId": "resource-demo", "passageId": "passage-demo"}
              ],
              "followUpQuestion": null,
              "confidence": "HIGH"
            }
        """.trimIndent()

        val FEEDBACK_DRAFT = """
            {
              "answer": "Essaie encore en relisant l'énoncé.",
              "steps": [],
              "citations": [
                {"resourceId": "RES-EXERCISE-EXERCISE-DEMO", "passageId": "exercise-EXERCISE-DEMO-explanation"}
              ],
              "followUpQuestion": null,
              "confidence": "HIGH"
            }
        """.trimIndent()
    }
}

private fun fakeResponse(rawText: String) = GenerationResponse(
    requestId = NeutralFixtures.requestId,
    rawText = rawText,
    finishReason = FinishReason.STOP,
    modelId = "fake-local-model",
)

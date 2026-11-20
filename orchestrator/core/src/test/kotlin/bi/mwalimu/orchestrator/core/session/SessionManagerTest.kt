package bi.mwalimu.orchestrator.core.session

import bi.mwalimu.orchestrator.core.CoreTestData
import bi.mwalimu.orchestrator.core.failureOrFail
import bi.mwalimu.orchestrator.core.valueOrFail
import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.event.OrchestratorEventType
import bi.mwalimu.orchestrator.model.AnswerEvaluation
import bi.mwalimu.orchestrator.model.BoardAction
import bi.mwalimu.orchestrator.model.BoardActionId
import bi.mwalimu.orchestrator.model.BoardActionSource
import bi.mwalimu.orchestrator.model.CompetencyMastery
import bi.mwalimu.orchestrator.model.ConversationRole
import bi.mwalimu.orchestrator.model.ConversationSummary
import bi.mwalimu.orchestrator.model.ConversationTurn
import bi.mwalimu.orchestrator.model.CreateSessionRequest
import bi.mwalimu.orchestrator.model.LearningError
import bi.mwalimu.orchestrator.model.LearningState
import bi.mwalimu.orchestrator.model.LessonProgress
import bi.mwalimu.orchestrator.model.LessonStatus
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.ResumeSessionRequest
import bi.mwalimu.orchestrator.model.SessionId
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.SessionStatus
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.model.TurnId
import bi.mwalimu.orchestrator.spi.SessionStorePort
import bi.mwalimu.orchestrator.testing.FixedClock
import bi.mwalimu.orchestrator.testing.InMemoryLearnerProfileStorePort
import bi.mwalimu.orchestrator.testing.InMemorySessionStorePort
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import bi.mwalimu.orchestrator.testing.RecordingLogger
import bi.mwalimu.orchestrator.testing.SequentialIdGenerator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SessionManagerTest {

    private val clock = FixedClock()
    private val ids = SequentialIdGenerator()
    private val store = InMemorySessionStorePort()
    private val profiles = InMemoryLearnerProfileStorePort(listOf(NeutralFixtures.learnerProfile))
    private val logger = RecordingLogger()

    private fun manager(
        sessionStore: SessionStorePort = store,
        config: OrchestratorConfig = OrchestratorConfig(),
        withProfile: Boolean = true,
        withLogger: Boolean = true,
        sizer: SessionSnapshotSizer? = null,
    ): DeterministicSessionManager = DeterministicSessionManager(
        store = sessionStore,
        clock = clock,
        idGenerator = ids,
        profileStore = if (withProfile) profiles else null,
        config = config,
        logger = if (withLogger) logger else null,
        snapshotSizer = sizer,
    )

    @Test
    fun `create persists an active session`() = runTest {
        val created = manager().create(request()).valueOrFail()

        assertEquals(SessionStatus.ACTIVE, created.status)
        assertEquals(NeutralFixtures.studentId, created.studentId)
        assertEquals(NeutralFixtures.grade, created.grade)
        assertEquals(NeutralFixtures.lessonId, created.currentLessonId)
        assertEquals(NeutralFixtures.moduleId, created.currentModuleId)
        assertEquals(SessionSnapshot.CURRENT_SCHEMA_VERSION, created.schemaVersion)
        assertEquals(1, store.snapshotCount())
        assertEquals(created, store.find(created.sessionId).valueOrFail())
        assertEquals(OrchestratorEventType.SESSION_CREATED, logger.events.single().type)
    }

    @Test
    fun `create resolves the grade from the learner profile`() = runTest {
        val created = manager().create(request().copy(grade = null)).valueOrFail()

        assertEquals(NeutralFixtures.grade, created.grade)
    }

    @Test
    fun `create requires a grade when no profile store is available`() = runTest {
        val error = manager(withProfile = false)
            .create(request().copy(grade = null))
            .failureOrFail()

        assertEquals(OrchestratorErrorCode.INVALID_REQUEST, error.code)
    }

    @Test
    fun `session updates survive a simulated process restart`() = runTest {
        val firstManager = manager()
        val created = firstManager.create(request()).valueOrFail()
        val studentTurn = ConversationTurn(
            turnId = TurnId("turn-student"),
            role = ConversationRole.STUDENT,
            text = "Comment applique-t-on la règle ?",
            occurredAt = clock.now(),
        )
        val tutorTurn = ConversationTurn(
            turnId = TurnId("turn-tutor"),
            role = ConversationRole.TUTOR,
            text = "On observe d'abord l'exemple.",
            occurredAt = clock.now(),
        )
        val progress = LessonProgress(
            lessonId = NeutralFixtures.lessonId,
            currentActivityId = NeutralFixtures.exerciseActivityId,
            completedActivityIds = listOf(NeutralFixtures.activityId),
            status = LessonStatus.IN_PROGRESS,
            updatedAt = clock.now(),
        )
        val evaluation = AnswerEvaluation(
            correct = false,
            score = 0.0,
            normalizedAnswer = "a",
            errorTags = listOf("incorrect_option"),
            attemptNumber = 2,
            evaluatedAt = clock.now(),
        )
        val learningState = LearningState(
            targetCompetencyId = NeutralFixtures.competencyId,
            targetObjectiveId = NeutralFixtures.objectiveId,
            mastery = listOf(
                CompetencyMastery(
                    competencyId = NeutralFixtures.competencyId,
                    score = 0.4,
                    evidenceCount = 2,
                    lastWorkedAt = clock.now(),
                ),
            ),
            lastAnswer = evaluation,
            recentErrors = listOf(
                LearningError(
                    code = "incorrect_option",
                    description = "Réponse incorrecte à l'exercice.",
                    occurredAt = clock.now(),
                ),
            ),
            attempts = 2,
            strategiesUsed = listOf(PedagogicalStrategy.EXPLAIN, PedagogicalStrategy.HINT),
            nextAction = PedagogicalStrategy.REMEDIATE,
        )
        val boardAction = BoardAction.ShowText(
            actionId = BoardActionId("board-1"),
            order = 1,
            source = BoardActionSource.MODEL,
            text = "Observe l'exemple.",
        )
        val summary = ConversationSummary(
            text = "L'élève travaille la notion de démonstration.",
            summarizedTurnCount = 2,
            updatedAt = clock.now(),
        )

        firstManager.appendTurns(created.sessionId, listOf(studentTurn, tutorTurn)).valueOrFail()
        firstManager.applyLessonProgress(created.sessionId, progress).valueOrFail()
        firstManager.applyLearningState(created.sessionId, learningState).valueOrFail()
        firstManager.applyBoardActions(created.sessionId, listOf(boardAction)).valueOrFail()
        firstManager.update(created.sessionId) { snapshot ->
            snapshot.copy(conversationSummary = summary)
        }.valueOrFail()

        val restarted = manager(withLogger = false)
        val latest = restarted.latestSession(NeutralFixtures.studentId).valueOrFail()
        assertNotNull(latest)
        latest!!
        assertEquals(created.sessionId, latest.sessionId)
        assertEquals(listOf(studentTurn, tutorTurn), latest.recentTurns)
        assertEquals(progress, latest.lessonProgress)
        assertEquals(NeutralFixtures.lessonId, latest.currentLessonId)
        assertEquals(NeutralFixtures.exerciseActivityId, latest.currentActivityId)
        assertEquals(learningState, latest.learningState)
        assertEquals(listOf(boardAction), latest.lastBoardActions)
        assertEquals(summary, latest.conversationSummary)

        val resumed = restarted.resume(
            ResumeSessionRequest(NeutralFixtures.studentId, created.sessionId),
        ).valueOrFail()
        assertEquals(SessionStatus.ACTIVE, resumed.status)
    }

    @Test
    fun `recordEvaluation persists the attempt number and learning decision`() = runTest {
        val firstManager = manager()
        val created = firstManager.create(request()).valueOrFail()
        val evaluation = AnswerEvaluation(
            correct = false,
            score = 0.0,
            normalizedAnswer = "a",
            errorTags = listOf("incorrect_option"),
            attemptNumber = 2,
            evaluatedAt = clock.now(),
        )
        val decision = CoreTestData.decision(
            strategy = PedagogicalStrategy.REMEDIATE,
            reasonCode = "answer_incorrect_remediation",
        )

        val updated = firstManager
            .recordEvaluation(created.sessionId, evaluation, decision)
            .valueOrFail()

        assertEquals(2, updated.learningState.attempts)
        assertEquals(evaluation, updated.learningState.lastAnswer)
        assertEquals(PedagogicalStrategy.REMEDIATE, updated.learningState.nextAction)
        assertEquals("incorrect_option", updated.learningState.recentErrors.single().code)

        val reloaded = manager(withLogger = false).getSession(created.sessionId).valueOrFail()
        assertEquals(2, reloaded.learningState.attempts)
        assertEquals(evaluation, reloaded.learningState.lastAnswer)
    }

    @Test
    fun `pause is persisted and latest session remains recoverable`() = runTest {
        val firstManager = manager()
        val created = firstManager.create(request()).valueOrFail()

        val paused = firstManager.pause(created.sessionId).valueOrFail()

        assertEquals(SessionStatus.PAUSED, paused.status)
        assertEquals(SessionStatus.PAUSED, store.find(created.sessionId).valueOrFail().status)
        assertEquals(paused, manager(withLogger = false).latestSession(NeutralFixtures.studentId).valueOrFail())
        assertTrue(logger.events.any { event -> event.type == OrchestratorEventType.SESSION_PAUSED })
    }

    @Test
    fun `resume rejects another student without revealing the session`() = runTest {
        val created = manager().create(request()).valueOrFail()

        val error = manager()
            .resume(ResumeSessionRequest(StudentId("other-student"), created.sessionId))
            .failureOrFail()

        assertEquals(OrchestratorErrorCode.SESSION_NOT_FOUND, error.code)
        assertEquals(RecoveryAction.CREATE_NEW_SESSION, error.recommendedAction)
    }

    @Test
    fun `resume pauses then reactivates the session`() = runTest {
        val firstManager = manager()
        val created = firstManager.create(request()).valueOrFail()
        firstManager.pause(created.sessionId).valueOrFail()

        val resumed = firstManager.resume(
            ResumeSessionRequest(NeutralFixtures.studentId, created.sessionId),
        ).valueOrFail()

        assertEquals(SessionStatus.ACTIVE, resumed.status)
        assertTrue(logger.events.any { event -> event.type == OrchestratorEventType.SESSION_RESUMED })
    }

    @Test
    fun `close is persisted and the session cannot be resumed`() = runTest {
        val firstManager = manager()
        val created = firstManager.create(request()).valueOrFail()

        firstManager.close(created.sessionId).valueOrFail()
        firstManager.close(created.sessionId).valueOrFail()

        val closed = store.find(created.sessionId).valueOrFail()
        assertEquals(SessionStatus.CLOSED, closed.status)
        assertNull(manager(withLogger = false).latestSession(NeutralFixtures.studentId).valueOrFail())

        val error = manager()
            .resume(ResumeSessionRequest(NeutralFixtures.studentId, created.sessionId))
            .failureOrFail()
        assertEquals(OrchestratorErrorCode.INVALID_REQUEST, error.code)
        assertEquals(RecoveryAction.CREATE_NEW_SESSION, error.recommendedAction)
    }

    @Test
    fun `closed sessions can still be read but not updated`() = runTest {
        val firstManager = manager()
        val created = firstManager.create(request()).valueOrFail()
        firstManager.close(created.sessionId).valueOrFail()

        val loaded = firstManager.getSession(created.sessionId).valueOrFail()
        assertEquals(SessionStatus.CLOSED, loaded.status)

        val error = firstManager.update(created.sessionId) { snapshot -> snapshot }.failureOrFail()
        assertEquals(OrchestratorErrorCode.INVALID_REQUEST, error.code)
    }

    @Test
    fun `update cannot change status or ownership`() = runTest {
        val firstManager = manager()
        val created = firstManager.create(request()).valueOrFail()

        val statusError = firstManager.update(created.sessionId) { snapshot ->
            snapshot.copy(status = SessionStatus.PAUSED)
        }.failureOrFail()
        assertEquals(OrchestratorErrorCode.INVALID_REQUEST, statusError.code)

        val ownerError = firstManager.update(created.sessionId) { snapshot ->
            snapshot.copy(studentId = StudentId("other-student"))
        }.failureOrFail()
        assertEquals(OrchestratorErrorCode.INVALID_REQUEST, ownerError.code)
    }

    @Test
    fun `empty turn list is rejected`() = runTest {
        val firstManager = manager()
        val created = firstManager.create(request()).valueOrFail()

        val error = firstManager.appendTurns(created.sessionId, emptyList()).failureOrFail()

        assertEquals(OrchestratorErrorCode.INVALID_REQUEST, error.code)
    }

    @Test
    fun `save compacts turns, board actions and learning lists`() = runTest {
        val firstManager = manager(
            config = OrchestratorConfig(
                maxSessionTurns = 2,
                maxSessionBoardActions = 1,
                maxSessionLearningErrors = 1,
                maxSessionStrategies = 2,
                maxSessionMasteryEntries = 1,
                maxSessionTurnCharacters = 5,
                maxSessionSummaryCharacters = 8,
            ),
        )
        val created = firstManager.create(request()).valueOrFail()
        val longTurns = (1..4).map { index ->
            ConversationTurn(
                turnId = TurnId("turn-$index"),
                role = ConversationRole.STUDENT,
                text = "message-$index",
                occurredAt = clock.now(),
            )
        }
        val actions = (1..3).map { index ->
            BoardAction.ShowText(
                actionId = BoardActionId("action-$index"),
                order = index,
                source = BoardActionSource.MODEL,
                text = "action-$index",
            )
        }
        val state = LearningState(
            mastery = (1..3).map { index ->
                CompetencyMastery(competencyId = NeutralFixtures.competencyId, score = index / 10.0)
            },
            recentErrors = (1..3).map { index ->
                LearningError("error-$index", "description-$index", clock.now())
            },
            strategiesUsed = listOf(
                PedagogicalStrategy.EXPLAIN,
                PedagogicalStrategy.HINT,
                PedagogicalStrategy.REMEDIATE,
            ),
        )

        val saved = firstManager.save(
            created.copy(
                recentTurns = longTurns,
                lastBoardActions = actions,
                learningState = state,
                conversationSummary = ConversationSummary(
                    text = "resume-tres-long",
                    summarizedTurnCount = 4,
                    updatedAt = clock.now(),
                ),
            ),
        ).valueOrFail()

        assertEquals(2, saved.recentTurns.size)
        assertEquals(listOf("messa", "messa"), saved.recentTurns.map { turn -> turn.text })
        assertEquals(1, saved.lastBoardActions.size)
        assertEquals(1, saved.learningState.mastery.size)
        assertEquals(1, saved.learningState.recentErrors.size)
        assertEquals(2, saved.learningState.strategiesUsed.size)
        assertEquals("resume-t", saved.conversationSummary?.text)
    }

    @Test
    fun `size sizer drives the fallback before saving`() = runTest {
        val sizer = SessionSnapshotSizer { snapshot ->
            100 + snapshot.recentTurns.size * 10 + snapshot.lastBoardActions.size * 10
        }
        val firstManager = manager(
            config = OrchestratorConfig(maxSessionSnapshotBytes = 150),
            sizer = sizer,
        )
        val created = firstManager.create(request()).valueOrFail()
        val turns = (1..10).map { index ->
            ConversationTurn(
                turnId = TurnId("turn-$index"),
                role = ConversationRole.STUDENT,
                text = "message",
                occurredAt = clock.now(),
            )
        }
        val actions = (1..10).map { index ->
            BoardAction.ShowText(
                actionId = BoardActionId("action-$index"),
                order = index,
                source = BoardActionSource.MODEL,
                text = "action",
            )
        }

        val saved = firstManager.save(
            created.copy(recentTurns = turns, lastBoardActions = actions),
        ).valueOrFail()

        assertTrue(saved.recentTurns.size < turns.size)
        assertTrue(saved.lastBoardActions.isEmpty())
        assertTrue(sizer.sizeBytes(saved) <= 150)
    }

    @Test
    fun `unsupported stored schema is rejected`() = runTest {
        val old = NeutralFixtures.session.copy(schemaVersion = 0)
        val oldStore = InMemorySessionStorePort(listOf(old))

        val error = manager(sessionStore = oldStore).getSession(old.sessionId).failureOrFail()

        assertEquals(OrchestratorErrorCode.PERSISTENCE_FAILED, error.code)
        assertEquals(RecoveryAction.CREATE_NEW_SESSION, error.recommendedAction)
    }

    @Test
    fun `save failure is reported as a structured persistence error`() = runTest {
        val failing = SaveFailingSessionStore(store)

        val error = manager(sessionStore = failing).create(request()).failureOrFail()

        assertEquals(OrchestratorErrorCode.PERSISTENCE_FAILED, error.code)
        assertTrue(error.recoverable)
        assertEquals(0, store.snapshotCount())
    }

    @Test
    fun `load failure is reported as a structured persistence error`() = runTest {
        val failing = FindFailingSessionStore(store)

        val error = manager(sessionStore = failing).getSession(SessionId("missing")).failureOrFail()

        assertEquals(OrchestratorErrorCode.PERSISTENCE_FAILED, error.code)
    }

    private fun request(): CreateSessionRequest = CreateSessionRequest(
        studentId = NeutralFixtures.studentId,
        language = NeutralFixtures.language,
        grade = NeutralFixtures.grade,
        initialLessonId = NeutralFixtures.lessonId,
        moduleId = NeutralFixtures.moduleId,
    )

    private class SaveFailingSessionStore(
        private val delegate: InMemorySessionStorePort,
    ) : SessionStorePort {
        override suspend fun load(studentId: StudentId, sessionId: SessionId) =
            delegate.load(studentId, sessionId)

        override suspend fun find(sessionId: SessionId) = delegate.find(sessionId)

        override suspend fun latestFor(studentId: StudentId) = delegate.latestFor(studentId)

        override suspend fun save(snapshot: SessionSnapshot): OrchestratorResult<Unit> =
            OrchestratorResult.Failure(
                OrchestratorError(
                    code = OrchestratorErrorCode.PERSISTENCE_FAILED,
                    recoverable = true,
                    userMessageKey = "error.persistence_failed",
                    debugMessage = "disk full",
                ),
            )

        override suspend fun delete(studentId: StudentId, sessionId: SessionId) =
            delegate.delete(studentId, sessionId)
    }

    private class FindFailingSessionStore(
        private val delegate: InMemorySessionStorePort,
    ) : SessionStorePort {
        override suspend fun load(studentId: StudentId, sessionId: SessionId) =
            delegate.load(studentId, sessionId)

        override suspend fun find(sessionId: SessionId): OrchestratorResult<SessionSnapshot> =
            throw IllegalStateException("corrupt session index")

        override suspend fun latestFor(studentId: StudentId) = delegate.latestFor(studentId)

        override suspend fun save(snapshot: SessionSnapshot) = delegate.save(snapshot)

        override suspend fun delete(studentId: StudentId, sessionId: SessionId) =
            delegate.delete(studentId, sessionId)
    }
}

package bi.mwalimu.orchestrator.core.session

import bi.mwalimu.orchestrator.api.SessionApi
import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.event.OrchestratorEvent
import bi.mwalimu.orchestrator.event.OrchestratorEventType
import bi.mwalimu.orchestrator.model.AnswerEvaluation
import bi.mwalimu.orchestrator.model.BoardAction
import bi.mwalimu.orchestrator.model.ConversationTurn
import bi.mwalimu.orchestrator.model.CreateSessionRequest
import bi.mwalimu.orchestrator.model.GradeLevel
import bi.mwalimu.orchestrator.model.LearningState
import bi.mwalimu.orchestrator.model.LessonProgress
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.PedagogicalDecision
import bi.mwalimu.orchestrator.model.ResumeSessionRequest
import bi.mwalimu.orchestrator.model.SessionId
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.SessionStatus
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.spi.Clock
import bi.mwalimu.orchestrator.spi.IdGenerator
import bi.mwalimu.orchestrator.spi.LearnerProfileStorePort
import bi.mwalimu.orchestrator.spi.OrchestratorLogger
import bi.mwalimu.orchestrator.spi.SessionStorePort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant

/**
 * Cycle de vie et persistance des sessions.
 *
 * Le gestionnaire ne dépend d'aucun moteur IA : une session peut être créée,
 * mise à jour, mise en pause et reprise même lorsque la génération est
 * indisponible. Il applique les transitions autorisées et compacte le snapshot
 * avant chaque écriture.
 */
interface SessionManager : SessionApi {
    /**
     * Sauvegarde un snapshot complet déjà construit par le pipeline.
     */
    suspend fun save(snapshot: SessionSnapshot): OrchestratorResult<SessionSnapshot>

    /**
     * Charge, transforme et sauvegarde atomiquement une session.
     *
     * La transformation ne peut modifier ni l'identifiant de session, ni
     * l'élève, ni le statut. Les transitions de statut passent par [pause],
     * [resume] et [close].
     */
    suspend fun update(
        sessionId: SessionId,
        transform: (SessionSnapshot) -> SessionSnapshot,
    ): OrchestratorResult<SessionSnapshot>

    suspend fun appendTurns(
        sessionId: SessionId,
        turns: List<ConversationTurn>,
    ): OrchestratorResult<SessionSnapshot>

    suspend fun applyLessonProgress(
        sessionId: SessionId,
        progress: LessonProgress,
    ): OrchestratorResult<SessionSnapshot>

    suspend fun applyLearningState(
        sessionId: SessionId,
        state: LearningState,
    ): OrchestratorResult<SessionSnapshot>

    /**
     * Applique une évaluation d'exercice et la décision pédagogique associée.
     *
     * Le numéro de tentative persisté est celui de
     * [AnswerEvaluation.attemptNumber].
     */
    suspend fun recordEvaluation(
        sessionId: SessionId,
        evaluation: AnswerEvaluation,
        decision: PedagogicalDecision,
    ): OrchestratorResult<SessionSnapshot>

    suspend fun applyBoardActions(
        sessionId: SessionId,
        actions: List<BoardAction>,
    ): OrchestratorResult<SessionSnapshot>
}

/**
 * Implémentation déterministe du gestionnaire de session.
 *
 * Les snapshots sont gardés dans un cache mémoire borné après chaque écriture
 * réussie. Le store reste la source durable ; un redémarrage du processus
 * retrouve la session via [SessionStorePort.find] ou
 * [SessionStorePort.latestFor].
 */
class DeterministicSessionManager(
    private val store: SessionStorePort,
    private val clock: Clock,
    private val idGenerator: IdGenerator,
    private val profileStore: LearnerProfileStorePort? = null,
    private val config: OrchestratorConfig = OrchestratorConfig(),
    private val logger: OrchestratorLogger? = null,
    private val snapshotSizer: SessionSnapshotSizer? = null,
) : SessionManager {

    private val mutex = Mutex()
    private val compactor = SessionSnapshotCompactor(config)
    private val learningStateUpdater = SessionLearningStateUpdater(config)
    private val cache = LinkedHashMap<SessionId, SessionSnapshot>()

    override suspend fun create(request: CreateSessionRequest): OrchestratorResult<SessionSnapshot> = mutex.withLock {
        val now = clock.now()
        val grade = when (val resolved = resolveGrade(request.grade, request)) {
            is OrchestratorResult.Success -> resolved.value
            is OrchestratorResult.Failure -> return@withLock OrchestratorResult.Failure(resolved.error)
        }
        val snapshot = SessionSnapshot(
            schemaVersion = SessionSnapshot.CURRENT_SCHEMA_VERSION,
            sessionId = SessionId(idGenerator.newId("session")),
            studentId = request.studentId,
            status = SessionStatus.ACTIVE,
            language = request.language,
            grade = grade,
            currentModuleId = request.moduleId,
            currentLessonId = request.initialLessonId,
            createdAt = now,
            updatedAt = now,
            lastInteractionAt = now,
        )
        persist(snapshot, OrchestratorEventType.SESSION_CREATED, now)
    }

    override suspend fun getSession(sessionId: SessionId): OrchestratorResult<SessionSnapshot> = mutex.withLock {
        loadSnapshot(sessionId)
    }

    override suspend fun latestSession(studentId: StudentId): OrchestratorResult<SessionSnapshot?> = mutex.withLock {
        val result = try {
            store.latestFor(studentId)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Throwable) {
            return@withLock persistenceFailure(
                debugMessage = "Could not read latest session: ${failure.message}",
            )
        }
        when (result) {
            is OrchestratorResult.Success -> {
                val snapshot = result.value
                if (snapshot == null) {
                    return@withLock OrchestratorResult.Success(null)
                }
                validateStored(snapshot)?.let { failure -> return@withLock failure }
                if (!snapshot.isRecoverable || snapshot.studentId != studentId) {
                    return@withLock OrchestratorResult.Success(null)
                }
                cache(snapshot)
                OrchestratorResult.Success(snapshot)
            }

            is OrchestratorResult.Failure -> result
        }
    }

    override suspend fun pause(sessionId: SessionId): OrchestratorResult<SessionSnapshot> = mutex.withLock {
        val snapshot = when (val loaded = loadSnapshot(sessionId)) {
            is OrchestratorResult.Success -> loaded.value
            is OrchestratorResult.Failure -> return@withLock loaded
        }
        when (snapshot.status) {
            SessionStatus.ACTIVE, SessionStatus.PAUSED -> Unit
            SessionStatus.COMPLETED, SessionStatus.CLOSED -> return@withLock invalidTransition(
                sessionId = sessionId,
                debugMessage = "Cannot pause a session with status ${snapshot.status}.",
            )
        }

        val now = clock.now()
        persist(
            snapshot = snapshot.copy(
                status = SessionStatus.PAUSED,
                updatedAt = now,
                lastInteractionAt = now,
            ),
            eventType = OrchestratorEventType.SESSION_PAUSED,
            now = now,
        )
    }

    override suspend fun resume(request: ResumeSessionRequest): OrchestratorResult<SessionSnapshot> = mutex.withLock {
        val snapshot = when (val loaded = loadSnapshot(request.sessionId)) {
            is OrchestratorResult.Success -> loaded.value
            is OrchestratorResult.Failure -> return@withLock loaded
        }
        if (snapshot.studentId != request.studentId) {
            // Ne pas révéler l'existence d'une session appartenant à un autre élève.
            return@withLock sessionNotFound(request.sessionId)
        }
        if (!snapshot.isRecoverable) {
            return@withLock invalidTransition(
                sessionId = snapshot.sessionId,
                debugMessage = "Cannot resume a session with status ${snapshot.status}.",
            )
        }

        val now = clock.now()
        persist(
            snapshot = snapshot.copy(
                status = SessionStatus.ACTIVE,
                updatedAt = now,
                lastInteractionAt = now,
            ),
            eventType = OrchestratorEventType.SESSION_RESUMED,
            now = now,
        )
    }

    override suspend fun close(sessionId: SessionId): OrchestratorResult<Unit> = mutex.withLock {
        val snapshot = when (val loaded = loadSnapshot(sessionId)) {
            is OrchestratorResult.Success -> loaded.value
            is OrchestratorResult.Failure -> return@withLock OrchestratorResult.Failure(loaded.error)
        }
        if (snapshot.status == SessionStatus.CLOSED) {
            return@withLock OrchestratorResult.Success(Unit)
        }

        val now = clock.now()
        when (
            val persisted = persist(
                snapshot = snapshot.copy(
                    status = SessionStatus.CLOSED,
                    updatedAt = now,
                    lastInteractionAt = now,
                ),
                eventType = OrchestratorEventType.SESSION_CLOSED,
                now = now,
            )
        ) {
            is OrchestratorResult.Success -> OrchestratorResult.Success(Unit)
            is OrchestratorResult.Failure -> OrchestratorResult.Failure(persisted.error)
        }
    }

    override suspend fun save(snapshot: SessionSnapshot): OrchestratorResult<SessionSnapshot> = mutex.withLock {
        persist(snapshot, OrchestratorEventType.SESSION_SAVED, clock.now())
    }

    override suspend fun update(
        sessionId: SessionId,
        transform: (SessionSnapshot) -> SessionSnapshot,
    ): OrchestratorResult<SessionSnapshot> = mutex.withLock {
        val current = when (val loaded = loadSnapshot(sessionId)) {
            is OrchestratorResult.Success -> loaded.value
            is OrchestratorResult.Failure -> return@withLock loaded
        }
        if (current.status == SessionStatus.CLOSED) {
            return@withLock invalidTransition(
                sessionId = sessionId,
                debugMessage = "Cannot update a closed session.",
            )
        }

        val transformed = transform(current)
        if (transformed.sessionId != current.sessionId || transformed.studentId != current.studentId) {
            return@withLock OrchestratorResult.Failure(
                OrchestratorError(
                    code = OrchestratorErrorCode.INVALID_REQUEST,
                    recoverable = false,
                    userMessageKey = "error.invalid_request",
                    recommendedAction = RecoveryAction.NONE,
                    debugMessage = "A session update cannot change session or student identifiers.",
                ),
            )
        }
        if (transformed.status != current.status) {
            return@withLock OrchestratorResult.Failure(
                OrchestratorError(
                    code = OrchestratorErrorCode.INVALID_REQUEST,
                    recoverable = false,
                    userMessageKey = "error.invalid_request",
                    recommendedAction = RecoveryAction.NONE,
                    debugMessage = "Status changes must use pause, resume or close.",
                ),
            )
        }

        val now = clock.now()
        persist(
            snapshot = transformed.copy(updatedAt = now, lastInteractionAt = now),
            eventType = OrchestratorEventType.SESSION_SAVED,
            now = now,
        )
    }

    override suspend fun appendTurns(
        sessionId: SessionId,
        turns: List<ConversationTurn>,
    ): OrchestratorResult<SessionSnapshot> {
        if (turns.isEmpty()) {
            return invalidRequest("At least one conversation turn is required.")
        }
        return update(sessionId) { snapshot ->
            snapshot.copy(recentTurns = snapshot.recentTurns + turns)
        }
    }

    override suspend fun applyLessonProgress(
        sessionId: SessionId,
        progress: LessonProgress,
    ): OrchestratorResult<SessionSnapshot> = update(sessionId) { snapshot ->
        snapshot.copy(
            lessonProgress = progress,
            currentLessonId = progress.lessonId,
            currentActivityId = progress.currentActivityId,
        )
    }

    override suspend fun applyLearningState(
        sessionId: SessionId,
        state: LearningState,
    ): OrchestratorResult<SessionSnapshot> = update(sessionId) { snapshot ->
        snapshot.copy(learningState = state)
    }

    override suspend fun recordEvaluation(
        sessionId: SessionId,
        evaluation: AnswerEvaluation,
        decision: PedagogicalDecision,
    ): OrchestratorResult<SessionSnapshot> = update(sessionId) { snapshot ->
        snapshot.copy(
            learningState = learningStateUpdater.apply(
                current = snapshot.learningState,
                evaluation = evaluation,
                decision = decision,
            ),
        )
    }

    override suspend fun applyBoardActions(
        sessionId: SessionId,
        actions: List<BoardAction>,
    ): OrchestratorResult<SessionSnapshot> = update(sessionId) { snapshot ->
        snapshot.copy(lastBoardActions = actions)
    }

    private suspend fun loadSnapshot(sessionId: SessionId): OrchestratorResult<SessionSnapshot> {
        cache[sessionId]?.let { snapshot -> return OrchestratorResult.Success(snapshot) }

        val result = try {
            store.find(sessionId)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Throwable) {
            return persistenceFailure(
                debugMessage = "Could not read session ${sessionId.value}: ${failure.message}",
            )
        }
        return when (result) {
            is OrchestratorResult.Success -> {
                validateStored(result.value)?.let { failure -> return failure }
                cache(result.value)
                OrchestratorResult.Success(result.value)
            }

            is OrchestratorResult.Failure -> result
        }
    }

    private suspend fun persist(
        snapshot: SessionSnapshot,
        eventType: OrchestratorEventType,
        now: Instant,
    ): OrchestratorResult<SessionSnapshot> {
        val stamped = snapshot.copy(updatedAt = now)
        val compacted = when (val result = compactor.compactToFit(stamped, snapshotSizer)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> {
                logger?.warn(result.error.code, result.error.debugMessage ?: "Snapshot compaction failed.")
                return result
            }
        }
        val saved = try {
            store.save(compacted)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Throwable) {
            val message = "Could not save session ${compacted.sessionId.value}: ${failure.message}"
            logger?.warn(OrchestratorErrorCode.PERSISTENCE_FAILED, message)
            return persistenceFailure(debugMessage = message)
        }
        if (saved is OrchestratorResult.Failure) {
            logger?.warn(saved.error.code, saved.error.debugMessage ?: "Session save failed.")
            return OrchestratorResult.Failure(saved.error)
        }

        cache(compacted)
        log(eventType, compacted, now)
        return OrchestratorResult.Success(compacted)
    }

    private suspend fun resolveGrade(
        requested: GradeLevel?,
        request: CreateSessionRequest,
    ): OrchestratorResult<GradeLevel> {
        if (requested != null) return OrchestratorResult.Success(requested)
        val profiles = profileStore
            ?: return invalidRequest(
                "A grade is required when no learner profile store is configured.",
            )

        val profile = try {
            profiles.get(request.studentId)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Throwable) {
            return persistenceFailure(
                debugMessage = "Could not read learner profile: ${failure.message}",
            )
        }
        return when (profile) {
            is OrchestratorResult.Success -> {
                val value = profile.value
                    ?: return invalidRequest(
                        "No learner profile is available to resolve the grade.",
                    )
                OrchestratorResult.Success(value.grade)
            }

            is OrchestratorResult.Failure -> OrchestratorResult.Failure(profile.error)
        }
    }

    private fun validateStored(snapshot: SessionSnapshot): OrchestratorResult<SessionSnapshot>? {
        if (snapshot.schemaVersion == SessionSnapshot.CURRENT_SCHEMA_VERSION) return null
        return persistenceFailure(
            debugMessage = "Unsupported stored session schema ${snapshot.schemaVersion}, expected " +
                "${SessionSnapshot.CURRENT_SCHEMA_VERSION}.",
        )
    }

    private fun cache(snapshot: SessionSnapshot) {
        cache.remove(snapshot.sessionId)
        cache[snapshot.sessionId] = snapshot
        while (cache.size > MAX_CACHED_SESSIONS) {
            val oldest = cache.keys.first()
            cache.remove(oldest)
        }
    }

    private fun log(
        type: OrchestratorEventType,
        snapshot: SessionSnapshot,
        now: Instant,
    ) {
        val destination = logger ?: return
        destination.log(
            OrchestratorEvent(
                eventId = idGenerator.newId("event"),
                type = type,
                sessionId = snapshot.sessionId,
                occurredAt = now,
                attributes = mapOf(
                    "status" to snapshot.status.name,
                    "schemaVersion" to snapshot.schemaVersion.toString(),
                    "turns" to snapshot.recentTurns.size.toString(),
                ),
            ),
        )
    }

    private fun invalidRequest(message: String): OrchestratorResult<Nothing> = OrchestratorResult.Failure(
        OrchestratorError(
            code = OrchestratorErrorCode.INVALID_REQUEST,
            recoverable = false,
            userMessageKey = "error.invalid_request",
            recommendedAction = RecoveryAction.NONE,
            debugMessage = message,
        ),
    )

    private fun invalidTransition(
        sessionId: SessionId,
        debugMessage: String,
    ): OrchestratorResult<Nothing> = OrchestratorResult.Failure(
        OrchestratorError(
            code = OrchestratorErrorCode.INVALID_REQUEST,
            recoverable = true,
            userMessageKey = "error.session_not_recoverable",
            recommendedAction = RecoveryAction.CREATE_NEW_SESSION,
            debugMessage = debugMessage,
        ),
    )

    private fun sessionNotFound(sessionId: SessionId): OrchestratorResult<Nothing> = OrchestratorResult.Failure(
        OrchestratorError(
            code = OrchestratorErrorCode.SESSION_NOT_FOUND,
            recoverable = true,
            userMessageKey = "error.session_not_found",
            recommendedAction = RecoveryAction.CREATE_NEW_SESSION,
            debugMessage = "Session not found for this student: ${sessionId.value}",
        ),
    )

    private fun <T> persistenceFailure(
        debugMessage: String,
        recoverable: Boolean = true,
        recommendedAction: RecoveryAction = RecoveryAction.CREATE_NEW_SESSION,
    ): OrchestratorResult<T> = OrchestratorResult.Failure(
        OrchestratorError(
            code = OrchestratorErrorCode.PERSISTENCE_FAILED,
            recoverable = recoverable,
            userMessageKey = "error.persistence_failed",
            recommendedAction = recommendedAction,
            debugMessage = debugMessage,
        ),
    )

    private companion object {
        const val MAX_CACHED_SESSIONS = 8
    }
}

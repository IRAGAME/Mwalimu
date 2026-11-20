package bi.mwalimu.orchestrator.runtime

import bi.mwalimu.orchestrator.api.BlackboardApi
import bi.mwalimu.orchestrator.api.ConversationApi
import bi.mwalimu.orchestrator.api.ExerciseApi
import bi.mwalimu.orchestrator.api.LearningApi
import bi.mwalimu.orchestrator.api.MwalimuOrchestrator
import bi.mwalimu.orchestrator.api.SessionApi
import bi.mwalimu.orchestrator.core.ai.AiGateway
import bi.mwalimu.orchestrator.core.ai.CoroutineAiGateway
import bi.mwalimu.orchestrator.core.board.BlackboardController
import bi.mwalimu.orchestrator.core.board.DeterministicBlackboardController
import bi.mwalimu.orchestrator.core.context.BudgetedContextManager
import bi.mwalimu.orchestrator.core.context.ContextManager
import bi.mwalimu.orchestrator.core.input.DeterministicInputProcessor
import bi.mwalimu.orchestrator.core.input.InputProcessor
import bi.mwalimu.orchestrator.core.intent.DeterministicIntentManager
import bi.mwalimu.orchestrator.core.intent.IntentManager
import bi.mwalimu.orchestrator.core.lesson.DeterministicLessonFlowManager
import bi.mwalimu.orchestrator.core.lesson.LessonFlowManager
import bi.mwalimu.orchestrator.core.pedagogy.DeterministicExerciseEvaluator
import bi.mwalimu.orchestrator.core.pedagogy.DeterministicPedagogicalController
import bi.mwalimu.orchestrator.core.pedagogy.ExerciseEvaluationTags
import bi.mwalimu.orchestrator.core.pedagogy.ExerciseEvaluator
import bi.mwalimu.orchestrator.core.pedagogy.PedagogicalController
import bi.mwalimu.orchestrator.core.pedagogy.PedagogicalRequest
import bi.mwalimu.orchestrator.core.prompt.PromptBuilder
import bi.mwalimu.orchestrator.core.prompt.VersionedPromptBuilder
import bi.mwalimu.orchestrator.core.retrieval.EducationCoreRetrievalManager
import bi.mwalimu.orchestrator.core.retrieval.RetrievalManager
import bi.mwalimu.orchestrator.core.session.DeterministicSessionManager
import bi.mwalimu.orchestrator.core.session.SessionLearningStateUpdater
import bi.mwalimu.orchestrator.core.session.SessionManager
import bi.mwalimu.orchestrator.core.validation.DeterministicResponseValidator
import bi.mwalimu.orchestrator.core.validation.JsonTutorDraftParser
import bi.mwalimu.orchestrator.core.validation.ResponseValidator
import bi.mwalimu.orchestrator.core.validation.TutorDraftParser
import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.event.OrchestratorEvent
import bi.mwalimu.orchestrator.event.OrchestratorEventType
import bi.mwalimu.orchestrator.model.ActivityCompletionRequest
import bi.mwalimu.orchestrator.model.ActivityId
import bi.mwalimu.orchestrator.model.ActivityResult
import bi.mwalimu.orchestrator.model.AnswerEvaluation
import bi.mwalimu.orchestrator.model.BoardAction
import bi.mwalimu.orchestrator.model.BoardActionId
import bi.mwalimu.orchestrator.model.BoardActionSource
import bi.mwalimu.orchestrator.model.BoardState
import bi.mwalimu.orchestrator.model.BoardTextStyle
import bi.mwalimu.orchestrator.model.CompetencyId
import bi.mwalimu.orchestrator.model.CompetencyMastery
import bi.mwalimu.orchestrator.model.ConversationRole
import bi.mwalimu.orchestrator.model.ConversationTurn
import bi.mwalimu.orchestrator.model.Citation
import bi.mwalimu.orchestrator.model.CorrectionRequest
import bi.mwalimu.orchestrator.model.CreateSessionRequest
import bi.mwalimu.orchestrator.model.CurriculumSearchResult
import bi.mwalimu.orchestrator.model.EvidenceBundle
import bi.mwalimu.orchestrator.model.EvidencePassage
import bi.mwalimu.orchestrator.model.Exercise
import bi.mwalimu.orchestrator.model.ExerciseId
import bi.mwalimu.orchestrator.model.ExerciseNextAction
import bi.mwalimu.orchestrator.model.ExerciseResult
import bi.mwalimu.orchestrator.model.ExerciseStartResult
import bi.mwalimu.orchestrator.model.ExpectedInput
import bi.mwalimu.orchestrator.model.ExplainRequest
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.model.GradeLevel
import bi.mwalimu.orchestrator.model.HintRequest
import bi.mwalimu.orchestrator.model.InputId
import bi.mwalimu.orchestrator.model.InputType
import bi.mwalimu.orchestrator.model.IntentResult
import bi.mwalimu.orchestrator.model.IntentSource
import bi.mwalimu.orchestrator.model.IntentType
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.LearnerProfile
import bi.mwalimu.orchestrator.model.LearningState
import bi.mwalimu.orchestrator.model.Lesson
import bi.mwalimu.orchestrator.model.LessonActivityType
import bi.mwalimu.orchestrator.model.LessonId
import bi.mwalimu.orchestrator.model.LessonPlan
import bi.mwalimu.orchestrator.model.LessonProgress
import bi.mwalimu.orchestrator.model.LessonStartResult
import bi.mwalimu.orchestrator.model.LessonStatus
import bi.mwalimu.orchestrator.model.NormalizedInput
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.PassageId
import bi.mwalimu.orchestrator.model.PedagogicalDecision
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.PlannedActivity
import bi.mwalimu.orchestrator.model.PromptMessage
import bi.mwalimu.orchestrator.model.PromptRole
import bi.mwalimu.orchestrator.model.Provenance
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.model.ResumeSessionRequest
import bi.mwalimu.orchestrator.model.ResourceId
import bi.mwalimu.orchestrator.model.SessionId
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.SessionStatus
import bi.mwalimu.orchestrator.model.SimplifyRequest
import bi.mwalimu.orchestrator.model.StartExerciseRequest
import bi.mwalimu.orchestrator.model.StartLessonRequest
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.model.StudentInput
import bi.mwalimu.orchestrator.model.SubmitAnswerRequest
import bi.mwalimu.orchestrator.model.TutorDraft
import bi.mwalimu.orchestrator.model.TutorDraftContract
import bi.mwalimu.orchestrator.model.TutorTurn
import bi.mwalimu.orchestrator.model.TutorWarning
import bi.mwalimu.orchestrator.model.TurnContext
import bi.mwalimu.orchestrator.model.TurnId
import bi.mwalimu.orchestrator.model.ValidatedResponse
import bi.mwalimu.orchestrator.model.ValidationAction
import bi.mwalimu.orchestrator.model.ValidationReport
import bi.mwalimu.orchestrator.model.ValidationStatus
import bi.mwalimu.orchestrator.spi.AiEnginePort
import bi.mwalimu.orchestrator.spi.Clock
import bi.mwalimu.orchestrator.spi.EducationCorePort
import bi.mwalimu.orchestrator.spi.IdGenerator
import bi.mwalimu.orchestrator.spi.LearnerProfileStorePort
import bi.mwalimu.orchestrator.spi.OrchestratorLogger
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.time.Instant
import java.util.Locale

/**
 * Assemblage concret de la façade MWALIMU.
 *
 * Le noyau reste pur : cette classe câble les ports, les composants
 * déterministes et la persistance. Le LLM est appelé uniquement derrière
 * [AiEnginePort] et sa sortie traverse toujours le validateur.
 *
 * Un tour ne réussit que si la décision pédagogique et la réponse validée sont
 * persistées. En cas d'AI Engine indisponible, la réponse de secours reprend
 * un extrait de source déjà validé, sans génération libre.
 */
class DefaultMwalimuOrchestrator(
    private val educationCore: EducationCorePort,
    private val aiEngine: AiEnginePort,
    private val sessionManager: SessionManager,
    private val profileStore: LearnerProfileStorePort,
    private val clock: Clock,
    private val idGenerator: IdGenerator,
    private val config: OrchestratorConfig = OrchestratorConfig(),
    private val logger: OrchestratorLogger? = null,
    private val inputProcessor: InputProcessor = DeterministicInputProcessor(),
    private val intentManager: IntentManager = DeterministicIntentManager(config),
    private val contextManager: ContextManager = BudgetedContextManager(config),
    private val retrievalManager: RetrievalManager = EducationCoreRetrievalManager(educationCore, config),
    private val pedagogicalController: PedagogicalController = DeterministicPedagogicalController(),
    private val promptBuilder: PromptBuilder = VersionedPromptBuilder(config),
    private val aiGateway: AiGateway = CoroutineAiGateway(
        aiEngine = aiEngine,
        timeoutMillis = config.aiTimeoutMillis,
        maxAttempts = config.maxValidationRetries.coerceAtLeast(0) + 1,
    ),
    private val draftParser: TutorDraftParser = JsonTutorDraftParser(),
    private val responseValidator: ResponseValidator = DeterministicResponseValidator(
        maxAttempts = config.maxValidationRetries.coerceAtLeast(0) + 1,
        allowedValidationStatuses = if (config.allowReconstructedContent) {
            setOf(ValidationStatus.VALIDATED, ValidationStatus.RECONSTRUCTED)
        } else {
            setOf(ValidationStatus.VALIDATED)
        },
    ),
    private val blackboardController: BlackboardController = DeterministicBlackboardController(
        idGenerator = idGenerator,
        clock = clock,
        config = config,
    ),
    private val lessonFlowManager: LessonFlowManager = DeterministicLessonFlowManager(),
    private val exerciseEvaluator: ExerciseEvaluator = DeterministicExerciseEvaluator(),
) : MwalimuOrchestrator {

    private val learningStateUpdater = SessionLearningStateUpdater(config)
    private val eventFlow = MutableSharedFlow<OrchestratorEvent>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val allowedValidationStatuses: Set<ValidationStatus> =
        if (config.allowReconstructedContent) {
            setOf(ValidationStatus.VALIDATED, ValidationStatus.RECONSTRUCTED)
        } else {
            setOf(ValidationStatus.VALIDATED)
        }

    override val conversation: ConversationApi = object : ConversationApi {
        override suspend fun process(input: StudentInput): OrchestratorResult<TutorTurn> =
            processInternal(input)

        override suspend fun explain(request: ExplainRequest): OrchestratorResult<TutorTurn> =
            derivedConversation(
                studentId = request.studentId,
                sessionId = request.sessionId,
                language = request.language,
                content = "Explique-moi : ${request.concept}",
            )

        override suspend fun simplify(request: SimplifyRequest): OrchestratorResult<TutorTurn> =
            derivedConversation(
                studentId = request.studentId,
                sessionId = request.sessionId,
                language = request.language,
                content = request.originalExplanation?.let { explanation ->
                    "Simplifie cette explication : $explanation"
                } ?: "Peux-tu simplifier ton explication ?",
            )

        override suspend fun requestHint(request: HintRequest): OrchestratorResult<TutorTurn> {
            val exercise = request.exerciseId?.let { exerciseId ->
                when (val result = educationCore.getExercise(exerciseId)) {
                    is OrchestratorResult.Success -> result.value
                    is OrchestratorResult.Failure -> return result
                }
            }
            return derivedConversation(
                studentId = request.studentId,
                sessionId = request.sessionId,
                language = request.language,
                content = if (exercise == null) {
                    "Donne-moi un indice."
                } else {
                    "Donne-moi un indice pour cet exercice."
                },
                exerciseOverride = exercise,
            )
        }
    }

    override val learning: LearningApi = object : LearningApi {
        override suspend fun startLesson(
            request: StartLessonRequest,
        ): OrchestratorResult<LessonStartResult> = startLessonInternal(request)

        override suspend fun continueLesson(sessionId: SessionId): OrchestratorResult<TutorTurn> =
            continueLessonInternal(sessionId)

        override suspend fun getLearningState(
            sessionId: SessionId,
        ): OrchestratorResult<LearningState> = when (val loaded = sessionManager.getSession(sessionId)) {
            is OrchestratorResult.Success -> OrchestratorResult.Success(loaded.value.learningState)
            is OrchestratorResult.Failure -> loaded
        }

        override suspend fun completeActivity(
            request: ActivityCompletionRequest,
        ): OrchestratorResult<ActivityResult> = completeActivityInternal(request)
    }

    override val exercises: ExerciseApi = object : ExerciseApi {
        override suspend fun startExercise(
            request: StartExerciseRequest,
        ): OrchestratorResult<ExerciseStartResult> = startExerciseInternal(request)

        override suspend fun submitAnswer(
            request: SubmitAnswerRequest,
        ): OrchestratorResult<ExerciseResult> = submitAnswerInternal(request)

        override suspend fun requestCorrection(
            request: CorrectionRequest,
        ): OrchestratorResult<TutorTurn> = correctionInternal(request)
    }

    override val sessions: SessionApi = object : SessionApi {
        override suspend fun create(
            request: CreateSessionRequest,
        ): OrchestratorResult<SessionSnapshot> = sessionManager.create(request)

        override suspend fun getSession(sessionId: SessionId): OrchestratorResult<SessionSnapshot> =
            sessionManager.getSession(sessionId)

        override suspend fun latestSession(
            studentId: StudentId,
        ): OrchestratorResult<SessionSnapshot?> = sessionManager.latestSession(studentId)

        override suspend fun pause(sessionId: SessionId): OrchestratorResult<SessionSnapshot> =
            sessionManager.pause(sessionId)

        override suspend fun resume(
            request: ResumeSessionRequest,
        ): OrchestratorResult<SessionSnapshot> = sessionManager.resume(request)

        override suspend fun close(sessionId: SessionId): OrchestratorResult<Unit> =
            sessionManager.close(sessionId)
    }

    override val blackboard: BlackboardApi = object : BlackboardApi {
        override suspend fun getBoardState(sessionId: SessionId): OrchestratorResult<BoardState> =
            boardState(sessionId)

        override suspend fun getBoardActions(
            sessionId: SessionId,
        ): OrchestratorResult<List<BoardAction>> = when (val loaded = sessionManager.getSession(sessionId)) {
            is OrchestratorResult.Success -> OrchestratorResult.Success(loaded.value.lastBoardActions)
            is OrchestratorResult.Failure -> loaded
        }

        override suspend fun clearBoard(sessionId: SessionId): OrchestratorResult<BoardState> {
            val updated = when (
                val result = sessionManager.update(sessionId) { snapshot ->
                    snapshot.copy(lastBoardActions = emptyList())
                }
            ) {
                is OrchestratorResult.Success -> result.value
                is OrchestratorResult.Failure -> return result
            }
            return OrchestratorResult.Success(
                BoardState(
                    sessionId = sessionId,
                    actions = emptyList(),
                    updatedAt = updated.updatedAt,
                ),
            )
        }
    }

    override fun events(): Flow<OrchestratorEvent> = eventFlow.asSharedFlow()

    // ---------------------------------------------------------------------
    // Conversation
    // ---------------------------------------------------------------------

    private suspend fun processInternal(
        input: StudentInput,
        exerciseOverride: Exercise? = null,
    ): OrchestratorResult<TutorTurn> {
        val session = when (val loaded = ownedSession(input.sessionId, input.studentId)) {
            is OrchestratorResult.Success -> loaded.value
            is OrchestratorResult.Failure -> return loaded
        }
        activeSessionFailure(session)?.let { return it }

        val normalized = when (val result = inputProcessor.process(input)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        emit(
            type = OrchestratorEventType.INPUT_NORMALIZED,
            sessionId = session.sessionId,
            attributes = mapOf(
                "type" to input.type.name,
                "tokens" to normalized.estimatedTokens.toString(),
            ),
        )

        val intent = when (val result = intentManager.detect(normalized, session)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        emit(
            type = OrchestratorEventType.INTENT_DETECTED,
            sessionId = session.sessionId,
            attributes = mapOf(
                "intent" to intent.intent.name,
                "confidence" to intent.confidence.toString(),
            ),
        )

        if (intent.intent == IntentType.SUBMIT_ANSWER) {
            val exercise = exerciseOverride
                ?: session.currentExerciseId?.let { exerciseId ->
                    when (val result = educationCore.getExercise(exerciseId)) {
                        is OrchestratorResult.Success -> result.value
                        is OrchestratorResult.Failure -> return result
                    }
                }
                ?: return runtimeFailure(
                    code = OrchestratorErrorCode.INVALID_REQUEST,
                    debugMessage = "SUBMIT_ANSWER received without an active exercise.",
                    recommendedAction = RecoveryAction.ASK_CLARIFICATION,
                )
            val profile = loadProfile(session)
            val answerResult = executeAnswer(
                session = session,
                exercise = exercise,
                answer = input.content,
                language = input.language,
                normalized = normalized,
                intent = intent,
                profile = profile,
            )
            return when (answerResult) {
                is OrchestratorResult.Success -> {
                    val feedback = answerResult.value.feedback
                    if (feedback == null) {
                        runtimeFailure(
                            code = OrchestratorErrorCode.INTERNAL_ERROR,
                            debugMessage = "Exercise feedback turn is missing.",
                        )
                    } else {
                        OrchestratorResult.Success(feedback)
                    }
                }
                is OrchestratorResult.Failure -> answerResult
            }
        }

        val profile = loadProfile(session)
        val lesson = loadLessonOrNull(session)
        val context = when (
            val result = contextManager.build(
                input = normalized,
                intent = intent,
                profile = profile,
                session = session,
                lesson = lesson,
            )
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        emit(
            type = OrchestratorEventType.CONTEXT_BUILT,
            sessionId = session.sessionId,
            attributes = mapOf("tokens" to context.estimatedTokensUsed.toString()),
        )

        val evidence = withExerciseEvidence(
            evidence = retrieveEvidence(context),
            exercise = exerciseOverride,
            language = normalized.language,
        )
        val decision = when (
            val result = pedagogicalController.decide(
                PedagogicalRequest(
                    context = context,
                    exercise = exerciseOverride,
                ),
            )
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        emitPedagogicalDecision(session.sessionId, decision)

        val turn = when (
            val result = generateTutorTurn(
                session = session,
                lesson = lesson,
                context = context,
                evidence = evidence,
                decision = decision,
            )
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }

        val updated = when (
            val result = sessionManager.update(session.sessionId) { current ->
                current.copy(
                    recentTurns = current.recentTurns + input.toConversationTurn(intent.intent) +
                        turn.toConversationTurn(),
                    lastBoardActions = turn.boardActions,
                )
            }
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        emit(
            type = OrchestratorEventType.SESSION_SAVED,
            sessionId = updated.sessionId,
            attributes = mapOf("turns" to updated.recentTurns.size.toString()),
        )
        return OrchestratorResult.Success(turn)
    }

    private suspend fun derivedConversation(
        studentId: StudentId,
        sessionId: SessionId,
        language: LanguageCode,
        content: String,
        exerciseOverride: Exercise? = null,
    ): OrchestratorResult<TutorTurn> {
        val input = StudentInput(
            inputId = InputId(idGenerator.newId("input")),
            studentId = studentId,
            sessionId = sessionId,
            type = InputType.TEXT,
            content = content,
            language = language,
            timestamp = clock.now(),
            metadata = mapOf("source" to "derived_api"),
        )
        return processInternal(input, exerciseOverride)
    }

    private fun StudentInput.toConversationTurn(intent: IntentType): ConversationTurn =
        ConversationTurn(
            turnId = TurnId(idGenerator.newId("turn")),
            role = ConversationRole.STUDENT,
            text = content,
            intent = intent,
            occurredAt = timestamp,
        )

    private fun TutorTurn.toConversationTurn(): ConversationTurn = ConversationTurn(
        turnId = turnId,
        role = ConversationRole.TUTOR,
        text = assistantText,
        occurredAt = generatedAt,
    )

    // ---------------------------------------------------------------------
    // Lesson flow
    // ---------------------------------------------------------------------

    private suspend fun startLessonInternal(
        request: StartLessonRequest,
    ): OrchestratorResult<LessonStartResult> {
        val session = when (val loaded = ownedSession(request.studentId)) {
            is OrchestratorResult.Success -> loaded.value
            is OrchestratorResult.Failure -> return loaded
        }
        activeSessionFailure(session)?.let { return it }

        val lesson = when (val result = educationCore.getLesson(request.lessonId, request.language)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        ensureContentAllowed(lesson.validationStatus)?.let { return it }
        val requestedObjectiveId = request.objectiveId
        if (requestedObjectiveId != null &&
            lesson.objectives.none { objective -> objective.objectiveId == requestedObjectiveId }
        ) {
            return runtimeFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "Objective ${requestedObjectiveId.value} does not belong to lesson ${lesson.lessonId.value}.",
                recommendedAction = RecoveryAction.ASK_CLARIFICATION,
            )
        }
        val plan = when (val result = educationCore.getLessonPlan(request.lessonId, request.language)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        val flow = when (
            val result = lessonFlowManager.start(
                lesson = lesson,
                plan = plan,
                now = clock.now(),
            )
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        val turn = buildLessonTurn(
            session = session,
            lesson = lesson,
            activity = flow.currentActivity,
            nextActivity = flow.nextActivity,
        )
        val targetObjective = requestedObjectiveId ?: lesson.objectives.firstOrNull()?.objectiveId
        val targetCompetency = lesson.objectives
            .firstOrNull { objective -> objective.objectiveId == targetObjective }
            ?.competencyId
            ?: lesson.objectives.firstOrNull()?.competencyId
        val updated = when (
            val result = sessionManager.update(session.sessionId) { current ->
                current.copy(
                    currentModuleId = lesson.moduleId,
                    currentLessonId = lesson.lessonId,
                    currentActivityId = flow.currentActivity?.activityId,
                    currentExerciseId = null,
                    lessonProgress = flow.progress,
                    learningState = current.learningState.copy(
                        targetCompetencyId = targetCompetency,
                        targetObjectiveId = targetObjective,
                        attempts = 0,
                        lastAnswer = null,
                        nextAction = PedagogicalStrategy.EXPLAIN,
                    ),
                    recentTurns = current.recentTurns + turn.toConversationTurn(),
                    lastBoardActions = turn.boardActions,
                )
            }
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        return OrchestratorResult.Success(
            LessonStartResult(
                session = updated,
                lesson = lesson,
                plan = plan,
                turn = turn,
            ),
        )
    }

    private suspend fun continueLessonInternal(sessionId: SessionId): OrchestratorResult<TutorTurn> {
        val session = when (val loaded = sessionManager.getSession(sessionId)) {
            is OrchestratorResult.Success -> loaded.value
            is OrchestratorResult.Failure -> return loaded
        }
        activeSessionFailure(session)?.let { return it }
        val lessonId = session.currentLessonId
            ?: return runtimeFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "No lesson is active in session ${sessionId.value}.",
                recommendedAction = RecoveryAction.ASK_CLARIFICATION,
            )
        val lesson = when (val result = educationCore.getLesson(lessonId, session.language)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        ensureContentAllowed(lesson.validationStatus)?.let { return it }
        val plan = when (val result = educationCore.getLessonPlan(lessonId, session.language)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        var progress = session.lessonProgress
        if (progress == null || progress.lessonId != lessonId) {
            return startLessonInternal(
                StartLessonRequest(
                    studentId = session.studentId,
                    lessonId = lessonId,
                    language = session.language,
                ),
            ).let { result ->
                when (result) {
                    is OrchestratorResult.Success -> OrchestratorResult.Success(result.value.turn)
                    is OrchestratorResult.Failure -> result
                }
            }
        }

        var activity = lessonFlowManager.currentActivity(plan, progress)
        if (activity == null && progress.status != LessonStatus.COMPLETED) {
            val next = lessonFlowManager.nextActivity(plan, progress)
            if (next != null) {
                progress = progress.copy(currentActivityId = next.activityId, updatedAt = clock.now())
                activity = next
            }
        }
        val next = if (activity == null) null else lessonFlowManager.nextActivity(plan, progress)
        val turn = buildLessonTurn(
            session = session,
            lesson = lesson,
            activity = activity,
            nextActivity = next,
            completed = activity == null,
        )
        val updated = when (
            val result = sessionManager.update(session.sessionId) { current ->
                current.copy(
                    currentLessonId = lesson.lessonId,
                    currentActivityId = activity?.activityId ?: progress.currentActivityId,
                    lessonProgress = progress,
                    recentTurns = current.recentTurns + turn.toConversationTurn(),
                    lastBoardActions = turn.boardActions,
                )
            }
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> result
        }
        if (updated is OrchestratorResult.Failure) return updated
        return OrchestratorResult.Success(turn)
    }

    private suspend fun completeActivityInternal(
        request: ActivityCompletionRequest,
    ): OrchestratorResult<ActivityResult> {
        val session = when (val loaded = sessionManager.getSession(request.sessionId)) {
            is OrchestratorResult.Success -> loaded.value
            is OrchestratorResult.Failure -> return loaded
        }
        activeSessionFailure(session)?.let { return it }
        val lessonId = session.currentLessonId
            ?: return runtimeFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "No lesson is active in session ${request.sessionId.value}.",
                recommendedAction = RecoveryAction.ASK_CLARIFICATION,
            )
        val progress = session.lessonProgress
            ?: return runtimeFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "No lesson progress exists for session ${request.sessionId.value}.",
                recommendedAction = RecoveryAction.ASK_CLARIFICATION,
            )
        val plan = when (val result = educationCore.getLessonPlan(lessonId, session.language)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        val flow = when (
            val result = lessonFlowManager.advance(
                plan = plan,
                progress = progress,
                completedActivityId = request.activityId,
                now = clock.now(),
            )
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        val updated = when (
            val result = sessionManager.update(session.sessionId) { current ->
                current.copy(
                    currentActivityId = flow.currentActivity?.activityId,
                    currentExerciseId = null,
                    lessonProgress = flow.progress,
                )
            }
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        return OrchestratorResult.Success(
            ActivityResult(
                session = updated,
                activityId = request.activityId,
                nextActivityId = flow.currentActivity?.activityId,
                lessonCompleted = flow.lessonCompleted,
            ),
        )
    }

    // ---------------------------------------------------------------------
    // Exercises
    // ---------------------------------------------------------------------

    private suspend fun startExerciseInternal(
        request: StartExerciseRequest,
    ): OrchestratorResult<ExerciseStartResult> {
        val session = when (val loaded = sessionManager.getSession(request.sessionId)) {
            is OrchestratorResult.Success -> loaded.value
            is OrchestratorResult.Failure -> return loaded
        }
        activeSessionFailure(session)?.let { return it }
        val lessonId = request.lessonId ?: session.currentLessonId
            ?: return runtimeFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "No lesson is available to start an exercise.",
                recommendedAction = RecoveryAction.ASK_CLARIFICATION,
            )
        val lesson = when (val result = educationCore.getLesson(lessonId, request.language)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        ensureContentAllowed(lesson.validationStatus)?.let { return it }
        val plan = when (val result = educationCore.getLessonPlan(lessonId, request.language)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        val exercise = when (
            val selected = selectExercise(
                session = session,
                plan = plan,
                language = request.language,
                competencyId = request.competencyId,
            )
        ) {
            is OrchestratorResult.Success -> selected.value
            is OrchestratorResult.Failure -> return selected
        }
        ensureContentAllowed(exercise.validationStatus)?.let { return it }
        val activity = plan.activities.firstOrNull { planned ->
            exercise.exerciseId in planned.exerciseIds
        }
        val activityId = exercise.activityId ?: activity?.activityId ?: session.currentActivityId
        val turn = buildExerciseTurn(session, lesson, exercise)
        val progress = session.lessonProgress
            ?.takeIf { current -> current.lessonId == lessonId }
            ?: LessonProgress(
                lessonId = lessonId,
                currentActivityId = activityId,
                completedActivityIds = emptyList(),
                status = LessonStatus.IN_PROGRESS,
                updatedAt = clock.now(),
            )
        val updated = when (
            val result = sessionManager.update(session.sessionId) { current ->
                current.copy(
                    currentModuleId = lesson.moduleId,
                    currentLessonId = lessonId,
                    currentActivityId = activityId,
                    currentExerciseId = exercise.exerciseId,
                    lessonProgress = progress.copy(
                        currentActivityId = activityId,
                        updatedAt = clock.now(),
                    ),
                    learningState = current.learningState.copy(
                        targetCompetencyId = exercise.competencyId,
                        targetObjectiveId = session.learningState.targetObjectiveId
                            ?: lesson.objectives.firstOrNull()?.objectiveId,
                        attempts = 0,
                        lastAnswer = null,
                        nextAction = PedagogicalStrategy.PRACTICE,
                    ),
                    recentTurns = current.recentTurns + turn.toConversationTurn(),
                    lastBoardActions = turn.boardActions,
                )
            }
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        return OrchestratorResult.Success(
            ExerciseStartResult(
                session = updated,
                exercise = exercise,
                turn = turn,
            ),
        )
    }

    private suspend fun submitAnswerInternal(
        request: SubmitAnswerRequest,
    ): OrchestratorResult<ExerciseResult> {
        val session = when (val loaded = sessionManager.getSession(request.sessionId)) {
            is OrchestratorResult.Success -> loaded.value
            is OrchestratorResult.Failure -> return loaded
        }
        activeSessionFailure(session)?.let { return it }
        if (session.currentExerciseId != request.exerciseId) {
            return runtimeFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "Exercise ${request.exerciseId.value} is not the active exercise.",
                recommendedAction = RecoveryAction.SHOW_GENERIC_MESSAGE,
            )
        }
        val exercise = when (val result = educationCore.getExercise(request.exerciseId)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        ensureContentAllowed(exercise.validationStatus)?.let { return it }
        val input = StudentInput(
            inputId = InputId(idGenerator.newId("input")),
            studentId = session.studentId,
            sessionId = session.sessionId,
            type = InputType.EXERCISE_ANSWER,
            content = request.answer,
            language = request.language,
            timestamp = clock.now(),
        )
        val normalized = when (val result = inputProcessor.process(input)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        val intent = IntentResult(
            intent = IntentType.SUBMIT_ANSWER,
            confidence = 1.0f,
            source = IntentSource.RULE,
        )
        return executeAnswer(
            session = session,
            exercise = exercise,
            answer = request.answer,
            language = request.language,
            normalized = normalized,
            intent = intent,
            profile = loadProfile(session),
        )
    }

    private suspend fun executeAnswer(
        session: SessionSnapshot,
        exercise: Exercise,
        answer: String,
        language: LanguageCode,
        normalized: NormalizedInput,
        intent: IntentResult,
        profile: LearnerProfile,
    ): OrchestratorResult<ExerciseResult> {
        val now = clock.now()
        val attemptNumber = nextAttemptNumber(session)
        val evaluation = exerciseEvaluator.evaluate(
            exercise = exercise,
            answer = answer,
            attemptNumber = attemptNumber,
            evaluatedAt = now,
        )
        val workingSession = session.copy(
            currentLessonId = exercise.lessonId,
            currentActivityId = exercise.activityId ?: session.currentActivityId,
            currentExerciseId = exercise.exerciseId,
        )
        val lesson = loadLessonOrNull(workingSession)
        val context = when (
            val result = contextManager.build(
                input = normalized,
                intent = intent,
                profile = profile,
                session = workingSession,
                lesson = lesson,
            )
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        val evidence = withExerciseEvidence(
            evidence = retrieveEvidence(context),
            exercise = exercise,
            language = language,
        )
        val decision = when (
            val result = pedagogicalController.decide(
                PedagogicalRequest(
                    context = context,
                    exercise = exercise,
                    answerEvaluation = evaluation,
                ),
            )
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        emitPedagogicalDecision(session.sessionId, decision)
        val turn = when (
            val result = generateTutorTurn(
                session = workingSession,
                lesson = lesson,
                context = context,
                evidence = evidence,
                decision = decision,
            )
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        val nextLearningState = learningStateUpdater.apply(
            current = session.learningState,
            evaluation = evaluation,
            decision = decision,
        )
        val progress = session.lessonProgress
            ?.takeIf { current -> current.lessonId == exercise.lessonId }
            ?: LessonProgress(
                lessonId = exercise.lessonId,
                currentActivityId = exercise.activityId,
                completedActivityIds = emptyList(),
                status = LessonStatus.IN_PROGRESS,
                updatedAt = now,
            )
        val studentTurn = ConversationTurn(
            turnId = TurnId(idGenerator.newId("turn")),
            role = ConversationRole.STUDENT,
            text = answer,
            intent = IntentType.SUBMIT_ANSWER,
            occurredAt = now,
        )
        val updated = when (
            val result = sessionManager.update(session.sessionId) { current ->
                current.copy(
                    currentLessonId = exercise.lessonId,
                    currentActivityId = exercise.activityId ?: current.currentActivityId,
                    currentExerciseId = exercise.exerciseId,
                    lessonProgress = progress.copy(
                        currentActivityId = exercise.activityId ?: progress.currentActivityId,
                        updatedAt = now,
                    ),
                    learningState = nextLearningState,
                    recentTurns = current.recentTurns + studentTurn + turn.toConversationTurn(),
                    lastBoardActions = turn.boardActions,
                )
            }
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        updateProfileAfterAnswer(
            profile = profile,
            exercise = exercise,
            evaluation = evaluation,
        )
        return OrchestratorResult.Success(
            ExerciseResult(
                session = updated,
                evaluation = evaluation,
                feedback = turn,
                nextAction = nextAction(evaluation),
            ),
        )
    }

    private suspend fun correctionInternal(
        request: CorrectionRequest,
    ): OrchestratorResult<TutorTurn> {
        val session = when (val loaded = sessionManager.getSession(request.sessionId)) {
            is OrchestratorResult.Success -> loaded.value
            is OrchestratorResult.Failure -> return loaded
        }
        activeSessionFailure(session)?.let { return it }
        val exercise = when (val result = educationCore.getExercise(request.exerciseId)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        ensureContentAllowed(exercise.validationStatus)?.let { return it }
        val content = buildString {
            append("Corrige cet exercice : ")
            append(exercise.prompt)
            if (!request.answer.isNullOrBlank()) {
                append(" Réponse de l'élève : ")
                append(request.answer)
            }
        }
        val input = StudentInput(
            inputId = InputId(idGenerator.newId("input")),
            studentId = session.studentId,
            sessionId = session.sessionId,
            type = InputType.TEXT,
            content = content,
            language = request.language,
            timestamp = clock.now(),
        )
        val normalized = when (val result = inputProcessor.process(input)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        val intent = IntentResult(
            intent = IntentType.REQUEST_CORRECTION,
            confidence = 1.0f,
            source = IntentSource.RULE,
        )
        val workingSession = session.copy(
            currentLessonId = exercise.lessonId,
            currentActivityId = exercise.activityId ?: session.currentActivityId,
            currentExerciseId = exercise.exerciseId,
        )
        val lesson = loadLessonOrNull(workingSession)
        val profile = loadProfile(session)
        val context = when (
            val result = contextManager.build(
                input = normalized,
                intent = intent,
                profile = profile,
                session = workingSession,
                lesson = lesson,
            )
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        val evidence = withExerciseEvidence(
            evidence = retrieveEvidence(context),
            exercise = exercise,
            language = request.language,
        )
        val decision = when (
            val result = pedagogicalController.decide(
                PedagogicalRequest(
                    context = context,
                    exercise = exercise,
                ),
            )
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        emitPedagogicalDecision(session.sessionId, decision)
        val turn = when (
            val result = generateTutorTurn(
                session = workingSession,
                lesson = lesson,
                context = context,
                evidence = evidence,
                decision = decision,
            )
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        val updated = when (
            val result = sessionManager.update(session.sessionId) { current ->
                current.copy(
                    currentLessonId = exercise.lessonId,
                    currentActivityId = exercise.activityId ?: current.currentActivityId,
                    currentExerciseId = exercise.exerciseId,
                    learningState = current.learningState.copy(
                        targetCompetencyId = exercise.competencyId,
                        nextAction = decision.strategy,
                    ),
                    recentTurns = current.recentTurns + turn.toConversationTurn(),
                    lastBoardActions = turn.boardActions,
                )
            }
        ) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        emit(
            type = OrchestratorEventType.SESSION_SAVED,
            sessionId = updated.sessionId,
            attributes = mapOf("turns" to updated.recentTurns.size.toString()),
        )
        return OrchestratorResult.Success(turn)
    }

    private suspend fun selectExercise(
        session: SessionSnapshot,
        plan: LessonPlan,
        language: LanguageCode,
        competencyId: CompetencyId?,
    ): OrchestratorResult<Exercise> {
        val ids = plan.activities
            .flatMap { activity -> activity.exerciseIds }
            .distinct()
        if (ids.isEmpty()) {
            return runtimeFailure(
                code = OrchestratorErrorCode.RESOURCE_NOT_FOUND,
                debugMessage = "Lesson plan ${plan.lessonId.value} contains no exercise.",
                recommendedAction = RecoveryAction.USE_CACHED_LESSON,
            )
        }
        val preferred = if (session.currentLessonId == plan.lessonId) {
            plan.activities
                .firstOrNull { activity -> activity.activityId == session.currentActivityId }
                ?.exerciseIds
                ?.firstOrNull()
        } else {
            null
        }
        val ordered = buildList {
            preferred?.let(::add)
            ids.forEach { id -> if (id !in this) add(id) }
        }
        var first: Exercise? = null
        for (id in ordered) {
            val exercise = when (val result = educationCore.getExercise(id)) {
                is OrchestratorResult.Success -> result.value
                is OrchestratorResult.Failure -> return result
            }
            if (first == null) first = exercise
            if (competencyId == null || exercise.competencyId == competencyId) {
                return OrchestratorResult.Success(exercise)
            }
        }
        return if (competencyId == null) {
            OrchestratorResult.Success(first!!)
        } else {
            runtimeFailure(
                code = OrchestratorErrorCode.RESOURCE_NOT_FOUND,
                debugMessage = "No exercise matches competency ${competencyId.value}.",
                recommendedAction = RecoveryAction.REQUEST_OTHER_TOPIC,
            )
        }
    }

    private fun nextAttemptNumber(session: SessionSnapshot): Int {
        val previous = session.learningState.lastAnswer?.attemptNumber ?: 0
        return (previous + 1).coerceAtLeast(1)
    }

    private fun nextAction(evaluation: AnswerEvaluation): ExerciseNextAction {
        if (ExerciseEvaluationTags.MANUAL_REVIEW_REQUIRED in evaluation.errorTags) {
            return ExerciseNextAction.MANUAL_REVIEW
        }
        if (evaluation.correct) return ExerciseNextAction.NEXT_ACTIVITY
        return when {
            evaluation.attemptNumber <= 1 -> ExerciseNextAction.SHOW_HINT
            evaluation.attemptNumber < MAX_ATTEMPTS_BEFORE_CORRECTION -> ExerciseNextAction.RETRY
            else -> ExerciseNextAction.SHOW_CORRECTION
        }
    }

    private suspend fun updateProfileAfterAnswer(
        profile: LearnerProfile,
        exercise: Exercise,
        evaluation: AnswerEvaluation,
    ) {
        if (ExerciseEvaluationTags.MANUAL_REVIEW_REQUIRED in evaluation.errorTags) return
        val existing = profile.mastery.firstOrNull { mastery ->
            mastery.competencyId == exercise.competencyId
        }
        val updatedMastery = if (existing == null) {
            CompetencyMastery(
                competencyId = exercise.competencyId,
                score = evaluation.score.coerceIn(0.0, 1.0),
                evidenceCount = 1,
                lastWorkedAt = evaluation.evaluatedAt,
            )
        } else {
            val blended = existing.score * (1 - MASTERY_SMOOTHING) +
                evaluation.score.coerceIn(0.0, 1.0) * MASTERY_SMOOTHING
            existing.copy(
                score = blended.coerceIn(0.0, 1.0),
                evidenceCount = existing.evidenceCount + 1,
                lastWorkedAt = evaluation.evaluatedAt,
            )
        }
        val mastery = profile.mastery
            .filterNot { entry -> entry.competencyId == exercise.competencyId } +
            updatedMastery
        val updated = profile.copy(
            mastery = mastery,
            strengths = mastery.filter { entry -> entry.score >= STRENGTH_THRESHOLD }
                .map { entry -> entry.competencyId },
            difficulties = mastery.filter { entry -> entry.score < DIFFICULTY_THRESHOLD }
                .map { entry -> entry.competencyId },
            updatedAt = evaluation.evaluatedAt,
        )
        when (val result = profileStore.update(updated)) {
            is OrchestratorResult.Success -> Unit
            is OrchestratorResult.Failure -> logger?.warn(
                result.error.code,
                result.error.debugMessage ?: "Learner profile update failed.",
            )
        }
    }

    // ---------------------------------------------------------------------
    // Generation and fallback
    // ---------------------------------------------------------------------

    private suspend fun generateTutorTurn(
        session: SessionSnapshot,
        lesson: Lesson?,
        context: TurnContext,
        evidence: EvidenceBundle,
        decision: PedagogicalDecision,
    ): OrchestratorResult<TutorTurn> {
        val requestId = RequestId(idGenerator.newId("request"))
        val prompt = when (val result = promptBuilder.build(context, evidence, decision)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> {
                emitFallback(session.sessionId, requestId, result.error.code.name)
                return fallbackTurn(
                    session = session,
                    lesson = lesson,
                    decision = decision,
                    evidence = evidence,
                    reasonCode = result.error.code.name,
                    requestId = requestId,
                )
            }
        }
        emit(
            type = OrchestratorEventType.PROMPT_BUILT,
            sessionId = session.sessionId,
            requestId = requestId,
            attributes = mapOf(
                "template" to prompt.templateId,
                "version" to prompt.templateVersion,
            ),
        )

        val maxAttempts = config.maxValidationRetries.coerceAtLeast(0) + 1
        var candidatePrompt = prompt
        var lastFailure: OrchestratorError? = null
        var lastReport: ValidationReport? = null
        for (attempt in 1..maxAttempts) {
            val generationRequestId = if (attempt == 1) {
                requestId
            } else {
                RequestId(idGenerator.newId("request"))
            }
            emit(
                type = OrchestratorEventType.GENERATION_STARTED,
                sessionId = session.sessionId,
                requestId = generationRequestId,
                attributes = mapOf("attempt" to attempt.toString()),
            )
            val generated = aiGateway.generate(
                GenerationRequest(
                    requestId = generationRequestId,
                    prompt = candidatePrompt,
                    locale = context.normalizedInput.language,
                ),
            )
            if (generated is OrchestratorResult.Failure) {
                lastFailure = generated.error
                emit(
                    type = OrchestratorEventType.ERROR,
                    sessionId = session.sessionId,
                    requestId = generationRequestId,
                    errorCode = generated.error.code,
                    attributes = mapOf("stage" to "generation"),
                )
                break
            }
            val response = (generated as OrchestratorResult.Success).value
            emit(
                type = OrchestratorEventType.GENERATION_COMPLETED,
                sessionId = session.sessionId,
                requestId = generationRequestId,
                attributes = mapOf(
                    "finishReason" to response.finishReason.name,
                    "model" to response.modelId,
                ),
            )
            val draft = when (val parsed = draftParser.parse(response.rawText)) {
                is OrchestratorResult.Success -> parsed.value
                is OrchestratorResult.Failure -> {
                    lastFailure = parsed.error
                    if (attempt < maxAttempts) {
                        candidatePrompt = candidatePrompt.withRetryInstruction(
                            decision = decision,
                            issueCodes = listOf("INVALID_JSON"),
                        )
                        continue
                    }
                    break
                }
            }
            val outcome = responseValidator.validate(
                draft = draft,
                evidence = evidence,
                decision = decision,
                language = context.normalizedInput.language,
                attemptNumber = attempt,
            )
            lastReport = outcome.report
            emit(
                type = if (outcome.report.action == ValidationAction.ACCEPT) {
                    OrchestratorEventType.RESPONSE_VALIDATED
                } else {
                    OrchestratorEventType.RESPONSE_REJECTED
                },
                sessionId = session.sessionId,
                requestId = generationRequestId,
                attributes = mapOf(
                    "action" to outcome.report.action.name,
                    "issues" to outcome.report.issues.size.toString(),
                ),
            )
            val validated = outcome.validatedResponse
            if (outcome.report.action == ValidationAction.ACCEPT && validated != null) {
                return OrchestratorResult.Success(
                    buildTutorTurn(
                        session = session,
                        lesson = lesson,
                        decision = decision,
                        response = validated,
                        requestId = requestId,
                    ),
                )
            }
            if (outcome.report.action == ValidationAction.RETRY_WITH_CONSTRAINTS &&
                attempt < maxAttempts
            ) {
                candidatePrompt = candidatePrompt.withRetryInstruction(
                    decision = decision,
                    issueCodes = outcome.report.issues.map { issue -> issue.code },
                )
                continue
            }
            break
        }

        val reason = lastFailure?.code?.name
            ?: lastReport?.action?.name
            ?: "GENERATION_FALLBACK"
        emitFallback(session.sessionId, requestId, reason)
        return fallbackTurn(
            session = session,
            lesson = lesson,
            decision = decision,
            evidence = evidence,
            reasonCode = reason,
            requestId = requestId,
        )
    }

    private fun buildTutorTurn(
        session: SessionSnapshot,
        lesson: Lesson?,
        decision: PedagogicalDecision,
        response: ValidatedResponse,
        requestId: RequestId,
    ): TutorTurn {
        val warnings = (
            contentWarningsFor(response.citations) + response.warnings
        ).distinctBy { warning -> warning.code }.toMutableList()
        val boardActions = when (
            val result = blackboardController.build(
                session = session,
                lesson = lesson,
                decision = decision,
                response = response,
            )
        ) {
            is OrchestratorResult.Success -> {
                emit(
                    type = OrchestratorEventType.BOARD_ACTIONS_PRODUCED,
                    sessionId = session.sessionId,
                    requestId = requestId,
                    attributes = mapOf(
                        "count" to result.value.actions.size.toString(),
                        "requiresAction" to result.value.requiresStudentAction.toString(),
                    ),
                )
                result.value.actions
            }
            is OrchestratorResult.Failure -> {
                warnings += TutorWarning(
                    code = "BOARD_ACTIONS_UNAVAILABLE",
                    message = "Les actions de tableau n'ont pas pu être produites.",
                )
                emptyList()
            }
        }
        return TutorTurn(
            turnId = TurnId(idGenerator.newId("turn")),
            sessionId = session.sessionId,
            assistantText = response.draft.answer,
            speechText = response.draft.answer,
            strategy = decision.strategy,
            citations = response.citations,
            boardActions = boardActions,
            suggestions = suggestionsFor(decision),
            expectedInput = decision.nextExpectedInput,
            warnings = warnings,
            generatedAt = clock.now(),
        )
    }

    private fun fallbackTurn(
        session: SessionSnapshot,
        lesson: Lesson?,
        decision: PedagogicalDecision,
        evidence: EvidenceBundle,
        reasonCode: String,
        requestId: RequestId,
    ): OrchestratorResult<TutorTurn> {
        val fallback = fallbackResponse(evidence, decision, reasonCode)
        val warnings = (
            contentWarningsFor(fallback.citations) + fallback.warnings
        ).distinctBy { warning -> warning.code }.toMutableList()
        val boardActions = when (
            val result = blackboardController.build(
                session = session,
                lesson = lesson,
                decision = decision,
                response = fallback,
            )
        ) {
            is OrchestratorResult.Success -> result.value.actions
            is OrchestratorResult.Failure -> {
                warnings += TutorWarning(
                    code = "BOARD_ACTIONS_UNAVAILABLE",
                    message = "Les actions de tableau n'ont pas pu être produites.",
                )
                emptyList()
            }
        }
        val turn = TutorTurn(
            turnId = TurnId(idGenerator.newId("turn")),
            sessionId = session.sessionId,
            assistantText = fallback.draft.answer,
            speechText = fallback.draft.answer,
            strategy = decision.strategy,
            citations = fallback.citations,
            boardActions = boardActions,
            suggestions = suggestionsFor(decision),
            expectedInput = decision.nextExpectedInput,
            warnings = warnings,
            generatedAt = clock.now(),
        )
        emit(
            type = OrchestratorEventType.BOARD_ACTIONS_PRODUCED,
            sessionId = session.sessionId,
            requestId = requestId,
            attributes = mapOf("count" to boardActions.size.toString(), "fallback" to "true"),
        )
        return OrchestratorResult.Success(turn)
    }

    private fun fallbackResponse(
        evidence: EvidenceBundle,
        decision: PedagogicalDecision,
        reasonCode: String,
    ): ValidatedResponse {
        val passage = evidence.passages.firstOrNull()
        if (passage != null) {
            val answer = passage.text
                .replace(Regex("\\s+"), " ")
                .trim()
                .limitWords(decision.constraints.maxWords.coerceAtLeast(20))
            val citations = evidence.passages.take(2).map { source ->
                bi.mwalimu.orchestrator.model.Citation(
                    resourceId = source.resourceId,
                    passageId = source.passageId,
                    title = source.title,
                    locator = source.locator,
                    validationStatus = source.validationStatus,
                    quote = null,
                )
            }
            val draft = TutorDraft(
                answer = answer,
                steps = emptyList(),
                citations = citations.map { citation ->
                    bi.mwalimu.orchestrator.model.DraftCitation(
                        resourceId = citation.resourceId.value,
                        passageId = citation.passageId?.value,
                    )
                },
                followUpQuestion = if (decision.constraints.askFollowUp) {
                    "Veux-tu que je continue ?"
                } else {
                    null
                },
                confidence = bi.mwalimu.orchestrator.model.DraftConfidence.HIGH,
            )
            return ValidatedResponse(
                draft = draft,
                citations = citations,
                warnings = listOf(
                    TutorWarning(
                        code = "FALLBACK_TO_SOURCE",
                        message = "Réponse reprise directement de la source ($reasonCode).",
                    ),
                ),
            )
        }

        val draft = TutorDraft(
            answer = "Je n'ai pas trouvé de source vérifiée pour répondre à cette question. " +
                "Reformule-la ou choisis une autre notion.",
            steps = emptyList(),
            citations = emptyList(),
            followUpQuestion = if (decision.constraints.askFollowUp) {
                "Quelle notion veux-tu travailler ?"
            } else {
                null
            },
            confidence = bi.mwalimu.orchestrator.model.DraftConfidence.LOW,
        )
        return ValidatedResponse(
            draft = draft,
            citations = emptyList(),
            warnings = listOf(
                TutorWarning(
                    code = "SOURCE_UNAVAILABLE",
                    message = "Aucune source vérifiée n'est disponible ($reasonCode).",
                ),
            ),
        )
    }

    private fun withExerciseEvidence(
        evidence: EvidenceBundle,
        exercise: Exercise?,
        language: LanguageCode,
    ): EvidenceBundle {
        if (exercise == null || exercise.explanation.isBlank()) return evidence
        if (exercise.validationStatus !in allowedValidationStatuses) return evidence
        val passageId = PassageId("exercise-${stableId(exercise.exerciseId.value)}-explanation")
        if (evidence.passages.any { passage -> passage.passageId == passageId }) return evidence
        val passage = EvidencePassage(
            passageId = passageId,
            resourceId = ResourceId("RES-EXERCISE-${stableId(exercise.exerciseId.value)}"),
            lessonId = exercise.lessonId,
            title = "Correction de l'exercice",
            text = exercise.explanation,
            language = exercise.language.takeIf { it == language } ?: exercise.language,
            validationStatus = exercise.validationStatus,
            locator = exercise.exerciseId.value,
            score = 1.0,
            provenance = exercise.provenance,
        )
        return evidence.copy(
            passages = listOf(passage) + evidence.passages,
            candidatesCount = evidence.candidatesCount + 1,
        )
    }

    private suspend fun retrieveEvidence(context: TurnContext): EvidenceBundle {
        return when (val result = retrievalManager.retrieve(context)) {
            is OrchestratorResult.Success -> {
                emit(
                    type = OrchestratorEventType.RETRIEVAL_COMPLETED,
                    sessionId = context.session.sessionId,
                    attributes = mapOf(
                        "passages" to result.value.passages.size.toString(),
                        "excluded" to result.value.excludedCount.toString(),
                    ),
                )
                result.value
            }
            is OrchestratorResult.Failure -> {
                logger?.warn(
                    result.error.code,
                    result.error.debugMessage ?: "Retrieval failed.",
                )
                emit(
                    type = OrchestratorEventType.ERROR,
                    sessionId = context.session.sessionId,
                    errorCode = result.error.code,
                    attributes = mapOf("stage" to "retrieval"),
                )
                EvidenceBundle(query = context.normalizedInput.normalizedContent)
            }
        }
    }

    private fun bi.mwalimu.orchestrator.model.PromptBundle.withRetryInstruction(
        decision: PedagogicalDecision,
        issueCodes: List<String>,
    ): bi.mwalimu.orchestrator.model.PromptBundle {
        val instruction = buildString {
            append("La tentative précédente a été refusée. ")
            append("Recommence strictement au format ${TutorDraftContract.SCHEMA_ID}. ")
            append("Respecte ${decision.constraints.maxSentences} phrases et ")
            append("${decision.constraints.maxWords} mots maximum. ")
            if (decision.constraints.requireCitation) {
                append("Cite uniquement les identifiants resource/passage fournis dans PREUVES. ")
            }
            if (issueCodes.isNotEmpty()) {
                append("Problèmes à corriger : ${issueCodes.distinct().joinToString(", ")}.")
            }
        }
        return copy(
            messages = messages + PromptMessage(
                role = PromptRole.SYSTEM,
                content = instruction,
            ),
        )
    }

    // ---------------------------------------------------------------------
    // Board helpers and read models
    // ---------------------------------------------------------------------

    private suspend fun boardState(sessionId: SessionId): OrchestratorResult<BoardState> {
        return when (val loaded = sessionManager.getSession(sessionId)) {
            is OrchestratorResult.Success -> {
                val snapshot = loaded.value
                val activeStep = snapshot.lastBoardActions
                    .lastOrNull { action -> action is BoardAction.ShowStep }
                    as? BoardAction.ShowStep
                OrchestratorResult.Success(
                    BoardState(
                        sessionId = sessionId,
                        actions = snapshot.lastBoardActions,
                        activeStepId = activeStep?.stepId,
                        updatedAt = snapshot.updatedAt,
                    ),
                )
            }
            is OrchestratorResult.Failure -> loaded
        }
    }

    private fun buildLessonTurn(
        session: SessionSnapshot,
        lesson: Lesson,
        activity: PlannedActivity?,
        nextActivity: PlannedActivity?,
        completed: Boolean = false,
    ): TutorTurn {
        val now = clock.now()
        val actions = mutableListOf<BoardAction>()
        var order = 1
        fun nextActionId(): BoardActionId = BoardActionId(idGenerator.newId("board-action"))
        actions += BoardAction.ClearBoard(
            actionId = nextActionId(),
            order = order++,
            source = BoardActionSource.SYSTEM,
        )
        actions += BoardAction.ShowText(
            actionId = nextActionId(),
            order = order++,
            source = BoardActionSource.LESSON_CONTENT,
            text = lesson.title,
            style = BoardTextStyle.TITLE,
        )
        val body = buildString {
            if (completed) {
                append("La leçon est terminée. Tu peux demander un résumé ou choisir une autre leçon.")
            } else {
                append(lesson.summary)
                if (activity != null) {
                    if (isNotEmpty()) append("\n\n")
                    append("Activité : ${activity.title}")
                }
            }
        }
        actions += BoardAction.ShowStep(
            actionId = nextActionId(),
            order = order++,
            source = BoardActionSource.LESSON_CONTENT,
            stepId = "lesson-${lesson.lessonId.value}",
            title = if (completed) "Leçon terminée" else activity?.title ?: lesson.title,
            body = body,
        )
        actions += BoardAction.WaitForStudent(
            actionId = nextActionId(),
            order = order++,
            source = BoardActionSource.SYSTEM,
            prompt = if (completed) {
                "Que veux-tu faire ensuite ?"
            } else {
                "Que veux-tu faire ?"
            },
            expectedInput = ExpectedInput.TEXT,
        )
        val text = buildString {
            append(lesson.title)
            if (isNotEmpty() && lesson.summary.isNotBlank()) append("\n\n")
            if (completed) {
                append("La leçon est terminée.")
            } else {
                append(lesson.summary)
                if (activity != null) {
                    append("\n\nActivité : ")
                    append(activity.title)
                }
                if (nextActivity != null) {
                    append("\nProchaine étape : ")
                    append(nextActivity.title)
                }
            }
        }
        return TutorTurn(
            turnId = TurnId(idGenerator.newId("turn")),
            sessionId = session.sessionId,
            assistantText = text,
            speechText = text,
            strategy = if (completed) PedagogicalStrategy.SUMMARIZE else PedagogicalStrategy.EXPLAIN,
            citations = emptyList(),
            boardActions = actions,
            suggestions = if (completed) {
                listOf("Résume la leçon", "Choisis un exercice")
            } else {
                listOf("Donne-moi un exemple", "Passe à l'exercice")
            },
            expectedInput = ExpectedInput.TEXT,
            warnings = lessonWarnings(lesson),
            generatedAt = now,
        )
    }

    private fun buildExerciseTurn(
        session: SessionSnapshot,
        lesson: Lesson,
        exercise: Exercise,
    ): TutorTurn {
        val now = clock.now()
        val choices = exercise.options.mapIndexed { index, option ->
            "${('A'.code + index).toChar()}) ${option.text}"
        }
        val text = buildString {
            append(lesson.title)
            append("\n\n")
            append(exercise.prompt)
            if (choices.isNotEmpty()) {
                append("\n\n")
                append(choices.joinToString("\n"))
            }
        }
        val actions = mutableListOf<BoardAction>()
        var order = 1
        fun nextActionId(): BoardActionId = BoardActionId(idGenerator.newId("board-action"))
        actions += BoardAction.ClearBoard(
            actionId = nextActionId(),
            order = order++,
            source = BoardActionSource.SYSTEM,
        )
        actions += BoardAction.ShowText(
            actionId = nextActionId(),
            order = order++,
            source = BoardActionSource.LESSON_CONTENT,
            text = lesson.title,
            style = BoardTextStyle.TITLE,
        )
        actions += BoardAction.ShowStep(
            actionId = nextActionId(),
            order = order++,
            source = BoardActionSource.LESSON_CONTENT,
            stepId = "exercise-${exercise.exerciseId.value}",
            title = "Exercice",
            body = if (choices.isEmpty()) exercise.prompt else "${exercise.prompt}\n\n${choices.joinToString("\n")}",
        )
        actions += BoardAction.WaitForStudent(
            actionId = nextActionId(),
            order = order++,
            source = BoardActionSource.SYSTEM,
            prompt = if (choices.isEmpty()) "Écris ta réponse." else "Choisis une réponse.",
            expectedInput = ExpectedInput.ANSWER,
        )
        return TutorTurn(
            turnId = TurnId(idGenerator.newId("turn")),
            sessionId = session.sessionId,
            assistantText = text,
            speechText = text,
            strategy = PedagogicalStrategy.PRACTICE,
            citations = emptyList(),
            boardActions = actions,
            suggestions = listOf("Donne-moi un indice", "Explique-moi"),
            expectedInput = ExpectedInput.ANSWER,
            warnings = contentWarnings(exercise.validationStatus),
            generatedAt = now,
        )
    }

    private fun lessonWarnings(lesson: Lesson): List<TutorWarning> =
        contentWarnings(lesson.validationStatus)

    private fun contentWarningsFor(citations: List<Citation>): List<TutorWarning> =
        citations
            .flatMap { citation -> contentWarnings(citation.validationStatus) }
            .distinctBy { warning -> warning.code }

    private fun contentWarnings(status: ValidationStatus): List<TutorWarning> = when (status) {
        ValidationStatus.RECONSTRUCTED -> listOf(
            TutorWarning(
                code = "RECONSTRUCTED_CONTENT",
                message = "Contenu reconstruit, non validé par un enseignant.",
            ),
        )
        ValidationStatus.IN_REVIEW -> listOf(
            TutorWarning(
                code = "CONTENT_IN_REVIEW",
                message = "Contenu en cours de révision.",
            ),
        )
        ValidationStatus.UNVERIFIED -> listOf(
            TutorWarning(
                code = "UNVERIFIED_CONTENT",
                message = "Contenu non vérifié.",
            ),
        )
        ValidationStatus.VALIDATED -> emptyList()
    }

    private fun suggestionsFor(decision: PedagogicalDecision): List<String> = when (decision.strategy) {
        PedagogicalStrategy.HINT,
        PedagogicalStrategy.REMEDIATE,
        PedagogicalStrategy.CORRECT,
        -> listOf("Montre-moi la correction", "Passe à la suite")

        PedagogicalStrategy.PRACTICE -> listOf("Donne-moi un indice", "Explique-moi")
        PedagogicalStrategy.SUMMARIZE -> listOf("Donne-moi un exemple", "Passe à un exercice")
        else -> listOf("Donne-moi un exemple", "Simplifie l'explication")
    }

    // ---------------------------------------------------------------------
    // Session, content and error helpers
    // ---------------------------------------------------------------------

    private suspend fun ownedSession(
        sessionId: SessionId,
        studentId: StudentId,
    ): OrchestratorResult<SessionSnapshot> {
        val snapshot = when (val loaded = sessionManager.getSession(sessionId)) {
            is OrchestratorResult.Success -> loaded.value
            is OrchestratorResult.Failure -> return loaded
        }
        if (snapshot.studentId != studentId) {
            return sessionNotFound(sessionId)
        }
        return OrchestratorResult.Success(snapshot)
    }

    private suspend fun ownedSession(studentId: StudentId): OrchestratorResult<SessionSnapshot> {
        val snapshot = when (val latest = sessionManager.latestSession(studentId)) {
            is OrchestratorResult.Success -> latest.value
                ?: return sessionNotFound(null, studentId)
            is OrchestratorResult.Failure -> return latest
        }
        return OrchestratorResult.Success(snapshot)
    }

    private fun activeSessionFailure(session: SessionSnapshot): OrchestratorResult<Nothing>? {
        if (session.status == SessionStatus.ACTIVE) return null
        return runtimeFailure(
            code = OrchestratorErrorCode.INVALID_REQUEST,
            debugMessage = "Session ${session.sessionId.value} is ${session.status}; resume it first.",
            userMessageKey = "error.session_not_active",
            recommendedAction = RecoveryAction.NONE,
        )
    }

    private suspend fun loadProfile(session: SessionSnapshot): LearnerProfile {
        return when (val result = profileStore.get(session.studentId)) {
            is OrchestratorResult.Success -> result.value ?: defaultProfile(session)
            is OrchestratorResult.Failure -> {
                logger?.warn(
                    result.error.code,
                    result.error.debugMessage ?: "Learner profile read failed.",
                )
                defaultProfile(session)
            }
        }
    }

    private fun defaultProfile(session: SessionSnapshot): LearnerProfile = LearnerProfile(
        studentId = session.studentId,
        grade = session.grade,
        preferredLanguage = session.language,
        updatedAt = clock.now(),
    )

    private suspend fun loadLessonOrNull(session: SessionSnapshot): Lesson? {
        val lessonId = session.currentLessonId ?: return null
        return when (val result = educationCore.getLesson(lessonId, session.language)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> {
                logger?.warn(
                    result.error.code,
                    result.error.debugMessage ?: "Lesson ${lessonId.value} could not be loaded.",
                )
                null
            }
        }
    }

    private fun ensureContentAllowed(
        validationStatus: ValidationStatus,
    ): OrchestratorResult<Nothing>? {
        if (validationStatus in allowedValidationStatuses) return null
        return runtimeFailure(
            code = OrchestratorErrorCode.PEDAGOGICAL_VALIDATION_FAILED,
            debugMessage = "Content status $validationStatus is not allowed by the current configuration.",
            userMessageKey = "error.content_not_validated",
            recommendedAction = RecoveryAction.REQUEST_OTHER_TOPIC,
        )
    }

    private fun sessionNotFound(
        sessionId: SessionId?,
        studentId: StudentId? = null,
    ): OrchestratorResult<Nothing> = runtimeFailure(
        code = OrchestratorErrorCode.SESSION_NOT_FOUND,
        debugMessage = if (sessionId != null) {
            "Session ${sessionId.value} not found for this student."
        } else {
            "No recoverable session for student ${studentId?.value ?: "unknown"}."
        },
        userMessageKey = "error.session_not_found",
        recommendedAction = RecoveryAction.CREATE_NEW_SESSION,
    )

    private fun stableId(raw: String): String = raw
        .uppercase(Locale.ROOT)
        .replace(Regex("[^A-Z0-9-]+"), "-")
        .trim('-')
        .ifBlank { "SOURCE" }
        .take(96)

    private fun String.limitWords(maxWords: Int): String {
        val words = split(Regex("\\s+")).filter { word -> word.isNotBlank() }
        if (words.size <= maxWords) return words.joinToString(" ")
        return words.take(maxWords).joinToString(" ").trimEnd('.', ',', ';', ':') + "…"
    }

    // ---------------------------------------------------------------------
    // Events and logging
    // ---------------------------------------------------------------------

    private fun emitPedagogicalDecision(
        sessionId: SessionId,
        decision: PedagogicalDecision,
    ) {
        emit(
            type = OrchestratorEventType.PEDAGOGICAL_DECISION_MADE,
            sessionId = sessionId,
            attributes = mapOf(
                "strategy" to decision.strategy.name,
                "reason" to decision.reasonCode,
            ),
        )
    }

    private fun emitFallback(
        sessionId: SessionId,
        requestId: RequestId,
        reason: String,
    ) {
        emit(
            type = OrchestratorEventType.FALLBACK_USED,
            sessionId = sessionId,
            requestId = requestId,
            attributes = mapOf("reason" to reason),
        )
        logger?.warn(
            OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE,
            "Fallback to source used: $reason",
        )
    }

    private fun emit(
        type: OrchestratorEventType,
        sessionId: SessionId? = null,
        requestId: RequestId? = null,
        attributes: Map<String, String> = emptyMap(),
        errorCode: OrchestratorErrorCode? = null,
    ) {
        val event = OrchestratorEvent(
            eventId = idGenerator.newId("event"),
            type = type,
            sessionId = sessionId,
            requestId = requestId,
            occurredAt = clock.now(),
            attributes = attributes,
            errorCode = errorCode,
        )
        logger?.log(event)
        eventFlow.tryEmit(event)
    }

    private companion object {
        const val MAX_ATTEMPTS_BEFORE_CORRECTION = 3
        const val MASTERY_SMOOTHING = 0.3
        const val STRENGTH_THRESHOLD = 0.8
        const val DIFFICULTY_THRESHOLD = 0.4
    }
}

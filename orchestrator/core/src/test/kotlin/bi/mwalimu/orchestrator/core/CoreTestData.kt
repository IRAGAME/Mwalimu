package bi.mwalimu.orchestrator.core

import bi.mwalimu.orchestrator.core.common.TokenEstimator
import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.ContextBudget
import bi.mwalimu.orchestrator.model.ConversationTurn
import bi.mwalimu.orchestrator.model.DraftCitation
import bi.mwalimu.orchestrator.model.DraftConfidence
import bi.mwalimu.orchestrator.model.ExpectedInput
import bi.mwalimu.orchestrator.model.InputId
import bi.mwalimu.orchestrator.model.InputType
import bi.mwalimu.orchestrator.model.IntentCandidate
import bi.mwalimu.orchestrator.model.IntentResult
import bi.mwalimu.orchestrator.model.IntentSource
import bi.mwalimu.orchestrator.model.IntentType
import bi.mwalimu.orchestrator.model.LearnerProfile
import bi.mwalimu.orchestrator.model.Lesson
import bi.mwalimu.orchestrator.model.NormalizedInput
import bi.mwalimu.orchestrator.model.PedagogicalConstraints
import bi.mwalimu.orchestrator.model.PedagogicalDecision
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.SessionContext
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.TurnContext
import bi.mwalimu.orchestrator.model.TutorDraft
import bi.mwalimu.orchestrator.testing.NeutralFixtures

internal object CoreTestData {

    fun normalizedInput(
        content: String = "Pourquoi cette notion est-elle importante ?",
        type: InputType = InputType.TEXT,
    ): NormalizedInput = NormalizedInput(
        inputId = InputId("input-test"),
        studentId = NeutralFixtures.studentId,
        sessionId = NeutralFixtures.sessionId,
        type = type,
        originalContent = content,
        normalizedContent = content,
        language = NeutralFixtures.language,
        isCommand = false,
        estimatedTokens = TokenEstimator.estimate(content),
    )

    fun intentResult(
        intent: IntentType = IntentType.ASK_QUESTION,
        confidence: Float = 0.9f,
    ): IntentResult = IntentResult(
        intent = intent,
        confidence = confidence,
        source = IntentSource.RULE,
        candidates = listOf(
            IntentCandidate(intent, confidence, "test"),
        ),
    )

    fun turnContext(
        input: NormalizedInput = normalizedInput(),
        intent: IntentResult = intentResult(),
        lesson: Lesson? = NeutralFixtures.lesson,
        recentConversation: List<ConversationTurn> = emptyList(),
        session: SessionSnapshot = NeutralFixtures.session,
        profile: LearnerProfile = NeutralFixtures.learnerProfile,
    ): TurnContext = TurnContext(
        normalizedInput = input,
        intent = intent,
        learnerProfile = profile,
        session = SessionContext(
            sessionId = session.sessionId,
            studentId = session.studentId,
            status = session.status,
            language = session.language,
            currentModuleId = session.currentModuleId,
            currentLessonId = session.currentLessonId,
            currentActivityId = session.currentActivityId,
            currentExerciseId = session.currentExerciseId,
            currentObjectiveId = session.learningState.targetObjectiveId
                ?: lesson?.objectives?.firstOrNull()?.objectiveId,
            learningState = session.learningState,
        ),
        recentConversation = recentConversation,
        conversationSummary = null,
        lesson = lesson,
        budget = ContextBudget(
            maxInputTokens = 2_000,
            maxHistoryTurns = 12,
            maxEvidenceCharacters = 2_500,
            reservedOutputTokens = 512,
        ),
        estimatedTokensUsed = input.estimatedTokens,
    )

    fun decision(
        strategy: PedagogicalStrategy = PedagogicalStrategy.EXPLAIN,
        reasonCode: String = "test_decision",
        constraints: PedagogicalConstraints = PedagogicalConstraints(),
        nextExpectedInput: ExpectedInput = ExpectedInput.TEXT,
    ): PedagogicalDecision = PedagogicalDecision(
        strategy = strategy,
        reasonCode = reasonCode,
        targetCompetencyId = NeutralFixtures.competencyId,
        constraints = constraints,
        nextExpectedInput = nextExpectedInput,
    )

    fun draft(
        answer: String = "La notion de démonstration est expliquée simplement.",
        steps: List<String> = emptyList(),
        citations: List<DraftCitation> = listOf(
            DraftCitation(
                resourceId = NeutralFixtures.resourceId.value,
                passageId = NeutralFixtures.passageId.value,
                quote = "Extrait neutre utilisé par les tests.",
            ),
        ),
        followUpQuestion: String? = null,
        confidence: DraftConfidence = DraftConfidence.MEDIUM,
    ): TutorDraft = TutorDraft(
        answer = answer,
        steps = steps,
        citations = citations,
        followUpQuestion = followUpQuestion,
        confidence = confidence,
    )
}

internal fun <T> OrchestratorResult<T>.valueOrFail(): T = when (this) {
    is OrchestratorResult.Success -> value
    is OrchestratorResult.Failure -> throw AssertionError(
        "Expected success but got ${error.code}: ${error.debugMessage}",
    )
}

internal fun <T> OrchestratorResult<T>.failureOrFail(): OrchestratorError = when (this) {
    is OrchestratorResult.Success -> throw AssertionError("Expected failure but got success: $value")
    is OrchestratorResult.Failure -> error
}

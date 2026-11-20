package bi.mwalimu.orchestrator.core.pedagogy

import bi.mwalimu.orchestrator.core.common.coreFailure
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.AnswerEvaluation
import bi.mwalimu.orchestrator.model.BoardActionType
import bi.mwalimu.orchestrator.model.CompetencyId
import bi.mwalimu.orchestrator.model.DifficultyLevel
import bi.mwalimu.orchestrator.model.ExpectedInput
import bi.mwalimu.orchestrator.model.Exercise
import bi.mwalimu.orchestrator.model.IntentType
import bi.mwalimu.orchestrator.model.PedagogicalConstraints
import bi.mwalimu.orchestrator.model.PedagogicalDecision
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.TurnContext

data class PedagogicalRequest(
    val context: TurnContext,
    val exercise: Exercise? = null,
    val answerEvaluation: AnswerEvaluation? = null,
)

interface PedagogicalController {
    fun decide(request: PedagogicalRequest): OrchestratorResult<PedagogicalDecision>
}

/**
 * Politique pédagogique déterministe.
 *
 * Le LLM ne choisit jamais la stratégie : il reçoit une décision déjà prise.
 * Les règles couvrent les intentions courantes, la correction d'exercice et
 * les politiques d'indice / remédiation.
 */
class DeterministicPedagogicalController(
    private val maxAttemptsBeforeCorrection: Int = 3,
) : PedagogicalController {

    override fun decide(request: PedagogicalRequest): OrchestratorResult<PedagogicalDecision> {
        val context = request.context
        val intent = context.intent.intent
        val targetCompetencyId = targetCompetencyId(context, request.exercise)

        if (intent == IntentType.SUBMIT_ANSWER && request.answerEvaluation == null) {
            return coreFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "SUBMIT_ANSWER requires a deterministic answer evaluation.",
                recommendedAction = RecoveryAction.ASK_CLARIFICATION,
            )
        }

        val decision = when (intent) {
            IntentType.SUBMIT_ANSWER -> decideExerciseFeedback(
                context = context,
                evaluation = request.answerEvaluation!!,
                targetCompetencyId = targetCompetencyId,
            )

            IntentType.REQUEST_HINT -> decision(
                strategy = PedagogicalStrategy.HINT,
                reasonCode = "explicit_hint",
                targetCompetencyId = targetCompetencyId,
                difficulty = DifficultyLevel.SUPPORTED,
                maxSentences = 3,
                maxWords = 60,
                includeExample = false,
                requireCitation = true,
                askFollowUp = true,
                revealFullSolution = false,
                nextExpectedInput = if (request.exercise != null) ExpectedInput.ANSWER else ExpectedInput.TEXT,
                boardActions = setOf(
                    BoardActionType.SHOW_STEP,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )

            IntentType.REQUEST_CORRECTION -> decision(
                strategy = PedagogicalStrategy.CORRECT,
                reasonCode = "explicit_correction",
                targetCompetencyId = targetCompetencyId,
                difficulty = difficultyFor(context, targetCompetencyId),
                maxSentences = 4,
                maxWords = 90,
                includeExample = true,
                requireCitation = true,
                askFollowUp = false,
                revealFullSolution = true,
                nextExpectedInput = ExpectedInput.CONFIRMATION,
                boardActions = setOf(
                    BoardActionType.SHOW_STEP,
                    BoardActionType.REVEAL_ANSWER,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )

            IntentType.SIMPLIFY_EXPLANATION -> decision(
                strategy = PedagogicalStrategy.SIMPLIFY,
                reasonCode = "explicit_simplify",
                targetCompetencyId = targetCompetencyId,
                difficulty = DifficultyLevel.SUPPORTED,
                maxSentences = 3,
                maxWords = 60,
                includeExample = true,
                requireCitation = true,
                askFollowUp = true,
                simplifyVocabulary = true,
                revealFullSolution = false,
                nextExpectedInput = ExpectedInput.TEXT,
                boardActions = setOf(
                    BoardActionType.SHOW_TEXT,
                    BoardActionType.SHOW_STEP,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )

            IntentType.GIVE_EXAMPLE -> decision(
                strategy = PedagogicalStrategy.DEMONSTRATE,
                reasonCode = "explicit_example",
                targetCompetencyId = targetCompetencyId,
                difficulty = difficultyFor(context, targetCompetencyId),
                maxSentences = 5,
                maxWords = 110,
                includeExample = true,
                requireCitation = true,
                askFollowUp = true,
                revealFullSolution = false,
                nextExpectedInput = ExpectedInput.TEXT,
                boardActions = setOf(
                    BoardActionType.SHOW_TEXT,
                    BoardActionType.SHOW_STEP,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )

            IntentType.REPEAT_EXPLANATION -> decision(
                strategy = PedagogicalStrategy.EXPLAIN,
                reasonCode = "explicit_repeat",
                targetCompetencyId = targetCompetencyId,
                difficulty = DifficultyLevel.SUPPORTED,
                maxSentences = 3,
                maxWords = 60,
                includeExample = context.learnerProfile.preferences.prefersExamples,
                requireCitation = true,
                askFollowUp = true,
                revealFullSolution = false,
                nextExpectedInput = ExpectedInput.TEXT,
                boardActions = setOf(
                    BoardActionType.SHOW_TEXT,
                    BoardActionType.SHOW_STEP,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )

            IntentType.REQUEST_SUMMARY -> decision(
                strategy = PedagogicalStrategy.SUMMARIZE,
                reasonCode = "explicit_summary",
                targetCompetencyId = targetCompetencyId,
                difficulty = difficultyFor(context, targetCompetencyId),
                maxSentences = 5,
                maxWords = 120,
                includeExample = false,
                requireCitation = true,
                askFollowUp = false,
                revealFullSolution = false,
                nextExpectedInput = ExpectedInput.CONFIRMATION,
                boardActions = setOf(
                    BoardActionType.SHOW_TEXT,
                    BoardActionType.SHOW_STEP,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )

            IntentType.START_EXERCISE -> decision(
                strategy = PedagogicalStrategy.PRACTICE,
                reasonCode = "start_exercise",
                targetCompetencyId = targetCompetencyId,
                difficulty = difficultyFor(context, targetCompetencyId),
                maxSentences = 2,
                maxWords = 40,
                includeExample = false,
                requireCitation = false,
                askFollowUp = true,
                revealFullSolution = false,
                nextExpectedInput = ExpectedInput.ANSWER,
                boardActions = setOf(
                    BoardActionType.SHOW_TEXT,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )

            IntentType.START_LESSON,
            IntentType.CONTINUE_LESSON,
            IntentType.NAVIGATE_LESSON,
            -> decision(
                strategy = PedagogicalStrategy.EXPLAIN,
                reasonCode = "lesson_flow",
                targetCompetencyId = targetCompetencyId,
                difficulty = difficultyFor(context, targetCompetencyId),
                maxSentences = 5,
                maxWords = 120,
                includeExample = context.learnerProfile.preferences.prefersExamples,
                requireCitation = true,
                askFollowUp = true,
                revealFullSolution = false,
                nextExpectedInput = ExpectedInput.TEXT,
                boardActions = setOf(
                    BoardActionType.SHOW_TEXT,
                    BoardActionType.SHOW_STEP,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )

            IntentType.ASK_QUESTION,
            IntentType.EXPLAIN_CONCEPT,
            -> decision(
                strategy = PedagogicalStrategy.EXPLAIN,
                reasonCode = "concept_explanation",
                targetCompetencyId = targetCompetencyId,
                difficulty = difficultyFor(context, targetCompetencyId),
                // Le petit modèle embarqué doit rester concis : trois phrases
                // suffisent pour reformuler une notion, et chaque phrase
                // supplémentaire coûte plusieurs secondes sur téléphone.
                maxSentences = 3,
                maxWords = 60,
                includeExample = context.learnerProfile.preferences.prefersExamples,
                requireCitation = true,
                askFollowUp = true,
                revealFullSolution = false,
                nextExpectedInput = ExpectedInput.TEXT,
                boardActions = setOf(
                    BoardActionType.SHOW_TEXT,
                    BoardActionType.SHOW_STEP,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )

            IntentType.GENERAL_CONVERSATION -> decision(
                strategy = PedagogicalStrategy.ASK,
                reasonCode = "general_conversation",
                targetCompetencyId = targetCompetencyId,
                difficulty = DifficultyLevel.STANDARD,
                maxSentences = 3,
                maxWords = 50,
                includeExample = false,
                requireCitation = false,
                askFollowUp = true,
                revealFullSolution = false,
                nextExpectedInput = ExpectedInput.TEXT,
                boardActions = setOf(
                    BoardActionType.SHOW_TEXT,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )

            IntentType.UNKNOWN -> decision(
                strategy = PedagogicalStrategy.ASK,
                reasonCode = "intent_unknown",
                targetCompetencyId = targetCompetencyId,
                difficulty = DifficultyLevel.SUPPORTED,
                maxSentences = 2,
                maxWords = 30,
                includeExample = false,
                requireCitation = false,
                askFollowUp = true,
                revealFullSolution = false,
                nextExpectedInput = ExpectedInput.TEXT,
                boardActions = setOf(
                    BoardActionType.SHOW_TEXT,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )
        }

        return OrchestratorResult.Success(decision)
    }

    private fun decideExerciseFeedback(
        context: TurnContext,
        evaluation: AnswerEvaluation,
        targetCompetencyId: CompetencyId?,
    ): PedagogicalDecision {
        if (ExerciseEvaluationTags.MANUAL_REVIEW_REQUIRED in evaluation.errorTags) {
            return decision(
                strategy = PedagogicalStrategy.ASK,
                reasonCode = "answer_manual_review",
                targetCompetencyId = targetCompetencyId,
                difficulty = DifficultyLevel.STANDARD,
                maxSentences = 2,
                maxWords = 30,
                includeExample = false,
                requireCitation = false,
                askFollowUp = false,
                revealFullSolution = false,
                nextExpectedInput = ExpectedInput.NONE,
                boardActions = setOf(BoardActionType.SHOW_TEXT),
            )
        }

        if (evaluation.correct) {
            return decision(
                strategy = PedagogicalStrategy.REINFORCE,
                reasonCode = "answer_correct",
                targetCompetencyId = targetCompetencyId,
                difficulty = DifficultyLevel.STANDARD,
                maxSentences = 2,
                maxWords = 40,
                includeExample = false,
                requireCitation = false,
                askFollowUp = false,
                revealFullSolution = false,
                nextExpectedInput = ExpectedInput.NONE,
                boardActions = setOf(BoardActionType.SHOW_TEXT),
            )
        }

        val attempts = evaluation.attemptNumber
        return when {
            attempts <= 1 -> decision(
                strategy = PedagogicalStrategy.HINT,
                reasonCode = "answer_incorrect_hint",
                targetCompetencyId = targetCompetencyId,
                difficulty = DifficultyLevel.SUPPORTED,
                maxSentences = 3,
                maxWords = 60,
                includeExample = false,
                requireCitation = true,
                askFollowUp = true,
                revealFullSolution = false,
                nextExpectedInput = ExpectedInput.ANSWER,
                boardActions = setOf(
                    BoardActionType.SHOW_STEP,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )

            attempts < maxAttemptsBeforeCorrection -> decision(
                strategy = PedagogicalStrategy.REMEDIATE,
                reasonCode = "answer_incorrect_remediation",
                targetCompetencyId = targetCompetencyId,
                difficulty = DifficultyLevel.SUPPORTED,
                maxSentences = 4,
                maxWords = 80,
                includeExample = true,
                requireCitation = true,
                askFollowUp = true,
                revealFullSolution = false,
                nextExpectedInput = ExpectedInput.ANSWER,
                boardActions = setOf(
                    BoardActionType.SHOW_STEP,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )

            else -> decision(
                strategy = PedagogicalStrategy.CORRECT,
                reasonCode = "answer_incorrect_correction",
                targetCompetencyId = targetCompetencyId,
                difficulty = DifficultyLevel.SUPPORTED,
                maxSentences = 4,
                maxWords = 90,
                includeExample = true,
                requireCitation = true,
                askFollowUp = false,
                revealFullSolution = true,
                nextExpectedInput = ExpectedInput.CONFIRMATION,
                boardActions = setOf(
                    BoardActionType.SHOW_STEP,
                    BoardActionType.REVEAL_ANSWER,
                    BoardActionType.WAIT_FOR_STUDENT,
                ),
            )
        }
    }

    private fun targetCompetencyId(
        context: TurnContext,
        exercise: Exercise?,
    ): CompetencyId? = context.session.learningState.targetCompetencyId
        ?: context.lesson?.objectives?.firstOrNull()?.competencyId
        ?: exercise?.competencyId

    private fun difficultyFor(
        context: TurnContext,
        targetCompetencyId: CompetencyId?,
    ): DifficultyLevel {
        val competency = targetCompetencyId ?: return DifficultyLevel.STANDARD
        if (competency in context.learnerProfile.difficulties) {
            return DifficultyLevel.SUPPORTED
        }
        val mastery = context.learnerProfile.mastery
            .firstOrNull { entry -> entry.competencyId == competency }
            ?.score
            ?: 0.0
        return if (mastery >= CHALLENGE_MASTERY_THRESHOLD) {
            DifficultyLevel.CHALLENGE
        } else {
            DifficultyLevel.STANDARD
        }
    }

    private fun decision(
        strategy: PedagogicalStrategy,
        reasonCode: String,
        targetCompetencyId: CompetencyId?,
        difficulty: DifficultyLevel,
        maxSentences: Int,
        maxWords: Int,
        includeExample: Boolean,
        requireCitation: Boolean,
        askFollowUp: Boolean,
        revealFullSolution: Boolean,
        nextExpectedInput: ExpectedInput,
        boardActions: Set<BoardActionType>,
        simplifyVocabulary: Boolean = false,
    ): PedagogicalDecision = PedagogicalDecision(
        strategy = strategy,
        reasonCode = reasonCode,
        targetCompetencyId = targetCompetencyId,
        difficulty = difficulty,
        constraints = PedagogicalConstraints(
            maxSentences = maxSentences,
            maxWords = maxWords,
            includeExample = includeExample,
            requireCitation = requireCitation,
            askFollowUp = askFollowUp,
            simplifyVocabulary = simplifyVocabulary,
            revealFullSolution = revealFullSolution,
            allowedBoardActions = boardActions,
        ),
        nextExpectedInput = nextExpectedInput,
    )

    private companion object {
        const val CHALLENGE_MASTERY_THRESHOLD = 0.8
    }
}

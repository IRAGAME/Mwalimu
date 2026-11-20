package bi.mwalimu.orchestrator.core.session

import bi.mwalimu.orchestrator.core.pedagogy.ExerciseEvaluationTags
import bi.mwalimu.orchestrator.model.AnswerEvaluation
import bi.mwalimu.orchestrator.model.LearningError
import bi.mwalimu.orchestrator.model.LearningState
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.PedagogicalDecision

/**
 * Met à jour l'état d'apprentissage après une évaluation déterministe.
 *
 * Le numéro de tentative vient exclusivement de
 * [AnswerEvaluation.attemptNumber]. La stratégie appliquée vient de la décision
 * pédagogique déjà prise ; le LLM n'intervient pas dans cette mise à jour.
 *
 * La maîtrise globale reste portée par le profil élève. L'état de session
 * conserve la dernière évaluation, les erreurs récentes et les stratégies
 * utilisées pour permettre une reprise fidèle.
 */
class SessionLearningStateUpdater(
    private val config: OrchestratorConfig = OrchestratorConfig(),
) {

    fun apply(
        current: LearningState,
        evaluation: AnswerEvaluation,
        decision: PedagogicalDecision,
    ): LearningState {
        val errorLimit = config.maxSessionLearningErrors.coerceAtLeast(0)
        val strategyLimit = config.maxSessionStrategies.coerceAtLeast(0)
        val manualReview = ExerciseEvaluationTags.MANUAL_REVIEW_REQUIRED in evaluation.errorTags
        val errors = if (evaluation.correct || manualReview) {
            current.recentErrors.takeLast(errorLimit)
        } else {
            val newError = LearningError(
                code = evaluation.errorTags.firstOrNull() ?: INCORRECT_ANSWER_CODE,
                description = decision.reasonCode,
                occurredAt = evaluation.evaluatedAt,
            )
            (current.recentErrors + newError).takeLast(errorLimit)
        }
        val strategies = (current.strategiesUsed + decision.strategy).takeLast(strategyLimit)

        return current.copy(
            targetCompetencyId = decision.targetCompetencyId ?: current.targetCompetencyId,
            lastAnswer = evaluation,
            recentErrors = errors,
            attempts = if (manualReview) current.attempts else evaluation.attemptNumber.coerceAtLeast(1),
            strategiesUsed = strategies,
            nextAction = decision.strategy,
        )
    }

    private companion object {
        const val INCORRECT_ANSWER_CODE = "incorrect_answer"
    }
}

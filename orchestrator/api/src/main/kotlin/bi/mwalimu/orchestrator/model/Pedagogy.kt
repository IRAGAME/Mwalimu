package bi.mwalimu.orchestrator.model

import java.time.Instant

data class CompetencyMastery(
    val competencyId: CompetencyId,
    val score: Double,
    val evidenceCount: Int = 0,
    val lastWorkedAt: Instant? = null,
)

data class LearningError(
    val code: String,
    val description: String,
    val occurredAt: Instant,
    val resolved: Boolean = false,
)

data class LearningState(
    val targetCompetencyId: CompetencyId? = null,
    val targetObjectiveId: ObjectiveId? = null,
    val mastery: List<CompetencyMastery> = emptyList(),
    val lastAnswer: AnswerEvaluation? = null,
    val recentErrors: List<LearningError> = emptyList(),
    val attempts: Int = 0,
    val strategiesUsed: List<PedagogicalStrategy> = emptyList(),
    val nextAction: PedagogicalStrategy? = null,
)

data class PedagogicalConstraints(
    val maxSentences: Int = 5,
    val maxWords: Int = 120,
    val includeExample: Boolean = false,
    val requireCitation: Boolean = true,
    val askFollowUp: Boolean = false,
    val simplifyVocabulary: Boolean = false,
    val revealFullSolution: Boolean = false,
    val allowedBoardActions: Set<BoardActionType> = emptySet(),
)

data class PedagogicalDecision(
    val strategy: PedagogicalStrategy,
    val reasonCode: String,
    val targetCompetencyId: CompetencyId? = null,
    val difficulty: DifficultyLevel = DifficultyLevel.STANDARD,
    val constraints: PedagogicalConstraints = PedagogicalConstraints(),
    val nextExpectedInput: ExpectedInput = ExpectedInput.TEXT,
)

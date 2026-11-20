package bi.mwalimu.orchestrator.runtime.persistence

import bi.mwalimu.orchestrator.model.BoardActionSource
import bi.mwalimu.orchestrator.model.BoardActionType
import bi.mwalimu.orchestrator.model.BoardTextStyle
import bi.mwalimu.orchestrator.model.ConversationRole
import bi.mwalimu.orchestrator.model.ExpectedInput
import bi.mwalimu.orchestrator.model.IntentType
import bi.mwalimu.orchestrator.model.LessonStatus
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.SessionStatus
import kotlinx.serialization.Serializable

/**
 * Représentation persistée du snapshot de session.
 *
 * Ce DTO est volontairement séparé des modèles publics : les modèles de
 * domaine ne portent aucune annotation de sérialisation et le format de
 * stockage peut évoluer avec une migration explicite.
 *
 * Tous les champs optionnels doivent conserver une valeur par défaut afin
 * qu'une migration puisse compléter d'anciens documents.
 */
@Serializable
data class SessionSnapshotDto(
    val schemaVersion: Int = 1,
    val sessionId: String,
    val studentId: String,
    val status: SessionStatus,
    val language: String,
    val grade: String,
    val currentModuleId: String? = null,
    val currentLessonId: String? = null,
    val currentActivityId: String? = null,
    val currentExerciseId: String? = null,
    val lessonProgress: LessonProgressDto? = null,
    val learningState: LearningStateDto = LearningStateDto(),
    val conversationSummary: ConversationSummaryDto? = null,
    val recentTurns: List<ConversationTurnDto> = emptyList(),
    val lastBoardActions: List<BoardActionDto> = emptyList(),
    val createdAt: String,
    val updatedAt: String,
    val lastInteractionAt: String,
)

@Serializable
data class LessonProgressDto(
    val lessonId: String,
    val currentActivityId: String? = null,
    val completedActivityIds: List<String> = emptyList(),
    val status: LessonStatus,
    val updatedAt: String,
)

@Serializable
data class LearningStateDto(
    val targetCompetencyId: String? = null,
    val targetObjectiveId: String? = null,
    val mastery: List<CompetencyMasteryDto> = emptyList(),
    val lastAnswer: AnswerEvaluationDto? = null,
    val recentErrors: List<LearningErrorDto> = emptyList(),
    val attempts: Int = 0,
    val strategiesUsed: List<PedagogicalStrategy> = emptyList(),
    val nextAction: PedagogicalStrategy? = null,
)

@Serializable
data class CompetencyMasteryDto(
    val competencyId: String,
    val score: Double,
    val evidenceCount: Int = 0,
    val lastWorkedAt: String? = null,
)

@Serializable
data class AnswerEvaluationDto(
    val correct: Boolean,
    val score: Double,
    val normalizedAnswer: String = "",
    val matchedAnswer: String? = null,
    val errorTags: List<String> = emptyList(),
    val attemptNumber: Int = 1,
    val evaluatedAt: String,
)

@Serializable
data class LearningErrorDto(
    val code: String,
    val description: String,
    val occurredAt: String,
    val resolved: Boolean = false,
)

@Serializable
data class ConversationSummaryDto(
    val text: String,
    val summarizedTurnCount: Int,
    val updatedAt: String,
)

@Serializable
data class ConversationTurnDto(
    val turnId: String? = null,
    val role: ConversationRole,
    val text: String,
    val intent: IntentType? = null,
    val occurredAt: String,
)

@Serializable
data class BoardPositionDto(
    val x: Float,
    val y: Float,
)

/**
 * DTO plat des actions de tableau.
 *
 * Un DTO polymorphe fermerait le format à chaque nouvel type d'action. Le
 * couple [type] + champs optionnels reste simple à migrer ; le mapper vérifie
 * que les champs obligatoires de chaque variante sont présents.
 */
@Serializable
data class BoardActionDto(
    val type: BoardActionType,
    val actionId: String,
    val order: Int,
    val source: BoardActionSource,
    val text: String? = null,
    val style: BoardTextStyle? = null,
    val position: BoardPositionDto? = null,
    val letter: String? = null,
    val script: String? = null,
    val syllable: String? = null,
    val resourceId: String? = null,
    val altText: String? = null,
    val caption: String? = null,
    val targetId: String? = null,
    val colorHex: String? = null,
    val durationMs: Long? = null,
    val points: List<BoardPositionDto> = emptyList(),
    val strokeWidth: Float? = null,
    val stepId: String? = null,
    val title: String? = null,
    val body: String? = null,
    val answer: String? = null,
    val transcript: String? = null,
    val prompt: String? = null,
    val expectedInput: ExpectedInput? = null,
)

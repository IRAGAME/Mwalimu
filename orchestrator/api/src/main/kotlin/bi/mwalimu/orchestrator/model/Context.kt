package bi.mwalimu.orchestrator.model

import java.time.Instant

data class LearnerPreferences(
    val explanationPace: ExplanationPace = ExplanationPace.NORMAL,
    val prefersExamples: Boolean = true,
    val audioEnabled: Boolean = true,
)

data class LearnerProfile(
    val studentId: StudentId,
    val grade: GradeLevel,
    val preferredLanguage: LanguageCode,
    val mastery: List<CompetencyMastery> = emptyList(),
    val strengths: List<CompetencyId> = emptyList(),
    val difficulties: List<CompetencyId> = emptyList(),
    val preferences: LearnerPreferences = LearnerPreferences(),
    val updatedAt: Instant,
)

data class ConversationTurn(
    val turnId: TurnId? = null,
    val role: ConversationRole,
    val text: String,
    val intent: IntentType? = null,
    val occurredAt: Instant,
)

data class ConversationSummary(
    val text: String,
    val summarizedTurnCount: Int,
    val updatedAt: Instant,
)

data class SessionContext(
    val sessionId: SessionId,
    val studentId: StudentId,
    val status: SessionStatus,
    val language: LanguageCode,
    val currentModuleId: ModuleId? = null,
    val currentLessonId: LessonId? = null,
    val currentActivityId: ActivityId? = null,
    val currentExerciseId: ExerciseId? = null,
    val currentObjectiveId: ObjectiveId? = null,
    val learningState: LearningState,
)

data class ContextBudget(
    val maxInputTokens: Int,
    val maxHistoryTurns: Int,
    val maxEvidenceCharacters: Int,
    val reservedOutputTokens: Int,
)

data class TurnContext(
    val normalizedInput: NormalizedInput,
    val intent: IntentResult,
    val learnerProfile: LearnerProfile,
    val session: SessionContext,
    val recentConversation: List<ConversationTurn>,
    val conversationSummary: ConversationSummary? = null,
    val lesson: Lesson? = null,
    val budget: ContextBudget,
    val estimatedTokensUsed: Int = 0,
)

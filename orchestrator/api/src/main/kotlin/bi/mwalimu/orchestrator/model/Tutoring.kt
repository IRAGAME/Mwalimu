package bi.mwalimu.orchestrator.model

import java.time.Instant

data class TutorWarning(
    val code: String,
    val message: String,
)

data class Citation(
    val resourceId: ResourceId,
    val passageId: PassageId? = null,
    val title: String,
    val locator: String? = null,
    val validationStatus: ValidationStatus,
    val quote: String? = null,
)

data class TutorTurn(
    val turnId: TurnId,
    val sessionId: SessionId,
    val assistantText: String,
    val speechText: String,
    val strategy: PedagogicalStrategy,
    val citations: List<Citation> = emptyList(),
    val boardActions: List<BoardAction> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val expectedInput: ExpectedInput = ExpectedInput.TEXT,
    val warnings: List<TutorWarning> = emptyList(),
    val generatedAt: Instant,
)

data class ExplainRequest(
    val studentId: StudentId,
    val sessionId: SessionId,
    val concept: String,
    val language: LanguageCode,
)

data class SimplifyRequest(
    val studentId: StudentId,
    val sessionId: SessionId,
    val originalExplanation: String? = null,
    val lessonId: LessonId? = null,
    val language: LanguageCode,
)

data class HintRequest(
    val studentId: StudentId,
    val sessionId: SessionId,
    val exerciseId: ExerciseId? = null,
    val language: LanguageCode,
)

data class StartLessonRequest(
    val studentId: StudentId,
    val lessonId: LessonId,
    val language: LanguageCode,
    val objectiveId: ObjectiveId? = null,
)

data class ActivityCompletionRequest(
    val sessionId: SessionId,
    val activityId: ActivityId,
    val evidence: String? = null,
)

data class StartExerciseRequest(
    val sessionId: SessionId,
    val lessonId: LessonId? = null,
    val competencyId: CompetencyId? = null,
    val language: LanguageCode,
)

data class SubmitAnswerRequest(
    val sessionId: SessionId,
    val exerciseId: ExerciseId,
    val answer: String,
    val language: LanguageCode,
)

data class CorrectionRequest(
    val sessionId: SessionId,
    val exerciseId: ExerciseId,
    val answer: String? = null,
    val language: LanguageCode,
)

data class CreateSessionRequest(
    val studentId: StudentId,
    val language: LanguageCode,
    val grade: GradeLevel? = null,
    val initialLessonId: LessonId? = null,
    val moduleId: ModuleId? = null,
)

data class ResumeSessionRequest(
    val studentId: StudentId,
    val sessionId: SessionId,
)

data class LessonStartResult(
    val session: SessionSnapshot,
    val lesson: Lesson,
    val plan: LessonPlan,
    val turn: TutorTurn,
)

data class ActivityResult(
    val session: SessionSnapshot,
    val activityId: ActivityId,
    val nextActivityId: ActivityId? = null,
    val lessonCompleted: Boolean = false,
)

data class ExerciseStartResult(
    val session: SessionSnapshot,
    val exercise: Exercise,
    val turn: TutorTurn? = null,
)

data class ExerciseResult(
    val session: SessionSnapshot,
    val evaluation: AnswerEvaluation,
    val feedback: TutorTurn? = null,
    val nextAction: ExerciseNextAction,
)

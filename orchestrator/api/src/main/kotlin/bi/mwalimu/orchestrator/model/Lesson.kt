package bi.mwalimu.orchestrator.model

import java.time.Instant

data class LearningObjective(
    val objectiveId: ObjectiveId,
    val description: String,
    val competencyId: CompetencyId,
    val successCriteria: List<String> = emptyList(),
)

data class Competency(
    val competencyId: CompetencyId,
    val label: String,
    val description: String,
)

data class Lesson(
    val lessonId: LessonId,
    val moduleId: ModuleId,
    val title: String,
    val language: LanguageCode,
    val grade: GradeLevel,
    val objectives: List<LearningObjective>,
    val competencies: List<Competency>,
    val resourceIds: List<ResourceId> = emptyList(),
    val summary: String = "",
    val validationStatus: ValidationStatus,
    val provenance: Provenance,
    val version: String,
)

data class PlannedActivity(
    val activityId: ActivityId,
    val type: LessonActivityType,
    val title: String,
    val objectiveIds: List<ObjectiveId> = emptyList(),
    val resourceIds: List<ResourceId> = emptyList(),
    val exerciseIds: List<ExerciseId> = emptyList(),
    val estimatedDurationSeconds: Int = 0,
    val completionRule: CompletionRule = CompletionRule.VIEWED,
)

data class LessonPlan(
    val lessonId: LessonId,
    val activities: List<PlannedActivity>,
    val version: String,
)

data class LessonProgress(
    val lessonId: LessonId,
    val currentActivityId: ActivityId? = null,
    val completedActivityIds: List<ActivityId> = emptyList(),
    val status: LessonStatus = LessonStatus.NOT_STARTED,
    val updatedAt: Instant,
)

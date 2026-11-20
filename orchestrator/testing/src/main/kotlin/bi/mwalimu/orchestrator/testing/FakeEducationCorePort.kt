package bi.mwalimu.orchestrator.testing

import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.CurriculumSearchRequest
import bi.mwalimu.orchestrator.model.CurriculumSearchResult
import bi.mwalimu.orchestrator.model.EducationCoreCapabilities
import bi.mwalimu.orchestrator.model.Exercise
import bi.mwalimu.orchestrator.model.ExerciseId
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.LearningResource
import bi.mwalimu.orchestrator.model.Lesson
import bi.mwalimu.orchestrator.model.LessonId
import bi.mwalimu.orchestrator.model.LessonPlan
import bi.mwalimu.orchestrator.model.ResourceId
import bi.mwalimu.orchestrator.spi.EducationCorePort

class FakeEducationCorePort(
    private val lesson: Lesson = NeutralFixtures.lesson,
    private val lessonPlan: LessonPlan = NeutralFixtures.lessonPlan,
    private val exercise: Exercise = NeutralFixtures.exercise,
    private val resource: LearningResource = NeutralFixtures.learningResource,
) : EducationCorePort {

    var lastSearchRequest: CurriculumSearchRequest? = null
        private set
    var searchResult: CurriculumSearchResult = CurriculumSearchResult(
        hits = listOf(NeutralFixtures.searchHit),
        coreVersion = "demo-core-1.0",
    )
    var searchError: OrchestratorError? = null

    override suspend fun capabilities(): OrchestratorResult<EducationCoreCapabilities> =
        OrchestratorResult.Success(
            EducationCoreCapabilities(
                coreVersion = "demo-core-1.0",
                apiVersion = "1.0",
                supportedLanguages = setOf(NeutralFixtures.language),
                supportedGrades = setOf(NeutralFixtures.grade),
            ),
        )

    override suspend fun search(request: CurriculumSearchRequest): OrchestratorResult<CurriculumSearchResult> {
        lastSearchRequest = request
        val failure = searchError
        return if (failure != null) {
            OrchestratorResult.Failure(failure)
        } else {
            OrchestratorResult.Success(searchResult)
        }
    }

    override suspend fun getLesson(
        lessonId: LessonId,
        language: LanguageCode,
    ): OrchestratorResult<Lesson> =
        if (lessonId == lesson.lessonId && language == lesson.language) {
            OrchestratorResult.Success(lesson)
        } else {
            failure(OrchestratorErrorCode.RESOURCE_NOT_FOUND, "Lesson not found: ${lessonId.value}")
        }

    override suspend fun getLessonPlan(
        lessonId: LessonId,
        language: LanguageCode,
    ): OrchestratorResult<LessonPlan> =
        if (lessonId == lessonPlan.lessonId) {
            OrchestratorResult.Success(lessonPlan)
        } else {
            failure(OrchestratorErrorCode.RESOURCE_NOT_FOUND, "Lesson plan not found: ${lessonId.value}")
        }

    override suspend fun getExercise(exerciseId: ExerciseId): OrchestratorResult<Exercise> =
        if (exerciseId == exercise.exerciseId) {
            OrchestratorResult.Success(exercise)
        } else {
            failure(OrchestratorErrorCode.RESOURCE_NOT_FOUND, "Exercise not found: ${exerciseId.value}")
        }

    override suspend fun getResource(resourceId: ResourceId): OrchestratorResult<LearningResource> =
        if (resourceId == resource.resourceId) {
            OrchestratorResult.Success(resource)
        } else {
            failure(OrchestratorErrorCode.RESOURCE_NOT_FOUND, "Resource not found: ${resourceId.value}")
        }
}

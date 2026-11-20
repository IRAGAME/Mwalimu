package bi.mwalimu.orchestrator.spi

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

/**
 * Unique porte d'entrée de l'Orchestrateur vers MWALIMU EDUCATION CORE.
 *
 * Aucune implémentation ne doit lire directement les fichiers internes de
 * l'Education Core. L'adaptateur concret mappe l'API publique de l'Education
 * Core vers ce contrat.
 */
interface EducationCorePort {
    suspend fun capabilities(): OrchestratorResult<EducationCoreCapabilities>

    suspend fun search(request: CurriculumSearchRequest): OrchestratorResult<CurriculumSearchResult>

    suspend fun getLesson(
        lessonId: LessonId,
        language: LanguageCode,
    ): OrchestratorResult<Lesson>

    suspend fun getLessonPlan(
        lessonId: LessonId,
        language: LanguageCode,
    ): OrchestratorResult<LessonPlan>

    suspend fun getExercise(exerciseId: ExerciseId): OrchestratorResult<Exercise>

    suspend fun getResource(resourceId: ResourceId): OrchestratorResult<LearningResource>
}

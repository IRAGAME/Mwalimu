package bi.mwalimu.app.orchestrator

import bi.mwalimu.education.core.DefaultEducationCore
import bi.mwalimu.education.core.repository.FilesystemContentSource
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.AnswerSpec
import bi.mwalimu.orchestrator.model.CurriculumFilters
import bi.mwalimu.orchestrator.model.CurriculumSearchRequest
import bi.mwalimu.orchestrator.model.ExerciseId
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.LessonId
import bi.mwalimu.orchestrator.model.ModuleId
import bi.mwalimu.orchestrator.model.ResourceId
import bi.mwalimu.orchestrator.model.ValidationStatus
import bi.mwalimu.orchestrator.runtime.integration.EducationCoreAdapter
import java.nio.file.Paths
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FrenchOrchestrationTest {

    private val root = Paths.get(
        requireNotNull(System.getProperty("education.contentDir")) {
            "education.contentDir doit être défini par la tâche Gradle de test"
        },
    )
    private val education = EducationCoreAdapter(
        DefaultEducationCore(FilesystemContentSource(root)),
    )
    private val moduleId = ModuleId("BI-G7-FRA-001")
    private val lessonId = LessonId("FRA-G7-047")

    @Test
    fun `real education core maps the French grammar lesson exercises and resource`() = runTest {
        val plan = success(education.getLessonPlan(lessonId, LanguageCode.FRENCH))
        assertEquals(8, plan.activities.size)
        assertEquals(8, plan.activities.flatMap { activity -> activity.exerciseIds }.distinct().size)

        val first = success(education.getExercise(ExerciseId("EX-FRA-G7-047-Q1")))
        assertEquals(lessonId, first.lessonId)
        assertEquals(ValidationStatus.RECONSTRUCTED, first.validationStatus)
        assertTrue(first.answerSpec is AnswerSpec.MultipleChoice)
        assertEquals(
            setOf("A"),
            (first.answerSpec as AnswerSpec.MultipleChoice).correctOptionIds,
        )

        val pronoun = success(education.getExercise(ExerciseId("EX-FRA-G7-047-Q8")))
        assertEquals(
            setOf("B"),
            (pronoun.answerSpec as AnswerSpec.MultipleChoice).correctOptionIds,
        )

        val resource = success(education.getResource(ResourceId("RES-FRA-G7-047-FICHE")))
        assertEquals("resources/FRA-G7-047-fiche.md", resource.localAssetId)
        assertEquals(LanguageCode.FRENCH, resource.language)
    }

    @Test
    fun `search finds the French lesson with reconstructed provenance`() = runTest {
        val hits = success(
            education.search(
                CurriculumSearchRequest(
                    query = "Quand écrit-on leur et leurs ?",
                    language = LanguageCode.FRENCH,
                    filters = CurriculumFilters(
                        moduleId = moduleId,
                        validationStatuses = setOf(ValidationStatus.RECONSTRUCTED),
                    ),
                ),
            ),
        )

        assertFalse(hits.hits.isEmpty())
        assertTrue(hits.hits.all { hit -> hit.lessonId == lessonId })
        assertTrue(
            hits.hits.all { hit ->
                hit.validationStatus == ValidationStatus.RECONSTRUCTED
            },
        )
    }

    private fun <T> success(result: OrchestratorResult<T>): T = when (result) {
        is OrchestratorResult.Success -> result.value
        is OrchestratorResult.Failure -> {
            fail("Échec inattendu : ${result.error.code} — ${result.error.debugMessage}")
            error("unreachable")
        }
    }
}

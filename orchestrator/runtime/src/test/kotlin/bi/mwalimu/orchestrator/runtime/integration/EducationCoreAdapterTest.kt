package bi.mwalimu.orchestrator.runtime.integration

import bi.mwalimu.education.core.DefaultEducationCore
import bi.mwalimu.education.core.repository.FilesystemContentSource
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.AnswerSpec
import bi.mwalimu.orchestrator.model.CurriculumContentType
import bi.mwalimu.orchestrator.model.CurriculumFilters
import bi.mwalimu.orchestrator.model.CurriculumSearchRequest
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.LessonId
import bi.mwalimu.orchestrator.model.ModuleId
import bi.mwalimu.orchestrator.model.ValidationStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path

class EducationCoreAdapterTest {

    private val root = educationRoot()
    private val adapter = EducationCoreAdapter(
        DefaultEducationCore(FilesystemContentSource(root)),
    )

    @Test
    fun `capabilities and lesson are mapped without upgrading draft content`() = runTest {
        val capabilities = success(adapter.capabilities())
        assertTrue(capabilities.supportedLanguages.contains(LanguageCode("rn")))
        assertTrue(capabilities.supportedLanguages.contains(LanguageCode("fr")))

        val lesson = success(
            adapter.getLesson(LessonId("KIR-G1-001"), LanguageCode("rn")),
        )
        assertEquals(LessonId("KIR-G1-001"), lesson.lessonId)
        assertEquals(ModuleId("BI-G1-KIR-001"), lesson.moduleId)
        assertEquals(LanguageCode("rn"), lesson.language)
        assertEquals(ValidationStatus.RECONSTRUCTED, lesson.validationStatus)
        assertEquals(
            bi.mwalimu.orchestrator.model.SourceType.RECONSTRUCTED,
            lesson.provenance.sourceType,
        )
        assertTrue(lesson.objectives.isNotEmpty())
        assertTrue(lesson.resourceIds.isNotEmpty())
    }

    @Test
    fun `lesson plan and open exercise keep manual review semantics`() = runTest {
        val plan = success(
            adapter.getLessonPlan(LessonId("KIR-G1-001"), LanguageCode("rn")),
        )
        assertTrue(plan.activities.isNotEmpty())
        assertTrue(plan.activities.any { activity -> activity.exerciseIds.isNotEmpty() })

        val exerciseId = plan.activities
            .flatMap { activity -> activity.exerciseIds }
            .first()
        val exercise = success(adapter.getExercise(exerciseId))

        assertEquals(LessonId("KIR-G1-001"), exercise.lessonId)
        assertEquals(ValidationStatus.RECONSTRUCTED, exercise.validationStatus)
        assertTrue(exercise.answerSpec is AnswerSpec.Rubric)
        assertTrue(exercise.hints.isEmpty())
    }

    @Test
    fun `search refuses reconstructed content by default and returns it when explicitly allowed`() =
        runTest {
            val defaultRequest = CurriculumSearchRequest(
                query = "Kirundi",
                language = LanguageCode("rn"),
            )
            val defaultResult = success(adapter.search(defaultRequest))
            assertTrue(defaultResult.hits.isEmpty())

            val reconstructed = success(
                adapter.search(
                    defaultRequest.copy(
                        filters = CurriculumFilters(
                            validationStatuses = setOf(ValidationStatus.RECONSTRUCTED),
                        ),
                    ),
                ),
            )
            assertFalse(reconstructed.hits.isEmpty())
            assertTrue(
                reconstructed.hits.all { hit ->
                    hit.validationStatus == ValidationStatus.RECONSTRUCTED
                },
            )
            assertTrue(
                reconstructed.hits.all { hit ->
                    hit.language == LanguageCode("rn")
                },
            )
        }

    @Test
    fun `math module is searchable with natural language and stays reconstructed`() = runTest {
        val result = success(
            adapter.search(
                CurriculumSearchRequest(
                    query = "Comment simplifier une fraction ?",
                    language = LanguageCode("fr"),
                    filters = CurriculumFilters(
                        moduleId = ModuleId("BI-G8-MAT-001"),
                        validationStatuses = setOf(ValidationStatus.RECONSTRUCTED),
                    ),
                ),
            ),
        )

        assertTrue(result.hits.isNotEmpty())
        assertTrue(result.hits.any { hit -> hit.lessonId == LessonId("MAT-G8-001") })
        assertTrue(
            result.hits.all { hit ->
                hit.lessonId?.value?.startsWith("MAT-G8-") == true &&
                    hit.validationStatus == ValidationStatus.RECONSTRUCTED
            },
        )
    }

    @Test
    fun `lesson content filter excludes exercise choices from evidence search`() = runTest {
        val result = success(
            adapter.search(
                CurriculumSearchRequest(
                    query = "Pourquoi le lac Tanganyika est-il menacé ?",
                    language = LanguageCode("fr"),
                    filters = CurriculumFilters(
                        moduleId = ModuleId("BI-G6-FRA-001"),
                        contentTypes = setOf(CurriculumContentType.LESSON),
                        validationStatuses = setOf(ValidationStatus.RECONSTRUCTED),
                    ),
                ),
            ),
        )

        assertTrue(result.hits.isNotEmpty())
        assertTrue(
            result.hits.none { hit ->
                hit.title == "Quel est le thème principal du texte ?"
            },
        )
    }

    @Test
    fun `missing resources and lessons return structured errors`() = runTest {
        val missingLesson = adapter.getLesson(
            LessonId("KIR-G1-999"),
            LanguageCode("rn"),
        )
        assertTrue(missingLesson is OrchestratorResult.Failure)

        val missingResource = adapter.getResource(
            bi.mwalimu.orchestrator.model.ResourceId("RES-UNKNOWN"),
        )
        assertTrue(missingResource is OrchestratorResult.Failure)
    }

    private fun <T> success(result: OrchestratorResult<T>): T = when (result) {
        is OrchestratorResult.Success -> result.value
        is OrchestratorResult.Failure -> throw AssertionError(
            "Expected success, got ${result.error.code}: ${result.error.debugMessage}",
        )
    }

    private companion object {
        fun educationRoot(): Path {
            var current = Path.of(System.getProperty("user.dir")).toAbsolutePath()
            repeat(6) {
                val candidate = current.resolve("app/src/main/assets/education")
                if (Files.isDirectory(candidate)) return candidate
                current = current.parent ?: current
            }
            error("Could not locate app/src/main/assets/education from user.dir")
        }
    }
}

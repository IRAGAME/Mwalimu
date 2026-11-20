package bi.mwalimu.app.orchestrator

import bi.mwalimu.ai.engine.DeterministicSourceAiEngine
import bi.mwalimu.education.core.DefaultEducationCore
import bi.mwalimu.education.core.repository.FilesystemContentSource
import bi.mwalimu.orchestrator.core.session.DeterministicSessionManager
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.AnswerSpec
import bi.mwalimu.orchestrator.model.CreateSessionRequest
import bi.mwalimu.orchestrator.model.CurriculumFilters
import bi.mwalimu.orchestrator.model.CurriculumSearchRequest
import bi.mwalimu.orchestrator.model.ExerciseId
import bi.mwalimu.orchestrator.model.GradeLevel
import bi.mwalimu.orchestrator.model.InputId
import bi.mwalimu.orchestrator.model.InputType
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.LessonId
import bi.mwalimu.orchestrator.model.ModuleId
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.ResourceId
import bi.mwalimu.orchestrator.model.StartExerciseRequest
import bi.mwalimu.orchestrator.model.StartLessonRequest
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.model.StudentInput
import bi.mwalimu.orchestrator.model.SubmitAnswerRequest
import bi.mwalimu.orchestrator.model.ValidationStatus
import bi.mwalimu.orchestrator.runtime.DefaultMwalimuOrchestrator
import bi.mwalimu.orchestrator.runtime.integration.EducationCoreAdapter
import bi.mwalimu.orchestrator.testing.FixedClock
import bi.mwalimu.orchestrator.testing.InMemoryLearnerProfileStorePort
import bi.mwalimu.orchestrator.testing.InMemorySessionStorePort
import bi.mwalimu.orchestrator.testing.RecordingLogger
import bi.mwalimu.orchestrator.testing.SequentialIdGenerator
import java.nio.file.Paths
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class EntrepreneurshipOrchestrationTest {

    private val root = Paths.get(
        requireNotNull(System.getProperty("education.contentDir")) {
            "education.contentDir doit être défini par la tâche Gradle de test"
        },
    )
    private val education = EducationCoreAdapter(
        DefaultEducationCore(FilesystemContentSource(root)),
    )
    private val config = OrchestratorConfig(allowReconstructedContent = true)
    private val moduleId = ModuleId("BI-G7-ENT-001")
    private val lessonId = LessonId("ENT-G7-024")

    @Test
    fun `real education core maps the entrepreneurship lesson exercises and resource`() = runTest {
        val plan = success(education.getLessonPlan(lessonId, LanguageCode.FRENCH))
        assertEquals(8, plan.activities.size)
        assertEquals(8, plan.activities.flatMap { activity -> activity.exerciseIds }.distinct().size)

        val first = success(education.getExercise(ExerciseId("EX-ENT-G7-024-Q1")))
        assertEquals(lessonId, first.lessonId)
        assertEquals(ValidationStatus.RECONSTRUCTED, first.validationStatus)
        assertTrue(first.answerSpec is AnswerSpec.MultipleChoice)
        assertEquals(
            setOf("A"),
            (first.answerSpec as AnswerSpec.MultipleChoice).correctOptionIds,
        )

        val last = success(education.getExercise(ExerciseId("EX-ENT-G7-024-Q8")))
        assertEquals(
            setOf("D"),
            (last.answerSpec as AnswerSpec.MultipleChoice).correctOptionIds,
        )

        val resource = success(education.getResource(ResourceId("RES-ENT-G7-024-FICHE")))
        assertEquals("resources/ENT-G7-024-fiche.md", resource.localAssetId)
        assertEquals(LanguageCode.FRENCH, resource.language)
    }

    @Test
    fun `search finds the entrepreneurship lesson with reconstructed provenance`() = runTest {
        val hits = success(
            education.search(
                CurriculumSearchRequest(
                    query = "Quelles sont les qualités d'un entrepreneur ?",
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

    @Test
    fun `real orchestrator tutors and corrects the entrepreneurship lesson`() = runTest {
        val clock = FixedClock()
        val ids = SequentialIdGenerator()
        val sessionStore = InMemorySessionStorePort()
        val profileStore = InMemoryLearnerProfileStorePort()
        val logger = RecordingLogger()
        val manager = DeterministicSessionManager(
            store = sessionStore,
            clock = clock,
            idGenerator = ids,
            profileStore = profileStore,
            config = config,
            logger = logger,
        )
        val orchestrator = DefaultMwalimuOrchestrator(
            educationCore = education,
            aiEngine = DeterministicSourceAiEngine(),
            sessionManager = manager,
            profileStore = profileStore,
            clock = clock,
            idGenerator = ids,
            config = config,
            logger = logger,
        )
        val studentId = StudentId("student-entrepreneurship-test")
        val session = success(
            orchestrator.sessions.create(
                CreateSessionRequest(
                    studentId = studentId,
                    language = LanguageCode.FRENCH,
                    grade = GradeLevel("G7"),
                    moduleId = moduleId,
                ),
            ),
        )

        val turn = success(
            orchestrator.conversation.process(
                StudentInput(
                    inputId = InputId("input-entrepreneurship-1"),
                    studentId = studentId,
                    sessionId = session.sessionId,
                    type = InputType.TEXT,
                    content = "Quelles sont les qualités d'un entrepreneur ?",
                    language = LanguageCode.FRENCH,
                    timestamp = clock.now(),
                ),
            ),
        )
        assertTrue(turn.assistantText.isNotBlank())
        assertTrue(turn.citations.isNotEmpty())
        assertTrue(turn.warnings.none { warning -> warning.code == "SOURCE_UNAVAILABLE" })
        assertTrue(
            turn.warnings.any { warning -> warning.code == "RECONSTRUCTED_CONTENT" },
        )

        success(
            orchestrator.learning.startLesson(
                StartLessonRequest(
                    studentId = studentId,
                    lessonId = lessonId,
                    language = LanguageCode.FRENCH,
                ),
            ),
        )
        val started = success(
            orchestrator.exercises.startExercise(
                StartExerciseRequest(
                    sessionId = session.sessionId,
                    lessonId = lessonId,
                    language = LanguageCode.FRENCH,
                ),
            ),
        )
        assertEquals("EX-ENT-G7-024-Q1", started.exercise.exerciseId.value)

        val result = success(
            orchestrator.exercises.submitAnswer(
                SubmitAnswerRequest(
                    sessionId = session.sessionId,
                    exerciseId = started.exercise.exerciseId,
                    answer = "A",
                    language = LanguageCode.FRENCH,
                ),
            ),
        )
        assertTrue(result.evaluation.correct)

        val profile = success(profileStore.get(studentId))
        assertTrue(profile != null)
        assertTrue(profile!!.mastery.isNotEmpty())
    }

    private fun <T> success(result: OrchestratorResult<T>): T = when (result) {
        is OrchestratorResult.Success -> result.value
        is OrchestratorResult.Failure -> {
            fail("Échec inattendu : ${result.error.code} — ${result.error.debugMessage}")
            error("unreachable")
        }
    }
}

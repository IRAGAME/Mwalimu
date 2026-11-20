package bi.mwalimu.app.orchestrator

import androidx.compose.ui.graphics.Color
import bi.mwalimu.app.content.DemoChapter
import bi.mwalimu.app.content.DemoMathEducationCorePort
import bi.mwalimu.app.content.DemoExample
import bi.mwalimu.app.content.DemoQuestion
import bi.mwalimu.app.content.DemoSection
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
import bi.mwalimu.orchestrator.model.StudentInput
import bi.mwalimu.orchestrator.model.SubmitAnswerRequest
import bi.mwalimu.orchestrator.model.ValidationStatus
import bi.mwalimu.ai.engine.DeterministicSourceAiEngine
import bi.mwalimu.orchestrator.runtime.DefaultMwalimuOrchestrator
import bi.mwalimu.orchestrator.testing.FixedClock
import bi.mwalimu.orchestrator.testing.InMemoryLearnerProfileStorePort
import bi.mwalimu.orchestrator.testing.InMemorySessionStorePort
import bi.mwalimu.orchestrator.testing.RecordingLogger
import bi.mwalimu.orchestrator.testing.SequentialIdGenerator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoMathOrchestrationTest {

    private val chapter = DemoChapter(
        id = "math8-fractions",
        title = "Les fractions",
        shortTitle = "Fractions",
        summary = "Une fraction représente une part d'un tout.",
        emoji = "🍕",
        accent = Color(0xFFB76E3B),
        accentSoft = Color(0xFFF4E3D4),
        progress = 0.2f,
        duration = "12 min",
        level = "8e",
        sections = listOf(
            DemoSection(
                heading = "Comparer deux fractions",
                body = "Pour comparer deux fractions, on peut les mettre au même dénominateur.",
            ),
        ),
        keyPoints = listOf(
            "Le dénominateur indique le nombre de parts égales.",
            "Le numérateur indique le nombre de parts prises.",
        ),
        example = DemoExample(
            statement = "Partage une galette en quatre parts égales et prends trois parts.",
            steps = listOf("On partage en 4.", "On prend 3 parts."),
            answer = "La fraction obtenue est 3/4.",
        ),
        questions = listOf(
            DemoQuestion(
                prompt = "Quelle fraction représente trois parts sur quatre ?",
                options = listOf("2/4", "3/4", "4/3"),
                correctIndex = 1,
                explanation = "Trois parts sur quatre s'écrivent 3/4.",
                difficulty = 1,
            ),
        ),
        subjectLabel = "Mathématiques",
    )

    private val education = DemoMathEducationCorePort(listOf(chapter))
    private val config = OrchestratorConfig(allowReconstructedContent = true)

    @Test
    fun `search keeps reconstructed provenance and filters by module and lesson`() = runTest {
        val defaultSearch = success(
            education.search(
                CurriculumSearchRequest(
                    query = "fractions",
                    language = LanguageCode.FRENCH,
                ),
            ),
        )
        assertTrue(defaultSearch.hits.isEmpty())

        val reconstructedSearch = success(
            education.search(
                CurriculumSearchRequest(
                    query = "fractions",
                    language = LanguageCode.FRENCH,
                    filters = CurriculumFilters(
                        moduleId = MODULE_ID,
                        validationStatuses = setOf(ValidationStatus.RECONSTRUCTED),
                    ),
                ),
            ),
        )
        assertFalse(reconstructedSearch.hits.isEmpty())
        assertTrue(reconstructedSearch.hits.all { hit -> hit.lessonId == LESSON_ID })
        assertTrue(
            reconstructedSearch.hits.all { hit ->
                hit.validationStatus == ValidationStatus.RECONSTRUCTED
            },
        )
        assertNotNull(reconstructedSearch.hits.first().locator)
    }

    @Test
    fun `lesson plan and closed exercise are mapped for deterministic correction`() = runTest {
        val plan = success(
            education.getLessonPlan(LESSON_ID, LanguageCode.FRENCH),
        )
        assertEquals(2, plan.activities.size)
        assertEquals(
            EXERCISE_ID,
            plan.activities.flatMap { activity -> activity.exerciseIds }.single(),
        )

        val exercise = success(education.getExercise(EXERCISE_ID))
        assertEquals(LESSON_ID, exercise.lessonId)
        assertEquals(ValidationStatus.RECONSTRUCTED, exercise.validationStatus)
        val answerSpec = exercise.answerSpec
        assertTrue(answerSpec is AnswerSpec.MultipleChoice)
        assertEquals(
            setOf("b"),
            (answerSpec as AnswerSpec.MultipleChoice).correctOptionIds,
        )

        val resource = success(education.getResource(ResourceId("resource-math8-fractions")))
        assertEquals("curriculum/math_8e.json#math8-fractions", resource.localAssetId)
    }

    @Test
    fun `real orchestrator answers from demo source and corrects an exercise`() = runTest {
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
        val session = success(
            orchestrator.sessions.create(
                CreateSessionRequest(
                    studentId = STUDENT_ID,
                    language = LanguageCode.FRENCH,
                    grade = GradeLevel("8e"),
                    moduleId = MODULE_ID,
                ),
            ),
        )

        val turn = success(
            orchestrator.conversation.process(
                StudentInput(
                    inputId = InputId("input-demo-1"),
                    studentId = STUDENT_ID,
                    sessionId = session.sessionId,
                    type = InputType.TEXT,
                    content = "Explique-moi les fractions",
                    language = LanguageCode.FRENCH,
                    timestamp = clock.now(),
                ),
            ),
        )
        assertTrue(turn.assistantText.isNotBlank())
        assertTrue(turn.citations.isNotEmpty())
        assertTrue(turn.warnings.none { warning -> warning.code == "SOURCE_UNAVAILABLE" })

        success(
            orchestrator.learning.startLesson(
                StartLessonRequest(
                    studentId = STUDENT_ID,
                    lessonId = LESSON_ID,
                    language = LanguageCode.FRENCH,
                ),
            ),
        )
        success(
            orchestrator.exercises.startExercise(
                StartExerciseRequest(
                    sessionId = session.sessionId,
                    lessonId = LESSON_ID,
                    language = LanguageCode.FRENCH,
                ),
            ),
        )
        val result = success(
            orchestrator.exercises.submitAnswer(
                SubmitAnswerRequest(
                    sessionId = session.sessionId,
                    exerciseId = EXERCISE_ID,
                    answer = "b",
                    language = LanguageCode.FRENCH,
                ),
            ),
        )
        assertTrue(result.evaluation.correct)

        val profile = success(profileStore.get(STUDENT_ID))
        assertNotNull(profile)
        assertTrue(profile!!.mastery.isNotEmpty())
    }

    @Test
    fun `tutor controller restores history and sends through the orchestrator`() = runTest {
        val clock = FixedClock()
        val ids = SequentialIdGenerator()
        val sessionStore = InMemorySessionStorePort()
        val profileStore = InMemoryLearnerProfileStorePort()
        val manager = DeterministicSessionManager(
            store = sessionStore,
            clock = clock,
            idGenerator = ids,
            profileStore = profileStore,
            config = config,
        )
        val orchestrator = DefaultMwalimuOrchestrator(
            educationCore = education,
            aiEngine = DeterministicSourceAiEngine(),
            sessionManager = manager,
            profileStore = profileStore,
            clock = clock,
            idGenerator = ids,
            config = config,
        )
        val controller = TutorSessionController(
            orchestrator = orchestrator,
            studentId = STUDENT_ID,
            language = LanguageCode.FRENCH,
            grade = GradeLevel("8e"),
            moduleId = MODULE_ID,
            welcomeMessage = "Bienvenue",
        )

        controller.restore()
        controller.send("Explique-moi les fractions")

        val state = controller.state.value
        assertEquals(3, state.messages.size)
        assertTrue(state.messages[1].fromUser)
        assertTrue(state.messages[2].sources.isNotEmpty())
        assertFalse(state.isSending)

        val restored = TutorSessionController(
            orchestrator = orchestrator,
            studentId = STUDENT_ID,
            language = LanguageCode.FRENCH,
            grade = GradeLevel("8e"),
            moduleId = MODULE_ID,
            welcomeMessage = "Bienvenue",
        )
        restored.restore()
        assertEquals(3, restored.state.value.messages.size)
        assertEquals("Explique-moi les fractions", restored.state.value.messages[1].text)
        assertTrue(restored.state.value.messages[2].warnings.isNotEmpty())
    }

    @Test
    fun `async tutor result stays on the application scope`() = runTest {
        val clock = FixedClock()
        val ids = SequentialIdGenerator()
        val sessionStore = InMemorySessionStorePort()
        val profileStore = InMemoryLearnerProfileStorePort()
        val manager = DeterministicSessionManager(
            store = sessionStore,
            clock = clock,
            idGenerator = ids,
            profileStore = profileStore,
            config = config,
        )
        val orchestrator = DefaultMwalimuOrchestrator(
            educationCore = education,
            aiEngine = DeterministicSourceAiEngine(),
            sessionManager = manager,
            profileStore = profileStore,
            clock = clock,
            idGenerator = ids,
            config = config,
        )
        val controller = TutorSessionController(
            orchestrator = orchestrator,
            studentId = STUDENT_ID,
            language = LanguageCode.FRENCH,
            grade = GradeLevel("8e"),
            moduleId = MODULE_ID,
            welcomeMessage = "Bienvenue",
            scope = this,
        )

        val answer = controller.sendAsyncWithResult("Explique-moi les fractions").await()

        assertNotNull(answer)
        assertEquals(3, controller.state.value.messages.size)
        assertFalse(controller.state.value.isSending)
    }

    private fun <T> success(result: OrchestratorResult<T>): T = when (result) {
        is OrchestratorResult.Success -> result.value
        is OrchestratorResult.Failure -> throw AssertionError(
            "Expected success, got ${result.error.code}: ${result.error.debugMessage}",
        )
    }

    private companion object {
        val STUDENT_ID = bi.mwalimu.orchestrator.model.StudentId("student-demo")
        val MODULE_ID = ModuleId("module-math-8e")
        val LESSON_ID = LessonId("math8-fractions")
        val EXERCISE_ID = ExerciseId("exercise-math8-fractions-q1")
    }
}

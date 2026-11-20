package bi.mwalimu.education.core

import bi.mwalimu.education.core.api.LessonResult
import bi.mwalimu.education.core.api.ResourceResult
import bi.mwalimu.education.core.api.SearchContentType
import bi.mwalimu.education.core.api.SearchFilters
import bi.mwalimu.education.core.model.InMemoryProgressStore
import bi.mwalimu.education.core.model.LessonId
import bi.mwalimu.education.core.model.ResourceId
import bi.mwalimu.education.core.repository.EducationContentRepository
import bi.mwalimu.education.core.repository.FilesystemContentSource
import bi.mwalimu.education.core.validation.ContentValidator
import java.nio.file.Paths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PilotContentTest {
    private val root = Paths.get(
        requireNotNull(System.getProperty("education.contentDir")) {
            "education.contentDir doit être défini par la tâche Gradle de test"
        },
    )
    private val source = FilesystemContentSource(root)
    private val repository = EducationContentRepository(source)
    private val validator = ContentValidator(source)

    @Test
    fun `pilot content parses and passes business validation`() {
        val library = repository.loadLibrary()
        assertEquals(4, library.modules.size)
        val entry = library.modules.single { it.moduleId.value == "BI-G1-KIR-001" }

        val bundle = repository.loadBundle(entry)
        assertEquals(10, bundle.module.lessons.size)
        assertEquals(4, bundle.lessons.size)
        assertEquals(10, bundle.resources.resources.size)
        assertEquals(9, bundle.allExercises.size)
        assertEquals(1, bundle.assessments.assessments.size)
        assertEquals("PASS", bundle.validationReport.technical.status.name)

        val outcome = validator.validate(bundle)
        assertEquals(
            outcome.errors.joinToString("\n") { "${it.code}: ${it.message}" },
            0,
            outcome.errors.size,
        )
        assertEquals(
            outcome.warnings.joinToString("\n") { "${it.code}: ${it.message}" },
            0,
            outcome.warnings.size,
        )
    }

    @Test
    fun `math module parses and passes business validation`() {
        val library = repository.loadLibrary()
        val entry = library.modules.single { it.moduleId.value == "BI-G8-MAT-001" }
        val bundle = repository.loadBundle(entry)

        assertEquals(4, bundle.module.lessons.size)
        assertEquals(4, bundle.lessons.size)
        assertEquals(4, bundle.resources.resources.size)
        assertEquals(20, bundle.allExercises.size)
        assertEquals(1, bundle.assessments.assessments.size)
        assertEquals("PASS", bundle.validationReport.technical.status.name)

        val outcome = validator.validate(bundle)
        assertEquals(
            outcome.errors.joinToString("\n") { "${it.code}: ${it.message}" },
            0,
            outcome.errors.size,
        )
        assertEquals(
            outcome.warnings.joinToString("\n") { "${it.code}: ${it.message}" },
            0,
            outcome.warnings.size,
        )
    }

    @Test
    fun `french module parses and passes business validation`() {
        val library = repository.loadLibrary()
        val entry = library.modules.single { it.moduleId.value == "BI-G6-FRA-001" }
        val bundle = repository.loadBundle(entry)

        assertEquals(1, bundle.module.lessons.size)
        assertEquals(1, bundle.lessons.size)
        assertEquals(1, bundle.resources.resources.size)
        assertEquals(8, bundle.allExercises.size)
        assertEquals(1, bundle.assessments.assessments.size)
        assertEquals("PASS", bundle.validationReport.technical.status.name)

        val lesson = bundle.lessons.values.single()
        assertEquals("FRA-G6-001", lesson.lessonId.value)
        assertEquals("fr", lesson.language.value)
        assertEquals(45, lesson.estimatedDurationMinutes)
        assertEquals(5, lesson.exercises.count { it.choices.size >= 2 })
        assertEquals(2, lesson.exercises.count { it.answerMode.name == "HUMAN_REVIEW" })
        assertTrue(lesson.content.any { it.text?.contains("lac Tanganyika", ignoreCase = true) == true })

        val outcome = validator.validate(bundle)
        assertEquals(
            outcome.errors.joinToString("\n") { "${it.code}: ${it.message}" },
            0,
            outcome.errors.size,
        )
        assertEquals(
            outcome.warnings.joinToString("\n") { "${it.code}: ${it.message}" },
            0,
            outcome.warnings.size,
        )
    }

    @Test
    fun `french grammar module parses and passes business validation`() {
        val library = repository.loadLibrary()
        val entry = library.modules.single { it.moduleId.value == "BI-G5-FRA-001" }
        val bundle = repository.loadBundle(entry)

        assertEquals(1, bundle.module.lessons.size)
        assertEquals(1, bundle.lessons.size)
        assertEquals(1, bundle.resources.resources.size)
        assertEquals(8, bundle.allExercises.size)
        assertEquals(1, bundle.assessments.assessments.size)
        assertEquals("PASS", bundle.validationReport.technical.status.name)

        val lesson = bundle.lessons.values.single()
        assertEquals("FRA-G5-001", lesson.lessonId.value)
        assertEquals("Les types de phrases", lesson.title)
        assertEquals("fr", lesson.language.value)
        assertEquals(45, lesson.estimatedDurationMinutes)
        assertEquals(7, lesson.activities.size)
        assertEquals(8, lesson.exercises.count { exercise -> exercise.choices.size >= 2 })
        assertEquals("Annonce des quatre types", lesson.activities.first().title)
        assertEquals("Questions et correction", lesson.activities.last().title)
        val typeActivities = lesson.activities.drop(1).take(4)
        assertTrue(
            typeActivities.all { activity ->
                activity.instructions.contains("Qu'est-ce qu'une phrase", ignoreCase = true)
            },
        )
        assertTrue(
            typeActivities.all { activity ->
                activity.instructions.contains("Pourquoi ces phrases", ignoreCase = true)
            },
        )
        assertTrue(
            typeActivities.all { activity ->
                activity.instructions.contains("Répète avec moi", ignoreCase = true)
            },
        )
        assertTrue(
            typeActivities.all { activity ->
                activity.instructions.contains("Je répète", ignoreCase = true)
            },
        )
        assertTrue(
            lesson.activities.none { activity ->
                activity.instructions.contains("Écoute l'explication", ignoreCase = true)
            },
        )
        assertTrue(
            lesson.exercises.all { exercise -> exercise.answerMode.name == "DETERMINISTIC" },
        )
        assertTrue(
            lesson.content.any { block ->
                block.text?.contains("Ciza", ignoreCase = true) == true
            },
        )
        assertTrue(
            lesson.content.any { block ->
                block.text?.contains("déclarative", ignoreCase = true) == true
            },
        )
        val first = lesson.exercises.single { exercise ->
            exercise.exerciseId.value == "EX-FRA-G5-001-Q1"
        }
        assertEquals(listOf("A"), first.correctChoiceIds.map { choice -> choice.value })
        val last = lesson.exercises.single { exercise ->
            exercise.exerciseId.value == "EX-FRA-G5-001-Q8"
        }
        assertEquals(listOf("C"), last.correctChoiceIds.map { choice -> choice.value })
        assertEquals("FORMATIVE", requireNotNull(lesson.assessment).type.name)

        val outcome = validator.validate(bundle)
        assertEquals(
            outcome.errors.joinToString("\n") { "${it.code}: ${it.message}" },
            0,
            outcome.errors.size,
        )
        assertEquals(
            outcome.warnings.joinToString("\n") { "${it.code}: ${it.message}" },
            0,
            outcome.warnings.size,
        )
    }

    @Test
    fun `french lesson content is searchable offline`() {
        val core = DefaultEducationCore(source, InMemoryProgressStore())
        val moduleId = bi.mwalimu.education.core.model.ModuleId("BI-G6-FRA-001")
        val hits = core.search(
            "Pourquoi le lac Tanganyika est-il menacé ?",
            SearchFilters(moduleId = moduleId, types = setOf(SearchContentType.LESSON)),
        )

        assertEquals("FRA-G6-001", hits.first().lessonId?.value)
        val excerpt = hits.first().excerpt
        assertTrue(
            "L'extrait doit contenir la pollution : $excerpt",
            excerpt.contains("déchets", ignoreCase = true) ||
                excerpt.contains("eaux usées", ignoreCase = true),
        )
        assertTrue(
            "L'extrait doit contenir la déforestation et l'érosion : $excerpt",
            excerpt.contains("déforestation", ignoreCase = true) &&
                excerpt.contains("érosion", ignoreCase = true),
        )
        assertTrue(
            "L'extrait doit contenir la surpêche : $excerpt",
            excerpt.contains("surpêche", ignoreCase = true),
        )
        assertTrue(
            "L'extrait ne doit pas reprendre un choix d'exercice : $excerpt",
            !excerpt.contains("paniers", ignoreCase = true),
        )
    }

    @Test
    fun `french grammar lesson content is searchable offline`() {
        val core = DefaultEducationCore(source, InMemoryProgressStore())
        val moduleId = bi.mwalimu.education.core.model.ModuleId("BI-G5-FRA-001")
        val hits = core.search(
            "Quels sont les types de phrases ?",
            SearchFilters(moduleId = moduleId, types = setOf(SearchContentType.LESSON)),
        )

        assertEquals("FRA-G5-001", hits.first().lessonId?.value)
        val excerpt = hits.first().excerpt
        assertTrue(
            "L'extrait doit porter sur les phrases et leur intention : $excerpt",
            excerpt.contains("phrase", ignoreCase = true) &&
                (
                    excerpt.contains("question", ignoreCase = true) ||
                        excerpt.contains("information", ignoreCase = true) ||
                        excerpt.contains("ordre", ignoreCase = true)
                    ),
        )
    }

    @Test
    fun `education core distinguishes available planned and missing lessons`() {
        val core = DefaultEducationCore(source, InMemoryProgressStore())

        val available = core.lesson(LessonId("KIR-G1-001"))
        assertTrue(available is LessonResult.Available)
        assertEquals("KIR-G1-001", (available as LessonResult.Available).lesson.lessonId.value)

        val planned = core.lesson(LessonId("KIR-G1-005"))
        assertTrue(planned is LessonResult.Planned)
        assertEquals("KIR-G1-005", (planned as LessonResult.Planned).summary.lessonId.value)

        val missing = core.lesson(LessonId("KIR-G1-999"))
        assertTrue(missing is LessonResult.Missing)
    }

    @Test
    fun `education core reports resource availability without substitution`() {
        val core = DefaultEducationCore(source, InMemoryProgressStore())

        val demo = core.resource(ResourceId("RES-DEMO-FR-001"))
        assertTrue(demo is ResourceResult.Available)
        assertEquals("fr", (demo as ResourceResult.Available).resource.language.value)

        val missing = core.resource(ResourceId("RES-KIR-G1-001-IMG-01"))
        assertTrue(missing is ResourceResult.Missing)
    }

    @Test
    fun `search stays offline and returns catalog metadata`() {
        val core = DefaultEducationCore(source, InMemoryProgressStore())
        val hits = core.search("Kirundi")
        assertTrue(hits.isNotEmpty())
        assertTrue(hits.all { it.moduleId.value == "BI-G1-KIR-001" })
    }

    @Test
    fun `search can filter exercises and assessments offline`() {
        val core = DefaultEducationCore(source, InMemoryProgressStore())
        val exercises = core.search("tableau", SearchFilters(types = setOf(SearchContentType.EXERCISE)))
        assertTrue(exercises.isNotEmpty())
        assertTrue(exercises.all { it.type == SearchContentType.EXERCISE })
        val assessments = core.search("évaluation", SearchFilters(types = setOf(SearchContentType.ASSESSMENT)))
        assertTrue(assessments.all { it.type == SearchContentType.ASSESSMENT })
        val modules = core.search("Kirundi", SearchFilters(types = setOf(SearchContentType.MODULE)))
        assertTrue(modules.isNotEmpty())
        assertTrue(modules.all { it.type == SearchContentType.MODULE })
    }

    @Test
    fun `search understands natural language questions with accents and stop words`() {
        val core = DefaultEducationCore(source, InMemoryProgressStore())
        val moduleId = bi.mwalimu.education.core.model.ModuleId("BI-G8-MAT-001")

        val fractions = core.search(
            "Comment simplifier une fraction ?",
            SearchFilters(moduleId = moduleId, types = setOf(SearchContentType.LESSON)),
        )
        assertEquals("MAT-G8-001", fractions.first().lessonId?.value)

        val pythagore = core.search(
            "theoreme de pythagore",
            SearchFilters(moduleId = moduleId, types = setOf(SearchContentType.LESSON)),
        )
        assertEquals("MAT-G8-003", pythagore.first().lessonId?.value)

        val equations = core.search(
            "equation du premier degre",
            SearchFilters(moduleId = moduleId, types = setOf(SearchContentType.LESSON)),
        )
        assertEquals("MAT-G8-002", equations.first().lessonId?.value)

        val pourcentages = core.search(
            "pourcentage reduction prix",
            SearchFilters(moduleId = moduleId, types = setOf(SearchContentType.LESSON)),
        )
        assertEquals("MAT-G8-004", pourcentages.first().lessonId?.value)
    }
}

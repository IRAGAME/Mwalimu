package bi.mwalimu.app.content

import bi.mwalimu.education.core.DefaultEducationCore
import bi.mwalimu.education.core.model.ModuleId
import bi.mwalimu.education.core.repository.FilesystemContentSource
import java.nio.file.Paths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EducationCoreContentSourceTest {
    private val root = Paths.get(
        requireNotNull(System.getProperty("education.contentDir")) {
            "education.contentDir doit être défini par la tâche Gradle de test"
        },
    )
    private val core = DefaultEducationCore(FilesystemContentSource(root))
    private val source = EducationCoreContentSource(core)
    private val entrepreneurshipSource = EducationCoreContentSource(
        core = core,
        moduleIds = listOf(ModuleId("BI-G7-ENT-001")),
    )
    private val frenchSource = EducationCoreContentSource(
        core = core,
        moduleIds = listOf(ModuleId("BI-G7-FRA-001")),
    )

    @Test
    fun `maps all embedded modules to the chapter model in library order`() {
        val chapters = source.chapters()

        assertEquals(listOf("ENT-G7-024", "FRA-G7-047"), chapters.map { chapter -> chapter.id })
        assertEquals(
            listOf("Entrepreneuriat", "Français"),
            chapters.map { chapter -> chapter.subjectLabel },
        )
    }

    @Test
    fun `maps the real education core entrepreneurship module to the chapter model`() {
        val chapters = entrepreneurshipSource.chapters()

        assertEquals(listOf("ENT-G7-024"), chapters.map { chapter -> chapter.id })
        val chapter = chapters.single()
        assertEquals("Les qualités d'un entrepreneur", chapter.title)
        assertEquals("7e année fondamentale", chapter.level)
        assertEquals("Entrepreneuriat", chapter.subjectLabel)
        assertEquals("45 min", chapter.duration)
        assertEquals(8, chapter.sections.size)
        assertEquals(8, chapter.questions.size)
        assertEquals("Question de départ", chapter.sections.first().heading)
        assertEquals("Questions et correction", chapter.sections.last().heading)
        assertTrue(
            chapter.sections.any { section ->
                section.body.contains("quelles sont les qualités d'un entrepreneur", ignoreCase = true)
            },
        )
        assertTrue(
            chapter.sections.any { section ->
                section.body.contains("dix qualités", ignoreCase = true)
            },
        )
        assertTrue(chapter.keyPoints.any { point -> point.contains("créativité", ignoreCase = true) })
        assertTrue(chapter.example.statement.contains("Ngerageze", ignoreCase = true))
        assertTrue(chapter.example.steps.isNotEmpty())
        assertTrue(chapter.example.answer.contains("détermination", ignoreCase = true))
        assertEquals(
            "Contenu reconstruit, non validé par un enseignant.",
            chapter.contentNotice,
        )
    }

    @Test
    fun `maps the eight entrepreneurship questions with their correct indexes`() {
        val chapter = entrepreneurshipSource.chapters().single()

        assertEquals("EX-ENT-G7-024-Q1", chapter.questions.first().exerciseId)
        assertEquals(listOf("A", "B", "C", "D"), chapter.questions.first().choiceIds)
        assertEquals(
            listOf(0, 1, 2, 3, 0, 1, 2, 3),
            chapter.questions.map { question -> question.correctIndex },
        )
        assertTrue(chapter.questions.all { question -> question.options.size == 4 })
        assertTrue(chapter.questions.all { question -> question.options[question.correctIndex].isNotBlank() })

        val evaluator = QuizAnswerEvaluator()
        assertTrue(evaluator.evaluate(chapter.questions.first(), selectedIndex = 0).correct)
        assertFalse(evaluator.evaluate(chapter.questions.first(), selectedIndex = 1).correct)
        assertTrue(evaluator.evaluate(chapter.questions.last(), selectedIndex = 3).correct)
    }

    @Test
    fun `maps the French grammar lesson and its eight questions`() {
        val chapter = frenchSource.chapters().single()

        assertEquals("FRA-G7-047", chapter.id)
        assertEquals("L'emploi de leur et leurs", chapter.title)
        assertEquals("7e année fondamentale", chapter.level)
        assertEquals("Français", chapter.subjectLabel)
        assertEquals("45 min", chapter.duration)
        assertEquals(8, chapter.sections.size)
        assertEquals(8, chapter.questions.size)
        assertEquals("Question de départ", chapter.sections.first().heading)
        assertEquals("Questions et correction", chapter.sections.last().heading)
        assertTrue(
            chapter.sections.any { section ->
                section.body.contains("quand écrit-on", ignoreCase = true)
            },
        )
        assertTrue(chapter.keyPoints.any { point -> point.contains("adjectif possessif", ignoreCase = true) })
        assertTrue(chapter.keyPoints.any { point -> point.contains("pronom personnel", ignoreCase = true) })
        assertTrue(chapter.example.statement.contains("nid", ignoreCase = true))
        assertTrue(chapter.example.answer.contains("pronom personnel", ignoreCase = true))
        assertEquals(
            "Contenu reconstruit, non validé par un enseignant.",
            chapter.contentNotice,
        )
        assertEquals(
            listOf(0, 1, 0, 0, 1, 0, 1, 1),
            chapter.questions.map { question -> question.correctIndex },
        )

        val evaluator = QuizAnswerEvaluator()
        assertTrue(evaluator.evaluate(chapter.questions.first(), selectedIndex = 0).correct)
        assertFalse(evaluator.evaluate(chapter.questions.first(), selectedIndex = 1).correct)
    }

    @Test
    fun `keeps the human repetition and comprehension routine in both G7 lessons`() {
        listOf(entrepreneurshipSource.chapters().single(), frenchSource.chapters().single())
            .forEach { chapter ->
                val script = chapter.sections.joinToString(separator = "\n") { section -> section.body }
                assertTrue(
                    "${chapter.id} doit inviter l'élève à répéter",
                    script.contains("Répète après moi", ignoreCase = true),
                )
                assertTrue(
                    "${chapter.id} doit vérifier la compréhension",
                    script.contains("As-tu compris", ignoreCase = true) ||
                        script.contains("Est-ce que tu as compris", ignoreCase = true),
                )
                assertTrue(
                    "${chapter.id} doit proposer de mettre en pause",
                    script.contains("mets en pause", ignoreCase = true) ||
                        script.contains("mettre en pause", ignoreCase = true),
                )
            }
    }

    @Test
    fun `answers French grammar questions from the lesson without the language model`() {
        val answerer = LessonAnswerer(source.chapters())

        val rule = requireNotNull(answerer.answer("Quelle est la différence entre leur et leurs ?"))
        assertTrue(rule.text.contains("adjectif possessif", ignoreCase = true))
        assertTrue(rule.text.contains("pronom personnel", ignoreCase = true))
        assertTrue(rule.sourceTitle.contains("L'emploi de leur et leurs", ignoreCase = true))

        val pronoun = requireNotNull(answerer.answer("Quand leur est-il un pronom ?"))
        assertTrue(pronoun.text.contains("verbe", ignoreCase = true))
        assertTrue(pronoun.text.contains("sans s", ignoreCase = true))

        val adjective = requireNotNull(answerer.answer("Comment accorder leur avec le nom ?"))
        assertTrue(adjective.text.contains("nom au pluriel", ignoreCase = true))
        assertTrue(adjective.text.contains("leurs cahiers", ignoreCase = true))

        val singular = requireNotNull(answerer.answer("Que devient leur au singulier ?"))
        assertTrue(singular.text.contains("lui", ignoreCase = true))

        val example = requireNotNull(answerer.answer("Donne un exemple avec leur"))
        assertTrue(example.text.contains("nid", ignoreCase = true))

        val noS = requireNotNull(answerer.answer("Le pronom leur prend-il un s au pluriel ?"))
        assertTrue(noS.text.contains("toujours sans s", ignoreCase = true))

        val pronunciation = requireNotNull(answerer.answer("Comment prononce-t-on leur et leurs ?"))
        assertTrue(pronunciation.text.contains("même façon", ignoreCase = true))
        assertTrue(pronunciation.text.contains("ne s'entend pas", ignoreCase = true))
        assertTrue(pronunciation.text.contains("avec un s", ignoreCase = true))

        assertNull(answerer.answer("Raconte-moi une histoire"))
    }

    @Test
    fun `answers common entrepreneurship questions from the lesson without the language model`() {
        val answerer = LessonAnswerer(entrepreneurshipSource.chapters())

        val recap = requireNotNull(answerer.answer("Quelles sont les qualités d'un entrepreneur ?"))
        listOf(
            "créativité",
            "remise en question",
            "vision",
            "détermination",
            "organisation",
            "patience",
            "confiance en soi",
            "compréhension",
            "responsabilité",
            "leadership",
        ).forEach { quality ->
            assertTrue(recap.text.contains(quality, ignoreCase = true))
        }
        assertTrue(recap.sourceTitle.contains("Répète avec moi", ignoreCase = true))
        assertTrue(recap.warning.contains("leçon", ignoreCase = true))

        val definition = requireNotNull(answerer.answer("Qu'est-ce qu'un entrepreneur ?"))
        assertTrue(definition.text.contains("imagine, organise et réalise", ignoreCase = true))
        assertTrue(definition.sourceTitle.contains("Définition", ignoreCase = true))

        val creativity = requireNotNull(answerer.answer("Qu'est-ce que la créativité ?"))
        assertTrue(creativity.text.contains("idées nouvelles", ignoreCase = true))
        assertTrue(creativity.sourceTitle.contains("Premières qualités", ignoreCase = true))

        val determination = requireNotNull(
            answerer.answer("Pourquoi la détermination est-elle importante ?"),
        )
        assertTrue(determination.text.contains("surmonter les difficultés", ignoreCase = true))

        val responsibility = requireNotNull(
            answerer.answer("Donne un exemple de responsabilité"),
        )
        assertTrue(responsibility.text.contains("respecte les commandes", ignoreCase = true))

        assertNull(answerer.answer("Raconte-moi une histoire"))

        val fallback = answerer.fallbackAnswer()
        assertTrue(fallback.text.contains("MWALIMU", ignoreCase = true))
        assertTrue(fallback.text.contains("entrepreneuriat", ignoreCase = true))
        assertTrue(fallback.warning.contains("cadre", ignoreCase = true))
    }
}

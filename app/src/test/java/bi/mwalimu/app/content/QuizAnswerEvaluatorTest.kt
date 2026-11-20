package bi.mwalimu.app.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizAnswerEvaluatorTest {

    private val evaluator = QuizAnswerEvaluator()

    @Test
    fun `corrects demo questions without explicit choice ids`() {
        val question = DemoQuestion(
            prompt = "Quelle fraction vaut trois quarts ?",
            options = listOf("2/4", "3/4", "4/3"),
            correctIndex = 1,
            explanation = "Trois parts sur quatre s'écrivent 3/4.",
            difficulty = 1,
        )

        assertEquals(listOf("A", "B", "C"), question.resolvedChoiceIds())
        assertTrue(evaluator.evaluate(question, selectedIndex = 1).correct)
        assertFalse(evaluator.evaluate(question, selectedIndex = 0).correct)
    }

    @Test
    fun `uses the stable education core choice ids when present`() {
        val question = DemoQuestion(
            prompt = "Quelle fraction vaut trois quarts ?",
            options = listOf("2/4", "3/4", "4/3"),
            correctIndex = 1,
            explanation = "Trois parts sur quatre s'écrivent 3/4.",
            difficulty = 1,
            exerciseId = "EX-TEST",
            choiceIds = listOf("A", "B", "C"),
        )

        assertTrue(evaluator.evaluate(question, selectedIndex = 1).correct)
        assertFalse(evaluator.evaluate(question, selectedIndex = 2).correct)
    }
}

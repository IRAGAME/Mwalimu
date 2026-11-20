package bi.mwalimu.app.data

import bi.mwalimu.app.data.model.QuizAttempt
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressAggregationTest {

    @Test
    fun `keeps the best percentage for each chapter`() {
        val attempts = listOf(
            attempt(id = 1, chapterId = "MAT-G8-001", score = 3, total = 5),
            attempt(id = 2, chapterId = "MAT-G8-001", score = 4, total = 5),
            attempt(id = 3, chapterId = "MAT-G8-002", score = 1, total = 2),
        )

        assertEquals(
            mapOf("MAT-G8-001" to 80, "MAT-G8-002" to 50),
            attempts.maxPercentageByChapter(),
        )
    }

    @Test
    fun `legacy demo chapters map to stable education core lesson ids`() {
        assertEquals("MAT-G8-001", LEGACY_CHAPTER_ID_MIGRATIONS["math8-fractions"])
        assertEquals("MAT-G8-002", LEGACY_CHAPTER_ID_MIGRATIONS["math8-equations"])
        assertEquals("MAT-G8-003", LEGACY_CHAPTER_ID_MIGRATIONS["math8-pythagore"])
        assertEquals("MAT-G8-004", LEGACY_CHAPTER_ID_MIGRATIONS["math8-pourcentages"])
        assertEquals(4, LEGACY_CHAPTER_ID_MIGRATIONS.size)
    }

    private fun attempt(id: Long, chapterId: String, score: Int, total: Int) = QuizAttempt(
        id = id,
        chapterId = chapterId,
        score = score,
        total = total,
        createdAt = id,
    )
}

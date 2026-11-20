package bi.mwalimu.app.data

import bi.mwalimu.app.data.local.MwalimuDatabase
import bi.mwalimu.app.data.model.LearningStats
import bi.mwalimu.app.data.model.QuizAttempt
import bi.mwalimu.app.data.model.StudySession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.Calendar

class ProgressRepository(private val database: MwalimuDatabase) {

    private val _revision = MutableStateFlow(0L)

    /** Incrémenté après chaque écriture pour rafraîchir les écrans abonnés. */
    val revision: StateFlow<Long> = _revision.asStateFlow()

    suspend fun attempts(): List<QuizAttempt> = withContext(Dispatchers.IO) {
        database.quizAttempts()
    }

    suspend fun chapterPercentages(): Map<String, Int> = withContext(Dispatchers.IO) {
        database.quizAttempts().maxPercentageByChapter()
    }

    suspend fun studySessions(): List<StudySession> = withContext(Dispatchers.IO) {
        database.studySessions()
    }

    suspend fun saveAttempt(chapterId: String, score: Int, total: Int) =
        withContext(Dispatchers.IO) {
            database.saveQuizAttempt(chapterId, score, total)
            notifyChanged()
        }

    suspend fun saveStudySession(startedAt: Long, endedAt: Long, minutes: Int) =
        withContext(Dispatchers.IO) {
            database.saveStudySession(startedAt, endedAt, minutes)
            notifyChanged()
        }

    suspend fun resetLearningData() = withContext(Dispatchers.IO) {
        database.resetLearningData()
        notifyChanged()
    }

    private fun notifyChanged() {
        _revision.value = _revision.value + 1
    }

    suspend fun stats(): LearningStats = withContext(Dispatchers.IO) {
        val attempts = database.quizAttempts()
        val sessions = database.studySessions()
        val average = if (attempts.isEmpty()) 0 else {
            attempts.sumOf { it.percentage } / attempts.size
        }
        LearningStats(
            attempts = attempts.size,
            averagePercentage = average,
            chaptersWorked = attempts.map { it.chapterId }.distinct().size,
            studyMinutes = sessions.sumOf { it.minutes },
            streakDays = computeStreak(
                attempts.map { it.createdAt } + sessions.map { it.startedAt }
            ),
        )
    }

    suspend fun todayStudyMinutes(): Int = withContext(Dispatchers.IO) {
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        database.studySessions()
            .filter { it.startedAt >= startOfDay }
            .sumOf { it.minutes }
    }

    private fun computeStreak(timestamps: List<Long>): Int {
        if (timestamps.isEmpty()) return 0
        val days = timestamps.map { timestamp ->
            Calendar.getInstance().apply {
                timeInMillis = timestamp
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }.distinct().sortedDescending()

        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val oneDay = 24L * 60L * 60L * 1000L

        if (days.first() != today && days.first() != today - oneDay) return 0

        var streak = 1
        var expected = days.first() - oneDay
        for (day in days.drop(1)) {
            if (day == expected) {
                streak++
                expected -= oneDay
            } else if (day < expected) {
                break
            }
        }
        return streak
    }
}

/**
 * Meilleur pourcentage obtenu par chapitre. Utilisé à la fois par l'écran
 * Progrès et par les cartes de chapitre afin d'éviter deux calculs différents.
 */
fun List<QuizAttempt>.maxPercentageByChapter(): Map<String, Int> =
    groupBy { attempt -> attempt.chapterId }
        .mapValues { (_, attempts) -> attempts.maxOfOrNull { attempt -> attempt.percentage } ?: 0 }

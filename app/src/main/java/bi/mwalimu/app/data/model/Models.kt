package bi.mwalimu.app.data.model

data class QuizAttempt(
    val id: Long,
    val chapterId: String,
    val score: Int,
    val total: Int,
    val createdAt: Long,
) {
    val percentage: Int get() = if (total == 0) 0 else (score * 100) / total
}

data class StudySession(
    val id: Long,
    val startedAt: Long,
    val endedAt: Long,
    val minutes: Int,
)

data class LearningStats(
    val attempts: Int = 0,
    val averagePercentage: Int = 0,
    val chaptersWorked: Int = 0,
    val studyMinutes: Int = 0,
    val streakDays: Int = 0,
)

data class StudentProfile(
    val name: String = "",
    val level: String = "7e année fondamentale",
    val dailyGoalMinutes: Int = 15,
    val teacherName: String = "MWALIMU",
    val teacherVoice: String = "Voix locale",
    val onboardingCompleted: Boolean = false,
    val pinHash: String = "",
    val licenseActivated: Boolean = true,
)

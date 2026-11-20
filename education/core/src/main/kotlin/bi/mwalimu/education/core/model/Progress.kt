package bi.mwalimu.education.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Progress(
    @SerialName("lesson_id") val lessonId: LessonId,
    @SerialName("module_id") val moduleId: ModuleId,
    val status: ProgressStatus,
    val score: Int? = null,
    val attempts: Int = 0,
    @SerialName("updated_at") val updatedAt: String,
)

interface ProgressStore {
    fun get(lessonId: LessonId): Progress?
    fun save(progress: Progress): Result<Unit>
}

class InMemoryProgressStore : ProgressStore {
    private val entries = linkedMapOf<LessonId, Progress>()

    override fun get(lessonId: LessonId): Progress? = entries[lessonId]

    override fun save(progress: Progress): Result<Unit> =
        runCatching { entries[progress.lessonId] = progress }
}

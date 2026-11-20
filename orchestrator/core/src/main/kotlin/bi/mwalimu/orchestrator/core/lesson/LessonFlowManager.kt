package bi.mwalimu.orchestrator.core.lesson

import bi.mwalimu.orchestrator.core.common.coreFailure
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.ActivityId
import bi.mwalimu.orchestrator.model.Lesson
import bi.mwalimu.orchestrator.model.LessonPlan
import bi.mwalimu.orchestrator.model.LessonProgress
import bi.mwalimu.orchestrator.model.LessonStatus
import bi.mwalimu.orchestrator.model.PlannedActivity
import java.time.Instant

data class LessonFlowUpdate(
    val progress: LessonProgress,
    val currentActivity: PlannedActivity?,
    val nextActivity: PlannedActivity?,
    val lessonCompleted: Boolean,
)

interface LessonFlowManager {
    fun start(
        lesson: Lesson,
        plan: LessonPlan,
        now: Instant,
    ): OrchestratorResult<LessonFlowUpdate>

    fun advance(
        plan: LessonPlan,
        progress: LessonProgress,
        completedActivityId: ActivityId,
        now: Instant,
    ): OrchestratorResult<LessonFlowUpdate>

    fun currentActivity(
        plan: LessonPlan,
        progress: LessonProgress,
    ): PlannedActivity?

    fun nextActivity(
        plan: LessonPlan,
        progress: LessonProgress,
    ): PlannedActivity?
}

/**
 * Flux de leçon déterministe.
 *
 * Les activités se complètent dans l'ordre du plan. Un appel répété pour une
 * activité déjà terminée est idempotent : il ne fait pas avancer le flux deux
 * fois. Le contenu de l'activité et l'évaluation pédagogique restent hors de
 * ce composant.
 */
class DeterministicLessonFlowManager : LessonFlowManager {

    override fun start(
        lesson: Lesson,
        plan: LessonPlan,
        now: Instant,
    ): OrchestratorResult<LessonFlowUpdate> {
        if (lesson.lessonId != plan.lessonId) {
            return coreFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "Lesson ${lesson.lessonId.value} and plan ${plan.lessonId.value} do not match.",
                recommendedAction = RecoveryAction.SHOW_GENERIC_MESSAGE,
            )
        }
        val first = plan.activities.firstOrNull()
        if (first == null) {
            return coreFailure(
                code = OrchestratorErrorCode.RESOURCE_NOT_FOUND,
                debugMessage = "Lesson plan ${plan.lessonId.value} has no activity.",
                recommendedAction = RecoveryAction.USE_CACHED_LESSON,
            )
        }

        val progress = LessonProgress(
            lessonId = plan.lessonId,
            currentActivityId = first.activityId,
            completedActivityIds = emptyList(),
            status = LessonStatus.IN_PROGRESS,
            updatedAt = now,
        )
        return OrchestratorResult.Success(
            LessonFlowUpdate(
                progress = progress,
                currentActivity = first,
                nextActivity = nextAfter(plan, first.activityId),
                lessonCompleted = false,
            ),
        )
    }

    override fun advance(
        plan: LessonPlan,
        progress: LessonProgress,
        completedActivityId: ActivityId,
        now: Instant,
    ): OrchestratorResult<LessonFlowUpdate> {
        if (progress.lessonId != plan.lessonId) {
            return coreFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "Progress ${progress.lessonId.value} does not belong to plan ${plan.lessonId.value}.",
                recommendedAction = RecoveryAction.SHOW_GENERIC_MESSAGE,
            )
        }
        val activity = plan.activities.firstOrNull { planned ->
            planned.activityId == completedActivityId
        } ?: return coreFailure(
            code = OrchestratorErrorCode.RESOURCE_NOT_FOUND,
            debugMessage = "Activity ${completedActivityId.value} is not in plan ${plan.lessonId.value}.",
            recommendedAction = RecoveryAction.SHOW_GENERIC_MESSAGE,
        )

        if (progress.completedActivityIds.contains(completedActivityId)) {
            return OrchestratorResult.Success(
                update(
                    plan = plan,
                    progress = progress,
                    now = progress.updatedAt,
                ),
            )
        }

        val currentActivityId = progress.currentActivityId
        if (currentActivityId != null && currentActivityId != completedActivityId) {
            return coreFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "Activity ${completedActivityId.value} is not the current activity " +
                    "${currentActivityId.value}.",
                recommendedAction = RecoveryAction.SHOW_GENERIC_MESSAGE,
            )
        }

        val completed = progress.completedActivityIds + activity.activityId
        val next = plan.activities.firstOrNull { planned ->
            planned.activityId !in completed
        }
        val updated = progress.copy(
            currentActivityId = next?.activityId,
            completedActivityIds = completed,
            status = if (next == null) LessonStatus.COMPLETED else LessonStatus.IN_PROGRESS,
            updatedAt = now,
        )
        return OrchestratorResult.Success(
            LessonFlowUpdate(
                progress = updated,
                currentActivity = next,
                nextActivity = next,
                lessonCompleted = next == null,
            ),
        )
    }

    override fun currentActivity(
        plan: LessonPlan,
        progress: LessonProgress,
    ): PlannedActivity? {
        val currentId = progress.currentActivityId ?: return null
        return plan.activities.firstOrNull { activity -> activity.activityId == currentId }
    }

    override fun nextActivity(
        plan: LessonPlan,
        progress: LessonProgress,
    ): PlannedActivity? {
        val currentId = progress.currentActivityId
        if (currentId == null) {
            return plan.activities.firstOrNull { activity ->
                activity.activityId !in progress.completedActivityIds
            }
        }
        return nextAfter(plan, currentId, progress.completedActivityIds)
    }

    private fun update(
        plan: LessonPlan,
        progress: LessonProgress,
        now: Instant,
    ): LessonFlowUpdate {
        val completed = progress.completedActivityIds.toSet()
        val allCompleted = plan.activities.isNotEmpty() &&
            plan.activities.all { activity -> activity.activityId in completed }
        val current = currentActivity(plan, progress)
        val next = nextActivity(plan, progress)
        return LessonFlowUpdate(
            progress = progress.copy(updatedAt = now),
            currentActivity = current,
            nextActivity = next,
            lessonCompleted = progress.status == LessonStatus.COMPLETED || allCompleted,
        )
    }

    private fun nextAfter(
        plan: LessonPlan,
        currentId: ActivityId,
        completed: List<ActivityId> = emptyList(),
    ): PlannedActivity? {
        val currentIndex = plan.activities.indexOfFirst { activity ->
            activity.activityId == currentId
        }
        if (currentIndex < 0) return null
        return plan.activities
            .drop(currentIndex + 1)
            .firstOrNull { activity ->
                activity.activityId !in completed
            }
    }
}

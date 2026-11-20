package bi.mwalimu.orchestrator.core.lesson

import bi.mwalimu.orchestrator.core.failureOrFail
import bi.mwalimu.orchestrator.core.valueOrFail
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.model.LessonPlan
import bi.mwalimu.orchestrator.model.LessonStatus
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonFlowManagerTest {

    private val manager = DeterministicLessonFlowManager()

    @Test
    fun `starts at the first planned activity`() {
        val update = manager.start(
            lesson = NeutralFixtures.lesson,
            plan = NeutralFixtures.lessonPlan,
            now = NeutralFixtures.now,
        ).valueOrFail()

        assertEquals(NeutralFixtures.activityId, update.progress.currentActivityId)
        assertEquals(LessonStatus.IN_PROGRESS, update.progress.status)
        assertEquals(NeutralFixtures.activityId, update.currentActivity?.activityId)
        assertEquals(NeutralFixtures.exerciseActivityId, update.nextActivity?.activityId)
        assertFalse(update.lessonCompleted)
    }

    @Test
    fun `advances to the next activity and completes the lesson`() {
        val started = manager.start(
            lesson = NeutralFixtures.lesson,
            plan = NeutralFixtures.lessonPlan,
            now = NeutralFixtures.now,
        ).valueOrFail()

        val afterExplanation = manager.advance(
            plan = NeutralFixtures.lessonPlan,
            progress = started.progress,
            completedActivityId = NeutralFixtures.activityId,
            now = NeutralFixtures.now.plusSeconds(60),
        ).valueOrFail()

        assertEquals(NeutralFixtures.exerciseActivityId, afterExplanation.progress.currentActivityId)
        assertEquals(listOf(NeutralFixtures.activityId), afterExplanation.progress.completedActivityIds)
        assertEquals(NeutralFixtures.exerciseActivityId, afterExplanation.currentActivity?.activityId)
        assertFalse(afterExplanation.lessonCompleted)

        val afterExercise = manager.advance(
            plan = NeutralFixtures.lessonPlan,
            progress = afterExplanation.progress,
            completedActivityId = NeutralFixtures.exerciseActivityId,
            now = NeutralFixtures.now.plusSeconds(120),
        ).valueOrFail()

        assertNull(afterExercise.progress.currentActivityId)
        assertEquals(LessonStatus.COMPLETED, afterExercise.progress.status)
        assertEquals(2, afterExercise.progress.completedActivityIds.size)
        assertTrue(afterExercise.lessonCompleted)
    }

    @Test
    fun `repeating a completed activity is idempotent`() {
        val started = manager.start(
            lesson = NeutralFixtures.lesson,
            plan = NeutralFixtures.lessonPlan,
            now = NeutralFixtures.now,
        ).valueOrFail()
        val advanced = manager.advance(
            plan = NeutralFixtures.lessonPlan,
            progress = started.progress,
            completedActivityId = NeutralFixtures.activityId,
            now = NeutralFixtures.now.plusSeconds(60),
        ).valueOrFail()

        val repeated = manager.advance(
            plan = NeutralFixtures.lessonPlan,
            progress = advanced.progress,
            completedActivityId = NeutralFixtures.activityId,
            now = NeutralFixtures.now.plusSeconds(120),
        ).valueOrFail()

        assertEquals(advanced.progress.completedActivityIds, repeated.progress.completedActivityIds)
        assertEquals(advanced.progress.currentActivityId, repeated.progress.currentActivityId)
        assertEquals(1, repeated.progress.completedActivityIds.size)
    }

    @Test
    fun `refuses to skip the current activity`() {
        val started = manager.start(
            lesson = NeutralFixtures.lesson,
            plan = NeutralFixtures.lessonPlan,
            now = NeutralFixtures.now,
        ).valueOrFail()

        val error = manager.advance(
            plan = NeutralFixtures.lessonPlan,
            progress = started.progress,
            completedActivityId = NeutralFixtures.exerciseActivityId,
            now = NeutralFixtures.now,
        ).failureOrFail()

        assertEquals(OrchestratorErrorCode.INVALID_REQUEST, error.code)
    }

    @Test
    fun `rejects an unknown activity`() {
        val started = manager.start(
            lesson = NeutralFixtures.lesson,
            plan = NeutralFixtures.lessonPlan,
            now = NeutralFixtures.now,
        ).valueOrFail()

        val error = manager.advance(
            plan = NeutralFixtures.lessonPlan,
            progress = started.progress,
            completedActivityId = bi.mwalimu.orchestrator.model.ActivityId("unknown-activity"),
            now = NeutralFixtures.now,
        ).failureOrFail()

        assertEquals(OrchestratorErrorCode.RESOURCE_NOT_FOUND, error.code)
    }

    @Test
    fun `rejects a plan that belongs to another lesson`() {
        val otherPlan = NeutralFixtures.lessonPlan.copy(
            lessonId = bi.mwalimu.orchestrator.model.LessonId("other-lesson"),
        )

        val error = manager.start(
            lesson = NeutralFixtures.lesson,
            plan = otherPlan,
            now = NeutralFixtures.now,
        ).failureOrFail()

        assertEquals(OrchestratorErrorCode.INVALID_REQUEST, error.code)
    }

    @Test
    fun `rejects an empty plan`() {
        val emptyPlan = LessonPlan(
            lessonId = NeutralFixtures.lessonId,
            activities = emptyList(),
            version = "1.0",
        )

        val error = manager.start(
            lesson = NeutralFixtures.lesson,
            plan = emptyPlan,
            now = NeutralFixtures.now,
        ).failureOrFail()

        assertEquals(OrchestratorErrorCode.RESOURCE_NOT_FOUND, error.code)
    }

    @Test
    fun `exposes the current and next activities`() {
        val started = manager.start(
            lesson = NeutralFixtures.lesson,
            plan = NeutralFixtures.lessonPlan,
            now = NeutralFixtures.now,
        ).valueOrFail()

        assertEquals(
            NeutralFixtures.activityId,
            manager.currentActivity(NeutralFixtures.lessonPlan, started.progress)?.activityId,
        )
        assertEquals(
            NeutralFixtures.exerciseActivityId,
            manager.nextActivity(NeutralFixtures.lessonPlan, started.progress)?.activityId,
        )
    }
}

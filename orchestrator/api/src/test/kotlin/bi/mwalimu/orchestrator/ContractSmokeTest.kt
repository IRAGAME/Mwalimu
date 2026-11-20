package bi.mwalimu.orchestrator

import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.BoardAction
import bi.mwalimu.orchestrator.model.BoardActionId
import bi.mwalimu.orchestrator.model.BoardActionSource
import bi.mwalimu.orchestrator.model.GradeLevel
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.SessionId
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.SessionStatus
import bi.mwalimu.orchestrator.model.StudentId
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContractSmokeTest {

    private val now = Instant.parse("2026-01-01T00:00:00Z")

    @Test
    fun `board action exposes its stable type`() {
        val action = BoardAction.ShowText(
            actionId = BoardActionId("action-1"),
            order = 1,
            source = BoardActionSource.LESSON_CONTENT,
            text = "Bonjour",
        )

        assertEquals(bi.mwalimu.orchestrator.model.BoardActionType.SHOW_TEXT, action.type)
        assertEquals("Bonjour", action.text)
    }

    @Test
    fun `active session snapshot is recoverable`() {
        val snapshot = SessionSnapshot(
            sessionId = SessionId("session-1"),
            studentId = StudentId("student-1"),
            status = SessionStatus.ACTIVE,
            language = LanguageCode.FRENCH,
            grade = GradeLevel("8e"),
            createdAt = now,
            updatedAt = now,
            lastInteractionAt = now,
        )

        assertTrue(snapshot.isRecoverable)
    }

    @Test
    fun `result carries either a value or a structured error`() {
        val result: OrchestratorResult<String> = OrchestratorResult.Success("ok")

        assertEquals("ok", (result as OrchestratorResult.Success).value)
    }
}

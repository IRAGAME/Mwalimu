package bi.mwalimu.orchestrator.model

import java.time.Instant

data class BoardPosition(
    val x: Float,
    val y: Float,
) {
    init {
        require(x in 0f..1f) { "BoardPosition.x must be between 0 and 1" }
        require(y in 0f..1f) { "BoardPosition.y must be between 0 and 1" }
    }
}

sealed interface BoardAction {
    val actionId: BoardActionId
    val order: Int
    val source: BoardActionSource
    val type: BoardActionType

    data class ShowText(
        override val actionId: BoardActionId,
        override val order: Int,
        override val source: BoardActionSource,
        val text: String,
        val style: BoardTextStyle = BoardTextStyle.BODY,
    ) : BoardAction {
        override val type: BoardActionType get() = BoardActionType.SHOW_TEXT
    }

    data class WriteText(
        override val actionId: BoardActionId,
        override val order: Int,
        override val source: BoardActionSource,
        val text: String,
        val position: BoardPosition? = null,
        val style: BoardTextStyle = BoardTextStyle.BODY,
    ) : BoardAction {
        override val type: BoardActionType get() = BoardActionType.WRITE_TEXT
    }

    data class WriteLetter(
        override val actionId: BoardActionId,
        override val order: Int,
        override val source: BoardActionSource,
        val letter: String,
        val script: String = "latin",
        val position: BoardPosition? = null,
    ) : BoardAction {
        override val type: BoardActionType get() = BoardActionType.WRITE_LETTER
    }

    data class WriteSyllable(
        override val actionId: BoardActionId,
        override val order: Int,
        override val source: BoardActionSource,
        val syllable: String,
        val position: BoardPosition? = null,
    ) : BoardAction {
        override val type: BoardActionType get() = BoardActionType.WRITE_SYLLABLE
    }

    data class ShowImage(
        override val actionId: BoardActionId,
        override val order: Int,
        override val source: BoardActionSource,
        val resourceId: ResourceId,
        val altText: String = "",
        val caption: String? = null,
    ) : BoardAction {
        override val type: BoardActionType get() = BoardActionType.SHOW_IMAGE
    }

    data class Highlight(
        override val actionId: BoardActionId,
        override val order: Int,
        override val source: BoardActionSource,
        val targetId: String,
        val colorHex: String,
        val durationMs: Long? = null,
    ) : BoardAction {
        override val type: BoardActionType get() = BoardActionType.HIGHLIGHT
    }

    data class Underline(
        override val actionId: BoardActionId,
        override val order: Int,
        override val source: BoardActionSource,
        val targetId: String,
        val colorHex: String? = null,
    ) : BoardAction {
        override val type: BoardActionType get() = BoardActionType.UNDERLINE
    }

    data class DrawLine(
        override val actionId: BoardActionId,
        override val order: Int,
        override val source: BoardActionSource,
        val points: List<BoardPosition>,
        val colorHex: String? = null,
        val strokeWidth: Float? = null,
    ) : BoardAction {
        override val type: BoardActionType get() = BoardActionType.DRAW_LINE
    }

    data class ClearBoard(
        override val actionId: BoardActionId,
        override val order: Int,
        override val source: BoardActionSource,
    ) : BoardAction {
        override val type: BoardActionType get() = BoardActionType.CLEAR_BOARD
    }

    data class ShowStep(
        override val actionId: BoardActionId,
        override val order: Int,
        override val source: BoardActionSource,
        val stepId: String,
        val title: String,
        val body: String,
    ) : BoardAction {
        override val type: BoardActionType get() = BoardActionType.SHOW_STEP
    }

    data class RevealAnswer(
        override val actionId: BoardActionId,
        override val order: Int,
        override val source: BoardActionSource,
        val answer: String,
    ) : BoardAction {
        override val type: BoardActionType get() = BoardActionType.REVEAL_ANSWER
    }

    data class PlayAudio(
        override val actionId: BoardActionId,
        override val order: Int,
        override val source: BoardActionSource,
        val resourceId: ResourceId,
        val transcript: String? = null,
    ) : BoardAction {
        override val type: BoardActionType get() = BoardActionType.PLAY_AUDIO
    }

    data class WaitForStudent(
        override val actionId: BoardActionId,
        override val order: Int,
        override val source: BoardActionSource,
        val prompt: String,
        val expectedInput: ExpectedInput = ExpectedInput.TEXT,
    ) : BoardAction {
        override val type: BoardActionType get() = BoardActionType.WAIT_FOR_STUDENT
    }
}

data class BoardActionBatch(
    val batchId: BoardBatchId,
    val sessionId: SessionId,
    val actions: List<BoardAction>,
    val requiresStudentAction: Boolean = false,
    val createdAt: Instant,
)

data class BoardState(
    val sessionId: SessionId,
    val actions: List<BoardAction> = emptyList(),
    val activeStepId: String? = null,
    val updatedAt: Instant,
)

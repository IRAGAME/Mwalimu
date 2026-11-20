package bi.mwalimu.orchestrator.runtime.persistence

import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.AnswerEvaluation
import bi.mwalimu.orchestrator.model.BoardAction
import bi.mwalimu.orchestrator.model.BoardActionId
import bi.mwalimu.orchestrator.model.BoardActionSource
import bi.mwalimu.orchestrator.model.BoardPosition
import bi.mwalimu.orchestrator.model.BoardTextStyle
import bi.mwalimu.orchestrator.model.CompetencyMastery
import bi.mwalimu.orchestrator.model.ConversationRole
import bi.mwalimu.orchestrator.model.ConversationSummary
import bi.mwalimu.orchestrator.model.ConversationTurn
import bi.mwalimu.orchestrator.model.ExpectedInput
import bi.mwalimu.orchestrator.model.IntentType
import bi.mwalimu.orchestrator.model.LearningError
import bi.mwalimu.orchestrator.model.LearningState
import bi.mwalimu.orchestrator.model.LessonProgress
import bi.mwalimu.orchestrator.model.LessonStatus
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.TurnId
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class JsonSessionSnapshotCodecTest {

    private val codec = JsonSessionSnapshotCodec()

    @Test
    fun `round trip preserves every persisted field and board action variant`() {
        val snapshot = samples()

        val encoded = codec.encode(snapshot).valueOrFail()
        val decoded = codec.decode(encoded).valueOrFail()

        assertEquals(snapshot, decoded)
        assertTrue(encoded.contains("\"schemaVersion\":1"))
        assertEquals(encoded.toByteArray(StandardCharsets.UTF_8).size, codec.sizeBytes(snapshot))
    }

    @Test
    fun `unknown fields are ignored for forward-compatible readers`() {
        val encoded = codec.encode(samples()).valueOrFail()
        val enriched = encoded.replaceFirst("{", "{\"obsoleteField\":\"ignored\",")

        val decoded = codec.decode(enriched).valueOrFail()

        assertEquals(samples().sessionId, decoded.sessionId)
    }

    @Test
    fun `malformed json returns a persistence error`() {
        val error = codec.decode("{not valid json").failureOrFail()

        assertEquals(OrchestratorErrorCode.PERSISTENCE_FAILED, error.code)
        assertTrue(error.recoverable)
    }

    @Test
    fun `a newer schema is refused explicitly`() {
        val encoded = codec.encode(NeutralFixtures.session).valueOrFail()
        val future = encoded.replaceFirst("\"schemaVersion\":1", "\"schemaVersion\":2")

        val error = codec.decode(future).failureOrFail()

        assertEquals(OrchestratorErrorCode.PERSISTENCE_FAILED, error.code)
        assertTrue(error.debugMessage?.contains("newer") == true)
    }

    @Test
    fun `encode enforces the byte limit`() {
        val tiny = JsonSessionSnapshotCodec(maxSnapshotBytes = 32)

        val error = tiny.encode(NeutralFixtures.session).failureOrFail()

        assertEquals(OrchestratorErrorCode.PERSISTENCE_FAILED, error.code)
        assertTrue(!error.recoverable)
    }

    @Test
    fun `migration chain upgrades an older snapshot`() {
        val oldJson = codec.encode(NeutralFixtures.session).valueOrFail()
        val migration = object : SessionSnapshotMigration {
            override val fromVersion: Int = 1
            override val toVersion: Int = 2

            override fun migrate(snapshot: SessionSnapshotDto): SessionSnapshotDto = snapshot.copy(
                conversationSummary = ConversationSummaryDto(
                    text = "Résumé migré.",
                    summarizedTurnCount = 0,
                    updatedAt = snapshot.updatedAt,
                ),
            )
        }
        val migratedCodec = JsonSessionSnapshotCodec(
            currentSchemaVersion = 2,
            migrations = listOf(migration),
        )

        val decoded = migratedCodec.decode(oldJson).valueOrFail()

        assertEquals(2, decoded.schemaVersion)
        assertEquals("Résumé migré.", decoded.conversationSummary?.text)
        assertEquals(NeutralFixtures.session.sessionId, decoded.sessionId)
    }

    @Test
    fun `missing migration is refused`() {
        val oldJson = codec.encode(NeutralFixtures.session).valueOrFail()
        val migratedCodec = JsonSessionSnapshotCodec(currentSchemaVersion = 2)

        val error = migratedCodec.decode(oldJson).failureOrFail()

        assertEquals(OrchestratorErrorCode.PERSISTENCE_FAILED, error.code)
        assertTrue(error.debugMessage?.contains("No session migration") == true)
    }

    @Test
    fun `invalid timestamp is reported as a persistence error`() {
        val encoded = codec.encode(NeutralFixtures.session).valueOrFail()
        val invalid = encoded.replaceFirst(
            NeutralFixtures.session.createdAt.toString(),
            "not-an-instant",
        )

        val error = codec.decode(invalid).failureOrFail()

        assertEquals(OrchestratorErrorCode.PERSISTENCE_FAILED, error.code)
    }

    private fun samples(): SessionSnapshot {
        val now = NeutralFixtures.now
        return NeutralFixtures.session.copy(
            currentExerciseId = NeutralFixtures.exerciseId,
            updatedAt = now.plusSeconds(90),
            lastInteractionAt = now.plusSeconds(90),
            lessonProgress = LessonProgress(
                lessonId = NeutralFixtures.lessonId,
                currentActivityId = NeutralFixtures.exerciseActivityId,
                completedActivityIds = listOf(NeutralFixtures.activityId),
                status = LessonStatus.IN_PROGRESS,
                updatedAt = now.plusSeconds(60),
            ),
            learningState = LearningState(
                targetCompetencyId = NeutralFixtures.competencyId,
                targetObjectiveId = NeutralFixtures.objectiveId,
                mastery = listOf(
                    CompetencyMastery(
                        competencyId = NeutralFixtures.competencyId,
                        score = 0.75,
                        evidenceCount = 3,
                        lastWorkedAt = now.plusSeconds(30),
                    ),
                ),
                lastAnswer = AnswerEvaluation(
                    correct = false,
                    score = 0.0,
                    normalizedAnswer = "a",
                    matchedAnswer = null,
                    errorTags = listOf("incorrect_option"),
                    attemptNumber = 2,
                    evaluatedAt = now.plusSeconds(45),
                ),
                recentErrors = listOf(
                    LearningError(
                        code = "incorrect_option",
                        description = "La réponse choisie est incorrecte.",
                        occurredAt = now.plusSeconds(45),
                    ),
                ),
                attempts = 2,
                strategiesUsed = listOf(PedagogicalStrategy.EXPLAIN, PedagogicalStrategy.HINT),
                nextAction = PedagogicalStrategy.REMEDIATE,
            ),
            conversationSummary = ConversationSummary(
                text = "L'élève révise la notion de démonstration.",
                summarizedTurnCount = 4,
                updatedAt = now.plusSeconds(80),
            ),
            recentTurns = listOf(
                ConversationTurn(
                    turnId = TurnId("turn-student"),
                    role = ConversationRole.STUDENT,
                    text = "Explique-moi la notion.",
                    intent = IntentType.EXPLAIN_CONCEPT,
                    occurredAt = now.plusSeconds(10),
                ),
                ConversationTurn(
                    turnId = TurnId("turn-tutor"),
                    role = ConversationRole.TUTOR,
                    text = "Voici une explication.",
                    occurredAt = now.plusSeconds(11),
                ),
            ),
            lastBoardActions = allBoardActions(),
        )
    }

    private fun allBoardActions(): List<BoardAction> {
        val position = BoardPosition(0.25f, 0.75f)
        return listOf(
            BoardAction.ShowText(
                actionId = BoardActionId("show-text"),
                order = 1,
                source = BoardActionSource.LESSON_CONTENT,
                text = "Titre",
                style = BoardTextStyle.TITLE,
            ),
            BoardAction.WriteText(
                actionId = BoardActionId("write-text"),
                order = 2,
                source = BoardActionSource.MODEL,
                text = "Texte",
                position = position,
                style = BoardTextStyle.HANDWRITING,
            ),
            BoardAction.WriteLetter(
                actionId = BoardActionId("write-letter"),
                order = 3,
                source = BoardActionSource.MODEL,
                letter = "A",
                script = "latin",
                position = position,
            ),
            BoardAction.WriteSyllable(
                actionId = BoardActionId("write-syllable"),
                order = 4,
                source = BoardActionSource.MODEL,
                syllable = "ma",
                position = position,
            ),
            BoardAction.ShowImage(
                actionId = BoardActionId("show-image"),
                order = 5,
                source = BoardActionSource.LESSON_CONTENT,
                resourceId = NeutralFixtures.resourceId,
                altText = "Image",
                caption = "Légende",
            ),
            BoardAction.Highlight(
                actionId = BoardActionId("highlight"),
                order = 6,
                source = BoardActionSource.MODEL,
                targetId = "target",
                colorHex = "#FFAA00",
                durationMs = 1_000,
            ),
            BoardAction.Underline(
                actionId = BoardActionId("underline"),
                order = 7,
                source = BoardActionSource.MODEL,
                targetId = "target",
                colorHex = "#000000",
            ),
            BoardAction.DrawLine(
                actionId = BoardActionId("draw-line"),
                order = 8,
                source = BoardActionSource.MODEL,
                points = listOf(position, BoardPosition(0.8f, 0.2f)),
                colorHex = "#000000",
                strokeWidth = 2f,
            ),
            BoardAction.ClearBoard(
                actionId = BoardActionId("clear"),
                order = 9,
                source = BoardActionSource.SYSTEM,
            ),
            BoardAction.ShowStep(
                actionId = BoardActionId("step"),
                order = 10,
                source = BoardActionSource.MODEL,
                stepId = "step-1",
                title = "Étape",
                body = "Contenu",
            ),
            BoardAction.RevealAnswer(
                actionId = BoardActionId("answer"),
                order = 11,
                source = BoardActionSource.MODEL,
                answer = "42",
            ),
            BoardAction.PlayAudio(
                actionId = BoardActionId("audio"),
                order = 12,
                source = BoardActionSource.LESSON_CONTENT,
                resourceId = NeutralFixtures.resourceId,
                transcript = "Transcription",
            ),
            BoardAction.WaitForStudent(
                actionId = BoardActionId("wait"),
                order = 13,
                source = BoardActionSource.SYSTEM,
                prompt = "À toi de répondre.",
                expectedInput = ExpectedInput.ANSWER,
            ),
        )
    }

    private fun <T> OrchestratorResult<T>.valueOrFail(): T = when (this) {
        is OrchestratorResult.Success -> value
        is OrchestratorResult.Failure -> throw AssertionError(
            "Expected success but got ${error.code}: ${error.debugMessage}",
        )
    }

    private fun <T> OrchestratorResult<T>.failureOrFail() = when (this) {
        is OrchestratorResult.Success -> throw AssertionError("Expected failure but got success: $value")
        is OrchestratorResult.Failure -> error
    }
}

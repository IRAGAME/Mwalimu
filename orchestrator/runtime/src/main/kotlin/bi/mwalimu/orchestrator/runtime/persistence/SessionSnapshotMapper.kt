package bi.mwalimu.orchestrator.runtime.persistence

import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.ActivityId
import bi.mwalimu.orchestrator.model.AnswerEvaluation
import bi.mwalimu.orchestrator.model.BoardAction
import bi.mwalimu.orchestrator.model.BoardActionId
import bi.mwalimu.orchestrator.model.BoardActionSource
import bi.mwalimu.orchestrator.model.BoardActionType
import bi.mwalimu.orchestrator.model.BoardPosition
import bi.mwalimu.orchestrator.model.BoardTextStyle
import bi.mwalimu.orchestrator.model.CompetencyId
import bi.mwalimu.orchestrator.model.CompetencyMastery
import bi.mwalimu.orchestrator.model.ConversationRole
import bi.mwalimu.orchestrator.model.ConversationSummary
import bi.mwalimu.orchestrator.model.ConversationTurn
import bi.mwalimu.orchestrator.model.ExerciseId
import bi.mwalimu.orchestrator.model.GradeLevel
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.LearningError
import bi.mwalimu.orchestrator.model.LearningState
import bi.mwalimu.orchestrator.model.LessonId
import bi.mwalimu.orchestrator.model.LessonProgress
import bi.mwalimu.orchestrator.model.ModuleId
import bi.mwalimu.orchestrator.model.ObjectiveId
import bi.mwalimu.orchestrator.model.ResourceId
import bi.mwalimu.orchestrator.model.SessionId
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.SessionStatus
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.model.TurnId
import java.time.Instant

/**
 * Traduit le snapshot public vers le DTO persistant et inversement.
 *
 * La conversion retourne une erreur structurée plutôt que de laisser fuir une
 * exception de parsing vers l'adaptateur de stockage.
 */
object SessionSnapshotMapper {

    fun toDto(snapshot: SessionSnapshot): SessionSnapshotDto = SessionSnapshotDto(
        schemaVersion = snapshot.schemaVersion,
        sessionId = snapshot.sessionId.value,
        studentId = snapshot.studentId.value,
        status = snapshot.status,
        language = snapshot.language.bcp47,
        grade = snapshot.grade.value,
        currentModuleId = snapshot.currentModuleId?.value,
        currentLessonId = snapshot.currentLessonId?.value,
        currentActivityId = snapshot.currentActivityId?.value,
        currentExerciseId = snapshot.currentExerciseId?.value,
        lessonProgress = snapshot.lessonProgress?.toDto(),
        learningState = snapshot.learningState.toDto(),
        conversationSummary = snapshot.conversationSummary?.toDto(),
        recentTurns = snapshot.recentTurns.map { turn -> turn.toDto() },
        lastBoardActions = snapshot.lastBoardActions.map { action -> action.toDto() },
        createdAt = snapshot.createdAt.toString(),
        updatedAt = snapshot.updatedAt.toString(),
        lastInteractionAt = snapshot.lastInteractionAt.toString(),
    )

    fun toDomain(dto: SessionSnapshotDto): OrchestratorResult<SessionSnapshot> = try {
        OrchestratorResult.Success(
            SessionSnapshot(
                schemaVersion = dto.schemaVersion,
                sessionId = SessionId(dto.sessionId),
                studentId = StudentId(dto.studentId),
                status = dto.status,
                language = LanguageCode(dto.language),
                grade = GradeLevel(dto.grade),
                currentModuleId = dto.currentModuleId?.let(::ModuleId),
                currentLessonId = dto.currentLessonId?.let(::LessonId),
                currentActivityId = dto.currentActivityId?.let(::ActivityId),
                currentExerciseId = dto.currentExerciseId?.let(::ExerciseId),
                lessonProgress = dto.lessonProgress?.toDomain(),
                learningState = dto.learningState.toDomain(),
                conversationSummary = dto.conversationSummary?.toDomain(),
                recentTurns = dto.recentTurns.map { turn -> turn.toDomain() },
                lastBoardActions = dto.lastBoardActions.map { action -> action.toDomain() },
                createdAt = Instant.parse(dto.createdAt),
                updatedAt = Instant.parse(dto.updatedAt),
                lastInteractionAt = Instant.parse(dto.lastInteractionAt),
            ),
        )
    } catch (failure: Exception) {
        OrchestratorResult.Failure(
            OrchestratorError(
                code = OrchestratorErrorCode.PERSISTENCE_FAILED,
                recoverable = true,
                userMessageKey = "error.persistence_failed",
                recommendedAction = RecoveryAction.CREATE_NEW_SESSION,
                debugMessage = "Invalid persisted session snapshot: ${failure.message}",
            ),
        )
    }

    private fun LessonProgress.toDto(): LessonProgressDto = LessonProgressDto(
        lessonId = lessonId.value,
        currentActivityId = currentActivityId?.value,
        completedActivityIds = completedActivityIds.map { activity -> activity.value },
        status = status,
        updatedAt = updatedAt.toString(),
    )

    private fun LessonProgressDto.toDomain(): LessonProgress = LessonProgress(
        lessonId = LessonId(lessonId),
        currentActivityId = currentActivityId?.let(::ActivityId),
        completedActivityIds = completedActivityIds.map(::ActivityId),
        status = status,
        updatedAt = Instant.parse(updatedAt),
    )

    private fun LearningState.toDto(): LearningStateDto = LearningStateDto(
        targetCompetencyId = targetCompetencyId?.value,
        targetObjectiveId = targetObjectiveId?.value,
        mastery = mastery.map { entry -> entry.toDto() },
        lastAnswer = lastAnswer?.toDto(),
        recentErrors = recentErrors.map { error -> error.toDto() },
        attempts = attempts,
        strategiesUsed = strategiesUsed,
        nextAction = nextAction,
    )

    private fun LearningStateDto.toDomain(): LearningState = LearningState(
        targetCompetencyId = targetCompetencyId?.let(::CompetencyId),
        targetObjectiveId = targetObjectiveId?.let(::ObjectiveId),
        mastery = mastery.map { entry -> entry.toDomain() },
        lastAnswer = lastAnswer?.toDomain(),
        recentErrors = recentErrors.map { error -> error.toDomain() },
        attempts = attempts,
        strategiesUsed = strategiesUsed,
        nextAction = nextAction,
    )

    private fun CompetencyMastery.toDto(): CompetencyMasteryDto = CompetencyMasteryDto(
        competencyId = competencyId.value,
        score = score,
        evidenceCount = evidenceCount,
        lastWorkedAt = lastWorkedAt?.toString(),
    )

    private fun CompetencyMasteryDto.toDomain(): CompetencyMastery = CompetencyMastery(
        competencyId = CompetencyId(competencyId),
        score = score,
        evidenceCount = evidenceCount,
        lastWorkedAt = lastWorkedAt?.let(Instant::parse),
    )

    private fun AnswerEvaluation.toDto(): AnswerEvaluationDto = AnswerEvaluationDto(
        correct = correct,
        score = score,
        normalizedAnswer = normalizedAnswer,
        matchedAnswer = matchedAnswer,
        errorTags = errorTags,
        attemptNumber = attemptNumber,
        evaluatedAt = evaluatedAt.toString(),
    )

    private fun AnswerEvaluationDto.toDomain(): AnswerEvaluation = AnswerEvaluation(
        correct = correct,
        score = score,
        normalizedAnswer = normalizedAnswer,
        matchedAnswer = matchedAnswer,
        errorTags = errorTags,
        attemptNumber = attemptNumber,
        evaluatedAt = Instant.parse(evaluatedAt),
    )

    private fun LearningError.toDto(): LearningErrorDto = LearningErrorDto(
        code = code,
        description = description,
        occurredAt = occurredAt.toString(),
        resolved = resolved,
    )

    private fun LearningErrorDto.toDomain(): LearningError = LearningError(
        code = code,
        description = description,
        occurredAt = Instant.parse(occurredAt),
        resolved = resolved,
    )

    private fun ConversationSummary.toDto(): ConversationSummaryDto = ConversationSummaryDto(
        text = text,
        summarizedTurnCount = summarizedTurnCount,
        updatedAt = updatedAt.toString(),
    )

    private fun ConversationSummaryDto.toDomain(): ConversationSummary = ConversationSummary(
        text = text,
        summarizedTurnCount = summarizedTurnCount,
        updatedAt = Instant.parse(updatedAt),
    )

    private fun ConversationTurn.toDto(): ConversationTurnDto = ConversationTurnDto(
        turnId = turnId?.value,
        role = role,
        text = text,
        intent = intent,
        occurredAt = occurredAt.toString(),
    )

    private fun ConversationTurnDto.toDomain(): ConversationTurn = ConversationTurn(
        turnId = turnId?.let(::TurnId),
        role = role,
        text = text,
        intent = intent,
        occurredAt = Instant.parse(occurredAt),
    )

    private fun BoardAction.toDto(): BoardActionDto {
        val base = BoardActionDto(
            type = type,
            actionId = actionId.value,
            order = order,
            source = source,
        )
        return when (this) {
            is BoardAction.ShowText -> base.copy(text = text, style = style)
            is BoardAction.WriteText -> base.copy(text = text, position = position?.toDto(), style = style)
            is BoardAction.WriteLetter -> base.copy(
                letter = letter,
                script = script,
                position = position?.toDto(),
            )

            is BoardAction.WriteSyllable -> base.copy(syllable = syllable, position = position?.toDto())
            is BoardAction.ShowImage -> base.copy(
                resourceId = resourceId.value,
                altText = altText,
                caption = caption,
            )

            is BoardAction.Highlight -> base.copy(
                targetId = targetId,
                colorHex = colorHex,
                durationMs = durationMs,
            )

            is BoardAction.Underline -> base.copy(targetId = targetId, colorHex = colorHex)
            is BoardAction.DrawLine -> base.copy(
                points = points.map { point -> point.toDto() },
                colorHex = colorHex,
                strokeWidth = strokeWidth,
            )

            is BoardAction.ClearBoard -> base
            is BoardAction.ShowStep -> base.copy(stepId = stepId, title = title, body = body)
            is BoardAction.RevealAnswer -> base.copy(answer = answer)
            is BoardAction.PlayAudio -> base.copy(resourceId = resourceId.value, transcript = transcript)
            is BoardAction.WaitForStudent -> base.copy(prompt = prompt, expectedInput = expectedInput)
        }
    }

    private fun BoardActionDto.toDomain(): BoardAction {
        val actionId = BoardActionId(actionId)
        return when (type) {
            BoardActionType.SHOW_TEXT -> BoardAction.ShowText(
                actionId = actionId,
                order = order,
                source = source,
                text = text.required("text"),
                style = style ?: BoardTextStyle.BODY,
            )

            BoardActionType.WRITE_TEXT -> BoardAction.WriteText(
                actionId = actionId,
                order = order,
                source = source,
                text = text.required("text"),
                position = position?.toDomain(),
                style = style ?: BoardTextStyle.BODY,
            )

            BoardActionType.WRITE_LETTER -> BoardAction.WriteLetter(
                actionId = actionId,
                order = order,
                source = source,
                letter = letter.required("letter"),
                script = script ?: "latin",
                position = position?.toDomain(),
            )

            BoardActionType.WRITE_SYLLABLE -> BoardAction.WriteSyllable(
                actionId = actionId,
                order = order,
                source = source,
                syllable = syllable.required("syllable"),
                position = position?.toDomain(),
            )

            BoardActionType.SHOW_IMAGE -> BoardAction.ShowImage(
                actionId = actionId,
                order = order,
                source = source,
                resourceId = ResourceId(resourceId.required("resourceId")),
                altText = altText ?: "",
                caption = caption,
            )

            BoardActionType.HIGHLIGHT -> BoardAction.Highlight(
                actionId = actionId,
                order = order,
                source = source,
                targetId = targetId.required("targetId"),
                colorHex = colorHex.required("colorHex"),
                durationMs = durationMs,
            )

            BoardActionType.UNDERLINE -> BoardAction.Underline(
                actionId = actionId,
                order = order,
                source = source,
                targetId = targetId.required("targetId"),
                colorHex = colorHex,
            )

            BoardActionType.DRAW_LINE -> BoardAction.DrawLine(
                actionId = actionId,
                order = order,
                source = source,
                points = points.map { point -> point.toDomain() },
                colorHex = colorHex,
                strokeWidth = strokeWidth,
            )

            BoardActionType.CLEAR_BOARD -> BoardAction.ClearBoard(
                actionId = actionId,
                order = order,
                source = source,
            )

            BoardActionType.SHOW_STEP -> BoardAction.ShowStep(
                actionId = actionId,
                order = order,
                source = source,
                stepId = stepId.required("stepId"),
                title = title.required("title"),
                body = body.required("body"),
            )

            BoardActionType.REVEAL_ANSWER -> BoardAction.RevealAnswer(
                actionId = actionId,
                order = order,
                source = source,
                answer = answer.required("answer"),
            )

            BoardActionType.PLAY_AUDIO -> BoardAction.PlayAudio(
                actionId = actionId,
                order = order,
                source = source,
                resourceId = ResourceId(resourceId.required("resourceId")),
                transcript = transcript,
            )

            BoardActionType.WAIT_FOR_STUDENT -> BoardAction.WaitForStudent(
                actionId = actionId,
                order = order,
                source = source,
                prompt = prompt.required("prompt"),
                expectedInput = expectedInput ?: bi.mwalimu.orchestrator.model.ExpectedInput.TEXT,
            )
        }
    }

    private fun BoardPosition.toDto(): BoardPositionDto = BoardPositionDto(x = x, y = y)

    private fun BoardPositionDto.toDomain(): BoardPosition = BoardPosition(x = x, y = y)

    private fun String?.required(field: String): String = requireNotNull(this) {
        "Missing required field '$field' for board action."
    }
}

package bi.mwalimu.orchestrator.api

import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.event.OrchestratorEvent
import bi.mwalimu.orchestrator.model.ActivityCompletionRequest
import bi.mwalimu.orchestrator.model.ActivityResult
import bi.mwalimu.orchestrator.model.BoardAction
import bi.mwalimu.orchestrator.model.BoardState
import bi.mwalimu.orchestrator.model.CorrectionRequest
import bi.mwalimu.orchestrator.model.CreateSessionRequest
import bi.mwalimu.orchestrator.model.ExplainRequest
import bi.mwalimu.orchestrator.model.ExerciseResult
import bi.mwalimu.orchestrator.model.ExerciseStartResult
import bi.mwalimu.orchestrator.model.HintRequest
import bi.mwalimu.orchestrator.model.LearningState
import bi.mwalimu.orchestrator.model.LessonStartResult
import bi.mwalimu.orchestrator.model.ResumeSessionRequest
import bi.mwalimu.orchestrator.model.SessionId
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.SimplifyRequest
import bi.mwalimu.orchestrator.model.StartExerciseRequest
import bi.mwalimu.orchestrator.model.StartLessonRequest
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.model.StudentInput
import bi.mwalimu.orchestrator.model.SubmitAnswerRequest
import bi.mwalimu.orchestrator.model.TutorTurn
import kotlinx.coroutines.flow.Flow

/**
 * Façade principale, indépendante d'Android et de tout fournisseur de LLM.
 */
interface MwalimuOrchestrator {
    val conversation: ConversationApi
    val learning: LearningApi
    val exercises: ExerciseApi
    val sessions: SessionApi
    val blackboard: BlackboardApi

    fun events(): Flow<OrchestratorEvent>
}

interface ConversationApi {
    suspend fun process(input: StudentInput): OrchestratorResult<TutorTurn>

    suspend fun explain(request: ExplainRequest): OrchestratorResult<TutorTurn>

    suspend fun simplify(request: SimplifyRequest): OrchestratorResult<TutorTurn>

    suspend fun requestHint(request: HintRequest): OrchestratorResult<TutorTurn>
}

interface LearningApi {
    suspend fun startLesson(request: StartLessonRequest): OrchestratorResult<LessonStartResult>

    suspend fun continueLesson(sessionId: SessionId): OrchestratorResult<TutorTurn>

    suspend fun getLearningState(sessionId: SessionId): OrchestratorResult<LearningState>

    suspend fun completeActivity(request: ActivityCompletionRequest): OrchestratorResult<ActivityResult>
}

interface ExerciseApi {
    suspend fun startExercise(request: StartExerciseRequest): OrchestratorResult<ExerciseStartResult>

    suspend fun submitAnswer(request: SubmitAnswerRequest): OrchestratorResult<ExerciseResult>

    suspend fun requestCorrection(request: CorrectionRequest): OrchestratorResult<TutorTurn>
}

interface SessionApi {
    suspend fun create(request: CreateSessionRequest): OrchestratorResult<SessionSnapshot>

    suspend fun getSession(sessionId: SessionId): OrchestratorResult<SessionSnapshot>

    suspend fun latestSession(studentId: StudentId): OrchestratorResult<SessionSnapshot?>

    suspend fun pause(sessionId: SessionId): OrchestratorResult<SessionSnapshot>

    suspend fun resume(request: ResumeSessionRequest): OrchestratorResult<SessionSnapshot>

    suspend fun close(sessionId: SessionId): OrchestratorResult<Unit>
}

interface BlackboardApi {
    suspend fun getBoardState(sessionId: SessionId): OrchestratorResult<BoardState>

    suspend fun getBoardActions(sessionId: SessionId): OrchestratorResult<List<BoardAction>>

    suspend fun clearBoard(sessionId: SessionId): OrchestratorResult<BoardState>
}

package bi.mwalimu.app.orchestrator

import bi.mwalimu.app.data.local.MwalimuDatabase
import bi.mwalimu.app.data.local.StoredOrchestratorSession
import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.SessionId
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.runtime.persistence.JsonSessionSnapshotCodec
import bi.mwalimu.orchestrator.spi.SessionStorePort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Persistance SQLite des snapshots de session de l'Orchestrateur.
 *
 * Le payload est le JSON versionné produit par [JsonSessionSnapshotCodec]. Le
 * codec est aussi utilisé comme estimateur de taille par le SessionManager,
 * afin que la compaction et la limite d'octets soient cohérentes.
 */
class SqliteSessionStore(
    private val database: MwalimuDatabase,
    private val codec: JsonSessionSnapshotCodec,
) : SessionStorePort {

    override suspend fun load(
        studentId: StudentId,
        sessionId: SessionId,
    ): OrchestratorResult<SessionSnapshot> = withContext(Dispatchers.IO) {
        val row = try {
            database.orchestratorSession(sessionId.value)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            return@withContext persistenceFailure(
                "Lecture de session impossible : ${error.message}",
            )
        }
        if (row == null || row.studentId != studentId.value) {
            return@withContext sessionNotFound(sessionId)
        }
        when (val decoded = codec.decode(row.payload)) {
            is OrchestratorResult.Success -> {
                if (decoded.value.studentId == studentId) {
                    decoded
                } else {
                    sessionNotFound(sessionId)
                }
            }
            is OrchestratorResult.Failure -> decoded
        }
    }

    override suspend fun find(
        sessionId: SessionId,
    ): OrchestratorResult<SessionSnapshot> = withContext(Dispatchers.IO) {
        val row = try {
            database.orchestratorSession(sessionId.value)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            return@withContext persistenceFailure(
                "Lecture de session impossible : ${error.message}",
            )
        }
        if (row == null) return@withContext sessionNotFound(sessionId)
        codec.decode(row.payload)
    }

    override suspend fun latestFor(
        studentId: StudentId,
    ): OrchestratorResult<SessionSnapshot?> = withContext(Dispatchers.IO) {
        val row = try {
            database.latestOrchestratorSession(studentId.value)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            return@withContext persistenceFailure(
                "Lecture de la dernière session impossible : ${error.message}",
            )
        }
        if (row == null) return@withContext OrchestratorResult.Success(null)
        when (val decoded = codec.decode(row.payload)) {
            is OrchestratorResult.Success -> {
                val snapshot = decoded.value
                if (snapshot.studentId == studentId && snapshot.isRecoverable) {
                    OrchestratorResult.Success(snapshot)
                } else {
                    OrchestratorResult.Success(null)
                }
            }
            is OrchestratorResult.Failure -> decoded
        }
    }

    override suspend fun save(
        snapshot: SessionSnapshot,
    ): OrchestratorResult<Unit> = withContext(Dispatchers.IO) {
        val payload = when (val encoded = codec.encode(snapshot)) {
            is OrchestratorResult.Success -> encoded.value
            is OrchestratorResult.Failure -> return@withContext encoded
        }
        try {
            database.saveOrchestratorSession(
                sessionId = snapshot.sessionId.value,
                studentId = snapshot.studentId.value,
                status = snapshot.status.name,
                updatedAt = snapshot.updatedAt.toEpochMilli(),
                lastInteractionAt = snapshot.lastInteractionAt.toEpochMilli(),
                payload = payload,
            )
            OrchestratorResult.Success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            persistenceFailure("Enregistrement de session impossible : ${error.message}")
        }
    }

    override suspend fun delete(
        studentId: StudentId,
        sessionId: SessionId,
    ): OrchestratorResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val row: StoredOrchestratorSession? = database.orchestratorSession(sessionId.value)
            if (row == null || row.studentId == studentId.value) {
                database.deleteOrchestratorSession(sessionId.value)
            }
            OrchestratorResult.Success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            persistenceFailure("Suppression de session impossible : ${error.message}")
        }
    }

    private fun sessionNotFound(sessionId: SessionId): OrchestratorResult<Nothing> =
        OrchestratorResult.Failure(
            OrchestratorError(
                code = OrchestratorErrorCode.SESSION_NOT_FOUND,
                recoverable = true,
                userMessageKey = "error.session_not_found",
                recommendedAction = RecoveryAction.CREATE_NEW_SESSION,
                debugMessage = "Session introuvable : ${sessionId.value}",
            ),
        )

    private fun <T> persistenceFailure(message: String): OrchestratorResult<T> =
        OrchestratorResult.Failure(
            OrchestratorError(
                code = OrchestratorErrorCode.PERSISTENCE_FAILED,
                recoverable = true,
                userMessageKey = "error.persistence_failed",
                recommendedAction = RecoveryAction.RETRY,
                debugMessage = message,
            ),
        )
}

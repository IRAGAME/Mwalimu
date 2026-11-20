package bi.mwalimu.orchestrator.testing

import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.LearnerProfile
import bi.mwalimu.orchestrator.model.SessionId
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.spi.LearnerProfileStorePort
import bi.mwalimu.orchestrator.spi.SessionStorePort

class InMemorySessionStorePort(
    initialSessions: List<SessionSnapshot> = emptyList(),
) : SessionStorePort {

    private val sessions: MutableMap<Pair<StudentId, SessionId>, SessionSnapshot> = mutableMapOf()

    init {
        initialSessions.forEach { snapshot ->
            sessions[snapshot.studentId to snapshot.sessionId] = snapshot
        }
    }

    override suspend fun load(
        studentId: StudentId,
        sessionId: SessionId,
    ): OrchestratorResult<SessionSnapshot> {
        val snapshot = sessions[studentId to sessionId]
            ?: return failure(OrchestratorErrorCode.SESSION_NOT_FOUND, "Session not found: ${sessionId.value}")
        return OrchestratorResult.Success(snapshot)
    }

    override suspend fun find(sessionId: SessionId): OrchestratorResult<SessionSnapshot> {
        val snapshot = sessions.values.firstOrNull { snapshot -> snapshot.sessionId == sessionId }
            ?: return failure(OrchestratorErrorCode.SESSION_NOT_FOUND, "Session not found: ${sessionId.value}")
        return OrchestratorResult.Success(snapshot)
    }

    override suspend fun latestFor(studentId: StudentId): OrchestratorResult<SessionSnapshot?> {
        val latest = sessions.values
            .asSequence()
            .filter { snapshot -> snapshot.studentId == studentId && snapshot.isRecoverable }
            .maxByOrNull { snapshot -> snapshot.lastInteractionAt }
        return OrchestratorResult.Success(latest)
    }

    override suspend fun save(snapshot: SessionSnapshot): OrchestratorResult<Unit> {
        sessions[snapshot.studentId to snapshot.sessionId] = snapshot
        return OrchestratorResult.Success(Unit)
    }

    override suspend fun delete(
        studentId: StudentId,
        sessionId: SessionId,
    ): OrchestratorResult<Unit> {
        sessions.remove(studentId to sessionId)
        return OrchestratorResult.Success(Unit)
    }

    fun snapshotCount(): Int = sessions.size
}

class InMemoryLearnerProfileStorePort(
    initialProfiles: List<LearnerProfile> = emptyList(),
) : LearnerProfileStorePort {

    private val profiles: MutableMap<StudentId, LearnerProfile> = mutableMapOf()

    init {
        initialProfiles.forEach { profile ->
            profiles[profile.studentId] = profile
        }
    }

    override suspend fun get(studentId: StudentId): OrchestratorResult<LearnerProfile?> =
        OrchestratorResult.Success(profiles[studentId])

    override suspend fun update(profile: LearnerProfile): OrchestratorResult<Unit> {
        profiles[profile.studentId] = profile
        return OrchestratorResult.Success(Unit)
    }
}

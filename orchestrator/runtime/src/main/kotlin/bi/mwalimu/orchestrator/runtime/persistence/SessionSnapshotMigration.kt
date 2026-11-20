package bi.mwalimu.orchestrator.runtime.persistence

import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.SessionSnapshot

/**
 * Migration d'une version de DTO vers la suivante.
 *
 * Une migration doit être pure et ne jamais supprimer silencieusement une
 * progression pédagogique. Les champs nouveaux doivent recevoir une valeur par
 * défaut explicite.
 */
interface SessionSnapshotMigration {
    val fromVersion: Int
    val toVersion: Int

    fun migrate(snapshot: SessionSnapshotDto): SessionSnapshotDto
}

/**
 * Applique une chaîne de migrations contiguës jusqu'à la version courante.
 *
 * Une version future, une version inconnue ou une chaîne incomplète produit
 * une erreur de persistance structurée : le codec ne tente jamais de lire un
 * format qu'il ne comprend pas.
 */
class SessionSnapshotMigrator(
    private val currentVersion: Int = SessionSnapshot.CURRENT_SCHEMA_VERSION,
    migrations: List<SessionSnapshotMigration> = emptyList(),
) {

    private val migrations: List<SessionSnapshotMigration> = migrations.toList()

    init {
        require(currentVersion >= 1) { "currentVersion must be at least 1" }
        val duplicates = migrations
            .groupBy { migration -> migration.fromVersion }
            .filterValues { group -> group.size > 1 }
            .keys
        require(duplicates.isEmpty()) {
            "Duplicate session migrations from version(s): ${duplicates.sorted().joinToString()}"
        }
        this.migrations.forEach { migration ->
            require(migration.toVersion == migration.fromVersion + 1) {
                "Session migrations must advance exactly one version: " +
                    "${migration.fromVersion} -> ${migration.toVersion}"
            }
        }
    }

    fun currentVersion(): Int = currentVersion

    fun migrate(snapshot: SessionSnapshotDto): OrchestratorResult<SessionSnapshotDto> {
        var candidate = snapshot
        if (candidate.schemaVersion == currentVersion) {
            return OrchestratorResult.Success(candidate)
        }
        if (candidate.schemaVersion > currentVersion) {
            return persistenceFailure(
                debugMessage = "Session schema ${candidate.schemaVersion} is newer than supported " +
                    "version $currentVersion.",
            )
        }
        if (candidate.schemaVersion < 1) {
            return persistenceFailure(
                debugMessage = "Unsupported legacy session schema ${candidate.schemaVersion}.",
            )
        }

        var guard = 0
        while (candidate.schemaVersion < currentVersion) {
            guard += 1
            if (guard > MAX_MIGRATIONS) {
                return persistenceFailure(
                    debugMessage = "Session migration chain exceeded $MAX_MIGRATIONS steps.",
                )
            }
            val from = candidate.schemaVersion
            val migration = migrations.firstOrNull { item -> item.fromVersion == from }
                ?: return persistenceFailure(
                    debugMessage = "No session migration from schema $from to ${from + 1}.",
                )
            candidate = migration.migrate(candidate).copy(schemaVersion = migration.toVersion)
        }

        return if (candidate.schemaVersion == currentVersion) {
            OrchestratorResult.Success(candidate)
        } else {
            persistenceFailure(
                debugMessage = "Session migration ended at schema ${candidate.schemaVersion}, " +
                    "expected $currentVersion.",
            )
        }
    }

    private companion object {
        const val MAX_MIGRATIONS = 64
    }
}

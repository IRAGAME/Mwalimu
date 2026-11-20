@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package bi.mwalimu.orchestrator.runtime.persistence

import bi.mwalimu.orchestrator.core.session.SessionSnapshotSizer
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.SessionSnapshot
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.nio.charset.StandardCharsets

/**
 * Codec JSON du snapshot de session.
 *
 * Le codec est volontairement indépendant d'Android et de SQLite. L'adaptateur
 * de persistance peut stocker la chaîne produite dans une colonne texte, un
 * fichier ou DataStore.
 */
class JsonSessionSnapshotCodec(
    private val maxSnapshotBytes: Int = OrchestratorConfig().maxSessionSnapshotBytes,
    currentSchemaVersion: Int = SessionSnapshot.CURRENT_SCHEMA_VERSION,
    migrations: List<SessionSnapshotMigration> = emptyList(),
    private val json: Json = defaultJson(),
) : SessionSnapshotSizer {

    private val migrator = SessionSnapshotMigrator(
        currentVersion = currentSchemaVersion,
        migrations = migrations,
    )

    fun currentSchemaVersion(): Int = migrator.currentVersion()

    fun encode(snapshot: SessionSnapshot): OrchestratorResult<String> {
        if (snapshot.schemaVersion != migrator.currentVersion()) {
            return persistenceFailure(
                debugMessage = "Cannot encode session schema ${snapshot.schemaVersion}; current schema is " +
                    "${migrator.currentVersion()}.",
            )
        }
        val serialized = try {
            json.encodeToString(SessionSnapshotMapper.toDto(snapshot))
        } catch (failure: Exception) {
            return persistenceFailure(
                debugMessage = "Could not encode session snapshot: ${failure.message}",
            )
        }
        val size = serialized.toByteArray(StandardCharsets.UTF_8).size
        if (size > maxSnapshotBytes.coerceAtLeast(1)) {
            return persistenceFailure(
                debugMessage = "Encoded session snapshot is $size bytes, above the " +
                    "${maxSnapshotBytes.coerceAtLeast(1)} byte limit.",
                recoverable = false,
                recommendedAction = RecoveryAction.SHOW_GENERIC_MESSAGE,
            )
        }
        return OrchestratorResult.Success(serialized)
    }

    fun decode(payload: String): OrchestratorResult<SessionSnapshot> {
        val root = try {
            json.parseToJsonElement(payload)
        } catch (failure: SerializationException) {
            return persistenceFailure(
                debugMessage = "Malformed persisted session JSON: ${failure.message}",
            )
        } catch (failure: IllegalArgumentException) {
            return persistenceFailure(
                debugMessage = "Malformed persisted session JSON: ${failure.message}",
            )
        }
        if (root !is JsonObject) {
            return persistenceFailure(
                debugMessage = "Persisted session root must be a JSON object.",
            )
        }

        val storedVersion = root["schemaVersion"]?.jsonPrimitive?.intOrNull ?: LEGACY_SCHEMA_VERSION
        if (storedVersion > migrator.currentVersion()) {
            return persistenceFailure(
                debugMessage = "Stored session schema $storedVersion is newer than supported " +
                    "version ${migrator.currentVersion()}.",
            )
        }

        val dto = try {
            json.decodeFromJsonElement<SessionSnapshotDto>(
                SessionSnapshotDto.serializer(),
                root,
            )
        } catch (failure: SerializationException) {
            return persistenceFailure(
                debugMessage = "Could not decode persisted session: ${failure.message}",
            )
        } catch (failure: IllegalArgumentException) {
            return persistenceFailure(
                debugMessage = "Could not decode persisted session: ${failure.message}",
            )
        }

        val migrated = when (val result = migrator.migrate(dto.copy(schemaVersion = storedVersion))) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        return SessionSnapshotMapper.toDomain(migrated)
    }

    override fun sizeBytes(snapshot: SessionSnapshot): Int {
        val encoded = try {
            json.encodeToString(SessionSnapshotMapper.toDto(snapshot))
        } catch (failure: Exception) {
            return Int.MAX_VALUE
        }
        return encoded.toByteArray(StandardCharsets.UTF_8).size
    }

    private companion object {
        const val LEGACY_SCHEMA_VERSION = 1

        fun defaultJson(): Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
            prettyPrint = false
        }
    }
}

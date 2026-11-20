package bi.mwalimu.app.orchestrator

import android.content.SharedPreferences
import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.CompetencyId
import bi.mwalimu.orchestrator.model.CompetencyMastery
import bi.mwalimu.orchestrator.model.ExplanationPace
import bi.mwalimu.orchestrator.model.GradeLevel
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.LearnerPreferences
import bi.mwalimu.orchestrator.model.LearnerProfile
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.spi.LearnerProfileStorePort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * Profil élève local, volontairement petit et lisible.
 *
 * La maîtrise est une liste de compétences ; le profil complet reste
 * reconstruit côté Orchestrateur. Aucune donnée ne quitte l'appareil.
 */
class AndroidLearnerProfileStore(
    private val preferences: SharedPreferences,
) : LearnerProfileStorePort {

    override suspend fun get(studentId: StudentId): OrchestratorResult<LearnerProfile?> =
        withContext(Dispatchers.IO) {
            val raw = try {
                preferences.getString(key(studentId), null)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                return@withContext failure("Lecture du profil impossible : ${error.message}")
            }
            if (raw.isNullOrBlank()) return@withContext OrchestratorResult.Success(null)
            try {
                OrchestratorResult.Success(decode(JSONObject(raw)))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                failure("Profil local illisible : ${error.message}")
            }
        }

    override suspend fun update(profile: LearnerProfile): OrchestratorResult<Unit> =
        withContext(Dispatchers.IO) {
            val committed = try {
                preferences.edit()
                    .putString(key(profile.studentId), encode(profile).toString())
                    .commit()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                return@withContext failure("Écriture du profil impossible : ${error.message}")
            }
            if (committed) {
                OrchestratorResult.Success(Unit)
            } else {
                failure("Le stockage local a refusé l'écriture du profil.")
            }
        }

    private fun encode(profile: LearnerProfile): JSONObject = JSONObject().apply {
        put("studentId", profile.studentId.value)
        put("grade", profile.grade.value)
        put("preferredLanguage", profile.preferredLanguage.bcp47)
        put(
            "mastery",
            JSONArray().apply {
                profile.mastery.forEach { mastery ->
                    put(
                        JSONObject().apply {
                            put("competencyId", mastery.competencyId.value)
                            put("score", mastery.score)
                            put("evidenceCount", mastery.evidenceCount)
                            put("lastWorkedAt", mastery.lastWorkedAt?.toString() ?: JSONObject.NULL)
                        },
                    )
                }
            },
        )
        put("strengths", JSONArray(profile.strengths.map { it.value }))
        put("difficulties", JSONArray(profile.difficulties.map { it.value }))
        put(
            "preferences",
            JSONObject().apply {
                put("explanationPace", profile.preferences.explanationPace.name)
                put("prefersExamples", profile.preferences.prefersExamples)
                put("audioEnabled", profile.preferences.audioEnabled)
            },
        )
        put("updatedAt", profile.updatedAt.toString())
    }

    private fun decode(value: JSONObject): LearnerProfile {
        val masteryJson = value.optJSONArray("mastery") ?: JSONArray()
        val mastery = buildList {
            for (index in 0 until masteryJson.length()) {
                val item = masteryJson.getJSONObject(index)
                val lastWorkedAt = item.optString("lastWorkedAt")
                    .takeIf { text -> text.isNotBlank() && text != "null" }
                    ?.let { text -> Instant.parse(text) }
                add(
                    CompetencyMastery(
                        competencyId = CompetencyId(item.getString("competencyId")),
                        score = item.getDouble("score").coerceIn(0.0, 1.0),
                        evidenceCount = item.optInt("evidenceCount", 0).coerceAtLeast(0),
                        lastWorkedAt = lastWorkedAt,
                    ),
                )
            }
        }
        val preferencesJson = value.optJSONObject("preferences") ?: JSONObject()
        return LearnerProfile(
            studentId = StudentId(value.getString("studentId")),
            grade = GradeLevel(value.getString("grade")),
            preferredLanguage = LanguageCode(value.getString("preferredLanguage")),
            mastery = mastery,
            strengths = value.optJSONArray("strengths").toCompetencyIds(),
            difficulties = value.optJSONArray("difficulties").toCompetencyIds(),
            preferences = LearnerPreferences(
                explanationPace = runCatching {
                    ExplanationPace.valueOf(preferencesJson.optString("explanationPace"))
                }.getOrDefault(ExplanationPace.NORMAL),
                prefersExamples = preferencesJson.optBoolean("prefersExamples", true),
                audioEnabled = preferencesJson.optBoolean("audioEnabled", true),
            ),
            updatedAt = Instant.parse(value.getString("updatedAt")),
        )
    }

    private fun JSONArray?.toCompetencyIds(): List<CompetencyId> {
        if (this == null) return emptyList()
        return buildList {
            for (index in 0 until length()) {
                add(CompetencyId(getString(index)))
            }
        }
    }

    private fun key(studentId: StudentId): String = "profile.${studentId.value}"

    private fun <T> failure(message: String): OrchestratorResult<T> =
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

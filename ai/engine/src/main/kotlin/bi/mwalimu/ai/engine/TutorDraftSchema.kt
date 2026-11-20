package bi.mwalimu.ai.engine

import bi.mwalimu.orchestrator.model.PromptBundle
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.nio.charset.StandardCharsets

/**
 * Contraintes de décodage communes aux moteurs IA.
 *
 * Le contrat normatif reste `tutor-draft-v1`. Ce helper ne change pas le
 * contrat de validation : il resserre uniquement le schéma transmis au modèle
 * pour un petit modèle local (longueurs, nombre d'étapes, citations réelles).
 */
object TutorDraftSchema {
    const val DEFAULT_CONTEXT_WINDOW = 4_096
    const val MIN_OUTPUT_TOKENS = 64
    const val MAX_OUTPUT_TOKENS = 384
    const val MAX_ANSWER_CHARACTERS = 700
    const val MAX_STEPS = 3
    const val MAX_STEP_CHARACTERS = 120
    const val MAX_FOLLOW_UP_CHARACTERS = 200

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
    private val evidenceLine = Regex("\\[P\\d+] resource=(\\S+) passage=(\\S+)")

    data class EvidenceId(
        val resourceId: String,
        val passageId: String,
    )

    fun loadBaseSchema(): JsonObject {
        val stream = TutorDraftSchema::class.java
            .getResourceAsStream("/tutor-draft-v1.schema.json")
            ?: error("Missing /tutor-draft-v1.schema.json on the AI engine classpath.")
        val text = stream.bufferedReader(StandardCharsets.UTF_8).use { reader -> reader.readText() }
        return json.parseToJsonElement(text).jsonObject
    }

    /**
     * Construit le schéma envoyé au runtime de génération.
     *
     * Quand des preuves existent, les citations sont contraintes à une seule
     * référence valide et `quote` est forcé à null pour éviter les citations
     * inventées ou non fidèles. Sans preuve, le modèle ne peut produire aucune
     * citation.
     */
    fun constrain(
        baseSchema: JsonObject,
        evidence: List<EvidenceId>,
        requiresFollowUp: Boolean,
    ): JsonObject {
        val root = baseSchema.toMutableMap()
        val properties = (root["properties"] as? JsonObject)
            ?.toMutableMap()
            ?: return baseSchema

        (properties["answer"] as? JsonObject)?.let { answer ->
            val boundedAnswer = answer.toMutableMap()
            boundedAnswer["maxLength"] = JsonPrimitive(MAX_ANSWER_CHARACTERS)
            properties["answer"] = JsonObject(boundedAnswer)
        }
        (properties["steps"] as? JsonObject)?.let { steps ->
            val boundedSteps = steps.toMutableMap()
            boundedSteps["maxItems"] = JsonPrimitive(MAX_STEPS)
            boundedSteps["items"] = buildJsonObject {
                put("type", "string")
                put("minLength", 1)
                put("maxLength", MAX_STEP_CHARACTERS)
            }
            properties["steps"] = JsonObject(boundedSteps)
        }
        (properties["followUpQuestion"] as? JsonObject)?.let { followUp ->
            val boundedFollowUp = followUp.toMutableMap()
            boundedFollowUp["maxLength"] = JsonPrimitive(MAX_FOLLOW_UP_CHARACTERS)
            if (requiresFollowUp) {
                boundedFollowUp["type"] = JsonPrimitive("string")
                boundedFollowUp["minLength"] = JsonPrimitive(1)
            }
            properties["followUpQuestion"] = JsonObject(boundedFollowUp)
        }

        if (evidence.isEmpty()) {
            properties["citations"] = buildJsonObject {
                put("type", "array")
                put("maxItems", 0)
            }
        } else {
            properties["citations"] = buildJsonObject {
                put("type", "array")
                put("minItems", 1)
                put("maxItems", 1)
                put("items", buildJsonObject {
                    put("type", "object")
                    put("additionalProperties", false)
                    putJsonArray("required") {
                        add(JsonPrimitive("resourceId"))
                        add(JsonPrimitive("passageId"))
                        add(JsonPrimitive("quote"))
                    }
                    putJsonArray("oneOf") {
                        evidence.forEach { item ->
                            add(buildJsonObject {
                                put("type", "object")
                                put("additionalProperties", false)
                                putJsonArray("required") {
                                    add(JsonPrimitive("resourceId"))
                                    add(JsonPrimitive("passageId"))
                                    add(JsonPrimitive("quote"))
                                }
                                putJsonObject("properties") {
                                    putJsonObject("resourceId") { put("const", item.resourceId) }
                                    putJsonObject("passageId") { put("const", item.passageId) }
                                    putJsonObject("quote") {
                                        putJsonArray("enum") { add(JsonNull) }
                                    }
                                }
                            })
                        }
                    }
                })
            }
        }

        root["properties"] = JsonObject(properties)
        val required = (root["required"] as? JsonArray)
            ?.toMutableList()
            ?: mutableListOf()
        if (required.none { element -> element.toString() == "\"citations\"" }) {
            required += JsonPrimitive("citations")
        }
        if (requiresFollowUp && required.none { element -> element.toString() == "\"followUpQuestion\"" }) {
            required += JsonPrimitive("followUpQuestion")
        }
        root["required"] = JsonArray(required)
        return JsonObject(root)
    }

    /**
     * Variante minimale pour le petit modèle embarqué : le modèle ne produit
     * que le texte de la réponse. Les citations sont ajoutées ensuite par
     * `OnDeviceAiEngine` à partir des preuves réellement fournies. Cela évite
     * au modèle d'inventer des références et réduit fortement le nombre de
     * tokens générés, donc la latence sur téléphone.
     *
     * `steps`, `citations` et `confidence` sont volontairement absents du
     * schéma : le contrat normatif les rend facultatifs, et l'Orchestrateur
     * reste responsable des citations.
     */
    fun answerOnly(
        baseSchema: JsonObject,
        requiresFollowUp: Boolean = false,
    ): JsonObject {
        val baseProperties = (baseSchema["properties"] as? JsonObject) ?: return baseSchema
        val baseAnswer = (baseProperties["answer"] as? JsonObject) ?: return baseSchema
        val properties = buildJsonObject {
            put(
                "answer",
                JsonObject(
                    baseAnswer.toMutableMap().apply {
                        this["maxLength"] = JsonPrimitive(MAX_ANSWER_CHARACTERS)
                    },
                ),
            )
            if (requiresFollowUp) {
                val baseFollowUp = baseProperties["followUpQuestion"] as? JsonObject
                if (baseFollowUp != null) {
                    put(
                        "followUpQuestion",
                        JsonObject(
                            baseFollowUp.toMutableMap().apply {
                                this["type"] = JsonPrimitive("string")
                                this["minLength"] = JsonPrimitive(1)
                                this["maxLength"] = JsonPrimitive(MAX_FOLLOW_UP_CHARACTERS)
                            },
                        ),
                    )
                }
            }
        }
        val root = baseSchema.toMutableMap()
        root["properties"] = properties
        root["required"] = if (requiresFollowUp) {
            JsonArray(listOf(JsonPrimitive("answer"), JsonPrimitive("followUpQuestion")))
        } else {
            JsonArray(listOf(JsonPrimitive("answer")))
        }
        return JsonObject(root)
    }

    fun requiresFollowUp(prompt: PromptBundle): Boolean =
        prompt.system.contains("Termine par une question courte", ignoreCase = true)

    fun evidenceIds(prompt: PromptBundle): List<EvidenceId> {
        val text = buildString {
            appendLine(prompt.system)
            prompt.messages.forEach { message -> appendLine(message.content) }
        }
        return evidenceLine.findAll(text)
            .map { match ->
                EvidenceId(
                    resourceId = match.groupValues[1],
                    passageId = match.groupValues[2],
                )
            }
            .distinct()
            .toList()
    }
}

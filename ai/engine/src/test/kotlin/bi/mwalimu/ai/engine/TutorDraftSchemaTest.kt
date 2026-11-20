package bi.mwalimu.ai.engine

import bi.mwalimu.orchestrator.model.PromptBundle
import bi.mwalimu.orchestrator.model.PromptMessage
import bi.mwalimu.orchestrator.model.PromptRole
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorDraftSchemaTest {

    @Test
    fun `loads the normative tutor draft schema`() {
        val schema = TutorDraftSchema.loadBaseSchema()

        assertEquals(
            "https://mwalimu.bi/schemas/ai/tutor-draft-v1.schema.json",
            schema["\$id"]!!.jsonPrimitive.content,
        )
        val required = schema["required"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertTrue(required.contains("answer"))
    }

    @Test
    fun `constrains citations and output budgets to the provided evidence`() {
        val evidence = listOf(
            TutorDraftSchema.EvidenceId(resourceId = "RES-1", passageId = "PASS-1"),
            TutorDraftSchema.EvidenceId(resourceId = "RES-2", passageId = "PASS-2"),
        )
        val constrained = TutorDraftSchema.constrain(
            baseSchema = TutorDraftSchema.loadBaseSchema(),
            evidence = evidence,
            requiresFollowUp = true,
        )
        val properties = constrained["properties"]!!.jsonObject

        assertEquals(700, properties["answer"]!!.jsonObject["maxLength"]!!.jsonPrimitive.content.toInt())
        assertEquals(3, properties["steps"]!!.jsonObject["maxItems"]!!.jsonPrimitive.content.toInt())
        assertEquals(
            120,
            properties["steps"]!!
                .jsonObject["items"]!!
                .jsonObject["maxLength"]!!
                .jsonPrimitive.content
                .toInt(),
        )
        assertEquals(
            "string",
            properties["followUpQuestion"]!!.jsonObject["type"]!!.jsonPrimitive.content,
        )

        val citations = properties["citations"]!!.jsonObject
        assertEquals(1, citations["minItems"]!!.jsonPrimitive.content.toInt())
        assertEquals(1, citations["maxItems"]!!.jsonPrimitive.content.toInt())
        val firstCitation = citations["items"]!!
            .jsonObject["oneOf"]!!
            .jsonArray
            .first()
            .jsonObject["properties"]!!
            .jsonObject
        assertEquals(
            "RES-1",
            firstCitation["resourceId"]!!.jsonObject["const"]!!.jsonPrimitive.content,
        )
        assertEquals(
            "PASS-1",
            firstCitation["passageId"]!!.jsonObject["const"]!!.jsonPrimitive.content,
        )
        assertEquals(JsonNull, firstCitation["quote"]!!.jsonObject["enum"]!!.jsonArray.single())

        val required = constrained["required"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertTrue(required.contains("citations"))
        assertTrue(required.contains("followUpQuestion"))
    }

    @Test
    fun `answer only schema removes generated citations and optional metadata`() {
        val schema = TutorDraftSchema.answerOnly(
            baseSchema = TutorDraftSchema.loadBaseSchema(),
            requiresFollowUp = false,
        )
        val properties = schema["properties"]!!.jsonObject

        assertEquals(setOf("answer"), properties.keys)
        assertEquals(700, properties["answer"]!!.jsonObject["maxLength"]!!.jsonPrimitive.content.toInt())
        assertEquals(
            listOf("answer"),
            schema["required"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
    }

    @Test
    fun `answer only schema keeps the follow up when pedagogy requires it`() {
        val schema = TutorDraftSchema.answerOnly(
            baseSchema = TutorDraftSchema.loadBaseSchema(),
            requiresFollowUp = true,
        )
        val properties = schema["properties"]!!.jsonObject

        assertEquals(setOf("answer", "followUpQuestion"), properties.keys)
        assertEquals(
            "string",
            properties["followUpQuestion"]!!.jsonObject["type"]!!.jsonPrimitive.content,
        )
        assertEquals(
            listOf("answer", "followUpQuestion"),
            schema["required"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
    }

    @Test
    fun `forbids citations when no evidence is available`() {
        val constrained = TutorDraftSchema.constrain(
            baseSchema = TutorDraftSchema.loadBaseSchema(),
            evidence = emptyList(),
            requiresFollowUp = false,
        )
        val citations = constrained["properties"]!!
            .jsonObject["citations"]!!
            .jsonObject

        assertEquals(0, citations["maxItems"]!!.jsonPrimitive.content.toInt())
        assertFalse(citations.containsKey("minItems"))
        assertFalse(citations.containsKey("items"))
    }

    @Test
    fun `extracts distinct evidence identifiers from the prompt`() {
        val prompt = PromptBundle(
            system = "Instructions générales. Termine par une question courte.",
            messages = listOf(
                PromptMessage(
                    role = PromptRole.USER,
                    content = """
                        PREUVES
                        [P1] resource=RES-1 passage=PASS-1
                        [P2] resource=RES-2 passage=PASS-2
                        [P3] resource=RES-1 passage=PASS-1
                    """.trimIndent(),
                ),
                PromptMessage(
                    role = PromptRole.USER,
                    content = "Explique les fractions.",
                ),
            ),
            templateId = "test",
            templateVersion = "1",
        )

        assertEquals(
            listOf(
                TutorDraftSchema.EvidenceId("RES-1", "PASS-1"),
                TutorDraftSchema.EvidenceId("RES-2", "PASS-2"),
            ),
            TutorDraftSchema.evidenceIds(prompt),
        )
        assertTrue(TutorDraftSchema.requiresFollowUp(prompt))
    }
}

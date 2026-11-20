package bi.mwalimu.education.core

import bi.mwalimu.education.core.model.LessonId
import bi.mwalimu.education.core.model.Library
import bi.mwalimu.education.core.model.ModuleId
import bi.mwalimu.education.core.repository.PathSafety
import bi.mwalimu.education.core.serialization.EducationJson
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentifierAndJsonTest {
    @Test
    fun `canonical identifiers are accepted`() {
        assertTrue(ModuleId("BI-G1-KIR-001").value == "BI-G1-KIR-001")
        assertTrue(LessonId("KIR-G1-001").value == "KIR-G1-001")
    }

    @Test
    fun `non-canonical identifiers are rejected at construction`() {
        assertThrows(IllegalArgumentException::class.java) {
            LessonId("KIR-G1-1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            ModuleId("../BI-G1-KIR-001")
        }
    }

    @Test
    fun `relative path policy rejects traversal absolute and backslash`() {
        assertTrue(PathSafety.isSafeRelative("modules/BI/G1/KIR/BI-G1-KIR-001/module.json"))
        assertTrue(PathSafety.isSafeRelative("library.json"))
        assertFalse(PathSafety.isSafeRelative("../library.json"))
        assertFalse(PathSafety.isSafeRelative("modules/../library.json"))
        assertFalse(PathSafety.isSafeRelative("/etc/passwd"))
        assertFalse(PathSafety.isSafeRelative("modules\\BI\\module.json"))
        assertFalse(PathSafety.isSafeRelative(""))
    }

    @Test
    fun `strict json rejects an unknown field`() {
        val json = """
            {
              "schema_version": "1.0",
              "library_version": "2026.11.03",
              "generated_at": "2026-11-03T00:00:00Z",
              "modules": [],
              "unexpected": true
            }
        """.trimIndent()
        assertThrows(SerializationException::class.java) {
            EducationJson.instance.decodeFromString(Library.serializer(), json)
        }
    }

    @Test
    fun `strict json rejects an invalid identifier`() {
        val json = """
            {
              "schema_version": "1.0",
              "library_version": "2026.11.03",
              "generated_at": "2026-11-03T00:00:00Z",
              "modules": [
                {
                  "module_id": "BI-G1-KIR-1",
                  "version": "1.0.0",
                  "status": "DRAFT",
                  "path": "modules/BI/G1/KIR/BI-G1-KIR-001",
                  "checksum": null
                }
              ]
            }
        """.trimIndent()
        assertThrows(Exception::class.java) {
            EducationJson.instance.decodeFromString(Library.serializer(), json)
        }
    }
}

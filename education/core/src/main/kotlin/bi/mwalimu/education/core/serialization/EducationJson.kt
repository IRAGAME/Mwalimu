package bi.mwalimu.education.core.serialization

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

/**
 * Single JSON configuration for Education Core documents.
 *
 * Unknown fields are rejected, matching the schemas' additionalProperties:false.
 * No coercions or defaults are invented at parse time; malformed documents fail
 * explicitly and are turned into validation errors by the repository.
 */
@OptIn(ExperimentalSerializationApi::class)
object EducationJson {
    val instance: Json = Json {
        ignoreUnknownKeys = false
        isLenient = false
        explicitNulls = true
        coerceInputValues = false
        encodeDefaults = false
        prettyPrint = true
        prettyPrintIndent = "  "
    }
}

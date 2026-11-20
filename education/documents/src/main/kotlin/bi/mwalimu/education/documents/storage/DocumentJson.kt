package bi.mwalimu.education.documents.storage

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

/**
 * Strict JSON for on-disk document data. Default values are encoded because
 * several required arrays are empty by design (for example warnings and source
 * references) and must remain explicit in the persisted contract.
 */
@OptIn(ExperimentalSerializationApi::class)
internal object DocumentJson {
    val instance: Json = Json {
        ignoreUnknownKeys = false
        isLenient = false
        explicitNulls = true
        coerceInputValues = false
        encodeDefaults = true
        prettyPrint = true
        prettyPrintIndent = "  "
    }
}

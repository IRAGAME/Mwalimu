package bi.mwalimu.education.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Human or automatic transformation applied to a source excerpt.
 *
 * The method and tool are recorded only when actually used. A rule-based
 * extractor must not claim an AI transformation, and a human correction must
 * not erase the original extraction method.
 */
@Serializable
data class SourceTransformation(
    val method: SourceTransformationMethod,
    val description: String? = null,
    val tool: String? = null,
    @SerialName("tool_version") val toolVersion: String? = null,
)

/**
 * Reverse link from a source reference to content derived from it.
 *
 * Full document metadata is never duplicated here: only the stable content
 * identifier, its type and, when meaningful, its version.
 */
@Serializable
data class SourceContentLink(
    @SerialName("content_type") val contentType: SourceContentType,
    @SerialName("content_id") val contentId: String,
    @SerialName("content_version") val contentVersion: SemVer? = null,
)

/**
 * First-class provenance record.
 *
 * This is intentionally distinct from the legacy bibliographic [Reference].
 * A source reference identifies a versioned source document, an optional page
 * range, the extraction relationship and the human validation state.
 */
@Serializable
data class SourceReference(
    @SerialName("reference_id") val referenceId: ReferenceId,
    @SerialName("document_id") val documentId: DocumentId,
    @SerialName("document_version") val documentVersion: SemVer,
    @SerialName("page_start") val pageStart: Int? = null,
    @SerialName("page_end") val pageEnd: Int? = null,
    val chapter: String? = null,
    val section: String? = null,
    val paragraph: String? = null,
    val table: String? = null,
    val figure: String? = null,
    @SerialName("source_excerpt") val sourceExcerpt: String? = null,
    val relationship: SourceRelationship,
    val transformation: SourceTransformation? = null,
    @SerialName("validation_status") val validationStatus: SourceValidationStatus,
    @SerialName("validated_by") val validatedBy: String? = null,
    @SerialName("validated_at") val validatedAt: String? = null,
    val confidence: Double? = null,
    val notes: String? = null,
    @SerialName("content_links") val contentLinks: List<SourceContentLink> = emptyList(),
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class SourceReferencesManifest(
    @SerialName("schema_version") val schemaVersion: SchemaVersion,
    @SerialName("module_id") val moduleId: ModuleId,
    val references: List<SourceReference>,
)

/**
 * Licensing and reuse contract shared by educational resources and source
 * documents. It records what is permitted; it never grants permission by
 * default.
 */
@Serializable
data class ContentRights(
    @SerialName("license_name") val licenseName: String,
    @SerialName("license_url") val licenseUrl: String? = null,
    @SerialName("copyright_status") val copyrightStatus: CopyrightStatus,
    @SerialName("processing_allowed") val processingAllowed: Boolean,
    @SerialName("redistribution_allowed") val redistributionAllowed: Boolean,
    @SerialName("attribution_required") val attributionRequired: Boolean,
    @SerialName("usage_restrictions") val usageRestrictions: List<String> = emptyList(),
)

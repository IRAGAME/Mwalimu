package bi.mwalimu.education.documents.model

import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.JobId
import bi.mwalimu.education.core.model.ProposalId
import bi.mwalimu.education.core.model.SemVer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ProcessingType {
    PARSE,
    OCR,
    PEDAGOGICAL_EXTRACTION,
    FULL,
}

@Serializable
enum class JobStatus {
    QUEUED,
    RUNNING,
    PARTIALLY_COMPLETED,
    COMPLETED,
    FAILED,
    CANCELLED,
}

@Serializable
enum class JobStepName {
    VALIDATE,
    PARSE,
    OCR,
    EXTRACT,
    INDEX,
}

@Serializable
data class JobStep(
    val name: JobStepName,
    val status: JobStatus,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    val message: String? = null,
)

@Serializable
data class JobResultSummary(
    @SerialName("pages_processed") val pagesProcessed: Int,
    @SerialName("blocks_extracted") val blocksExtracted: Int,
    @SerialName("ocr_pages") val ocrPages: Int,
    @SerialName("proposal_id") val proposalId: ProposalId? = null,
    val parser: String? = null,
    @SerialName("parser_version") val parserVersion: String? = null,
)

@Serializable
data class ProcessingJob(
    @SerialName("job_id") val jobId: JobId,
    @SerialName("document_id") val documentId: DocumentId,
    @SerialName("document_version") val documentVersion: SemVer,
    @SerialName("processing_type") val processingType: ProcessingType,
    val status: JobStatus,
    @SerialName("created_at") val createdAt: String,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    val steps: List<JobStep>,
    val errors: List<String>,
    val warnings: List<String>,
    @SerialName("result_summary") val resultSummary: JobResultSummary? = null,
    @SerialName("retry_count") val retryCount: Int = 0,
    @SerialName("max_retries") val maxRetries: Int = 2,
    val resumable: Boolean = false,
    @SerialName("last_error") val lastError: String? = null,
)

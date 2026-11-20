package bi.mwalimu.education.documents.processing

import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.documents.extraction.ExtractionRequest
import bi.mwalimu.education.documents.extraction.PedagogicalExtractor
import bi.mwalimu.education.documents.extraction.ProposalWorkspace
import bi.mwalimu.education.documents.extraction.RuleBasedExtractor
import bi.mwalimu.education.documents.model.DocumentRecord
import bi.mwalimu.education.documents.model.DocumentStatus
import bi.mwalimu.education.documents.model.ExtractedDocument
import bi.mwalimu.education.documents.model.JobResultSummary
import bi.mwalimu.education.documents.model.JobStatus
import bi.mwalimu.education.documents.model.JobStep
import bi.mwalimu.education.documents.model.JobStepName
import bi.mwalimu.education.documents.model.ParserInfo
import bi.mwalimu.education.documents.model.ProcessingJob
import bi.mwalimu.education.documents.model.ProcessingType
import bi.mwalimu.education.documents.ocr.OcrEngine
import bi.mwalimu.education.documents.parser.ParserRegistry
import bi.mwalimu.education.documents.storage.DocumentStore
import bi.mwalimu.education.documents.util.Ids
import bi.mwalimu.education.documents.util.Timeline

/**
 * Synchronous, offline processing pipeline. A job is persisted before and after
 * execution so failures remain auditable. There is no background daemon and no
 * silent retry; resumable is false until a durable queue is implemented.
 */
class ProcessingService(
    private val store: DocumentStore,
    private val timeline: Timeline,
    private val parsers: ParserRegistry = ParserRegistry(),
    private val extractor: PedagogicalExtractor = RuleBasedExtractor(),
    private val workspace: ProposalWorkspace,
    private val ocrEngine: OcrEngine? = null,
) {
    fun process(documentId: bi.mwalimu.education.core.model.DocumentId, version: SemVer, type: ProcessingType): ProcessingJob {
        val created = timeline.now()
        var job = ProcessingJob(
            jobId = bi.mwalimu.education.core.model.JobId(Ids.job()),
            documentId = documentId,
            documentVersion = version,
            processingType = type,
            status = JobStatus.QUEUED,
            createdAt = created,
            startedAt = null,
            completedAt = null,
            steps = emptyList(),
            errors = emptyList(),
            warnings = emptyList(),
            resultSummary = null,
            retryCount = 0,
            maxRetries = 0,
            resumable = false,
            lastError = null,
        )
        store.saveJob(job)
        job = job.copy(status = JobStatus.RUNNING, startedAt = timeline.now())
        store.saveJob(job)

        val steps = mutableListOf<JobStep>()
        val errors = mutableListOf<String>()
        val extraWarnings = mutableListOf<String>()
        var extracted: ExtractedDocument? = null
        var proposalId: bi.mwalimu.education.core.model.ProposalId? = null
        var ocrPages = 0

        fun startStep(name: JobStepName): Int {
            steps += JobStep(name = name, status = JobStatus.RUNNING, startedAt = timeline.now())
            return steps.lastIndex
        }

        fun endStep(index: Int, status: JobStatus, message: String? = null) {
            steps[index] = steps[index].copy(
                status = status,
                completedAt = timeline.now(),
                message = message?.take(2000),
            )
        }

        try {
            val document = store.document(documentId)
                ?: throw ProcessingException("DOCUMENT_NOT_FOUND", "Document introuvable : ${documentId.value}")
            if (document.status == DocumentStatus.ARCHIVED) {
                throw ProcessingException("DOCUMENT_ARCHIVED", "Un document archivé n'est pas traité.")
            }
            if (document.versions.none { it.version == version }) {
                throw ProcessingException("VERSION_NOT_FOUND", "Version introuvable : ${version.value}")
            }
            if (!document.rights.processingAllowed) {
                throw ProcessingException("RIGHTS_PROCESSING_DENIED", "Les droits de traitement sont refusés.")
            }
            steps += JobStep(name = JobStepName.VALIDATE, status = JobStatus.COMPLETED, completedAt = timeline.now())

            if (type != ProcessingType.PEDAGOGICAL_EXTRACTION) {
                val index = startStep(JobStepName.PARSE)
                try {
                    val bytes = store.original(documentId, version)
                        ?: throw ProcessingException("ORIGINAL_MISSING", "Fichier original introuvable.")
                    val parser = parsers.parserFor(document.format)
                    val parsed = parser.parse(document, version, bytes)
                    val result = ExtractedDocument(
                        schemaVersion = "1.0",
                        documentId = documentId,
                        documentVersion = version,
                        format = document.format,
                        parser = ParserInfo(parser.name, parser.version),
                        extractedAt = timeline.now(),
                        pageCount = parsed.pageCount,
                        text = parsed.blocks.mapNotNull { it.text }.joinToString("\n"),
                        blocks = parsed.blocks,
                        warnings = parsed.warnings,
                        needsOcrPages = parsed.needsOcrPages,
                        ocrEngines = parsed.ocrEngines,
                    )
                    store.saveExtracted(result)
                    extracted = result
                    endStep(index, JobStatus.COMPLETED)
                } catch (error: Exception) {
                    endStep(index, JobStatus.FAILED, messageOf(error))
                    throw error
                }
            } else {
                extracted = store.extracted(documentId, version)
                    ?: throw ProcessingException("EXTRACTED_MISSING", "Aucun texte extrait pour cette version.")
                steps += JobStep(
                    name = JobStepName.PARSE,
                    status = JobStatus.COMPLETED,
                    completedAt = timeline.now(),
                    message = "Texte extrait existant réutilisé.",
                )
            }

            if (type == ProcessingType.OCR || type == ProcessingType.FULL) {
                val index = startStep(JobStepName.OCR)
                val current = extracted ?: throw ProcessingException("EXTRACTED_MISSING", "Texte extrait absent.")
                if (current.needsOcrPages.isEmpty()) {
                    endStep(index, JobStatus.COMPLETED, "Aucune page ne nécessite OCR.")
                } else {
                    val bytes = store.original(documentId, version)
                    val ocr = OcrPipeline(ocrEngine).apply(document, version, current, bytes)
                    extracted = ocr.document
                    store.saveExtracted(ocr.document)
                    ocrPages = ocr.pagesRecognized
                    extraWarnings += ocr.warnings
                    endStep(
                        index,
                        if (ocr.document.needsOcrPages.isEmpty()) JobStatus.COMPLETED else JobStatus.PARTIALLY_COMPLETED,
                    )
                }
            }

            if (type == ProcessingType.PEDAGOGICAL_EXTRACTION || type == ProcessingType.FULL) {
                val index = startStep(JobStepName.EXTRACT)
                try {
                    val source = extracted ?: throw ProcessingException("EXTRACTED_MISSING", "Texte extrait absent.")
                    val id = workspace.newProposalId()
                    val draft = extractor.extract(
                        ExtractionRequest(
                            document = document,
                            documentVersion = version,
                            extracted = source,
                            proposalId = id,
                            createdAt = timeline.now(),
                        ),
                    )
                    workspace.saveDraft(documentId, version, id, draft, timeline.now())
                    proposalId = id
                    endStep(index, JobStatus.COMPLETED, "${draft.nodes.size} nœud(s) proposé(s).")
                } catch (error: Exception) {
                    endStep(index, JobStatus.FAILED, messageOf(error))
                    throw error
                }
            }

            val finalDocument = extracted
            val partially = (type == ProcessingType.OCR || type == ProcessingType.FULL) &&
                finalDocument?.needsOcrPages?.isNotEmpty() == true
            job = job.copy(
                status = if (partially) JobStatus.PARTIALLY_COMPLETED else JobStatus.COMPLETED,
                completedAt = timeline.now(),
                steps = steps.toList(),
                errors = errors.toList(),
                warnings = jobWarnings(finalDocument, extraWarnings),
                resultSummary = summary(finalDocument, ocrPages, proposalId),
            )
        } catch (error: Exception) {
            val message = messageOf(error)
            errors += message.take(2000)
            job = job.copy(
                status = JobStatus.FAILED,
                completedAt = timeline.now(),
                steps = steps.toList(),
                errors = errors.toList(),
                warnings = jobWarnings(extracted, extraWarnings),
                resultSummary = summary(extracted, ocrPages, proposalId),
                lastError = message.take(2000),
            )
        }
        store.saveJob(job)
        return job
    }

    private fun summary(
        extracted: ExtractedDocument?,
        ocrPages: Int,
        proposalId: bi.mwalimu.education.core.model.ProposalId?,
    ): JobResultSummary? {
        if (extracted == null) return null
        return JobResultSummary(
            pagesProcessed = extracted.pageCount
                ?: extracted.blocks.mapNotNull { it.page }.maxOrNull()
                ?: 0,
            blocksExtracted = extracted.blocks.size,
            ocrPages = ocrPages,
            proposalId = proposalId,
            parser = extracted.parser.name,
            parserVersion = extracted.parser.version,
        )
    }

    private fun jobWarnings(extracted: ExtractedDocument?, extra: List<String>): List<String> =
        (extracted?.warnings?.map { "${it.code}: ${it.message}" }.orEmpty() + extra)
            .map { it.take(2000) }
            .distinct()
            .take(200)

    private fun messageOf(error: Exception): String =
        (error.message ?: error::class.simpleName ?: "Erreur inconnue").take(2000)
}

class ProcessingException(val code: String, message: String) : RuntimeException(message)

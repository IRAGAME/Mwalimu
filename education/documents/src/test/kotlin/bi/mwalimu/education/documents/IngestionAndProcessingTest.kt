package bi.mwalimu.education.documents

import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.core.model.ValidationRecordStatus
import bi.mwalimu.education.documents.ingestion.DocumentImportException
import bi.mwalimu.education.documents.ingestion.DocumentImportResult
import bi.mwalimu.education.documents.ingestion.ImportVersionRequest
import bi.mwalimu.education.documents.model.DocumentStatus
import bi.mwalimu.education.documents.model.JobStatus
import bi.mwalimu.education.documents.model.ProcessingType
import bi.mwalimu.education.documents.model.ProposalStatus
import bi.mwalimu.education.documents.model.ProposalNodeKind
import bi.mwalimu.education.documents.provenance.CreateSourceReferenceRequest
import bi.mwalimu.education.documents.search.DocumentSearchFilters
import bi.mwalimu.education.documents.search.DocumentSearchKind
import bi.mwalimu.education.documents.storage.FilesystemDocumentStore
import bi.mwalimu.education.documents.util.SystemTimeline
import bi.mwalimu.education.core.model.SourceRelationship
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class IngestionAndProcessingTest {
    @Test
    fun textPipelineProducesProposalAndVerifiedProvenance() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            val imported = core.import(textRequest())
            val document = (imported as DocumentImportResult.Imported).document
            assertEquals(DocumentStatus.ACTIVE, document.status)
            assertEquals(SemVer("1.0.0"), document.currentVersion)
            assertTrue(Files.readAllBytes(root.resolve(document.versions.first().relativePath)).isNotEmpty())

            val job = core.process(document.documentId)
            assertEquals(JobStatus.COMPLETED, job.status)
            val extracted = core.extracted(document.documentId)
            assertNotNull(extracted)
            assertTrue(extracted!!.text.contains("CHAPITRE 1"))
            assertTrue(extracted.blocks.any { it.kind == bi.mwalimu.education.documents.model.ExtractedBlockKind.CHAPTER })

            val proposalId = job.resultSummary?.proposalId
            assertNotNull(proposalId)
            val proposal = core.proposal(proposalId!!)
            assertNotNull(proposal)
            assertEquals(ProposalStatus.PENDING, proposal!!.status)
            assertTrue(proposal.nodes.flatMap { listOf(it) + it.children }.any { it.kind == ProposalNodeKind.OBJECTIVE })
            assertEquals(proposal.sourceReferenceIds.size, core.sourceReferencesForDocument(document.documentId).size)
            assertEquals(proposal.nodes.size, core.proposal(proposalId)!!.nodes.size)

            val references = core.sourceReferencesForDocument(document.documentId)
            assertTrue(references.isNotEmpty())
            assertTrue(references.all { it.sourceExcerpt != null })
            references.forEach { reference ->
                core.validateSourceReference(reference.referenceId, true, "Réviseur pédagogique", "Source vérifiée")
            }
            assertTrue(core.publicationAllowed(core.sourceReferencesForDocument(document.documentId)))
            assertTrue(core.validationRecords().isNotEmpty())
            assertEquals(ValidationRecordStatus.APPROVED, core.validationRecords().first().overallStatus)

            val approved = core.approveProposal(proposalId, "Éditeur", "Proposition acceptée")
            assertEquals(ProposalStatus.APPROVED, approved.status)
            assertEquals("Éditeur", approved.reviewedBy)

            val hits = core.search("objectif")
            assertTrue(hits.any { it.kind == DocumentSearchKind.DOCUMENT })
            assertTrue(hits.any { it.kind == DocumentSearchKind.EXTRACTED_TEXT })
            assertTrue(hits.any { it.kind == DocumentSearchKind.PROPOSAL })
            val proposalOnly = core.search("objectif", DocumentSearchFilters(kinds = setOf(DocumentSearchKind.PROPOSAL)))
            assertTrue(proposalOnly.all { it.kind == DocumentSearchKind.PROPOSAL })
            assertTrue(proposalOnly.isNotEmpty())
            assertEquals(proposalId.value, proposalOnly.first().id)
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun duplicateContentIsDetectedAndVersioningKeepsBothOriginals() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            val first = core.import(textRequest()) as DocumentImportResult.Imported
            val duplicate = core.import(textRequest(title = "Copie")) as DocumentImportResult.Duplicate
            assertEquals(first.document.documentId, duplicate.existingDocumentId)

            val version = core.importVersion(
                ImportVersionRequest(
                    documentId = first.document.documentId,
                    bytes = "CHAPITRE 2\nObjectif : Réviser.\n".toByteArray(),
                    originalFilename = "programme-v2.txt",
                    version = SemVer("1.1.0"),
                    notes = "Révision",
                ),
            ) as DocumentImportResult.Imported
            assertEquals(SemVer("1.1.0"), version.document.currentVersion)
            assertEquals(2, version.document.versions.size)
            assertTrue(core.original(first.document.documentId, SemVer("1.0.0"))!!.isNotEmpty())
            assertTrue(core.original(first.document.documentId, SemVer("1.1.0"))!!.isNotEmpty())

            val sameAgain = core.importVersion(
                ImportVersionRequest(
                    documentId = first.document.documentId,
                    bytes = "CHAPITRE 2\nObjectif : Réviser.\n".toByteArray(),
                    originalFilename = "programme-v2.txt",
                    version = SemVer("1.2.0"),
                ),
            )
            assertTrue(sameAgain is DocumentImportResult.Duplicate)
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun processingDeniedWhenRightsDoNotAllowIt() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            try {
                core.import(textRequest(rights = testRights(processing = false)))
                fail("L'import aurait dû être refusé")
            } catch (error: DocumentImportException) {
                assertEquals("RIGHTS_PROCESSING_DENIED", error.code)
            }
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun archivedDocumentsAreHiddenAndRejectNewVersions() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            val document = (core.import(textRequest()) as DocumentImportResult.Imported).document
            core.archive(document.documentId)
            assertTrue(core.documents().isEmpty())
            assertTrue(core.documents(includeArchived = true).isNotEmpty())
            assertTrue(core.search("programme", DocumentSearchFilters()).isEmpty())
            try {
                core.importVersion(
                    ImportVersionRequest(
                        documentId = document.documentId,
                        bytes = "Nouveau".toByteArray(),
                        originalFilename = "v2.txt",
                        version = SemVer("2.0.0"),
                    ),
                )
                fail("Une version archivée aurait dû être refusée")
            } catch (error: DocumentImportException) {
                assertEquals("DOCUMENT_ARCHIVED", error.code)
            }
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun proposalCanBeEditedThenApprovedButNotApprovedTwice() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            val document = (core.import(textRequest()) as DocumentImportResult.Imported).document
            val job = core.process(document.documentId)
            val proposal = core.proposal(job.resultSummary!!.proposalId!!)!!
            val edited = proposal.copy(
                nodes = proposal.nodes.mapIndexed { index, node ->
                    if (index == 0) node.copy(title = "Titre corrigé") else node
                },
                updatedAt = "2026-01-03T10:00:00Z",
            )
            val saved = core.updateProposal(edited)
            assertEquals("Titre corrigé", saved.nodes.first().title)
            assertEquals(proposal.createdAt, saved.createdAt)
            val approved = core.approveProposal(proposal.proposalId, "Éditeur", "Bon")
            assertEquals(ProposalStatus.APPROVED, approved.status)
            try {
                core.approveProposal(proposal.proposalId, "Éditeur", "Encore")
                fail("Une proposition approuvée ne peut pas être approuvée deux fois")
            } catch (error: Exception) {
                assertTrue(error.message!!.contains("attente"))
            }
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun rejectedProposalKeepsReviewHistory() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            val document = (core.import(textRequest()) as DocumentImportResult.Imported).document
            val job = core.process(document.documentId)
            val id = job.resultSummary!!.proposalId!!
            val rejected = core.rejectProposal(id, "Éditeur", "Structure incomplète")
            assertEquals(ProposalStatus.REJECTED, rejected.status)
            assertEquals("Structure incomplète", rejected.reviewNotes)
            assertEquals("Éditeur", rejected.reviewedBy)
            assertNotNull(core.proposal(id))
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun provenanceRejectsInvalidPageRangeAndUnreviewedRejection() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            val document = (core.import(textRequest()) as DocumentImportResult.Imported).document
            try {
                core.createSourceReference(
                    CreateSourceReferenceRequest(
                        documentId = document.documentId,
                        documentVersion = document.currentVersion,
                        relationship = SourceRelationship.CONTENT_REFERENCE,
                        pageStart = 4,
                        pageEnd = 2,
                    ),
                )
                fail("Une plage de pages invalide aurait dû être refusée")
            } catch (error: Exception) {
                assertTrue(error.message!!.contains("page_end"))
            }
            val reference = core.createSourceReference(
                CreateSourceReferenceRequest(
                    documentId = document.documentId,
                    documentVersion = document.currentVersion,
                    relationship = SourceRelationship.CONTENT_REFERENCE,
                    pageStart = 1,
                    pageEnd = 1,
                    sourceExcerpt = "Extrait",
                ),
            )
            try {
                core.validateSourceReference(reference.referenceId, false, "Réviseur", "")
                fail("Un rejet sans commentaire aurait dû être refusé")
            } catch (error: Exception) {
                assertTrue(error.message!!.contains("commentaire"))
            }
            val rejected = core.validateSourceReference(reference.referenceId, false, "Réviseur", "Hors sujet")
            assertEquals(bi.mwalimu.education.core.model.SourceValidationStatus.REJECTED, rejected.validationStatus)
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun dataPersistsAcrossReopenAndBackup() {
        val root = tempDirectory()
        val backup = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), SystemTimeline())
            val document = (core.import(textRequest()) as DocumentImportResult.Imported).document
            core.process(document.documentId, type = ProcessingType.FULL)
            assertTrue(Files.exists(backup))
            Files.delete(backup)
            core.backup(backup)
            assertTrue(Files.exists(backup.resolve("documents")))
            assertTrue(Files.exists(backup.resolve("proposals")))
            assertTrue(Files.exists(backup.resolve("references")))

            val reopened = DocumentCore(FilesystemDocumentStore(root), SystemTimeline())
            assertEquals(1, reopened.documents(includeArchived = true).size)
            assertEquals(1, reopened.proposals().size)
            assertTrue(reopened.sourceReferences().isNotEmpty())
            assertNotNull(reopened.document(DocumentId(document.documentId.value)))
            assertNull(reopened.document(DocumentId("DOC-UNKNOWN")))

            val restoredRoot = tempDirectory()
            try {
                Files.delete(restoredRoot)
                val restored = DocumentCore.restore(backup, restoredRoot)
                assertEquals(1, restored.documents(includeArchived = true).size)
                assertEquals(1, restored.proposals().size)
                assertTrue(restored.sourceReferences().isNotEmpty())
                assertEquals(document.documentId, restored.documents().single().documentId)
            } finally {
                deleteTree(restoredRoot)
            }
        } finally {
            deleteTree(root)
            deleteTree(backup)
        }
    }
}

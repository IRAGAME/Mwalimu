package bi.mwalimu.education.core

import bi.mwalimu.education.core.model.AssessmentAvailability
import bi.mwalimu.education.core.model.ContentBlockType
import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.ExerciseId
import bi.mwalimu.education.core.model.LessonId
import bi.mwalimu.education.core.model.LifecycleStatus
import bi.mwalimu.education.core.model.ReferenceId
import bi.mwalimu.education.core.model.RelativePath
import bi.mwalimu.education.core.model.ResourceAvailability
import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.core.model.Sha256
import bi.mwalimu.education.core.model.SourceContentLink
import bi.mwalimu.education.core.model.SourceContentType
import bi.mwalimu.education.core.model.SourceReference
import bi.mwalimu.education.core.model.SourceReferencesManifest
import bi.mwalimu.education.core.model.SourceRelationship
import bi.mwalimu.education.core.model.SourceValidationStatus
import bi.mwalimu.education.core.repository.EducationContentRepository
import bi.mwalimu.education.core.repository.FilesystemContentSource
import bi.mwalimu.education.core.validation.ContentValidator
import java.nio.file.Paths
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidationRulesTest {
    private val root = Paths.get(
        requireNotNull(System.getProperty("education.contentDir")) {
            "education.contentDir doit être défini par la tâche Gradle de test"
        },
    )
    private val source = FilesystemContentSource(root)
    private val repository = EducationContentRepository(source)
    private val validator = ContentValidator(source)
    private val bundle = repository.loadBundle(
        repository.loadLibrary().modules.single { it.moduleId.value == "BI-G1-KIR-001" },
    )

    @Test
    fun `a draft lesson cannot contain non-empty linguistic blocks`() {
        val lessonId = LessonId("KIR-G1-001")
        val lesson = bundle.lessons.getValue(lessonId)
        val firstBlock = lesson.content.first()
        val modified = lesson.copy(
            content = lesson.content.map { block ->
                if (block.blockId == firstBlock.blockId) {
                    block.copy(type = ContentBlockType.WORD, text = "contenu non validé")
                } else {
                    block
                }
            },
        )
        val outcome = validator.validate(
            bundle.copy(lessons = bundle.lessons + (lessonId to modified)),
        )
        assertTrue(outcome.errors.any { it.code == "DRAFT_NO_LINGUISTIC_BLOCKS" })
    }

    @Test
    fun `a modified resource hash is rejected`() {
        val index = bundle.resources.resources.indexOfFirst {
            it.availability == ResourceAvailability.AVAILABLE
        }
        check(index >= 0)
        val resources = bundle.resources.resources.toMutableList()
        resources[index] = resources[index].copy(sha256 = Sha256("0".repeat(64)))
        val outcome = validator.validate(
            bundle.copy(resources = bundle.resources.copy(resources = resources)),
        )
        assertTrue(outcome.errors.any { it.code == "RESOURCE_INTEGRITY" })
    }

    @Test
    fun `a technical fixture cannot enter a module assessment`() {
        val assessment = bundle.assessments.assessments.first()
        val modified = assessment.copy(
            exerciseIds = listOf(ExerciseId("EX-KIR-G1-003-01")),
            availability = AssessmentAvailability.AVAILABLE,
            plannedExerciseCount = null,
        )
        val outcome = validator.validate(
            bundle.copy(
                assessments = bundle.assessments.copy(
                    assessments = listOf(modified),
                ),
            ),
        )
        assertTrue(outcome.errors.any { it.code == "TECHNICAL_FIXTURE_EXCLUDED" })
    }

    @Test
    fun `metadata and report axes must stay consistent`() {
        val metadata = bundle.metadata.copy(
            validation = bundle.metadata.validation.copy(
                pedagogical = bi.mwalimu.education.core.model.ValidationState.PASS,
            ),
        )
        val outcome = validator.validate(bundle.copy(metadata = metadata))
        assertTrue(outcome.errors.any { it.code == "METADATA_REPORT_CONSISTENCY_PEDAGOGICAL" })
    }

    @Test
    fun `published content cannot carry pending provenance`() {
        val lessonId = LessonId("KIR-G1-001")
        val referenceId = ReferenceId("REF-TEST-001")
        val reference = SourceReference(
            referenceId = referenceId,
            documentId = DocumentId("DOC-TEST-001"),
            documentVersion = SemVer("1.0.0"),
            relationship = SourceRelationship.DIRECT_EXTRACTION,
            validationStatus = SourceValidationStatus.PENDING,
            contentLinks = listOf(SourceContentLink(SourceContentType.LESSON, lessonId.value)),
            createdAt = "2026-11-03T00:00:00Z",
        )
        val lesson = bundle.lessons.getValue(lessonId).copy(
            status = LifecycleStatus.PUBLISHED,
            sourceReferenceIds = listOf(referenceId),
        )
        val module = bundle.module.copy(
            sourceReferencesManifest = RelativePath("source-references.json"),
        )
        val manifest = SourceReferencesManifest(
            schemaVersion = module.schemaVersion,
            moduleId = module.moduleId,
            references = listOf(reference),
        )
        val pending = validator.validate(
            bundle.copy(
                module = module,
                lessons = bundle.lessons + (lessonId to lesson),
                sourceReferences = manifest,
            ),
        )
        assertTrue(pending.errors.any { it.code == "SOURCE_REFERENCE_PUBLISH_GATE" })

        val verified = validator.validate(
            bundle.copy(
                module = module,
                lessons = bundle.lessons + (lessonId to lesson),
                sourceReferences = manifest.copy(
                    references = listOf(
                        reference.copy(
                            validationStatus = SourceValidationStatus.VERIFIED,
                            validatedBy = "Réviseur",
                            validatedAt = "2026-11-03T10:00:00Z",
                        ),
                    ),
                ),
            ),
        )
        assertTrue(verified.errors.none { it.code == "SOURCE_REFERENCE_PUBLISH_GATE" })
    }
}

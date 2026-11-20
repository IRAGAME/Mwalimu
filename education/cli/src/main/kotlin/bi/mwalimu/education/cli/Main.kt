package bi.mwalimu.education.cli

import bi.mwalimu.education.core.model.Availability
import bi.mwalimu.education.core.model.Library
import bi.mwalimu.education.core.model.ValidationState
import bi.mwalimu.education.core.repository.ContentLoadException
import bi.mwalimu.education.core.repository.EducationContentRepository
import bi.mwalimu.education.core.repository.FilesystemContentSource
import bi.mwalimu.education.core.validation.ContentValidator
import bi.mwalimu.education.core.validation.ValidationOutcome
import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.SourceValidationStatus
import bi.mwalimu.education.documents.DocumentCore
import bi.mwalimu.education.documents.model.DocumentStatus
import bi.mwalimu.education.documents.model.JobStatus
import bi.mwalimu.education.documents.model.ProposalStatus
import bi.mwalimu.education.documents.util.Hashing
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.system.exitProcess

private const val EXIT_OK = 0
private const val EXIT_INVALID = 1
private const val EXIT_USAGE = 2

fun main(args: Array<String>) {
    exitProcess(run(args))
}

private fun run(args: Array<String>): Int {
    val options = try {
        Options.parse(args)
    } catch (error: IllegalArgumentException) {
        System.err.println(error.message)
        printUsage()
        return EXIT_USAGE
    }
    if (options.help || options.command == "help") {
        printUsage()
        return EXIT_OK
    }
    val contentDir = options.contentDir.toAbsolutePath().normalize()
    if (!contentDir.toFile().isDirectory) {
        System.err.println("ERREUR : dossier de contenu introuvable : $contentDir")
        return EXIT_USAGE
    }
    return try {
        when (options.command) {
            "validate" -> validateContent(contentDir, options.verbose)
            "inspect" -> inspectContent(contentDir)
            "documents" -> documentsReport(options.documentsDir)
            "documents-check" -> checkDocuments(options.documentsDir)
            "document-inspect" -> inspectDocument(options.documentsDir, options.documentId)
            else -> {
                System.err.println("ERREUR : commande inconnue : ${options.command}")
                printUsage()
                EXIT_USAGE
            }
        }
    } catch (error: ContentLoadException) {
        System.err.println("ERREUR de chargement : ${error.message}")
        error.issues.forEach { issue ->
            System.err.println("  [${issue.severity}] ${issue.code}${issue.path?.let { " ($it)" } ?: ""} — ${issue.message}")
        }
        EXIT_INVALID
    } catch (error: Exception) {
        System.err.println("ERREUR : ${error.message ?: error.javaClass.simpleName}")
        EXIT_USAGE
    }
}

private fun validateContent(contentDir: Path, verbose: Boolean): Int {
    val source = FilesystemContentSource(contentDir)
    val repository = EducationContentRepository(source)
    val validator = ContentValidator(source)
    val library = repository.loadLibrary()
    println("MWALIMU — validation métier hors ligne")
    println("Racine : $contentDir")
    println("Modules : ${library.modules.size}")

    var hasFailure = false
    val libraryOutcome = validator.validateLibrary(library)
    printOutcome("Bibliothèque", libraryOutcome, verbose)
    hasFailure = hasFailure || !libraryOutcome.isSuccess

    for (entry in library.modules) {
        println()
        println("Module ${entry.moduleId.value} (${entry.version.value}) — ${entry.path.value}")
        val bundle = try {
            repository.loadBundle(entry)
        } catch (error: ContentLoadException) {
            hasFailure = true
            println("  [FAIL] chargement du module")
            error.issues.forEach { issue ->
                println("    [${issue.severity}] ${issue.code}${issue.path?.let { " ($it)" } ?: ""} — ${issue.message}")
            }
            continue
        }
        val outcome = validator.validate(bundle)
        printOutcome("Module", outcome, verbose)
        hasFailure = hasFailure || !outcome.isSuccess
    }

    println()
    println(if (hasFailure) "Résultat global : FAIL" else "Résultat global : PASS")
    return if (hasFailure) EXIT_INVALID else EXIT_OK
}

private fun inspectContent(contentDir: Path): Int {
    val source = FilesystemContentSource(contentDir)
    val repository = EducationContentRepository(source)
    val library: Library = repository.loadLibrary()
    println("MWALIMU — inspection du contenu")
    println("Racine : $contentDir")
    println("Version de bibliothèque : ${library.libraryVersion}")
    for (entry in library.modules) {
        val bundle = repository.loadBundle(entry)
        println()
        println("${entry.moduleId.value} — ${bundle.module.title}")
        println("  version=${entry.version.value} statut=${entry.status} source=${bundle.module.sourceType}")
        println("  leçons=${bundle.module.lessons.size} disponibles=${bundle.module.lessons.count { it.availability == Availability.AVAILABLE }} planifiées=${bundle.module.lessons.count { it.availability == Availability.PLANNED }}")
        println("  ressources=${bundle.resources.resources.size} exercices=${bundle.allExercises.size} évaluations=${bundle.assessments.assessments.size}")
        println("  validation: technique=${bundle.metadata.validation.technical} pédagogique=${bundle.metadata.validation.pedagogical} linguistique=${bundle.metadata.validation.linguistic}")
        bundle.module.lessons.forEach { ref ->
            val availability = if (ref.availability == Availability.AVAILABLE) "disponible" else "planifiée"
            println("    ${ref.order.toString().padStart(2, '0')}. ${ref.lessonId.value} [${ref.status}/$availability] ${ref.title}")
        }
    }
    return EXIT_OK
}

private fun documentsReport(documentsDir: Path): Int {
    val root = documentsDir.toAbsolutePath().normalize()
    if (!Files.isDirectory(root)) {
        println("Aucun dépôt documentaire : $root")
        return EXIT_OK
    }
    val core = DocumentCore.open(root)
    val report = core.report()
    println("MWALIMU — dépôt documentaire")
    println("Racine : $root")
    println("Documents : ${report.totalDocuments} (actifs=${report.activeDocuments}, archivés=${report.archivedDocuments})")
    println("Validation documentaire en attente : ${report.pendingValidation}")
    println("Pages nécessitant OCR : ${report.needsOcr}")
    println("Propositions en attente : ${report.pendingProposals}")
    println("Provenance : en attente=${report.pendingReferences}, vérifiée=${report.verifiedReferences}, rejetée=${report.rejectedReferences}")
    println("Travaux de traitement : ${report.jobs}")
    for (document in core.documents(includeArchived = true)) {
        println(
            "  ${document.documentId.value} [${document.status}/${document.validationStatus}] " +
                "${document.title} (${document.format}, ${document.language.value}, v${document.currentVersion.value})",
        )
    }
    return EXIT_OK
}

private fun checkDocuments(documentsDir: Path): Int {
    val root = documentsDir.toAbsolutePath().normalize()
    if (!Files.isDirectory(root)) {
        println("Aucun dépôt documentaire : $root")
        return EXIT_OK
    }
    val core = DocumentCore.open(root)
    var failures = 0
    fun fail(message: String) {
        failures += 1
        println("  [FAIL] $message")
    }
    val seenChecksums = mutableMapOf<String, String>()
    val documents = core.documents(includeArchived = true)
    for (document in documents) {
        if (document.versions.none { it.version == document.currentVersion }) {
            fail("${document.documentId.value} : version courante absente de l'historique")
        }
        for (version in document.versions) {
            val bytes = core.original(document.documentId, version.version)
            if (bytes == null) {
                fail("${document.documentId.value}/${version.version.value} : original absent")
            } else {
                val digest = Hashing.sha256(bytes)
                if (digest != version.sha256.value) {
                    fail("${document.documentId.value}/${version.version.value} : SHA-256 incohérent")
                }
                seenChecksums[digest]?.let { previous ->
                    fail("${document.documentId.value}/${version.version.value} : doublon SHA-256 de $previous")
                }
                seenChecksums[digest] = "${document.documentId.value}/${version.version.value}"
            }
        }
        if (document.status == DocumentStatus.ARCHIVED && document.archivedAt == null) {
            fail("${document.documentId.value} : document archivé sans date")
        }
    }

    for (reference in core.sourceReferences()) {
        val document = core.document(reference.documentId)
        if (document == null) {
            fail("${reference.referenceId.value} : document source absent")
            continue
        }
        if (document.versions.none { it.version == reference.documentVersion }) {
            fail("${reference.referenceId.value} : version source absente")
        }
        val pageStart = reference.pageStart
        val pageEnd = reference.pageEnd
        if (pageStart != null && pageStart < 1) {
            fail("${reference.referenceId.value} : page_start invalide")
        }
        if (pageStart != null && pageEnd != null && pageEnd < pageStart) {
            fail("${reference.referenceId.value} : plage de pages inversée")
        }
        if (reference.validationStatus == SourceValidationStatus.VERIFIED &&
            (reference.validatedBy.isNullOrBlank() || reference.validatedAt.isNullOrBlank())
        ) {
            fail("${reference.referenceId.value} : VERIFIED sans réviseur ou date")
        }
        if (reference.validationStatus == SourceValidationStatus.REJECTED && reference.validatedBy.isNullOrBlank()) {
            fail("${reference.referenceId.value} : REJECTED sans réviseur")
        }
    }

    for (proposal in core.proposals()) {
        if (proposal.status == ProposalStatus.APPROVED || proposal.status == ProposalStatus.REJECTED) {
            if (proposal.reviewedBy.isNullOrBlank() || proposal.reviewedAt.isNullOrBlank()) {
                fail("${proposal.proposalId.value} : revue sans réviseur ou date")
            }
        }
        proposal.sourceReferenceIds.forEach { id ->
            if (core.sourceReference(id) == null) {
                fail("${proposal.proposalId.value} : provenance absente ${id.value}")
            }
        }
    }

    for (job in core.jobs()) {
        if (core.document(job.documentId) == null) {
            fail("${job.jobId.value} : document absent")
        }
        if (job.status in setOf(
                JobStatus.COMPLETED,
                JobStatus.PARTIALLY_COMPLETED,
                JobStatus.FAILED,
                JobStatus.CANCELLED,
            ) && job.completedAt == null
        ) {
            fail("${job.jobId.value} : travail terminé sans date de fin")
        }
        job.resultSummary?.proposalId?.let { id ->
            if (core.proposal(id) == null) {
                fail("${job.jobId.value} : proposition absente ${id.value}")
            }
        }
    }

    println(
        if (failures == 0) {
            "Dépôt documentaire : PASS (${documents.size} document(s), ${core.sourceReferences().size} provenance(s))"
        } else {
            "Dépôt documentaire : FAIL ($failures anomalie(s))"
        },
    )
    return if (failures == 0) EXIT_OK else EXIT_INVALID
}

private fun inspectDocument(documentsDir: Path, documentId: DocumentId?): Int {
    if (documentId == null) {
        System.err.println("ERREUR : document-inspect exige --document-id")
        return EXIT_USAGE
    }
    val root = documentsDir.toAbsolutePath().normalize()
    if (!Files.isDirectory(root)) {
        System.err.println("ERREUR : dossier documentaire introuvable : $root")
        return EXIT_USAGE
    }
    val core = DocumentCore.open(root)
    val document = core.document(documentId)
    if (document == null) {
        System.err.println("ERREUR : document introuvable : ${documentId.value}")
        return EXIT_INVALID
    }
    println("MWALIMU — document ${document.documentId.value}")
    println("Titre : ${document.title}")
    println("Type : ${document.documentType} / format=${document.format} / langue=${document.language.value}")
    println("Statut : ${document.status} / validation=${document.validationStatus}")
    println("Version courante : ${document.currentVersion.value}")
    println("Droits : licence=${document.rights.licenseName} traitement=${document.rights.processingAllowed} redistribution=${document.rights.redistributionAllowed}")
    document.versions.forEach { version ->
        println(
            "  version ${version.version.value} — ${version.originalFilename} " +
                "(${version.sizeBytes} octets, sha256=${version.sha256.value})",
        )
    }
    val extracted = core.extracted(document.documentId, document.currentVersion)
    if (extracted == null) {
        println("Texte extrait : absent")
    } else {
        println(
            "Texte extrait : parser=${extracted.parser.name}/${extracted.parser.version} " +
                "pages=${extracted.pageCount ?: "non paginé"} blocs=${extracted.blocks.size} " +
                "OCR requis=${extracted.needsOcrPages}",
        )
        extracted.warnings.forEach { println("  avertissement [${it.code}] ${it.message}") }
    }
    core.proposalsFor(document.documentId).forEach { proposal ->
        println(
            "  proposition ${proposal.proposalId.value} [${proposal.status}/${proposal.method}] " +
                "nœuds=${proposal.nodes.size} provenance=${proposal.sourceReferenceIds.size}",
        )
    }
    core.sourceReferencesForDocument(document.documentId).forEach { reference ->
        println(
            "  provenance ${reference.referenceId.value} [${reference.validationStatus}] " +
                "pages=${reference.pageStart ?: "?"}-${reference.pageEnd ?: "?"}",
        )
    }
    core.jobsFor(document.documentId).forEach { job ->
        println("  travail ${job.jobId.value} [${job.status}] type=${job.processingType} propositions=${job.resultSummary?.proposalId?.value ?: "-"}")
    }
    return EXIT_OK
}

private fun printOutcome(label: String, outcome: ValidationOutcome, verbose: Boolean) {
    val checks = if (verbose) {
        outcome.checks
    } else {
        outcome.checks.filter { it.status == ValidationState.FAIL || it.status == ValidationState.WARN }
    }
    for (check in checks) {
        val path = check.path?.let { " [$it]" }.orEmpty()
        println("  [${check.status}] ${check.code}$path — ${check.message}")
    }
    val failures = outcome.errors.size
    val warnings = outcome.warnings.size
    println("  → $label : ${if (failures == 0) "PASS" else "FAIL"} (${outcome.passedCount} PASS, $failures FAIL, $warnings WARN)")
}

private data class Options(
    val command: String,
    val contentDir: Path,
    val documentsDir: Path,
    val documentId: DocumentId?,
    val verbose: Boolean,
    val help: Boolean,
) {
    companion object {
        fun parse(args: Array<String>): Options {
            var command: String? = null
            var contentDir: Path = Paths.get("app/src/main/assets/education")
            var documentsDir: Path = Paths.get("documents")
            var documentId: DocumentId? = null
            var verbose = false
            var help = false
            var index = 0
            while (index < args.size) {
                when (val arg = args[index]) {
                    "--help", "-h" -> help = true
                    "--verbose", "-v" -> verbose = true
                    "--content-dir" -> {
                        index += 1
                        if (index >= args.size) throw IllegalArgumentException("ERREUR : --content-dir exige un chemin")
                        contentDir = Paths.get(args[index])
                    }
                    "--documents-dir" -> {
                        index += 1
                        if (index >= args.size) throw IllegalArgumentException("ERREUR : --documents-dir exige un chemin")
                        documentsDir = Paths.get(args[index])
                    }
                    "--document-id" -> {
                        index += 1
                        if (index >= args.size) throw IllegalArgumentException("ERREUR : --document-id exige un identifiant")
                        documentId = DocumentId(args[index])
                    }
                    else -> {
                        if (arg.startsWith("-")) throw IllegalArgumentException("ERREUR : option inconnue : $arg")
                        if (command != null) throw IllegalArgumentException("ERREUR : commande multiple : $arg")
                        command = arg
                    }
                }
                index += 1
            }
            return Options(
                command = command ?: "validate",
                contentDir = contentDir,
                documentsDir = documentsDir,
                documentId = documentId,
                verbose = verbose,
                help = help,
            )
        }
    }
}

private fun printUsage() {
    println(
        """
        Usage : education-cli [commande] [options]

        Commandes :
          validate          valide la bibliothèque et les modules (défaut)
          inspect           affiche le catalogue et les leçons
          documents         affiche le dépôt documentaire et sa couverture
          documents-check   vérifie l'intégrité du dépôt, sans modification
          document-inspect  détaille un document (exige --document-id)
          help              affiche cette aide

        Options :
          --content-dir <chemin>    racine des assets education
                                    (défaut : app/src/main/assets/education)
          --documents-dir <chemin>  racine du dépôt documentaire
                                    (défaut : documents)
          --document-id <DOC-...>   document à inspecter
          --verbose, -v             affiche aussi les contrôles PASS
          --help, -h                affiche cette aide

        La validation JSON Schema normative reste tools/validate_content.py.
        Cette CLI vérifie les règles métier inter-fichiers et l'intégrité des
        ressources, sans Android, sans réseau et sans moteur IA.
        """.trimIndent(),
    )
}

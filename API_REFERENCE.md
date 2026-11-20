# API Reference

Version : éducation 1.x + extension documentaire 1.0.  
Toutes les API décrites ici sont hors ligne. Aucune méthode ne contacte un
service réseau, un moteur IA, Android ou `:orchestrator:*`.

## 1. Module `:education:core`

### 1.1 `EducationCore`

```kotlin
interface EducationCore {
    fun library(): Library
    fun module(moduleId: ModuleId): EducationModule?
    fun lesson(lessonId: LessonId): LessonResult
    fun resource(resourceId: ResourceId): ResourceResult
    fun exercise(exerciseId: ExerciseId): Exercise?
    fun search(query: String, filters: SearchFilters = SearchFilters()): List<SearchHit>
    fun progress(lessonId: LessonId): Progress?
    fun saveProgress(progress: Progress): Result<Unit>
    fun validationReport(moduleId: ModuleId): ValidationReport?
}
```

Implémentation : `DefaultEducationCore(source, progressStore)`.

Sources :

- `FilesystemContentSource` (JVM/CLI) ;
- `AndroidAssetContentSource` (Android).

Erreur de chargement : `ContentLoadException` contenant des `ValidationIssue`.
Aucun contenu invalide n'est chargé partiellement.

### 1.2 Recherche

```kotlin
data class SearchFilters(
    val country: String? = null,
    val grade: String? = null,
    val subject: String? = null,
    val moduleId: ModuleId? = null,
    val statuses: Set<LifecycleStatus> = emptySet(),
    val types: Set<SearchContentType> = emptySet(),
    val language: String? = null,
)

enum class SearchContentType {
    MODULE, LESSON, EXERCISE, ASSESSMENT, COMPETENCY, RESOURCE
}

data class SearchHit(
    val moduleId: ModuleId,
    val lessonId: LessonId?,
    val title: String,
    val excerpt: String,
    val score: Double,
    val type: SearchContentType = SearchContentType.LESSON,
    val contentId: String? = null,
)
```

Comportement :

- requête vide → liste vide ;
- recherche lexicale insensible à la casse pour les champs indexés ;
- `types` vide → tous les types ;
- filtres combinables ;
- tri par score décroissant puis titre ;
- aucune erreur réseau possible.

La recherche BM25 persistante n'est pas implémentée.

### 1.3 Résultats explicites

```kotlin
sealed interface LessonResult {
    data class Available(val lesson: Lesson, val resources: List<ResourceState>) : LessonResult
    data class Planned(val summary: LessonSummary) : LessonResult
    data class Missing(val lessonId: LessonId) : LessonResult
    data class Invalid(val lessonId: LessonId, val errors: List<ValidationIssue>) : LessonResult
    data class NotAvailable(val lessonId: LessonId, val reason: String) : LessonResult
}

sealed interface ResourceResult {
    data class Available(val resource: Resource) : ResourceResult
    data class Missing(val resourceId: ResourceId) : ResourceResult
    data class Invalid(val resourceId: ResourceId, val errors: List<ValidationIssue>) : ResourceResult
}
```

## 2. Module `:education:documents`

### 2.1 Ouverture

```kotlin
val core = DocumentCore.open(
    root = Paths.get("documents"),
    extractor = RuleBasedExtractor(),      // défaut
    ocrEngine = null,                       // optionnel
)

// Ou avec un dépôt personnalisé :
val core = DocumentCore(
    store = FilesystemDocumentStore(root),
    timeline = SystemTimeline(),
    extractor = RuleBasedExtractor(),
    ocrEngine = null,
    parsers = ParserRegistry(),
)
```

Android :

```kotlin
val core = createDocumentCore(context) // filesDir/documents
```

### 2.2 Import

```kotlin
fun import(request: ImportDocumentRequest): DocumentImportResult
fun importVersion(request: ImportVersionRequest): DocumentImportResult
fun archive(documentId: DocumentId): DocumentRecord
```

`ImportDocumentRequest` (essentiel) :

- `bytes`, `originalFilename` ;
- `title`, `documentType`, `language`, `rights` ;
- `country`, `educationLevel`, `grade`, `subject` ;
- `author`, `publisher`, `sourceInstitution` ;
- `importedBy`, `origin`, `notes` ;
- `documentId` optionnel ;
- `version` initiale (`1.0.0` par défaut).

`DocumentImportResult` :

```kotlin
sealed interface DocumentImportResult {
    data class Imported(val document: DocumentRecord) : DocumentImportResult
    data class Duplicate(
        val existingDocumentId: DocumentId,
        val existingVersion: SemVer,
        val sha256: String,
    ) : DocumentImportResult
}
```

`DocumentImportException` expose un `code` stable (voir
`DOCUMENT_MANAGEMENT.md`).

### 2.3 Traitement

```kotlin
fun process(
    documentId: DocumentId,
    version: SemVer? = null,
    type: ProcessingType = ProcessingType.FULL,
): ProcessingJob

fun extracted(documentId: DocumentId, version: SemVer? = null): ExtractedDocument?
fun jobs(): List<ProcessingJob>
fun jobsFor(documentId: DocumentId): List<ProcessingJob>
```

`ProcessingType` : `PARSE`, `OCR`, `PEDAGOGICAL_EXTRACTION`, `FULL`.
`ProcessingJob` contient statut, étapes, erreurs, avertissements, résumé et
`lastError`. Le traitement est synchrone.

### 2.4 Propositions

```kotlin
fun proposals(): List<ExtractionProposal>
fun proposalsFor(documentId: DocumentId): List<ExtractionProposal>
fun proposal(proposalId: ProposalId): ExtractionProposal?
fun updateProposal(proposal: ExtractionProposal): ExtractionProposal
fun approveProposal(
    proposalId: ProposalId,
    reviewer: String,
    notes: String? = null,
): ExtractionProposal
fun rejectProposal(
    proposalId: ProposalId,
    reviewer: String,
    reason: String,
): ExtractionProposal
```

Erreurs : `ProposalWorkspaceException` pour édition non permise, provenance
absente ou revue invalide.

### 2.5 Provenance

```kotlin
fun sourceReferences(): List<SourceReference>
fun sourceReference(referenceId: ReferenceId): SourceReference?
fun sourceReferencesForDocument(documentId: DocumentId): List<SourceReference>
fun createSourceReference(request: CreateSourceReferenceRequest): SourceReference
fun validateSourceReference(
    referenceId: ReferenceId,
    verified: Boolean,
    reviewer: String,
    comment: String,
): SourceReference
fun publicationAllowed(references: Collection<SourceReference>): Boolean
```

`CreateSourceReferenceRequest` accepte document/version, relation, pages,
chapitre/section/paragraphe/tableau/figure, extrait, transformation, confiance,
notes et liens de contenu.

`publicationAllowed` retourne `true` uniquement si toutes les références sont
`VERIFIED`.

### 2.6 Validation

```kotlin
fun validationRecords(): List<ValidationRecord>
fun review(request: ValidationReviewRequest): ValidationRecord
fun revoke(
    recordId: ValidationRecordId,
    reviewer: String,
    comment: String,
): ValidationRecord
```

`ValidationReviewRequest` exige un sujet, un réviseur, au moins une dimension
unique. Voir `VALIDATION_WORKFLOW.md`. Pour un document à sa version courante,
le statut global est reporté sur `DocumentRecord.validation_status`; une
révocation fait de même avec `REJECTED`.

### 2.7 Recherche documentaire

```kotlin
fun search(
    query: String,
    filters: DocumentSearchFilters = DocumentSearchFilters(),
): List<DocumentSearchHit>
```

`DocumentSearchKind` : `DOCUMENT`, `EXTRACTED_TEXT`, `PROPOSAL`,
`SOURCE_REFERENCE`.

`DocumentSearchFilters` :

- `country`, `educationLevel`, `grade`, `subject`, `language` ;
- `documentType`, `format`, `validationStatus` ;
- `includeArchived`, `documentId`, `proposalStatus` ;
- `kinds`.

Requête vide → liste vide. Recherche lexicale offline, sans index persistant.

### 2.8 Rapport et sauvegarde

```kotlin
fun report(): DocumentCoverageReport
fun backup(target: Path): Path
```

Restauration :

```kotlin
val restored = DocumentCore.restore(
    backup = Paths.get("backup-documents"),
    destination = Paths.get("documents-restaures"),
    ocrEngine = null,
)
```

La destination de restauration doit être nouvelle. Aucune fusion silencieuse
n'est effectuée.

`DocumentCoverageReport` : total, actifs, archivés, validation en attente,
pages OCR requises, propositions en attente, provenances par statut, nombre de
travaux.

`backup` copie le dépôt dans une destination nouvelle. `restore` le recrée dans
un répertoire nouveau et vérifie les objets via le même magasin.

### 2.9 Parsers et OCR

```kotlin
interface DocumentParser {
    val name: String
    val version: String
    fun supports(format: DocumentFormat): Boolean
    fun parse(document: DocumentRecord, version: SemVer, bytes: ByteArray): ParsedDocument
}

interface OcrEngine {
    val name: String
    val version: String
    fun isAvailable(): Boolean
    fun recognize(image: ByteArray, mimeType: String): OcrOutcome
}
```

`ParserRegistry` contient TXT, DOCX, PPTX, PDF, JPG, PNG. Les adapters sont
remplaçables.

## 3. CLI

```text
education-cli [commande] [options]

Commandes :
  validate          valide la bibliothèque et les modules (défaut)
  inspect           affiche le catalogue et les leçons
  documents         affiche le dépôt documentaire et sa couverture
  documents-check   vérifie l'intégrité du dépôt, sans modification
  document-inspect  détaille un document (exige --document-id)
  help              affiche l'aide

Options :
  --content-dir <chemin>    racine des assets education
  --documents-dir <chemin>  racine du dépôt documentaire (défaut : documents)
  --document-id <DOC-...>   document à inspecter
  --verbose, -v             affiche aussi les contrôles PASS
  --help, -h                affiche l'aide
```

Codes de sortie :

- `0` : succès / aucun problème ;
- `1` : contenu ou dépôt invalide ;
- `2` : usage incorrect.

## 4. Garanties et limites

Garanties :

- API sans Android et sans réseau dans `core` et `documents` ;
- import immuable et atomique ;
- doublons SHA-256 explicites ;
- aucune proposition insérée directement dans le curriculum ;
- publication bloquée par provenance non vérifiée ;
- résultats et exceptions explicites.

Non garanti / non implémenté :

- SQLite `education.db` ;
- BM25 persistant ;
- import `.mwmodule` et signature ;
- OCR PDF/PPTX par rendu de pages ;
- publication automatique après approbation de proposition ;
- validation pédagogique ou linguistique simulée.

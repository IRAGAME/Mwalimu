# Architecture — MWALIMU Education Core

Version : 2.0 — extension documentaire (Phases 1–3 préservées)  
Périmètre : noyau éducatif hors ligne, gestion documentaire, extraction
pédagogique et traçabilité des sources.  
Dépendances interdites dans `:education:core` et `:education:documents` :
Android, Compose, Internet, Qwen, Ollama, llama.cpp, AI Engine, AI Orchestrator.

> **Périmètre applicatif actuel** : le MVP 7e ne publie que
> `BI-G7-ENT-001` et `BI-G7-FRA-001`, comme décrit dans
> `docs/product/PHASE_10_SCOPE_7E.md`. Les modules G1/G8 mentionnés dans ce
> document historique restent des exemples de conception et des fixtures de
> tests, pas le catalogue embarqué de l'application.

## 1. Objectif

Fournir un noyau éducatif autonome pour le Burundi qui :

- fonctionne sans Internet et sans moteur IA ;
- charge des modules pédagogiques versionnés depuis les assets ou un import local ;
- importe des documents sources sans jamais modifier leurs originaux ;
- extrait du texte et des propositions pédagogiques éditables ;
- conserve la provenance de chaque élément dérivé ;
- bloque la publication tant que les validations et la provenance ne sont pas conformes ;
- expose des API stables, testables et utilisables par Android, la CLI et de futurs outils.

Le cours pilote reste `BI-G1-KIR-001` (Kirundi, 1re année fondamentale).
Le module `BI-G8-MAT-001` ajoute quatre leçons de mathématiques 8e
(`DRAFT`/`RECONSTRUCTED`) et a servi de premier contenu réellement chargé par
l'application et par le Tuteur. Il n'est plus publié dans le MVP 7e. Sa
validation technique passe ; les revues pédagogique et linguistique restent
en attente.

## 2. Principe central

Un **document source** n'est pas une **ressource pédagogique**.

| Objet | Nature | Peut être publié comme contenu ? |
|---|---|---|
| Document source | Preuve, programme, manuel, guide, référentiel | Non ; il reste une source versionnée |
| Texte extrait | Représentation structurée d'une version source | Non ; objet intermédiaire |
| Proposition d'extraction | Brouillon éditable avec provenance | Non ; doit être revu puis promu explicitement |
| Leçon / exercice / évaluation / ressource | Contenu pédagogique du curriculum | Oui, après validation et provenance vérifiée |

Aucun import, parser, OCR ou extracteur ne publie directement dans le curriculum.

## 3. Modules Gradle

```mermaid
flowchart LR
    APP[:app<br/>Compose Android] --> AND[:education:android<br/>adapters]
    AND --> CORE[:education:core<br/>Kotlin/JVM pur]
    CLI[:education:cli<br/>validation et inspection] --> CORE
    CLI --> DOCS[:education:documents<br/>Kotlin/JVM pur]
    AND --> DOCS
    DOCS --> CORE
    AI[Moteur IA optionnel<br/>client externe] -. lecture seule .-> CORE
    CORE --> CONTENT[(assets / contenu structuré)]
    DOCS --> STORE[(dépôt documentaire<br/>système de fichiers)]
```

| Module | Type | Rôle |
|---|---|---|
| `:education:core` | Kotlin/JVM pur | Modèles, chargement strict, validation métier, API publique, recherche |
| `:education:documents` | Kotlin/JVM pur | Documents, ingestion, parsing, OCR remplaçable, extraction, provenance, validation documentaire, recherche offline |
| `:education:android` | Android library | Accès aux assets et ouverture du dépôt documentaire sous `filesDir` |
| `:education:cli` | JVM | Validation du contenu et inspection du dépôt documentaire |
| `:app` | Android app | UI Compose, navigation, intégration du cours |

Règles de dépendance :

- `core` ne dépend d'aucun autre module du projet, ni d'Android, ni du réseau, ni de l'IA.
- `documents` dépend uniquement de `core` et de la bibliothèque standard JVM.
- `android` et `cli` dépendent de `core` ; ils peuvent dépendre de `documents`.
- `app` dépend de `android`.
- `:orchestrator:*` n'est pas modifié et n'est pas requis pour compiler ou tester l'éducation.

## 4. API publique

Le noyau éducatif expose toujours `EducationCore` :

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

`SearchHit` porte désormais un `type` explicite (`MODULE`, `LESSON`,
`EXERCISE`, `ASSESSMENT`, `COMPETENCY`, `RESOURCE`) et un `contentId`. Les
champs ajoutés ont des valeurs par défaut ; les appels existants restent
compatibles.

Le module documentaire expose `DocumentCore` comme façade synchrone et purement
JVM. Ses signatures sont documentées dans `API_REFERENCE.md`.

## 5. Stockage

### 5.1 Contenu éducatif

```text
app/src/main/assets/education/        # lecture seule
  library.json
  modules/BI/G1/KIR/BI-G1-KIR-001/...
  modules/BI/G8/MAT/BI-G8-MAT-001/... # 4 leçons, 20 exercices, 1 évaluation

filesDir/education/                   # imports futurs
  modules/...
  staging/...
  backups/...
  education.db                        # prévu, non implémenté
```

`education.db`, l'index BM25 persistant, l'import de paquets `.mwmodule` et la
vérification de signature restent **planifiés**. Ils ne sont pas simulés comme
terminés.

### 5.2 Dépôt documentaire

```text
<documents-dir>/
  documents/<DOC-ID>/
    document.json
    versions/<semver>/
      original.<ext>                  # octets immuables
      extracted.json                  # texte structuré dérivé
  jobs/<JOB-ID>.json
  proposals/<PROP-ID>.json
  references/<REF-ID>.json
  validation/<VALR-ID>.json
  .staging/                           # imports atomiques
```

- L'original n'est jamais réécrit.
- Un nouvel import produit une nouvelle version ; l'historique est conservé.
- Les écritures JSON utilisent `encodeDefaults = true` afin que les tableaux
  obligatoires vides restent explicites.
- Une sauvegarde copie l'arborescence complète dans une destination nouvelle.
- Une restauration recrée le dépôt dans un répertoire nouveau ; aucune fusion
  silencieuse n'est autorisée.

## 6. Flux d'ingestion

```mermaid
flowchart TD
    A[Fichier local] --> B[Validation taille / extension / signature]
    B --> C[SHA-256]
    C --> D{Doublon ?}
    D -- oui --> E[DocumentImportResult.Duplicate]
    D -- non --> F{Droits processing_allowed ?}
    F -- non --> X[Refus]
    F -- oui --> G[Staging]
    G --> H[Écriture original + document.json]
    H --> I[Renommage atomique]
    I --> J[Version active]
```

Détails :

- formats acceptés : PDF, DOCX, PPTX, TXT, JPG, PNG ;
- détection de format par extension **et** signature/ structure ;
- doublon = même SHA-256, retour explicite `Duplicate` et non une exception ;
- droits de traitement obligatoires ; redistribution suivie séparément ;
- métadonnées : auteur, éditeur, institution, licence, copyright, restrictions,
  attribution ;
- l'import initial crée la version `1.0.0` ;
- `DocumentStatus` vaut `ACTIVE` ou `ARCHIVED` ;
- l'archivage interdit les nouvelles versions et masque le document de la
  recherche par défaut.

## 7. Flux de traitement

```mermaid
flowchart LR
    D[Document + version] --> V[Validation documentaire]
    V --> P[Parser remplaçable]
    P --> T[Texte structuré]
    T --> O{Pages sans texte ?}
    O -- oui --> R[OCR optionnel]
    O -- non --> E[Extraction pédagogique]
    R --> E
    E --> W[Workspace de propositions]
    W --> H[Revue humaine]
    H --> C[Promotion explicite hors module]
```

Le pipeline est **synchrone et offline**. Aucun démon, aucune file durable,
aucune reprise automatique n'est revendiquée. Un travail est persisté avant et
après exécution ; `resumable` vaut `false`.

Statuts de travail : `QUEUED`, `RUNNING`, `PARTIALLY_COMPLETED`, `COMPLETED`,
`FAILED`, `CANCELLED`. Un OCR indisponible produit un avertissement explicite
et, pour `FULL`/`OCR`, un statut `PARTIALLY_COMPLETED` — jamais un faux succès.

## 8. Parsers et OCR

Les parsers sont des adapters remplaçables derrière `ParserRegistry` :

- TXT : découpage par formulaire (`\f`) ; pages non inventées ;
- DOCX : extraction XML du corps, paragraphes et tableaux simples ;
- PPTX : ordre des diapositives, texte des formes ;
- PDF : extracteur conservateur de flux de texte non chiffrés, filtres limités ;
- JPG/PNG : marquage OCR, pas de pixels décodés par le noyau.

L'OCR est une interface `OcrEngine`. `TesseractCliOcrEngine` est optionnel et
exige `MWALIMU_OCR_LANG` ; il ne choisit jamais une langue silencieusement.
Sans moteur configuré, le résultat contient `OCR_NOT_CONFIGURED`. Les PDF et
PPTX scannés nécessitent un adaptateur de rendu de pages qui n'est pas inclus.

## 9. Extraction pédagogique

Deux couches sont séparées :

1. `PedagogicalExtractor` produit un `ExtractionDraft` rule-based ou fourni par
   un adaptateur futur (IA optionnelle, jamais obligatoire).
2. `ProposalWorkspace` persiste une `ExtractionProposal` `PENDING`, éditable,
   approuvable ou rejetable.

Règles :

- aucun nœud sans `source_reference_ids` ;
- chaque référence doit exister et être liée à la proposition ;
- une proposition rejetée reste consultable avec son réviseur, sa date et son motif ;
- l'approbation d'une proposition ne publie rien et ne modifie aucune leçon ;
- une extraction rule-based n'invente pas de confiance ; une confiance n'apparaît
  que si un moteur (OCR, IA) en fournit une.

## 10. Provenance et validation

Une `SourceReference` (`REF-...`) identifie :

- le document et sa version ;
- les pages/chapitres/sections/paragraphes/tableaux/figures lorsqu'ils existent ;
- l'extrait source ;
- la relation (`DIRECT_EXTRACTION`, `CONTENT_REFERENCE`, `ADAPTATION`,
  `PEDAGOGICAL_INSPIRATION`, `CROSS_REFERENCE`) ;
- le statut (`PENDING`, `VERIFIED`, `REJECTED`) ;
- le réviseur et la date lorsqu'il y a décision ;
- les liens vers le contenu (`SourceContentLink`).

Le catalogue de provenance d'un module est `source_references_manifest` dans
`module.json`. Les contenus référencent les entrées via `source_reference_ids`.
Le `Reference` bibliographique historique reste distinct.

La politique de publication (`PublicationPolicy` et `ContentValidator`) exige :

- les trois axes pédagogiques/techniques/linguistiques `PASS` ;
- un rapport cohérent ;
- toutes les références de provenance `VERIFIED` pour tout contenu `PUBLISHED`.

Une référence `PENDING` ou `REJECTED` bloque la publication. Les axes de
validation restent indépendants : technique, authenticité documentaire, source officielle,
pédagogique, linguistique, traçabilité, qualité des ressources, droits.

## 11. Cycle de vie

```text
DRAFT → REVIEW → VALIDATED → PUBLISHED → ARCHIVED
```

- `REVIEW` est le statut canonique ; `UNDER_REVIEW` n'est qu'un alias conceptuel documenté.
- Un rejet ne supprime jamais l'historique ; il crée un enregistrement de validation.
- Une modification d'un contenu validé exige une nouvelle revue.
- Aucun statut ne progresse automatiquement.

## 12. Recherche

### 12.1 Contenu structuré

`DefaultEducationCore.search` recherche offline dans :

- modules, leçons, exercices, évaluations, compétences et ressources ;
- filtres pays, niveau, discipline, module, statut, langue et types ;
- résultats typés et triés ;
- aucune dépendance réseau.

La recherche actuelle est lexicale en mémoire. Un index BM25 persistant reste
planifié et n'est pas revendiqué.

### 12.2 Documents

`DocumentSearch` recherche offline dans :

- métadonnées documentaires ;
- texte extrait de la version courante ;
- propositions éditables ;
- références de provenance ;
- filtres pays, niveau, classe, discipline, langue, type, format, statut de
  validation, statut de proposition, document et type de résultat.

Aucun index de recherche documentaire externe n'est utilisé.

## 13. Sécurité et intégrité

- validation stricte des chemins et refus des traversées `..` ;
- originaux immuables et hachés SHA-256 ;
- imports en staging puis renommage atomique ;
- pas d'écrasement silencieux ;
- pas d'exécution de code contenu dans un document ;
- taille maximale et nombres de fichiers contrôlés ;
- OCR et extracteurs IA optionnels, sans autorité de publication ;
- aucune donnée d'élève dans les documents ou propositions.

## 14. État vérifié

- `:education:core` compile et ses tests passent hors ligne.
- `:education:documents` compile et ses tests passent hors ligne.
- `:education:android` compile avec l'adaptateur documentaire.
- `:education:cli` compile et expose l'inspection/validation documentaire.
- Le validateur Python et ses auto-tests passent avec `tools/.venv/bin/python`.
- Le contenu pilote existant reste inchangé.

Non implémenté et annoncé comme tel :

- base SQLite `education.db` et migrations Room/SQLite ;
- index BM25 persistant ;
- import de paquets `.mwmodule` et vérification de signature ;
- rendu de pages PDF/PPTX pour OCR ;
- contenu kirundi réel, enregistrements natifs et revue pédagogique/linguistique ;
- publication effective de contenu dérivé sans réviseurs humains.

## 15. Références

- `ARCHITECTURE_AUDIT.md` — audit initial et mise à jour d'implémentation.
- `DOCUMENT_MANAGEMENT.md` — dépôt documentaire et droits.
- `DOCUMENT_PROCESSING_PIPELINE.md` — parsing, OCR, travaux.
- `PEDAGOGICAL_EXTRACTION.md` — propositions et promotion.
- `SOURCE_TRACEABILITY.md` — provenance.
- `VALIDATION_WORKFLOW.md` — revues et publication.
- `API_REFERENCE.md` — API éducative et documentaire.
- `DATA_SCHEMAS.md` — schémas JSON normatifs.
- `MIGRATION_GUIDE.md` — migration depuis la Phase 3.
- `docs/DATA_MODEL.md`, `docs/JSON_SCHEMAS.md`, `docs/EDUCATION_CORE_API.md` — documentation historique maintenue.

# Architecture Audit — MWALIMU EDUCATION CORE

Date : 2026-11-03  
Périmètre audité : `:app`, `:education:core`, `:education:android`, `:education:cli`,
`:orchestrator:*`, schémas JSON, validateurs, contenu pilote et documentation.  
Méthode : lecture du code et des contrats existants, exécution de la suite de tests
de référence, comparaison avec le cahier des charges « Document Management,
Ingestion, Pedagogical Extraction & Source Traceability ».

> Les sections 1 à 13 décrivent l'état réel **avant** l'extension. Elles ne
> présentent comme existant que ce qui était effectivement implémenté et testé
> dans le dépôt à ce moment-là. La section 14 consigne l'état après
> implémentation et la dernière vérification hors ligne.

## 1. Synthèse

Le projet contient déjà un noyau éducatif hors ligne solide pour le contenu
structuré : bibliothèque, modules, leçons, exercices, évaluations, ressources,
validation métier et API publique. La Phase 3 est fonctionnelle.

En revanche, il n'existe encore **aucun sous-système de gestion documentaire** :
pas d'import de PDF/DOCX/PPTX/images, pas de stockage de documents originaux,
pas de parsing, pas d'OCR, pas de travaux de traitement, pas d'extraction
pédagogique, pas de workspace de propositions, pas de provenance documentaire
exploitable, pas de registre de validation générique et pas de recherche sur le
texte documentaire.

Le présent audit distingue donc clairement :

- ce qui existe et doit être conservé ;
- ce qui existe partiellement et doit être étendu ;
- ce qui manque et doit être ajouté sans dupliquer l'existant.

## 2. Modules Gradle existants

```text
:app
  └── :education:android
        └── :education:core

:education:cli
  └── :education:core

:orchestrator:api        (aucune dépendance production)
:orchestrator:core       └── :orchestrator:api
:orchestrator:runtime    └── :orchestrator:api, :orchestrator:core
:orchestrator:testing    └── :orchestrator:api
```

### 2.1 `:education:core`

Kotlin/JVM pur. Dépend de `kotlinx.serialization-json` uniquement.

Responsabilités actuelles :

- value objects d'identifiants canoniques (`ModuleId`, `LessonId`,
  `ResourceId`, `ExerciseId`, `AssessmentId`, `ReferenceId`, etc.) ;
- modèles sérialisables du contenu pédagogique ;
- `EducationJson` strict : champs inconnus refusés, pas de coercition ;
- `ContentSource` / `FilesystemContentSource` / `PathSafety` ;
- `EducationContentRepository` avec chargement tout-ou-rien et erreurs
  structurées ;
- `ContentValidator` : contrôles inter-fichiers, statuts, références, compteurs,
  SHA-256, fixtures techniques, garde linguistique ;
- API `EducationCore` et implémentation `DefaultEducationCore` ;
- `ProgressStore` / `InMemoryProgressStore`.

### 2.2 `:education:android`

Adaptateur Android minimal :

- `AndroidAssetContentSource` : lecture seule de `assets/education/` ;
- `createEducationCore()` : fabrique du noyau avec progression optionnelle.

Aucune dépendance de `:education:core` vers Android. La séparation est correcte.

### 2.3 `:education:cli`

Application JVM hors ligne :

- `validate` : validation métier du contenu ;
- `inspect` : catalogue, disponibilité et axes de validation ;
- codes de sortie `0`, `1`, `2`.

### 2.4 `:app`

Application Android/Compose existante. `AppContainer` instancie un seul
`DefaultEducationCore` depuis les assets. `EducationCoreContentSource` mappe le
module `BI-G8-MAT-001` vers les écrans, et `EducationCoreAdapter` alimente
l'Orchestrateur avec la même instance. `DemoMathContentSource` ne sert plus que
de repli si le module embarqué est invalide. La progression locale reste dans
`MwalimuDatabase` et n'est pas encore lue par les cartes de chapitre.

### 2.5 Orchestrateur

Les modules `:orchestrator:*` sont indépendants du noyau éducatif et ne doivent
pas être modifiés pour cette évolution. Le futur sous-système documentaire ne
doit introduire aucune dépendance vers eux.

## 3. Contrats de données existants

### 3.1 Schémas JSON Schema Draft 2020-12

Douze schémas présents :

- `common.schema.json` ;
- `library.schema.json` ;
- `module.schema.json` ;
- `metadata.schema.json` ;
- `lesson.schema.json` ;
- `exercise.schema.json` ;
- `assessment.schema.json` ;
- `assessments-manifest.schema.json` ;
- `resource.schema.json` ;
- `resources-manifest.schema.json` ;
- `validation-report.schema.json` ;
- `package-manifest.schema.json`.

Le validateur Python `tools/validate_content.py` est normatif pour JSON Schema
2020-12. Le noyau Kotlin applique un décodage strict et les règles métier, sans
réimplémenter entièrement JSON Schema.

### 3.2 Contenu pilote

`BI-G1-KIR-001` contient :

- 10 leçons déclarées : 001–004 `AVAILABLE`/`DRAFT`, 005–010 `PLANNED`/`DRAFT` ;
- 10 ressources : 8 `MISSING`, 2 démos techniques disponibles (audio français
  `TTS_DEMO`, image placeholder) ;
- 9 exercices, dont 1 `TECHNICAL_FIXTURE` ;
- 1 évaluation sommative `PLANNED` ;
- validation technique `PASS`, axes pédagogique et linguistique `PENDING`.

`BI-G8-MAT-001` contient :

- 4 leçons `AVAILABLE`/`DRAFT` (fractions, équations, Pythagore, pourcentages) ;
- 4 ressources texte françaises `AVAILABLE` avec empreinte SHA-256 ;
- 20 exercices QCM à correction déterministe ;
- 4 évaluations formatives locales et 1 évaluation sommative ;
- validation technique `PASS`, axes pédagogique et linguistique `PENDING` ;
- provenance `RECONSTRUCTED` depuis `curriculum/math_8e.json`, sans conformité
  officielle vérifiée.

### 3.3 Domaines déjà modélisés

Présents :

- curriculum : module, séquences, objectifs, compétences, prérequis ;
- leçons : contenu, activités, tableau, ressources, exercices, remédiation ;
- exercices : QCM, sélection d'image, audio, saisie, appariement, assemblage,
  ordonnancement, écriture, oral ;
- évaluations formatives et sommatives/diagnostiques ;
- ressources : type, langue, intégrité, disponibilité, validation ;
- cycle de vie `DRAFT`, `REVIEW`, `VALIDATED`, `PUBLISHED`, `ARCHIVED` ;
- trois axes de validation technique, pédagogique, linguistique ;
- progression en mémoire ;
- manifeste de paquet `.mwmodule` (schéma seulement).

Absents :

- document source et version documentaire ;
- droits et permissions de traitement/redistribution documentaire ;
- parser et OCR ;
- travaux de traitement et reprise ;
- propositions d'extraction et workspace de revue ;
- références de provenance normalisées ;
- registre de validation génériques avec historique ;
- recherche plein texte documentaire ;
- persistance SQLite réellement implémentée ;
- import `.mwmodule` réellement implémenté ;
- vérification de signature de paquet.

## 4. Fonctionnalités réellement opérationnelles

| Domaine | État | Preuve / limite |
|---|---|---|
| Chargement strict des modules | Opérationnel | Tests JVM, CLI |
| Validation des statuts et axes | Opérationnel | `ContentValidator`, Python |
| Intégrité des ressources | Opérationnel | taille + SHA-256 |
| Ressources manquantes sans substitution | Opérationnel | résultats explicites |
| Recherche hors ligne métadonnées | Opérationnel, basique | module/leçon uniquement |
| Progression | En mémoire seulement | pas de SQLite |
| API publique de lecture | Opérationnel | `EducationCore` |
| Parsing PDF/DOCX/PPTX/TXT/images | Absent | — |
| OCR | Absent | — |
| Import documentaire | Absent | — |
| Provenance | Absent | `Reference` actuel = citation bibliographique legacy |
| Workspace d'extraction | Absent | — |
| Registre de validation | Absent | rapport de module seulement |
| Recherche documentaire | Absente | — |
| Export de paquets étudiants | Absent | — |

## 5. Incohérences et faiblesses constatées

1. **Deux notions de référence non reliées.** `common.schema.json#/$defs/reference`
   décrit une citation bibliographique (`reference_id`, titre, type, page,
   `verified`) mais ne permet pas de tracer un document source versionné, une
   plage de pages, une méthode d'extraction ou un statut de validation de
   provenance. Il faut conserver ce type pour la compatibilité et ajouter un
   type distinct `source_reference`, relié par `source_reference_ids`.
2. **`SourceType.IMPORTED` existe mais aucun import documentaire ne l'alimente.**
   Le statut ne suffit pas à prouver la provenance.
3. **`passing_score` est ambigu.** Il est borné à 0..100 et vaut 70 dans le
   contenu pilote, donc il exprime un pourcentage, tandis que
   `grading.max_score`/`pass_score` expriment des points. Le contrat doit être
   documenté et vérifié explicitement ; aucun nouveau champ ne doit créer deux
   sources de vérité.
4. **La documentation API mentionne `Module` alors que le code expose
   `EducationModule`.** `docs/DATA_MODEL.md` est en retard sur `EDUCATION_CORE_API.md`
   et sur le code.
5. **Le cycle de vie demandé utilise `UNDER_REVIEW` ; le projet utilise
   `REVIEW`.** Il ne faut pas renommer sans migration. `REVIEW` reste le statut
   canonique et sera documenté comme équivalent à « under review ».
6. **La recherche est présentée comme extensible mais ne couvre que les
   métadonnées de module/leçon.** Elle ne cherche ni exercices, ni évaluations,
   ni compétences, ni ressources, ni documents.
7. **La persistance annoncée `education.db` n'existe pas.** Seule la base de
   démonstration `mwalimu.db` de l'application existe. Il ne faut pas la
   réutiliser pour le noyau.
8. **L'import `.mwmodule` est spécifié mais non implémenté.** Les règles de
   sécurité existent dans la documentation, pas dans le code.
9. **Les schémas de paquet et de validation ne sont pas reliés aux nouveaux
   objets documentaires.** Il faut un registre de validation commun.
10. **L'UI n'est pas branchée au noyau kirundi.** Le modèle de démonstration
    reste séparé ; toute intégration doit être progressive et ne pas casser
    l'application actuelle.

## 6. Risques de migration

| Risque | Niveau | Mitigation |
|---|---|---|
| Casser le décodage strict en ajoutant des champs | Moyen | champs optionnels avec valeurs par défaut vides, schémas mis à jour en même temps |
| Faire croire qu'un contenu extrait est validé | Élevé | statut `PENDING`, workspace séparé, aucune écriture directe dans le curriculum |
| Introduire une dépendance PDF/OCR lourde ou réseau | Élevé | adaptateurs optionnels, parsers JDK, aucune dépendance obligatoire |
| Dupliquer les références documentaires dans chaque leçon | Moyen | catalogue `source-references` + IDs, lien inverse `content_links` |
| Perdre l'original importé | Élevé | fichier original immuable, SHA-256, import en staging + renommage atomique |
| Accepter un document sans droits de traitement | Élevé | métadonnées de droits obligatoires, refus explicite |
| Confondre score brut et pourcentage | Moyen | contrat documenté + tests de bornes |
| Faire évoluer le schéma sans migration | Moyen | version de schéma, documents optionnels, guide de migration |
| Écraser un contenu existant lors d'un import | Élevé | politique `REJECT` par défaut, backup, staging |
| Rendre le noyau dépendant d'Android | Élevé | nouveaux modules JVM purs, adaptateurs séparés |

## 7. Architecture cible recommandée

```text
:app
  ├── :education:android        adaptateurs Android (assets, filesDir, SQLite à venir)
  └── :education:documents      optionnel pour l'UI documentaire
        └── :education:core     contrats pédagogiques + provenance + validation

:education:cli
  ├── :education:core
  └── :education:documents      validation/inspection documentaire hors ligne

:orchestrator:*                 inchangé, aucune dépendance éducative nouvelle
```

Nouveau module :

- `:education:documents` (Kotlin/JVM pur) : ingestion, stockage documentaire,
  parsing, OCR, jobs, extraction, provenance, registre de validation, recherche
  documentaire. Il dépend de `:education:core` pour les IDs, les statuts et les
  contrats de validation partagés, jamais l'inverse.

Extensions de `:education:core` :

- IDs `DocumentId`, `JobId`, `ProposalId`, `ValidationRecordId` ;
- `SourceReference` et `SourceReferencesManifest` ;
- `ValidationRecord` et dimensions ;
- champs optionnels `source_reference_ids` sur les objets pédagogiques ;
- champ optionnel `source_references_manifest` dans `module.json` ;
- contrôles de provenance dans `ContentValidator`.

Extensions de `:education:cli` :

- inspection et validation du dépôt documentaire ;
- aucune dépendance réseau.

## 8. Décisions de conception

1. **Séparer document source et ressource pédagogique.** Le document source vit
   dans le dépôt documentaire ; la ressource pédagogique reste dans
   `resources/resources.json`. Une ressource peut référencer une provenance,
   mais un PDF original n'est jamais une ressource de leçon.
2. **Utiliser un catalogue de références par module.** Les objets pédagogiques
   portent `source_reference_ids`; le catalogue porte les détails complets. Les
   liens inverses permettent de retrouver les contenus dérivés d'un document.
3. **Conserver les anciens `Reference`.** Ils restent des citations
   bibliographiques legacy. Le nouveau type `SourceReference` est distinct pour
   éviter une migration destructive.
4. **Aucun parser/OCR obligatoire.** Les parsers de base utilisent uniquement le
   JDK. L'OCR est une interface remplaçable ; Tesseract CLI est un adaptateur
   optionnel, jamais une dépendance du noyau.
5. **Aucune extraction directe dans le curriculum.** Les propositions sont
   stockées dans un workspace et doivent être revues, approuvées ou rejetées.
6. **Confiance uniquement si fournie.** Le extracteur rule-based n'invente pas de
   score de confiance ; l'OCR peut en fournir un. Une confiance élevée ne
   remplace jamais une validation humaine.
7. **Statuts conservés.** `REVIEW` reste le statut existant. `UNDER_REVIEW` du
   cahier des charges est documenté comme alias conceptuel, sans renommage de
   schéma.
8. **`passing_score` = pourcentage.** Le contrat est explicite : 0..100 et
   pourcentage de maîtrise. `grading.max_score`/`pass_score` restent des points.
9. **Recherche documentaire séparée.** L'API existante reste stable. Un service
   `DocumentSearchService` couvre documents, texte extrait, propositions et
   références. La recherche curriculum existante est conservée et pourra être
   unifiée plus tard sans rupture.

## 9. Fichiers à modifier

- `settings.gradle.kts` : ajouter `:education:documents`.
- `education/core/build.gradle.kts` : aucune dépendance nouvelle.
- `education/core/src/main/kotlin/.../model/*.kt` : IDs, provenance, validation,
  champs optionnels.
- `education/core/src/main/kotlin/.../repository/EducationContentRepository.kt` :
  chargement du catalogue de références.
- `education/core/src/main/kotlin/.../validation/ContentValidator.kt` : contrôles
  de provenance.
- `schemas/*.schema.json` : nouveaux schémas et extensions compatibles.
- `tools/validate_content.py` : validation des nouveaux schémas et références.
- `education/cli/src/main/kotlin/.../Main.kt` : inspection documentaire.
- `education/android` : uniquement si un adaptateur de stockage est ajouté ;
  aucune rupture de l'API actuelle.
- `docs/*` : architecture, API, workflows, schémas, migration.

## 10. Fichiers à créer

- `education/documents/build.gradle.kts`
- `education/documents/src/main/kotlin/bi/mwalimu/education/documents/**`
  - `api/DocumentCore.kt`
  - `DefaultDocumentCore.kt`
  - `model/Document.kt`
  - `model/Processing.kt`
  - `model/Extraction.kt`
  - `storage/DocumentStore.kt`
  - `storage/FilesystemDocumentStore.kt`
  - `ingestion/DocumentImporter.kt`
  - `parser/DocumentParser.kt`
  - `parser/TextDocumentParser.kt`
  - `parser/DocxDocumentParser.kt`
  - `parser/PptxDocumentParser.kt`
  - `parser/BasicPdfParser.kt`
  - `parser/ImageDocumentParser.kt`
  - `parser/ParserRegistry.kt`
  - `ocr/OcrEngine.kt`
  - `ocr/TesseractCliOcrEngine.kt`
  - `jobs/ProcessingJobManager.kt`
  - `extraction/PedagogicalExtractor.kt`
  - `extraction/RuleBasedExtractor.kt`
  - `extraction/AiExtractionAdapter.kt`
  - `provenance/ProvenanceService.kt`
  - `validation/ValidationWorkflow.kt`
  - `search/DocumentSearchService.kt`
  - `util/AtomicFiles.kt`, `util/Hashing.kt`, `util/Clock.kt`
- `education/documents/src/test/kotlin/**`
- `schemas/document.schema.json`
- `schemas/ingestion-job.schema.json`
- `schemas/source-reference.schema.json`
- `schemas/source-references-manifest.schema.json`
- `schemas/extraction-proposal.schema.json`
- `schemas/validation-record.schema.json`
- `schemas/extracted-document.schema.json`
- exemples valides/invalides associés ;
- `docs/ARCHITECTURE_AUDIT.md` (copie de référence si nécessaire),
  `docs/DOCUMENT_MANAGEMENT.md`,
  `docs/DOCUMENT_PROCESSING_PIPELINE.md`,
  `docs/PEDAGOGICAL_EXTRACTION.md`,
  `docs/SOURCE_TRACEABILITY.md`,
  `docs/VALIDATION_WORKFLOW.md`,
  `docs/API_REFERENCE.md`,
  `docs/DATA_SCHEMAS.md`,
  `docs/MIGRATION_GUIDE.md`.

## 11. Plan d'implémentation par phases

### Phase 1 — Audit

- [x] Inventaire des modules, schémas, API, stockage et tests.
- [x] Identification des manques et risques.
- [x] Ce document.

### Phase 2 — Intégration architecturale

- [ ] Ajouter `:education:documents`, sans dépendance Android/réseau/LLM.
- [ ] Définir les interfaces publiques et les frontières document/ressource.
- [ ] Documenter les flux et les décisions.

### Phase 3 — Contrats de données

- [ ] Nouveaux schémas documentaires, provenance, proposition, validation.
- [ ] Extension compatible des schémas pédagogiques avec `source_reference_ids`.
- [ ] Exemples valides/invalides et auto-tests Python.
- [ ] Extension des modèles Kotlin et du chargement strict.

### Phase 4 — Gestion documentaire

- [ ] Import (type, taille, MIME, SHA-256, doublons, staging, original immuable).
- [ ] Métadonnées, droits, versions, archivage.
- [ ] Dépôt fichiers atomique et sauvegarde.
- [ ] Jobs de traitement persistés et reprise.

### Phase 5 — Parsing et OCR

- [ ] TXT, DOCX, PPTX, PDF de base, images.
- [ ] Références de pages/sections quand disponibles.
- [ ] Interface OCR remplaçable + adaptateur Tesseract optionnel.
- [ ] Marquage des pages nécessitant OCR et avertissements.

### Phase 6 — Extraction pédagogique

- [ ] Stratégie rule-based à partir de la structure.
- [ ] Interface optionnelle d'extraction IA.
- [ ] Workspace de propositions : édition, approbation, rejet.
- [ ] Aucune insertion directe dans le curriculum.

### Phase 7 — Provenance et validation

- [ ] Catalogue `source-references`.
- [ ] Liens contenu ↔ document/version/pages.
- [ ] Registre de validation avec historique et revalidation.
- [ ] Refus de publication si provenance en attente/rejetée.

### Phase 8 — Recherche et API

- [ ] Recherche documentaire offline avec filtres.
- [ ] API stable documents, extraction, provenance.
- [ ] CLI d'inspection documentaire.

### Phase 9 — Tests et migration

- [ ] Tests ingestion, parsing, OCR simulé, extraction, provenance, validation.
- [ ] Tests de non-régression du contenu existant.
- [ ] Guide de migration et rapport de vérification.
- [ ] Aucun contenu kirundi inventé, aucune validation pédagogique/linguistique
  simulée.

## 12. Critères d'acceptation

1. Le contenu existant et ses 13 tests restent valides.
2. Le noyau compile et fonctionne sans Internet, sans LLM, sans Android.
3. Un document importé est stocké sans modification, avec SHA-256 et droits.
4. Un document dupliqué, corrompu, trop gros ou de type interdit est refusé.
5. Un parsing produit du texte structuré avec pages/sections si disponibles.
6. Une page sans texte peut être marquée OCR ; l'absence d'OCR est explicite.
7. Une extraction produit une proposition `PENDING`, jamais du contenu publié.
8. Toute proposition et tout contenu dérivé conservent document, version, page
   et méthode.
9. Une référence `PENDING` ou `REJECTED` bloque la publication.
10. Les tests et la CLI restent exécutables hors ligne.

## 13. Limites annoncées dès l'audit

- Le PDF est traité par un extracteur de base sans rendu de page. Les PDF
  scannés seront signalés et traités uniquement si un moteur OCR/rendu optionnel
  est fourni.
- Aucun moteur d'IA n'est inclus ; l'extraction IA reste une interface.
- Aucun contenu kirundi n'est généré. L'extraction copie uniquement le texte de
  la source et signale les zones incertaines.
- La signature de paquet et SQLite restent des travaux distincts ; ils ne sont
  pas simulés comme terminés par cette évolution.

## 14. Mise à jour après implémentation

> Cette section décrit l'état **après** l'extension documentaire. Les sections
> 1 à 13 restent l'audit initial, conservé pour mémoire et pour expliquer les
> décisions. En cas de divergence, l'état vérifié ci-dessous et
> `ARCHITECTURE.md` prévalent.

### 14.1 Modules et dépendances

- `:education:documents` a été ajouté comme module Kotlin/JVM pur.
- `:education:documents` dépend uniquement de `:education:core`.
- `:education:android` expose `createDocumentCore(context)`.
- `:education:cli` expose `documents`, `documents-check` et
  `document-inspect`.
- Aucune dépendance Android, réseau, IA ou orchestrateur n'a été ajoutée à
  `core` ou `documents`.

### 14.2 Fonctionnalités livrées

- [x] Import documentaire avec validation de format et limite de taille.
- [x] Stockage des originaux immuables et versions.
- [x] Détection de doublons SHA-256 avec résultat explicite.
- [x] Métadonnées auteur, éditeur, institution, licence, copyright et droits.
- [x] Archivage et refus de nouvelles versions archivées.
- [x] Sauvegarde du dépôt.
- [x] Parsers TXT, DOCX, PPTX, PDF de base, images avec marquage OCR.
- [x] Travaux de traitement persistés et auditables.
- [x] Interface OCR remplaçable et adaptateur Tesseract optionnel.
- [x] Avertissements explicites quand l'OCR ou le rendu de page manque.
- [x] Extraction rule-based vers propositions éditables.
- [x] Workspace d'édition, approbation et rejet avec historique.
- [x] Modèle de provenance, catalogue de module et service de validation.
- [x] Enregistrements de validation multi-dimensions.
- [x] Verrou de publication pour provenance non vérifiée.
- [x] Recherche documentaire offline avec filtres.
- [x] Recherche de contenu étendue aux modules, exercices, évaluations,
  compétences et ressources.
- [x] CLI d'inspection et de vérification d'intégrité.
- [x] Tests JVM d'ingestion, parsing, OCR simulé, extraction, provenance,
  validation, recherche, persistance et sauvegarde.
- [x] Documentation d'architecture, pipeline, extraction, traçabilité,
  validation, API, schémas et migration.

### 14.3 Non implémenté, non simulé

- [ ] Base SQLite brute `education.db` et migrations.
- [ ] Index BM25 persistant avec budget mémoire.
- [ ] Import de paquets `.mwmodule`.
- [ ] Vérification cryptographique de signature de paquet.
- [ ] Rendu des pages PDF/PPTX pour OCR.
- [ ] Contenu kirundi réel, enregistrements natifs et revues humaines.
- [ ] Promotion automatique d'une proposition vers une leçon publiée.
- [ ] Publication effective de contenu dérivé sans validation humaine.

### 14.4 Garanties conservées

- Les modules et contenus existants ne sont pas réécrits.
- Les identifiants canoniques restent `BI`, `G1`, `KIR`.
- `passing_score` reste un pourcentage ; les points bruts restent dans
  `grading`.
- `REVIEW` reste canonique ; `UNDER_REVIEW` reste un alias conceptuel.
- Le `Reference` bibliographique reste distinct de `SourceReference`.
- Les API existantes restent compatibles ; les ajouts ont des valeurs par
  défaut.
- Une provenance `PENDING` ou `REJECTED` bloque la publication.
- Aucune extraction ne publie directement dans le curriculum.

### 14.5 Vérification attendue

```bash
./gradlew :education:core:test :education:documents:test \
  :education:android:assembleDebug :education:cli:installDist \
  :app:assembleDebug --offline
tools/.venv/bin/python tools/validate_content.py --self-test
tools/.venv/bin/python tools/validate_content.py
```

Les résultats exacts de la dernière exécution sont consignés dans le rapport de
vérification final du dépôt. Aucun test n'est déclaré réussi sans exécution
hors ligne.

### 14.6 Dernière vérification hors ligne

Exécutée sur le dépôt courant :

| Vérification | Résultat |
|---|---|
| `:education:core:test` | 15 tests, 0 échec |
| `:education:documents:test` | 16 tests, 0 échec |
| Build Gradle offline complet | `BUILD SUCCESSFUL` |
| Android debug AAR/APK | assemblés |
| CLI `installDist` | installée |
| `validate_content.py --self-test` | 24/24 cas conformes |
| `validate_content.py` | 19 schémas, 58 PASS, 0 FAIL, `PASS` global |
| CLI `help`, dépôt absent, inspect sans identifiant | codes de sortie attendus |

Détail des commandes :

```text
./gradlew :education:core:test :education:documents:test \
  :education:android:assembleDebug :education:cli:installDist \
  :app:assembleDebug --offline

tools/.venv/bin/python tools/validate_content.py --self-test
tools/.venv/bin/python tools/validate_content.py
```

Ces résultats ne constituent pas une validation pédagogique ou linguistique du
contenu kirundi. Ils prouvent uniquement l'intégrité technique, les schémas, les
règles métier et le fonctionnement hors ligne.

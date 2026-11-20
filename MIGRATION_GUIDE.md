# Guide de migration

Version : Phase 3 → extension documentaire (Phases 4–9).  
Public : mainteneurs du contenu, développeurs Android/JVM, administrateurs de
dépôt documentaire.

## 1. Résumé

La migration est **additive** :

- les modules, schémas, API et fixtures existants restent compatibles ;
- un nouveau module Gradle `:education:documents` est ajouté ;
- les champs de provenance sont optionnels sur les modèles existants ;
- aucun contenu pédagogique existant n'est réécrit ;
- aucune base SQLite n'est créée ou modifiée ;
- aucun contenu kirundi n'est généré.

Les nouvelles fonctionnalités sont disponibles, mais aucun contenu n'est
automatiquement validé ou publié.

## 2. Prérequis

- JDK 17 ;
- Gradle wrapper du dépôt ;
- Python 3 avec `jsonschema` pour le validateur complet ;
- réseau non requis pour compiler et tester.

Le Python système peut ne pas avoir `jsonschema`. Utiliser :

```bash
tools/.venv/bin/python tools/validate_content.py --self-test
tools/.venv/bin/python tools/validate_content.py
```

ou :

```bash
./tools/validate.sh
```

## 3. Nouveau module Gradle

`settings.gradle.kts` inclut :

```kotlin
include(":education:documents")
```

Dépendances :

```text
:education:documents → :education:core
```

`core` et `documents` restent purement JVM. Ils ne dépendent pas d'Android, de
Compose, du réseau, de Qwen, d'Ollama, de llama.cpp, de l'AI Engine ou de
l'orchestrateur.

`education/android` dépend désormais de `documents` pour exposer
`createDocumentCore(context)`.

`education/cli` dépend de `documents` pour les commandes d'inspection.

## 4. Compatibilité des modèles existants

Les champs suivants ont été ajoutés avec des valeurs par défaut :

- `source_reference_ids` sur les objets de contenu ;
- `source_references_manifest` sur `module.json` ;
- `version` et `rights` sur les ressources ;
- types d'identifiants `DocumentId`, `JobId`, `ProposalId`,
  `ValidationRecordId`.

Un ancien JSON sans ces champs reste lisible. Le code Kotlin utilise des listes
vides ou `null`.

Aucun script de transformation massif n'est requis.

## 5. Migration d'un module

### 5.1 Aucun changement obligatoire

Si le module ne cite aucune provenance :

- ne pas ajouter `source_references_manifest` ;
- ne pas ajouter `source_reference_ids` ;
- conserver les statuts existants.

Le validateur accepte l'absence de catalogue tant qu'aucune référence n'est
déclarée.

### 5.2 Si vous introduisez de la provenance

1. Importer les documents sources dans le dépôt documentaire.
2. Créer les `SourceReference` (`REF-...`) avec document, version, pages,
   extrait, relation et liens de contenu.
3. Valider chaque référence avec un réviseur réel.
4. Créer `source-references.json` pour le module.
5. Ajouter `source_references_manifest` dans `module.json`.
6. Ajouter les `source_reference_ids` aux objets concernés.
7. Relancer la validation métier et Python.
8. Ne publier que si toutes les références sont `VERIFIED`.

Ne jamais fabriquer une validation `VERIFIED` pour faire passer un build.

## 6. Migration du dépôt documentaire

Il n'existe pas de dépôt antérieur dans la Phase 3. Pour un nouveau dépôt :

```bash
./gradlew :education:cli:installDist
education-cli/build/install/education-cli/bin/education-cli documents \
  --documents-dir documents
```

Le premier import crée la structure. Pour une sauvegarde :

```kotlin
core.backup(Paths.get("backup-documents"))
```

La destination doit être nouvelle. Aucune fusion n'est effectuée.

Restauration :

```kotlin
val restored = DocumentCore.restore(
    Paths.get("backup-documents"),
    Paths.get("documents-restaures"),
)
```

## 7. API

### 7.1 Core

`SearchHit` reçoit deux champs avec valeurs par défaut :

- `type` (`SearchContentType`, défaut `LESSON`) ;
- `contentId` (`String?`, défaut `null`).

`SearchFilters` reçoit :

- `types` (ensemble vide par défaut) ;
- `language` (`null` par défaut).

Les appels existants compilent sans modification.

### 7.2 Nouveau

`DocumentCore` est la façade recommandée. Voir `API_REFERENCE.md`.

Android :

```kotlin
val core = createDocumentCore(context)
```

CLI :

```bash
education-cli documents
education-cli documents-check
education-cli document-inspect --document-id DOC-...
```

## 8. Schémas

Les nouveaux schémas sont Draft 2020-12 :

- `document.schema.json` ;
- `extracted-document.schema.json` ;
- `ingestion-job.schema.json` ;
- `extraction-proposal.schema.json` ;
- `source-reference.schema.json` ;
- `source-references-manifest.schema.json` ;
- `validation-record.schema.json`.

Les schémas existants restent en place. Les nouvelles règles sont décrites dans
`DATA_SCHEMAS.md`.

## 9. Comportements à connaître

- Un import avec `processing_allowed=false` est refusé.
- Un doublon SHA-256 retourne `Duplicate`, pas une exception.
- Un document archivé est masqué de la recherche par défaut et refuse les
  nouvelles versions.
- Une proposition `APPROVED` n'est pas un contenu publié.
- Une provenance `PENDING` bloque la publication du contenu publié qui la cite.
- Un OCR absent produit `PARTIALLY_COMPLETED` et un avertissement.
- L'extraction rule-based ne fournit pas de confiance artificielle.
- `passing_score` reste un pourcentage ; `grading.max_score` reste en points.

## 10. Migration des tests

Avant :

- tests JVM du noyau et du contenu pilote ;
- validation Python ;
- build Android/CLI.

Après :

- tests noyau étendus à la recherche par type et au verrou de publication ;
- tests documentaires d'ingestion, doublons, versions, archivage, droits ;
- tests de parsing TXT/DOCX/PPTX/PDF ;
- test OCR simulé et OCR absent ;
- tests extraction, édition, approbation, rejet ;
- tests provenance et validation ;
- tests recherche/filtres ;
- test de persistance, réouverture et sauvegarde.

Commande de vérification :

```bash
./gradlew :education:core:test :education:documents:test \
  :education:android:assembleDebug :education:cli:installDist \
  :app:assembleDebug --offline
tools/.venv/bin/python tools/validate_content.py --self-test
tools/.venv/bin/python tools/validate_content.py
```

## 11. Retour arrière

Les fichiers de contenu existants n'étant pas modifiés, le retour arrière
consiste à :

1. restaurer la version précédente du code ;
2. retirer `:education:documents` des dépendances Android/CLI ;
3. conserver ou déplacer le dépôt documentaire séparément ;
4. relancer les tests Phase 3.

Le dépôt documentaire est indépendant du contenu pédagogique. Le supprimer ne
doit jamais supprimer les leçons existantes.

## 12. Points de vigilance

- Ne pas utiliser `source_reference_ids` pour un simple lien bibliographique ;
  utiliser le modèle `Reference` existant.
- Ne pas publier une proposition avec une provenance non vérifiée.
- Ne pas considérer une extraction comme une validation pédagogique.
- Ne pas ajouter d'OCR ou d'IA comme dépendance obligatoire du noyau.
- Ne pas annoncer SQLite, BM25, `.mwmodule` ou la signature comme livrés.
- Ne pas importer un document sans droits de traitement.
- Ne pas modifier un original après import.

## 13. Limites assumées

- Aucun contenu source réel n'est migré.
- Aucune validation humaine réelle n'est fournie.
- Aucune publication de contenu dérivé n'est effectuée sans réviseurs.
- Aucun rendu de page PDF/PPTX n'est inclus.
- Aucune migration SQLite n'est nécessaire puisque la base n'existe pas encore.

# Gestion documentaire

Statut : implémentée dans `:education:documents`, testée hors ligne.  
Périmètre : import, stockage immuable, métadonnées, droits, versions, doublons,
archivage, sauvegarde et inspection.

## 1. Distinction fondamentale

MWALIMU conserve deux familles d'objets séparées :

- **document source** : preuve ou référence externe (programme officiel, manuel,
  guide, référentiel). Il n'est jamais publié comme leçon ;
- **contenu pédagogique** : module, leçon, exercice, évaluation, compétence,
  ressource. Il possède son propre cycle de validation et peut être publié.

Un texte extrait et une proposition d'extraction sont des objets intermédiaires,
eux aussi distincts du curriculum.

## 2. Identifiants

| Objet | Préfixe | Exemple | Immuable |
|---|---|---|---|
| Document | `DOC-` | `DOC-2F7A...` | Oui |
| Version | SemVer | `1.0.0`, `1.1.0` | Oui |
| Travail | `JOB-` | `JOB-...` | Oui |
| Proposition | `PROP-` | `PROP-...` | Oui |
| Provenance | `REF-` | `REF-...-001` | Oui |
| Enregistrement de validation | `VALR-` | `VALR-...` | Oui |

Un identifiant de document ne change jamais. Un nouvel import du même document
logique crée une nouvelle version sous le même `DOC-...`.

## 3. Formats et validation d'import

Formats acceptés :

- PDF ;
- DOCX ;
- PPTX ;
- TXT UTF-8 ;
- JPG ;
- PNG.

Contrôles effectués :

1. extension connue ;
2. taille non vide et ≤ 100 Mo par fichier ;
3. signature ou structure réelle (magic bytes, ZIP OOXML, UTF-8 valide) ;
4. cohérence extension / contenu ;
5. titre entre 2 et 300 caractères ;
6. langue obligatoire ;
7. pays, classe et matière conformes aux règles d'identifiants ;
8. droits de traitement accordés.

Un DOCX doit contenir `word/document.xml`. Un PPTX doit contenir
`ppt/presentation.xml`. Un PDF doit commencer par `%PDF-`. Une image doit
posséder la signature correspondante. Un fichier renommé est refusé.

Codes d'erreur stables : `EMPTY_FILE`, `FILE_TOO_LARGE`, `UNSUPPORTED_FORMAT`,
`FORMAT_MISMATCH`, `FORMAT_CHANGED`, `TITLE_INVALID`, `LANGUAGE_INVALID`,
`COUNTRY_INVALID`, `GRADE_INVALID`, `SUBJECT_INVALID`,
`RIGHTS_PROCESSING_DENIED`, `DOCUMENT_ID_EXISTS`, `DOCUMENT_NOT_FOUND`,
`DOCUMENT_ARCHIVED`, `VERSION_EXISTS`.

## 4. Doublons

Le doublon est détecté par **SHA-256 du fichier complet**, sur toutes les
versions de tous les documents du dépôt.

- même contenu : `DocumentImportResult.Duplicate` ;
- ce n'est pas une exception ;
- l'identifiant du document et la version existants sont retournés ;
- aucun nouvel original n'est écrit.

Le SHA-256 est recalculé par `documents-check` pour vérifier l'intégrité.

## 5. Métadonnées

`DocumentRecord` contient :

- `document_id`, `title`, `document_type`, `format`, `language` ;
- `country`, `education_level`, `grade`, `subject` ;
- `author`, `publisher`, `source_institution` ;
- `rights` (`ContentRights`) ;
- `current_version`, `versions` ;
- `status` (`ACTIVE`, `ARCHIVED`) ;
- `validation_status` (`PENDING`, `VERIFIED`, `REJECTED`) ;

Le statut documentaire est mis à jour par `DocumentCore.review` lorsque la
version examinée est la version courante. Les enregistrements de validation
restent la source de vérité détaillée par dimension.
- `imported_at`, `imported_by`, `origin`, `archived_at`, `notes` ;
- `created_at`, `updated_at`.

Types de document : `CURRICULUM`, `TEXTBOOK`, `TEACHER_GUIDE`,
`PEDAGOGICAL_REFERENCE`, `PROGRAM`, `TRAINING_MANUAL`, `ASSESSMENT_GUIDE`,
`OTHER`.

## 6. Droits

`ContentRights` conserve :

- nom et URL de licence ;
- statut de copyright ;
- autorisation de traitement ;
- autorisation de redistribution ;
- obligation d'attribution ;
- restrictions d'usage.

Règles appliquées :

- `processing_allowed = false` bloque l'import ;
- `processing_allowed = false` bloque aussi la validation d'une provenance ;
- un document archivé ne peut pas recevoir de nouvelle version ;
- un document archivé ne peut pas être validé comme source active ;
- la redistribution est suivie séparément et ne doit pas être déduite du simple
  droit de traitement ;
- aucune permission n'est accordée par défaut.

## 7. Versions et archivage

- Premier import : version `1.0.0`.
- Nouvelle version : le client fournit un SemVer supérieur ou distinct.
- Le format doit rester identique à la version initiale.
- Le contenu identique est refusé comme doublon.
- L'original de chaque version est conservé séparément.
- `current_version` pointe la dernière version importée.
- L'archive conserve les originaux, métadonnées, textes extraits, propositions,
  travaux et références.
- Un document archivé est masqué de la recherche par défaut, mais lisible en
  mode audit.

## 8. Écriture atomique et sauvegarde

Import initial :

```text
.staging/<JOB-ID>/
  original.<ext>
  document.json
        ↓ renommage atomique
documents/<DOC-ID>/
  document.json
  versions/1.0.0/original.<ext>
```

Nouvelle version :

```text
.staging/<JOB-ID>/... → documents/<DOC-ID>/versions/<semver>/
```

En cas d'échec, le staging et les répertoires partiels sont supprimés. Aucun
document partiel n'est publié.

`DocumentCore.backup(destination)` copie le dépôt complet. La destination doit
être nouvelle ; aucune fusion silencieuse n'est effectuée.

`DocumentCore.restore(backup, destination)` restaure une sauvegarde dans un
répertoire nouveau. Aucune fusion avec un dépôt existant n'est autorisée. Une
restauration conserve documents, originaux, textes extraits, propositions,
provenances, validations et travaux.

## 9. API et CLI

API principale :

- `DocumentCore.import(...)`
- `DocumentCore.importVersion(...)`
- `DocumentCore.archive(...)`
- `DocumentCore.documents(includeArchived)`
- `DocumentCore.document(...)`
- `DocumentCore.original(...)`
- `DocumentCore.backup(...)`
- `DocumentCore.restore(...)`

CLI :

```bash
./gradlew :education:cli:installDist
education-cli/build/install/education-cli/bin/education-cli documents
education-cli/build/install/education-cli/bin/education-cli documents-check
education-cli/build/install/education-cli/bin/education-cli document-inspect \
  --documents-dir documents --document-id DOC-...
```

`documents-check` est en lecture seule. Il vérifie notamment :

- versions et originaux présents ;
- SHA-256 recalculés ;
- doublons de contenu ;
- plages de pages ;
- champs obligatoires des provenances vérifiées/rejetées ;
- propositions revues avec réviseur et date ;
- travaux terminés avec date de fin ;
- propositions référencées par les travaux.

## 10. Limites explicites

- Aucun import de paquet `.mwmodule` n'est inclus dans cette extension.
- Aucune base SQLite documentaire n'est utilisée ; le stockage est un
  arborescence JSON + fichiers.
- Aucun antivirus ou sandbox de fichiers n'est prétendu.
- Les PDF chiffrés ou exotiques ne sont pas garantis.
- Aucun contenu source réel n'est fourni dans le dépôt.
- Aucun document importé ne devient automatiquement une ressource pédagogique.

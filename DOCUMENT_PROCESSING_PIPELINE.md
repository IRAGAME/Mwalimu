# Pipeline de traitement documentaire

Statut : pipeline synchrone, offline et testé dans `:education:documents`.  
Aucun service réseau, aucun démon, aucune dépendance IA obligatoire.

## 1. Vue d'ensemble

```text
Document original immuable
        │
        ▼
Validation documentaire (droits, statut, version)
        │
        ▼
Parser remplaçable
        │
        ▼
Texte structuré + avertissements + pages nécessitant OCR
        │
        ├── OCR absent / indisponible → avertissement explicite
        └── OCR disponible → texte OCR ajouté
        │
        ▼
Extraction pédagogique (optionnelle)
        │
        ▼
Proposition éditable PENDING
```

Le texte extrait est persisté avant l'extraction pédagogique. Une erreur
d'extraction ne détruit pas le texte déjà obtenu.

## 2. Types de travail

`ProcessingType` :

| Type | Parsing | OCR | Extraction | Usage |
|---|---|---|---|---|
| `PARSE` | Oui | Non | Non | Obtenir le texte structuré |
| `OCR` | Oui | Oui | Non | Compléter les pages sans texte |
| `PEDAGOGICAL_EXTRACTION` | Réutilise l'existant | Non | Oui | Produire une proposition depuis un texte extrait |
| `FULL` | Oui | Oui | Oui | Pipeline complet |

Un travail `OCR` ou `PEDAGOGICAL_EXTRACTION` exige une version source valide.
`PEDAGOGICAL_EXTRACTION` échoue explicitement si aucun texte extrait n'existe.

## 3. Statuts et étapes

`JobStatus` : `QUEUED`, `RUNNING`, `PARTIALLY_COMPLETED`, `COMPLETED`,
`FAILED`, `CANCELLED`.

`JobStepName` : `VALIDATE`, `PARSE`, `OCR`, `EXTRACT`, `INDEX`.

`INDEX` est réservé à un futur index persistant ; il n'est pas exécuté
actuellement. La recherche documentaire fonctionne directement sur le dépôt.

Chaque travail contient :

- `job_id`, `document_id`, `document_version`, `processing_type` ;
- `status`, `created_at`, `started_at`, `completed_at` ;
- `steps` avec horodatage, statut et message ;
- `errors`, `warnings` ;
- `result_summary` (pages, blocs, pages OCR, proposition, parser) ;
- `retry_count`, `max_retries`, `resumable`, `last_error`.

Le travail est persisté avant exécution et après exécution. Il reste auditable
même en cas d'échec.

`resumable` vaut `false` : il n'existe ni file durable ni reprise automatique.
Aucun retry silencieux n'est effectué.

## 4. Parsers

### 4.1 TXT

- décodage UTF-8 strict à l'import ;
- chaque formulaire (`\f`) crée une nouvelle page ;
- aucun numéro de page n'est inventé ;
- blocs par paragraphe/heading/chapitre.

### 4.2 DOCX

- lecture ZIP + XML du corps Word ;
- paragraphes, styles de titre simples, tableaux simples ;
- pas de pagination Word fiable : `page_count = null` et pages absentes ;
- pas de rendu des images intégrées.

### 4.3 PPTX

- lecture des diapositives `ppt/slides/slideN.xml` dans l'ordre ;
- page = numéro de diapositive ;
- texte des formes, titres et listes ;
- pas de rendu des images ou animations.

### 4.4 PDF

`BasicPdfParser` est volontairement conservateur :

- PDF non chiffré ;
- objets simples et flux de contenu usuels ;
- opérateurs de texte de base ;
- filtres limités ;
- pas de rendu de page, pas de police complexe, pas d'OCR intégré.

Un PDF sans texte est marqué `needs_ocr_pages`. Un PDF scanné ne peut pas être
OCRisé sans adaptateur de rendu de pages, qui n'est pas fourni.

### 4.5 Images JPG/PNG

- aucun décodage de pixels dans le noyau ;
- un bloc image et `needs_ocr_pages = [1]` sont produits ;
- l'OCR ne s'exécute que si un `OcrEngine` est fourni et disponible.

## 5. Modèle de texte extrait

`ExtractedDocument` contient :

- document et version ;
- format ;
- parser (`name`, `version`) ;
- date d'extraction ;
- `page_count` nullable ;
- texte concaténé ;
- blocs ordonnés ;
- avertissements ;
- pages nécessitant OCR ;
- moteurs OCR utilisés.

`ExtractedBlock` :

- `block_id`, `kind`, `level`, `text` ;
- `page` uniquement si connue ;
- `table_rows`, `image_ref` ;
- `source_order` ;
- `confidence` uniquement si fournie par un moteur.

Types de blocs : `TITLE`, `CHAPTER`, `SECTION`, `HEADING`, `PARAGRAPH`,
`TABLE`, `FIGURE`, `IMAGE`, `LIST_ITEM`, `PAGE_BREAK`.

## 6. OCR remplaçable

Interface :

```kotlin
interface OcrEngine {
    val name: String
    val version: String
    fun isAvailable(): Boolean
    fun recognize(image: ByteArray, mimeType: String): OcrOutcome
}
```

Résultats : `Success`, `Unavailable`, `Failed`.

`TesseractCliOcrEngine` :

- adaptateur optionnel en ligne de commande ;
- exige la variable `MWALIMU_OCR_LANG` ;
- ne sélectionne jamais une langue par défaut ;
- si l'exécutable ou la langue manque, retourne `Unavailable` ;
- aucune dépendance Gradle à Tesseract n'est imposée.

Comportement en l'absence d'OCR :

- l'image conserve `needs_ocr_pages = [1]` ;
- le travail `FULL` ou `OCR` devient `PARTIALLY_COMPLETED` ;
- un avertissement `OCR_NOT_CONFIGURED` ou `OCR_UNAVAILABLE` est conservé ;
- une extraction pédagogique peut continuer mais produit un avertissement
  `NO_STRUCTURED_TEXT` si aucun texte n'est disponible.

Aucun texte n'est inventé pour remplacer une page non OCRisée.

## 7. Application de l'OCR

Pour une image :

1. le moteur est appelé sur les octets originaux ;
2. le texte reconnu devient des blocs avec page `1` ;
3. la confiance du moteur est copiée, jamais fabriquée ;
4. `needs_ocr_pages` perd la page reconnue ;
5. un avertissement `OCR_APPLIED` est ajouté ;
6. le texte extrait est sauvegardé.

Pour un PDF/PPTX :

- `OCR_RENDERING_UNAVAILABLE` est ajouté ;
- la page reste dans `needs_ocr_pages` ;
- aucun faux texte n'est produit.

## 8. Extraction après parsing

Le pipeline `FULL` appelle l'extracteur configuré, par défaut
`RuleBasedExtractor`. La proposition est créée dans le workspace, jamais dans
le curriculum. Voir `PEDAGOGICAL_EXTRACTION.md`.

Une erreur d'extraction produit un travail `FAILED` avec `last_error`; le texte
extrait et les étapes réussies restent accessibles.

## 9. Recherche et index

`DocumentSearch` parcourt à la demande :

- métadonnées ;
- texte extrait de la version courante ;
- propositions ;
- références de provenance.

Aucun index BM25 persistant n'est utilisé. `INDEX` n'est donc pas une étape
exécutée, et aucune promesse de performance d'index n'est faite.

## 10. Codes d'avertissement fréquents

| Code | Signification |
|---|---|
| `OCR_NOT_CONFIGURED` | Aucun moteur OCR fourni |
| `OCR_UNAVAILABLE` | Moteur configuré mais indisponible |
| `OCR_FAILED` | Le moteur a échoué |
| `OCR_EMPTY` | Aucun texte utile reconnu |
| `OCR_APPLIED` | Texte OCR ajouté et confiance conservée |
| `OCR_RENDERING_UNAVAILABLE` | PDF/PPTX scanné sans rendu de page |
| `PDF_ENCRYPTED` | PDF chiffré non pris en charge |
| `PDF_NO_TEXT` | Aucun texte extrait, OCR requis |
| `PDF_UNSUPPORTED_FILTER` | Filtre de flux non pris en charge |
| `NO_STRUCTURED_TEXT` | Extraction sans texte utile |
| `NO_SOURCE_REFERENCES` | Proposition sans provenance exploitable |

## 11. Limites de production

- Pas de file de travaux durable, pas de worker Android.
- Pas de reprise après arrêt brutal.
- Pas de rendu PDF/PPTX pour OCR.
- Pas de support complet de tous les PDF, polices ou encodages.
- Pas de déduplication de blocs au-delà des règles d'extraction.
- Pas de contenu kirundi réel ni de validation linguistique simulée.
- Un travail réussi ne vaut pas validation pédagogique.

# API publique — MWALIMU EDUCATION CORE

Version : Phase 3  
Module : `:education:core`  
Paquet : `bi.mwalimu.education.core.api`

Cette API est la seule surface que l'UI Android, la CLI et un éventuel moteur IA
peuvent utiliser. Elle ne dépend ni d'Android, ni du réseau, ni d'un moteur IA.

## 1. Contrat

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

Construction :

```kotlin
// JVM, CLI ou test
val core = DefaultEducationCore(
    source = FilesystemContentSource(Path.of("app/src/main/assets/education")),
    progressStore = InMemoryProgressStore(),
)

// Android
val core = createEducationCore(context, progressStore)
```

`createEducationCore()` utilise `AndroidAssetContentSource`, qui lit uniquement
`assets/education/`.

## 2. Résultats explicites

Une leçon n'est jamais retournée partiellement :

| Résultat | Signification |
|---|---|
| `LessonResult.Available` | Leçon chargée, validée et ressources référencées décrites |
| `LessonResult.Planned` | Leçon planifiée, sans fichier ni contenu |
| `LessonResult.Missing` | Aucune référence de leçon trouvée |
| `LessonResult.Invalid` | Leçon ou module invalide ; erreurs structurées retournées |
| `LessonResult.NotAvailable` | Leçon déclarée `MISSING`, sans contenu de substitution |

Ressources :

| Résultat | Signification |
|---|---|
| `ResourceResult.Available` | Fichier présent, taille et SHA-256 vérifiés |
| `ResourceResult.Missing` | Ressource déclarée `MISSING`, aucun substitut |
| `ResourceResult.Invalid` | Métadonnées ou fichier incohérent |

Un module ou un document mal formé lève `ContentLoadException`. Ses
`ValidationIssue` contiennent un code stable, un message, un chemin relatif et
une sévérité. Le chargement échoue explicitement ; il n'y a pas de valeur par
défaut inventée.

## 3. Garanties de chargement

- JSON strict : champs inconnus refusés, pas de coercition, pas de valeur
  linguistique inventée.
- Identifiants canoniques validés à la construction des value objects.
- Chemins relatifs uniquement, refus des chemins absolus, des antislashs et des
  segments `..`.
- Lecture d'une ressource `AVAILABLE` avec contrôle de taille et SHA-256.
- Une ressource `MISSING` ne possède ni fichier, ni hash, ni substitut.
- Une fixture `TECHNICAL_FIXTURE` ne peut jamais être `PUBLISHED` ni entrer dans
  une évaluation.
- Une leçon `DRAFT` ne peut pas contenir de bloc `LETTER`, `SYLLABLE`, `WORD` ou
  `SENTENCE` renseigné.
- `PUBLISHED` exige `PASS` sur les axes technique, pédagogique et linguistique,
  dans `metadata.json` et dans `validation-report.json`.
- `REVIEW` et `VALIDATED` exigent au minimum un axe technique `PASS`.
- Les compteurs déclarés doivent correspondre aux documents réellement chargés.

## 4. Recherche

La recherche de Phase 3 est une recherche simple hors ligne sur les métadonnées
de module et de leçon. Elle respecte les filtres pays, niveau, discipline,
module et statut.

L'index inversé en mémoire et BM25 (`k1 = 1.5`, `b = 0.75`) décrits dans
`docs/ARCHITECTURE.md` restent à implémenter en Phase 4. Aucune base vectorielle,
aucun FTS et aucun service réseau ne sont utilisés.

## 5. Progression

`ProgressStore` est une interface. `InMemoryProgressStore` sert aux tests et à
la démonstration. La persistance SQLite dans `education.db` sera fournie par
`:education:android` en Phase 4.

`saveProgress()` est réservé à l'hôte de confiance. Un moteur IA ne doit jamais
recevoir cette capacité ni pouvoir modifier un statut, un contenu ou un axe de
validation.

## 6. CLI hors ligne

```bash
./gradlew :education:cli:installDist
education/cli/build/install/education-cli/bin/education-cli validate \
  --content-dir app/src/main/assets/education
```

Commandes :

- `validate` : contrôles métier inter-fichiers, intégrité des ressources,
  statuts, compteurs et références ;
- `inspect` : catalogue, disponibilité des leçons et axes de validation ;
- `--verbose` : affiche aussi les contrôles `PASS`.

La validation JSON Schema normative reste assurée par
`tools/validate_content.py` / `tools/validate.sh`. La CLI Kotlin ne remplace pas
le validateur Python ; elle vérifie les règles métier qui dépassent le schéma.

## 7. Limites de la Phase 3

- Le noyau Kotlin applique un décodage strict et les règles métier, mais ne
  réimplémente pas intégralement JSON Schema 2020-12. La conformité normative
  complète est vérifiée hors ligne par `tools/validate.sh` avant embarquement.
- Pas encore d'index BM25 ni de cache SQLite.
- Pas encore d'import `.mwmodule`, de staging, de sauvegarde ou de vérification
  de signature.
- Pas de contenu kirundi validé : les leçons 001 à 004 restent `DRAFT`, les
  leçons 005 à 010 restent `PLANNED`.
- Les axes pédagogique et linguistique restent `PENDING` tant qu'aucun
  réviseur humain n'a validé le contenu.


## Extension documentaire

Voir `../API_REFERENCE.md` pour `DocumentCore`, les propositions, la provenance, la validation et la recherche documentaire.

# Rapport de Phase 2 — Modèle de données et schémas

Date : 3 novembre 2026  
Module pilote : `BI-G1-KIR-001` — Kirundi, 1re année fondamentale, Burundi

## 1. Livrables

### Schémas JSON normatifs

12 schémas Draft 2020-12 dans `schemas/` :

- `common.schema.json` — identifiants, statuts, dates, langues, blocs, actions de tableau ;
- `library.schema.json` — index racine ;
- `module.schema.json` — manifeste de module ;
- `metadata.schema.json` — objectifs, compétences, sources, versions ;
- `lesson.schema.json` — leçon, activités, exercices, évaluation formative ;
- `resource.schema.json` — ressource et intégrité ;
- `resources-manifest.schema.json` — catalogue de ressources ;
- `exercise.schema.json` — exercices et règles de réponse ;
- `assessment.schema.json` — évaluations de module ;
- `assessments-manifest.schema.json` — catalogue d'évaluations ;
- `validation-report.schema.json` — rapport à trois axes ;
- `package-manifest.schema.json` — paquet `.mwmodule`.

### Exemples

- `schemas/examples/valid/` : ressource manquante, exercice oral.
- `schemas/examples/invalid/` : QCM sans clé, fixture technique publiée, paquet avec `../evil.sh`.

### Contenu pilote

Arborescence : `app/src/main/assets/education/`

- `library.json` ;
- `modules/BI/G1/KIR/BI-G1-KIR-001/module.json` ;
- `metadata.json` ;
- `lessons/KIR-G1-001.json` à `KIR-G1-004.json` ;
- `resources/resources.json` ;
- `resources/audio/consigne-demo-fr.wav` ;
- `resources/images/placeholder-demo.png` ;
- `assessments/assessments.json` ;
- `validation/validation-report.json`.

### Outillage

- `tools/validate_content.py` — validation hors ligne ;
- `tools/validate.sh` — lanceur ;
- `tools/requirements.txt` — dépendance `jsonschema`.

### Documentation

- `docs/ARCHITECTURE.md` — architecture validée ;
- `docs/DATA_MODEL.md` — entités, IDs, statuts, relations ;
- `docs/JSON_SCHEMAS.md` — conventions, commandes, exemples ;
- `docs/adr/0001` à `0004` — décisions structurantes.

## 2. État du module pilote

| Élément | État |
|---|---|
| Leçons 001–004 | `DRAFT`, fichiers présents |
| Leçons 005–010 | `PLANNED`, `DRAFT`, aucun fichier |
| Contenu linguistique kirundi | Absent, volontairement |
| Ressources | 10 : 8 `MISSING`, 2 démos techniques |
| Exercices | 9, dont 1 fixture technique |
| Évaluation sommative | `PLANNED`, sans exercice |
| Validation technique | `PASS` (57 contrôles, 0 échec, 0 avertissement) |
| Validation pédagogique | `PENDING` |
| Validation linguistique | `PENDING` |

Les deux fichiers disponibles sont explicitement non kirundi :

- `consigne-demo-fr.wav` : audio français `TTS_DEMO`, 3,571 s, 22 050 Hz, mono ;
- `placeholder-demo.png` : image 800 × 450 étiquetée « démonstration ».

## 3. Résultats de validation

```text
Auto-test : 13/13 cas conformes
Validation du contenu : PASS (57 PASS, 0 FAIL, 0 WARN)
Build Android : :app:assembleDebug --offline → EXIT=0
APK : app/build/outputs/apk/debug/app-debug.apk (12 Mo)
```

Les assets `education/` sont bien inclus dans l'APK.

## 4. Règles effectivement vérifiées

1. Conformité aux schémas 2020-12.
2. Unicité des IDs et cohérence des références.
3. Couverture exacte des leçons par les séquences.
4. Présence des fichiers disponibles, absence de fichiers pour les leçons planifiées.
5. Taille et SHA-256 des ressources disponibles.
6. Absence de fichier pour les ressources `MISSING`.
7. Cohérence des compteurs déclarés.
8. Interdiction de publier sans les trois axes `PASS`.
9. Interdiction des fixtures techniques dans les évaluations.
10. Absence de blocs linguistiques renseignés dans les leçons `DRAFT`.
11. Refus des chemins absolus, des `..` et des antislashs.
12. Cohérence entre `metadata.json` et le rapport de validation.

## 5. Limites

- Aucune revue pédagogique ou linguistique n'a été effectuée.
- Le validateur ne peut pas prouver qu'un texte est du kirundi authentique : il protège les squelettes par des règles structurelles.
- La signature des paquets est prévue mais pas encore vérifiée.
- Les formats audio/image sont contrôlés par type MIME et empreinte, pas par analyse binaire complète.
- Le noyau Kotlin, l'index BM25 et l'UI ne sont pas encore implémentés.

## 6. Prochaine étape

Phase 3 : créer le squelette Gradle `:education:core` (Kotlin/JVM pur), `:education:android` et `:education:cli`, avec modèles sérialisables, interfaces d'accès et premiers tests de validation, sans dépendance à Android ni à un moteur IA.

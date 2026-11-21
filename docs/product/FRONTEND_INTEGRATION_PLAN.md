# Intégration du frontend MWALIMU

Statut : premier lot implémenté — 21 novembre 2026
Source design : `https://github.com/Djesselandry/Mwalimu`  
Source application : `/home/iragame/MWALIMU`

## 1. Objectif

Faire du prototype frontend la référence visuelle de l’application, puis
l’intégrer progressivement dans le projet local :

- le **design, la navigation et les écrans** viennent du frontend ;
- la **logique métier existante** reste dans le projet local ;
- toutes les fonctionnalités locales déjà présentes doivent rester accessibles ;
- les fonctionnalités du frontend qui n’existent pas encore localement sont
  ajoutées progressivement, sans remplacer la logique locale par des données
  statiques ;
- le produit final est publié dans le dépôt `Mwalimu`, sans les modèles lourds.

## 2. Constat technique

Le dépôt frontend n’est pas un frontend web. C’est une application Android de
démonstration écrite en **Views** (`AppCompatActivity`, `LinearLayout`,
`TextView`, `EditText`), avec une seule `MainActivity` et un état global.

Le projet local est une application **Compose** multi-modules :

- `:app` : interface et composition ;
- `:education:*` : catalogue, leçons, provenance ;
- `:orchestrator:*` : sessions du tuteur ;
- `:ai:*` : moteur local optionnel ;
- `:voice:*` : dictée et synthèse vocales hors ligne.

Il n’est donc pas possible de fusionner les deux dépôts tels quels. Le frontend
doit être **porté en Compose** dans `:app`, écran par écran, puis branché sur les
contrôleurs existants.

Le prototype frontend contient aussi :

- des cours, quiz, statistiques et réponses de chat codés en dur ;
- un microphone qui affiche « prochainement » ;
- trois noms de voix qui utilisent en réalité le même moteur TTS Android ;
- un dossier `.idea` et un fichier `hs_err_pid25356.log` à ne pas reprendre.

Ces éléments sont des **références de design**, pas des fonctionnalités à
copier telles quelles.

## 3. Principe d’intégration

```text
Design frontend
      ↓ adaptation Compose
:app — écrans, navigation, thème
      ↓ appels réels
Education Core / Orchestrator / Voice / SQLite
```

Règles :

1. Le projet local reste la source de vérité pour le contenu, la progression,
   le tuteur et la voix.
2. Aucun écran local existant n’est supprimé avant que son équivalent frontend
   ne soit branché et testé.
3. Les données fictives du frontend ne sont jamais publiées.
4. Les fonctionnalités manquantes sont d’abord ajoutées dans la couche locale,
   puis exposées dans l’interface.
5. Le style est adapté à un vrai téléphone : le prototype est dessiné dans un
   cadre de 360 × 750 px avec des textes de 6 à 14 px. On conserve la
   hiérarchie, les couleurs, les cartes et les espacements, mais avec des
   tailles lisibles et accessibles.

## 4. Correspondance des écrans

| Écran frontend | Contenu à conserver | Source locale à brancher | État |
|---|---|---|---|
| Bienvenue (3 slides) | Présentation, progression, « Passer » | Aucune | À créer |
| Profil | Nom, niveau, confidentialité | `SettingsRepository` | À créer |
| Enseignant | Choix du professeur et de la voix | Préférences + `VoiceController` | À adapter |
| Objectif | 10/20/30/45/60 min, récapitulatif | `SettingsRepository` | À créer |
| Accueil professeur | Salutation, enseignant, message, répéter/lire/micro/texte, statistiques | `LessonScreen`, `TutorScreen`, `VoiceController`, `ProgressRepository` | À créer |
| Chat | Conversation, copier, lire, appréciation, suggestions, dictée | `TutorScreen`, `TutorSessionController`, `VoiceController` | À adapter |
| Programme | Recherche, filtres, reprise, cartes de cours, objectif | `LibraryScreen`, `EducationCoreContentSource`, `ProgressRepository` | À adapter |
| Évaluation | Quiz en cours, recherche, filtres, favoris, scores | `QuizScreen`, `ProgressRepository` | À adapter |
| Paramètres | Profil, apprentissage, professeur, préférences | `SettingsRepository` | À créer |
| Progrès | Série, moyenne, activité, maîtrise, badges | `ProgressScreen` | À adapter |

## 5. Fonctionnalités à ne pas perdre

### Déjà présentes localement

- contenu chargé depuis Education Core ;
- provenance et avertissements de validation ;
- leçons humanisées et questions de compréhension ;
- tuteur local avec réponses immédiates ;
- dictée vocale et synthèse hors ligne ;
- quiz, remédiation et progression SQLite ;
- recherche et filtres de la bibliothèque ;
- réglages du profil et objectif quotidien ;
- badge « 100 % hors ligne ».

### Présentes uniquement dans le frontend

- parcours d’accueil en trois étapes ;
- création du profil de l’élève ;
- écran de choix du professeur ;
- écran de récapitulatif avant le premier cours ;
- tableau de bord d’accueil avec le professeur ;
- actions « Répéter », « Démarrer », « Micro », « Texte » ;
- cartes de statistiques sur l’accueil ;
- recherche et filtres du programme ;
- favoris et recherche dans les évaluations ;
- boutons copier / lire / apprécier dans le chat ;
- écran de paramètres complet.

Ces fonctionnalités seront intégrées progressivement. Celles qui dépendent d’un
moteur absent (par exemple trois voix réellement différentes) ne doivent pas
être simulées silencieusement : elles seront soit branchées sur un vrai moteur,
soit affichées comme une option unique, soit reportées.

## 6. Adaptation du style

Le frontend utilise la palette suivante :

| Rôle | Couleur |
|---|---|
| Primaire | `#2563EB` |
| Secondaire | `#10B981` |
| Accent | `#F59E0B` |
| Fond | `#F8FAFC` |
| Surface | `#FFFFFF` |
| Texte | `#0F172A` |
| Texte secondaire | `#64748B` |
| Bordure | `#E2E8F0` |

Adaptation prévue dans `ui/theme` :

- remplacer progressivement la palette forêt/crème par cette palette
  bleu/ardoise, en conservant les couleurs de matière pour distinguer les
  leçons ;
- garder les tailles de texte du projet local, plus lisibles que les 6–14 px
  du prototype ;
- conserver les rayons de cartes généreux, les boutons arrondis et les badges ;
- reprendre les illustrations dessinées (`OnboardingIllustrationView`) comme
  composants de design, sans les lier à l’ancienne `MainActivity` ;
- ne pas réutiliser `phoneScreen()` ni le cadre 360 × 750 du prototype.

## 7. Navigation proposée

Le frontend a quatre onglets : Professeur, Chat, Programme, Évaluation.  
Le projet local a quatre onglets : Cours, Tuteur, Biblio, Progrès.

Proposition à valider : **cinq onglets** pour ne perdre aucune fonctionnalité.

```text
Accueil | Cours | Tuteur | Évaluation | Progrès
```

- **Accueil** : tableau de bord du professeur, message, actions, statistiques.
- **Cours** : programme, recherche, filtres, reprise, leçons.
- **Tuteur** : chat local et dictée.
- **Évaluation** : quiz disponibles, favoris, scores.
- **Progrès** : série, moyenne, activité, maîtrise, badges.

Si cinq onglets sont trop chargés sur un petit écran, l’alternative est de
garder quatre onglets et de placer l’évaluation dans « Cours » et « Progrès ».
Ce choix doit être validé avant l’intégration de la barre de navigation.

## 8. Premier lot : création du profil (implémenté)

C’est le premier lot intégré, car il conditionne l’accueil personnalisé.

État : implémenté et testé sur l’appareil le 21 novembre 2026. Le parcours
enregistre le profil dans `SettingsRepository`, personnalise l’accueil de la
leçon et le message du tuteur, et peut être rouvert depuis les réglages.

### Parcours

1. **Bienvenue** : trois slides, indicateurs, « Passer », « Continuer ».
2. **Profil** : prénom/pseudonyme, niveau, information de confidentialité.
3. **Professeur** : choix du professeur et de la voix.
4. **Objectif** : choix du temps quotidien.
5. **Récapitulatif** : nom, niveau, professeur, voix, objectif, bouton
   « Commencer l’aventure ».

### Adaptation au produit

- seul le niveau **7e année fondamentale** est actif ;
- **8e** et **9e** sont affichés « à venir » ;
- les niveaux 10e, 1re, 2e, 3e et Université du prototype ne sont pas repris ;
- le profil est enregistré localement dans `SettingsRepository` ;
- un profil existant avec un nom ne repasse pas par l’accueil au lancement ;
- le profil reste modifiable dans les paramètres ;
- l’objectif quotidien est enregistré et réutilisé par l’accueil et les
  statistiques.

### Décisions prises pour ce lot

- **Professeur** : MWALIMU est le seul professeur actif. La carte « Amina »
  reste visible avec la mention « Bientôt disponible » ; aucun persona fictif
  n’est branché sur les scripts pédagogiques.
- **Voix** : une seule voix locale réelle est proposée, avec un bouton
  d’écoute. Les trois voix du prototype n’ont pas été simulées. Le module
  `:voice` reste gelé ; un choix de voix pourra être ajouté plus tard si
  l’ajout générique au `VoiceController` est validé.

### Critères d’acceptation

- premier lancement : l’accueil s’affiche ;
- saisie du nom et du niveau ;
- impossible de continuer sans nom ;
- 8e/9e visibles mais non sélectionnables ;
- objectif enregistré ;
- récapitulatif correct ;
- après validation, l’application existante s’ouvre sans perte de contenu ;
- deuxième lancement : pas de nouvel onboarding ;
- réinitialisation possible depuis les paramètres ;
- tests unitaires et `./tools/validate.sh` toujours verts.

## 9. Lots suivants

1. **Accueil** : tableau de bord du professeur, message du jour, actions,
   statistiques réelles.
2. **Cours / programme** : recherche, filtres, reprise, cartes de matières.
3. **Tuteur** : design du chat, copier, lire, appréciation, dictée.
4. **Évaluation** : quiz réels, favoris, scores, reprise.
5. **Progrès** : série, moyenne, activité, maîtrise, badges.
6. **Paramètres** : édition du profil, niveau, objectif, professeur, voix.
7. **Nettoyage** : retrait des anciens écrans remplacés, mise à jour des tests.

## 10. Dépôt final et modèles lourds

Le dépôt final doit contenir le code source, les contenus pédagogiques, les
tests et la documentation. Il ne doit pas contenir :

```text
app/src/main/assets/models/
app/src/main/assets/voice/
*.apk
*.aab
*.gguf
*.onnx
*.tflite
**/build/
.gradle/
.kotlin/
.idea/
local.properties
hs_err_pid*.log
```

Les PDF et manuels de `ressources/` ne doivent pas être publiés sans droits
vérifiés. Les modèles pourront être distribués séparément, par exemple dans une
GitHub Release, avec un script de récupération documenté.

## 11. Risques et points ouverts

- droits de réutilisation des manuels et guides non vérifiés ;
- validation pédagogique et linguistique burundaise encore en attente ;
- choix des voix non disponible dans l’interface actuelle ;
- cinq onglets possibles mais à valider ;
- le prototype frontend n’a pas de licence visible ;
- le projet local est versionné localement avec un `.gitignore` qui exclut les
  modèles, les assets vocaux et les manuels non publiables ;
- les modèles et assets vocaux représentent plus de 1 Go.

## 12. Prochaine action

Le premier lot « création du profil » est terminé. Le socle Git local et
l’adaptation de la palette sont également en place.

La prochaine étape est le lot **Accueil** : tableau de bord du professeur,
message du jour, actions « Répéter / Démarrer / Micro / Texte » et statistiques
réelles, sans remplacer les écrans Cours, Tuteur, Biblio et Progrès existants.
Le choix entre quatre et cinq onglets doit être validé avant de modifier la
barre de navigation.

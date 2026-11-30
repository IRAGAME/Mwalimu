# Intégration du frontend MWALIMU

Statut : écrans validés, passe d’accessibilité initiale, harmonisation
chapitre/leçon/quiz implémentée — 30 novembre 2026
Source design : `https://github.com/Djesselandry/Mwalimu`  
Source application : ce dépôt, module `:app`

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
| Bienvenue (3 slides) | Présentation, progression, « Passer » | Aucune | Implémenté |
| Profil | Nom, niveau, confidentialité | `SettingsRepository` | Implémenté |
| Enseignant | Choix du professeur et de la voix | Préférences + `VoiceController` | Implémenté |
| Objectif | 10/20/30/45/60 min, récapitulatif | `SettingsRepository` | Implémenté |
| Accueil professeur | Salutation, enseignant, message, répéter/lire/micro/texte, statistiques | `LessonScreen`, `TutorScreen`, `VoiceController`, `ProgressRepository` | Implémenté |
| Chat | Conversation, copier, lire, suggestions, dictée | `TutorScreen`, `TutorSessionController`, `VoiceController` | Implémenté et adapté |
| Programme | Recherche, filtres, reprise, cartes de cours, objectif | `LibraryScreen`, `EducationCoreContentSource`, `ProgressRepository` | Implémenté |
| Évaluation | Quiz en cours, recherche, filtres, favoris, scores | `QuizScreen`, `ProgressRepository` | Implémenté |
| Paramètres | Profil, apprentissage, professeur, préférences | `SettingsRepository` | Implémenté |
| Progrès | Série, moyenne, activité, maîtrise, badges | `ProgressScreen` | Implémenté avec le design local |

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

### Reprises depuis le frontend

- parcours d’accueil en trois étapes ;
- création du profil de l’élève ;
- écran de choix du professeur ;
- écran de récapitulatif avant le premier cours ;
- tableau de bord d’accueil avec le professeur ;
- actions « Répéter », « Démarrer », « Micro », « Texte » ;
- cartes de statistiques sur l’accueil ;
- recherche et filtres du programme ;
- favoris et recherche dans les évaluations ;
- boutons copier / lire dans le chat ;
- écran de paramètres complet.

Toutes ces fonctionnalités sont maintenant portées dans `:app`, sauf les
boutons d’appréciation du chat, qui n’ont pas de retour local à enregistrer.
Les trois voix du prototype ne sont pas simulées : une seule voix locale réelle
est proposée. Les favoris d’évaluation restent en mémoire pour ce lot.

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

## 7. Navigation

Le frontend a quatre onglets : Professeur, Chat, Programme, Évaluation.  
Le projet local doit conserver l’accès à la bibliothèque et aux progrès.

Une barre à **cinq onglets** a donc été implémentée provisoirement pour ne
perdre aucune fonctionnalité :

```text
Accueil | Programme | Tuteur | Évaluation | Progrès
```

- **Accueil** : tableau de bord du professeur, message, actions, statistiques.
- **Programme** : recherche, filtres, reprise, cartes de cours, objectif,
  accès à la bibliothèque et aux progrès.
- **Tuteur** : chat local et dictée.
- **Évaluation** : quiz disponibles, favoris, scores.
- **Progrès** : série, moyenne, activité, maîtrise, badges.

La bibliothèque n’est plus un onglet : elle s’ouvre en plein écran depuis
l’accueil ou le programme, avec un bouton de retour. Les écrans de chapitre,
de leçon et de quiz restent des écrans de drill-down. Ils sont empilés en
plein écran et le retour dépile l’écran précédent :

```text
Bibliothèque → Chapitre → Leçon → Quiz
Accueil / Programme → Leçon
Accueil / Programme → Chapitre
```

La leçon humanisée reste accessible par l’action « Démarrer » de l’accueil,
par le bouton d’une carte de cours et par « Écouter la leçon » dans la fiche
du chapitre.

Cette barre à cinq onglets a été **validée visuellement par l’utilisateur le
30 novembre 2026**. Elle est conservée : l’évaluation reste un onglet direct
pour ne pas casser le parcours de quiz du frontend.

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

## 9. Deuxième lot : écrans et navigation (implémenté)

Ce lot répond au reproche principal : les anciens écrans ne devaient pas être
seulement recolorés. La structure, les composants et la navigation du
frontend ont été repris dans `:app`, puis branchés sur les données locales.

### Écrans portés

- **Accueil** : en-tête personnalisé, carte du professeur, message du jour,
  quatre actions (répéter, démarrer, micro, texte), statistiques réelles,
  accès rapides à la bibliothèque et aux progrès.
- **Programme** : en-tête, progression globale, carte de reprise, recherche,
  filtres, cartes de cours, objectif quotidien, accès aux ressources,
  information « 8e et 9e à venir ».
- **Tuteur** : en-tête, carte du professeur, conversation, copier, écouter,
  suggestions, dictée et réponses locales immédiates.
- **Évaluation** : quiz mis en avant, recherche, filtres, favoris en mémoire,
  scores réels, difficulté dérivée des questions, lancement du quiz local.
- **Leçon** : routine humanisée conservée, accessible depuis l’accueil, le
  programme et la fiche de chapitre, avec retour vers l’écran d’origine.
- **Paramètres** : écran plein format, profil, objectif, professeur, voix,
  préférences, réinitialisation.
- **Progrès** : écran local conservé, accessible depuis le nouvel onglet et
  raccordé aux mêmes données SQLite.

### Données réelles utilisées

- nom, niveau, professeur, voix et objectif depuis `SettingsRepository` ;
- pourcentages de chapitre et scores depuis `ProgressRepository` ;
- contenu, questions et provenance depuis Education Core ;
- message d’accueil et réponses depuis `TutorSessionController` ;
- lecture vocale depuis `VoiceController.speak`.

### Limites assumées de ce lot

- les favoris d’évaluation ne sont pas encore persistés ;
- les boutons d’appréciation du chat ne sont pas repris, car aucun retour
  n’est enregistré localement ;
- l’icône de notifications affiche seulement un message informatif ;
- la barre à cinq onglets a été validée le 30 novembre 2026 ;
- les écrans de chapitre, leçon et quiz utilisent désormais les mêmes en-têtes,
  cartes, badges et boutons que les cinq onglets ; la routine humanisée et la
  réponse immédiate du tuteur sont inchangées ;
- les textes du prototype inférieurs à 9 sp ont été relevés lors de la passe
  d’accessibilité initiale ; un audit TalkBack et des contrastes reste à faire.

### Critères d’acceptation du lot

- l’accueil, le programme, le tuteur, l’évaluation et les progrès s’ouvrent
  depuis la nouvelle barre ;
- les actions de l’accueil utilisent les contrôleurs locaux ;
- la bibliothèque, les chapitres, les leçons et les quiz restent accessibles ;
- le retour depuis une leçon, un chapitre ou un quiz revient à l’écran
  précédent, sans perdre la navigation ;
- les réglages modifient réellement le profil et l’objectif ;
- la réinitialisation réaffiche l’onboarding ;
- compilation, tests unitaires et `./tools/validate.sh` verts ;
- installation et parcours manuel sur l’appareil.

### Passe d’accessibilité initiale

- les textes inférieurs à 9 sp ont été relevés ; les badges restent à 9 sp,
  les textes secondaires à 10 sp et les corps de texte à 11 sp ou plus ;
- les libellés de la barre d’onglets passent à 10 sp ;
- les actions principales des cartes de cours et de quiz ont été agrandies ;
- les boutons d’en-tête exposent une description pour les lecteurs d’écran ;
- restent à vérifier : TalkBack, contrastes des badges colorés et rendu sur un
  écran de 360 dp de large.

### Lots suivants

1. Validation visuelle utilisateur de la barre et des cinq écrans — **faite le
   30 novembre 2026** : cinq onglets conservés.
2. Poursuite de l’accessibilité : TalkBack, contrastes, cibles tactiles.
3. Harmonisation des écrans chapitre/leçon/quiz avec le nouveau langage
   visuel — implémentée et validée visuellement le 30 novembre 2026.
4. Persistance des favoris et, si un stockage local est ajouté, des retours
   du chat.
5. Tests instrumentés et test audio/latence sur appareil réel.
6. Nettoyage des anciens composants devenus inutiles et mise à jour des tests.
7. Préparation de la publication sans modèles lourds et vérification des
   fichiers suivis.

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

La procédure complète, les commandes de récupération des modèles et les
vérifications avant push sont dans
[`docs/PUBLICATION.md`](../PUBLICATION.md).

## 11. Risques et points ouverts

- droits de réutilisation des manuels et guides non vérifiés ;
- validation pédagogique et linguistique burundaise encore en attente ;
- choix des voix non disponible dans l’interface actuelle ;
- cinq onglets validés le 30 novembre 2026 ;
- tailles de texte relevées, mais rendu à vérifier sur un écran de 360 dp ;
- le prototype frontend n’a pas de licence visible ;
- le dépôt local est prêt à être publié avec un `.gitignore` qui exclut les
  modèles, les assets vocaux et les manuels non publiables ;
- les modèles et assets vocaux représentent plus de 1 Go.

## 12. Prochaine action

Les lots « onboarding », « écrans/navigation » et la première passe
d’accessibilité sont implémentés et testés manuellement sur l’appareil. Le
30 novembre 2026, l’utilisateur a validé les cinq écrans et la barre à cinq
onglets. L’accès à la leçon humanisée, la pile de retour
chapitre/leçon/quiz et la réinitialisation du profil ont été vérifiés.
L’APK debug a été construit et installé.

Le bilan de la **préparation de la publication** est le suivant :

1. vérifier les fichiers suivis, les tailles et l’absence de modèles, d’APK et
   de manuels non publiables — **fait le 30 novembre 2026** ;
2. documenter la récupération externe des modèles — **fait dans
   `docs/PUBLICATION.md`** ;
3. demander une dernière confirmation avant le push — **faite le
   30 novembre 2026** ;
4. pousser le dépôt sans les artefacts lourds — **fait sur la branche `android`
   du fork `IRAGAME/Mwalimu`**.

La publication GitHub a été effectuée après cette dernière confirmation,
sans modèles lourds. La branche `main` du fork frontend reste inchangée ;
l’application Compose est sur la branche `android`.

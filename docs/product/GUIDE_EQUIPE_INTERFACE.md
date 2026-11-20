# Guide équipe interface — MWALIMU

**Version :** 1.0  
**Date :** 6 novembre 2026  
**Public :** équipe interface, écrans, navigation, logique locale et base de données  
**But :** construire l’application visible par l’élève.

> **À lire d’abord :** ce document est volontairement simple. Il ne traite pas de la partie IA. L’IA est développée séparément et l’équipe interface n’a pas à la construire.

---

## 1. Le projet en une phrase

MWALIMU est une application Android **hors ligne** qui permet à un élève burundais de suivre des cours avec un enseignant virtuel, de poser des questions, de consulter le programme de sa classe et de faire des évaluations.

L’application doit être simple, lisible, utilisable sans Internet et adaptée aux téléphones Android courants.

---

## 2. Ce que l’équipe interface construit

| Élément | Contenu |
|---|---|
| Écrans | Onboarding, enseignant, chat, programme, évaluation, résultats, paramètres |
| Navigation | Barre principale à 4 onglets + bouton paramètres |
| Design system | Couleurs, typographie, boutons, cartes, icônes, espacements |
| Avatar | Affichage de l’enseignant et de ses états |
| Sous-titres | Affichage du texte pendant que l’enseignant parle |
| Logique locale | États d’écran, chargement, erreurs, reprise |
| Base locale | Profil, progression, tentatives, sessions, réglages |
| Accessibilité | TalkBack, contraste, grandes polices, boutons lisibles |
| Tests | Tests UI, tests de navigation, tests de persistance |
| Livrable | APK debug + écrans démontrables |

L’équipe interface est libre de choisir son architecture, ses composants, sa structure de code et ses outils. Le document fixe les écrans et les parcours, pas la manière de coder.

---

## 3. La partie IA

Ce document ne traite pas de la partie IA. Elle est développée séparément.

L’équipe interface utilise les services fournis et se concentre sur les écrans, la navigation, la logique locale et la base de données.

---

## 4. Structure de l’application

### Navigation principale

L’application s’ouvre sur l’écran **Enseignant**.

La barre du bas contient **4 onglets** :

1. **Enseignant** : l’avatar, la voix et les sous-titres.
2. **Chat** : les questions écrites et vocales.
3. **Programme** : tous les cours de la classe et la progression.
4. **Évaluation** : les quiz et les résultats.

Le bouton **Paramètres** est une icône engrenage dans la barre du haut. Ce n’est pas un onglet.

```text
┌─────────────────────────────────────┐
│  MWALIMU                     ⚙️     │
│                                     │
│            [ AVATAR ]               │
│                                     │
│      « Dis Mwalimu ou appuie        │
│           sur Commencer »           │
│                                     │
│         [  COMMENCER  ]             │
│                                     │
│   Sous-titres / parole de            │
│   l’enseignant                       │
│                                     │
├─────────────────────────────────────┤
│ Enseignant  Chat  Programme  Éval.  │
└─────────────────────────────────────┘
```

---

## 5. Les écrans

### 5.1 Onboarding

**But :** créer le profil de l’élève.

Contenu :

- prénom ou pseudonyme ;
- niveau scolaire ;
- langue ;
- choix de l’enseignant : homme ou femme ;
- choix de la voix ;
- objectif quotidien ;
- bouton **Continuer**.

À la fin, l’élève arrive sur l’écran Enseignant.

### 5.2 Écran Enseignant

**But :** c’est l’écran principal de l’application.

Éléments obligatoires :

- avatar de l’enseignant ;
- nom ou rôle de l’enseignant ;
- bouton **Commencer** ;
- indicateur du micro ;
- zone de sous-titres ;
- bouton pause / répéter ;
- bouton suivant ;
- bouton mode texte ;
- accès au programme, au chat et aux évaluations ;
- bouton paramètres.

États de l’avatar :

| État | Affichage |
|---|---|
| Veille | Avatar calme, invitation à commencer |
| Écoute | Indicateur micro visible |
| Réflexion | Petite animation ou texte « Je réfléchis… » |
| Parole | Avatar animé + sous-titres |
| Erreur | Message clair + bouton réessayer |

Règles :

- le bouton **Commencer** doit toujours être visible ;
- les sous-titres doivent toujours être disponibles ;
- si la voix ne fonctionne pas, le texte reste lisible ;
- si le micro est refusé, le bouton **Commencer** fonctionne quand même ;
- l’élève ne doit jamais rester bloqué sur un écran vide.

### 5.3 Chat

**But :** permettre à l’élève d’écrire ou de dicter une question.

Contenu :

- liste des messages ;
- bulle élève / bulle enseignant ;
- champ de saisie ;
- bouton micro ;
- bouton envoyer ;
- indicateur « L’enseignant écrit… » ;
- sources ou références sous la réponse ;
- bouton paramètres.

Règles :

- les messages restent après redémarrage ;
- une erreur affiche un message et un bouton réessayer ;
- une question sans réponse affiche un message clair ;
- le chat ne doit pas bloquer le reste de l’application.

### 5.4 Programme

**But :** montrer tous les cours de la classe et la progression.

Contenu :

- titre « Programme de la classe » ;
- liste des matières ;
- liste des cours ;
- pour chaque cours : titre, matière, durée, statut, progression ;
- barre de progression ;
- recherche ;
- filtres ;
- bouton pour ouvrir un cours ;
- bouton paramètres.

Règles :

- un cours absent est affiché comme indisponible ;
- un cours non commencé est clairement distingué ;
- un cours terminé est visible ;
- la progression doit être compréhensible en un coup d’œil.

### 5.5 Évaluation

**But :** permettre à l’élève de faire un quiz.

Contenu :

- liste des quiz disponibles ;
- écran de question ;
- choix de réponse ;
- champ de réponse écrite ;
- bouton valider ;
- correction immédiate ;
- explication ;
- bouton suivant ;
- écran de résultat ;
- bouton paramètres.

Règles :

- une bonne réponse est affichée en vert ;
- une mauvaise réponse est affichée en rouge avec l’explication ;
- une réponse ouverte est marquée « à revoir » ;
- une réponse ouverte ne doit jamais être affichée comme fausse ;
- le score est visible à la fin ;
- l’élève peut recommencer.

### 5.6 Résultats

**But :** montrer le bilan d’un quiz.

Contenu :

- score ;
- nombre de bonnes réponses ;
- nombre de questions ;
- corrections ;
- bouton **Revoir la leçon** ;
- bouton **Recommencer** ;
- bouton **Continuer**.

### 5.7 Paramètres

**But :** permettre de modifier l’application.

Contenu :

- profil de l’élève ;
- avatar de l’enseignant ;
- voix ;
- langue ;
- objectif quotidien ;
- stockage utilisé ;
- état des services ;
- licences ;
- confidentialité ;
- réinitialisation des données.

Le bouton **Paramètres** est accessible depuis la barre du haut de chaque écran principal.

---

## 6. Parcours utilisateur

### Premier lancement

1. L’application s’ouvre.
2. L’élève remplit l’onboarding.
3. Il choisit son enseignant et sa voix.
4. Il arrive sur l’écran Enseignant.
5. L’avatar est en veille et le bouton **Commencer** est visible.

### Lancer un cours

1. L’élève appuie sur **Commencer**.
2. L’avatar passe en écoute ou en parole.
3. Les sous-titres s’affichent.
4. L’élève peut mettre en pause, répéter ou passer à la suite.
5. La progression est enregistrée.

### Poser une question

1. L’élève ouvre l’onglet Chat.
2. Il écrit ou dicte sa question.
3. Il appuie sur envoyer.
4. L’enseignant répond.
5. La conversation est conservée.

### Consulter le programme

1. L’élève ouvre l’onglet Programme.
2. Il voit les cours et sa progression.
3. Il ouvre un cours.
4. Il revient au programme sans perdre sa place.

### Faire une évaluation

1. L’élève ouvre l’onglet Évaluation.
2. Il choisit un quiz.
3. Il répond aux questions.
4. Il voit la correction.
5. Il voit son résultat.
6. Il peut recommencer ou revenir au programme.

---

## 7. Données locales

L’application doit enregistrer localement :

| Donnée | Utilité |
|---|---|
| Profil | Prénom, niveau, langue, avatar, voix |
| Progression | Cours commencés, terminés, position |
| Tentatives | Réponses, score, date |
| Sessions d’étude | Temps passé |
| Messages du chat | Historique de conversation |
| Réglages | Préférences de l’application |

Règles :

- les données restent sur le téléphone ;
- elles survivent à un redémarrage ;
- elles ne sont pas envoyées à un serveur ;
- l’élève peut les réinitialiser avec confirmation.

L’équipe choisit librement la technologie de base de données.

---

## 8. Règles d’interface

### Simplicité

- Une action principale par écran.
- Des boutons grands et lisibles.
- Des phrases courtes.
- Pas de menu caché.
- Pas de jargon technique.

### Audio et texte

- L’audio est important, mais le texte reste toujours disponible.
- Les sous-titres sont affichés pendant la parole.
- Le mode texte est accessible à tout moment.
- Une panne de voix ne bloque jamais l’application.

### Avatar

- L’avatar doit être visible et reconnaissable.
- Il ne doit pas cacher le contenu principal.
- Ses états doivent être compréhensibles.
- Il doit rester léger et fluide.

### Accessibilité

- Chaque bouton a un libellé clair.
- Les couleurs ne sont pas le seul indicateur.
- Les textes supportent les grandes tailles.
- TalkBack doit pouvoir lire les écrans.
- Les zones tactiles sont assez grandes.

### États

Chaque écran doit gérer :

- chargement ;
- contenu vide ;
- erreur ;
- hors ligne ;
- micro refusé ;
- voix indisponible ;
- session interrompue.

---

## 9. Critères de réussite

L’application est prête pour la démonstration lorsque :

- l’onboarding fonctionne ;
- l’écran Enseignant s’ouvre avec l’avatar ;
- le bouton **Commencer** lance la session ;
- les sous-titres s’affichent ;
- le chat envoie et affiche une réponse ;
- le programme liste les cours et la progression ;
- l’évaluation affiche un quiz et un résultat ;
- les paramètres permettent de changer l’avatar et la voix ;
- les données sont conservées après redémarrage ;
- l’application fonctionne sans Internet ;
- aucun écran ne reste bloqué sur un chargement infini ;
- les tests UI passent ;
- l’APK debug est installable.

---

## 10. Livrables

- Écrans Compose.
- Navigation complète.
- Design system.
- Base locale et migrations.
- Tests UI et tests de persistance.
- APK debug.
- Documentation courte d’installation.
- Démonstration des parcours principaux.

---

## 11. Organisation de travail

### Ordre conseillé

1. Design system + navigation.
2. Onboarding + profil.
3. Écran Enseignant + avatar + sous-titres.
4. Chat.
5. Programme.
6. Évaluation + résultats.
7. Paramètres.
8. Tests et corrections.

### Rythme

- Un point d’avancement par semaine.
- Une démonstration toutes les deux semaines.
- Validation des écrans par le porteur produit.
- Un écran n’est terminé que lorsqu’il fonctionne avec des données réelles et des données vides.

---

## 12. Questions à trancher

1. Style de l’avatar : illustration 2D ou personnage animé ?
2. L’élève choisit-il obligatoirement un enseignant homme ou femme ?
3. Le profil est-il unique ou multi-élèves ?
4. Le PIN est-il obligatoire ou optionnel ?
5. Le chat garde-t-il tout l’historique ou seulement la dernière session ?
6. Combien de cours afficher sur l’écran Programme ?
7. Les résultats détaillés sont-ils accessibles depuis le Programme ou depuis l’Évaluation ?
8. Quelles couleurs et quel logo utiliser ?
9. Quelles tailles de texte minimum ?
10. Quels appareils sont disponibles pour les tests ?

---

## 13. Résumé

L’équipe interface construit **l’application visible** :

- l’avatar et les écrans ;
- la navigation ;
- le chat ;
- le programme ;
- les évaluations ;
- les paramètres ;
- la base locale ;
- les tests.

Elle ne construit pas la partie IA. Elle utilise les services fournis.

Le résultat attendu est une application simple, claire, hors ligne, agréable à utiliser et prête à être testée avec des élèves.

# Cahier des charges — Application MWALIMU

**Version :** 0.4  
**Date :** 9 novembre 2026  
**Statut :** document de cadrage pour l’équipe de développement de l’application  
**Objet :** définir le périmètre, les exigences et les critères d’acceptation de la véritable application Android MWALIMU.

> **Important :** l’application actuellement présente dans `:app` est une **maquette de test** destinée à valider l’intégration des moteurs. Elle ne constitue pas la version de production. L’équipe application doit construire une application propre, testable et maintenable, en consommant les moteurs fournis sans les modifier.

---

## 1. Résumé exécutif

MWALIMU est un tuteur scolaire Android **100 % hors ligne** destiné aux élèves burundais. L’application doit permettre à un élève de :

1. ouvrir l’application et voir l’avatar d’un enseignant ou d’une enseignante ;
2. dire « Mwalimu » ou appuyer sur « Commencer » pour lancer la conversation ;
3. suivre le cours avec la voix de l’enseignant, les sous-titres et le secours texte ;
4. utiliser un onglet **Chat** pour écrire ou dicter ses questions ;
5. consulter le **Programme** de sa classe, tous les cours et sa progression ;
6. faire les **Évaluations et quiz** ;
7. accéder aux **Paramètres** par un bouton dédié ;
8. utiliser l’application sans Internet, sans compte serveur et sans télémétrie.

L’expérience principale est donc **une présence enseignante** : l’élève voit un avatar, l’entend parler, lit ce qu’il dit, peut lui répondre et peut consulter le programme de sa classe. Le chat, le programme et les évaluations sont des espaces complémentaires, pas des substituts à cette interaction principale.

Le projet est découpé en deux responsabilités :

| Domaine | Responsable | Contenu |
|---|---|---|
| **Moteurs** | Équipe moteurs / porteur du projet | Education Core, Orchestrateur, AI Engine, STT/TTS, modèles, contrats, adaptateurs de référence |
| **Application** | Équipe application | UI/UX Android, navigation, logique applicative, base locale, intégration des moteurs, tests, packaging, release |

L’équipe application ne doit **pas** réimplémenter ni modifier les moteurs. Elle doit les intégrer via leurs API publiques et leurs ports.

---

## 2. Périmètre

### 2.1 Inclus dans le périmètre application

- Application Android native en **Kotlin + Jetpack Compose**.
- Écrans, navigation, design system et accessibilité.
- Onboarding, profil élève local, réglages.
- Écran principal **Enseignant / Cours vocal** avec avatar, déclenchement par « Mwalimu » ou bouton « Commencer », sous-titres et secours texte.
- Onglet **Chat** pour la conversation écrite et la dictée vocale.
- Onglet **Programme** de la classe : tous les cours, organisation et progression.
- Onglet **Évaluation** : quiz, évaluations et résultats.
- Bouton **Paramètres** accessible depuis l’interface principale.
- Gestion des états : chargement, vide, erreur, hors ligne, permission refusée, micro indisponible, voix indisponible.
- Base locale SQLite/Room : profil, progression, tentatives, sessions, réglages, migrations.
- Intégration des moteurs via leurs contrats.
- Assemblage de l’application et injection des dépendances.
- Tests unitaires, tests d’intégration, tests UI et tests instrumentés.
- Packaging APK/AAB, gestion des assets et des modèles.
- Intégration des avatars d’enseignant et de l’animation de parole ; consommation des voix fournies par le moteur vocal. Les assets visuels relèvent du design ou de l’équipe application, pas du moteur vocal.
- Documentation de l’application, notices open source, politique de confidentialité.
- Recette sur appareil physique et émulateur.

### 2.2 Exclu du périmètre application

Les éléments suivants restent sous la responsabilité de l’équipe moteurs :

- `:education:core` : modèles, validation, chargement, recherche, progression pédagogique.
- `:education:documents` : ingestion documentaire, parsing, OCR, extraction, provenance.
- `:education:android` et `:education:cli` : adaptateurs et outils Education Core.
- `:orchestrator:api`, `:orchestrator:core`, `:orchestrator:runtime`, `:orchestrator:testing` : orchestration pédagogique, sessions, décisions, correction déterministe, contrats.
- `:ai:engine` et `:ai:android` : moteur IA, llama.cpp, Qwen, schémas de génération, fallback.
- `:voice:api` et `:voice:android` : STT, TTS, sherpa-onnx, Supertonic 3, installation des modèles vocaux.
- La création, la validation et la publication du contenu pédagogique.
- Les décisions pédagogiques, les prompts, les règles de remédiation et les schémas de données des moteurs.
- L’entraînement ou la modification des modèles.
- Un backend, un compte utilisateur serveur ou une synchronisation cloud dans le MVP.

### 2.3 Règle de non-modification des moteurs

L’équipe application peut :

- ajouter des dépendances vers les modules moteurs ;
- écrire des adaptateurs **côté application** ;
- utiliser les doubles de test fournis ;
- remonter un besoin de contrat à l’équipe moteurs.

L’équipe application ne doit pas :

- modifier le code des modules moteurs ;
- dupliquer leur logique dans `:app` ;
- lire directement les fichiers internes d’Education Core ;
- appeler directement llama.cpp, sherpa-onnx ou Supertonic en contournant les ports ;
- recalculer une note pédagogique à la place de l’Orchestrateur ;
- corriger une réponse ouverte avec le LLM.

Si un contrat est insuffisant, une **demande de changement de contrat** doit être ouverte et validée par l’équipe moteurs avant modification.

---

## 3. Contexte et objectifs produit

### 3.1 Public cible

- Élèves du Burundi, cycle **7e, 8e et 9e année fondamentale**.
- Priorité du MVP : **7e année fondamentale**.
- Leçons intégrées : **entrepreneuriat, leçon 24 — Les qualités d'un entrepreneur** et **français, leçon 47 — L'emploi de leur et leurs**. La leçon de mathématiques sera ajoutée à la fin ; une troisième matière est prévue ensuite.
- Langue de travail : **français**.
- Évolution prévue : **kirundi**, sans inventer de contenu non validé.
- Appareils cibles : Android, priorité aux téléphones **4 Go de RAM**.
- Contexte : usage hors ligne, réseau absent ou coûteux, stockage limité.

### 3.2 Objectifs mesurables du MVP

| Objectif | Critère |
|---|---|
| Fonctionnement hors ligne | Aucune fonctionnalité essentielle ne nécessite Internet |
| Déclenchement principal | L’élève peut lancer l’enseignant en disant « Mwalimu » ou en appuyant sur « Commencer » |
| Cours vocal | L’avatar enseignant parle, les sous-titres s’affichent et le texte reste disponible |
| Chat | L’élève peut poser une question écrite ou vocale et obtenir une réponse avec sources |
| Programme | L’élève voit tous les cours de sa classe et sa progression |
| Exercices | Les questions fermées sont corrigées localement et immédiatement |
| Réponses ouvertes | Elles sont orientées revue humaine, jamais notées fausses automatiquement |
| Progression | La progression et les tentatives survivent à un redémarrage |
| Appareil cible | L’application démarre et reste utilisable sur un téléphone 4 Go |
| Confidentialité | Aucune donnée envoyée à un serveur, aucune permission réseau |

### 3.3 Indicateurs de succès

- L’élève peut terminer une leçon complète sans blocage.
- L’enseignant démarre en moins de 2 secondes après « Mwalimu » ou l’appui sur « Commencer ».
- Le chat répond avec au moins une source pertinente sur le contenu du module.
- Le quiz fermé donne un feedback correct et déterministe.
- Un redémarrage de l’application restaure la dernière session et la progression.
- Les tests de non-régression passent sur au moins un appareil physique arm64.
- Aucun crash bloquant sur le parcours principal.

---

## 4. Acteurs et responsabilités

| Acteur | Responsabilités |
|---|---|
| **Porteur produit** | Définit la vision, les contenus, les priorités et les validations pédagogiques |
| **Équipe moteurs** | Fournit Education Core, Orchestrateur, AI Engine, moteur vocal, contrats, versions, tests et documentation |
| **Équipe application** | Développe l’application, la base locale, les écrans, la logique, les tests et les releases |
| **Enseignant relecteur** | Valide le contenu pédagogique et linguistique |
| **QA / recette** | Vérifie les critères d’acceptation, les performances et les appareils |
| **Designer UX/UI et illustrateur** | Fournit le design system, les maquettes, les avatars et les règles d’accessibilité |

### 4.1 RACI simplifié

| Sujet | Porteur produit | Équipe moteurs | Équipe application |
|---|---|---|---|
| Contenu pédagogique | A | C | I |
| Education Core | I | R | C |
| Orchestrateur | I | R | C |
| AI Engine | I | R | C |
| Moteur vocal | I | R | C |
| UI/UX | A | C | R |
| Base locale | I | C | R |
| Intégration | A | C | R |
| Tests application | I | C | R |
| Release APK/AAB | A | C | R |

`R` = réalise, `A` = approuve, `C` = consulté, `I` = informé.

---

## 5. Parcours utilisateur

### 5.1 Premier lancement

1. Écran de démarrage : vérification du contenu, de la base et des modèles.
2. Onboarding : choix de la langue, du niveau, du prénom et de l’objectif quotidien.
3. Choix de l’enseignant : avatar masculin ou féminin, voix associée et aperçu.
4. Choix du mode de déclenchement : mot-clé « Mwalimu » et/ou bouton « Commencer ».
5. Demande de permission micro avec explication, si le déclenchement vocal est activé.
6. Vérification de l’espace de stockage et de l’état des modèles.
7. Arrivée sur l’écran principal avec l’avatar de l’enseignant.

### 5.2 Écran principal — Enseignant / Cours vocal

1. L’application s’ouvre sur l’écran principal avec l’avatar de l’enseignant.
2. L’avatar est en veille et affiche : « Dis “Mwalimu” ou appuie sur Commencer ».
3. L’élève prononce « Mwalimu » ou appuie sur **Commencer**.
4. L’avatar passe en écoute, puis en réflexion, puis en parole.
5. L’enseignant salue l’élève et démarre la leçon en cours, ou propose le programme s’il n’y a pas de leçon active.
6. Les sous-titres affichent ce que l’enseignant est en train de dire.
7. L’élève peut interrompre, mettre en pause, répéter, passer à la suite ou passer en mode texte.
8. La progression est enregistrée au fil de la leçon.
9. Si le micro ou la voix est indisponible, le bouton **Commencer** et le texte restent utilisables.

### 5.3 Chat

1. L’élève ouvre l’onglet **Chat**.
2. Il écrit ou dicte sa question.
3. L’application envoie l’entrée à l’Orchestrateur.
4. L’enseignant répond avec un texte, des citations et éventuellement une synthèse vocale.
5. La session est sauvegardée et peut être reprise.
6. Si la source est insuffisante, l’application affiche un fallback explicite.

### 5.4 Programme de la classe

1. L’élève ouvre l’onglet **Programme**.
2. Il voit tous les cours de sa classe, organisés par matière et par période.
3. Il voit pour chaque cours : le titre, la matière, la durée, le statut et sa progression.
4. Il peut rechercher ou filtrer les cours.
5. Il peut ouvrir un cours dans l’écran principal avec l’enseignant.
6. Il peut reprendre un cours en cours ou consulter son historique.
7. Si un cours est absent, l’application l’indique sans le remplacer par un contenu de démonstration.

### 5.5 Évaluation et quiz

1. L’élève ouvre l’onglet **Évaluation**.
2. Il choisit un quiz lié à une leçon ou à un module.
3. Il répond aux questions fermées.
4. La correction est déterministe et immédiate.
5. Les réponses ouvertes sont enregistrées pour revue humaine.
6. L’écran de résultat affiche le score, les explications et la prochaine étape.
7. Les résultats alimentent la progression visible dans le Programme.

### 5.6 Paramètres

1. L’élève ou l’adulte appuie sur le bouton **Paramètres** (icône engrenage) présent dans la barre supérieure.
2. Il peut modifier le profil, l’avatar et la voix de l’enseignant, le mot-clé d’activation, la langue et l’objectif quotidien.
3. Il peut consulter le stockage, l’état des modèles, les licences et la politique de confidentialité.
4. Il peut réinitialiser les données avec confirmation.
5. L’accès peut être protégé par le PIN si celui-ci est activé.

---

## 6. Exigences fonctionnelles

Les exigences sont numérotées pour permettre la traçabilité dans les tests et le suivi de projet.

### F-00 — Démarrage et initialisation

**Objectif :** garantir que l’application est utilisable avant d’afficher l’interface principale.

Exigences :

- F-00.1 : vérifier la base locale et appliquer les migrations nécessaires.
- F-00.2 : charger le catalogue Education Core et détecter les modules et cours disponibles.
- F-00.3 : vérifier la présence et l’état des modèles IA et vocaux.
- F-00.4 : vérifier la présence des assets d’avatar et de la voix de l’enseignant.
- F-00.5 : afficher un état de chargement clair, puis un écran d’erreur actionnable en cas d’échec.
- F-00.6 : ne jamais bloquer l’application entière si seule la voix ou l’avatar est indisponible.
- F-00.7 : permettre de réessayer le chargement.
- F-00.8 : ne jamais télécharger de contenu.

**Critère d’acceptation :** après un premier lancement hors ligne, l’application atteint l’écran principal ou un écran d’erreur explicite en moins de 10 secondes sur l’appareil cible.

### F-01 — Onboarding et profil local

**Objectif :** créer un profil suffisant pour personnaliser l’expérience, sans compte serveur.

Exigences :

- F-01.1 : saisir un prénom ou un pseudonyme.
- F-01.2 : choisir le niveau scolaire, avec la 7e année par défaut pour le MVP ; les niveaux 8e et 9e restent « à venir » sans contenu publié.
- F-01.3 : choisir la langue de l’interface, français par défaut.
- F-01.4 : définir un objectif quotidien en minutes.
- F-01.5 : choisir l’avatar de l’enseignant (enseignant ou enseignante) et sa voix.
- F-01.6 : activer ou désactiver le déclenchement par le mot « Mwalimu ».
- F-01.7 : proposer un code PIN parent/élève optionnel.
- F-01.8 : stocker le profil localement.
- F-01.9 : permettre de modifier le profil, l’avatar, la voix et le mot-clé dans les paramètres.
- F-01.10 : ne collecter aucune donnée personnelle sensible.

**Critère d’acceptation :** le profil est créé, conservé après redémarrage et modifiable ; l’avatar et la voix choisis sont restaurés.

### F-02 — Écran principal — Enseignant / Cours vocal

**Objectif :** faire de l’enseignant la porte d’entrée de l’application.

Exigences :

- F-02.1 : afficher au centre l’avatar de l’enseignant choisi, dans un état de veille.
- F-02.2 : afficher une invitation claire : « Dis “Mwalimu” ou appuie sur Commencer ».
- F-02.3 : proposer un bouton **Commencer** toujours visible.
- F-02.4 : écouter le mot « Mwalimu » lorsque l’écran est actif et que la permission micro est accordée.
- F-02.5 : démarrer la session enseignant lorsque le mot-clé est reconnu ou que le bouton est pressé.
- F-02.6 : afficher les états de l’avatar : veille, écoute, réflexion, parole, erreur.
- F-02.7 : afficher les sous-titres de ce que l’enseignant est en train de dire.
- F-02.8 : proposer les commandes lecture, pause, répéter, suivant et mode texte.
- F-02.9 : afficher la leçon en cours, son titre et sa progression.
- F-02.10 : permettre d’ouvrir le programme, le chat ou les évaluations sans perdre la session.
- F-02.11 : ne jamais activer le micro en arrière-plan sans indicateur visible.
- F-02.12 : ne pas afficher de contenu de démonstration comme s’il était officiel.

**Critère d’acceptation :** l’application s’ouvre sur l’avatar ; un appui sur « Commencer » ou la prononciation de « Mwalimu » lance l’enseignant et les sous-titres. Si le micro ou le mot-clé échoue, le bouton reste utilisable.

### F-03 — Programme de la classe

**Objectif :** montrer à l’élève tout ce qu’il doit étudier et où il en est.

Exigences :

- F-03.1 : lister tous les cours de la classe de l’élève depuis Education Core.
- F-03.2 : organiser les cours par matière, période ou séquence pédagogique.
- F-03.3 : afficher pour chaque cours : le titre, la matière, la durée, le statut et la progression.
- F-03.4 : afficher une vue d’ensemble de la progression de la classe.
- F-03.5 : permettre de rechercher un cours.
- F-03.6 : filtrer par matière, statut de disponibilité et état de progression.
- F-03.7 : distinguer clairement `DRAFT`, `REVIEW`, `VALIDATED`, `PUBLISHED`, `ARCHIVED`.
- F-03.8 : permettre d’ouvrir un cours dans l’écran principal.
- F-03.9 : afficher un état vide ou une erreur de chargement.
- F-03.10 : ne pas inventer de cours si le contenu est absent.

**Critère d’acceptation :** l’élève voit tous les cours de sa classe, leur progression et peut ouvrir l’un d’eux ; un cours absent n’est pas remplacé silencieusement.

### F-04 — Cours / déroulement de la leçon

**Objectif :** permettre de suivre une leçon vocale avec l’avatar, des sous-titres et un secours texte.

Exigences :

- F-04.1 : afficher le titre, la description, les sections et les points clés de la leçon.
- F-04.2 : faire parler l’avatar avec la voix de l’enseignant fournie par le moteur vocal.
- F-04.3 : synchroniser l’animation de parole de l’avatar avec le TTS, sans la rendre indispensable.
- F-04.4 : afficher des sous-titres synchronisés ou, à défaut, le texte de la section.
- F-04.5 : proposer lecture, pause, précédent, suivant, répéter et mode texte.
- F-04.6 : enregistrer la position et le pourcentage d’avancement.
- F-04.7 : reprendre la leçon à la dernière position.
- F-04.8 : permettre de terminer la leçon et de lancer le quiz.
- F-04.9 : si le TTS ou l’avatar échoue, basculer automatiquement en mode texte sans perdre la position.
- F-04.10 : ne pas lire de contenu qui n’est pas affiché ou validé.
- F-04.11 : respecter les actions de tableau fournies par Education Core ou l’Orchestrateur, sans exécuter de code arbitraire.
- F-04.12 : humaniser la conduite de la leçon avec des salutations, des encouragements, des demandes de répétition, des questions de compréhension et des invitations à mettre en pause ou à poser une question.

**Critère d’acceptation :** une leçon complète peut être suivie en audio et en texte ; un échec audio ou d’avatar ne bloque pas la leçon ; l’élève est régulièrement invité à répéter et à vérifier sa compréhension.

### F-05 — Chat avec l’enseignant

**Objectif :** fournir un espace de conversation écrite et vocale avec l’enseignant.

Exigences :

- F-05.1 : afficher une conversation avec l’élève et l’enseignant.
- F-05.2 : envoyer une question écrite à l’Orchestrateur.
- F-05.3 : permettre la dictée vocale via le moteur STT fourni.
- F-05.4 : lire la réponse de l’enseignant avec le TTS, avec option de désactivation.
- F-05.5 : afficher les citations et la provenance des sources.
- F-05.6 : afficher un fallback explicite si aucune source suffisante n’est disponible.
- F-05.7 : conserver la session et permettre de la reprendre.
- F-05.8 : gérer les erreurs de micro, de transcription, de génération et de voix.
- F-05.9 : ne jamais laisser le LLM corriger un exercice fermé.
- F-05.10 : ne pas envoyer l’audio au LLM ; seul le texte transcrit est transmis.
- F-05.11 : proposer des questions suggérées liées à la leçon en cours.
- F-05.12 : afficher l’avatar de l’enseignant en état d’écoute ou de réflexion pendant la génération, sans bloquer l’écrit.

**Critère d’acceptation :** une question sur la leçon reçoit une réponse avec source ; une question hors contenu reçoit un fallback clair ; une panne micro n’empêche pas l’écrit.

### F-06 — Évaluation et quiz

**Objectif :** permettre à l’élève de s’entraîner et d’être évalué avec une correction fiable.

Exigences :

- F-06.1 : afficher les exercices fournis par Education Core.
- F-06.2 : gérer les types `MULTIPLE_CHOICE`, `TEXT_INPUT`, `ORAL_RESPONSE` et les types futurs selon le contrat.
- F-06.3 : corriger les questions fermées avec le correcteur déterministe de l’Orchestrateur.
- F-06.4 : afficher la bonne réponse et l’explication après correction.
- F-06.5 : ne jamais envoyer une réponse fermée au LLM pour correction.
- F-06.6 : enregistrer chaque tentative avec l’exercice, la réponse, le score et la date.
- F-06.7 : pour une réponse ouverte, enregistrer la production et la marquer « à revoir ».
- F-06.8 : ne jamais afficher « faux » pour une réponse ouverte non revue.
- F-06.9 : permettre de recommencer un quiz.
- F-06.10 : gérer les exercices sans choix, les exercices oraux et les exercices non évaluables.

**Critère d’acceptation :** une bonne réponse fermée est validée, une mauvaise réponse est expliquée, une réponse ouverte reste en attente de revue.

### F-07 — Résultats

**Objectif :** donner un bilan compréhensible.

Exigences :

- F-07.1 : afficher le score, le nombre de bonnes réponses et le total.
- F-07.2 : afficher les corrections question par question.
- F-07.3 : distinguer les questions fermées corrigées et les questions ouvertes en attente.
- F-07.4 : proposer « Revoir la leçon », « Recommencer » et « Continuer ».
- F-07.5 : enregistrer le résultat dans la progression.
- F-07.6 : ne pas utiliser une note globale pour masquer les questions non corrigées.

**Critère d’acceptation :** le résultat est cohérent avec les réponses et survit à un redémarrage.

### F-08 — Progression détaillée

**Objectif :** montrer les efforts et guider la suite depuis le Programme.

> La progression est visible en résumé dans l’onglet **Programme**. L’écran détaillé est accessible depuis cet onglet, pas comme cinquième onglet principal.

Exigences :

- F-08.1 : afficher le temps d’étude, les leçons travaillées, les scores et la série de jours.
- F-08.2 : afficher la progression par leçon, par matière et par module.
- F-08.3 : afficher l’historique des tentatives.
- F-08.4 : permettre de reprendre une leçon.
- F-08.5 : permettre de réinitialiser les données avec confirmation.
- F-08.6 : afficher un état vide si aucune activité.
- F-08.7 : ne pas envoyer les statistiques à un serveur.

**Critère d’acceptation :** les statistiques correspondent aux activités enregistrées localement et sont accessibles depuis le Programme.

### F-09 — Profil et réglages

**Objectif :** permettre de contrôler l’expérience.

Exigences :

- F-09.1 : être accessible par un bouton **Paramètres** (icône engrenage) dans la barre supérieure des écrans principaux.
- F-09.2 : modifier le prénom, le niveau, la langue et l’objectif quotidien.
- F-09.3 : changer l’avatar de l’enseignant (enseignant/enseignante) et sa voix.
- F-09.4 : activer/désactiver le déclenchement par « Mwalimu » et le micro.
- F-09.5 : activer/désactiver la voix, choisir la vitesse de lecture si disponible.
- F-09.6 : afficher l’état des modèles et permettre de les réinstaller/réparer.
- F-09.7 : afficher l’espace de stockage utilisé.
- F-09.8 : afficher la politique de confidentialité et les licences open source.
- F-09.9 : afficher la version de l’application, des moteurs et des modèles.
- F-09.10 : permettre de réinitialiser les données.
- F-09.11 : protéger les réglages sensibles par PIN si activé.

**Critère d’acceptation :** chaque réglage persiste et son effet est visible sans redémarrage, y compris le changement d’avatar et de voix.

### F-10 — Stockage, modèles et contenu

**Objectif :** rendre l’état local compréhensible et réparable.

Exigences :

- F-10.1 : afficher l’espace libre et l’espace nécessaire.
- F-10.2 : afficher l’état des modèles IA/voix et des assets d’avatar : absent, en cours d’installation, prêt, erreur.
- F-10.3 : permettre de relancer l’installation des modèles.
- F-10.4 : afficher les modules installés, leur version et leur statut.
- F-10.5 : ne pas supprimer une session ou une progression lors d’une mise à jour de contenu.
- F-10.6 : ne pas télécharger de modèle ou de contenu sans action explicite.

**Critère d’acceptation :** l’application explique pourquoi la voix, l’avatar ou le chat est indisponible et propose une action.

### F-11 — États transverses

Chaque écran doit gérer explicitement :

- chargement ;
- contenu vide ;
- erreur récupérable ;
- erreur bloquante ;
- permission refusée ;
- stockage insuffisant ;
- modèle absent ;
- avatar indisponible ;
- mot-clé « Mwalimu » non reconnu ;
- session expirée ;
- mode texte sans voix ;
- mode hors ligne.

Aucun écran ne doit afficher un spinner infini sans message ni action.

### F-12 — À propos, licences et confidentialité

- Afficher la version de l’application.
- Afficher les licences des bibliothèques et modèles.
- Afficher la politique de confidentialité locale.
- Afficher les mentions de provenance du contenu.
- Afficher un avertissement clair pour les contenus `DRAFT` ou `RECONSTRUCTED`.

---

## 7. Règles de gestion et logique applicative

### 7.1 Contenu

- Le contenu pédagogique est **la source de vérité** dans Education Core.
- SQLite ne doit pas contenir une copie éditoriale du contenu.
- L’application peut mettre en cache des métadonnées d’affichage, jamais remplacer le contenu officiel.
- Un contenu `DRAFT` doit être identifiable comme tel dans l’interface.
- Un module `ARCHIVED` ne doit plus proposer de nouvelle progression.
- Une leçon `PLANNED` est affichée comme indisponible, pas comme une leçon vide.

### 7.2 Session et reprise

- Une session enseignant peut être créée, mise en pause, reprise et fermée.
- La session principale et la session de chat doivent pouvoir partager le même contexte pédagogique sans dupliquer l’état.
- La dernière session active doit être proposée au redémarrage.
- La session doit être sauvegardée avant et après chaque interaction importante.
- Une session orpheline ou corrompue doit être gérée sans crash.
- Le changement de profil doit isoler les sessions par élève.

### 7.3 Progression

- La progression est calculée à partir des activités terminées et des tentatives.
- Une leçon peut être reprise à la dernière position.
- Un quiz terminé enregistre un résultat, même si l’élève quitte l’écran de résultat.
- Une réponse ouverte non revue ne doit pas faire baisser la note globale.
- La réinitialisation doit être confirmée et irréversible.

### 7.4 Correction

- Les questions fermées sont corrigées par le correcteur déterministe fourni.
- L’application ne doit pas réimplémenter la correction.
- Les réponses ouvertes sont stockées avec un statut de revue.
- Les réponses orales sont stockées sous forme de transcription et/ou d’audio local selon la décision produit.
- Le LLM ne reçoit jamais une réponse fermée pour la corriger.

### 7.5 Langue

- L’interface est en français pour le MVP.
- Les chaînes UI ne doivent pas être codées en dur dans les composables.
- Les contenus peuvent avoir une langue cible différente de la langue d’interface.
- Le kirundi ne doit pas être présenté comme disponible tant qu’un contenu validé et un modèle vocal ne sont pas fournis.
- Les messages d’erreur doivent être compréhensibles par un élève.

### 7.6 Permissions

- Seule la permission micro est nécessaire pour la dictée et le mot-clé « Mwalimu ».
- Le refus du micro ne doit pas bloquer l’écrit, la lecture, le bouton « Commencer » ou les quiz.
- Aucune permission réseau ne doit être demandée.
- Les permissions doivent être expliquées avant la demande.

### 7.7 Activation par « Mwalimu »

- L’écoute du mot-clé ne doit être active que lorsque l’écran principal est visible et que l’utilisateur a accepté le micro.
- Un indicateur visuel permanent doit montrer que le micro écoute.
- L’application ne doit pas conserver l’audio du mot-clé.
- Le bouton **Commencer** doit toujours rester disponible, même si le mot-clé est activé.
- Si le moteur vocal ne fournit pas de détection de mot-clé, l’application utilise une écoute courte à la demande ou le bouton, sans promettre un réveil permanent.
- Le faux positif et le faux négatif doivent être gérés : l’élève peut toujours relancer manuellement.
- Le mot-clé ne doit pas être confondu avec une réponse d’exercice ou une question du chat.

### 7.8 Concurrence et cycle de vie

- Une seule lecture audio à la fois.
- Arrêter le TTS lors d’un changement d’écran ou d’une perte de focus.
- Arrêter l’écoute du mot-clé lorsque l’application passe en arrière-plan.
- Annuler les générations en cours lors d’une sortie d’écran si le contrat le permet.
- Ne pas lancer deux requêtes enseignant simultanément pour la même session.
- Restaurer l’état après rotation ou mort du processus.

---

## 8. Architecture applicative cible

### 8.1 Principe

L’architecture recommandée est une architecture **offline-first**, en couches, avec dépendance vers les contrats des moteurs et non vers leurs implémentations.

```text
UI Compose
   ↓
ViewModel / état d’écran
   ↓
Cas d’utilisation applicatifs
   ↓
Dépôts applicatifs
   ├── EducationCore (API publique)
   ├── MwalimuOrchestrator (façade)
   ├── VoiceController / Voice API
   ├── AvatarController / assets enseignant
   └── SQLite / Room
```

### 8.2 Organisation recommandée

L’équipe peut utiliser des packages ou des modules Gradle séparés. Une séparation minimale est attendue :

- `ui` : écrans, composants, thème, navigation.
- `presentation` : ViewModels, états UI, événements UI.
- `domain` : modèles d’écran, cas d’utilisation, règles applicatives.
- `data` : base locale, dépôts, migrations, préférences.
- `integration` : adaptateurs vers Education Core, Orchestrateur, voix, avatar et AI Engine.

L’équipe peut créer de nouveaux modules Gradle côté application, mais ne doit pas modifier les modules moteurs.

### 8.3 Navigation

Navigation principale recommandée :

- **Enseignant** : écran d’ouverture avec avatar, mot-clé « Mwalimu », bouton « Commencer », cours vocal et sous-titres.
- **Chat** : conversation écrite et vocale.
- **Programme** : tous les cours de la classe et la progression.
- **Évaluation** : quiz, évaluations et résultats.
- **Paramètres** : bouton engrenage dans la barre supérieure, pas un onglet principal.

La barre de navigation inférieure comporte donc quatre destinations. Le bouton **Paramètres** est accessible depuis la barre supérieure de chaque écran principal. Les écrans Cours, Quiz et Résultats peuvent être des destinations plein écran ou des feuilles modales. Le choix doit rester cohérent et accessible.

L’écran **Enseignant** est la destination d’ouverture par défaut. Il ne doit pas être un simple tableau de bord : l’avatar, la voix et les sous-titres sont au centre de l’expérience.

### 8.4 État et erreurs

- Chaque écran expose un état immutable : chargement, contenu, vide, erreur.
- Les erreurs métier des moteurs doivent être mappées vers des messages utilisateur.
- Les erreurs techniques doivent être journalisées localement, sans données personnelles.
- Les messages doivent proposer une action : réessayer, revenir, continuer en texte.

### 8.5 Injection de dépendances

- Utiliser une injection explicite ou une bibliothèque (Hilt/Koin) selon la préférence de l’équipe.
- Les implémentations des moteurs ne doivent pas être instanciées dans les composables.
- Les dépendances doivent être remplaçables par des doubles de test.
- Les versions des moteurs doivent être centralisées.

### 8.6 Threading

- Les accès base, fichiers et moteurs doivent être hors du thread principal.
- Utiliser des coroutines et des flows.
- Les opérations longues doivent être annulables.
- Les écritures locales doivent être transactionnelles.

---

## 9. Interfaces avec les moteurs

### 9.1 Education Core

L’application consomme l’API publique `EducationCore` :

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

Règles :

- Lire le contenu uniquement via cette API.
- Gérer explicitement `Available`, `Planned`, `Missing`, `Invalid`, `NotAvailable`.
- Ne pas lire les fichiers internes du module.
- Ne pas recopier le contenu dans SQLite.
- Afficher les statuts et la provenance.

### 9.2 Orchestrateur

L’application consomme la façade `MwalimuOrchestrator` :

```kotlin
interface MwalimuOrchestrator {
    val conversation: ConversationApi
    val learning: LearningApi
    val exercises: ExerciseApi
    val sessions: SessionApi
    val blackboard: BlackboardApi
    fun events(): Flow<OrchestratorEvent>
}
```

Utilisations attendues :

- créer, reprendre, mettre en pause et fermer une session ;
- démarrer une leçon ;
- démarrer un exercice ;
- soumettre une réponse fermée ;
- demander une explication, un indice ou une simplification ;
- lire l’état du tableau et les actions déclaratives ;
- écouter les événements pour mettre à jour l’UI.

Règles :

- Ne pas appeler directement le moteur IA pour le parcours pédagogique.
- Ne pas recalculer la décision pédagogique.
- Ne pas modifier les snapshots de session à la main.
- Utiliser les adaptateurs fournis pour la persistance si disponibles.

### 9.3 AI Engine

- L’application ne doit pas appeler llama.cpp ou Qwen directement.
- L’AI Engine est utilisé par l’Orchestrateur via `AiEnginePort`.
- L’application peut afficher l’état du modèle et déclencher son installation via l’API fournie.
- L’application ne doit pas construire de prompt pédagogique.
- Le LLM ne reçoit jamais l’audio brut.
- Le LLM ne corrige jamais une réponse fermée.

### 9.4 Moteur vocal

L’application consomme l’API fournie :

- `SpeechRecognizerEngine` pour le STT ;
- `SpeechSynthesizer` pour le TTS ;
- ou la façade `VoiceController` fournie par `:voice:android`.

Règles :

- L’audio reste local et en mémoire.
- Aucun fichier audio temporaire ne doit être créé sans nécessité.
- Le TTS doit pouvoir être arrêté à tout moment.
- Une erreur de voix ne doit pas bloquer le texte.
- Le micro doit être demandé avec explication et pouvoir être refusé.
- Le kirundi ne doit pas être présenté comme supporté si le modèle n’est pas fourni.
- Le mot-clé « Mwalimu » doit être détecté localement, sans réseau et sans conservation de l’audio.
- Si le moteur vocal ne fournit pas de détection de mot-clé, l’application doit utiliser une écoute courte à la demande ou le bouton **Commencer**. Un réveil permanent ne doit pas être promis sans validation technique et sans mesure de batterie.
- L’avatar doit refléter les états du moteur vocal : écoute, réflexion, parole, erreur.

### 9.5 Avatar enseignant

L’avatar est un composant d’interface, pas un moteur pédagogique.

Règles :

- L’avatar ne décide pas du contenu ni du parcours.
- L’avatar affiche des états pilotés par l’application : veille, écoute, réflexion, parole, erreur.
- L’animation de parole doit pouvoir être désactivée sans perdre le son ni les sous-titres.
- Les assets doivent être légers, compressés et adaptés aux appareils 4 Go.
- L’avatar et sa voix doivent être cohérents : un avatar masculin avec une voix masculine, un avatar féminin avec une voix féminine, ou une combinaison explicitement choisie.
- Les droits d’utilisation des illustrations, animations et voix doivent être documentés.

### 9.6 Ce que l’équipe moteurs doit livrer

L’équipe application a besoin de :

- modules Gradle/AAR ou coordonnées Maven internes ;
- documentation des API et des erreurs ;
- exemples d’intégration ;
- doubles de test ;
- jeu de données de démonstration ;
- versions sémantiques et changelog ;
- modèles et assets avec hash ;
- voix d’enseignant masculin/féminin, avec licences ;
- API ou procédure de détection du mot-clé « Mwalimu » ;
- événements ou timings permettant de synchroniser la parole et les sous-titres ;
- notices de licences ;
- limites connues ;
- budgets de performance ;
- procédure d’installation/réparation des modèles ;
- support pour les questions de contrat.

### 9.7 Ce que l’équipe application doit livrer à l’équipe moteurs

- Retours d’intégration reproductibles.
- Logs applicatifs sans données personnelles.
- Scénarios de test qui échouent.
- Mesures de performance sur appareil.
- Confirmation que les contrats sont utilisés sans contournement.
- Rapport de release.

---

## 10. Base de données et stockage

### 10.1 Principes

1. Le contenu pédagogique reste dans Education Core, pas dans SQLite.
2. SQLite stocke l’état local de l’application et de l’élève.
3. Toute écriture importante doit être transactionnelle.
4. Les migrations doivent être versionnées et testées.
5. Les données doivent survivre aux mises à jour de l’application.
6. Aucune donnée ne doit être envoyée à un serveur.
7. Les données personnelles doivent être minimisées.

### 10.2 Tables minimales

#### `student_profile`

| Colonne | Type | Rôle |
|---|---|---|
| `id` | TEXT PK | Identifiant local |
| `name` | TEXT | Prénom ou pseudonyme |
| `grade` | TEXT | Niveau |
| `language` | TEXT | Langue UI |
| `daily_goal_minutes` | INTEGER | Objectif quotidien |
| `teacher_avatar` | TEXT | `TEACHER_MALE` ou `TEACHER_FEMALE` |
| `teacher_voice` | TEXT | Identifiant de voix |
| `wake_word_enabled` | INTEGER | 0/1 pour « Mwalimu » |
| `pin_hash` | TEXT NULL | PIN haché, jamais en clair |
| `created_at` | INTEGER | Date de création |
| `updated_at` | INTEGER | Dernière modification |

#### `lesson_progress`

| Colonne | Type | Rôle |
|---|---|---|
| `lesson_id` | TEXT PK | Identifiant de leçon |
| `module_id` | TEXT | Module |
| `status` | TEXT | `NOT_STARTED`, `IN_PROGRESS`, `COMPLETED` |
| `progress_percent` | INTEGER | 0 à 100 |
| `last_position` | TEXT NULL | Dernière section/segment |
| `seconds_spent` | INTEGER | Temps passé |
| `last_accessed_at` | INTEGER | Dernier accès |
| `completed_at` | INTEGER NULL | Date de fin |

#### `quiz_attempt`

| Colonne | Type | Rôle |
|---|---|---|
| `id` | INTEGER PK | Identifiant |
| `lesson_id` | TEXT | Leçon |
| `module_id` | TEXT | Module |
| `exercise_id` | TEXT | Exercice |
| `attempt_no` | INTEGER | Numéro de tentative |
| `selected_choice_ids` | TEXT | JSON ou CSV |
| `answer_text` | TEXT NULL | Réponse ouverte |
| `is_correct` | INTEGER NULL | NULL si revue humaine |
| `score` | INTEGER | Points obtenus |
| `max_score` | INTEGER | Points possibles |
| `review_status` | TEXT | `NOT_REQUIRED`, `PENDING`, `REVIEWED` |
| `created_at` | INTEGER | Date |

#### `quiz_session`

| Colonne | Type | Rôle |
|---|---|---|
| `id` | INTEGER PK | Session de quiz |
| `lesson_id` | TEXT | Leçon |
| `started_at` | INTEGER | Début |
| `completed_at` | INTEGER NULL | Fin |
| `score` | INTEGER | Score |
| `total` | INTEGER | Total |
| `status` | TEXT | `IN_PROGRESS`, `COMPLETED`, `ABANDONED` |

#### `study_session`

| Colonne | Type | Rôle |
|---|---|---|
| `id` | INTEGER PK | Identifiant |
| `lesson_id` | TEXT NULL | Leçon associée |
| `started_at` | INTEGER | Début |
| `ended_at` | INTEGER | Fin |
| `minutes` | INTEGER | Durée |
| `source` | TEXT | `COURSE`, `CHAT`, `QUIZ` |

#### `orchestrator_session`

Table nécessaire pour la persistance de session de l’Orchestrateur si l’adaptateur fourni utilise SQLite :

| Colonne | Type | Rôle |
|---|---|---|
| `session_id` | TEXT PK | Session |
| `student_id` | TEXT | Élève |
| `status` | TEXT | `ACTIVE`, `PAUSED`, `CLOSED` |
| `updated_at` | INTEGER | Mise à jour |
| `last_interaction_at` | INTEGER | Dernière interaction |
| `payload` | TEXT | Snapshot sérialisé fourni par l’Orchestrateur |

#### `chat_message`

Transcript d’interface du chat. Les messages peuvent être lus depuis l’Orchestrateur ; cette table sert de cache d’affichage et de reprise.

| Colonne | Type | Rôle |
|---|---|---|
| `id` | INTEGER PK | Identifiant |
| `session_id` | TEXT | Session associée |
| `role` | TEXT | `STUDENT`, `TEACHER`, `SYSTEM` |
| `text` | TEXT | Texte affiché |
| `source_refs` | TEXT NULL | Références de sources |
| `created_at` | INTEGER | Date |

#### `settings`

| Colonne | Type | Rôle |
|---|---|---|
| `key` | TEXT PK | Clé |
| `value` | TEXT | Valeur |
| `updated_at` | INTEGER | Mise à jour |

#### `content_install` (optionnel MVP)

| Colonne | Type | Rôle |
|---|---|---|
| `module_id` | TEXT PK | Module |
| `version` | TEXT | Version |
| `status` | TEXT | `INSTALLED`, `MISSING`, `INVALID` |
| `path` | TEXT NULL | Chemin local |
| `checksum` | TEXT NULL | SHA-256 |
| `installed_at` | INTEGER | Date |

#### `app_event`

Table de diagnostic local, sans données personnelles :

| Colonne | Type | Rôle |
|---|---|---|
| `id` | INTEGER PK | Identifiant |
| `type` | TEXT | Type d’événement |
| `message` | TEXT | Message technique |
| `created_at` | INTEGER | Date |

### 10.3 Index

- `quiz_attempt(lesson_id, created_at DESC)`
- `quiz_attempt(exercise_id, created_at DESC)`
- `lesson_progress(module_id, last_accessed_at DESC)`
- `study_session(started_at DESC)`
- `orchestrator_session(student_id, last_interaction_at DESC)`
- `chat_message(session_id, created_at ASC)`

### 10.4 Migrations

- Versionner la base avec `SQLiteOpenHelper` ou Room.
- Chaque migration doit être testée avec une base de version précédente.
- Ne jamais supprimer une progression sans confirmation.
- Prévoir une migration depuis la maquette si des données de test doivent être conservées ; mapper l’ancienne source `TUTOR` vers `CHAT`.
- Documenter la procédure de récupération en cas de migration échouée.

### 10.5 Sauvegarde et réinitialisation

- Export local optionnel des données d’apprentissage (JSON).
- Réinitialisation avec confirmation explicite.
- Suppression des données de session, progression, quiz et réglages selon le choix.
- Aucune sauvegarde cloud.

---

## 11. Exigences non fonctionnelles

| ID | Exigence | Cible | Vérification |
|---|---|---|---|
| N-01 | Hors ligne | 100 % des fonctions principales | Test avion + aucun réseau |
| N-02 | Permission réseau | Aucune permission `INTERNET` | Manifest + analyse APK |
| N-03 | Appareil cible | Android 9+ / API 28+ | Test émulateur et appareil |
| N-04 | RAM | Utilisable sur 4 Go | Mesure mémoire |
| N-05 | Stockage | Afficher l’espace nécessaire ; prévoir ~3 Go pour l’APK et les modèles | Test installation |
| N-06 | Démarrage | < 10 s sur appareil cible, hors première installation des modèles | Mesure |
| N-07 | Fluidité | 60 fps perçu sur les écrans principaux | Test manuel / profilage |
| N-08 | Accessibilité | TalkBack, contraste, tailles de texte, cibles tactiles | Audit |
| N-09 | Internationalisation | Chaînes françaises externalisées | Revue de code |
| N-10 | Sécurité | PIN haché, données locales, pas de secret en clair | Revue |
| N-11 | Fiabilité | Reprise après mort du processus | Test |
| N-12 | Compatibilité | arm64-v8a et x86_64 pour test | Build + test |
| N-13 | Maintenabilité | Couches séparées, tests, documentation | Revue |
| N-14 | Licences | Notices OSS et modèles | Revue juridique |
| N-15 | Confidentialité | Aucune télémétrie réseau | Analyse APK |
| N-16 | Avatar | Avatar fluide, non bloquant, avec états visibles | Test + profilage |
| N-17 | Mot-clé « Mwalimu » | Détection locale, indicateur visible, bouton de secours | Test micro + test sans micro |
| N-18 | Sous-titres | Toujours disponibles pour la parole de l’enseignant | Audit accessibilité |
| N-19 | Batterie | Écoute du mot-clé limitée à l’écran actif | Mesure batterie |

### 11.1 Performance

- Le chargement d’une leçon doit être perçu instantanément après le chargement initial.
- Le TTS doit démarrer en moins de 2 secondes après « Mwalimu » ou l’appui sur « Commencer » sur l’appareil cible.
- Le STT doit rendre la main en moins de 10 secondes pour une question courte.
- L’enseignant doit afficher un état d’attente dès que la génération dépasse 500 ms.
- L’animation de l’avatar ne doit pas bloquer le TTS ni les sous-titres.
- Les écritures SQLite ne doivent pas bloquer l’UI.

### 11.2 Accessibilité

- Chaque bouton doit avoir un libellé accessible.
- Les sous-titres doivent rester lisibles avec une taille de police augmentée.
- Les couleurs ne doivent pas être le seul moyen d’indiquer un état.
- Les contrôles audio doivent être utilisables sans audio.
- Les sous-titres doivent être activés par défaut et ne jamais dépendre uniquement de l’avatar.
- Les états de l’avatar (écoute, réflexion, parole) doivent aussi être indiqués par un texte ou une icône.
- Les messages d’erreur doivent être annoncés par TalkBack.
- Les cibles tactiles doivent respecter une taille minimale de 48 dp.

### 11.3 Sécurité et confidentialité

- Aucune donnée personnelle envoyée sur Internet.
- Aucun analytics réseau.
- Les logs locaux ne doivent pas contenir de réponses d’élève en clair.
- Le PIN est stocké sous forme de hash avec sel.
- Les exports doivent être explicitement déclenchés.
- L’audio du mot-clé « Mwalimu » n’est jamais conservé.
- Les réponses ouvertes et les transcriptions doivent être protégées comme des données locales sensibles.
- Les licences GPL des composants vocaux et les licences des avatars doivent être respectées.

---

## 12. Design et expérience utilisateur

### 12.1 Principes

- **Présence enseignante** : l’avatar est le point d’entrée et le fil conducteur de l’expérience.
- **Audio-first** : l’élève peut écouter avant de lire.
- **Texte toujours disponible** : aucune information critique uniquement en audio ; les sous-titres sont la règle.
- **Déclenchement simple** : « Mwalimu » ou « Commencer », jamais les deux obligatoires.
- **Progression visible** : l’élève sait où il en est dans le programme.
- **Erreurs non culpabilisantes** : messages courts, actionnables.
- **Français simple** : phrases courtes, vocabulaire contrôlé.
- **Continuité** : reprise après interruption.
- **Statut du contenu visible** : `DRAFT`, `RECONSTRUCTED`, `VALIDATED`.

### 12.2 Écrans attendus

| Écran | Priorité MVP |
|---|---|
| Splash / initialisation | Obligatoire |
| Onboarding / profil / choix de l’enseignant | Obligatoire |
| Enseignant / Cours vocal (écran principal) | Obligatoire |
| Chat | Obligatoire |
| Programme de la classe | Obligatoire |
| Évaluation / Quiz | Obligatoire |
| Résultats | Obligatoire |
| Progression détaillée (depuis Programme) | Obligatoire |
| Paramètres / profil | Obligatoire |
| Stockage / modèles | Obligatoire |
| À propos / licences | Obligatoire |
| Aide / accessibilité | Souhaitable |
| Mode enseignant / classe | Hors MVP |

### 12.3 Composants UI

- Avatar enseignant avec états veille, écoute, réflexion, parole et erreur.
- Carte de leçon avec matière, niveau, durée et statut.
- Barre de progression.
- Lecteur audio avec sous-titres.
- Bulle de conversation avec source.
- Carte de question et choix.
- Feedback correct/incorrect.
- Badge de statut de contenu.
- Indicateur de session, de micro et de modèle.
- Bouton « Commencer » et indicateur du mot-clé « Mwalimu ».
- Dialogue de confirmation.
- État vide et état d’erreur.

### 12.4 Maquette de référence

La maquette actuelle peut servir de référence pour :

- les parcours Cours / Chat / Programme / Évaluation ;
- l’intégration TTS/STT ;
- la correction déterministe ;
- la reprise de session ;
- les visuels et le ton ;
- l’idée d’un avatar enseignant, à reconstruire proprement.

Elle ne doit pas être reprise telle quelle pour :

- la base de données de production ;
- la gestion multi-profils ;
- les chaînes codées en dur ;
- les écrans inutilisés ;
- le repli vers un contenu d'une autre matière : l'application n'affiche que les modules 7e entrepreneuriat et français ;
- la gestion d’erreur et d’accessibilité ;
- la stratégie de contenu et de mise à jour ;
- la sécurité et les licences.

---

## 13. Contenu et provenance

- Le contenu est fourni par Education Core.
- L’application ne crée pas de leçon.
- L’application ne modifie pas les statuts de validation.
- L’application affiche les statuts et les mentions de provenance.
- Un contenu `DRAFT` doit être présenté comme un contenu de travail.
- Un contenu `RECONSTRUCTED` doit être distingué d’un contenu officiel.
- Un contenu `VALIDATED` ou `PUBLISHED` peut être présenté comme validé selon les règles du produit.
- Les documents sources IFADEM/APPRENDRE ne doivent pas être embarqués sans droits vérifiés.
- Les ressources manquantes doivent être signalées, pas remplacées silencieusement.
- Les questions ouvertes doivent rester en revue humaine.

---

## 14. Tests et recette

### 14.1 Niveaux de test

| Niveau | Contenu |
|---|---|
| Unitaires | ViewModels, cas d’utilisation, calculs de progression, mapping d’erreurs |
| Intégration | Education Core + dépôts + base locale + Orchestrateur |
| UI | Compose tests, navigation, états, accessibilité |
| Instrumentés | Micro, STT, TTS, mot-clé « Mwalimu », avatar, base SQLite, permissions, cycle de vie |
| Appareil | Installation, stockage, performance, batterie, crash |
| Recette métier | Parcours élève complet |

### 14.2 Scénarios d’acceptation

#### Scénario A — Première utilisation hors ligne

- L’appareil est en mode avion.
- L’application démarre.
- Le profil est créé et l’enseignant est choisi.
- Le programme de la classe charge les cours disponibles.
- L’élève arrive sur l’écran principal avec l’avatar.
- Il appuie sur « Commencer » ou dit « Mwalimu ».
- L’enseignant parle et les sous-titres s’affichent, ou le mode texte est proposé.

#### Scénario B — Déclenchement par « Mwalimu »

- L’élève est sur l’écran principal.
- Le micro est autorisé et l’indicateur d’écoute est visible.
- L’élève prononce « Mwalimu ».
- L’avatar passe en écoute puis en parole.
- La session démarre et les sous-titres s’affichent.
- Si le mot n’est pas reconnu, l’élève peut appuyer sur « Commencer ».

#### Scénario C — Déclenchement par bouton

- Le micro est refusé ou indisponible.
- L’élève appuie sur « Commencer ».
- L’enseignant démarre normalement.
- Le mode vocal reste optionnel.

#### Scénario D — Reprise après redémarrage

- L’élève commence une leçon.
- Il quitte l’application.
- Il redémarre le téléphone.
- Il rouvre l’application.
- La leçon reprend à la dernière position.
- La session enseignant précédente est proposée.

#### Scénario E — Chat

- L’élève ouvre l’onglet Chat.
- Il écrit une question.
- L’enseignant répond avec une source.
- La conversation est conservée après redémarrage.
- Une question hors contenu affiche un fallback.

#### Scénario F — Programme

- L’élève ouvre l’onglet Programme.
- Il voit tous les cours de sa classe.
- Il voit la progression de chaque cours.
- Il ouvre un cours et revient au programme sans perdre sa place.

#### Scénario G — Quiz fermé

- L’élève choisit une mauvaise réponse.
- L’application affiche « incorrect » et l’explication.
- L’élève choisit la bonne réponse.
- L’application affiche « correct ».
- La tentative est enregistrée.

#### Scénario H — Réponse ouverte

- L’élève écrit une réponse.
- L’application l’enregistre.
- L’application affiche « en attente de revue ».
- L’application ne l’affiche jamais comme fausse.

#### Scénario I — Panne micro

- L’élève refuse la permission micro.
- L’application explique.
- L’élève peut écrire sa question ou appuyer sur « Commencer ».
- L’enseignant répond normalement en texte.

#### Scénario J — Panne TTS ou avatar

- Le TTS ou l’avatar échoue.
- L’application affiche un message.
- Le texte de la leçon reste lisible.
- La progression continue.

#### Scénario K — Contenu absent

- Un cours est absent.
- L’application affiche un état vide dans le Programme.
- Aucun contenu de démonstration n’est présenté comme officiel.

### 14.3 Appareils de test

- Au moins un téléphone physique **arm64-v8a** avec 4 Go de RAM.
- Un émulateur **x86_64** pour les tests rapides.
- Android 9 minimum.
- Tester le stockage faible et la rotation.
- Tester le mode avion et le refus des permissions.

### 14.4 Definition of Done

Une fonctionnalité est terminée lorsque :

- le code est revu ;
- les tests unitaires et UI passent ;
- les états d’erreur sont gérés ;
- les états de l’avatar et du micro sont gérés ;
- l’accessibilité de base est vérifiée, notamment les sous-titres ;
- la documentation est à jour ;
- aucun contournement des moteurs n’est introduit ;
- le parcours est testé sur appareil ou émulateur ;
- les données persistent correctement.

---

## 15. Livrables

### 15.1 Livrables de l’équipe application

- Code source de l’application.
- APK debug et AAB release.
- Design system et composants, y compris l’avatar enseignant.
- Intégration des assets d’avatar et des voix fournies, avec états d’animation.
- Schéma de base de données et migrations.
- Tests unitaires, intégration, UI et instrumentés, dont les tests du mot-clé « Mwalimu ».
- Rapport de tests et de performance.
- Documentation d’architecture applicative.
- Guide d’installation et de build.
- Notes de version.
- Liste des licences open source.
- Politique de confidentialité.
- Rapport de recette sur appareil.
- Journal des décisions techniques.

### 15.2 Livrables de l’équipe moteurs

- Modules et artefacts versionnés.
- API docs et contrats.
- Adaptateurs de référence.
- Doubles de test.
- Contenu de démonstration.
- Modèles IA/voix et assets avec hash.
- Guide d’intégration.
- Limites connues.
- Licences et notices.
- Support pour les changements de contrat.

---

## 16. Planning indicatif

| Jalon | Durée | Contenu | Critère de sortie |
|---|---|---|---|
| M0 — Cadrage | 1 semaine | Ateliers, contrats, environnements, backlog | Périmètre validé |
| M1 — Socle | 2 semaines | Design system, navigation, onboarding, choix de l’enseignant, base locale | App démarre et navigue |
| M2 — Enseignant et programme | 3 semaines | Education Core, avatar, cours vocal, sous-titres, programme | Cours suivi en audio/texte et programme visible |
| M3 — Chat et voix | 3 semaines | Orchestrateur, sessions, STT/TTS, mot-clé « Mwalimu » | Question écrite/vocale et déclenchement vocal traités |
| M4 — Évaluation et progression | 2 semaines | Exercices, correction, résultats, progression | Quiz et progression persistants |
| M5 — Durcissement | 2 semaines | Performance, accessibilité, tests, release | Recette et APK/AAB |

Les durées sont indicatives et doivent être recalées après l’atelier de cadrage.

---

## 17. Risques et mitigations

| Risque | Impact | Mitigation |
|---|---|---|
| Contrats moteurs instables | Blocage de l’équipe application | Geler les contrats MVP, versionner, fournir des doubles |
| Modèles trop lourds | Installation lente, stockage insuffisant | Afficher l’espace requis, proposer installation/réparation |
| Performance sur 4 Go | UI lente, OOM | Mesurer tôt, limiter les copies, tests appareil |
| Mot-clé « Mwalimu » peu fiable | L’élève ne peut pas démarrer | Bouton « Commencer » toujours disponible, seuil réglable, tests micro |
| Écoute permanente et batterie | Consommation excessive, méfiance | Écoute limitée à l’écran actif, indicateur visible, arrêt en arrière-plan |
| Avatar trop lourd | Démarrage lent, animation saccadée | Assets compressés, animation non bloquante, budget mémoire |
| Licences vocales | Blocage de distribution | Audit juridique, notices, alternatives |
| Droits des PDF sources | Blocage de contenu | Ne pas embarquer, documenter les droits |
| Contenu non validé | Risque pédagogique | Statut visible, revue enseignante, pas de publication |
| Périmètre qui dérive | Retard | Backlog MVP strict, hors-scope explicite |
| Absence d’appareil physique | Bugs non détectés | Acheter/prêter un Nokia C32 ou équivalent |
| Base de données corrompue | Perte de progression | Migrations testées, export local, logs |
| Confusion maquette/production | Dette technique | Repartir d’une base propre, documenter les écarts |

---

## 18. Gouvernance

- Réunion hebdomadaire de suivi.
- Revue de contrat avant toute dépendance nouvelle.
- Journal des décisions dans `docs/adr/` ou équivalent.
- Un ticket par exigence ou écran.
- Aucune modification des modules moteurs sans accord.
- Les changements de contrat sont versionnés et annoncés.
- Les contenus restent `DRAFT` tant qu’ils ne sont pas validés.
- Les releases sont taguées et documentées.

### 18.1 Definition of Ready

Une tâche est prête lorsque :

- l’exigence est décrite ;
- les maquettes existent ;
- les contrats moteurs nécessaires sont disponibles ;
- les critères d’acceptation sont définis ;
- les données de test existent.

### 18.2 Definition of Done

Voir section 14.4.

---

## 19. Questions ouvertes à trancher

1. L’application de production repart-elle d’un `:app` propre ou refactorise-t-elle la maquette ?
2. Combien de profils élève sont supportés ?
3. Le PIN est-il obligatoire ou optionnel ?
4. Le mode enseignant/parent est-il dans le MVP ?
5. La mise à jour du contenu se fait-elle par assets ou par paquets `.mwmodule` ?
6. Le kirundi est-il prévu dans la même release ou plus tard ?
7. Les réponses orales sont-elles stockées en audio, en transcription, ou les deux ?
8. Quels appareils physiques sont disponibles pour la recette ?
9. Qui signe les APK/AAB et avec quelle clé ?
10. Quelle est la politique de conservation et d’export des données ?
11. Les modèles IA/voix sont-ils livrés dans l’APK ou installés au premier lancement ?
12. Quels sont les budgets exacts de taille, de mémoire et de démarrage ?
13. Quel style d’avatar est retenu : illustration 2D, avatar animé, modèle 3D ou personnage simple ?
14. Les avatars masculin et féminin ont-ils des voix distinctes fournies par le moteur vocal ?
15. Le mot-clé « Mwalimu » fonctionne-t-il uniquement sur l’écran principal ou en arrière-plan ?
16. Quel seuil de faux positif/faux négatif est acceptable pour le mot-clé ?
17. Le chat et l’écran principal partagent-ils la même session pédagogique ?
18. Le bouton Paramètres est-il accessible sans PIN ou protégé par défaut ?
19. L’avatar doit-il être animé en continu ou seulement pendant la parole ?
20. Que doit afficher l’écran principal si l’avatar ou la voix est indisponible ?

---

## 20. Annexes

### 20.1 Inventaire des écrans

| ID | Écran | MVP | Dépendances |
|---|---|---|---|
| S-00 | Splash / initialisation | Oui | DB, Education Core, modèles |
| S-01 | Onboarding / profil / choix de l’enseignant | Oui | DB, préférences, assets avatar |
| S-02 | Enseignant / Cours vocal | Oui | Education Core, TTS, STT, Orchestrateur, avatar |
| S-03 | Chat | Oui | Orchestrateur, STT/TTS |
| S-04 | Programme de la classe | Oui | Education Core, progression |
| S-05 | Évaluation / Quiz | Oui | Education Core, Orchestrateur |
| S-06 | Résultats | Oui | DB, Orchestrateur |
| S-07 | Progression détaillée | Oui | DB |
| S-08 | Paramètres / profil | Oui | DB, préférences |
| S-09 | Stockage / modèles | Oui | moteurs, filesystem |
| S-10 | À propos / licences | Oui | statique |
| S-11 | Aide / accessibilité | Souhaitable | statique |
| S-12 | Mode enseignant / classe | Non | hors MVP |

### 20.2 Mapping des statuts

| Statut | Affichage | Action |
|---|---|---|
| `DRAFT` | « Contenu de travail » | Consultation possible, pas de présentation officielle |
| `REVIEW` | « En revue » | Consultation possible |
| `VALIDATED` | « Validé » | Consultation normale |
| `PUBLISHED` | « Disponible » | Consultation normale |
| `ARCHIVED` | « Archivé » | Pas de nouvelle progression |
| `PLANNED` | « À venir » | Pas de fichier de leçon |
| `MISSING` | « Indisponible » | Pas de substitution silencieuse |

### 20.3 Mapping des erreurs

| Erreur moteur | Message UI | Action |
|---|---|---|
| Contenu absent | « Ce cours n’est pas disponible. » | Retour au programme |
| Contenu invalide | « Le contenu doit être vérifié. » | Signaler, ne pas afficher |
| Source insuffisante | « Je n’ai pas trouvé cette information dans la leçon. » | Proposer reformulation |
| Micro refusé | « Le micro est désactivé. Tu peux écrire ou appuyer sur Commencer. » | Ouvrir le clavier |
| Mot-clé non reconnu | « Je n’ai pas entendu “Mwalimu”. Tu peux appuyer sur Commencer. » | Bouton Commencer |
| TTS indisponible | « La voix n’est pas disponible. Le texte reste accessible. » | Mode texte |
| Avatar indisponible | « L’enseignant visuel n’est pas disponible. Le cours reste accessible en texte. » | Mode texte |
| Stockage insuffisant | « Il manque de l’espace pour installer les modèles. » | Gérer le stockage |
| Session expirée | « La session a été interrompue. » | Reprendre |
| Erreur inconnue | « Une erreur est survenue. » | Réessayer |

### 20.4 Checklist de handover moteurs → application

- [ ] Versions des modules et SHA des artefacts.
- [ ] API docs à jour.
- [ ] Exemples d’appel.
- [ ] Doubles de test.
- [ ] Jeu de données de démonstration.
- [ ] Modèles et hash.
- [ ] Voix d’enseignant masculin/féminin, avec licences.
- [ ] API ou procédure de détection du mot-clé « Mwalimu ».
- [ ] Événements de synchronisation parole / sous-titres.
- [ ] Procédure d’installation.
- [ ] Limites connues.
- [ ] Licences et notices.
- [ ] Budgets de performance.
- [ ] Canal de support.
- [ ] Procédure de changement de contrat.

### 20.5 Glossaire

- **Education Core** : noyau éducatif hors ligne, source de vérité du contenu.
- **Orchestrateur** : façade qui pilote le parcours pédagogique, les sessions et la correction.
- **AI Engine** : moteur de génération locale, non décisionnaire.
- **STT** : reconnaissance vocale.
- **TTS** : synthèse vocale.
- **Moteur vocal** : ensemble STT/TTS.
- **Avatar enseignant** : représentation visuelle de l’enseignant ou de l’enseignante à l’écran.
- **Mot-clé « Mwalimu »** : mot prononcé pour lancer la session avec l’enseignant.
- **Programme** : ensemble des cours de la classe et de leur progression.
- **Maquette** : application actuelle de test, non production.
- **MVP** : première version utilisable et testable.
- **DRAFT** : contenu de travail non validé.
- **RECONSTRUCTED** : contenu reconstruit à partir de sources, non officiel.

### 20.6 Références internes

- `API_REFERENCE.md`
- `ARCHITECTURE.md`
- `docs/EDUCATION_CORE_API.md`
- `docs/orchestrator/PHASE_2_CONTRACTS.md`
- `docs/orchestrator/PHASE_7_INTEGRATION.md`
- `docs/ai/AI_ENGINE_CONTRACT.md`
- `docs/voice/OFFLINE_VOICE.md`
- `docs/orchestrator/PHASE_8_MVP_FRENCH_LESSON.md`
- `schemas/`
- `tools/validate_content.py`

---

## 21. Conclusion

L’équipe application doit construire une application Android réelle, propre et testable, en s’appuyant sur les moteurs fournis. La maquette actuelle sert de référence fonctionnelle et visuelle, pas de base de production.

Le succès du MVP repose sur quatre conditions :

1. **Contrats moteurs stables** et documentés.
2. **Séparation stricte** entre application et moteurs.
3. **Expérience enseignant crédible** : avatar, voix, sous-titres et déclenchement « Mwalimu » ou « Commencer ».
4. **Recette sur appareil réel**, avec un parcours élève complet hors ligne.

Toute évolution qui touche à Education Core, à l’Orchestrateur, à l’AI Engine ou au moteur vocal doit être traitée par l’équipe moteurs, pas par l’équipe application.

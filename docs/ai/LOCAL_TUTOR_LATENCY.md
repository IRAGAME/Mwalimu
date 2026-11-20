# MWALIMU — latence du tuteur local

Statut : **mesure technique sur Waydroid x86_64, 8 novembre 2026**. Les
mesures ne remplacent pas un test sur le Nokia C32 arm64 ni une validation
pédagogique. Le contenu de la leçon reste `DRAFT` / `RECONSTRUCTED`.

## 1. Symptôme

Dans l'écran Tuteur, une question pouvait attendre jusqu'à une minute avant
l'affichage de la réponse. Le délai ne venait pas de l'interface ni du quiz :
il venait de la génération du modèle de langue embarqué.

## 2. Mesures

Environnement : Waydroid x86_64, 10 Go de RAM, 8 vCPU, moteur llama.cpp avec
4 threads, modèle chargé en CPU.

| Modèle / scénario | Prompt | Sortie | Durée |
| --- | ---: | ---: | ---: |
| Bonsai 2 2B Q2_0 | 722 tokens | 68 tokens | **229 407 ms** |
| Qwen 0.5B Q4_K_M, 1er prompt du banc | 540 tokens | 28 tokens | **27 497 ms** |
| Qwen 0.5B, 2e prompt | 549 tokens | 43 tokens | **8 581 ms** |
| Qwen 0.5B, 3e prompt | — | 14 tokens | **3 821 ms** |
| Qwen 0.5B, 4e prompt | — | 14 tokens | **3 229 ms** |
| Qwen 0.5B, production, question de cours | 782 tokens | 32 tokens | **17 772 ms** |
| Qwen 0.5B, question hors sujet | 849 tokens | 16 tokens | **81 156 ms** |

Le chargement du modèle Qwen prend environ 14 s après la copie du GGUF. Le
premier prompt est plus lent parce qu'il traite tout le contexte ; les prompts
suivants réutilisent le cache.

La question hors sujet a dépassé le délai de 30 s de l'Orchestrateur, mais
l'appel natif `LlamaModel.chat()` ne peut pas être interrompu : il a rendu la
main après 81 s. L'Orchestrateur a alors seulement pu appliquer son fallback
source. C'est ce comportement qui donnait l'impression d'une attente « jusqu'à
une minute ».

## 3. Causes

1. **Bonsai 2B Q2_0 est trop lent sur CPU** : environ 0,3 token/s sur le banc.
   Sa qualité de reformulation est meilleure, mais il n'est pas utilisable pour
   un tour interactif sur la cible 4 Go.
2. **Le premier prompt est coûteux** : le prompt de l'Orchestrateur contient
   les consignes, les preuves et l'historique. Qwen met 17 à 27 s au premier
   tour, même après chargement.
3. **Le timeout ne coupe pas le natif** : `withTimeoutOrNull` annule la
   coroutine, pas `llama.cpp`. Le fallback n'arrive qu'au retour du modèle.
4. **Deux tentatives possibles** : la configuration par défaut autorisait une
   relance après validation, ce qui pouvait doubler l'attente.
5. **Le TTS n'est pas la cause principale** : la synthèse et le chargement du
   modèle vocal ajoutent quelques secondes, mais le blocage d'une minute est
   dans la génération de texte.

## 4. Correctif retenu pour le MVP

Le tuteur répond désormais **directement depuis la leçon** pour les questions
de cours, sans charger le GGUF :

- `LessonAnswerer` reconnaît les notions de la leçon (déclarative,
  interrogative, exclamative, impérative, récapitulatif) et construit une
  réponse courte à partir des sections humanisées ;
- une question hors sujet reçoit immédiatement une réponse de cadrage qui
  rappelle le périmètre de la leçon ;
- `useOnDeviceAiForOpenQuestions = false` dans `MwalimuApp` empêche le
  préchargement du GGUF ;
- le moteur de l'Orchestrateur reste en place pour les tests et pour une
  réactivation ultérieure.

Résultat observé après reconstruction et installation :

- « Quels sont les types de phrases ? » : réponse immédiate, sans log
  `MwalimuOnDeviceAI` ;
- « Comment reconnaître une phrase interrogative ? » : réponse immédiate ;
- « Quel signe termine une phrase exclamative ? » : réponse immédiate ;
- « donne un exemple de phrase declarative » : réponse immédiate avec les
  exemples de la leçon ;
- « raconte-moi une histoire » : réponse de cadrage immédiate, sans génération.

Les mesures d'interface avec `uiautomator` donnaient 2 à 3 s, temps de capture
compris. Aucun log de génération locale n'apparaît pour ces questions.

## 5. Si l'on réactive le modèle

Pour réactiver les questions ouvertes :

1. passer `useOnDeviceAiForOpenQuestions` à `true` dans `MwalimuApp` ;
2. vérifier que le modèle Qwen est présent dans les assets ;
3. accepter un premier tour de 10 à 30 s, et davantage si l'appareil est
   sollicité ;
4. ne pas revenir à Bonsai par défaut sur 4 Go sans mesure sur téléphone réel ;
5. idéalement, ajouter une annulation native (`CancellationToken` ou
   `InferenceParameters.withTMaxPredictMs`) avant de réactiver.

La configuration actuelle conserve aussi :

- `maxEvidencePassages = 1` ;
- `maxEvidenceCharacters = 800` ;
- `reservedOutputTokens = 160` ;
- `maxValidationRetries = 0` ;
- `aiTimeoutMillis = 30_000`.

## 6. Limites

- Les réponses locales ne sont pas enregistrées comme tours de l'Orchestrateur ;
  elles ne sont donc pas restaurées dans l'historique de session au
  redémarrage.
- Le tuteur ne répond pas aux questions ouvertes hors leçon tant que le modèle
  reste désactivé.
- Les mesures ont été faites sur Waydroid x86_64, pas sur le Nokia C32 arm64.
- Le contenu de la leçon n'est pas encore validé par un enseignant.
- L'ancien historique de test peut encore afficher « réponse en texte brut » ;
  il provient de la version précédente et n'est plus produit.

# MWALIMU — Bonsai 2 2B sur Android

Statut : **Bonsai produit un français ancré dans les preuves et nettement plus
utile que Qwen 0.5B sur le vrai rôle du tuteur, mais sa latence CPU mesurée sur
Waydroid x86_64 est de 229 s pour 68 jetons (0,3 token/s). Il n'est donc pas
utilisable pour un tour interactif sur la cible 4 Go et n'est plus préchargé
par défaut. Le MVP répond de façon déterministe depuis la leçon ; voir
`docs/ai/LOCAL_TUTOR_LATENCY.md`. Bonsai reste un candidat de qualité pour un
appareil plus puissant ou après optimisation native.**

## 1. Rôle réel du moteur IA

Le moteur ne répond pas de mémoire. L'Education Core et l'Orchestrateur
fournissent une notion et ses preuves ; le modèle doit **reformuler et
expliquer** cette notion avec des mots plus simples, sans ajouter de pays, de
chiffres, de noms ou de faits absents.

Le premier banc Bonsai testait des questions ouvertes avec des extraits
raccourcis et sans le vrai prompt de l'Orchestrateur. Ce banc était trop
éloigné du rôle du tuteur : Bonsai comblait les trous avec ses connaissances
et inventait des faits. Il reste utile comme test de stress, mais il ne mesure
pas la valeur du modèle pour la reformulation ancrée.

Le banc correct utilise :

- `VersionedPromptBuilder`, donc les règles réelles « utilise uniquement les
  preuves », les budgets de phrases et l'interdiction d'inventer ;
- des extraits réels de `BI-G6-FRA-001` ;
- quatre tâches de reformulation : géographie, importance, menaces et actions
  de protection ;
- la sortie minimale `{"answer": "..."}`. Les citations sont ajoutées par
  `OnDeviceAiEngine` à partir des preuves réellement injectées : le modèle ne
  peut pas inventer d'identifiant.

## 2. Modèle

| Élément | Valeur |
| --- | --- |
| Modèle | Ternary Bonsai 2 2B |
| Fichier | `app/src/main/assets/models/Ternary-Bonsai-2-2B-Q2_0.gguf` |
| Quantification | `Q2_0` uniquement |
| Taille | 546 689 504 octets |
| SHA-256 | `c2893fa6f951daee8b7263d5f49b455e57989ef56417a22125b03566dc560650` |
| Contexte | 4 096 tokens |
| Sortie maximale | 384 tokens |
| Mode | non-thinking obligatoire |
| Licence | Apache License 2.0 |
| Source | <https://huggingface.co/prism-ml/Ternary-Bonsai-2-2B-gguf> |

Ne pas utiliser `PQ2_0` ni `PTQ1_0` : ces variantes exigent le fork PrismML
de llama.cpp. Le runtime vendorisé de MWALIMU ne les charge pas de façon
fiable. Le projecteur vision n'est pas nécessaire pour le tuteur textuel.

### Échantillonnage

| Paramètre | Valeur |
| --- | --- |
| Température | 0.7 |
| Top-P | 0.80 |
| Top-K | 20 |
| Repeat penalty | 1.0 |
| Repeat last N | 64 |
| Presence penalty | 1.5 |
| `enable_thinking` | `false` |

**Piège runtime vérifié le 7 novembre 2026 :** dans
`llama-android:6.0.0`, `withReasoningFormat(NONE)` combiné à
`withJsonSchema` provoque `Failed to initialize samplers: std::exception`.
Le moteur n'appelle donc pas `withReasoningFormat` ; il transmet uniquement
`withChatTemplateKwargs(mapOf("enable_thinking" to "false"))`. Cette variante
a produit une réponse JSON non vide sur Bonsai.

## 3. Sortie minimale et citations déterministes

Pour réduire la latence et empêcher les citations inventées, le moteur
embarqué ne demande plus au modèle le contrat JSON complet. Il utilise
`TutorDraftSchema.answerOnly` :

```json
{"answer": "reformulation en français"}
```

- `steps`, `citations`, `followUpQuestion` et `confidence` ne sont pas générés.
- `OnDeviceAiEngine` ajoute les citations à partir des identifiants de preuve
  réellement présents dans le prompt.
- Une question de suivi n'est ajoutée au schéma que si la décision
  pédagogique l'exige.
- Le parseur et le validateur reçoivent ensuite un `tutor-draft-v1` complet et
  vérifient que les citations résolvent bien les preuves.

Cette séparation est volontaire : le modèle reformule, l'Orchestrateur gère la
structure, les citations et la validation.

## 4. Sélection automatique

`OnDeviceModelSelector` reçoit la liste réelle des assets et la mémoire totale
de l'appareil :

1. **Bonsai** s'il est présent, que l'appareil n'est pas `lowRamDevice` et que
   `ActivityManager.MemoryInfo.totalMem >= 3 000 000 000` ;
2. sinon **Qwen** s'il est présent ;
3. sinon le seul GGUF disponible.

Un seul modèle est chargé en mémoire à la fois. `OnDeviceAiEngine` reçoit
l'ordre des candidats (Bonsai puis Qwen) et ne copie/charge que le premier qui
fonctionne. Si le chargement de Bonsai échoue, Qwen est essayé avant le
fallback source déterministe.

Sur un appareil 4 Go, Bonsai est donc choisi en priorité. Qwen reste le secours
pour les appareils faible RAM et les échecs de chargement. Ce choix privilégie
la qualité : Qwen est plus rapide mais ses réponses ancrées sont trop souvent
incomplètes, hors sujet ou mélangées à l'anglais.

## 5. Banc d'évaluation

### Commande

```bash
# Bonsai explicite
adb shell am instrument -w -r \
  -e runReformulationEvaluation true \
  -e modelId 'ternary-bonsai-2-2b-q2_0' \
  -e class 'bi.mwalimu.app.OnDeviceReformulationEvaluationTest#evaluatesSourceGroundedReformulation' \
  bi.mwalimu.app.test/androidx.test.runner.AndroidJUnitRunner

# Qwen explicite, même banc
adb shell am instrument -w -r \
  -e runReformulationEvaluation true \
  -e modelId 'qwen2.5-0.5b-instruct-q4_k_m' \
  -e class 'bi.mwalimu.app.OnDeviceReformulationEvaluationTest#evaluatesSourceGroundedReformulation' \
  bi.mwalimu.app.test/androidx.test.runner.AndroidJUnitRunner

adb logcat -s MwalimuReformEval MwalimuOnDeviceAI
```

Le test est opt-in. Il utilise le vrai prompt, les vrais extraits et le vrai
schéma de sortie. Il vérifie que la génération aboutit et que le JSON est
parsable ; la qualité factuelle doit encore être relue.

### Mesures du 7 novembre 2026 — Waydroid x86_64

Appareil : Waydroid x86_64, API 33, 4 threads, `ctx=4096`. Les latences
incluent la génération complète. La première mesure Bonsai inclut la copie du
GGUF dans `filesDir` et le chargement natif.

| Modèle | Prompt | Latence | Tokens sortie | JSON | Qualité observée |
| --- | --- | ---: | ---: | :---: | --- |
| Bonsai | quatre pays | 106,5 s | 43 | valide | nomme les quatre pays ; formulation maladroite mais ancrée |
| Bonsai | importance | 66,6 s | 32 | valide | pêche et poissons ; correct mais incomplet |
| Bonsai | menaces + érosion | 66,3 s | 54 | valide | plastique, eaux usées, produits chimiques, déforestation, érosion, surpêche |
| Bonsai | actions | 70,0 s | 39 | valide | déchets, eau, arbres ; une formulation mélange deux actions |
| Qwen | quatre pays | 18,9 s | 17 | valide | « four pays de l'île de Tanganyika » : faux et incomplet |
| Qwen | importance | 8,7 s | 60 | valide | pêche, agriculture, tourisme ; correct mais moins précis |
| Qwen | menaces + érosion | 5,2 s | 16 | valide | « érosion » seulement |
| Qwen | actions | 8,0 s | 42 | valide | actions vagues, pas les gestes de l'élève |

**Conclusion qualité :** Bonsai est le seul modèle qui reformule correctement
les quatre notions sans inventer de faits. Qwen reste plus rapide mais ne tient
pas la tâche. Le JSON est valide 4/4 pour les deux.

**Conclusion latence :** Bonsai reste lent sur Waydroid x86_64. La réduction de
la sortie de 100–160 tokens à 32–58 tokens n'a pas suffi à descendre sous la
cible de 30–45 s sur cet hôte ; le tour ancré complet mesure 65–81 s. La mesure
arm64 4 Go est indispensable avant de conclure : Waydroid n'est pas
représentatif des cœurs ARM, du throttling et de la mémoire réelle.

### Test de bout en bout du 7 novembre 2026 — Waydroid x86_64

`OnDeviceEndToEndTutorTest` utilise le vrai conteneur applicatif : Education
Core, retrieval, prompt, Bonsai, parseur et `ResponseValidator`. Il ne passe pas
par l'UI.

```bash
adb shell am instrument -w -r \
  -e runEndToEndTutor true \
  -e class 'bi.mwalimu.app.OnDeviceEndToEndTutorTest#answersFromInjectedEvidence' \
  bi.mwalimu.app.test/androidx.test.runner.AndroidJUnitRunner
```

Résultat du 7 novembre 2026, question « Pourquoi le lac Tanganyika est-il
menacé ? » :

- retrieval : 1 passage de leçon, 0 exercice ;
- prompt : 611 tokens ;
- génération : 65,5 à 80,7 s sur trois exécutions, 58 tokens de sortie ;
- validation : `ACCEPT`, 1 avertissement (exemple attendu mais absent) ;
- réponse : « Le lac est menacé par les déchets plastiques, les eaux usées et
  les produits chimiques. La déforestation cause l'érosion qui trouble l'eau. »

La réponse est ancrée, sans distracteur d'exercice, et couvre maintenant la
pollution et l'érosion/déforestation. Elle omet encore la surpêche, pourtant
présente dans l'extrait. Le test échoue si la réponse reprend « paniers » ou
« voyage touristique », ou si elle couvre moins de deux familles de causes
réelles du texte (pollution, érosion/déforestation, surpêche). Le seuil de deux
familles est volontaire : le modèle de 2B reste incomplet, et le test ne doit
pas transformer une omission en échec total du produit. L'avertissement
« exemple attendu » reste un diagnostic interne du validateur ; il n'est plus
affiché dans la bulle de l'enfant.

Le prompt d'explication contient désormais une consigne supplémentaire :
« Appuie-toi sur tous les éléments pertinents de la preuve ; ne te limite pas
au premier exemple ou à la première cause. » Elle a amélioré la couverture
factuelle, au prix de 13 tokens de sortie supplémentaires et d'une génération
plus longue sur cet hôte.

Avant le filtre `LESSON`, le retrieval injectait aussi l'énoncé « Quel est le
thème principal du texte ? » et ses choix. Bonsai avait alors répondu avec
« les voyages touristiques en Tanzanie » et « la fabrication des paniers en
roseau », deux distracteurs. Le filtre et la sélection d'extrait par densité de
termes corrigent cette contamination.

### Ancien banc de questions ouvertes

L'ancien banc `OnDeviceTutorEvaluationTest` reste disponible comme test de
stress. Il utilise des prompts plus ouverts et des extraits plus courts. Ses
résultats ne doivent pas servir à rejeter Bonsai pour le rôle de reformulation.
Les anciennes sorties « grand body d'eau », « sept pays » et « République
Tanga » montrent ce qui se passe quand le modèle doit compléter un extrait
insuffisant : ce n'est pas le comportement attendu du tuteur ancré.

## 6. Mesures restantes avant adoption

À faire sur le Nokia C32 4 Go ou un appareil arm64 4 Go représentatif :

- temps de copie de l'asset et de chargement ;
- temps avant le premier token ;
- tokens/s en génération ;
- mémoire PSS/RSS au pic ;
- comportement après 10 tours (chauffe, throttling, kill) ;
- taux de JSON valide et de troncature sur un jeu plus large ;
- qualité française sur un jeu de 30 à 50 prompts ;
- validation par un enseignant du français produit.

### Critères indicatifs d'acceptation

- JSON `TutorDraft` valide sur au moins 99 % des générations ;
- aucune citation inventée et aucune affirmation factuelle contredite par les
  preuves ;
- réponse de 150 tokens en moins de 30 à 45 secondes ;
- pas d'OOM sur 4 Go ;
- qualité française jugée meilleure que Qwen 0.5B sur le jeu de prompts.

Bonsai satisfait les critères de qualité et d'ancrage sur le petit banc. Il
reste à démontrer la latence sur arm64 et à élargir le jeu de prompts.

## 7. Limites connues

- `withReasoningFormat(NONE)` combiné à `withJsonSchema` casse l'initialisation
  des samplers dans `llama-android:6.0.0`. Le moteur ne l'utilise plus ; ne pas
  le réintroduire sans test runtime.
- Le runtime de l'AAR doit être assez récent pour les noyaux `prism.hadamard`.
  Un binaire plus ancien peut charger `Q2_0` mais produire du texte incohérent.
- Le mode thinking doit être vérifié dans les logs et dans le nombre de tokens
  générés. `MAX_OUTPUT_TOKENS = 384` tronque un raisonnement long.
- Les benchmarks PrismML sont majoritairement anglophones et ne prouvent pas la
  qualité du français.
- Aucune mesure réelle sur Nokia C32 n'a encore été faite ; Waydroid x86_64
  n'est pas représentatif des performances arm64.
- Le banc ancré ne contient que quatre prompts. Il ne remplace pas un jeu de
  référence pédagogique et linguistique.
- La validation technique vérifie le JSON et les citations : elle ne détecte
  pas une affirmation fausse dans le texte libre.
- Dans une session réelle contenant déjà plusieurs tours, la même question sur
  le lac a produit une seule famille de causes (« déchets plastiques, eaux
  usées, produits chimiques »), alors que l'extrait de leçon contient aussi la
  déforestation/érosion et la surpêche. Une consigne plus explicite demandant
  « toutes les causes » a été essayée le 8 novembre 2026 : elle n'a pas changé
  la réponse (47 tokens au lieu de 43, même contenu) et a été retirée. Le test
  d'acceptation continue d'exiger deux familles en session isolée ; il ne
  garantit pas la complétude dans un historique long.
- Bonsai reste un modèle de 2B : il ne remplace ni la validation pédagogique ni
  la revue humaine.

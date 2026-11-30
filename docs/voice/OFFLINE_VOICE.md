# Moteur vocal hors ligne

Statut : **intégré à l'application Android, vérifié sur Waydroid x86_64**.
La voix française fonctionne sans réseau, sans service `SpeechRecognizer` et
sans `TextToSpeech` Android.

---

## 1. Séparation des responsabilités

```text
voice/api       contrats Kotlin/JVM purs : SpeechAudio, SpeechTranscript,
                SpeechRecognizerEngine, SpeechSynthesizer
voice/android   implémentation Android réelle : sherpa-onnx + Supertonic 3,
                microphone, lecteur PCM, installation des modèles
app             façade UI VoiceController, autorisation micro, envoi des
                transcriptions à l'Orchestrateur
```

- `:voice:api` ne dépend ni d'Android, ni de Compose, ni de l'IA.
- `:voice:android` ne contient aucune logique pédagogique ni d'orchestration.
- L'Orchestrateur ne connaît pas le moteur vocal. Une transcription est un
  `StudentInput` de type `VOICE_TRANSCRIPT`, traité comme n'importe quelle
  autre entrée après validation déterministe.
- `:education:core` et `:education:documents` ne dépendent pas de `:voice:*`.

Le LLM ne reçoit jamais l'audio : il reçoit uniquement le texte transcrit par
le moteur local, puis l'Orchestrateur valide sa sortie et applique son fallback.

---

## 2. Reconnaissance vocale (ASR)

| Élément | Valeur |
| --- | --- |
| Runtime | `sherpa-onnx` 2.0.1, AAR vendorisé |
| Modèle | `sherpa-onnx-streaming-zipformer-fr-kroko-2025-08-06` |
| Type | transducer zipformer2, `modelType = "zipformer2"` |
| Langue | français (`fr`) |
| Entrée | PCM mono 16 kHz, float32 |
| Décodeur | `modified_beam_search`, 4 chemins actifs |
| Taille des fichiers | encodeur 70 092 599 B, décodeur 617 488 B, joiner 336 817 B, tokens 5 415 B |
| Source | [Banafo/Kroko-ASR](https://huggingface.co/Banafo/Kroko-ASR) |

Le modèle est chargé depuis `filesDir/voice/asr/`, pas directement depuis les
assets : sherpa-onnx attend des chemins de fichiers réels. Le modèle est
utilisé en mode streaming, mais l'application enregistre une question complète
puis lance la transcription. L'élève peut appuyer sur « Arrêter » à tout
moment ; un détecteur local de fin de parole arrête aussi l'enregistrement
après 1,5 s de silence continu, une fois au moins 300 ms de parole observées.

Le détecteur `SpeechEndpointDetector` reste volontairement conservateur :

- il estime le bruit ambiant uniquement avant le début de la parole ;
- il ne coupe pas après une pause courte ni après moins de 300 ms de voix ;
- il arrête au plus tard après 30 s d'enregistrement, et après 12 s sans
  aucune parole ;
- si le niveau est trop faible ou la pièce trop bruyante, il ne détecte rien :
  l'arrêt manuel reste toujours disponible.

Aucun texte partiel n'est encore affiché pendant la phrase : la transcription
apparaît à la fin, dans le champ du Tuteur ou dans la question du mode Cours.

Avant décodage, `AudioConditioning` retire les silences de début et de fin
des captures micro, refuse les captures sans parole exploitable, applique un
fondu de 10 ms et ramène le pic dans une plage utile sans dépasser 0,98. Le
reconnaisseur ajoute ensuite un court silence autour du signal (300 ms avant,
1,5 s après) pour laisser au décodeur streaming zipformer le temps de finaliser
le dernier token, notamment lorsque l'audio synthétique a déjà été nettoyé.

Le décodeur utilise `modified_beam_search` plutôt que `greedy_search` pour
explorer plusieurs hypothèses acoustiques. Les probabilités de tokens renvoyées
par sherpa-onnx sont converties en une confiance moyenne ; sous `0,45`,
l'interface demande à l'élève de vérifier le texte avant de l'envoyer. Cette
confiance est un indicateur technique, **pas** une note de prononciation, et
elle ne bloque jamais l'envoi.

Le test d'instrumentation Android transcrit le WAV français fourni avec le
modèle, vérifie les mots « demandez » et « pays », puis vérifie que la
confiance est présente et comprise entre 0 et 1. Résultat observé sur Waydroid :

```text
Ne vous demandez pas ce que votre pays peut faire pour vous.
Demandez-vous plutôt ce (confiance = 0,737)
```

---

## 3. Synthèse vocale (TTS)

| Élément | Valeur |
| --- | --- |
| Runtime | `sherpa-onnx` 2.0.1 (`OfflineTts`, Supertonic) |
| Phonémisation | aucune : encodeur de texte et index Unicode internes |
| Modèle | Supertonic 3, export sherpa-onnx int8 |
| Voix | 10 styles ; `F1` (index 0) par défaut |
| Taille des fichiers | 145 295 768 B (7 fichiers) |
| Échantillonnage | 44 100 Hz, mono |
| Vitesse de lecture | 0,95× |
| Étapes de débruitage | 5 |
| Source | [threebobss/supertonic-3-tts-int8-sherpa](https://huggingface.co/threebobss/supertonic-3-tts-int8-sherpa) |

Le texte est traité directement par le modèle : aucun `piper-phonemize`, aucun
eSpeak NG et aucun service TTS Android ne sont appelés. `GenerationConfig`
reçoit `speed`, `sid`, `numSteps` et `extra = mapOf("lang" to "fr")`, puis
`OfflineTts.generateWithConfig` produit du PCM flottant. Le signal est lu par
`AudioTrack` ; aucun fichier audio temporaire n'est créé.

Avant la synthèse, `FrenchSpeechTextNormalizer` applique une normalisation
orthographique **uniquement au texte envoyé au TTS** (le texte affiché à
l'élève n'est jamais modifié). Supertonic lit directement les caractères : des
formes contextuelles explicites pour `dix`, `six` et `huit` (liaison, pause,
consonne suivante, composés comme `dix-huit`/`dix-sept`) l'aident à choisir la
prononciation attendue en français. Cette heuristique reste locale et n'ajoute
aucune dépendance.

Après la synthèse, `SpeechAudioTrimmer` retire la majeure partie du silence que
le vocodeur ajoute en début et en fin d'énoncé (environ 0,5 à 0,75 s de chaque
côté sur les mesures Waydroid), en conservant une petite marge (30 ms avant,
150 ms après) et un court fondu pour éviter les clics. Les silences accumulés
entre phrases lues progressivement sont ainsi fortement réduits.

Le débit est réglé à **0,95×** : la voix reste naturelle tout en laissant aux
élèves le temps de suivre les mots. Cinq étapes de débruitage sont conservées :
des sondes à 5, 6 et 8 étapes n'ont pas montré de gain clair à la transcription
ASR, tandis que 8 étapes augmentait nettement la latence. La vitesse, la voix
et le nombre d'étapes restent des paramètres de `SherpaSpeechSynthesizer`.

Le test d'instrumentation synthétise une phrase française, vérifie que l'audio
dure plus de 0,5 s, puis le retranscrit avec l'ASR embarqué. La retranscription
ASR confirme que la voix reste intelligible en français. Sur Waydroid x86_64
(API 33), les mesures à chaud avec 5 étapes, 2 threads et audio rogné ont donné
des durées de synthèse de l'ordre de **2,1 à 2,6 s** pour des phrases courtes
(~1,3 à 2,6 s d'audio) et **4,0 à 6,2 s** pour des textes plus longs (~5,5 à
8,6 s d'audio). Les mesures à froid varient davantage selon la charge et le
chargement du modèle.

Pour les réponses et segments longs, `SpeechTextSplitter` découpe d'abord en
phrases, puis fractionne les phrases très longues (> 180 caractères) aux
ponctuations faibles ou aux limites de mots afin de garder des blocs courts.
`buildSpeechChunks` conserve l'index du segment d'origine ; `VoiceController`
délègue à `speakSequence`, qui synthétise la première phrase avant la lecture
et prépare les suivantes pendant que la phrase courante est jouée. L'attente
initiale porte donc sur un bloc, pas sur l'explication entière, et les
sous-titres de segment ne changent qu'au début du segment d'origine.

---

## 4. Cycle de vie et stockage

`VoiceModelInstaller` copie les onze fichiers embarqués vers :

```text
filesDir/voice/
  version.txt
  asr/{encoder,decoder,joiner}.onnx, tokens.txt
  tts/duration_predictor.onnx
  tts/text_encoder.onnx
  tts/vector_estimator.onnx
  tts/vocoder.onnx
  tts/tts.json
  tts/unicode_indexer.bin
  tts/voice.bin
```

- chaque fichier possède un sidecar `.sha256` ;
- une copie interrompue est détectée par le hash et remplacée ;
- une version `version.txt` invalide supprime l'ancienne copie avant de
  réinstaller les modèles ;
- incrémenter `MODEL_SET_VERSION` dans `VoiceModelInstaller` à chaque
  changement d'asset ;
- les assets `ONNX` et `GGUF` ne sont pas compressés dans l'APK.

`VoiceController` expose les états `IDLE`, `PREPARING`, `READY`, `RECORDING`,
`TRANSCRIBING`, `SPEAKING`, `ERROR`. Le microphone et le lecteur restent en
mémoire ; aucune capture n'est écrite sur le disque.

L'application demande uniquement `RECORD_AUDIO`. Elle n'a pas la permission
`INTERNET` et ne peut donc pas envoyer d'audio ou de texte à un serveur.

---

## 5. Intégration UI

- **Leçon humanisée** : la leçon est réellement lue par le moteur TTS. Les
  contrôles Pause, Précédent, Suivant et Réécouter arrêtent la synthèse en cours.
- **Question orale** : le bouton micro ouvre le microphone, puis envoie la
  transcription à `TutorSessionController.sendAsyncWithResult(...,
  VOICE_TRANSCRIPT)`. Le tour est exécuté dans la portée applicative : quitter
  l'écran annule seulement l'attente de la réponse, pas la génération locale.
  La réponse du tuteur est ensuite lue automatiquement. La fin de parole peut
  être détectée automatiquement ; « Arrêter » reste disponible.
- **Tuteur** : la dictée remplit le champ de saisie, y compris après un arrêt
  automatique. Si l'élève envoie ce texte sans le modifier, il conserve le type
  `VOICE_TRANSCRIPT` et la source `android_voice`. Une modification manuelle le
  repasse en `TEXT`.
- **Erreurs** : `VoiceController` publie un message lisible ; le mode Cours
  affiche l'erreur et le Tuteur l'affiche sous la zone de dictée. Une erreur de
  voix ne bloque pas le texte ni l'Orchestrateur.
- **Confiance faible** : un avertissement non bloquant invite à relire la
  transcription. Le texte reste éditable et peut être envoyé tel quel.

---

## 6. Compilation et ABI

Les AAR vocaux contiennent quatre ABI. L'application filtre volontairement :

```kotlin
ndk {
    abiFilters += listOf("arm64-v8a", "x86_64")
}
```

- `arm64-v8a` : téléphones Android ciblés ;
- `x86_64` : Waydroid et émulateurs de test.

L'APK debug contient le GGUF Qwen (491 400 032 B), Bonsai 2
(546 689 504 B), les modèles vocaux (ASR ~68 Mo, TTS ~139 Mo) et les
bibliothèques sherpa-onnx/ONNX Runtime. Taille observée : environ **1,4 Go**.
Prévoir au moins **3 Go** libres sur l'appareil pour l'APK, les bibliothèques
extraites et les copies privées des modèles vocaux.

---

## 7. Vérifications

```bash
./gradlew :voice:api:test :voice:android:test --offline
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest --offline
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r \
  -e class bi.mwalimu.app.VoiceEngineInstrumentedTest \
  bi.mwalimu.app.test/androidx.test.runner.AndroidJUnitRunner
```

Résultats observés sur Waydroid x86_64 / API 33 :

- microphone : environ 15 000 à 18 000 échantillons capturés à 16 000 Hz en
  1,2 s ;
- détection de fin de parole : 7 tests JVM passent (silence final, pause
  courte, parole trop brève, arrêt unique, durée maximale, absence de parole,
  découpage en morceaux arbitraires) ;
- ASR : WAV français transcrit correctement, avec confiance `0,737` ;
- TTS : phrase française synthétisée puis retranscrite par l'ASR embarqué
  (`synthesizesAndTranscribesSupertonicFrench`) ; deux phrases lues
  progressivement avec pré-synthèse (`speaksMultiSentenceAnswerWithProgressiveSynthesis`) ;
- qualité/prononciation : normalisation TTS-only pour `dix`/`six`/`huit`,
  découpage des phrases longues et rognage des silences de bord ajoutés au
  pipeline ; sondes 5/6/8 étapes sans gain ASR clair, 5 étapes conservées ;
- mesures TTS à chaud (5 étapes, 2 threads, audio rogné) : ~2,1 à 2,6 s pour
  ~1,3 à 2,6 s d'audio, ~4,0 à 6,2 s pour ~5,5 à 8,6 s d'audio ; les mesures à
  froid varient selon la charge ;
- `VoiceEngineInstrumentedTest` : 5 tests passés ;
- mode Cours : lecture audio réelle et progression automatique entre les
  segments ;
- arrêt automatique réel : sur Waydroid, l'enregistrement s'est arrêté sans
  appui sur « Arrêter » et le texte est apparu dans le champ du Tuteur ; la
  capture acoustique par les haut-parleurs de l'hôte était mauvaise
  (« Puis. Elle »), avec l'avertissement de confiance attendu. Ce test valide
  le déclenchement et l'état de l'interface, pas la qualité ASR.

Aucune mesure de latence, de mémoire ou de batterie n'a encore été faite sur
le téléphone arm64 4 Go cible.

---

## 8. Licences et limites

- `sherpa-onnx` : Apache-2.0.
- ONNX Runtime embarqué : MIT.
- Aucune dépendance `piper-phonemize` / eSpeak NG n'est plus embarquée : le TTS
  Supertonic est sans phonémisation externe, ce qui retire les obligations
  GPL-3.0 liées à Piper.
- Modèle Supertonic 3 (export sherpa-onnx int8) : **BigScience Open RAIL-M**.
  Le texte complet est dans
  `app/src/main/assets/licenses/supertonic-3-LICENSE.txt`. Attribution à
  Supertone Inc. et au projet sherpa-onnx requise ; les restrictions d'usage
  OpenRAIL-M s'appliquent à la diffusion des contenus générés.
- Modèle Kroko français : licence à confirmer avant toute distribution. La
  fiche actuelle de Banafo décrit les modèles communautaires `.data` comme
  CC-BY-SA, mais les anciens fichiers `.onnx` de cette génération ont pu être
  publiés sous des conditions non commerciales. Ne pas considérer la licence
  comme définitivement établie sans vérification juridique.
- La voix est française uniquement. Aucun modèle kirundi n'est embarqué et
  aucun contenu kirundi ne doit être présenté comme validé.
- Limite mesurée : le moteur Supertonic occupe environ **300 Mo de PSS** sur
  Waydroid x86_64. La latence et la mémoire n'ont pas encore été mesurées sur
  un téléphone arm64 4 Go ; ces mesures restent nécessaires avant de déclarer
  le remplacement validé pour la cible.
- La qualité linguistique et pédagogique de la voix et des transcriptions n'a
  pas été évaluée par des enseignants. La normalisation de prononciation
  (`dix`, `six`, `huit`) est heuristique et n'a pas été validée à l'écoute par
  un locuteur natif.
- La transcription n'est pas encore temps réel : l'enregistrement s'arrête
  automatiquement après un silence, mais aucun texte partiel n'est affiché.
- Le seuil du détecteur de fin de parole et la durée de silence sont des
  valeurs prudentes, pas un calibrage sur des voix d'enfants. Une pièce
  bruyante ou une voix très faible peut empêcher l'arrêt automatique ; l'arrêt
  manuel reste alors la voie normale. Aucun test avec un vrai microphone
  d'enfant n'a encore été fait.

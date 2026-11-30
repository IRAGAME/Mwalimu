# MWALIMU — tuteur scolaire hors ligne

MWALIMU est une application Android de soutien scolaire pensée pour les
élèves burundais. Le MVP couvre la **7e année fondamentale** et fonctionne
**sans réseau** : le contenu, la progression, le tuteur local, la dictée et la
synthèse vocale restent sur l'appareil.

L'application ne déclare pas la permission `INTERNET`. La seule permission
demandée est `RECORD_AUDIO`, pour la dictée et les questions orales.

## État du MVP

- interface **Jetpack Compose** portée depuis le frontend MWALIMU ;
- cinq onglets : **Accueil | Programme | Tuteur | Évaluation | Progrès** ;
- parcours d'accueil et création du profil élève ;
- deux modules réels de 7e année chargés depuis Education Core :
  - `BI-G7-ENT-001` — **Les qualités d'un entrepreneur** ;
  - `BI-G7-FRA-001` — **L'emploi de « leur » et « leurs »** ;
- leçons humanisées, quiz de 8 questions, correction locale et remédiation ;
- progression, série, moyenne et maîtrise conservées dans SQLite ;
- tuteur local à réponse immédiate sur les deux leçons ;
- dictée et lecture vocales françaises hors ligne avec sherpa-onnx ;
- bibliothèque, fiche chapitre, leçon et quiz accessibles en écrans superposés ;
- 8e et 9e affichées « À venir », sans contenu publié.

Les deux modules restent en **`DRAFT` / `RECONSTRUCTED`**. Leur validation
technique passe, mais les revues pédagogique et linguistique sont encore
`PENDING`. L'application affiche cette provenance et ne présente jamais ces
contenus comme validés par un enseignant.

### Tuteur et modèles

Le MVP privilégie un tuteur **déterministe** : `LessonAnswerer` répond
immédiatement à partir de la leçon et des sources embarquées. Le moteur de
langage local n'est pas chargé dans la configuration actuelle
(`useOnDeviceAiForOpenQuestions = false` dans `MwalimuApp.kt`).

Les modules `:ai:*` restent disponibles pour le banc d'évaluation et une
réactivation ultérieure. Les GGUF ne sont **pas versionnés** dans ce dépôt.

La voix, elle, est réellement utilisée par l'application. Les modèles ASR/TTS
ne sont pas versionnés non plus ; ils doivent être installés localement avant
de construire un APK complet (voir « Modèles externes »).

## Architecture

```text
app                    application Compose, navigation et composition
education/core         noyau éducatif Kotlin/JVM pur
education/documents    documents, extraction, provenance
education/android      adaptateurs assets Android
education/cli          validation et inspection hors ligne
orchestrator/api       contrats de l'Orchestrateur
orchestrator/core      noyau pédagogique déterministe
orchestrator/runtime   câblage, sessions et persistance
ai/engine              contrats et adaptateur Ollama de développement
ai/android            moteur LLM embarqué optionnel
voice/api              contrats STT/TTS Kotlin/JVM purs
voice/android          ASR/TTS Android avec sherpa-onnx
```

Règles principales :

- `:app` est la surface d'intégration ; les écrans ne contiennent pas de
  logique pédagogique ;
- `:education:core` ne dépend ni d'Android, ni du réseau, ni d'un LLM ;
- `:orchestrator:core` reste générique et ne connaît pas les matières ;
- l'Orchestrateur ne reçoit jamais l'audio, seulement le texte transcrit ;
- le contenu validé et les statuts de provenance restent la source de vérité.

## Contenu embarqué

Le catalogue `app/src/main/assets/education/library.json` ne contient que les
deux modules de 7e :

| Module | Leçon | Statut |
|---|---|---|
| `BI-G7-ENT-001` | `ENT-G7-024` — Les qualités d'un entrepreneur | `DRAFT` / `RECONSTRUCTED` |
| `BI-G7-FRA-001` | `FRA-G7-047` — L'emploi de « leur » et « leurs » | `DRAFT` / `RECONSTRUCTED` |

Les sources, limites et critères de revue sont décrits dans
`docs/product/PHASE_10_SCOPE_7E.md`.

## Modèles externes

Le dépôt exclut volontairement :

```text
app/src/main/assets/models/     GGUF Qwen et Bonsai
app/src/main/assets/voice/      modèles ASR et TTS
ressources/                     manuels et PDF non publiables
*.apk, *.aab, **/build/
```

Un clone sans modèles compile, mais les fonctions vocales et le moteur LLM
optionnel ne sont pas disponibles. Pour reconstruire l'APK complet :

### Bonsai 2 2B (optionnel, LLM)

```bash
./tools/fetch_bonsai_model.sh
```

Le script installe
`app/src/main/assets/models/Ternary-Bonsai-2-2B-Q2_0.gguf` et vérifie son
SHA-256 :

```text
c2893fa6f951daee8b7263d5f49b455e57989ef56417a22125b03566dc560650
```

### Qwen 2.5 0.5B (optionnel, secours LLM)

Le fichier attendu est
`app/src/main/assets/models/qwen2.5-0.5b-instruct-q4_k_m.gguf`, de taille
491 400 032 octets, avec le SHA-256 :

```text
969a560cd5d289a304ed169d293a9c6687c088ac5390077690d7e567cc938ee7
```

La provenance et la licence Apache-2.0 sont documentées dans
`docs/ai/ON_DEVICE_QWEN.md` et `THIRD_PARTY_NOTICES.md`.

### Voix française (nécessaire pour la voix)

Les archives de modèles sont publiques, mais leurs licences doivent être
vérifiées avant toute redistribution :

```bash
# ASR Kroko français
curl -L -o /tmp/kroko.tar.bz2 \
  https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-streaming-zipformer-fr-kroko-2025-08-06.tar.bz2
mkdir -p app/src/main/assets/voice/asr
tar -xjf /tmp/kroko.tar.bz2 -C /tmp
cp /tmp/sherpa-onnx-streaming-zipformer-fr-kroko-2025-08-06/{encoder,decoder,joiner}.onnx \
   /tmp/sherpa-onnx-streaming-zipformer-fr-kroko-2025-08-06/tokens.txt \
   app/src/main/assets/voice/asr/

# TTS Supertonic 3 int8
curl -L -o /tmp/supertonic.tar.bz2 \
  https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2
mkdir -p app/src/main/assets/voice/tts
tar -xjf /tmp/supertonic.tar.bz2 -C /tmp
SRC=/tmp/sherpa-onnx-supertonic-3-tts-int8-2026-05-11
DEST=app/src/main/assets/voice/tts
for file in duration_predictor text_encoder vector_estimator vocoder; do
  cp "$SRC/$file.int8.onnx" "$DEST/$file.onnx"
done
cp "$SRC/tts.json" "$SRC/unicode_indexer.bin" "$SRC/voice.bin" "$DEST/"
```

Les noms, tailles et SHA-256 attendus sont dans
`THIRD_PARTY_NOTICES.md` et `docs/voice/OFFLINE_VOICE.md`.

> **Licences** : le modèle ASR Kroko doit être clarifié avant toute
> distribution. Le TTS Supertonic 3 est distribué sous **BigScience Open
> RAIL-M** ; l'attribution à Supertone Inc. et les restrictions d'usage
> s'appliquent. Les modèles ne doivent pas être publiés dans le dépôt sans
> décision explicite.

## Construire et installer

Prérequis : JDK 17, Android SDK 36, un appareil ou émulateur API 28 ou plus.

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

L'APK est généré dans `app/build/outputs/apk/debug/app-debug.apk`.

Avec les deux GGUF et les modèles vocaux, l'APK debug pèse environ **1,4 Go**.
Sans ces modèles, il est beaucoup plus léger, mais la voix et le LLM ne
fonctionnent pas. Ne jamais publier l'APK dans le dépôt.

Configuration :

| Élément | Version |
|---|---|
| Android Gradle Plugin | 9.2.1 |
| Kotlin | 2.2.10 |
| Gradle | 9.4.1 |
| minSdk | 28 |
| targetSdk / compileSdk | 36 |
| versionName | 0.1.0 |

## Vérifications

```bash
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --offline
./tools/validate.sh
```

La validation vérifie les schémas, les identifiants, les chemins, la
provenance et les règles de publication du contenu. Les tests unitaires de
`:app` couvrent notamment le mapping Education Core, les réponses locales et
la progression.

## Parcours de test manuel

1. **Onboarding** : saisir un prénom, choisir la 7e, choisir MWALIMU, régler
   l'objectif quotidien et terminer.
2. **Accueil** : vérifier la salutation, le message du jour et les statistiques.
3. **Programme** : rechercher une leçon, ouvrir une fiche chapitre, lancer
   « Écouter la leçon ».
4. **Tuteur** : poser une question sur les qualités d'un entrepreneur ou sur
   « leur / leurs » ; vérifier la réponse immédiate et la lecture vocale.
5. **Évaluation** : lancer un quiz, répondre, vérifier la correction et le
   score ; le seuil « Terminé » est fixé à 80 %.
6. **Progrès** : vérifier la série, la moyenne et la maîtrise.
7. **Réglages** : modifier le prénom, l'objectif ou la voix ; tester la
   réinitialisation du profil.
8. **Retour** : depuis Bibliothèque → Chapitre → Leçon → Quiz, vérifier que
   chaque retour dépile l'écran précédent.

## Limites connues

- validation pédagogique et linguistique des deux modules encore en attente ;
- qualité et latence vocales non mesurées sur le téléphone arm64 4 Go cible ;
- pas de modèle kirundi ; aucune leçon kirundi n'est présentée comme validée ;
- favoris d'évaluation conservés en mémoire seulement ;
- notification d'accueil informative, sans centre de notifications ;
- « Espace parent » encore au stade d'aperçu ;
- licence du modèle ASR Kroko à clarifier ;
- audit TalkBack et contrastes à poursuivre ;
- APK de démonstration volumineux à cause des modèles embarqués.

## Publication

Le dépôt publié doit contenir le code, les contenus JSON, les tests, la
documentation et les AAR de runtime vendorisés. Il ne doit pas contenir les
GGUF, les modèles ONNX, les APK/AAB ni les manuels de `ressources/`.

La procédure détaillée, les vérifications avant push et les options de dépôt
cible sont dans [`docs/PUBLICATION.md`](docs/PUBLICATION.md).

## Documentation

- `docs/product/PHASE_10_SCOPE_7E.md` — périmètre et contenu du MVP 7e ;
- `docs/product/FRONTEND_INTEGRATION_PLAN.md` — portage des écrans et de la
  navigation ;
- `docs/voice/OFFLINE_VOICE.md` — STT/TTS locaux, modèles et limites ;
- `docs/ai/ON_DEVICE_QWEN.md` — moteur LLM embarqué optionnel ;
- `docs/ai/ON_DEVICE_BONSAI.md` — banc et mesures Bonsai ;
- `THIRD_PARTY_NOTICES.md` — licences des composants et modèles ;
- `ARCHITECTURE.md` — architecture du noyau éducatif ;
- `API_REFERENCE.md` — API Education Core et documents.

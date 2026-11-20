package bi.mwalimu.app

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.util.Log
import bi.mwalimu.ai.android.OnDeviceAiEngine
import bi.mwalimu.ai.android.OnDeviceModelSelector
import bi.mwalimu.ai.android.OnDeviceModelSpec
import bi.mwalimu.ai.android.OnDeviceModels
import bi.mwalimu.app.content.DemoChapter
import bi.mwalimu.app.content.EducationCoreContentSource
import bi.mwalimu.app.content.LearningContentSource
import bi.mwalimu.app.content.LessonAnswerer
import bi.mwalimu.app.data.ProgressRepository
import bi.mwalimu.app.data.SettingsRepository
import bi.mwalimu.app.data.local.MwalimuDatabase
import bi.mwalimu.education.android.createEducationCore
import bi.mwalimu.app.orchestrator.AndroidLearnerProfileStore
import bi.mwalimu.app.orchestrator.AndroidOrchestratorLogger
import bi.mwalimu.app.orchestrator.SqliteSessionStore
import bi.mwalimu.app.orchestrator.TutorSessionController
import bi.mwalimu.orchestrator.api.MwalimuOrchestrator
import bi.mwalimu.orchestrator.core.session.DeterministicSessionManager
import bi.mwalimu.orchestrator.model.GradeLevel
import bi.mwalimu.orchestrator.model.ModuleId
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.voice.android.VoiceController
import bi.mwalimu.orchestrator.runtime.DefaultMwalimuOrchestrator
import bi.mwalimu.orchestrator.runtime.integration.EducationCoreAdapter
import bi.mwalimu.orchestrator.runtime.persistence.JsonSessionSnapshotCodec
import bi.mwalimu.orchestrator.runtime.support.SystemClock
import bi.mwalimu.orchestrator.runtime.support.UuidIdGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MwalimuApp : Application() {
    /**
     * Conteneur applicatif initialisé à la demande.
     *
     * Le contenu pédagogique est chargé une seule fois ici, puis partagé par
     * l'interface et par l'adaptateur Education Core de l'Orchestrateur.
     */
    val container: AppContainer by lazy { AppContainer(this) }
}

/**
 * Injection de dépendances manuelle : volontairement simple pour le MVP.
 *
 * L'application est la racine de composition. Elle choisit les adaptateurs
 * concrets (Education Core embarqué, stockage SQLite, moteur Qwen embarqué)
 * mais ne contient aucune logique pédagogique ou de génération.
 */
class AppContainer(application: Application) {
    private val database = MwalimuDatabase(application)
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val educationContent = createEducationCore(application)

    /**
     * Module de référence de la session du Tuteur. Les leçons affichées sont
     * chargées depuis tout le catalogue embarqué (entrepreneuriat et français),
     * et les réponses locales les couvrent toutes. La session reste rattachée
     * au module d'entrepreneuriat pour rester compatible avec les sessions
     * déjà enregistrées ; le mode IA ouvert est désactivé dans ce MVP.
     */
    private val primaryModuleId = ModuleId("BI-G7-ENT-001")
    private val primaryGrade = GradeLevel("G7")

    /**
     * Le MVP répond aux questions de cours depuis la leçon, sans charger le
     * GGUF. Sur un appareil 4 Go, une génération Qwen peut prendre plusieurs
     * dizaines de secondes et le modèle occupe environ 500 Mo de RAM.
     * Repasser ce drapeau à `true` pour réactiver les questions ouvertes.
     */
    private val useOnDeviceAiForOpenQuestions = false

    private val contentSource: LearningContentSource = EducationCoreContentSource(
        core = educationContent,
    )

    /**
     * Source unique du contenu affiché par les écrans et utilisé par le Tuteur.
     * Les chapitres sont lus depuis le vrai Education Core, dans l'ordre de
     * `library.json`. Aucun contenu d'une autre matière n'est affiché en repli.
     */
    val chapters: List<DemoChapter> = contentSource.chapters()

    val progress: ProgressRepository
    val settings: SettingsRepository
    val orchestrator: MwalimuOrchestrator
    val tutorSession: TutorSessionController
    val voice: VoiceController

    init {
        progress = ProgressRepository(database)
        settings = SettingsRepository(application)
        voice = VoiceController(application)

        val config = OrchestratorConfig(
            allowReconstructedContent = true,
            // Le tuteur local reste petit : on réduit le nombre de preuves
            // injectées et on borne la sortie pour garder un tour court.
            // Mesure Waydroid x86_64 : Bonsai 2B produisait 68 jetons en
            // 229 s ; Qwen 0.5B produit une réponse en 3 à 9 s après
            // chargement. On privilégie donc Qwen pour l'interaction.
            maxEvidencePassages = 1,
            maxEvidenceCharacters = 800,
            reservedOutputTokens = 160,
            // Pas de seconde génération automatique : en cas d'échec, la
            // réponse source est immédiatement préférée à une nouvelle attente.
            maxValidationRetries = 0,
            // Le premier tour peut inclure le chargement du GGUF. Le modèle
            // est préchauffé au démarrage ; ce délai couvre le premier prompt.
            aiTimeoutMillis = 30_000,
        )
        val codec = JsonSessionSnapshotCodec(
            maxSnapshotBytes = config.maxSessionSnapshotBytes,
        )
        val clock = SystemClock
        val ids = UuidIdGenerator()
        val logger = AndroidOrchestratorLogger()
        val profileStore = AndroidLearnerProfileStore(
            application.getSharedPreferences(
                "mwalimu_orchestrator_profiles",
                android.content.Context.MODE_PRIVATE,
            ),
        )
        val sessionStore = SqliteSessionStore(database, codec)
        val sessionManager = DeterministicSessionManager(
            store = sessionStore,
            clock = clock,
            idGenerator = ids,
            profileStore = profileStore,
            config = config,
            logger = logger,
            snapshotSizer = codec,
        )
        val educationCore = EducationCoreAdapter(educationContent)
        val aiEngine = createAiEngine(application)
        if (useOnDeviceAiForOpenQuestions) {
            applicationScope.launch {
                aiEngine.prepare()
            }
        } else {
            Log.i(
                TAG,
                "Tuteur déterministe : réponses de cours locales, " +
                    "modèle de langue non chargé.",
            )
        }
        // Copie les modèles vocaux et charge la synthèse en arrière-plan :
        // le premier mot de la leçon ne doit pas attendre le chargement du TTS.
        applicationScope.launch {
            voice.prepare()
            voice.prepareSpeech()
        }
        orchestrator = DefaultMwalimuOrchestrator(
            educationCore = educationCore,
            aiEngine = aiEngine,
            sessionManager = sessionManager,
            profileStore = profileStore,
            clock = clock,
            idGenerator = ids,
            config = config,
            logger = logger,
        )
        tutorSession = TutorSessionController(
            orchestrator = orchestrator,
            grade = primaryGrade,
            moduleId = primaryModuleId,
            welcomeMessage = "Bonjour Aline ! Je suis MWALIMU, ton tuteur de 7e année. " +
                "Je peux t'expliquer l'entrepreneuriat et le français. " +
                "Pose-moi une question à l'écrit ou à l'oral : je t'explique pas à pas.",
            // Les questions de cours sont servies directement depuis la
            // leçon humanisée : réponse immédiate et fidèle à la source.
            localAnswerer = LessonAnswerer(chapters),
            useAiForOpenQuestions = useOnDeviceAiForOpenQuestions,
            scope = applicationScope,
        )
    }

    /**
     * Choisit le GGUF réellement embarqué et adapté à la mémoire de l'appareil.
     *
     * L'APK peut contenir Qwen seul, Bonsai seul, ou les deux.
     * Le sélecteur ne charge jamais deux modèles en mémoire : il choisit un
     * ordre de candidats, puis `OnDeviceAiEngine` ne charge que le premier qui
     * fonctionne.
     *
     * Le tuteur est interactif : la latence passe avant la taille du modèle.
     * Qwen 0.5B est donc essayé en premier ; Bonsai 2B reste le secours si
     * Qwen manque ou ne se charge pas. Mesure Waydroid : Bonsai mettait 229 s
     * pour 68 jetons, Qwen 3 à 9 s après chargement.
     */
    private fun createAiEngine(application: Application): OnDeviceAiEngine {
        val assetNames = runCatching {
            application.assets.list(MODEL_ASSET_DIRECTORY)?.toSet().orEmpty()
        }.getOrElse { error ->
            Log.w(TAG, "Lecture des assets de modèles impossible", error)
            emptySet()
        }
        val activityManager =
            application.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val candidates = latencyFirst(
            OnDeviceModelSelector.candidates(
                availableAssetNames = assetNames,
                totalRamBytes = memoryInfo.totalMem,
                isLowRamDevice = activityManager.isLowRamDevice,
            ),
        )
        val preferred = candidates.first()

        if (preferred.assetFileName in assetNames) {
            Log.i(
                TAG,
                "Moteur IA local : ${preferred.id} (${preferred.assetFileName}, " +
                    "RAM totale=${memoryInfo.totalMem}, lowRam=${activityManager.isLowRamDevice}, " +
                    "candidats=${candidates.joinToString { spec -> spec.id }}).",
            )
        } else {
            Log.w(
                TAG,
                "Aucun GGUF embarqué pour ${preferred.id} ; " +
                    "le moteur échouera proprement et l'Orchestrateur utilisera sa source.",
            )
        }
        return OnDeviceAiEngine(application, candidates)
    }

    /**
     * Place Qwen devant Bonsai pour un tour interactif. Le sélecteur générique
     * continue de décrire la préférence qualité/mémoire ; l'application, qui
     * connaît l'usage réel (question-réponse), applique sa préférence latence.
     */
    private fun latencyFirst(specs: List<OnDeviceModelSpec>): List<OnDeviceModelSpec> {
        val qwen = specs.firstOrNull { spec ->
            spec.id == OnDeviceModels.QWEN_2_5_0_5B.id
        } ?: return specs
        return listOf(qwen) + specs.filterNot { spec -> spec.id == qwen.id }
    }

    /**
     * Enregistre localement le résultat d'un quiz terminé. La progression
     * appartient à l'application, pas à l'Orchestrateur ni au moteur IA.
     */
    fun recordQuizResult(chapterId: String, score: Int, total: Int) {
        applicationScope.launch {
            progress.saveAttempt(chapterId, score, total)
        }
    }

    private companion object {
        const val TAG = "MwalimuApp"
        const val MODEL_ASSET_DIRECTORY = "models"
    }
}

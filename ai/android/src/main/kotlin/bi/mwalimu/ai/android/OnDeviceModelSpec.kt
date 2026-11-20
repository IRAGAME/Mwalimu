package bi.mwalimu.ai.android

import bi.mwalimu.ai.engine.TutorDraftSchema

/**
 * Paramètres d'échantillonnage recommandés par un modèle local.
 *
 * Un petit modèle a besoin d'un profil propre : Qwen 2.5 accepte la
 * température du tour, tandis que Bonsai 2 doit être utilisé en mode
 * non-thinking avec l'échantillonnage publié par PrismML.
 */
data class OnDeviceSampling(
    val temperature: Double,
    val topP: Double,
    val topK: Int,
    val repeatPenalty: Float,
    val repeatLastN: Int? = null,
    val presencePenalty: Float? = null,
    val useRequestTemperature: Boolean = false,
)

/**
 * Description d'un GGUF embarqué et de son profil de génération.
 *
 * Le moteur ne connaît que ce contrat : il ne code pas en dur Qwen ou Bonsai.
 * Cela permet de comparer deux modèles dans le même APK sans modifier
 * l'Orchestrateur ni le schéma `tutor-draft-v1`.
 */
data class OnDeviceModelSpec(
    val id: String,
    val assetName: String,
    val expectedBytes: Long,
    val contextWindowTokens: Int = TutorDraftSchema.DEFAULT_CONTEXT_WINDOW,
    val maxOutputTokens: Int = TutorDraftSchema.MAX_OUTPUT_TOKENS,
    /**
     * `null` signifie que le template du modèle ne reçoit pas de paramètre
     * `enable_thinking`. `false` force le mode non-thinking de Qwen3.5/Bonsai.
     */
    val enableThinking: Boolean? = null,
    val sampling: OnDeviceSampling,
    val minTotalRamBytes: Long = 0L,
) {
    val assetFileName: String
        get() = assetName.substringAfterLast('/')
}

object OnDeviceModels {
    /**
     * Seuil volontairement conservateur : les appareils annoncés « 4 Go »
     * exposent généralement 3,5 à 3,8 Go à `ActivityManager.totalMem`.
     */
    const val MIN_BONSAI_TOTAL_RAM_BYTES = 3_000_000_000L

    val QWEN_2_5_0_5B = OnDeviceModelSpec(
        id = "qwen2.5-0.5b-instruct-q4_k_m",
        assetName = "models/qwen2.5-0.5b-instruct-q4_k_m.gguf",
        expectedBytes = 491_400_032L,
        sampling = OnDeviceSampling(
            temperature = 0.2,
            topP = 0.9,
            topK = 40,
            repeatPenalty = 1.1f,
            useRequestTemperature = true,
        ),
    )

    val BONSAI_2_2B = OnDeviceModelSpec(
        id = "ternary-bonsai-2-2b-q2_0",
        assetName = "models/Ternary-Bonsai-2-2B-Q2_0.gguf",
        expectedBytes = 546_689_504L,
        enableThinking = false,
        sampling = OnDeviceSampling(
            temperature = 0.7,
            topP = 0.80,
            topK = 20,
            repeatPenalty = 1.0f,
            repeatLastN = 64,
            presencePenalty = 1.5f,
        ),
        minTotalRamBytes = MIN_BONSAI_TOTAL_RAM_BYTES,
    )

    /**
     * Ordre de préférence par défaut : Bonsai d'abord, Qwen en secours.
     *
     * Le rôle du moteur est de reformuler une notion déjà fournie par
     * l'Education Core. Sur ce banc ancré, Bonsai reste dans les preuves et
     * produit un français nettement plus utile que Qwen 0.5B. Qwen reste
     * embarqué comme secours pour les appareils faible RAM ou si Bonsai ne se
     * charge pas. La latence Bonsai sur téléphone arm64 4 Go reste à mesurer :
     * Waydroid x86_64 est plus lent que la cible et ne doit pas servir de
     * verdict final.
     */
    val all: List<OnDeviceModelSpec> = listOf(BONSAI_2_2B, QWEN_2_5_0_5B)

    fun available(assetNames: Set<String>): List<OnDeviceModelSpec> {
        val normalized = assetNames.map { it.substringAfterLast('/') }.toSet()
        return all.filter { spec -> spec.assetFileName in normalized }
    }
}

/**
 * Choisit un modèle parmi ceux réellement présents dans les assets.
 *
 * Règles :
 * 1. le premier modèle disponible qui respecte son seuil de RAM et n'est pas
 *    bloqué par le drapeau low-RAM ; Bonsai est déclaré avant Qwen ;
 * 2. sinon Qwen s'il est embarqué ;
 * 3. sinon le seul modèle disponible (même sur un appareil faible), car
 *    l'utilisateur a explicitement décidé de l'embarquer.
 *
 * Bonsai est donc choisi en priorité sur un appareil 4 Go ou plus. Qwen reste
 * le secours pour les appareils faible RAM et les échecs de chargement.
 */
object OnDeviceModelSelector {
    fun select(
        availableAssetNames: Set<String>,
        totalRamBytes: Long,
        isLowRamDevice: Boolean,
        fallback: OnDeviceModelSpec = OnDeviceModels.QWEN_2_5_0_5B,
    ): OnDeviceModelSpec {
        val available = OnDeviceModels.available(availableAssetNames)
        if (available.isEmpty()) return fallback

        val preferred = available.firstOrNull { spec ->
            !isLowRamDevice && totalRamBytes >= spec.minTotalRamBytes
        }
        return preferred
            ?: available.firstOrNull { spec ->
                spec.id == OnDeviceModels.QWEN_2_5_0_5B.id
            }
            ?: available.first()
    }

    /**
     * Ordre de chargement : le modèle préféré d'abord, puis les autres GGUF
     * embarqués. `OnDeviceAiEngine` peut ainsi basculer sur Qwen si Bonsai ne
     * se charge pas (tensoriel inconnu, OOM de chargement, fichier invalide).
     */
    fun candidates(
        availableAssetNames: Set<String>,
        totalRamBytes: Long,
        isLowRamDevice: Boolean,
        fallback: OnDeviceModelSpec = OnDeviceModels.QWEN_2_5_0_5B,
    ): List<OnDeviceModelSpec> {
        val available = OnDeviceModels.available(availableAssetNames)
        if (available.isEmpty()) return listOf(fallback)

        val preferred = select(
            availableAssetNames = availableAssetNames,
            totalRamBytes = totalRamBytes,
            isLowRamDevice = isLowRamDevice,
            fallback = fallback,
        )
        return listOf(preferred) + available.filter { spec -> spec.id != preferred.id }
    }
}

package bi.mwalimu.app.content

import android.content.Context

/**
 * Source unique du contenu pédagogique consommé par l'interface.
 *
 * L'UI ne lit jamais directement un asset ou un fichier de contenu. Elle reçoit
 * des chapitres déjà chargés par la couche de composition de l'application.
 *
 * L'implémentation principale lit le module éducatif embarqué via Education
 * Core. La source de démonstration reste disponible comme repli local, sans
 * être présentée comme du contenu validé.
 */
interface LearningContentSource {
    fun chapters(): List<DemoChapter>
}

class DemoMathContentSource(
    private val context: Context,
) : LearningContentSource {
    override fun chapters(): List<DemoChapter> = DemoContent.load(context)
}

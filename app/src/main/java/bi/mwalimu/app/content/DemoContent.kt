package bi.mwalimu.app.content

import android.content.Context
import androidx.compose.ui.graphics.Color
import bi.mwalimu.app.ui.theme.Clay
import bi.mwalimu.app.ui.theme.ClaySoft
import bi.mwalimu.app.ui.theme.Sky
import bi.mwalimu.app.ui.theme.SkySoft
import bi.mwalimu.app.ui.theme.Sun
import bi.mwalimu.app.ui.theme.SunSoft
import bi.mwalimu.app.ui.theme.Violet
import bi.mwalimu.app.ui.theme.VioletSoft
import org.json.JSONArray
import org.json.JSONObject

data class DemoBoardItem(
    val text: String,
    val style: String,
)

data class DemoSection(
    val heading: String,
    val body: String,
    val boardItems: List<DemoBoardItem> = emptyList(),
)

data class DemoExample(
    val statement: String,
    val steps: List<String>,
    val answer: String,
)

data class DemoQuestion(
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val difficulty: Int,
    val exerciseId: String = "",
    val choiceIds: List<String> = emptyList(),
)

/**
 * Identifiants stables des choix, même pour les questions de démonstration
 * dépourvues d'identifiants Education Core.
 */
fun DemoQuestion.resolvedChoiceIds(): List<String> =
    if (choiceIds.size == options.size && choiceIds.isNotEmpty()) {
        choiceIds
    } else {
        options.indices.map { index ->
            listOf("A", "B", "C", "D").getOrElse(index) { "OPT-${index + 1}" }
        }
    }

fun DemoQuestion.choiceIdAt(index: Int?): String? =
    index?.let { resolvedChoiceIds().getOrNull(it) }

/**
 * Seuil commun d'affichage « Terminé » pour un chapitre.
 *
 * La progression est le meilleur score de quiz du chapitre. Le seuil de 80 %
 * est utilisé par l'accueil, le programme, l'évaluation et la bibliothèque.
 */
const val CHAPTER_COMPLETION_THRESHOLD = 0.8f

/** Même seuil, exprimé en pourcentage de quiz. */
const val CHAPTER_COMPLETION_PERCENT = 80

data class DemoChapter(
    val id: String,
    val title: String,
    val shortTitle: String,
    val summary: String,
    val emoji: String,
    val accent: Color,
    val accentSoft: Color,
    val progress: Float,
    val duration: String,
    val level: String,
    val sections: List<DemoSection>,
    val keyPoints: List<String>,
    val example: DemoExample,
    val questions: List<DemoQuestion>,
    val subjectLabel: String = "Français",
    /**
     * Mention de provenance affichée avec la leçon. `null` signifie que le
     * contenu ne porte pas d'avertissement connu.
     */
    val contentNotice: String? = null,
)

/**
 * Contenu de démonstration chargé depuis le programme déjà présent dans les assets.
 * L'interface reste utilisable même si le fichier est incomplet.
 */
object DemoContent {

    private data class ChapterMeta(
        val emoji: String,
        val shortTitle: String,
        val accent: Color,
        val accentSoft: Color,
        val progress: Float,
        val duration: String,
    )

    private val metadata = mapOf(
        "math8-fractions" to ChapterMeta(
            emoji = "🍕",
            shortTitle = "Fractions",
            accent = Sun,
            accentSoft = SunSoft,
            progress = 0.72f,
            duration = "12 min",
        ),
        "math8-equations" to ChapterMeta(
            emoji = "⚖️",
            shortTitle = "Équations",
            accent = Sky,
            accentSoft = SkySoft,
            progress = 0.45f,
            duration = "15 min",
        ),
        "math8-pythagore" to ChapterMeta(
            emoji = "📐",
            shortTitle = "Pythagore",
            accent = Clay,
            accentSoft = ClaySoft,
            progress = 0.18f,
            duration = "18 min",
        ),
        "math8-pourcentages" to ChapterMeta(
            emoji = "📊",
            shortTitle = "Pourcentages",
            accent = Violet,
            accentSoft = VioletSoft,
            progress = 0f,
            duration = "14 min",
        ),
    )

    private val defaultMeta = ChapterMeta(
        emoji = "📘",
        shortTitle = "Leçon",
        accent = Sky,
        accentSoft = SkySoft,
        progress = 0f,
        duration = "15 min",
    )

    fun load(context: Context): List<DemoChapter> = runCatching {
        val raw = context.assets
            .open("curriculum/math_8e.json")
            .bufferedReader()
            .use { it.readText() }
        parse(raw)
    }.getOrElse { fallback() }

    private fun parse(raw: String): List<DemoChapter> {
        val chapters = JSONObject(raw).getJSONArray("chapters")
        return buildList {
            for (i in 0 until chapters.length()) {
                val item = chapters.getJSONObject(i)
                val id = item.getString("id")
                val meta = metadata[id] ?: defaultMeta

                val sectionsJson = item.getJSONArray("sections")
                val sections = buildList {
                    for (j in 0 until sectionsJson.length()) {
                        val section = sectionsJson.getJSONObject(j)
                        add(
                            DemoSection(
                                heading = section.getString("heading"),
                                body = section.getString("body"),
                            )
                        )
                    }
                }

                val exampleJson = item.getJSONObject("example")
                val example = DemoExample(
                    statement = exampleJson.getString("statement"),
                    steps = exampleJson.getJSONArray("steps").toStringList(),
                    answer = exampleJson.getString("answer"),
                )

                val quizJson = item.getJSONArray("quiz")
                val questions = buildList {
                    for (j in 0 until quizJson.length()) {
                        val question = quizJson.getJSONObject(j)
                        add(
                            DemoQuestion(
                                prompt = question.getString("prompt"),
                                options = question.getJSONArray("options").toStringList(),
                                correctIndex = question.getInt("correct"),
                                explanation = question.getString("explanation"),
                                difficulty = question.optInt("difficulty", 1),
                            )
                        )
                    }
                }

                add(
                    DemoChapter(
                        id = id,
                        title = item.getString("title"),
                        shortTitle = meta.shortTitle,
                        summary = item.getString("summary"),
                        emoji = meta.emoji,
                        accent = meta.accent,
                        accentSoft = meta.accentSoft,
                        progress = meta.progress,
                        duration = meta.duration,
                        level = item.optString("level", "8e année fondamentale"),
                        sections = sections,
                        keyPoints = item.getJSONArray("keyPoints").toStringList(),
                        example = example,
                        questions = questions,
                        subjectLabel = "Mathématiques",
                    )
                )
            }
        }
    }

    private fun fallback(): List<DemoChapter> = listOf(
        DemoChapter(
            id = "math8-fractions",
            title = "Les fractions",
            shortTitle = "Fractions",
            summary = "Une fraction exprime une part d'un tout. Apprends à la simplifier et à l'additionner.",
            emoji = "🍕",
            accent = Sun,
            accentSoft = SunSoft,
            progress = 0.72f,
            duration = "12 min",
            level = "8e année fondamentale",
            sections = listOf(
                DemoSection(
                    "Définition",
                    "Une fraction s'écrit a/b. Le dénominateur indique le nombre de parts égales, le numérateur le nombre de parts prises.",
                )
            ),
            keyPoints = listOf(
                "Le dénominateur ne doit jamais être égal à 0.",
                "Pour additionner, il faut le même dénominateur.",
            ),
            example = DemoExample(
                statement = "Aline mange 1/4 puis 2/4 d'un gâteau. Quelle part a-t-elle mangée ?",
                steps = listOf("1/4 + 2/4 = 3/4", "4/4 - 3/4 = 1/4"),
                answer = "Elle a mangé 3/4 du gâteau. Il reste 1/4.",
            ),
            questions = listOf(
                DemoQuestion(
                    prompt = "Quelle fraction est équivalente à 6/8 ?",
                    options = listOf("2/4", "3/4", "4/6", "1/2"),
                    correctIndex = 1,
                    explanation = "6 ÷ 2 = 3 et 8 ÷ 2 = 4, donc 6/8 = 3/4.",
                    difficulty = 1,
                )
            ),
            subjectLabel = "Mathématiques",
        )
    )

    private fun JSONArray.toStringList(): List<String> = buildList {
        for (i in 0 until length()) add(getString(i))
    }
}

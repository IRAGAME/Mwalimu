package bi.mwalimu.app.content

import java.text.Normalizer
import java.util.Locale

/**
 * Réponse locale construite à partir de la leçon déjà chargée.
 *
 * Elle ne remplace pas le tuteur pour les questions ouvertes. Elle sert aux
 * questions de cours simples (« qu'est-ce que la créativité ? », « quelles sont
 * les qualités d'un entrepreneur ? ») : la réponse est immédiate, fidèle au
 * contenu et ne dépend ni du modèle de langue ni de sa vitesse d'inférence.
 */
data class LessonAnswer(
    val text: String,
    val speechText: String = text,
    val sourceTitle: String,
    val warning: String = "Réponse reprise directement de la leçon.",
)

class LessonAnswerer(
    chapters: List<DemoChapter>,
) {
    private val chapters = chapters
    private val entrepreneurshipChapter = chapters.firstOrNull { chapter ->
        chapter.id == "ENT-G7-024"
    } ?: chapters.firstOrNull()
    private val frenchChapter = chapters.firstOrNull { chapter ->
        chapter.id == "FRA-G7-047"
    }

    private data class Quality(
        val id: String,
        val label: String,
        val keywords: List<String>,
        val definition: String,
        val why: String,
        val example: String,
        val sectionHeading: String,
    )

    private val qualities = listOf(
        Quality(
            id = "creativite",
            label = "La créativité",
            keywords = listOf(
                "creativite",
                "creatif",
                "idees nouvelles",
                "imaginer des idees",
            ),
            definition = "La créativité est la capacité d'imaginer des idées nouvelles. " +
                "L'entrepreneur créatif trouve un produit, un service ou une manière de vendre " +
                "qui sort de l'ordinaire.",
            why = "Elle aide l'entrepreneur à trouver une idée et à se distinguer.",
            example = "Une jeune fille transforme des fruits en jus : elle est créative.",
            sectionHeading = "Premières qualités",
        ),
        Quality(
            id = "remise-en-question",
            label = "La remise en question",
            keywords = listOf(
                "remise en question",
                "remettre en question",
                "changer d idee",
                "changer de methode",
            ),
            definition = "Savoir se remettre en question, c'est accepter de changer d'idée ou de " +
                "méthode quand une solution ne marche pas. L'entrepreneur écoute les remarques " +
                "et améliore son projet.",
            why = "Elle permet d'améliorer le projet et d'éviter de répéter une erreur.",
            example = "Un vendeur écoute les remarques de ses clients et change sa façon de " +
                "présenter ses produits.",
            sectionHeading = "Premières qualités",
        ),
        Quality(
            id = "vision",
            label = "La vision",
            keywords = listOf(
                "vision",
                "visionnaire",
                "avenir de son activite",
                "futur probable",
            ),
            definition = "Être visionnaire, c'est penser à l'avenir de son activité. " +
                "L'entrepreneur définit où il veut aller et prépare les étapes pour y arriver.",
            why = "Elle aide à fixer un cap et à préparer les étapes.",
            example = "Une couturière veut ouvrir un atelier dans deux ans et prépare déjà son " +
                "matériel.",
            sectionHeading = "Premières qualités",
        ),
        Quality(
            id = "determination",
            label = "La détermination",
            keywords = listOf(
                "determination",
                "determine",
                "courage",
                "abandonner",
                "perseverance",
                "perseverant",
            ),
            definition = "La détermination, c'est garder courage et rester fidèle à son objectif " +
                "malgré les difficultés. L'entrepreneur n'abandonne pas au premier obstacle.",
            why = "Elle aide à surmonter les difficultés.",
            example = "Ngerageze a appris un métier difficile et a continué malgré les obstacles.",
            sectionHeading = "Premières qualités",
        ),
        Quality(
            id = "organisation",
            label = "L'organisation",
            keywords = listOf(
                "organisation",
                "organise",
                "organiser",
                "planifier",
                "planification",
            ),
            definition = "L'organisation, c'est planifier les activités, le temps et les " +
                "ressources. L'entrepreneur sait ce qu'il doit faire, quand et avec quoi.",
            why = "Elle aide à ne pas perdre de temps ni d'argent.",
            example = "Une jeune fille calcule ses coûts, prépare ses bouteilles et respecte les " +
                "commandes.",
            sectionHeading = "Premières qualités",
        ),
        Quality(
            id = "patience",
            label = "La patience",
            keywords = listOf(
                "patience",
                "patient",
                "calme",
                "sans pression",
            ),
            definition = "La patience permet de travailler sans pression, dans le calme. " +
                "Certains résultats demandent du temps.",
            why = "Elle aide à attendre les résultats sans se décourager.",
            example = "Un réparateur de téléphones explique le problème et attend que le client " +
                "comprenne.",
            sectionHeading = "Autres qualités",
        ),
        Quality(
            id = "confiance-en-soi",
            label = "La confiance en soi",
            keywords = listOf(
                "confiance en soi",
                "confiance",
                "confiant",
                "sur de soi",
            ),
            definition = "La confiance en soi, c'est être fier et sûr de ses compétences. " +
                "L'entrepreneur croit en ce qu'il fait, tout en restant humble.",
            why = "Elle aide à agir et à présenter son projet.",
            example = "Un jeune réparateur explique calmement ce qu'il sait faire.",
            sectionHeading = "Autres qualités",
        ),
        Quality(
            id = "comprehension",
            label = "La compréhension",
            keywords = listOf(
                "comprehension",
                "comprendre",
                "accepter les autres",
                "bonne ambiance",
            ),
            definition = "La compréhension, c'est créer une bonne ambiance et accepter les autres " +
                "malgré leurs faiblesses. Un entrepreneur travaille avec des personnes différentes.",
            why = "Elle aide à travailler avec les autres.",
            example = "Un entrepreneur accepte les erreurs d'un apprenti et lui explique comment " +
                "faire mieux.",
            sectionHeading = "Autres qualités",
        ),
        Quality(
            id = "responsabilite",
            label = "La responsabilité",
            keywords = listOf(
                "responsabilite",
                "responsable",
                "repondre de ses actes",
                "tenir ses engagements",
            ),
            definition = "La responsabilité, c'est être capable de répondre de ses actes et de ses " +
                "décisions. L'entrepreneur tient ses engagements envers ses clients, ses employés " +
                "et ses partenaires.",
            why = "Elle aide à garder la confiance des clients.",
            example = "Une jeune fille respecte les commandes et rembourse son petit crédit.",
            sectionHeading = "Autres qualités",
        ),
        Quality(
            id = "leadership",
            label = "Le leadership",
            keywords = listOf(
                "leadership",
                "leader",
                "federer",
                "influencer",
                "groupe",
            ),
            definition = "Le leadership, c'est la capacité d'influencer et de fédérer un groupe " +
                "pour atteindre un but commun. L'entrepreneur entraîne les autres avec lui.",
            why = "Elle aide à travailler en équipe et à atteindre un but commun.",
            example = "Un jeune organise son équipe pour préparer un stand au marché.",
            sectionHeading = "Autres qualités",
        ),
    )

    /**
     * Retourne `null` si la question ne correspond pas clairement au contenu de
     * la leçon. Dans ce cas l'application garde le tuteur local.
     */
    fun answer(rawQuestion: String): LessonAnswer? {
        val question = normalize(rawQuestion)
        if (question.isBlank()) return null

        frenchAnswer(question)?.let { answer -> return answer }

        val chapter = entrepreneurshipChapter ?: return null
        val matchedQuality = qualities
            .flatMap { quality ->
                quality.keywords.map { keyword -> keyword to quality }
            }
            .filter { (keyword, _) -> question.contains(keyword) }
            .maxByOrNull { (keyword, _) -> keyword.length }
            ?.second

        if (matchedQuality != null) {
            val text = when {
                question.contains("pourquoi") || question.contains("importance") ->
                    "${matchedQuality.definition} ${matchedQuality.why}"

                question.contains("exemple") ->
                    "${matchedQuality.definition} Exemple : ${matchedQuality.example}"

                else -> matchedQuality.definition
            }
            return LessonAnswer(
                text = text,
                sourceTitle = "${chapter.title} · ${matchedQuality.sectionHeading}",
            )
        }

        if (isEntrepreneurDefinitionQuestion(question)) {
            return LessonAnswer(
                text = ENTREPRENEUR_DEFINITION,
                sourceTitle = "${chapter.title} · Définition",
            )
        }

        if (isQualityDefinitionQuestion(question)) {
            return LessonAnswer(
                text = QUALITY_DEFINITION,
                sourceTitle = "${chapter.title} · Définition",
            )
        }

        if (isImportanceQuestion(question)) {
            return LessonAnswer(
                text = IMPORTANCE_ANSWER,
                sourceTitle = "${chapter.title} · Pourquoi ces qualités sont importantes",
            )
        }

        if (isRecapQuestion(question)) {
            return LessonAnswer(
                text = RECAP_ANSWER,
                sourceTitle = "${chapter.title} · Répète avec moi",
            )
        }

        return null
    }

    /**
     * Réponses immédiates pour la leçon de français « Leur et leurs ».
     * La question est déjà normalisée (sans accents ni ponctuation).
     */
    private fun frenchAnswer(question: String): LessonAnswer? {
        val chapter = frenchChapter ?: return null
        if (!isFrenchQuestion(question)) return null

        val asksDifference = listOf(
            "difference", "differenc", "distinguer", "distingue", "distinguez",
            "comparer", "compare", "comparaison", "oppose", "contraire",
            "entre les deux", "l un et l autre",
        ).any { marker -> question.contains(marker) }
        val mentionsAdjective = question.contains("adjectif") || question.contains("possessif")
        val mentionsPronoun = question.contains("pronom") ||
            question.contains("objet indirect") ||
            question.contains("complement") ||
            question.contains("coi")
        val mentionsAccord = question.contains("accord") || question.contains("accorder")

        val text = when {
            question.contains("prononce") ||
                question.contains("prononciation") ||
                question.contains("oral") ->
                FRENCH_PRONUNCIATION

            asksDifference && mentionsAdjective && mentionsPronoun ->
                FRENCH_COMPARISON

            question.contains("singulier") || question.contains("devient") ->
                FRENCH_SINGULAR

            question.contains("prend") && question.contains(" s ") ->
                FRENCH_NO_S

            mentionsAdjective && mentionsPronoun ->
                FRENCH_COMPARISON

            mentionsPronoun && !mentionsAdjective ->
                FRENCH_PRONOUN

            mentionsAdjective && !mentionsPronoun ->
                FRENCH_ADJECTIVE

            mentionsAccord || question.contains("nom") ->
                FRENCH_ADJECTIVE

            question.contains("verbe") ->
                FRENCH_PRONOUN

            question.contains("exemple") || question.contains("phrase") ->
                FRENCH_EXAMPLE

            else -> FRENCH_RULE
        }

        return LessonAnswer(
            text = text,
            sourceTitle = "${chapter.title} · Règle",
        )
    }

    private fun isFrenchQuestion(question: String): Boolean {
        val words = question.split(' ')
        return words.any { word -> word == "leur" || word == "leurs" } ||
            question.contains("adjectif possessif") ||
            question.contains("pronom personnel") ||
            question.contains("adjectif") && question.contains("possessif") ||
            question.contains("pronom") ||
            question.contains("complement d objet indirect") ||
            question.contains("objet indirect") ||
            (question.contains("coi") && words.any { it == "coi" }) ||
            (question.contains("accord") && words.any { word -> word == "leur" || word == "leurs" || word == "adjectif" || word == "possessif" || word == "pronom" })
    }

    /**
     * Réponse de cadrage lorsque la question sort du contenu des leçons.
     *
     * Elle évite d'attendre le modèle de langue pour une question hors sujet.
     * Le tuteur reste dans son rôle : expliquer les leçons disponibles.
     */
    fun fallbackAnswer(): LessonAnswer {
        val subjects = chapters.map { chapter -> chapter.subjectLabel }.distinct()
        val scope = if (subjects.isEmpty()) {
            "les leçons disponibles"
        } else {
            "les leçons en " + subjects.joinToString(" et en ") { subject ->
                subject.lowercase(Locale.FRENCH)
            }
        }
        val sourceTitle = if (chapters.size > 1) {
            "Leçons disponibles"
        } else {
            chapters.firstOrNull()?.title ?: "Leçon en cours"
        }
        return LessonAnswer(
            text = "Je suis MWALIMU, ton tuteur de 7e année. Je réponds à partir de $scope. " +
                "Pose-moi une question sur une leçon, une définition, un exemple ou une règle. " +
                "Tu peux par exemple me demander : « Quelles sont les qualités d'un entrepreneur ? » " +
                "ou « Quand écrit-on leur ou leurs ? »",
            sourceTitle = sourceTitle,
            warning = "Le tuteur reste dans le cadre des leçons.",
        )
    }

    private fun isEntrepreneurDefinitionQuestion(question: String): Boolean =
        question.contains("entrepreneur") &&
            listOf(
                "qu est ce",
                "definition",
                "definis",
                "c est quoi",
                "explique",
                "veut dire",
            ).any { marker -> question.contains(marker) }

    private fun isQualityDefinitionQuestion(question: String): Boolean =
        question.contains("qualite") &&
            listOf(
                "qu est ce",
                "definition",
                "definis",
                "c est quoi",
                "explique",
                "veut dire",
            ).any { marker -> question.contains(marker) }

    private fun isImportanceQuestion(question: String): Boolean =
        (question.contains("pourquoi") || question.contains("importance")) &&
            (question.contains("qualite") || question.contains("entrepreneur"))

    private fun isRecapQuestion(question: String): Boolean =
        listOf(
            "qualites",
            "qualite",
            "liste",
            "combien",
            "recap",
            "recapitul",
            "resume",
        ).any { marker -> question.contains(marker) }

    private fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
        return decomposed
            .replace(DIACRITICS, "")
            .lowercase(Locale.FRENCH)
            .replace(NON_ALPHANUMERIC, " ")
            .trim()
    }

    private companion object {
        val DIACRITICS = Regex("\\p{M}+")
        val NON_ALPHANUMERIC = Regex("[^a-z0-9]+")

        const val ENTREPRENEUR_DEFINITION =
            "Un entrepreneur est une personne qui imagine, organise et réalise une activité " +
                "pour créer de la valeur. Il peut vendre un produit, rendre un service ou " +
                "transformer une ressource. Une qualité est une manière d'être ou d'agir qui " +
                "aide à réussir."

        const val QUALITY_DEFINITION =
            "Une qualité est une manière d'être ou d'agir qui aide à réussir. " +
                "Elle se voit dans les choix et les comportements de tous les jours."

        const val IMPORTANCE_ANSWER =
            "Ces qualités sont importantes parce qu'une activité ne repose pas seulement sur " +
                "une bonne idée. Il faut aussi agir, persévérer, s'organiser et travailler avec " +
                "les autres. Une qualité ne remplace pas les autres."

        const val RECAP_ANSWER =
            "Un entrepreneur développe dix qualités : la créativité, la remise en question, " +
                "la vision, la détermination, l'organisation, la patience, la confiance en soi, " +
                "la compréhension, la responsabilité et le leadership. Ces qualités l'aident à " +
                "imaginer, organiser et réaliser son activité."

        const val FRENCH_RULE =
            "Le mot « leur » a deux emplois. Devant un nom, c'est un adjectif possessif : " +
                "il s'accorde avec ce nom. On écrit « leur », sans s, pour un nom singulier, " +
                "et « leurs », avec un s, pour un nom pluriel. Exemple : « leur cahier », sans s ; " +
                "« leurs cahiers », avec s. Avec un verbe, c'est un pronom personnel : il remplace " +
                "« à eux » ou « à elles » et s'écrit toujours « leur », sans s. Exemple : " +
                "« Je leur parle. » Au singulier, le pronom devient « lui » : « Je lui parle. »"

        const val FRENCH_ADJECTIVE =
            "« Leur » est un adjectif possessif quand il est suivi d'un nom. Il s'accorde avec " +
                "ce nom, pas avec la personne qui possède. Devant un nom au singulier, on écrit " +
                "« leur », sans s : « leur crayon ». Devant un nom au pluriel, on écrit « leurs », " +
                "avec un s : « leurs cahiers ». Exemple : « Les enfants aiment leur mère » " +
                "(une seule mère), mais « Les enfants aiment leurs parents » (plusieurs parents)."

        const val FRENCH_PRONOUN =
            "« Leur » est un pronom personnel quand il est employé avec un verbe. Il remplace " +
                "un complément d'objet indirect pluriel : « à eux » ou « à elles ». Il s'écrit " +
                "toujours « leur », sans s, même quand il représente plusieurs personnes. Exemple : " +
                "« Je vais leur chanter des cantiques » veut dire « je vais chanter des cantiques " +
                "à eux ou à elles ». Au singulier, il devient « lui » : « Je lui parle. »"

        const val FRENCH_EXAMPLE =
            "Exemple : « Les enfants regardent des oiseaux qui construisent leur nid près de leur " +
                "maison. » « Nid » et « maison » sont au singulier, donc on écrit « leur », sans s. " +
                "Dans « Les élèves dessinent dans leurs cahiers », « cahiers » est au pluriel, donc " +
                "on écrit « leurs », avec un s. Dans « Je vais leur chanter des cantiques », " +
                "« leur » est un pronom personnel devant le verbe et s'écrit sans s."

        const val FRENCH_SINGULAR =
            "Au singulier, le pronom personnel « leur » devient « lui » : « Je lui parle » " +
                "signifie « je parle à lui ou à elle ». L'adjectif possessif, lui, reste « leur », " +
                "sans s, devant un nom singulier : « leur cahier »."

        const val FRENCH_PRONUNCIATION =
            "À l'oral, « leur » et « leurs » se prononcent de la même façon : le s de « leurs » " +
                "ne s'entend pas. Pour éviter la confusion, je précise toujours « leur », sans s, " +
                "et « leurs », avec un s. C'est l'écriture qui change, pas la prononciation."

        const val FRENCH_NO_S =
            "Non. Le pronom personnel « leur » s'écrit toujours sans s, même quand il " +
                "remplace plusieurs personnes : « Je leur parle » (à eux, à elles). Le s de " +
                "« leurs » n'apparaît que dans l'adjectif possessif devant un nom pluriel : " +
                "« leurs cahiers », avec un s."

        const val FRENCH_COMPARISON =
            "« Leur » peut être un adjectif possessif ou un pronom personnel.\n" +
                "• Adjectif possessif : il est suivi d'un nom et indique à qui appartient ce nom. " +
                "Il s'accorde avec le nom : « leur » sans s devant un nom singulier (« leur cahier »), " +
                "« leurs » avec un s devant un nom pluriel (« leurs cahiers »).\n" +
                "• Pronom personnel : il est employé avec un verbe et remplace « à eux » ou « à elles » " +
                "(un complément d'objet indirect pluriel). Il s'écrit toujours « leur », sans s : " +
                "« Je leur parle ». Au singulier, il devient « lui » : « Je lui parle ».\n" +
                "Astuce : regarde le mot qui suit « leur ». Si c'est un nom, c'est un adjectif possessif ; " +
                "si c'est un verbe, c'est un pronom personnel."
    }
}

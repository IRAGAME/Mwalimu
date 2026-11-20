package bi.mwalimu.education.core

import bi.mwalimu.education.core.api.EducationCore
import bi.mwalimu.education.core.api.EducationCoreException
import bi.mwalimu.education.core.api.LessonResult
import bi.mwalimu.education.core.api.LessonSummary
import bi.mwalimu.education.core.api.ResourceResult
import bi.mwalimu.education.core.api.ResourceState
import bi.mwalimu.education.core.api.SearchContentType
import bi.mwalimu.education.core.api.SearchFilters
import bi.mwalimu.education.core.api.SearchHit
import bi.mwalimu.education.core.model.Availability
import bi.mwalimu.education.core.model.EducationModule
import bi.mwalimu.education.core.model.Exercise
import bi.mwalimu.education.core.model.ExerciseId
import bi.mwalimu.education.core.model.Lesson
import bi.mwalimu.education.core.model.LessonId
import bi.mwalimu.education.core.model.Library
import bi.mwalimu.education.core.model.LibraryEntry
import bi.mwalimu.education.core.model.ModuleId
import bi.mwalimu.education.core.model.ModuleLessonRef
import bi.mwalimu.education.core.model.Progress
import bi.mwalimu.education.core.model.ProgressStore
import bi.mwalimu.education.core.model.Resource
import bi.mwalimu.education.core.model.ResourceAvailability
import bi.mwalimu.education.core.model.ResourceId
import bi.mwalimu.education.core.model.ValidationReport
import bi.mwalimu.education.core.repository.ContentLoadException
import bi.mwalimu.education.core.repository.ContentSource
import bi.mwalimu.education.core.repository.EducationContentRepository
import bi.mwalimu.education.core.repository.ModuleBundle
import bi.mwalimu.education.core.validation.ContentValidator
import kotlinx.serialization.json.contentOrNull
import java.text.Normalizer
import java.util.Locale
import kotlin.math.ln

/**
 * Default offline implementation. It only reads a ContentSource and a progress
 * store; no network, AI engine, Android API or executable module code is used.
 */
class DefaultEducationCore(
    source: ContentSource,
    private val progressStore: ProgressStore? = null,
) : EducationCore {
    private val repository = EducationContentRepository(source)
    private val validator = ContentValidator(source)

    override fun library(): Library = repository.loadLibrary()

    override fun module(moduleId: ModuleId): EducationModule? {
        val entry = repository.findModule(library(), moduleId) ?: return null
        return repository.loadModule(entry)
    }

    override fun lesson(lessonId: LessonId): LessonResult {
        val match = findLesson(lessonId) ?: return LessonResult.Missing(lessonId)
        val (entry, ref) = match
        when (ref.availability) {
            Availability.PLANNED -> return LessonResult.Planned(LessonSummary.from(entry.moduleId, ref))
            Availability.MISSING -> return LessonResult.NotAvailable(
                lessonId,
                "La leçon est déclarée MISSING dans module.json ; aucun contenu de substitution n'est fourni.",
            )
            Availability.AVAILABLE -> Unit
        }
        return try {
            val bundle = repository.loadBundle(entry)
            val outcome = validator.validate(bundle)
            if (!outcome.isSuccess) {
                LessonResult.Invalid(lessonId, outcome.issues())
            } else {
                val lesson = bundle.lessons[lessonId]
                if (lesson == null) {
                    LessonResult.Missing(lessonId)
                } else {
                    LessonResult.Available(lesson, resourceStates(bundle, lesson))
                }
            }
        } catch (error: ContentLoadException) {
            LessonResult.Invalid(lessonId, error.issues)
        }
    }

    override fun resource(resourceId: ResourceId): ResourceResult {
        val library = library()
        for (entry in library.modules) {
            val bundle = try {
                repository.loadBundle(entry)
            } catch (error: ContentLoadException) {
                return ResourceResult.Invalid(resourceId, error.issues)
            }
            val resource = bundle.resources.resources.firstOrNull { it.resourceId == resourceId }
                ?: continue
            if (resource.availability == ResourceAvailability.MISSING) {
                return ResourceResult.Missing(resourceId)
            }
            val outcome = validator.validate(bundle)
            return if (outcome.isSuccess) {
                ResourceResult.Available(resource)
            } else {
                ResourceResult.Invalid(resourceId, outcome.issues())
            }
        }
        return ResourceResult.Missing(resourceId)
    }

    override fun exercise(exerciseId: ExerciseId): Exercise? {
        val library = library()
        for (entry in library.modules) {
            val bundle = try {
                repository.loadBundle(entry)
            } catch (_: ContentLoadException) {
                continue
            }
            bundle.allExercises.firstOrNull { it.exerciseId == exerciseId }?.let { return it }
        }
        return null
    }

    override fun search(query: String, filters: SearchFilters): List<SearchHit> {
        val searchQuery = SearchQuery.from(query)
        if (searchQuery.isEmpty) return emptyList()
        val results = mutableListOf<SearchHit>()
        for (entry in library().modules) {
            if (filters.moduleId != null && entry.moduleId != filters.moduleId) continue
            if (filters.statuses.isNotEmpty() && entry.status !in filters.statuses) continue
            val module = try {
                repository.loadModule(entry)
            } catch (_: ContentLoadException) {
                continue
            }
            if (filters.country != null && module.country != filters.country) continue
            if (filters.grade != null && module.grade != filters.grade) continue
            if (filters.subject != null && module.subject != filters.subject) continue
            if (filters.language != null &&
                module.languages.content.value != filters.language &&
                module.languages.instruction.value != filters.language
            ) {
                continue
            }
            val moduleMatch = searchQuery.score(module.title)
                .coerceAtLeast(searchQuery.score(module.description))
            if (moduleMatch > 0.0 && selected(SearchContentType.MODULE, filters)) {
                results += SearchHit(
                    moduleId = module.moduleId,
                    lessonId = null,
                    title = module.title,
                    excerpt = excerpt(module.description, searchQuery),
                    score = 2.5 * moduleMatch,
                    type = SearchContentType.MODULE,
                    contentId = module.moduleId.value,
                )
            }
            val bundle = try {
                repository.loadBundle(entry)
            } catch (_: ContentLoadException) {
                null
            }
            for (ref in module.lessons) {
                if (filters.statuses.isNotEmpty() && ref.status !in filters.statuses) continue
                val lesson = bundle?.lessons?.get(ref.lessonId)
                val titleMatch = searchQuery.score(ref.title)
                val lessonText = lesson?.let { lessonText(it) }.orEmpty()
                val bodyMatch = searchQuery.score(lessonText)
                if ((titleMatch > 0.0 || bodyMatch > 0.0) && selected(SearchContentType.LESSON, filters)) {
                    results += SearchHit(
                        moduleId = module.moduleId,
                        lessonId = ref.lessonId,
                        title = ref.title,
                        excerpt = excerpt(if (bodyMatch > 0.0) lessonText else ref.title, searchQuery),
                        score = 1.0 + 1.2 * titleMatch + 0.8 * bodyMatch,
                        type = SearchContentType.LESSON,
                        contentId = ref.lessonId.value,
                    )
                }
                if (lesson == null) continue
                if (selected(SearchContentType.EXERCISE, filters)) {
                    for (exercise in lesson.exercises) {
                        val text = exerciseSearchText(exercise)
                        val match = searchQuery.score(text)
                        if (match > 0.0) {
                            results += SearchHit(
                                moduleId = module.moduleId,
                                lessonId = ref.lessonId,
                                title = exercise.prompt.take(120),
                                excerpt = excerpt(text, searchQuery),
                                score = 1.4 * match,
                                type = SearchContentType.EXERCISE,
                                contentId = exercise.exerciseId.value,
                            )
                        }
                    }
                }
                if (selected(SearchContentType.ASSESSMENT, filters)) {
                    val assessment = lesson.assessment
                    val match = assessment?.let { searchQuery.score(it.title) } ?: 0.0
                    if (assessment != null && match > 0.0) {
                        results += SearchHit(
                            moduleId = module.moduleId,
                            lessonId = ref.lessonId,
                            title = assessment.title,
                            excerpt = assessment.title,
                            score = 1.3 * match,
                            type = SearchContentType.ASSESSMENT,
                            contentId = assessment.assessmentId.value,
                        )
                    }
                }
            }
            if (bundle != null) {
                if (selected(SearchContentType.ASSESSMENT, filters)) {
                    for (assessment in bundle.assessments.assessments) {
                        val text = "${assessment.title}\n${assessment.instructions}"
                        val match = searchQuery.score(text)
                        if (match > 0.0) {
                            results += SearchHit(
                                moduleId = module.moduleId,
                                lessonId = assessment.lessonIds.firstOrNull(),
                                title = assessment.title,
                                excerpt = excerpt(text, searchQuery),
                                score = 1.4 * match,
                                type = SearchContentType.ASSESSMENT,
                                contentId = assessment.assessmentId.value,
                            )
                        }
                    }
                }
                if (selected(SearchContentType.COMPETENCY, filters)) {
                    for (competency in bundle.metadata.competencies) {
                        val text = "${competency.label}\n${competency.description.orEmpty()}"
                        val match = searchQuery.score(text)
                        if (match > 0.0) {
                            results += SearchHit(
                                moduleId = module.moduleId,
                                lessonId = null,
                                title = competency.label,
                                excerpt = excerpt(text, searchQuery),
                                score = 1.3 * match,
                                type = SearchContentType.COMPETENCY,
                                contentId = competency.competencyId.value,
                            )
                        }
                    }
                }
                if (selected(SearchContentType.RESOURCE, filters)) {
                    for (resource in bundle.resources.resources) {
                        if (filters.language != null && resource.language.value != filters.language) continue
                        val text = "${resource.name}\n${resource.description}\n${resource.altText.orEmpty()}"
                        val match = searchQuery.score(text)
                        if (match > 0.0) {
                            results += SearchHit(
                                moduleId = module.moduleId,
                                lessonId = resource.lessonIds.firstOrNull(),
                                title = resource.name,
                                excerpt = excerpt(text, searchQuery),
                                score = 1.3 * match,
                                type = SearchContentType.RESOURCE,
                                contentId = resource.resourceId.value,
                            )
                        }
                    }
                }
            }
        }
        return results.sortedWith(compareByDescending<SearchHit> { it.score }.thenBy { it.title })
    }

    private data class SearchQuery(
        val raw: String,
        val normalized: String,
        val terms: List<String>,
    ) {
        val isEmpty: Boolean get() = normalized.isEmpty()

        fun score(text: String): Double {
            val candidate = normalizeForSearch(text)
            if (candidate.isEmpty()) return 0.0
            if (normalized.isNotEmpty() && candidate.contains(normalized)) return 1.0
            if (terms.isEmpty()) return 0.0
            val matched = terms.count { term -> candidate.matchesTerm(term) }
            return if (matched == 0) 0.0 else matched.toDouble() / terms.size
        }

        private fun String.matchesTerm(term: String): Boolean =
            contains(term) || (term.length > 4 && term.endsWith("s") && contains(term.dropLast(1)))

        companion object {
            private val NON_ALPHANUMERIC = Regex("[^a-z0-9]+")
            private val STOP_WORDS = setOf(
                "le", "la", "les", "de", "des", "du", "un", "une", "et", "ou",
                "a", "au", "aux", "en", "dans", "pour", "par", "sur", "avec",
                "sans", "ce", "cet", "cette", "ces", "que", "qui", "quoi",
                "comment", "pourquoi", "combien", "est", "sont", "quel",
                "quelle", "quels", "quelles", "je", "tu", "il", "elle", "on",
                "nous", "vous", "ils", "elles", "mon", "ma", "mes", "ton",
                "ta", "tes", "son", "sa", "ses", "notre", "votre", "leur",
                "leurs", "se", "ne", "pas", "plus", "moins", "tres", "bien",
                "tout", "tous", "toute", "toutes", "faire", "dit", "donne",
                "peux", "peut", "veux", "veut", "sais", "savoir", "explique",
                "expliquer", "aide", "aider", "stp", "svp",
            )

            fun from(raw: String): SearchQuery {
                val normalized = normalizeForSearch(raw.trim())
                val terms = normalized
                    .split(NON_ALPHANUMERIC)
                    .filter { term -> term.length >= 2 && term !in STOP_WORDS }
                    .distinct()
                return SearchQuery(raw.trim(), normalized, terms)
            }
        }
    }

    private fun selected(type: SearchContentType, filters: SearchFilters): Boolean =
        filters.types.isEmpty() || type in filters.types

    private fun lessonText(lesson: Lesson): String = buildString {
        append(lesson.title).append('\n').append(lesson.description).append('\n')
        lesson.objectives.forEach { append(it.text).append('\n') }
        lesson.content.forEach { block -> block.text?.let { append(it).append('\n') } }
        lesson.activities.forEach {
            append(it.title).append('\n').append(it.instructions).append('\n')
        }
    }

    private fun exerciseSearchText(exercise: Exercise): String = buildString {
        append(exercise.prompt).append('\n')
        exercise.expectedText?.let { append(it).append('\n') }
        exercise.choices.forEach { append(it.label).append('\n') }
        exercise.matchingPairs.forEach { append(it.left).append(' ').append(it.right).append('\n') }
        exercise.feedback?.let { feedback ->
            append(feedback.correct.orEmpty()).append('\n')
            append(feedback.incorrect.orEmpty()).append('\n')
            append(feedback.explanation.orEmpty())
        }
    }

    private fun excerpt(text: String, query: SearchQuery): String {
        val units = text
            .split(Regex("\\n+"))
            .map { line -> line.trim() }
            .filter { line -> line.isNotEmpty() }
        if (units.isEmpty()) return ""

        val terms = query.terms
        if (terms.isEmpty()) {
            return truncateExcerpt(units.first())
        }

        val normalizedUnits = units.map(::normalizeForSearch)
        // Un terme présent dans presque tous les paragraphes (« lac ») est
        // moins discriminant qu'un terme rare (« menacé », « érosion »).
        // Cette pondération évite de choisir l'introduction au lieu du
        // paragraphe qui répond réellement à la question.
        val documentFrequency = terms.map { term ->
            normalizedUnits.count { unit -> countOccurrences(unit, term) > 0 }
        }
        val totalUnits = normalizedUnits.size.toDouble()
        val inverseDocumentFrequency = documentFrequency.map { frequency ->
            ln((totalUnits + 1.0) / (frequency + 1.0)) + 1.0
        }

        var bestIndex = 0
        var bestScore = 0.0
        normalizedUnits.forEachIndexed { index, unit ->
            var score = if (query.normalized.isNotEmpty() && unit.contains(query.normalized)) {
                10.0
            } else {
                0.0
            }
            terms.forEachIndexed { termIndex, term ->
                val count = countOccurrences(unit, term)
                if (count > 0) {
                    score += (1.0 + ln(count.toDouble())) *
                        inverseDocumentFrequency[termIndex]
                }
            }
            if (score > bestScore) {
                bestScore = score
                bestIndex = index
            }
        }
        return truncateExcerpt(units[bestIndex])
    }

    private fun countOccurrences(text: String, term: String): Int {
        if (term.isEmpty()) return 0
        fun count(needle: String): Int {
            var occurrences = 0
            var index = 0
            while (true) {
                val found = text.indexOf(needle, index)
                if (found < 0) break
                occurrences += 1
                index = found + needle.length
            }
            return occurrences
        }

        val direct = count(term)
        if (direct > 0) return direct
        return if (term.length > 4 && term.endsWith("s")) {
            count(term.dropLast(1))
        } else {
            0
        }
    }

    private fun truncateExcerpt(text: String): String {
        val limit = 700
        if (text.length <= limit) return text
        return text.take(limit).trimEnd() + "…"
    }

    override fun progress(lessonId: LessonId): Progress? = progressStore?.get(lessonId)

    override fun saveProgress(progress: Progress): Result<Unit> =
        progressStore?.save(progress)
            ?: Result.failure(
                EducationCoreException(
                    "Aucun ProgressStore n'est configuré ; la progression ne peut pas être enregistrée.",
                ),
            )

    override fun validationReport(moduleId: ModuleId): ValidationReport? {
        val entry = repository.findModule(library(), moduleId) ?: return null
        return repository.loadBundle(entry).validationReport
    }

    private fun findLesson(lessonId: LessonId): Pair<LibraryEntry, ModuleLessonRef>? {
        for (entry in library().modules) {
            val module = try {
                repository.loadModule(entry)
            } catch (_: ContentLoadException) {
                continue
            }
            val ref = module.lessons.firstOrNull { it.lessonId == lessonId }
            if (ref != null) return entry to ref
        }
        return null
    }

    private fun resourceStates(bundle: ModuleBundle, lesson: Lesson): List<ResourceState> {
        val ids = linkedSetOf<ResourceId>()
        ids += lesson.resourceIds
        lesson.content.mapNotNull { it.resourceId }.forEach { ids += it }
        lesson.activities.forEach { activity ->
            ids += activity.resourceIds
            activity.boardActions.forEach { action ->
                val payload = action.payload
                (payload["resource_id"] as? kotlinx.serialization.json.JsonPrimitive)
                    ?.contentOrNull
                    ?.let { value ->
                        if (bi.mwalimu.education.core.model.IdentifierRules.RESOURCE.matches(value)) {
                            ids += ResourceId(value)
                        }
                    }
                (payload["choices"] as? kotlinx.serialization.json.JsonArray)?.forEach { element ->
                    val choice = element as? kotlinx.serialization.json.JsonObject ?: return@forEach
                    (choice["resource_id"] as? kotlinx.serialization.json.JsonPrimitive)
                        ?.contentOrNull
                        ?.let { value ->
                            if (bi.mwalimu.education.core.model.IdentifierRules.RESOURCE.matches(value)) {
                                ids += ResourceId(value)
                            }
                        }
                }
            }
        }
        lesson.exercises.forEach { exercise ->
            ids += exercise.resourceIds
            exercise.choices.mapNotNull { it.resourceId }.forEach { ids += it }
        }
        lesson.remediation?.resourceIds?.forEach { ids += it }

        return ids.map { id ->
            val resource = bundle.resources.resources.firstOrNull { it.resourceId == id }
            when {
                resource == null -> ResourceState.Missing(id)
                resource.availability == ResourceAvailability.MISSING -> ResourceState.Missing(id)
                else -> ResourceState.Available(resource)
            }
        }
    }
}

private fun normalizeForSearch(value: String): String =
    Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

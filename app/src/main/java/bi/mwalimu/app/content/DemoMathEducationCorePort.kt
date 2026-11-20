package bi.mwalimu.app.content

import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.ActivityId
import bi.mwalimu.orchestrator.model.AnswerSpec
import bi.mwalimu.orchestrator.model.Competency
import bi.mwalimu.orchestrator.model.CompetencyId
import bi.mwalimu.orchestrator.model.CompletionRule
import bi.mwalimu.orchestrator.model.CurriculumSearchRequest
import bi.mwalimu.orchestrator.model.CurriculumSearchResult
import bi.mwalimu.orchestrator.model.DifficultyLevel
import bi.mwalimu.orchestrator.model.EducationCoreCapabilities
import bi.mwalimu.orchestrator.model.Exercise
import bi.mwalimu.orchestrator.model.ExerciseId
import bi.mwalimu.orchestrator.model.ExerciseOption
import bi.mwalimu.orchestrator.model.ExerciseType
import bi.mwalimu.orchestrator.model.GradeLevel
import bi.mwalimu.orchestrator.model.Hint
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.LearningObjective
import bi.mwalimu.orchestrator.model.LearningResource
import bi.mwalimu.orchestrator.model.Lesson
import bi.mwalimu.orchestrator.model.LessonActivityType
import bi.mwalimu.orchestrator.model.LessonId
import bi.mwalimu.orchestrator.model.LessonPlan
import bi.mwalimu.orchestrator.model.ModuleId
import bi.mwalimu.orchestrator.model.ObjectiveId
import bi.mwalimu.orchestrator.model.PassageId
import bi.mwalimu.orchestrator.model.PlannedActivity
import bi.mwalimu.orchestrator.model.Provenance
import bi.mwalimu.orchestrator.model.ResourceId
import bi.mwalimu.orchestrator.model.ResourceType
import bi.mwalimu.orchestrator.model.SearchHit
import bi.mwalimu.orchestrator.model.SourceType
import bi.mwalimu.orchestrator.model.ValidationStatus
import bi.mwalimu.orchestrator.spi.EducationCorePort
import java.text.Normalizer
import java.util.Locale

/**
 * Adaptateur de démonstration pour le contenu mathématique embarqué dans
 * l'application.
 *
 * Ce n'est pas l'Education Core officiel : il expose le même port pour que
 * l'Orchestrateur puisse être testé et utilisé avec les quatre chapitres de
 * démonstration. La provenance reste explicitement RECONSTRUCTED.
 */
class DemoMathEducationCorePort(
    chapters: List<DemoChapter>,
) : EducationCorePort {

    private val chapters = chapters
    private val chapterById = chapters.associateBy { chapter -> chapter.id }
    private val exerciseIndex = buildMap<String, ExerciseLocation> {
        chapters.forEach { chapter ->
            chapter.questions.forEachIndexed { index, question ->
                put(
                    exerciseId(chapter, index).value,
                    ExerciseLocation(
                        chapterId = chapter.id,
                        questionIndex = index,
                        question = question,
                    ),
                )
            }
        }
    }

    override suspend fun capabilities(): OrchestratorResult<EducationCoreCapabilities> =
        OrchestratorResult.Success(
            EducationCoreCapabilities(
                coreVersion = CORE_VERSION,
                apiVersion = "1.0",
                supportedLanguages = setOf(LANGUAGE),
                supportedGrades = setOf(GRADE),
            ),
        )

    override suspend fun search(
        request: CurriculumSearchRequest,
    ): OrchestratorResult<CurriculumSearchResult> {
        if (request.language != LANGUAGE) {
            return OrchestratorResult.Success(
                CurriculumSearchResult(hits = emptyList(), coreVersion = CORE_VERSION),
            )
        }
        if (request.filters.grade != null && request.filters.grade != GRADE) {
            return OrchestratorResult.Success(
                CurriculumSearchResult(hits = emptyList(), coreVersion = CORE_VERSION),
            )
        }
        if (request.filters.moduleId != null && request.filters.moduleId != MODULE_ID) {
            return OrchestratorResult.Success(
                CurriculumSearchResult(hits = emptyList(), coreVersion = CORE_VERSION),
            )
        }
        val allowedStatuses = request.filters.validationStatuses
        if (allowedStatuses.isNotEmpty() && RECONSTRUCTED !in allowedStatuses) {
            return OrchestratorResult.Success(
                CurriculumSearchResult(hits = emptyList(), coreVersion = CORE_VERSION),
            )
        }
        val tokens = searchTokens(request.query)
        if (tokens.isEmpty()) {
            return OrchestratorResult.Success(
                CurriculumSearchResult(hits = emptyList(), coreVersion = CORE_VERSION),
            )
        }
        val selectedChapterIds = request.filters.lessonId?.let { lessonId ->
            setOf(lessonId.value)
        }
        val hits = chapters
            .asSequence()
            .filter { chapter ->
                selectedChapterIds == null || chapter.id in selectedChapterIds
            }
            .flatMap { chapter ->
                candidates(chapter).asSequence().map { candidate -> chapter to candidate }
            }
            .mapNotNull { (chapter, candidate) ->
                val matches = tokens.count { token -> token in candidate.searchableText }
                if (matches == 0) return@mapNotNull null
                val ratio = matches.toDouble() / tokens.size.toDouble()
                val score = (candidate.baseScore * (0.55 + 0.45 * ratio))
                    .coerceIn(0.05, 1.0)
                SearchHit(
                    passageId = PassageId(candidate.passageId),
                    resourceId = ResourceId(resourceId(chapter.id)),
                    lessonId = LessonId(chapter.id),
                    title = candidate.title,
                    excerpt = candidate.text,
                    score = score,
                    language = LANGUAGE,
                    validationStatus = RECONSTRUCTED,
                    locator = candidate.locator,
                    provenance = PROVENANCE,
                )
            }
            .sortedByDescending { hit -> hit.score }
            .take(request.limit.coerceAtLeast(1))
            .toList()
        return OrchestratorResult.Success(
            CurriculumSearchResult(hits = hits, coreVersion = CORE_VERSION),
        )
    }

    override suspend fun getLesson(
        lessonId: LessonId,
        language: LanguageCode,
    ): OrchestratorResult<Lesson> {
        if (language != LANGUAGE) return unsupportedLanguage()
        val chapter = chapterById[lessonId.value] ?: return notFound("Leçon", lessonId.value)
        return OrchestratorResult.Success(chapter.toLesson())
    }

    override suspend fun getLessonPlan(
        lessonId: LessonId,
        language: LanguageCode,
    ): OrchestratorResult<LessonPlan> {
        if (language != LANGUAGE) return unsupportedLanguage()
        val chapter = chapterById[lessonId.value] ?: return notFound("Leçon", lessonId.value)
        return OrchestratorResult.Success(chapter.toPlan())
    }

    override suspend fun getExercise(exerciseId: ExerciseId): OrchestratorResult<Exercise> {
        val location = exerciseIndex[exerciseId.value]
            ?: return notFound("Exercice", exerciseId.value)
        val chapter = chapterById[location.chapterId]
            ?: return notFound("Leçon", location.chapterId)
        val options = location.question.options.mapIndexed { index, text ->
            ExerciseOption(
                optionId = optionId(index),
                text = text,
            )
        }
        val correctOption = optionId(location.question.correctIndex)
        val answerSpec = if (correctOption in options.map { option -> option.optionId }) {
            AnswerSpec.MultipleChoice(correctOptionIds = setOf(correctOption))
        } else {
            AnswerSpec.Rubric(listOf("Réponse à revoir manuellement."))
        }
        return OrchestratorResult.Success(
            Exercise(
                exerciseId = ExerciseId(exerciseId.value),
                lessonId = LessonId(chapter.id),
                activityId = exerciseActivityId(chapter),
                competencyId = competencyId(chapter),
                prompt = location.question.prompt,
                type = ExerciseType.MULTIPLE_CHOICE,
                options = options,
                answerSpec = answerSpec,
                hints = emptyList<Hint>(),
                explanation = location.question.explanation,
                difficulty = when (location.question.difficulty) {
                    0, 1 -> DifficultyLevel.SUPPORTED
                    2 -> DifficultyLevel.STANDARD
                    else -> DifficultyLevel.CHALLENGE
                },
                language = LANGUAGE,
                validationStatus = RECONSTRUCTED,
                provenance = PROVENANCE,
            ),
        )
    }

    override suspend fun getResource(
        resourceId: ResourceId,
    ): OrchestratorResult<LearningResource> {
        val chapterId = resourceId.value.removePrefix(RESOURCE_PREFIX)
        val chapter = chapterById[chapterId]
            ?: return notFound("Ressource", resourceId.value)
        return OrchestratorResult.Success(
            LearningResource(
                resourceId = ResourceId(resourceId(chapter.id)),
                type = ResourceType.TEXT,
                title = chapter.title,
                localAssetId = "curriculum/math_8e.json#${chapter.id}",
                mimeType = "application/json",
                language = LANGUAGE,
                validationStatus = RECONSTRUCTED,
                provenance = PROVENANCE,
            ),
        )
    }

    private fun DemoChapter.toLesson(): Lesson {
        val competencyId = competencyId(this)
        val objectiveId = objectiveId(this)
        return Lesson(
            lessonId = LessonId(id),
            moduleId = MODULE_ID,
            title = title,
            language = LANGUAGE,
            grade = GRADE,
            objectives = listOf(
                LearningObjective(
                    objectiveId = objectiveId,
                    description = summary,
                    competencyId = competencyId,
                    successCriteria = keyPoints.take(3),
                ),
            ),
            competencies = listOf(
                Competency(
                    competencyId = competencyId,
                    label = title,
                    description = summary,
                ),
            ),
            resourceIds = listOf(ResourceId(resourceId(id))),
            summary = summary,
            validationStatus = RECONSTRUCTED,
            provenance = PROVENANCE,
            version = CONTENT_VERSION,
        )
    }

    private fun DemoChapter.toPlan(): LessonPlan {
        val chapter = this
        return LessonPlan(
            lessonId = LessonId(id),
            activities = buildList {
                add(
                    PlannedActivity(
                        activityId = explanationActivityId(chapter),
                        type = LessonActivityType.EXPLANATION,
                        title = "Découvrir la notion",
                        objectiveIds = listOf(objectiveId(chapter)),
                        resourceIds = listOf(ResourceId(resourceId(id))),
                        estimatedDurationSeconds = 240,
                        completionRule = CompletionRule.VIEWED,
                    ),
                )
                add(
                    PlannedActivity(
                        activityId = exerciseActivityId(chapter),
                        type = LessonActivityType.EXERCISE,
                        title = "Vérifier la compréhension",
                        objectiveIds = listOf(objectiveId(chapter)),
                        resourceIds = listOf(ResourceId(resourceId(id))),
                        exerciseIds = questions.indices.map { index ->
                            exerciseId(chapter, index)
                        },
                        estimatedDurationSeconds = 300,
                        completionRule = CompletionRule.CORRECT_OR_MAX_ATTEMPTS,
                    ),
                )
            },
            version = CONTENT_VERSION,
        )
    }

    private fun candidates(chapter: DemoChapter): List<Candidate> = buildList {
        add(
            Candidate(
                passageId = "passage-${chapter.id}-summary",
                title = chapter.title,
                text = chapter.summary,
                locator = "curriculum/math_8e.json#${chapter.id}#summary",
                baseScore = 0.75,
            ),
        )
        chapter.sections.forEachIndexed { index, section ->
            add(
                Candidate(
                    passageId = "passage-${chapter.id}-section-$index",
                    title = "${chapter.title} — ${section.heading}",
                    text = section.body,
                    locator = "curriculum/math_8e.json#${chapter.id}#section-$index",
                    baseScore = 0.9,
                ),
            )
        }
        add(
            Candidate(
                passageId = "passage-${chapter.id}-example",
                title = "${chapter.title} — exemple",
                text = buildString {
                    append("Énoncé : ")
                    append(chapter.example.statement)
                    append("\nÉtapes : ")
                    append(chapter.example.steps.joinToString(" ; "))
                    append("\nRéponse : ")
                    append(chapter.example.answer)
                },
                locator = "curriculum/math_8e.json#${chapter.id}#example",
                baseScore = 0.85,
            ),
        )
        if (chapter.keyPoints.isNotEmpty()) {
            add(
                Candidate(
                    passageId = "passage-${chapter.id}-keypoints",
                    title = "${chapter.title} — points clés",
                    text = chapter.keyPoints.joinToString(" "),
                    locator = "curriculum/math_8e.json#${chapter.id}#keypoints",
                    baseScore = 0.8,
                ),
            )
        }
        chapter.questions.forEachIndexed { index, question ->
            add(
                Candidate(
                    passageId = "passage-${chapter.id}-question-$index",
                    title = "${chapter.title} — exercice",
                    text = "${question.prompt} ${question.explanation}",
                    locator = "curriculum/math_8e.json#${chapter.id}#question-$index",
                    baseScore = 0.65,
                ),
            )
        }
    }

    private fun searchTokens(query: String): List<String> = normalize(query)
        .split(Regex("[^a-z0-9]+"))
        .filter { token ->
            token.length >= 2 &&
                token !in STOP_WORDS &&
                (token.any { character -> character.isDigit() } || token.length >= 4)
        }
        .distinct()

    private fun normalize(value: String): String = Normalizer
        .normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")

    private fun exerciseId(chapter: DemoChapter, index: Int): ExerciseId =
        ExerciseId("exercise-${chapter.id}-q${index + 1}")

    private fun optionId(index: Int): String = ('a'.code + index).toChar().toString()

    private fun explanationActivityId(chapter: DemoChapter): ActivityId =
        ActivityId("activity-${chapter.id}-explain")

    private fun exerciseActivityId(chapter: DemoChapter): ActivityId =
        ActivityId("activity-${chapter.id}-quiz")

    private fun competencyId(chapter: DemoChapter): CompetencyId =
        CompetencyId("competency-${chapter.id}")

    private fun objectiveId(chapter: DemoChapter): ObjectiveId =
        ObjectiveId("objective-${chapter.id}")

    private fun resourceId(chapterId: String): String = "$RESOURCE_PREFIX$chapterId"

    private fun <T> unsupportedLanguage(): OrchestratorResult<T> = OrchestratorResult.Failure(
        OrchestratorError(
            code = OrchestratorErrorCode.LANGUAGE_NOT_SUPPORTED,
            recoverable = true,
            userMessageKey = "error.language_not_supported",
            recommendedAction = RecoveryAction.REQUEST_OTHER_TOPIC,
            debugMessage = "Le contenu de démonstration est disponible en français uniquement.",
        ),
    )

    private fun <T> notFound(kind: String, id: String): OrchestratorResult<T> =
        OrchestratorResult.Failure(
            OrchestratorError(
                code = OrchestratorErrorCode.RESOURCE_NOT_FOUND,
                recoverable = true,
                userMessageKey = "error.resource_not_found",
                recommendedAction = RecoveryAction.USE_CACHED_LESSON,
                debugMessage = "$kind introuvable : $id",
            ),
        )

    private data class ExerciseLocation(
        val chapterId: String,
        val questionIndex: Int,
        val question: bi.mwalimu.app.content.DemoQuestion,
    )

    private data class Candidate(
        val passageId: String,
        val title: String,
        val text: String,
        val locator: String,
        val baseScore: Double,
    ) {
        val searchableText: String = Normalizer
            .normalize("$title $text".lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
    }

    private companion object {
        val LANGUAGE = LanguageCode.FRENCH
        val GRADE = GradeLevel("8e")
        val MODULE_ID = ModuleId("module-math-8e")
        val RECONSTRUCTED = ValidationStatus.RECONSTRUCTED
        val PROVENANCE = Provenance(
            sourceType = SourceType.RECONSTRUCTED,
            sourceId = "app-curriculum-math8e",
            locator = "curriculum/math_8e.json",
            version = "1.0",
        )
        const val CORE_VERSION = "demo-math-8e-1.0"
        const val CONTENT_VERSION = "1.0"
        const val RESOURCE_PREFIX = "resource-"
        val STOP_WORDS = setOf(
            "avec", "dans", "pour", "les", "des", "une", "est", "que", "qui", "quoi",
            "comment", "explique", "moi", "sur", "son", "sa", "ses", "the", "and",
        )
    }
}

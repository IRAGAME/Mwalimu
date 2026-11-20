package bi.mwalimu.orchestrator.runtime.integration

import bi.mwalimu.education.core.api.EducationCore
import bi.mwalimu.education.core.api.LessonResult
import bi.mwalimu.education.core.api.ResourceResult
import bi.mwalimu.education.core.api.SearchContentType
import bi.mwalimu.education.core.api.SearchFilters
import bi.mwalimu.education.core.model.AnswerMode as EducationAnswerMode
import bi.mwalimu.education.core.model.Availability as EducationAvailability
import bi.mwalimu.education.core.model.Exercise as EducationExercise
import bi.mwalimu.education.core.model.ExerciseId as EducationExerciseId
import bi.mwalimu.education.core.model.ExerciseType as EducationExerciseType
import bi.mwalimu.education.core.model.Lesson as EducationLesson
import bi.mwalimu.education.core.model.LessonId as EducationLessonId
import bi.mwalimu.education.core.model.LifecycleStatus as EducationLifecycleStatus
import bi.mwalimu.education.core.model.ModuleId as EducationModuleId
import bi.mwalimu.education.core.model.Resource as EducationResource
import bi.mwalimu.education.core.model.ResourceId as EducationResourceId
import bi.mwalimu.education.core.model.ResourceSourceType as EducationResourceSourceType
import bi.mwalimu.education.core.model.ResourceStatus as EducationResourceStatus
import bi.mwalimu.education.core.model.ResourceType as EducationResourceType
import bi.mwalimu.education.core.model.SourceType as EducationSourceType
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.ActivityId
import bi.mwalimu.orchestrator.model.AnswerSpec
import bi.mwalimu.orchestrator.model.Competency
import bi.mwalimu.orchestrator.model.CompetencyId
import bi.mwalimu.orchestrator.model.CompletionRule
import bi.mwalimu.orchestrator.model.CurriculumContentType
import bi.mwalimu.orchestrator.model.CurriculumFilters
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
import bi.mwalimu.orchestrator.runtime.runtimeFailure
import bi.mwalimu.orchestrator.spi.EducationCorePort
import java.util.Locale

/**
 * Adaptateur entre l'API publique de MWALIMU EDUCATION CORE et le port
 * [EducationCorePort] de l'Orchestrateur.
 *
 * Le mapping est volontairement conservateur :
 * - un contenu DRAFT reste RECONSTRUCTED ou UNVERIFIED ;
 * - un exercice ouvert reste en revue humaine ;
 * - aucune ressource absente n'est inventée.
 *
 * Une ressource de leçon absente reçoit un identifiant déterministe dérivé de
 * la leçon. Cet identifiant sert uniquement de cible de citation interne ; il
 * ne prétend pas correspondre à un fichier existant.
 */
class EducationCoreAdapter(
    private val core: EducationCore,
) : EducationCorePort {

    private val exerciseLocations: Map<String, ExerciseLocation> by lazy {
        buildExerciseLocations()
    }

    override suspend fun capabilities(): OrchestratorResult<EducationCoreCapabilities> = try {
        val library = core.library()
        val languages = linkedSetOf<LanguageCode>()
        val grades = linkedSetOf<GradeLevel>()
        library.modules.forEach { entry ->
            val module = core.module(entry.moduleId) ?: return@forEach
            languages += LanguageCode(module.languages.content.value)
            languages += LanguageCode(module.languages.instruction.value)
            grades += GradeLevel(module.grade)
        }
        OrchestratorResult.Success(
            EducationCoreCapabilities(
                coreVersion = library.libraryVersion,
                apiVersion = API_VERSION,
                supportedLanguages = languages,
                supportedGrades = grades,
            ),
        )
    } catch (error: Exception) {
        educationFailure("Education Core capabilities failed: ${error.message}")
    }

    override suspend fun search(
        request: CurriculumSearchRequest,
    ): OrchestratorResult<CurriculumSearchResult> = try {
        val libraryVersion = runCatching { core.library().libraryVersion }
            .getOrDefault(UNKNOWN_CORE_VERSION)
        val educationFilters = SearchFilters(
            country = request.filters.country,
            grade = request.filters.grade?.value,
            subject = request.filters.subjectId?.value,
            moduleId = request.filters.moduleId?.let { moduleId ->
                EducationModuleId(moduleId.value)
            },
            statuses = lifecycleStatusesFor(request.filters.validationStatuses),
            types = searchTypesFor(request.filters),
            language = request.language.bcp47,
        )
        val rawHits = core.search(request.query, educationFilters)
        val allowedStatuses = request.filters.validationStatuses
        val mapped = rawHits
            .asSequence()
            .mapIndexedNotNull { index, hit ->
                mapSearchHit(
                    hit = hit,
                    index = index,
                    requestLanguage = request.language,
                    allowedStatuses = allowedStatuses,
                )
            }
            .take(request.limit.coerceAtLeast(1))
            .toList()
        OrchestratorResult.Success(
            CurriculumSearchResult(
                hits = mapped,
                coreVersion = libraryVersion,
            ),
        )
    } catch (error: Exception) {
        educationFailure("Education Core search failed: ${error.message}")
    }

    override suspend fun getLesson(
        lessonId: LessonId,
        language: LanguageCode,
    ): OrchestratorResult<Lesson> {
        // La langue demandée est une préférence de dialogue. Le contenu de la
        // leçon conserve sa langue source et le retrieval filtrera ensuite.
        return when (val result = core.lesson(EducationLessonId(lessonId.value))) {
            is LessonResult.Available -> OrchestratorResult.Success(mapLesson(result.lesson))
            is LessonResult.Planned -> lessonFailure(
                lessonId,
                "La leçon est planifiée mais aucun contenu n'est disponible.",
            )
            is LessonResult.Missing -> lessonFailure(
                lessonId,
                "La leçon n'existe pas dans le catalogue local.",
            )
            is LessonResult.NotAvailable -> lessonFailure(lessonId, result.reason)
            is LessonResult.Invalid -> educationFailure(
                "La leçon ${lessonId.value} est invalide : " +
                    result.errors.joinToString { issue -> issue.code },
            )
        }
    }

    override suspend fun getLessonPlan(
        lessonId: LessonId,
        language: LanguageCode,
    ): OrchestratorResult<LessonPlan> {
        return when (val result = core.lesson(EducationLessonId(lessonId.value))) {
            is LessonResult.Available -> OrchestratorResult.Success(
                mapLessonPlan(
                    lesson = result.lesson,
                    language = language,
                ),
            )
            is LessonResult.Planned -> lessonFailure(
                lessonId,
                "La leçon est planifiée mais aucun plan n'est disponible.",
            )
            is LessonResult.Missing -> lessonFailure(
                lessonId,
                "La leçon n'existe pas dans le catalogue local.",
            )
            is LessonResult.NotAvailable -> lessonFailure(lessonId, result.reason)
            is LessonResult.Invalid -> educationFailure(
                "Le plan de la leçon ${lessonId.value} est invalide : " +
                    result.errors.joinToString { issue -> issue.code },
            )
        }
    }

    override suspend fun getExercise(exerciseId: ExerciseId): OrchestratorResult<Exercise> {
        val educationId = EducationExerciseId(exerciseId.value)
        val educationExercise = core.exercise(educationId)
            ?: return OrchestratorResult.Failure(
                bi.mwalimu.orchestrator.error.OrchestratorError(
                    code = OrchestratorErrorCode.RESOURCE_NOT_FOUND,
                    recoverable = true,
                    userMessageKey = "error.resource_not_found",
                    recommendedAction = RecoveryAction.USE_CACHED_LESSON,
                    debugMessage = "Exercise not found: ${exerciseId.value}",
                ),
            )
        val location = exerciseLocations[exerciseId.value]
            ?: return educationFailure(
                "Exercise ${exerciseId.value} exists but its lesson is not available.",
            )
        val lesson = educationLesson(location.lessonId)
        return OrchestratorResult.Success(
            mapExercise(
                exercise = educationExercise,
                lesson = lesson,
                location = location,
            ),
        )
    }

    override suspend fun getResource(resourceId: ResourceId): OrchestratorResult<LearningResource> {
        return when (val result = core.resource(EducationResourceId(resourceId.value))) {
            is ResourceResult.Available -> OrchestratorResult.Success(mapResource(result.resource))
            is ResourceResult.Missing -> OrchestratorResult.Failure(
                bi.mwalimu.orchestrator.error.OrchestratorError(
                    code = OrchestratorErrorCode.RESOURCE_NOT_FOUND,
                    recoverable = true,
                    userMessageKey = "error.resource_not_found",
                    recommendedAction = RecoveryAction.USE_CACHED_LESSON,
                    debugMessage = "Resource not found: ${resourceId.value}",
                ),
            )
            is ResourceResult.Invalid -> educationFailure(
                "La ressource ${resourceId.value} est invalide : " +
                    result.errors.joinToString { issue -> issue.code },
            )
        }
    }

    private fun mapLesson(lesson: EducationLesson): Lesson {
        val competencies = buildCompetencies(lesson)
        val objectives = lesson.objectives.map { objective ->
            val competencyId = objective.competencyIds.firstOrNull()?.value
                ?: lesson.competencyIds.firstOrNull()?.value
                ?: UNSPECIFIED_COMPETENCY
            LearningObjective(
                objectiveId = ObjectiveId(objective.objectiveId.value),
                description = objective.text,
                competencyId = CompetencyId(competencyId),
            )
        }
        return Lesson(
            lessonId = LessonId(lesson.lessonId.value),
            moduleId = ModuleId(lesson.moduleId.value),
            title = lesson.title,
            language = LanguageCode(lesson.language.value),
            grade = GradeLevel(lesson.grade),
            objectives = objectives,
            competencies = competencies,
            resourceIds = lesson.resourceIds.map { resourceId -> ResourceId(resourceId.value) },
            summary = lesson.description,
            validationStatus = validationStatus(lesson.status, lesson.sourceType),
            provenance = provenance(
                sourceType = lesson.sourceType,
                sourceId = lesson.lessonId.value,
                locator = lesson.moduleId.value,
                version = lesson.version.value,
            ),
            version = lesson.version.value,
        )
    }

    private fun buildCompetencies(lesson: EducationLesson): List<Competency> {
        val labels = lesson.objectives
            .flatMap { objective ->
                objective.competencyIds.map { competencyId -> competencyId.value to objective.text }
            }
            .toMap()
        return (lesson.competencyIds.map { it.value } +
            lesson.objectives.flatMap { objective -> objective.competencyIds.map { it.value } })
            .distinct()
            .map { competencyId ->
                Competency(
                    competencyId = CompetencyId(competencyId),
                    label = labels[competencyId] ?: competencyId,
                    description = "Compétence déclarée par la leçon ${lesson.lessonId.value}.",
                )
            }
    }

    private fun mapLessonPlan(
        lesson: EducationLesson,
        language: LanguageCode,
    ): LessonPlan {
        val activities = lesson.activities.mapIndexed { index, activity ->
            val exerciseIds = activity.exerciseIds.map { exerciseId ->
                bi.mwalimu.orchestrator.model.ExerciseId(exerciseId.value)
            }
            val type = when {
                exerciseIds.isNotEmpty() -> LessonActivityType.EXERCISE
                activity.title.contains("exercice", ignoreCase = true) -> LessonActivityType.GUIDED_PRACTICE
                index == lesson.activities.lastIndex && lesson.activities.size > 1 -> LessonActivityType.SUMMARY
                else -> LessonActivityType.EXPLANATION
            }
            PlannedActivity(
                activityId = ActivityId(activity.activityId.value),
                type = type,
                title = activity.title,
                objectiveIds = lesson.objectives.map { objective ->
                    ObjectiveId(objective.objectiveId.value)
                },
                resourceIds = activity.resourceIds.map { resourceId -> ResourceId(resourceId.value) },
                exerciseIds = exerciseIds,
                estimatedDurationSeconds = (activity.estimatedDurationMinutes * 60).coerceAtLeast(0),
                completionRule = if (exerciseIds.isEmpty()) {
                    CompletionRule.VIEWED
                } else {
                    CompletionRule.CORRECT_OR_MAX_ATTEMPTS
                },
            )
        }
        return LessonPlan(
            lessonId = LessonId(lesson.lessonId.value),
            activities = activities,
            version = lesson.version.value,
        )
    }

    private fun mapExercise(
        exercise: EducationExercise,
        lesson: EducationLesson?,
        location: ExerciseLocation,
    ): Exercise {
        val acceptedAnswers = buildSet {
            exercise.expectedText?.takeIf { answer -> answer.isNotBlank() }?.let(::add)
            exercise.grading.acceptedAnswers
                .filter { answer -> answer.isNotBlank() }
                .forEach(::add)
        }
        val rubric = exercise.grading.rubric.map { item -> item.criterion }
            .ifEmpty {
                listOfNotNull(exercise.validationNote?.takeIf { note -> note.isNotBlank() })
            }
        val answerSpec = when {
            exercise.answerMode == EducationAnswerMode.HUMAN_REVIEW ||
                exercise.answerMode == EducationAnswerMode.NOT_EVALUABLE -> AnswerSpec.Rubric(
                criteria = rubric.ifEmpty { listOf("Réponse à revoir manuellement.") },
            )
            exercise.correctChoiceIds.isNotEmpty() -> AnswerSpec.MultipleChoice(
                correctOptionIds = exercise.correctChoiceIds.map { choiceId -> choiceId.value }.toSet(),
            )
            acceptedAnswers.isNotEmpty() -> AnswerSpec.Exact(
                acceptedAnswers = acceptedAnswers,
                ignoreCase = exercise.grading.caseSensitive != true,
                ignoreAccents = true,
            )
            exercise.correctSequence.isNotEmpty() -> AnswerSpec.Exact(
                acceptedAnswers = setOf(exercise.correctSequence.joinToString(" ")),
                ignoreCase = exercise.grading.caseSensitive != true,
                ignoreAccents = true,
            )
            rubric.isNotEmpty() -> AnswerSpec.Rubric(criteria = rubric)
            else -> AnswerSpec.Rubric(criteria = listOf("Réponse à revoir manuellement."))
        }
        val competencyId = exercise.competencyIds.firstOrNull()?.value
            ?: lesson?.objectives?.firstOrNull()?.competencyIds?.firstOrNull()?.value
            ?: lesson?.competencyIds?.firstOrNull()?.value
            ?: UNSPECIFIED_COMPETENCY
        return Exercise(
            exerciseId = ExerciseId(exercise.exerciseId.value),
            lessonId = LessonId(location.lessonId.value),
            activityId = location.activityId,
            competencyId = CompetencyId(competencyId),
            prompt = exercise.prompt,
            type = exerciseType(exercise),
            options = exercise.choices.map { choice ->
                ExerciseOption(
                    optionId = choice.choiceId.value,
                    text = choice.label,
                )
            },
            answerSpec = answerSpec,
            hints = emptyList<Hint>(),
            explanation = exercise.feedback?.explanation
                ?: exercise.feedback?.correct
                ?: exercise.feedback?.incorrect
                ?: exercise.validationNote.orEmpty(),
            difficulty = difficulty(exercise.difficulty),
            language = LanguageCode(exercise.targetLanguage.value),
            validationStatus = validationStatus(exercise.status, exercise.sourceType),
            provenance = provenance(
                sourceType = exercise.sourceType,
                sourceId = exercise.exerciseId.value,
                locator = location.lessonId.value,
                version = null,
            ),
        )
    }

    private fun mapResource(resource: EducationResource): LearningResource = LearningResource(
        resourceId = ResourceId(resource.resourceId.value),
        type = resourceType(resource.type),
        title = resource.name,
        localAssetId = resource.relativePath.value,
        mimeType = resource.mimeType,
        language = LanguageCode(resource.language.value),
        validationStatus = resourceValidationStatus(resource.status, resource.sourceType),
        provenance = resourceProvenance(
            sourceType = resource.sourceType,
            sourceId = resource.resourceId.value,
            locator = resource.relativePath.value,
            version = resource.version?.value,
        ),
    )

    private fun mapSearchHit(
        hit: bi.mwalimu.education.core.api.SearchHit,
        index: Int,
        requestLanguage: LanguageCode,
        allowedStatuses: Set<ValidationStatus>,
    ): SearchHit? {
        val source = sourceInfoFor(hit) ?: return null
        if (source.language != requestLanguage) return null
        if (allowedStatuses.isNotEmpty() && source.validationStatus !in allowedStatuses) return null
        val contentId = hit.contentId
            ?: hit.lessonId?.value
            ?: hit.moduleId.value
        val passageKey = "${contentId}-${index}"
        return SearchHit(
            passageId = PassageId("passage-${stableId(passageKey)}"),
            resourceId = source.resourceId
                ?: ResourceId("RES-LESSON-${stableId(source.lessonId?.value ?: source.moduleId.value)}"),
            lessonId = source.lessonId,
            title = hit.title,
            excerpt = hit.excerpt,
            score = (hit.score / MAX_EDUCATION_SEARCH_SCORE).coerceIn(0.0, 1.0),
            language = source.language,
            validationStatus = source.validationStatus,
            locator = contentId,
            provenance = source.provenance,
        )
    }

    private fun sourceInfoFor(
        hit: bi.mwalimu.education.core.api.SearchHit,
    ): SourceInfo? {
        return when (hit.type) {
            SearchContentType.RESOURCE -> {
                val resourceId = hit.contentId ?: return null
                when (val result = core.resource(EducationResourceId(resourceId))) {
                    is ResourceResult.Available -> {
                        val resource = result.resource
                        SourceInfo(
                            moduleId = ModuleId(resource.moduleId.value),
                            lessonId = resource.lessonIds.firstOrNull()?.let { lessonId ->
                                LessonId(lessonId.value)
                            },
                            language = LanguageCode(resource.language.value),
                            validationStatus = resourceValidationStatus(resource.status, resource.sourceType),
                            provenance = resourceProvenance(
                                sourceType = resource.sourceType,
                                sourceId = resource.resourceId.value,
                                locator = resource.relativePath.value,
                                version = resource.version?.value,
                            ),
                            resourceId = ResourceId(resource.resourceId.value),
                        )
                    }
                    else -> null
                }
            }

            SearchContentType.LESSON,
            SearchContentType.EXERCISE,
            SearchContentType.ASSESSMENT,
            SearchContentType.COMPETENCY,
            SearchContentType.MODULE,
            -> {
                val lessonId = hit.lessonId ?: return null
                val lesson = educationLesson(LessonId(lessonId.value)) ?: return null
                SourceInfo(
                    moduleId = ModuleId(lesson.moduleId.value),
                    lessonId = LessonId(lesson.lessonId.value),
                    language = LanguageCode(lesson.language.value),
                    validationStatus = validationStatus(lesson.status, lesson.sourceType),
                    provenance = provenance(
                        sourceType = lesson.sourceType,
                        sourceId = lesson.lessonId.value,
                        locator = hit.contentId,
                        version = lesson.version.value,
                    ),
                    resourceId = lesson.resourceIds.firstOrNull()?.let { resourceId ->
                        ResourceId(resourceId.value)
                    },
                )
            }
        }
    }

    private fun educationLesson(lessonId: LessonId): EducationLesson? =
        when (val result = core.lesson(EducationLessonId(lessonId.value))) {
            is LessonResult.Available -> result.lesson
            else -> null
        }

    private fun buildExerciseLocations(): Map<String, ExerciseLocation> {
        val locations = linkedMapOf<String, ExerciseLocation>()
        val library = core.library()
        for (entry in library.modules) {
            val module = core.module(entry.moduleId) ?: continue
            for (ref in module.lessons) {
                if (ref.availability != EducationAvailability.AVAILABLE) continue
                val lesson = when (val result = core.lesson(ref.lessonId)) {
                    is LessonResult.Available -> result.lesson
                    else -> continue
                }
                for (exercise in lesson.exercises) {
                    val activity = lesson.activities.firstOrNull { activity ->
                        exercise.exerciseId in activity.exerciseIds
                    }
                    locations[exercise.exerciseId.value] = ExerciseLocation(
                        lessonId = LessonId(lesson.lessonId.value),
                        activityId = activity?.activityId?.value?.let(::ActivityId),
                    )
                }
            }
        }
        return locations
    }

    private fun searchTypesFor(filters: CurriculumFilters): Set<SearchContentType> =
        when {
            filters.contentTypes.isNotEmpty() -> filters.contentTypes.map { type ->
                when (type) {
                    CurriculumContentType.MODULE -> SearchContentType.MODULE
                    CurriculumContentType.LESSON -> SearchContentType.LESSON
                    CurriculumContentType.EXERCISE -> SearchContentType.EXERCISE
                    CurriculumContentType.ASSESSMENT -> SearchContentType.ASSESSMENT
                    CurriculumContentType.COMPETENCY -> SearchContentType.COMPETENCY
                    CurriculumContentType.RESOURCE -> SearchContentType.RESOURCE
                }
            }.toSet()

            filters.resourceTypes.isNotEmpty() -> setOf(SearchContentType.RESOURCE)

            else -> setOf(
                SearchContentType.LESSON,
                SearchContentType.EXERCISE,
                SearchContentType.RESOURCE,
            )
        }

    private fun lifecycleStatusesFor(
        validationStatuses: Set<ValidationStatus>,
    ): Set<EducationLifecycleStatus> {
        if (validationStatuses.isEmpty() ||
            ValidationStatus.RECONSTRUCTED in validationStatuses ||
            ValidationStatus.UNVERIFIED in validationStatuses
        ) {
            // Le statut lifecycle du module ne suffit pas à déduire le statut
            // du contenu : on laisse le post-filtrage décider.
            return emptySet()
        }
        return buildSet {
            if (ValidationStatus.VALIDATED in validationStatuses) {
                add(EducationLifecycleStatus.VALIDATED)
                add(EducationLifecycleStatus.PUBLISHED)
            }
            if (ValidationStatus.IN_REVIEW in validationStatuses) {
                add(EducationLifecycleStatus.REVIEW)
            }
        }
    }

    private fun validationStatus(
        status: EducationLifecycleStatus,
        sourceType: EducationSourceType,
    ): ValidationStatus = when (status) {
        EducationLifecycleStatus.VALIDATED,
        EducationLifecycleStatus.PUBLISHED,
        -> ValidationStatus.VALIDATED

        EducationLifecycleStatus.REVIEW -> ValidationStatus.IN_REVIEW

        EducationLifecycleStatus.DRAFT -> {
            if (sourceType == EducationSourceType.RECONSTRUCTED) {
                ValidationStatus.RECONSTRUCTED
            } else {
                ValidationStatus.UNVERIFIED
            }
        }

        EducationLifecycleStatus.ARCHIVED -> ValidationStatus.UNVERIFIED
    }

    private fun resourceValidationStatus(
        status: EducationResourceStatus,
        sourceType: EducationResourceSourceType,
    ): ValidationStatus = when (status) {
        EducationResourceStatus.VALIDATED,
        EducationResourceStatus.PUBLISHED,
        -> ValidationStatus.VALIDATED

        EducationResourceStatus.REVIEW -> ValidationStatus.IN_REVIEW

        EducationResourceStatus.DRAFT,
        EducationResourceStatus.PLACEHOLDER,
        EducationResourceStatus.MISSING,
        -> {
            if (sourceType.isReconstructed()) {
                ValidationStatus.RECONSTRUCTED
            } else {
                ValidationStatus.UNVERIFIED
            }
        }

        EducationResourceStatus.ARCHIVED -> ValidationStatus.UNVERIFIED
    }

    private fun resourceProvenance(
        sourceType: EducationResourceSourceType,
        sourceId: String?,
        locator: String?,
        version: String?,
    ): Provenance = Provenance(
        sourceType = when (sourceType) {
            EducationResourceSourceType.OFFICIAL,
            EducationResourceSourceType.NATIVE_RECORDING,
            -> SourceType.OFFICIAL_CURRICULUM

            EducationResourceSourceType.IMPORTED -> SourceType.IMPORTED

            EducationResourceSourceType.TO_RECORD,
            EducationResourceSourceType.TO_PROVIDE,
            EducationResourceSourceType.TTS_DEMO,
            EducationResourceSourceType.GENERATED_PLACEHOLDER,
            -> SourceType.RECONSTRUCTED
        },
        sourceId = sourceId,
        locator = locator,
        version = version,
    )

    private fun EducationResourceSourceType.isReconstructed(): Boolean = when (this) {
        EducationResourceSourceType.TO_RECORD,
        EducationResourceSourceType.TO_PROVIDE,
        EducationResourceSourceType.TTS_DEMO,
        EducationResourceSourceType.GENERATED_PLACEHOLDER,
        -> true

        EducationResourceSourceType.OFFICIAL,
        EducationResourceSourceType.NATIVE_RECORDING,
        EducationResourceSourceType.IMPORTED,
        -> false
    }

    private fun provenance(
        sourceType: EducationSourceType,
        sourceId: String?,
        locator: String?,
        version: String?,
    ): Provenance = Provenance(
        sourceType = when (sourceType) {
            EducationSourceType.OFFICIAL -> SourceType.OFFICIAL_CURRICULUM
            EducationSourceType.RECONSTRUCTED -> SourceType.RECONSTRUCTED
            EducationSourceType.IMPORTED -> SourceType.IMPORTED
            EducationSourceType.TECHNICAL_FIXTURE -> SourceType.UNKNOWN
        },
        sourceId = sourceId,
        locator = locator,
        version = version,
    )

    private fun exerciseType(exercise: EducationExercise): ExerciseType = when (exercise.type) {
        EducationExerciseType.MULTIPLE_CHOICE,
        EducationExerciseType.IMAGE_SELECTION,
        EducationExerciseType.AUDIO_IDENTIFICATION,
        -> ExerciseType.MULTIPLE_CHOICE

        EducationExerciseType.TEXT_INPUT,
        EducationExerciseType.LETTER_MATCHING,
        EducationExerciseType.SYLLABLE_ASSEMBLY,
        EducationExerciseType.ORDERING,
        -> ExerciseType.SHORT_ANSWER

        EducationExerciseType.HANDWRITING,
        EducationExerciseType.ORAL_RESPONSE,
        -> ExerciseType.OPEN_RESPONSE
    }

    private fun difficulty(value: Int): DifficultyLevel = when {
        value <= 1 -> DifficultyLevel.SUPPORTED
        value >= 3 -> DifficultyLevel.CHALLENGE
        else -> DifficultyLevel.STANDARD
    }

    private fun resourceType(value: EducationResourceType): ResourceType = when (value) {
        EducationResourceType.IMAGE -> ResourceType.IMAGE
        EducationResourceType.AUDIO -> ResourceType.AUDIO
        EducationResourceType.VIDEO,
        EducationResourceType.ANIMATION,
        -> ResourceType.VIDEO

        EducationResourceType.DOCUMENT -> ResourceType.DOCUMENT
        EducationResourceType.TEXT -> ResourceType.TEXT
    }

    private fun <T> lessonFailure(
        lessonId: LessonId,
        message: String,
    ): OrchestratorResult<T> = OrchestratorResult.Failure(
        bi.mwalimu.orchestrator.error.OrchestratorError(
            code = OrchestratorErrorCode.RESOURCE_NOT_FOUND,
            recoverable = true,
            userMessageKey = "error.resource_not_found",
            recommendedAction = RecoveryAction.USE_CACHED_LESSON,
            debugMessage = "Lesson ${lessonId.value}: $message",
        ),
    )

    private fun <T> educationFailure(message: String): OrchestratorResult<T> = runtimeFailure(
        code = OrchestratorErrorCode.EDUCATION_CORE_UNAVAILABLE,
        debugMessage = message,
        recommendedAction = RecoveryAction.USE_CACHED_LESSON,
    )

    private fun stableId(raw: String): String {
        val normalized = raw.uppercase(Locale.ROOT)
            .replace(Regex("[^A-Z0-9-]+"), "-")
            .trim('-')
        return normalized.ifBlank { "SOURCE" }.take(MAX_STABLE_ID_LENGTH)
    }

    private data class SourceInfo(
        val moduleId: ModuleId,
        val lessonId: LessonId?,
        val language: LanguageCode,
        val validationStatus: ValidationStatus,
        val provenance: Provenance,
        val resourceId: ResourceId?,
    )

    private data class ExerciseLocation(
        val lessonId: LessonId,
        val activityId: ActivityId?,
    )

    private companion object {
        const val API_VERSION = "1.0"
        const val UNKNOWN_CORE_VERSION = "unknown"
        const val UNSPECIFIED_COMPETENCY = "COMP-UNSPECIFIED"
        const val MAX_STABLE_ID_LENGTH = 96
        const val MAX_EDUCATION_SEARCH_SCORE = 2.5
    }
}

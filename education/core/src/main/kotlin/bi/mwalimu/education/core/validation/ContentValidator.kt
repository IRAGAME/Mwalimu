package bi.mwalimu.education.core.validation

import bi.mwalimu.education.core.model.Activity
import bi.mwalimu.education.core.model.AnswerMode
import bi.mwalimu.education.core.model.AssessmentAvailability
import bi.mwalimu.education.core.model.AssessmentType
import bi.mwalimu.education.core.model.Availability
import bi.mwalimu.education.core.model.BoardAction
import bi.mwalimu.education.core.model.BoardActionType
import bi.mwalimu.education.core.model.CompetencyId
import bi.mwalimu.education.core.model.ContentBlockType
import bi.mwalimu.education.core.model.Exercise
import bi.mwalimu.education.core.model.ExerciseType
import bi.mwalimu.education.core.model.IdentifierRules
import bi.mwalimu.education.core.model.Lesson
import bi.mwalimu.education.core.model.LessonId
import bi.mwalimu.education.core.model.Library
import bi.mwalimu.education.core.model.LifecycleStatus
import bi.mwalimu.education.core.model.Resource
import bi.mwalimu.education.core.model.ResourceAvailability
import bi.mwalimu.education.core.model.ResourceId
import bi.mwalimu.education.core.model.ResourceSourceType
import bi.mwalimu.education.core.model.ResourceStatus
import bi.mwalimu.education.core.model.ReferenceId
import bi.mwalimu.education.core.model.ResourceType
import bi.mwalimu.education.core.model.SourceReference
import bi.mwalimu.education.core.model.SourceType
import bi.mwalimu.education.core.model.SourceValidationStatus
import bi.mwalimu.education.core.model.ValidationCheck
import bi.mwalimu.education.core.model.ValidationState
import bi.mwalimu.education.core.repository.ContentSource
import bi.mwalimu.education.core.repository.EducationContentRepository
import bi.mwalimu.education.core.repository.ModuleBundle
import java.security.MessageDigest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Business validation for an already parsed module.
 *
 * JSON Schema remains normative for structural constraints. These checks cover
 * the rules that span documents or the filesystem: references, counts, status
 * gates, resource hashes, draft-language guard and technical fixtures.
 */
class ContentValidator(
    private val source: ContentSource,
) {
    fun validateLibrary(library: Library): ValidationOutcome {
        val checks = Checks()
        val ids = library.modules.map { it.moduleId }
        checks.add("LIBRARY_MODULE_IDS_UNIQUE", ids.size == ids.toSet().size, "identifiants de modules uniques")
        library.modules.forEach { entry ->
            checks.add(
                code = "LIBRARY_ENTRY_PATH_SAFE",
                ok = source.read("${entry.path.value}/module.json") != null,
                message = "le manifeste du module ${entry.moduleId.value} est lisible",
                path = "${entry.path.value}/module.json",
            )
        }
        return ValidationOutcome(checks.items)
    }

    fun validate(bundle: ModuleBundle): ValidationOutcome {
        val checks = Checks()
        val module = bundle.module
        val moduleDir = bundle.entry.path.value
        val moduleManifestPath = "$moduleDir/module.json"
        val lessonIds = module.lessons.map { it.lessonId }
        val lessonIdsSet = lessonIds.toSet()
        val competencyIds = bundle.metadata.competencies.map { it.competencyId }.toSet()
        val resourceIds = bundle.resources.resources.map { it.resourceId }.toSet()
        val exercises = linkedMapOf<bi.mwalimu.education.core.model.ExerciseId, Exercise>()
        val exerciseDuplicates = mutableListOf<String>()

        checks.add(
            "LIBRARY_ENTRY_MATCH",
            bundle.entry.moduleId == module.moduleId && bundle.entry.version == module.version,
            "l'entrée library.json correspond au module.json",
            moduleManifestPath,
        )
        val moduleIdPrefix = module.moduleId.value.split('-').take(3).joinToString("-")
        checks.add(
            "MODULE_IDENTITY",
            moduleIdPrefix == "${module.country}-${module.grade}-${module.subject}",
            "identité géographique et pédagogique cohérente",
            moduleManifestPath,
        )
        checks.add(
            "MODULE_VERSION",
            IdentifierRules.SEMVER.matches(module.version.value),
            "version sémantique présente",
            moduleManifestPath,
        )
        checks.add(
            "MODULE_LANGUAGES",
            module.languages.content.value.isNotBlank() &&
                module.languages.instruction.value.isNotBlank() &&
                module.languages.metadata.value.isNotBlank(),
            "langues cible, consignes et métadonnées déclarées",
            moduleManifestPath,
        )

        // Metadata identity and module-level references.
        checks.add(
            "METADATA_IDENTITY",
            bundle.metadata.moduleId == module.moduleId && bundle.metadata.version == module.version,
            "module_id et version cohérents entre module.json et metadata.json",
            "$moduleDir/${module.metadataPath.value}",
        )
        val competencyList = bundle.metadata.competencies.map { it.competencyId }
        checks.add(
            "COMPETENCY_IDS_UNIQUE",
            competencyList.size == competencyList.toSet().size,
            "identifiants de compétences uniques",
            "$moduleDir/${module.metadataPath.value}",
        )
        val generalObjectives = bundle.metadata.generalObjectives
        checks.add(
            "GENERAL_OBJECTIVE_IDS_UNIQUE",
            generalObjectives.map { it.objectiveId }.let { it.size == it.toSet().size },
            "identifiants d'objectifs généraux uniques",
            "$moduleDir/${module.metadataPath.value}",
        )
        val unknownGeneralCompetencies = generalObjectives
            .flatMap { it.competencyIds }
            .filterNot { it in competencyIds }
        checks.add(
            "GENERAL_OBJECTIVE_COMPETENCIES",
            unknownGeneralCompetencies.isEmpty(),
            unknownGeneralCompetencies.takeIf { it.isNotEmpty() }
                ?.let { "références inconnues : ${it.map(CompetencyId::value).sorted()}" }
                ?: "toutes les compétences des objectifs généraux existent",
            "$moduleDir/${module.metadataPath.value}",
        )

        // Module lesson and sequence catalog.
        checks.add(
            "MODULE_LESSON_IDS_UNIQUE",
            lessonIds.size == lessonIdsSet.size,
            "identifiants de leçons uniques dans module.json",
            moduleManifestPath,
        )
        checks.add(
            "MODULE_LESSON_ORDERS_UNIQUE",
            module.lessons.map { it.order }.let { it.size == it.toSet().size },
            "ordres de leçons uniques dans module.json",
            moduleManifestPath,
        )
        val sequenceIds = module.sequences.map { it.sequenceId }
        checks.add(
            "SEQUENCE_IDS_UNIQUE",
            sequenceIds.size == sequenceIds.toSet().size,
            "identifiants de séquences uniques",
            moduleManifestPath,
        )
        checks.add(
            "SEQUENCE_ORDERS_UNIQUE",
            module.sequences.map { it.order }.let { it.size == it.toSet().size },
            "ordres de séquences uniques",
            moduleManifestPath,
        )

        val covered = mutableMapOf<LessonId, String>()
        for (sequence in module.sequences) {
            val unknown = sequence.lessonIds.filterNot { it in lessonIdsSet }
            checks.add(
                "SEQUENCE_LESSON_REF",
                unknown.isEmpty(),
                unknown.takeIf { it.isNotEmpty() }
                    ?.let { "${sequence.sequenceId.value} référence des leçons inconnues : ${it.map(LessonId::value)}" }
                    ?: "${sequence.sequenceId.value} référence uniquement des leçons connues",
                moduleManifestPath,
            )
            for (lessonId in sequence.lessonIds) {
                val previous = covered.put(lessonId, sequence.sequenceId.value)
                if (previous != null) {
                    checks.fail(
                        "SEQUENCE_DUPLICATE_LESSON",
                        "la leçon ${lessonId.value} apparaît dans $previous et ${sequence.sequenceId.value}",
                        moduleManifestPath,
                    )
                }
            }
            val orderById = module.lessons.associate { it.lessonId to it.order }
            val expectedOrder = sequence.lessonIds.sortedBy { orderById[it] ?: Int.MAX_VALUE }
            checks.warnIf(
                "SEQUENCE_ORDER",
                sequence.lessonIds == expectedOrder,
                "${sequence.sequenceId.value} n'ordonne pas ses leçons dans l'ordre du module",
                moduleManifestPath,
            )
        }
        val uncovered = lessonIds.filterNot { it in covered }
        checks.add(
            "SEQUENCE_COVERAGE",
            uncovered.isEmpty(),
            uncovered.takeIf { it.isNotEmpty() }
                ?.let { "leçons sans séquence : ${it.map(LessonId::value)}" }
                ?: "chaque leçon appartient à une séquence",
            moduleManifestPath,
        )
        for (ref in module.lessons) {
            val actualSequence = covered[ref.lessonId]
            checks.add(
                "LESSON_SEQUENCE_MISMATCH",
                actualSequence == ref.sequenceId.value,
                if (actualSequence == ref.sequenceId.value) {
                    "${ref.lessonId.value} rattachée à ${ref.sequenceId.value}"
                } else {
                    "${ref.lessonId.value} déclare ${ref.sequenceId.value} mais est couverte par $actualSequence"
                },
                moduleManifestPath,
            )
        }

        // Lesson files and loaded lessons.
        val expectedFiles = module.lessons
            .filter { it.availability == Availability.AVAILABLE }
            .mapNotNull { it.path?.value?.substringAfterLast('/') }
            .toSet()
        for (ref in module.lessons) {
            when (ref.availability) {
                Availability.PLANNED -> {
                    checks.add(
                        "PLANNED_LESSON_PATH",
                        ref.path == null,
                        "${ref.lessonId.value} est PLANNED et ne possède pas de chemin",
                        moduleManifestPath,
                    )
                    checks.add(
                        "PLANNED_LESSON_FILE",
                        ref.path == null || !source.exists("$moduleDir/${ref.path.value}"),
                        "${ref.lessonId.value} ne possède pas de fichier",
                        moduleManifestPath,
                    )
                    checks.add(
                        "PLANNED_LESSON_STATUS",
                        ref.status == LifecycleStatus.DRAFT,
                        "${ref.lessonId.value} est PLANNED et reste DRAFT",
                        moduleManifestPath,
                    )
                }
                Availability.MISSING -> {
                    checks.add(
                        "MISSING_LESSON_FILE",
                        ref.path == null || !source.exists("$moduleDir/${ref.path.value}"),
                        "${ref.lessonId.value} est déclarée MISSING et aucun fichier n'est chargé",
                        moduleManifestPath,
                    )
                }
                Availability.AVAILABLE -> {
                    checks.add(
                        "AVAILABLE_LESSON_PATH",
                        ref.path != null,
                        "${ref.lessonId.value} est AVAILABLE et déclare un chemin",
                        moduleManifestPath,
                    )
                    val path = ref.path?.value
                    checks.add(
                        "LESSON_FILE_PRESENT",
                        path != null && source.exists("$moduleDir/$path"),
                        if (path != null) "fichier de leçon lisible : $path" else "chemin de leçon absent",
                        path?.let { "$moduleDir/$it" },
                    )
                }
            }
        }
        val actualFiles = source.list("$moduleDir/lessons").toSet()
        val extraFiles = actualFiles - expectedFiles
        checks.add(
            "LESSON_FILES_NO_EXTRA",
            extraFiles.isEmpty(),
            if (extraFiles.isEmpty()) "aucun fichier de leçon orphelin" else "fichiers non référencés : ${extraFiles.sorted()}",
            "$moduleDir/lessons",
        )
        checks.add(
            "LESSON_FILES_COMPLETE",
            expectedFiles.all { it in actualFiles },
            "toutes les leçons disponibles ont un fichier",
            "$moduleDir/lessons",
        )

        val objectiveIds = mutableListOf<String>()
        val activityIds = mutableListOf<String>()
        val blockIds = mutableListOf<String>()
        val referencedResources = mutableSetOf<ResourceId>()

        for (ref in module.lessons) {
            val lesson = bundle.lessons[ref.lessonId]
            if (lesson == null) {
                if (ref.availability == Availability.AVAILABLE) {
                    checks.fail(
                        "LESSON_LOADED",
                        "la leçon ${ref.lessonId.value} n'a pas été chargée",
                        ref.path?.value,
                    )
                }
                continue
            }
            checks.add(
                "LESSON_IDENTITY",
                lesson.moduleId == module.moduleId &&
                    lesson.sequenceId == ref.sequenceId &&
                    lesson.order == ref.order &&
                    lesson.title == ref.title,
                "${ref.lessonId.value} cohérente avec module.json",
                "$moduleDir/${ref.path?.value ?: ""}",
            )
            checks.add(
                "LESSON_LANGUAGES",
                lesson.language == module.languages.content &&
                    lesson.contentLanguages.target == module.languages.content &&
                    lesson.contentLanguages.instruction == module.languages.instruction,
                "${ref.lessonId.value} : langues cohérentes avec module.json",
                "$moduleDir/${ref.path?.value ?: ""}",
            )

            objectiveIds += lesson.objectives.map { it.objectiveId.value }
            activityIds += lesson.activities.map { it.activityId.value }
            blockIds += lesson.content.map { it.blockId.value }
            referencedResources += lesson.resourceIds
            lesson.content.mapNotNull { it.resourceId }.forEach { referencedResources += it }
            lesson.activities.forEach { activity ->
                referencedResources += activity.resourceIds
                activity.boardActions.forEach { action ->
                    collectBoardResourceIds(action.payload).forEach { id ->
                        if (IdentifierRules.RESOURCE.matches(id)) {
                            referencedResources += ResourceId(id)
                        }
                    }
                }
            }
            lesson.exercises.forEach { exercise ->
                referencedResources += exercise.resourceIds
                exercise.choices.mapNotNull { it.resourceId }.forEach { referencedResources += it }
            }
            lesson.remediation?.resourceIds?.forEach { referencedResources += it }

            checkLessonStatus(checks, lesson, ref.status, bundle, moduleDir, ref.path?.value)
            checkLinguisticGuard(checks, lesson, moduleDir, ref.path?.value)
            lesson.activities.forEach { activity ->
                checkBoardActions(checks, activity, moduleDir, ref.path?.value)
            }
            lesson.exercises.forEach { exercise ->
                val previous = exercises.put(exercise.exerciseId, exercise)
                if (previous != null) {
                    exerciseDuplicates += exercise.exerciseId.value
                }
                checkExercise(checks, exercise, moduleDir, ref.path?.value)
            }
            checks.add(
                "LESSON_OBJECTIVES",
                lesson.objectives.isNotEmpty(),
                "${lesson.lessonId.value} : au moins un objectif",
                "$moduleDir/${ref.path?.value ?: ""}",
            )
            checks.add(
                "LESSON_CONTENT",
                lesson.content.isNotEmpty(),
                "${lesson.lessonId.value} : au moins un bloc de contenu",
                "$moduleDir/${ref.path?.value ?: ""}",
            )
            checks.add(
                "LESSON_ACTIVITIES",
                lesson.activities.isNotEmpty(),
                "${lesson.lessonId.value} : au moins une activité",
                "$moduleDir/${ref.path?.value ?: ""}",
            )

            validationObjectiveReferences(checks, lesson, competencyIds, moduleDir, ref.path?.value)

            lesson.assessment?.let { assessment ->
                checks.add(
                    "FORMATIVE_TYPE",
                    assessment.type == AssessmentType.FORMATIVE,
                    "${lesson.lessonId.value} : l'évaluation locale est formative",
                    "$moduleDir/${ref.path?.value ?: ""}",
                )
                val lessonExerciseIds = lesson.exercises.map { it.exerciseId }.toSet()
                val unknown = assessment.exerciseIds.filterNot { it in lessonExerciseIds }
                checks.add(
                    "FORMATIVE_EXERCISE_REF",
                    unknown.isEmpty(),
                    if (unknown.isEmpty()) "évaluation formative limitée aux exercices de la leçon"
                    else "${lesson.lessonId.value} : exercices formatifs inconnus ${unknown.map { it.value }}",
                    "$moduleDir/${ref.path?.value ?: ""}",
                )
            }
        }

        checks.add(
            "EXERCISE_ID_DUPLICATE",
            exerciseDuplicates.isEmpty(),
            if (exerciseDuplicates.isEmpty()) "identifiants d'exercices uniques"
            else "exercices définis plusieurs fois : ${exerciseDuplicates.distinct()}",
            moduleManifestPath,
        )
        for ((label, values) in listOf(
            "OBJECTIVE_IDS_UNIQUE" to objectiveIds,
            "ACTIVITY_IDS_UNIQUE" to activityIds,
            "BLOCK_IDS_UNIQUE" to blockIds,
        )) {
            checks.add(label, values.size == values.toSet().size, "identifiants uniques pour $label")
        }

        // Competency references from lessons, objectives and exercises.
        val unknownCompetencies = mutableSetOf<String>()
        for (lesson in bundle.lessons.values) {
            lesson.competencyIds.filterNot { it in competencyIds }.forEach { unknownCompetencies += it.value }
            lesson.objectives.flatMap { it.competencyIds }.filterNot { it in competencyIds }
                .forEach { unknownCompetencies += it.value }
            lesson.exercises.flatMap { it.competencyIds }.filterNot { it in competencyIds }
                .forEach { unknownCompetencies += it.value }
        }
        checks.add(
            "COMPETENCY_REFERENCES",
            unknownCompetencies.isEmpty(),
            if (unknownCompetencies.isEmpty()) "toutes les compétences référencées existent"
            else "compétences inconnues : ${unknownCompetencies.sorted()}",
            moduleManifestPath,
        )

        // Resources.
        checks.add(
            "RESOURCES_MODULE_ID",
            bundle.resources.moduleId == module.moduleId,
            "module_id du catalogue de ressources cohérent",
            "$moduleDir/${module.resourcesManifest.value}",
        )
        checks.add(
            "RESOURCE_IDS_UNIQUE",
            resourceIds.size == bundle.resources.resources.size,
            "identifiants de ressources uniques",
            "$moduleDir/${module.resourcesManifest.value}",
        )
        val unknownResourceRefs = referencedResources - resourceIds
        checks.add(
            "RESOURCE_REFERENCES",
            unknownResourceRefs.isEmpty(),
            if (unknownResourceRefs.isEmpty()) "toutes les ressources référencées existent"
            else "ressources inconnues : ${unknownResourceRefs.map { it.value }.sorted()}",
            moduleManifestPath,
        )
        val orphans = resourceIds - referencedResources
        checks.warnIf(
            "RESOURCE_ORPHANS",
            orphans.isEmpty(),
            "ressources non référencées : ${orphans.map { it.value }.sorted()}",
            "$moduleDir/${module.resourcesManifest.value}",
        )
        for (resource in bundle.resources.resources) {
            checkResource(checks, resource, module.moduleId.value, lessonIdsSet, moduleDir)
        }

        // Module assessments.
        checks.add(
            "ASSESSMENTS_MODULE_ID",
            bundle.assessments.moduleId == module.moduleId,
            "module_id du catalogue d'évaluations cohérent",
            "$moduleDir/${module.assessmentsManifest.value}",
        )
        val assessmentIds = bundle.assessments.assessments.map { it.assessmentId }
        checks.add(
            "ASSESSMENT_IDS_UNIQUE",
            assessmentIds.size == assessmentIds.toSet().size,
            "identifiants d'évaluations uniques",
            "$moduleDir/${module.assessmentsManifest.value}",
        )
        val fixtureIds = exercises.values
            .filter { it.sourceType == SourceType.TECHNICAL_FIXTURE }
            .map { it.exerciseId }
            .toSet()
        for (assessment in bundle.assessments.assessments) {
            checks.add(
                "ASSESSMENT_MODULE_ID",
                assessment.moduleId == module.moduleId,
                "${assessment.assessmentId.value} : module_id cohérent",
                "$moduleDir/${module.assessmentsManifest.value}",
            )
            checks.add(
                "ASSESSMENT_TYPE",
                assessment.type == AssessmentType.DIAGNOSTIC || assessment.type == AssessmentType.SUMMATIVE,
                "${assessment.assessmentId.value} : type diagnostique ou sommatif",
                "$moduleDir/${module.assessmentsManifest.value}",
            )
            val unknownLessons = assessment.lessonIds.filterNot { it in lessonIdsSet }
            checks.add(
                "ASSESSMENT_LESSON_REF",
                unknownLessons.isEmpty(),
                if (unknownLessons.isEmpty()) "${assessment.assessmentId.value} : leçons connues"
                else "${assessment.assessmentId.value} : leçons inconnues ${unknownLessons.map { it.value }}",
                "$moduleDir/${module.assessmentsManifest.value}",
            )
            val unknownExercises = assessment.exerciseIds.filterNot { it in exercises }
            checks.add(
                "ASSESSMENT_EXERCISE_REF",
                unknownExercises.isEmpty(),
                if (unknownExercises.isEmpty()) "${assessment.assessmentId.value} : exercices connus"
                else "${assessment.assessmentId.value} : exercices inconnus ${unknownExercises.map { it.value }}",
                "$moduleDir/${module.assessmentsManifest.value}",
            )
            val unknownAssessmentCompetencies = assessment.competencyIds.filterNot { it in competencyIds }
            checks.add(
                "ASSESSMENT_COMPETENCY_REF",
                unknownAssessmentCompetencies.isEmpty(),
                if (unknownAssessmentCompetencies.isEmpty()) "${assessment.assessmentId.value} : compétences connues"
                else "${assessment.assessmentId.value} : compétences inconnues ${unknownAssessmentCompetencies.map { it.value }}",
                "$moduleDir/${module.assessmentsManifest.value}",
            )
            if (assessment.availability == AssessmentAvailability.PLANNED) {
                checks.add(
                    "PLANNED_ASSESSMENT_EXERCISES",
                    assessment.exerciseIds.isEmpty(),
                    "${assessment.assessmentId.value} : une évaluation planifiée ne référence aucun exercice",
                    "$moduleDir/${module.assessmentsManifest.value}",
                )
                checks.add(
                    "PLANNED_ASSESSMENT_COUNT",
                    (assessment.plannedExerciseCount ?: 0) >= 1,
                    "${assessment.assessmentId.value} : nombre d'exercices planifiés déclaré",
                    "$moduleDir/${module.assessmentsManifest.value}",
                )
            } else {
                checks.add(
                    "AVAILABLE_ASSESSMENT_EXERCISES",
                    assessment.exerciseIds.isNotEmpty(),
                    "${assessment.assessmentId.value} : une évaluation disponible référence au moins un exercice",
                    "$moduleDir/${module.assessmentsManifest.value}",
                )
            }
            val fixturesInAssessment = assessment.exerciseIds.filter { it in fixtureIds }
            checks.add(
                "TECHNICAL_FIXTURE_EXCLUDED",
                fixturesInAssessment.isEmpty(),
                if (fixturesInAssessment.isEmpty()) "${assessment.assessmentId.value} : aucune fixture technique"
                else "${assessment.assessmentId.value} : fixtures techniques interdites ${fixturesInAssessment.map { it.value }}",
                "$moduleDir/${module.assessmentsManifest.value}",
            )
        }
        for (lesson in bundle.lessons.values) {
            val assessment = lesson.assessment ?: continue
            val fixtures = assessment.exerciseIds.filter { it in fixtureIds }
            checks.add(
                "FORMATIVE_FIXTURE_EXCLUDED",
                fixtures.isEmpty(),
                if (fixtures.isEmpty()) "${lesson.lessonId.value} : aucune fixture technique"
                else "${lesson.lessonId.value} : fixtures techniques interdites ${fixtures.map { it.value }}",
                "$moduleDir/${lesson.lessonId.value}",
            )
        }

        checkSourceReferences(checks, bundle, moduleDir, lessonIdsSet)

        // Counts.
        val availableLessons = module.lessons.count { it.availability == Availability.AVAILABLE }
        val plannedLessons = module.lessons.count { it.availability == Availability.PLANNED }
        val expectedCounts = mapOf(
            "lessons_total" to module.lessons.size,
            "lessons_available" to availableLessons,
            "lessons_planned" to plannedLessons,
            "resources" to bundle.resources.resources.size,
            "exercises" to exercises.size,
            "assessments" to bundle.assessments.assessments.size,
        )
        val actualCounts = mapOf(
            "lessons_total" to module.counts.lessonsTotal,
            "lessons_available" to module.counts.lessonsAvailable,
            "lessons_planned" to module.counts.lessonsPlanned,
            "resources" to module.counts.resources,
            "exercises" to module.counts.exercises,
            "assessments" to module.counts.assessments,
        )
        val countMismatches = expectedCounts.filter { (key, value) -> actualCounts[key] != value }
        checks.add(
            "MODULE_COUNTS",
            countMismatches.isEmpty(),
            if (countMismatches.isEmpty()) "compteurs cohérents"
            else "écarts (déclaré, réel) : ${countMismatches.mapValues { (k, v) -> "${actualCounts[k]} != $v" }}",
            moduleManifestPath,
        )

        checkModuleStatus(checks, bundle, exercises, moduleDir)
        checkValidationReport(checks, bundle, moduleDir)

        return ValidationOutcome(checks.items)
    }

    private fun checkSourceReferences(
        checks: Checks,
        bundle: ModuleBundle,
        moduleDir: String,
        lessonIds: Set<LessonId>,
    ) {
        val manifest = bundle.sourceReferences
        val manifestPath = bundle.module.sourceReferencesManifest?.value
            ?.let { "$moduleDir/$it" }
        val owners = sourceReferenceOwners(bundle)
        val referencedIds = owners.flatMap { it.second }.toSet()
        if (manifest == null) {
            checks.add(
                "SOURCE_REFERENCES_MANIFEST",
                referencedIds.isEmpty(),
                if (referencedIds.isEmpty()) {
                    "aucune référence de provenance déclarée"
                } else {
                    "des objets référencent des sources sans catalogue source_references_manifest"
                },
                "$moduleDir/module.json",
            )
            return
        }

        checks.add(
            "SOURCE_REFERENCES_MODULE_ID",
            manifest.moduleId == bundle.module.moduleId,
            "module_id du catalogue de provenance cohérent",
            manifestPath,
        )
        val ids = manifest.references.map { it.referenceId }
        checks.add(
            "SOURCE_REFERENCE_IDS_UNIQUE",
            ids.size == ids.toSet().size,
            "identifiants de références de provenance uniques",
            manifestPath,
        )
        val byId = manifest.references.associateBy { it.referenceId }
        for (reference in manifest.references) {
            checkSourceReference(checks, reference, lessonIds, manifestPath)
        }
        val unknown = referencedIds - byId.keys
        checks.add(
            "SOURCE_REFERENCE_RESOLVE",
            unknown.isEmpty(),
            if (unknown.isEmpty()) "toutes les références de provenance existent"
            else "références de provenance inconnues : ${unknown.map { it.value }.sorted()}",
            manifestPath,
        )
        val pendingOnPublished = owners
            .filter { it.first == LifecycleStatus.PUBLISHED }
            .flatMap { (_, refs) -> refs.filter { byId[it]?.validationStatus != SourceValidationStatus.VERIFIED } }
            .distinct()
        checks.add(
            "SOURCE_REFERENCE_PUBLISH_GATE",
            pendingOnPublished.isEmpty(),
            if (pendingOnPublished.isEmpty()) {
                "les contenus publiés possèdent une provenance vérifiée"
            } else {
                "provenance non vérifiée sur du contenu publié : ${pendingOnPublished.map { it.value }.sorted()}"
            },
            manifestPath,
        )
    }

    private fun checkSourceReference(
        checks: Checks,
        reference: SourceReference,
        lessonIds: Set<LessonId>,
        manifestPath: String?,
    ) {
        checks.add(
            "SOURCE_REFERENCE_PAGES",
            reference.pageStart == null ||
                (reference.pageStart >= 1 &&
                    (reference.pageEnd == null || reference.pageEnd >= reference.pageStart)),
            "${reference.referenceId.value} : plage de pages cohérente",
            manifestPath,
        )
        checks.add(
            "SOURCE_REFERENCE_CONFIDENCE",
            reference.confidence == null || reference.confidence in 0.0..1.0,
            "${reference.referenceId.value} : confiance absente ou comprise entre 0 et 1",
            manifestPath,
        )
        val verifiedFields = reference.validationStatus != SourceValidationStatus.VERIFIED ||
            (!reference.validatedBy.isNullOrBlank() && reference.validatedAt != null)
        checks.add(
            "SOURCE_REFERENCE_VERIFIED_FIELDS",
            verifiedFields,
            "${reference.referenceId.value} : une référence VERIFIED déclare son réviseur et sa date",
            manifestPath,
        )
        val rejectedFields = reference.validationStatus != SourceValidationStatus.REJECTED ||
            !reference.validatedBy.isNullOrBlank()
        checks.add(
            "SOURCE_REFERENCE_REJECTED_FIELDS",
            rejectedFields,
            "${reference.referenceId.value} : une référence REJECTED conserve son réviseur",
            manifestPath,
        )
        val links = reference.contentLinks
        checks.add(
            "SOURCE_REFERENCE_CONTENT_LINKS",
            links.map { "${it.contentType}:${it.contentId}" }.let { it.size == it.toSet().size },
            "${reference.referenceId.value} : liens de contenu uniques",
            manifestPath,
        )
        val unknownLessonLinks = links
            .filter { it.contentType == bi.mwalimu.education.core.model.SourceContentType.LESSON }
            .mapNotNull { runCatching { LessonId(it.contentId) }.getOrNull() }
            .filterNot { it in lessonIds }
        checks.add(
            "SOURCE_REFERENCE_LESSON_LINK",
            unknownLessonLinks.isEmpty(),
            if (unknownLessonLinks.isEmpty()) {
                "${reference.referenceId.value} : liens de leçons connus"
            } else {
                "${reference.referenceId.value} : leçons liées inconnues ${unknownLessonLinks.map { it.value }}"
            },
            manifestPath,
        )
    }

    private fun sourceReferenceOwners(bundle: ModuleBundle): List<Pair<LifecycleStatus?, List<ReferenceId>>> {
        val owners = mutableListOf<Pair<LifecycleStatus?, List<ReferenceId>>>()
        fun add(status: LifecycleStatus?, refs: List<ReferenceId>) {
            if (refs.isNotEmpty()) owners += status to refs
        }
        for (lesson in bundle.lessons.values) {
            add(lesson.status, lesson.sourceReferenceIds)
            lesson.objectives.forEach { add(it.status, it.sourceReferenceIds) }
            lesson.prerequisites.forEach { add(it.status, it.sourceReferenceIds) }
            lesson.content.forEach { add(it.status, it.sourceReferenceIds) }
            lesson.activities.forEach { add(it.status, it.sourceReferenceIds) }
            lesson.exercises.forEach { add(it.status, it.sourceReferenceIds) }
            lesson.assessment?.let { add(it.status, it.sourceReferenceIds) }
            lesson.remediation?.let { add(it.status, it.sourceReferenceIds) }
        }
        bundle.metadata.competencies.forEach { add(it.status, it.sourceReferenceIds) }
        bundle.metadata.generalObjectives.forEach { add(it.status, it.sourceReferenceIds) }
        bundle.metadata.prerequisites.forEach { add(it.status, it.sourceReferenceIds) }
        bundle.assessments.assessments.forEach { add(it.status, it.sourceReferenceIds) }
        bundle.resources.resources.forEach { resource ->
            val status = when (resource.status) {
                ResourceStatus.PUBLISHED -> LifecycleStatus.PUBLISHED
                ResourceStatus.VALIDATED -> LifecycleStatus.VALIDATED
                ResourceStatus.REVIEW -> LifecycleStatus.REVIEW
                ResourceStatus.DRAFT -> LifecycleStatus.DRAFT
                ResourceStatus.ARCHIVED -> LifecycleStatus.ARCHIVED
                ResourceStatus.MISSING,
                ResourceStatus.PLACEHOLDER,
                -> null
            }
            add(status, resource.sourceReferenceIds)
        }
        return owners
    }

    private fun checkLessonStatus(
        checks: Checks,
        lesson: Lesson,
        declaredStatus: LifecycleStatus,
        bundle: ModuleBundle,
        moduleDir: String,
        path: String?,
    ) {
        checks.add(
            "LESSON_STATUS_MATCH",
            lesson.status == declaredStatus,
            "${lesson.lessonId.value} : statut de module.json cohérent",
            path?.let { "$moduleDir/$it" },
        )
        if (lesson.status == LifecycleStatus.VALIDATED || lesson.status == LifecycleStatus.PUBLISHED) {
            checks.add(
                "LESSON_VALIDATION_GATE",
                bundle.metadata.validation.linguistic == ValidationState.PASS,
                "${lesson.lessonId.value} : validation linguistique requise pour ${lesson.status}",
                path?.let { "$moduleDir/$it" },
            )
        }
        if (lesson.status == LifecycleStatus.PUBLISHED) {
            val allAxes = bundle.metadata.validation.technical == ValidationState.PASS &&
                bundle.metadata.validation.pedagogical == ValidationState.PASS &&
                bundle.metadata.validation.linguistic == ValidationState.PASS
            checks.add(
                "LESSON_PUBLISHED_GATE",
                allAxes && bundle.module.status == LifecycleStatus.PUBLISHED,
                "${lesson.lessonId.value} : PUBLISHED exige les trois axes PASS et un module PUBLISHED",
                path?.let { "$moduleDir/$it" },
            )
        }
    }

    private fun checkLinguisticGuard(
        checks: Checks,
        lesson: Lesson,
        moduleDir: String,
        path: String?,
    ) {
        if (lesson.status != LifecycleStatus.DRAFT) return
        val offenders = lesson.content
            .filter {
                it.type in setOf(
                    ContentBlockType.LETTER,
                    ContentBlockType.SYLLABLE,
                    ContentBlockType.WORD,
                    ContentBlockType.SENTENCE,
                ) && !it.text.isNullOrBlank()
            }
            .map { it.blockId.value }
        checks.add(
            "DRAFT_NO_LINGUISTIC_BLOCKS",
            offenders.isEmpty(),
            if (offenders.isEmpty()) "aucun bloc linguistique renseigné dans une leçon DRAFT"
            else "${lesson.lessonId.value} : blocs à retirer $offenders",
            path?.let { "$moduleDir/$it" },
        )

        val boardWarnings = mutableListOf<String>()
        for (activity in lesson.activities) {
            val notes = buildString {
                append(activity.teacherNotes.orEmpty())
                append(' ')
                append(lesson.metadata.validationNotes.joinToString(" "))
            }.lowercase()
            val labeledDemo = listOf("technique", "démonstration", "demonstration").any { it in notes }
            for (action in activity.boardActions) {
                if (action.action in setOf(
                        BoardActionType.SHOW_LETTER,
                        BoardActionType.SHOW_SYLLABLE,
                        BoardActionType.SHOW_WORD,
                    ) && !labeledDemo
                ) {
                    boardWarnings += "${activity.activityId.value}:${action.action}"
                }
            }
        }
        checks.warnIf(
            "DRAFT_BOARD_LINGUISTIC_WARNING",
            boardWarnings.isEmpty(),
            "actions de tableau linguistiques à étiqueter comme démonstration technique : $boardWarnings",
            path?.let { "$moduleDir/$it" },
        )
    }

    private fun validationObjectiveReferences(
        checks: Checks,
        lesson: Lesson,
        competencyIds: Set<CompetencyId>,
        moduleDir: String,
        path: String?,
    ) {
        val unknown = lesson.objectives.flatMap { it.competencyIds }.filterNot { it in competencyIds }
        checks.add(
            "LESSON_OBJECTIVE_COMPETENCIES",
            unknown.isEmpty(),
            if (unknown.isEmpty()) "${lesson.lessonId.value} : objectifs reliés à des compétences connues"
            else "${lesson.lessonId.value} : compétences inconnues ${unknown.map { it.value }.distinct()}",
            path?.let { "$moduleDir/$it" },
        )
    }

    private fun checkExercise(
        checks: Checks,
        exercise: Exercise,
        moduleDir: String,
        path: String?,
    ) {
        val exercisePath = path?.let { "$moduleDir/$it" }
        checks.add(
            "EXERCISE_GRADING",
            exercise.grading.maxScore >= 1 &&
                exercise.grading.passScore in 0..exercise.grading.maxScore,
            "${exercise.exerciseId.value} : barème cohérent",
            exercisePath,
        )
        checks.add(
            "EXERCISE_DIFFICULTY",
            exercise.difficulty in 1..3,
            "${exercise.exerciseId.value} : difficulté entre 1 et 3",
            exercisePath,
        )
        val choiceIds = exercise.choices.map { it.choiceId }
        checks.add(
            "EXERCISE_CHOICE_IDS_UNIQUE",
            choiceIds.size == choiceIds.toSet().size,
            "${exercise.exerciseId.value} : identifiants de choix uniques",
            exercisePath,
        )
        val unknownCorrect = exercise.correctChoiceIds.filterNot { it in choiceIds }
        checks.add(
            "EXERCISE_CORRECT_CHOICE_REF",
            unknownCorrect.isEmpty(),
            if (unknownCorrect.isEmpty()) "${exercise.exerciseId.value} : clés de choix connues"
            else "${exercise.exerciseId.value} : clés inconnues ${unknownCorrect.map { it.value }}",
            exercisePath,
        )
        if (exercise.type in setOf(
                ExerciseType.MULTIPLE_CHOICE,
                ExerciseType.IMAGE_SELECTION,
                ExerciseType.AUDIO_IDENTIFICATION,
            )
        ) {
            checks.add(
                "EXERCISE_CHOICE_COUNT",
                exercise.choices.size in 2..6,
                "${exercise.exerciseId.value} : entre 2 et 6 choix",
                exercisePath,
            )
        }
        if (exercise.answerMode == AnswerMode.DETERMINISTIC) {
            val hasAnswer = when (exercise.type) {
                ExerciseType.MULTIPLE_CHOICE,
                ExerciseType.IMAGE_SELECTION,
                ExerciseType.AUDIO_IDENTIFICATION,
                -> exercise.correctChoiceIds.isNotEmpty()

                ExerciseType.TEXT_INPUT ->
                    !exercise.expectedText.isNullOrBlank() || exercise.grading.acceptedAnswers.isNotEmpty()

                ExerciseType.LETTER_MATCHING -> exercise.matchingPairs.isNotEmpty()
                ExerciseType.SYLLABLE_ASSEMBLY -> exercise.correctSequence.isNotEmpty()
                ExerciseType.ORDERING -> exercise.correctSequence.isNotEmpty()
                ExerciseType.HANDWRITING,
                ExerciseType.ORAL_RESPONSE,
                -> false
            }
            checks.add(
                "EXERCISE_DETERMINISTIC_ANSWER",
                hasAnswer,
                if (hasAnswer) "${exercise.exerciseId.value} : réponse déterministe déclarée"
                else "${exercise.exerciseId.value} : réponse correcte obligatoire pour DETERMINISTIC",
                exercisePath,
            )
        }
        if (exercise.type == ExerciseType.HANDWRITING || exercise.type == ExerciseType.ORAL_RESPONSE) {
            checks.add(
                "EXERCISE_HUMAN_ONLY",
                exercise.answerMode != AnswerMode.DETERMINISTIC,
                "${exercise.exerciseId.value} : écriture/oral non déterministes",
                exercisePath,
            )
        }
        if (exercise.sourceType == SourceType.TECHNICAL_FIXTURE) {
            checks.add(
                "TECHNICAL_FIXTURE_STATUS",
                exercise.status != LifecycleStatus.PUBLISHED,
                "${exercise.exerciseId.value} : une fixture technique n'est jamais PUBLISHED",
                exercisePath,
            )
        }
    }

    private fun checkBoardActions(
        checks: Checks,
        activity: Activity,
        moduleDir: String,
        path: String?,
    ) {
        for (action in activity.boardActions) {
            val problems = boardPayloadProblems(action)
            checks.add(
                "BOARD_ACTION_PAYLOAD",
                problems.isEmpty(),
                if (problems.isEmpty()) "${activity.activityId.value} : action ${action.action} valide"
                else "${activity.activityId.value} : ${action.action} — ${problems.joinToString(" ; ")}",
                path?.let { "$moduleDir/$it" },
            )
        }
    }

    private fun boardPayloadProblems(action: BoardAction): List<String> {
        val payload = action.payload
        val problems = mutableListOf<String>()
        fun string(key: String, min: Int = 1, max: Int = Int.MAX_VALUE): String? {
            val value = (payload[key] as? JsonPrimitive)?.contentOrNull
            if (value == null || value.length !in min..max) {
                problems += "champ $key absent ou invalide"
                return null
            }
            return value
        }
        fun number(key: String): Double? {
            val value = (payload[key] as? JsonPrimitive)?.doubleOrNull
            if (value == null || value !in 0.0..1.0) problems += "champ $key hors de 0..1"
            return value
        }
        fun resource(key: String = "resource_id") {
            val value = string(key)
            if (value != null && !IdentifierRules.RESOURCE.matches(value)) {
                problems += "identifiant de ressource invalide"
            }
        }

        when (action.action) {
            BoardActionType.SHOW_TEXT -> {
                string("text")
                val style = string("style")
                if (style != null && style !in setOf("HEADING", "BODY", "NOTE", "EMPHASIS")) {
                    problems += "style inconnu"
                }
            }
            BoardActionType.SHOW_LETTER -> {
                string("letter", 1, 2)
                val case = string("case")
                if (case != null && case !in setOf("UPPER", "LOWER")) problems += "case inconnu"
                (payload["size"] as? JsonPrimitive)?.contentOrNull?.let {
                    if (it !in setOf("SMALL", "MEDIUM", "LARGE")) problems += "size inconnu"
                }
            }
            BoardActionType.SHOW_SYLLABLE -> string("syllable", 1, 8)
            BoardActionType.SHOW_WORD -> string("word", 1, 64)
            BoardActionType.SHOW_IMAGE -> resource()
            BoardActionType.PLAY_AUDIO -> {
                resource()
                if (payload.containsKey("repeat") && (payload["repeat"] as? JsonPrimitive)?.booleanOrNull == null) {
                    problems += "repeat doit être booléen"
                }
            }
            BoardActionType.WRITE_TEXT -> {
                string("text")
                (payload["size"] as? JsonPrimitive)?.contentOrNull?.let {
                    if (it !in setOf("SMALL", "MEDIUM", "LARGE")) problems += "size inconnu"
                }
            }
            BoardActionType.HIGHLIGHT -> {
                val target = string("target_id")
                if (target != null && !IdentifierRules.CHOICE.matches(target) && !IdentifierRules.ACTIVITY.matches(target)) {
                    problems += "target_id invalide"
                }
                val color = string("color")
                if (color != null && color !in setOf("YELLOW", "GREEN", "BLUE", "RED")) {
                    problems += "couleur inconnue"
                }
            }
            BoardActionType.DRAW_LINE -> {
                number("x1"); number("y1"); number("x2"); number("y2")
            }
            BoardActionType.SHOW_CHOICES -> {
                val choices = payload["choices"] as? JsonArray
                if (choices == null || choices.size !in 2..6) {
                    problems += "choices doit contenir 2 à 6 éléments"
                } else {
                    choices.forEachIndexed { index, element ->
                        val choice = element as? JsonObject
                        if (choice == null) {
                            problems += "choice[$index] n'est pas un objet"
                        } else {
                            val id = (choice["choice_id"] as? JsonPrimitive)?.contentOrNull
                            if (id == null || !IdentifierRules.CHOICE.matches(id)) problems += "choice[$index].choice_id invalide"
                            val label = (choice["label"] as? JsonPrimitive)?.contentOrNull
                            if (label.isNullOrBlank()) problems += "choice[$index].label absent"
                            val resourceId = (choice["resource_id"] as? JsonPrimitive)?.contentOrNull
                            if (resourceId != null && !IdentifierRules.RESOURCE.matches(resourceId)) {
                                problems += "choice[$index].resource_id invalide"
                            }
                        }
                    }
                }
            }
            BoardActionType.SHOW_WRITING_STROKES -> {
                val strokes = payload["strokes"] as? JsonArray
                if (strokes == null || strokes.isEmpty()) {
                    problems += "strokes absent"
                } else {
                    strokes.forEachIndexed { index, strokeElement ->
                        val stroke = strokeElement as? JsonArray
                        if (stroke == null || stroke.isEmpty()) {
                            problems += "stroke[$index] vide"
                        } else {
                            stroke.forEach { pointElement ->
                                val point = pointElement as? JsonObject ?: return@forEach
                                val x = (point["x"] as? JsonPrimitive)?.doubleOrNull
                                val y = (point["y"] as? JsonPrimitive)?.doubleOrNull
                                if (x == null || x !in 0.0..1.0 || y == null || y !in 0.0..1.0) {
                                    problems += "stroke[$index] point hors de 0..1"
                                }
                            }
                        }
                    }
                }
            }
            BoardActionType.CLEAR_BOARD -> {
                if (payload.isNotEmpty()) problems += "CLEAR_BOARD ne prend aucun payload"
            }
        }
        return problems
    }

    private fun collectBoardResourceIds(payload: JsonObject): List<String> {
        val ids = mutableListOf<String>()
        (payload["resource_id"] as? JsonPrimitive)?.contentOrNull?.let(ids::add)
        (payload["choices"] as? JsonArray)?.forEach { element ->
            val choice = element as? JsonObject ?: return@forEach
            (choice["resource_id"] as? JsonPrimitive)?.contentOrNull?.let(ids::add)
        }
        return ids
    }

    private fun checkResource(
        checks: Checks,
        resource: Resource,
        moduleId: String,
        lessonIds: Set<LessonId>,
        moduleDir: String,
    ) {
        val path = "$moduleDir/${resource.relativePath.value}"
        checks.add(
            "RESOURCE_MODULE_ID",
            resource.moduleId.value == moduleId,
            "${resource.resourceId.value} : module_id cohérent",
            path,
        )
        val unknownLessons = resource.lessonIds.filterNot { it in lessonIds }
        checks.add(
            "RESOURCE_LESSON_REF",
            unknownLessons.isEmpty(),
            if (unknownLessons.isEmpty()) "${resource.resourceId.value} : leçons connues"
            else "${resource.resourceId.value} : leçons inconnues ${unknownLessons.map { it.value }}",
            path,
        )
        if (resource.sourceType == ResourceSourceType.TTS_DEMO) {
            checks.add(
                "RESOURCE_TTS_LANGUAGE",
                resource.language.value == "fr",
                "${resource.resourceId.value} : une démo TTS est en français et ne simule jamais le kirundi",
                path,
            )
        }
        if (resource.type == ResourceType.IMAGE) {
            checks.add(
                "RESOURCE_IMAGE_ALT",
                !resource.altText.isNullOrBlank(),
                "${resource.resourceId.value} : texte alternatif obligatoire",
                path,
            )
        }
        if (resource.availability == ResourceAvailability.MISSING) {
            checks.add(
                "RESOURCE_MISSING_DECLARATION",
                resource.sha256 == null &&
                    resource.sizeBytes == 0L &&
                    resource.status == ResourceStatus.MISSING,
                "${resource.resourceId.value} : absence correctement déclarée",
                path,
            )
            checks.add(
                "RESOURCE_MISSING_FILE",
                !source.exists(path),
                "${resource.resourceId.value} : aucun fichier pour une ressource MISSING",
                path,
            )
        } else {
            val bytes = source.read(path)
            val problems = mutableListOf<String>()
            if (bytes == null) {
                problems += "fichier annoncé disponible mais absent"
            } else {
                if (bytes.size.toLong() != resource.sizeBytes) {
                    problems += "taille ${bytes.size} != ${resource.sizeBytes}"
                }
                val digest = MessageDigest.getInstance("SHA-256")
                    .digest(bytes)
                    .joinToString("") { "%02x".format(it.toInt() and 0xff) }
                if (resource.sha256?.value != digest) {
                    problems += "SHA-256 invalide"
                }
            }
            if (resource.status == ResourceStatus.MISSING) {
                problems += "statut MISSING incompatible avec AVAILABLE"
            }
            if (resource.type == ResourceType.AUDIO && (resource.durationMs ?: 0) <= 0) {
                problems += "durée audio obligatoire"
            }
            checks.add(
                "RESOURCE_INTEGRITY",
                problems.isEmpty(),
                if (problems.isEmpty()) "${resource.resourceId.value} : fichier et empreinte valides"
                else "${resource.resourceId.value} : ${problems.joinToString(" ; ")}",
                path,
            )
        }
    }

    private fun checkModuleStatus(
        checks: Checks,
        bundle: ModuleBundle,
        exercises: Map<bi.mwalimu.education.core.model.ExerciseId, Exercise>,
        moduleDir: String,
    ) {
        val module = bundle.module
        val validation = bundle.metadata.validation
        val report = bundle.validationReport
        if (module.status == LifecycleStatus.PUBLISHED) {
            val metadataOk = validation.technical == ValidationState.PASS &&
                validation.pedagogical == ValidationState.PASS &&
                validation.linguistic == ValidationState.PASS
            val reportOk = report.technical.status == ValidationState.PASS &&
                report.pedagogical.status == ValidationState.PASS &&
                report.linguistic.status == ValidationState.PASS
            checks.add(
                "MODULE_PUBLISHED_GATE",
                metadataOk && reportOk,
                "PUBLISHED exige PASS sur les trois axes dans metadata.json et le rapport",
                "$moduleDir/${module.validationReportPath.value}",
            )
        } else if (module.status == LifecycleStatus.REVIEW || module.status == LifecycleStatus.VALIDATED) {
            checks.add(
                "MODULE_REVIEW_GATE",
                validation.technical == ValidationState.PASS,
                "REVIEW/VALIDATED exige une validation technique PASS",
                "$moduleDir/${module.metadataPath.value}",
            )
        }

        val publishedLessons = bundle.lessons.values
            .filter { it.status == LifecycleStatus.PUBLISHED }
            .map { it.lessonId.value }
        checks.add(
            "MODULE_STATUS_LESSONS",
            publishedLessons.isEmpty() || module.status == LifecycleStatus.PUBLISHED,
            if (publishedLessons.isEmpty()) "aucune leçon publiée hors module publié"
            else "leçons PUBLISHED dans un module ${module.status} : $publishedLessons",
            "$moduleDir/module.json",
        )

        val publishedFixtures = exercises.values.filter {
            it.sourceType == SourceType.TECHNICAL_FIXTURE && it.status == LifecycleStatus.PUBLISHED
        }
        checks.add(
            "TECHNICAL_FIXTURE_STATUS",
            publishedFixtures.isEmpty(),
            if (publishedFixtures.isEmpty()) "les fixtures techniques ne sont jamais PUBLISHED"
            else "fixtures techniques publiées : ${publishedFixtures.map { it.exerciseId.value }}",
            "$moduleDir/module.json",
        )
    }

    private fun checkValidationReport(
        checks: Checks,
        bundle: ModuleBundle,
        moduleDir: String,
    ) {
        val report = bundle.validationReport
        val module = bundle.module
        val metadata = bundle.metadata
        val reportPath = "$moduleDir/${module.validationReportPath.value}"
        checks.add(
            "VALIDATION_REPORT_IDENTITY",
            report.moduleId == module.moduleId && report.moduleVersion == module.version,
            "module_id et version du rapport cohérents",
            reportPath,
        )
        for ((code, label, metadataState, reportState) in listOf(
            listOf("TECHNICAL", "technique", metadata.validation.technical, report.technical.status),
            listOf("PEDAGOGICAL", "pédagogique", metadata.validation.pedagogical, report.pedagogical.status),
            listOf("LINGUISTIC", "linguistique", metadata.validation.linguistic, report.linguistic.status),
        )) {
            checks.add(
                "METADATA_REPORT_CONSISTENCY_$code",
                metadataState == reportState,
                "axe $label cohérent entre metadata.json ($metadataState) et le rapport ($reportState)",
                reportPath,
            )
        }
        val roles = metadata.authors.map { it.role }.toSet()
        checks.add(
            "PEDAGOGICAL_REVIEWER_REQUIRED",
            report.pedagogical.status != ValidationState.PASS ||
                bi.mwalimu.education.core.model.AuthorRole.PEDAGOGICAL_REVIEWER in roles,
            "un axe pédagogique PASS exige au moins un auteur PEDAGOGICAL_REVIEWER",
            reportPath,
        )
        checks.add(
            "LINGUISTIC_REVIEWER_REQUIRED",
            report.linguistic.status != ValidationState.PASS ||
                bi.mwalimu.education.core.model.AuthorRole.LINGUISTIC_REVIEWER in roles,
            "un axe linguistique PASS exige au moins un auteur LINGUISTIC_REVIEWER",
            reportPath,
        )
    }

    private class Checks {
        val items = mutableListOf<ValidationCheck>()

        fun add(
            code: String,
            ok: Boolean,
            message: String,
            path: String? = null,
            warning: Boolean = false,
        ) {
            val status = when {
                ok -> ValidationState.PASS
                warning -> ValidationState.WARN
                else -> ValidationState.FAIL
            }
            items += ValidationCheck(
                code = code,
                status = status,
                message = message,
                path = path?.let { runCatching { bi.mwalimu.education.core.model.RelativePath(it) }.getOrNull() },
            )
        }

        fun fail(code: String, message: String, path: String? = null) {
            add(code, false, message, path)
        }

        fun warnIf(code: String, ok: Boolean, message: String, path: String? = null) {
            if (!ok) add(code, false, message, path, warning = true)
            else add(code, true, message, path)
        }
    }
}

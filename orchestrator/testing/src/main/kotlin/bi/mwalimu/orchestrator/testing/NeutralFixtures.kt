package bi.mwalimu.orchestrator.testing

import bi.mwalimu.orchestrator.model.ActivityId
import bi.mwalimu.orchestrator.model.AnswerSpec
import bi.mwalimu.orchestrator.model.Competency
import bi.mwalimu.orchestrator.model.CompetencyId
import bi.mwalimu.orchestrator.model.CompletionRule
import bi.mwalimu.orchestrator.model.CurriculumSearchRequest
import bi.mwalimu.orchestrator.model.DifficultyLevel
import bi.mwalimu.orchestrator.model.EvidenceBundle
import bi.mwalimu.orchestrator.model.EvidencePassage
import bi.mwalimu.orchestrator.model.Exercise
import bi.mwalimu.orchestrator.model.ExerciseId
import bi.mwalimu.orchestrator.model.ExerciseOption
import bi.mwalimu.orchestrator.model.ExerciseType
import bi.mwalimu.orchestrator.model.ExplanationPace
import bi.mwalimu.orchestrator.model.GradeLevel
import bi.mwalimu.orchestrator.model.InputId
import bi.mwalimu.orchestrator.model.InputType
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.LearnerPreferences
import bi.mwalimu.orchestrator.model.LearnerProfile
import bi.mwalimu.orchestrator.model.LearningObjective
import bi.mwalimu.orchestrator.model.LearningResource
import bi.mwalimu.orchestrator.model.Lesson
import bi.mwalimu.orchestrator.model.LessonActivityType
import bi.mwalimu.orchestrator.model.LessonId
import bi.mwalimu.orchestrator.model.LessonPlan
import bi.mwalimu.orchestrator.model.LessonProgress
import bi.mwalimu.orchestrator.model.LessonStatus
import bi.mwalimu.orchestrator.model.ModuleId
import bi.mwalimu.orchestrator.model.ObjectiveId
import bi.mwalimu.orchestrator.model.PassageId
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.PlannedActivity
import bi.mwalimu.orchestrator.model.PromptBundle
import bi.mwalimu.orchestrator.model.PromptMessage
import bi.mwalimu.orchestrator.model.PromptRole
import bi.mwalimu.orchestrator.model.Provenance
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.model.ResourceId
import bi.mwalimu.orchestrator.model.ResourceType
import bi.mwalimu.orchestrator.model.SearchHit
import bi.mwalimu.orchestrator.model.SessionId
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.SessionStatus
import bi.mwalimu.orchestrator.model.SourceType
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.model.StudentInput
import bi.mwalimu.orchestrator.model.TurnId
import bi.mwalimu.orchestrator.model.TutorTurn
import bi.mwalimu.orchestrator.model.ValidationStatus
import java.time.Instant

/**
 * Données neutres, sans dépendance à un chapitre réel de l'Education Core.
 * Elles servent uniquement à tester les contrats et les faux ports.
 */
object NeutralFixtures {
    val now: Instant = Instant.parse("2026-01-01T00:00:00Z")

    val studentId = StudentId("student-demo")
    val sessionId = SessionId("session-demo")
    val turnId = TurnId("turn-demo")
    val inputId = InputId("input-demo")
    val requestId = RequestId("request-demo")
    val moduleId = ModuleId("module-demo")
    val lessonId = LessonId("lesson-demo")
    val activityId = ActivityId("activity-demo")
    val exerciseActivityId = ActivityId("activity-exercise")
    val exerciseId = ExerciseId("exercise-demo")
    val competencyId = CompetencyId("competency-demo")
    val objectiveId = ObjectiveId("objective-demo")
    val resourceId = ResourceId("resource-demo")
    val passageId = PassageId("passage-demo")

    val grade = GradeLevel("8e")
    val language = LanguageCode.FRENCH

    val provenance = Provenance(
        sourceType = SourceType.OFFICIAL_CURRICULUM,
        sourceId = "demo-source",
        locator = "page 1",
        version = "1.0",
    )

    val objective = LearningObjective(
        objectiveId = objectiveId,
        description = "Comprendre une notion de démonstration.",
        competencyId = competencyId,
        successCriteria = listOf("Expliquer la notion avec ses propres mots."),
    )

    val competency = Competency(
        competencyId = competencyId,
        label = "Compétence de démonstration",
        description = "Compétence neutre utilisée par les tests.",
    )

    val lesson = Lesson(
        lessonId = lessonId,
        moduleId = moduleId,
        title = "Leçon de démonstration",
        language = language,
        grade = grade,
        objectives = listOf(objective),
        competencies = listOf(competency),
        resourceIds = listOf(resourceId),
        summary = "Résumé neutre de la leçon de démonstration.",
        validationStatus = ValidationStatus.VALIDATED,
        provenance = provenance,
        version = "1.0",
    )

    val lessonPlan = LessonPlan(
        lessonId = lessonId,
        activities = listOf(
            PlannedActivity(
                activityId = activityId,
                type = LessonActivityType.EXPLANATION,
                title = "Explication guidée",
                objectiveIds = listOf(objectiveId),
                resourceIds = listOf(resourceId),
                estimatedDurationSeconds = 180,
                completionRule = CompletionRule.VIEWED,
            ),
            PlannedActivity(
                activityId = exerciseActivityId,
                type = LessonActivityType.EXERCISE,
                title = "Exercice de vérification",
                objectiveIds = listOf(objectiveId),
                exerciseIds = listOf(exerciseId),
                estimatedDurationSeconds = 120,
                completionRule = CompletionRule.CORRECT_OR_MAX_ATTEMPTS,
            ),
        ),
        version = "1.0",
    )

    val exercise = Exercise(
        exerciseId = exerciseId,
        lessonId = lessonId,
        activityId = exerciseActivityId,
        competencyId = competencyId,
        prompt = "Quelle réponse est correcte ?",
        type = ExerciseType.MULTIPLE_CHOICE,
        options = listOf(
            ExerciseOption("a", "Première réponse"),
            ExerciseOption("b", "Deuxième réponse"),
        ),
        answerSpec = AnswerSpec.MultipleChoice(correctOptionIds = setOf("b")),
        explanation = "La deuxième réponse est correcte.",
        difficulty = DifficultyLevel.STANDARD,
        language = language,
        validationStatus = ValidationStatus.VALIDATED,
        provenance = provenance,
    )

    val learningResource = LearningResource(
        resourceId = resourceId,
        type = ResourceType.TEXT,
        title = "Ressource de démonstration",
        localAssetId = "demo/resource.txt",
        mimeType = "text/plain",
        language = language,
        validationStatus = ValidationStatus.VALIDATED,
        provenance = provenance,
    )

    val learnerProfile = LearnerProfile(
        studentId = studentId,
        grade = grade,
        preferredLanguage = language,
        preferences = LearnerPreferences(
            explanationPace = ExplanationPace.NORMAL,
            prefersExamples = true,
            audioEnabled = true,
        ),
        updatedAt = now,
    )

    val session = SessionSnapshot(
        sessionId = sessionId,
        studentId = studentId,
        status = SessionStatus.ACTIVE,
        language = language,
        grade = grade,
        currentModuleId = moduleId,
        currentLessonId = lessonId,
        currentActivityId = activityId,
        lessonProgress = LessonProgress(
            lessonId = lessonId,
            currentActivityId = activityId,
            status = LessonStatus.IN_PROGRESS,
            updatedAt = now,
        ),
        createdAt = now,
        updatedAt = now,
        lastInteractionAt = now,
    )

    val studentInput = StudentInput(
        inputId = inputId,
        studentId = studentId,
        sessionId = sessionId,
        type = InputType.TEXT,
        content = "Explique-moi cette notion.",
        language = language,
        timestamp = now,
    )

    val prompt = PromptBundle(
        system = "Tu es MWALIMU. Réponds brièvement et cite les sources.",
        messages = listOf(
            PromptMessage(
                role = PromptRole.USER,
                content = "Explique la notion de démonstration.",
            ),
        ),
        templateId = "tutor-answer",
        templateVersion = "1.0",
    )

    val searchHit = SearchHit(
        passageId = passageId,
        resourceId = resourceId,
        lessonId = lessonId,
        title = "Ressource de démonstration",
        excerpt = "Extrait neutre utilisé par les tests.",
        score = 0.9,
        language = language,
        validationStatus = ValidationStatus.VALIDATED,
        locator = "page 1",
        provenance = provenance,
    )

    val evidence = EvidenceBundle(
        query = "notion de démonstration",
        passages = listOf(
            EvidencePassage(
                passageId = passageId,
                resourceId = resourceId,
                lessonId = lessonId,
                title = searchHit.title,
                text = searchHit.excerpt,
                language = language,
                validationStatus = ValidationStatus.VALIDATED,
                locator = searchHit.locator,
                score = searchHit.score,
                provenance = provenance,
            ),
        ),
        coreVersion = "demo-core-1.0",
        candidatesCount = 1,
        excludedCount = 0,
    )

    fun tutorTurn(
        assistantText: String = "Voici une explication de démonstration.",
        strategy: PedagogicalStrategy = PedagogicalStrategy.EXPLAIN,
    ): TutorTurn = TutorTurn(
        turnId = turnId,
        sessionId = sessionId,
        assistantText = assistantText,
        speechText = assistantText,
        strategy = strategy,
        generatedAt = now,
    )

    fun searchRequest(): CurriculumSearchRequest = CurriculumSearchRequest(
        query = "notion de démonstration",
        language = language,
    )
}

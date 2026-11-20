package bi.mwalimu.orchestrator.core.retrieval

import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.CurriculumContentType
import bi.mwalimu.orchestrator.model.CurriculumFilters
import bi.mwalimu.orchestrator.model.CurriculumSearchRequest
import bi.mwalimu.orchestrator.model.CurriculumSearchResult
import bi.mwalimu.orchestrator.model.EvidenceBundle
import bi.mwalimu.orchestrator.model.EvidencePassage
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.TurnContext
import bi.mwalimu.orchestrator.model.ValidationStatus
import bi.mwalimu.orchestrator.spi.EducationCorePort

interface RetrievalManager {
    suspend fun retrieve(context: TurnContext): OrchestratorResult<EvidenceBundle>
}

/**
 * Retrieval borné, sans génération ni décision pédagogique.
 *
 * Le gestionnaire ne conserve que des passages validés (ou reconstruits si le
 * flag est activé), de la langue demandée, triés par score et limités en nombre
 * et en caractères.
 */
class EducationCoreRetrievalManager(
    private val educationCore: EducationCorePort,
    private val config: OrchestratorConfig = OrchestratorConfig(),
    private val minScore: Double = 0.0,
) : RetrievalManager {

    override suspend fun retrieve(context: TurnContext): OrchestratorResult<EvidenceBundle> {
        val allowedStatuses = if (config.allowReconstructedContent) {
            setOf(ValidationStatus.VALIDATED, ValidationStatus.RECONSTRUCTED)
        } else {
            setOf(ValidationStatus.VALIDATED)
        }
        val request = CurriculumSearchRequest(
            query = context.normalizedInput.normalizedContent,
            filters = CurriculumFilters(
                grade = context.learnerProfile.grade,
                moduleId = context.session.currentModuleId,
                lessonId = context.session.currentLessonId,
                // Le tuteur explique à partir du texte de la leçon. Les
                // énoncés et surtout les choix des exercices ne doivent pas
                // être injectés comme des faits : un petit modèle peut
                // recopier un distracteur (« les paniers en roseau ») comme
                // s'il s'agissait d'une menace réelle.
                contentTypes = setOf(CurriculumContentType.LESSON),
                validationStatuses = allowedStatuses,
            ),
            language = context.normalizedInput.language,
            limit = maxOf(config.maxEvidencePassages * 3, 10),
        )

        return when (val result = educationCore.search(request)) {
            is OrchestratorResult.Success -> OrchestratorResult.Success(
                selectEvidence(
                    result = result.value,
                    query = request.query,
                    requestLanguage = request.language,
                    allowedStatuses = allowedStatuses,
                ),
            )

            is OrchestratorResult.Failure -> OrchestratorResult.Failure(result.error)
        }
    }

    private fun selectEvidence(
        result: CurriculumSearchResult,
        query: String,
        requestLanguage: LanguageCode,
        allowedStatuses: Set<ValidationStatus>,
    ): EvidenceBundle {
        val eligible = result.hits
            .asSequence()
            .filter { hit ->
                hit.language == requestLanguage &&
                    hit.validationStatus in allowedStatuses &&
                    hit.score >= minScore &&
                    hit.excerpt.isNotBlank()
            }
            .distinctBy { hit -> hit.passageId }
            .sortedByDescending { hit -> hit.score }
            .toList()

        val selected = mutableListOf<EvidencePassage>()
        var characters = 0
        for (hit in eligible) {
            if (selected.size >= config.maxEvidencePassages) break
            if (characters + hit.excerpt.length > config.maxEvidenceCharacters) continue
            selected += EvidencePassage(
                passageId = hit.passageId,
                resourceId = hit.resourceId,
                lessonId = hit.lessonId,
                title = hit.title,
                text = hit.excerpt,
                language = hit.language,
                validationStatus = hit.validationStatus,
                locator = hit.locator,
                score = hit.score,
                provenance = hit.provenance,
            )
            characters += hit.excerpt.length
        }

        return EvidenceBundle(
            query = query,
            passages = selected,
            coreVersion = result.coreVersion,
            candidatesCount = result.hits.size,
            excludedCount = result.hits.size - selected.size,
        )
    }
}

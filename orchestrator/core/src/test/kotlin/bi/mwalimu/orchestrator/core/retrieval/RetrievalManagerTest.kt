package bi.mwalimu.orchestrator.core.retrieval

import bi.mwalimu.orchestrator.core.CoreTestData
import bi.mwalimu.orchestrator.core.failureOrFail
import bi.mwalimu.orchestrator.core.valueOrFail
import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.model.CurriculumContentType
import bi.mwalimu.orchestrator.model.CurriculumSearchResult
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.PassageId
import bi.mwalimu.orchestrator.model.SearchHit
import bi.mwalimu.orchestrator.model.ValidationStatus
import bi.mwalimu.orchestrator.testing.FakeEducationCorePort
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RetrievalManagerTest {

    @Test
    fun `filters by language status and score then limits passages`() = runTest {
        val core = FakeEducationCorePort()
        core.searchResult = CurriculumSearchResult(
            hits = listOf(
                hit("p-other", 0.99, language = LanguageCode.ENGLISH),
                hit("p-unverified", 0.98, validationStatus = ValidationStatus.UNVERIFIED),
                hit("p-a", 0.90, excerpt = "alpha"),
                hit("p-b", 0.80, excerpt = "beta"),
                hit("p-low", 0.20, excerpt = "low"),
            ),
            coreVersion = "test-core",
        )
        val manager = EducationCoreRetrievalManager(
            educationCore = core,
            config = OrchestratorConfig(maxEvidencePassages = 2, maxEvidenceCharacters = 100),
            minScore = 0.5,
        )

        val bundle = manager.retrieve(CoreTestData.turnContext()).valueOrFail()

        assertEquals("test-core", bundle.coreVersion)
        assertEquals(listOf("p-a", "p-b"), bundle.passages.map { it.passageId.value })
        assertEquals(5, bundle.candidatesCount)
        assertEquals(3, bundle.excludedCount)
        assertEquals(NeutralFixtures.grade, core.lastSearchRequest?.filters?.grade)
        assertEquals(NeutralFixtures.lessonId, core.lastSearchRequest?.filters?.lessonId)
        assertEquals(
            setOf(CurriculumContentType.LESSON),
            core.lastSearchRequest?.filters?.contentTypes,
        )
    }

    @Test
    fun `respects the character budget`() = runTest {
        val core = FakeEducationCorePort()
        core.searchResult = CurriculumSearchResult(
            hits = listOf(
                hit("p-a", 0.9, excerpt = "abcde"),
                hit("p-b", 0.8, excerpt = "fghij"),
            ),
            coreVersion = "test-core",
        )
        val manager = EducationCoreRetrievalManager(
            educationCore = core,
            config = OrchestratorConfig(maxEvidencePassages = 2, maxEvidenceCharacters = 5),
        )

        val bundle = manager.retrieve(CoreTestData.turnContext()).valueOrFail()

        assertEquals(1, bundle.passages.size)
        assertEquals("p-a", bundle.passages.single().passageId.value)
        assertEquals(1, bundle.excludedCount)
    }

    @Test
    fun `deduplicates passages before selection`() = runTest {
        val core = FakeEducationCorePort()
        core.searchResult = CurriculumSearchResult(
            hits = listOf(
                hit("p-a", 0.9, excerpt = "alpha"),
                hit("p-a", 0.8, excerpt = "duplicate"),
            ),
            coreVersion = "test-core",
        )
        val manager = EducationCoreRetrievalManager(educationCore = core)

        val bundle = manager.retrieve(CoreTestData.turnContext()).valueOrFail()

        assertEquals(1, bundle.passages.size)
        assertEquals("alpha", bundle.passages.single().text)
    }

    @Test
    fun `reconstructed content is excluded by default and allowed by config`() = runTest {
        val hit = hit(
            passageId = "p-reconstructed",
            score = 0.9,
            validationStatus = ValidationStatus.RECONSTRUCTED,
        )
        val core = FakeEducationCorePort()
        core.searchResult = CurriculumSearchResult(listOf(hit), "test-core")

        val strict = EducationCoreRetrievalManager(educationCore = core)
            .retrieve(CoreTestData.turnContext())
            .valueOrFail()
        val permissive = EducationCoreRetrievalManager(
            educationCore = core,
            config = OrchestratorConfig(allowReconstructedContent = true),
        ).retrieve(CoreTestData.turnContext()).valueOrFail()

        assertTrue(strict.passages.isEmpty())
        assertEquals(1, permissive.passages.size)
    }

    @Test
    fun `returns an empty bundle when the core has no matching hit`() = runTest {
        val core = FakeEducationCorePort()
        core.searchResult = CurriculumSearchResult(emptyList(), "test-core")

        val bundle = EducationCoreRetrievalManager(core)
            .retrieve(CoreTestData.turnContext())
            .valueOrFail()

        assertTrue(bundle.passages.isEmpty())
        assertEquals(0, bundle.candidatesCount)
    }

    @Test
    fun `propagates education core failures`() = runTest {
        val core = FakeEducationCorePort()
        core.searchError = OrchestratorError(
            code = OrchestratorErrorCode.EDUCATION_CORE_UNAVAILABLE,
            recoverable = true,
            userMessageKey = "error.education_core_unavailable",
        )

        val error = EducationCoreRetrievalManager(core)
            .retrieve(CoreTestData.turnContext())
            .failureOrFail()

        assertEquals(OrchestratorErrorCode.EDUCATION_CORE_UNAVAILABLE, error.code)
    }

    private fun hit(
        passageId: String,
        score: Double,
        excerpt: String = "extrait",
        language: LanguageCode = NeutralFixtures.language,
        validationStatus: ValidationStatus = ValidationStatus.VALIDATED,
    ): SearchHit = NeutralFixtures.searchHit.copy(
        passageId = PassageId(passageId),
        excerpt = excerpt,
        score = score,
        language = language,
        validationStatus = validationStatus,
    )
}

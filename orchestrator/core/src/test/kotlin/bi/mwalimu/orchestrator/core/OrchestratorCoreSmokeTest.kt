package bi.mwalimu.orchestrator.core

import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.testing.FakeEducationCorePort
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrchestratorCoreSmokeTest {

    @Test
    fun `core module marker is stable`() {
        assertEquals("orchestrator-core", OrchestratorCore.MODULE_NAME)
    }

    @Test
    fun `core can consume api contracts through a fake port`() = runTest {
        val educationCore = FakeEducationCorePort()

        val result = educationCore.getLesson(
            lessonId = NeutralFixtures.lessonId,
            language = NeutralFixtures.language,
        )

        assertTrue(result is OrchestratorResult.Success)
    }
}

package bi.mwalimu.orchestrator.testing

import bi.mwalimu.orchestrator.error.OrchestratorResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TestingModuleSmokeTest {

    @Test
    fun `testing module marker is stable`() {
        assertEquals("orchestrator-testing", OrchestratorTesting.MODULE_NAME)
    }

    @Test
    fun `in-memory session store exposes neutral fixtures`() = runTest {
        val store = InMemorySessionStorePort(listOf(NeutralFixtures.session))

        val result = store.load(
            studentId = NeutralFixtures.studentId,
            sessionId = NeutralFixtures.sessionId,
        )

        assertTrue(result is OrchestratorResult.Success)
    }
}

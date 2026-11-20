package bi.mwalimu.orchestrator.runtime

import bi.mwalimu.orchestrator.core.OrchestratorCore
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import org.junit.Assert.assertEquals
import org.junit.Test

class OrchestratorRuntimeSmokeTest {

    @Test
    fun `runtime module marker is stable`() {
        assertEquals("orchestrator-runtime", OrchestratorRuntime.MODULE_NAME)
    }

    @Test
    fun `runtime can consume core contracts and neutral fixtures`() {
        assertEquals("orchestrator-core", OrchestratorCore.MODULE_NAME)
        assertEquals("lesson-demo", NeutralFixtures.lesson.lessonId.value)
    }
}

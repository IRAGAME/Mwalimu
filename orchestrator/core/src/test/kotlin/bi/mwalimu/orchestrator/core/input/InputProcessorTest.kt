package bi.mwalimu.orchestrator.core.input

import bi.mwalimu.orchestrator.core.failureOrFail
import bi.mwalimu.orchestrator.core.valueOrFail
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputProcessorTest {

    private val processor = DeterministicInputProcessor()

    @Test
    fun `normalizes whitespace and preserves meaningful content`() = runTest {
        val input = NeutralFixtures.studentInput.copy(
            content = "  Pourquoi   cette\tnotion  ?  ",
        )

        val normalized = processor.process(input).valueOrFail()

        assertEquals("Pourquoi cette notion ?", normalized.normalizedContent)
        assertEquals("  Pourquoi   cette\tnotion  ?  ", normalized.originalContent)
        assertFalse(normalized.isCommand)
        assertTrue(normalized.estimatedTokens > 0)
    }

    @Test
    fun `detects explicit navigation command`() = runTest {
        val input = NeutralFixtures.studentInput.copy(content = "  /suivant  ")

        val normalized = processor.process(input).valueOrFail()

        assertEquals("/suivant", normalized.normalizedContent)
        assertTrue(normalized.isCommand)
    }

    @Test
    fun `rejects blank input with a structured error`() = runTest {
        val input = NeutralFixtures.studentInput.copy(content = " \n\t ")

        val error = processor.process(input).failureOrFail()

        assertEquals(OrchestratorErrorCode.INVALID_REQUEST, error.code)
        assertTrue(error.recoverable)
    }
}

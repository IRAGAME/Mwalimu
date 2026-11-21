package bi.mwalimu.app.orchestrator

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorWelcomeMessageTest {

    @Test
    fun `welcome message uses the learner name`() {
        val message = tutorWelcomeMessage("Ndayizeye")

        assertTrue(message.startsWith("Bonjour Ndayizeye !"))
        assertFalse(message.contains("Aline"))
        assertTrue(message.contains("MWALIMU"))
    }

    @Test
    fun `welcome message stays neutral without a name`() {
        val message = tutorWelcomeMessage("   ")

        assertTrue(message.startsWith("Bonjour !"))
        assertFalse(message.contains("Aline"))
    }
}

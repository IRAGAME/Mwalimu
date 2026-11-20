package bi.mwalimu.orchestrator.spi

import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.event.OrchestratorEvent
import java.time.Instant

interface Clock {
    fun now(): Instant
}

interface IdGenerator {
    fun newId(prefix: String): String
}

/**
 * Journalisation sans dépendance Android. Les implémentations doivent
 * masquer les données personnelles et les contenus pédagogiques sensibles.
 */
interface OrchestratorLogger {
    fun log(event: OrchestratorEvent)

    fun warn(
        code: OrchestratorErrorCode,
        message: String,
        cause: Throwable? = null,
    )
}

package bi.mwalimu.app.orchestrator

import android.util.Log
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.event.OrchestratorEvent
import bi.mwalimu.orchestrator.spi.OrchestratorLogger

/**
 * Journalisation locale minimale.
 *
 * Les attributs d'événements ne contiennent ni question ni réponse complète ;
 * ils servent au diagnostic du parcours et des sources.
 */
class AndroidOrchestratorLogger(
    private val tag: String = "MWALIMU-ORCH",
) : OrchestratorLogger {

    override fun log(event: OrchestratorEvent) {
        val attributes = if (event.attributes.isEmpty()) {
            ""
        } else {
            event.attributes.entries.joinToString(prefix = " ", separator = " ") { entry ->
                "${entry.key}=${entry.value}"
            }
        }
        val error = event.errorCode?.let { code -> " error=$code" }.orEmpty()
        Log.d(
            tag,
            "${event.type} session=${event.sessionId?.value ?: "-"}" +
                " request=${event.requestId?.value ?: "-"}$error$attributes",
        )
    }

    override fun warn(
        code: OrchestratorErrorCode,
        message: String,
        cause: Throwable?,
    ) {
        Log.w(tag, "$code $message", cause)
    }
}

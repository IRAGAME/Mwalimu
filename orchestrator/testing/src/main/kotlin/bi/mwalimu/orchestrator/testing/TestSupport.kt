package bi.mwalimu.orchestrator.testing

import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.event.OrchestratorEvent
import bi.mwalimu.orchestrator.spi.Clock
import bi.mwalimu.orchestrator.spi.IdGenerator
import bi.mwalimu.orchestrator.spi.OrchestratorLogger
import java.time.Duration
import java.time.Instant

internal fun <T> failure(
    code: OrchestratorErrorCode,
    message: String = code.name,
): OrchestratorResult<T> = OrchestratorResult.Failure(
    OrchestratorError(
        code = code,
        recoverable = true,
        userMessageKey = "error.${code.name.lowercase()}",
        debugMessage = message,
    ),
)

class FixedClock(
    private var current: Instant = NeutralFixtures.now,
) : Clock {
    override fun now(): Instant = current

    fun advanceBy(duration: Duration) {
        current = current.plus(duration)
    }
}

class SequentialIdGenerator : IdGenerator {
    private var counter = 0

    override fun newId(prefix: String): String {
        counter += 1
        return "$prefix-$counter"
    }
}

class RecordingLogger : OrchestratorLogger {
    val events: MutableList<OrchestratorEvent> = mutableListOf()
    val warnings: MutableList<Pair<OrchestratorErrorCode, String>> = mutableListOf()

    override fun log(event: OrchestratorEvent) {
        events += event
    }

    override fun warn(
        code: OrchestratorErrorCode,
        message: String,
        cause: Throwable?,
    ) {
        warnings += code to message
    }
}

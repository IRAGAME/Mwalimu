package bi.mwalimu.orchestrator.runtime.support

import bi.mwalimu.orchestrator.spi.Clock
import bi.mwalimu.orchestrator.spi.IdGenerator
import java.time.Instant
import java.util.UUID

/**
 * Horloge murale du runtime.
 *
 * Les tests et les scénarios déterministes injectent leur propre [Clock].
 */
object SystemClock : Clock {
    override fun now(): Instant = Instant.now()
}

/**
 * Générateur d'identifiants opaque et local à l'appareil.
 *
 * Les préfixes restent lisibles pour le diagnostic ; ils ne contiennent aucune
 * donnée personnelle.
 */
class UuidIdGenerator : IdGenerator {
    override fun newId(prefix: String): String = "$prefix-${UUID.randomUUID()}"
}

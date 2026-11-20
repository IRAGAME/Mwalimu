package bi.mwalimu.voice.android

import kotlin.math.exp
import kotlin.math.ln

/**
 * Convertit les probabilités de tokens renvoyées par sherpa-onnx en une
 * confiance moyenne par token, dans l'intervalle [0, 1].
 *
 * sherpa-onnx expose des log-probabilités négatives (`ys_probs`). Selon les
 * versions, certaines plateformes peuvent exposer directement des
 * probabilités : on accepte les deux formes pour ne pas produire de valeurs
 * absurdes.
 *
 * Cette valeur est un indicateur technique de qualité acoustique. Ce n'est
 * **pas** une note de prononciation et elle ne doit jamais être présentée
 * comme telle à l'élève.
 */
internal fun confidenceFromTokenLogProbs(probabilities: FloatArray?): Float? {
    if (probabilities == null || probabilities.isEmpty()) return null
    var sum = 0.0
    var count = 0
    for (value in probabilities) {
        if (!value.isFinite()) continue
        val logProbability = if (value <= 0f) {
            value.toDouble()
        } else {
            ln(value.coerceIn(1e-6f, 1f).toDouble())
        }
        sum += logProbability
        count += 1
    }
    if (count == 0) return null
    return exp(sum / count)
        .coerceIn(0.0, 1.0)
        .toFloat()
}

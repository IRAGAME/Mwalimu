package bi.mwalimu.voice.android

/**
 * Ajoute un court silence autour d'un signal avant le décodeur streaming.
 *
 * Le recognizer zipformer a besoin d'un peu de contexte silencieux pour
 * finaliser le dernier token. Sans cette marge, une phrase synthétique dont on
 * vient de retirer le silence peut être tronquée à la fin.
 */
internal fun padForStreamingRecognition(
    samples: FloatArray,
    sampleRate: Int,
    leadingMillis: Int = 300,
    trailingMillis: Int = 1_500,
): FloatArray {
    if (samples.isEmpty()) return samples
    val leading = sampleRate * leadingMillis / 1_000
    val trailing = sampleRate * trailingMillis / 1_000
    if (leading <= 0 && trailing <= 0) return samples
    return FloatArray(leading + samples.size + trailing).also { padded ->
        samples.copyInto(padded, destinationOffset = leading)
    }
}

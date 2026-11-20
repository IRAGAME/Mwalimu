package bi.mwalimu.voice.android

import org.junit.Assert.assertEquals
import org.junit.Test

class FrenchSpeechTextNormalizerTest {
    @Test
    fun changesDixAccordingToTheFollowingSound() {
        assertEquals(
            "Les di qualités, diz ans, diz heures et dis.",
            normalizeFrenchForSpeech("Les dix qualités, dix ans, dix heures et dix."),
        )
    }

    @Test
    fun handlesDixCompoundsAndOrdinals() {
        assertEquals(
            "diz-huit, diz-neuf, diss-sept et dixième",
            normalizeFrenchForSpeech("dix-huit, dix-neuf, dix-sept et dixième"),
        )
    }

    @Test
    fun handlesSixLiaisons() {
        assertEquals(
            "si qualités, siz ans, sis.",
            normalizeFrenchForSpeech("six qualités, six ans, six."),
        )
        assertEquals("sixième", normalizeFrenchForSpeech("sixième"))
    }

    @Test
    fun dropsTheFinalTofHuitBeforeAConsonant() {
        assertEquals(
            "hui questions, huit ans, huit.",
            normalizeFrenchForSpeech("huit questions, huit ans, huit."),
        )
        assertEquals("huitième", normalizeFrenchForSpeech("huitième"))
    }

    @Test
    fun doesNotChangeWordsThatContainDixOrSix() {
        assertEquals(
            "dixit, dixieland, sixain et soixante",
            normalizeFrenchForSpeech("dixit, dixieland, sixain et soixante"),
        )
    }

    @Test
    fun preservesCapitalizationAtTheStartOfASentence() {
        assertEquals(
            "Di qualités. Diz ans. Dis.",
            normalizeFrenchForSpeech("Dix qualités. Dix ans. Dix."),
        )
    }

    @Test
    fun handlesNewlinesAsWordSeparators() {
        assertEquals(
            "di qualités.\ndiz ans.\ndis",
            normalizeFrenchForSpeech("dix qualités.\ndix ans.\ndix"),
        )
    }

    @Test
    fun silencesFinalDInNid() {
        assertEquals(
            "leur ni près de leur maison",
            normalizeFrenchForSpeech("leur nid près de leur maison"),
        )
        assertEquals("des ni", normalizeFrenchForSpeech("des nids"))
        assertEquals("nid-de-poule", normalizeFrenchForSpeech("nid-de-poule"))
        assertEquals("dénicher", normalizeFrenchForSpeech("dénicher"))
    }

    @Test
    fun spellsOutStandaloneLetterS() {
        assertEquals("sans esse", normalizeFrenchForSpeech("sans s"))
        assertEquals("avec un esse.", normalizeFrenchForSpeech("avec un s."))
        assertEquals(
            "Le esse de « leurs » ne s'entend pas",
            normalizeFrenchForSpeech("Le s de « leurs » ne s'entend pas"),
        )
        assertEquals("« esse »", normalizeFrenchForSpeech("« s »"))
        assertEquals("s'écrit", normalizeFrenchForSpeech("s'écrit"))
        assertEquals("sait ses leçons", normalizeFrenchForSpeech("sait ses leçons"))
    }
}

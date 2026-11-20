package bi.mwalimu.ai.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnDeviceModelSelectorTest {
    private val fourGigabytes = 3_700_000_000L
    private val twoGigabytes = 1_900_000_000L

    @Test
    fun `prefers Bonsai on a four gigabyte device when both models are bundled`() {
        val selected = OnDeviceModelSelector.select(
            availableAssetNames = setOf(
                OnDeviceModels.QWEN_2_5_0_5B.assetFileName,
                OnDeviceModels.BONSAI_2_2B.assetFileName,
            ),
            totalRamBytes = fourGigabytes,
            isLowRamDevice = false,
        )

        assertEquals(OnDeviceModels.BONSAI_2_2B.id, selected.id)
    }

    @Test
    fun `falls back to Qwen on a low RAM device when both models are bundled`() {
        val selected = OnDeviceModelSelector.select(
            availableAssetNames = setOf(
                OnDeviceModels.QWEN_2_5_0_5B.assetFileName,
                OnDeviceModels.BONSAI_2_2B.assetFileName,
            ),
            totalRamBytes = twoGigabytes,
            isLowRamDevice = false,
        )

        assertEquals(OnDeviceModels.QWEN_2_5_0_5B.id, selected.id)
    }

    @Test
    fun `honours the Android low RAM flag even when total memory is high`() {
        val selected = OnDeviceModelSelector.select(
            availableAssetNames = setOf(
                OnDeviceModels.QWEN_2_5_0_5B.assetFileName,
                OnDeviceModels.BONSAI_2_2B.assetFileName,
            ),
            totalRamBytes = fourGigabytes,
            isLowRamDevice = true,
        )

        assertEquals(OnDeviceModels.QWEN_2_5_0_5B.id, selected.id)
    }

    @Test
    fun `uses Bonsai when it is the only bundled model even on a small device`() {
        val selected = OnDeviceModelSelector.select(
            availableAssetNames = setOf(OnDeviceModels.BONSAI_2_2B.assetFileName),
            totalRamBytes = twoGigabytes,
            isLowRamDevice = true,
        )

        assertEquals(OnDeviceModels.BONSAI_2_2B.id, selected.id)
    }

    @Test
    fun `returns the Qwen fallback when no GGUF is bundled`() {
        val selected = OnDeviceModelSelector.select(
            availableAssetNames = emptySet(),
            totalRamBytes = fourGigabytes,
            isLowRamDevice = false,
        )

        assertEquals(OnDeviceModels.QWEN_2_5_0_5B.id, selected.id)
    }

    @Test
    fun `candidates put Bonsai first and keep Qwen as a runtime fallback`() {
        val candidates = OnDeviceModelSelector.candidates(
            availableAssetNames = setOf(
                OnDeviceModels.QWEN_2_5_0_5B.assetFileName,
                OnDeviceModels.BONSAI_2_2B.assetFileName,
            ),
            totalRamBytes = fourGigabytes,
            isLowRamDevice = false,
        )

        assertEquals(
            listOf(
                OnDeviceModels.BONSAI_2_2B.id,
                OnDeviceModels.QWEN_2_5_0_5B.id,
            ),
            candidates.map { spec -> spec.id },
        )
    }

    @Test
    fun `candidates put Qwen first on a low RAM device`() {
        val candidates = OnDeviceModelSelector.candidates(
            availableAssetNames = setOf(
                OnDeviceModels.QWEN_2_5_0_5B.assetFileName,
                OnDeviceModels.BONSAI_2_2B.assetFileName,
            ),
            totalRamBytes = twoGigabytes,
            isLowRamDevice = false,
        )

        assertEquals(
            listOf(
                OnDeviceModels.QWEN_2_5_0_5B.id,
                OnDeviceModels.BONSAI_2_2B.id,
            ),
            candidates.map { spec -> spec.id },
        )
    }

    @Test
    fun `candidates contain only the Qwen fallback when nothing is bundled`() {
        val candidates = OnDeviceModelSelector.candidates(
            availableAssetNames = emptySet(),
            totalRamBytes = fourGigabytes,
            isLowRamDevice = false,
        )

        assertEquals(
            listOf(OnDeviceModels.QWEN_2_5_0_5B.id),
            candidates.map { spec -> spec.id },
        )
    }

    @Test
    fun `Bonsai disables thinking and uses the published non thinking sampling`() {
        val bonsai = OnDeviceModels.BONSAI_2_2B

        assertFalse(bonsai.enableThinking!!)
        assertEquals(0.7, bonsai.sampling.temperature, 0.0001)
        assertEquals(0.80, bonsai.sampling.topP, 0.0001)
        assertEquals(20, bonsai.sampling.topK)
        assertEquals(1.0f, bonsai.sampling.repeatPenalty, 0.0001f)
        assertEquals(64, bonsai.sampling.repeatLastN)
        assertEquals(1.5f, bonsai.sampling.presencePenalty!!, 0.0001f)
        assertFalse(bonsai.sampling.useRequestTemperature)
        assertEquals(546_689_504L, bonsai.expectedBytes)
    }

    @Test
    fun `Qwen keeps the legacy request sampling and does not force a thinking flag`() {
        val qwen = OnDeviceModels.QWEN_2_5_0_5B

        assertNull(qwen.enableThinking)
        assertTrue(qwen.sampling.useRequestTemperature)
        assertEquals(491_400_032L, qwen.expectedBytes)
    }
}

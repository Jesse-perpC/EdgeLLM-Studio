package com.perpcorp.edgellm.engine

import com.perpcorp.edgellm.data.model.DeviceHardwareInfo
import com.perpcorp.edgellm.data.model.ModelCategory
import com.perpcorp.edgellm.data.model.ModelFormat
import com.perpcorp.edgellm.data.model.ModelSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM tests for the device-aware model suggestion engine.
 * The engine is pure Kotlin (no Android imports) so it runs without Robolectric.
 */
class ModelSuggestionEngineTest {

    private fun device(totalRamGb: Double) = DeviceHardwareInfo(
        totalRamBytes = (totalRamGb * 1024 * 1024 * 1024).toLong(),
        availableRamBytes = (totalRamGb * 0.7 * 1024 * 1024 * 1024).toLong(),
        isLowMemory = false,
        cpuCores = 8,
        cpuArchitecture = "arm64-v8a",
        socModel = "Snapdragon 8s",
        batteryLevel = 80,
        isCharging = false,
        thermalStatus = "Normal (Cool)",
        hasVulkanCompute = true,
        hasNpuSupport = true,
        hasOpenCl = false,
        is64Bit = true
    )

    private fun model(id: String, requiredRamMb: Long, isDownloaded: Boolean = false) = ModelSpec(
        id = id,
        name = "Model $id",
        parameterCount = "2B",
        format = ModelFormat.GGUF,
        quantization = "Q4_K_M",
        fileSizeBytes = requiredRamMb * 900,
        requiredRamBytes = requiredRamMb * 1024L * 1024L,
        contextLength = 4096,
        description = "test",
        category = ModelCategory.CHAT_REASONING,
        downloadUrl = "https://example.test/$id",
        sha256Checksum = "",
        isDownloaded = isDownloaded
    )

    @Test
    fun deviceTiersClassifyByRam() {
        assertEquals(DeviceTier.RAM_4GB, ModelSuggestionEngine.deviceTier(device(4.0)))
        assertEquals(DeviceTier.RAM_6GB, ModelSuggestionEngine.deviceTier(device(6.0)))
        assertEquals(DeviceTier.RAM_8GB, ModelSuggestionEngine.deviceTier(device(8.0)))
        assertEquals(DeviceTier.RAM_12GB_PLUS, ModelSuggestionEngine.deviceTier(device(12.0)))
        // 4.5 GB phone is still the 4 GB tier.
        assertEquals(DeviceTier.RAM_4GB, ModelSuggestionEngine.deviceTier(device(4.5)))
        assertEquals(DeviceTier.RAM_8GB, ModelSuggestionEngine.deviceTier(device(11.0)))
    }

    @Test
    fun fourGbPhoneTiers() {
        val hw = device(4.0) // 4096 MB total: recommended <= 2252 MB, care <= 3276 MB
        assertEquals(SuggestionTier.RECOMMENDED, ModelSuggestionEngine.evaluate(model("a", 950), hw).tier)
        assertEquals(SuggestionTier.RECOMMENDED, ModelSuggestionEngine.evaluate(model("b", 2150), hw).tier)
        assertEquals(SuggestionTier.FITS_WITH_CARE, ModelSuggestionEngine.evaluate(model("c", 2400), hw).tier)
        assertEquals(SuggestionTier.TOO_HEAVY, ModelSuggestionEngine.evaluate(model("d", 3400), hw).tier)
    }

    @Test
    fun eightGbPhoneTiers() {
        val hw = device(8.0) // 8192 MB total: recommended <= 4505 MB, care <= 6553 MB
        assertEquals(SuggestionTier.RECOMMENDED, ModelSuggestionEngine.evaluate(model("e", 3800), hw).tier)
        assertEquals(SuggestionTier.FITS_WITH_CARE, ModelSuggestionEngine.evaluate(model("f", 4700), hw).tier)
        assertEquals(SuggestionTier.TOO_HEAVY, ModelSuggestionEngine.evaluate(model("g", 7500), hw).tier)
    }

    @Test
    fun systemProvisionedModelNeedsNoDownload() {
        val aicore = model("aicore", 0)
        val suggestion = ModelSuggestionEngine.evaluate(aicore, device(4.0))
        assertEquals(SuggestionTier.NO_DOWNLOAD, suggestion.tier)
        assertTrue(suggestion.reason.contains("no download", ignoreCase = true))
    }

    @Test
    fun suggestionRanksBestFitFirstForFourGbPhone() {
        val hw = device(4.0)
        val catalog = listOf(
            model("tinyllama", 950, isDownloaded = true),
            model("minicpm5-2b", 2150),
            model("smollm3-3b", 2600),
            model("phi3-38b", 3400),
            model("qwen4-35b", 42_000)
        )
        val top = ModelSuggestionEngine.suggest(catalog, hw, limit = 4)
        assertEquals(listOf("minicpm5-2b", "tinyllama", "smollm3-3b", "phi3-38b"), top.map { it.model.id })
        assertEquals(SuggestionTier.RECOMMENDED, top[0].tier)
        assertEquals(SuggestionTier.FITS_WITH_CARE, top[2].tier)
        assertEquals(SuggestionTier.TOO_HEAVY, top[3].tier)
    }

    @Test
    fun downloadedModelBreaksSizeTie() {
        val hw = device(8.0)
        val a = model("heavy-ready", 4000, isDownloaded = true)
        val b = model("heavy-fresh", 4000)
        val top = ModelSuggestionEngine.suggest(listOf(b, a), hw, limit = 2).map { it.model.id }
        assertEquals(listOf("heavy-ready", "heavy-fresh"), top)
    }
}

package com.perpcorp.edgellm.engine

import com.perpcorp.edgellm.data.model.DeviceHardwareInfo
import com.perpcorp.edgellm.data.model.ModelSpec
import java.util.Locale

/**
 * Coarse device tier derived from the real device's total RAM.
 *
 * The app reads the actual device through [com.perpcorp.edgellm.engine.HardwareCapabilityDetector.detectHardware]
 * and feeds the result into [ModelSuggestionEngine], so a 4 GB phone sees
 * different suggestions than an 8 GB flagship.
 */
enum class DeviceTier(val label: String, val description: String) {
    RAM_4GB("4 GB class", "Entry phones — sub-2B quants are the sweet spot"),
    RAM_6GB("6 GB class", "Mid-range — up to ~3B quants comfortably"),
    RAM_8GB("8 GB class", "High-end — 4B+ quants with headroom"),
    RAM_12GB_PLUS("12 GB+ class", "Flagship — 8B+ and MoE models, long context")
}

/** How well a model fits on the device described by the suggestion. */
enum class SuggestionTier(val label: String, val color: Long) {
    RECOMMENDED("Recommended", 0xFF10B981),
    FITS_WITH_CARE("Fits with care", 0xFFF59E0B),
    TOO_HEAVY("Too heavy", 0xFFEF4444),
    /** OS-provisioned models (e.g. Android AICore): nothing to download at all. */
    NO_DOWNLOAD("System model", 0xFF06B6D4)
}

data class ModelSuggestion(
    val model: ModelSpec,
    val tier: SuggestionTier,
    val reason: String
)

/**
 * Device-aware model suggestion engine.
 *
 * Pure Kotlin (no Android imports) so it runs in unit tests. The caller hands it
 * the models list plus the [DeviceHardwareInfo] read from the real device; it
 * returns the best picks for that hardware:
 *
 * - `requiredRamBytes == 0` → system-provisioned, no download needed.
 * - required ≤ 55% of total RAM → [SuggestionTier.RECOMMENDED] (room for OS + KV cache).
 * - required ≤ 80% of total RAM → [SuggestionTier.FITS_WITH_CARE].
 * - otherwise → [SuggestionTier.TOO_HEAVY] (offload or a smaller quant).
 *
 * Within the recommended tier the *largest* model that fits comfortably comes
 * first, so a 4 GB phone is pointed at its best fit rather than a toy model.
 */
object ModelSuggestionEngine {

    private const val GB = 1024L * 1024L * 1024L

    private const val FITS_COMFORTABLY = 0.55
    private const val FITS_TIGHTLY = 0.80

    fun deviceTier(hardware: DeviceHardwareInfo): DeviceTier = when {
        hardware.totalRamBytes < 6L * GB -> DeviceTier.RAM_4GB
        hardware.totalRamBytes < 8L * GB -> DeviceTier.RAM_6GB
        hardware.totalRamBytes < 12L * GB -> DeviceTier.RAM_8GB
        else -> DeviceTier.RAM_12GB_PLUS
    }

    fun evaluate(model: ModelSpec, hardware: DeviceHardwareInfo): ModelSuggestion {
        val requiredGb = model.requiredRamBytes / 1024.0 / 1024.0 / 1024.0
        val totalGb = hardware.totalRamBytes / 1024.0 / 1024.0 / 1024.0
        val requiredText = "%.1f GB".format(Locale.US, requiredGb)

        return when {
            model.requiredRamBytes <= 0L ->
                ModelSuggestion(
                    model = model,
                    tier = SuggestionTier.NO_DOWNLOAD,
                    reason = "Provisioned by the OS — no download needed on supported devices"
                )
            model.requiredRamBytes <= hardware.totalRamBytes * FITS_COMFORTABLY ->
                ModelSuggestion(
                    model = model,
                    tier = SuggestionTier.RECOMMENDED,
                    reason = "Needs ~$requiredText RAM; fits with room for the OS and KV cache"
                )
            model.requiredRamBytes <= hardware.totalRamBytes * FITS_TIGHTLY ->
                ModelSuggestion(
                    model = model,
                    tier = SuggestionTier.FITS_WITH_CARE,
                    reason = "Needs ~$requiredText RAM; runs, but close other apps and keep context short"
                )
            else ->
                ModelSuggestion(
                    model = model,
                    tier = SuggestionTier.TOO_HEAVY,
                    reason = "Needs ~$requiredText against %.1f GB total — offload or a smaller quant is needed"
                        .format(Locale.US, totalGb)
                )
        }
    }

    /**
     * Ranked picks for the current device: recommended fits first (largest-capable
     * first, already-downloaded breaking ties), then fits-with-care, then
     * system models, and only at the end the too-heavy ones.
     */
    fun suggest(
        models: List<ModelSpec>,
        hardware: DeviceHardwareInfo,
        limit: Int = 4
    ): List<ModelSuggestion> {
        val order = listOf(
            SuggestionTier.RECOMMENDED,
            SuggestionTier.FITS_WITH_CARE,
            SuggestionTier.NO_DOWNLOAD,
            SuggestionTier.TOO_HEAVY
        )
        return models
            .map { evaluate(it, hardware) }
            .sortedWith(
                compareBy(
                    { order.indexOf(it.tier) },
                    // Largest-capable first within the fit tiers; closest-to-fitting
                    // first among the too-heavy ones. Downloaded models break size
                    // ties, so a ready model is shown alongside the best fit.
                    { if (it.tier == SuggestionTier.TOO_HEAVY) it.model.requiredRamBytes else -it.model.requiredRamBytes },
                    { if (it.model.isDownloaded) 0 else 1 }
                )
            )
            .take(limit)
    }
}

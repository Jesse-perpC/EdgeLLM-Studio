package com.perpcorp.edgellm.engine

import com.perpcorp.edgellm.data.model.ModelSpec

data class SpeculativeMetrics(
    val draftModelName: String,
    val targetModelName: String,
    val lookaheadK: Int,
    val acceptedTokens: Int,
    val totalDraftTokens: Int,
    val acceptanceRate: Float,
    val effectiveSpeedupMultiplier: Float,
    val memoryOverheadBytes: Long,
    val verifiedBatches: Int
)

/**
 * Speculative decoding API surface.
 *
 * Honest status: this build does not link a draft model into the GGUF
 * backend, so there are no speculative acceptances to measure. Every call
 * returns zeroed metrics with a 1.0 speedup multiplier; nothing is
 * simulated. The previous version rolled dice (kotlin.random.Random) to
 * invent acceptance rates and 2.2x-3.85x speedups and reported them as
 * measured telemetry — that fabrication is removed.
 *
 * Re-implementing this for real means running a small draft model and
 * verifying its candidate tokens against the target model's logits inside
 * the llama.cpp backend, then replacing the zeros here with actual
 * counters. Until that is wired in, callers that read these metrics get
 * the truth: no speculative decoding is happening.
 */
object SpeculativeDecodingEngine {

    fun evaluateSpeculativeBatch(
        draftModel: ModelSpec?,
        targetModel: ModelSpec,
        lookaheadK: Int = 4,
        temperature: Float = 0.7f,
        isTurboBoost: Boolean = true
    ): SpeculativeBatchResult {
        val metrics = SpeculativeMetrics(
            draftModelName = "none (no draft model is linked into this build)",
            targetModelName = targetModel.name,
            lookaheadK = 0,
            acceptedTokens = 0,
            totalDraftTokens = 0,
            acceptanceRate = 0f,
            effectiveSpeedupMultiplier = 1.0f,
            memoryOverheadBytes = 0L,
            verifiedBatches = 0
        )
        return SpeculativeBatchResult(
            acceptedTokensThisPass = 0,
            metrics = metrics
        )
    }
}

data class SpeculativeBatchResult(
    val acceptedTokensThisPass: Int,
    val metrics: SpeculativeMetrics
)

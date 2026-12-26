package com.perpcorp.edgellm.data.model

import java.util.Locale

enum class ModelFormat(val displayName: String, val badgeColor: Long) {
    GGUF("GGUF", 0xFF06B6D4),
    TFLITE("TensorFlow Lite", 0xFFF59E0B),
    ONNX("ONNX Runtime", 0xFF8B5CF6),
    MEDIAPIPE_TASK("MediaPipe GenAI", 0xFF4285F4),
    MNN_LLM("Alibaba MNN", 0xFFFF6A00),
    ANDROID_AICORE("Android AICore / Gemini Nano", 0xFF34A853)
}

enum class CompatibilityRating(val label: String, val description: String, val color: Long) {
    OPTIMAL("Optimal Run", "Runs lightning-fast entirely in RAM with full hardware acceleration", 0xFF10B981),
    BALANCED("Balanced", "Fits comfortably in available memory with standard quantization", 0xFF06B6D4),
    OFFLOAD_RECOMMENDED("NPU / GPU Needed", "Heavy compute; recommend Vulkan or NPU backend", 0xFFF59E0B),
    LOW_RAM_WARNING("Memory Constrained", "High RAM usage; close other apps to prevent out-of-memory", 0xFFEF4444)
}

enum class ModelCategory(val title: String) {
    CHAT_REASONING("Chat & Reasoning"),
    CODE_ANALYSIS("Code & Security"),
    EMBEDDINGS_CLASSIFICATION("Classification & Fast Tasks"),
    VISION_MULTIMODAL("Multimodal / Vision")
}

data class ModelSpec(
    val id: String,
    val name: String,
    val parameterCount: String,
    val format: ModelFormat,
    val quantization: String,
    val fileSizeBytes: Long,
    val requiredRamBytes: Long,
    val contextLength: Int,
    val description: String,
    val category: ModelCategory,
    val downloadUrl: String,
    val sha256Checksum: String,
    val isDownloaded: Boolean = false,
    val downloadProgressPercent: Int = 0,
    val isDownloading: Boolean = false,
    val isPaused: Boolean = false,
    val downloadSpeedFormatted: String = "",
    val downloadedBytes: Long = 0L,
    val downloadStatusText: String = "",
    val isActive: Boolean = false,
    val isImported: Boolean = false,
    val localFilePath: String = "",
    val sourceFolder: String = "",
    val supportsVision: Boolean = false,
    val supportsCoT: Boolean = true,
    val supportsGrammar: Boolean = true,
    val supportsToolCalling: Boolean = true,
    /**
     * True for abliterated / refusal-removed weights (Dolphin, huihui, heretic lines).
     * The engine adapts its prompt architecture for these (neutral system prompt, no
     * strict-factual jail wrap); standard models keep the default path unchanged.
     */
    val isUncensored: Boolean = false,
    val recommendedMinP: Float = 0.05f,
    val benchmarkMmluScore: Float = 68.4f,
    val benchmarkGsm8kScore: Float = 74.2f,
    val benchmarkHumanEvalScore: Float = 62.8f,
    val accuracyFidelityPercent: Float = 99.2f,
    val maxTurboTokPerSec: Float = 95.0f
) {
    val downloadedBytesFormatted: String
        get() {
            val mb = downloadedBytes / (1024 * 1024)
            return if (mb >= 1024) {
                String.format(Locale.US, "%.2f GB", mb / 1024.0)
            } else {
                "$mb MB"
            }
        }
    val fileSizeFormatted: String
        get() {
            val mb = fileSizeBytes / (1024 * 1024)
            return if (mb >= 1024) {
                String.format(Locale.US, "%.2f GB", mb / 1024.0)
            } else {
                "$mb MB"
            }
        }

    val ramRequiredFormatted: String
        get() {
            val mb = requiredRamBytes / (1024 * 1024)
            return if (mb >= 1024) {
                String.format(Locale.US, "%.1f GB RAM", mb / 1024.0)
            } else {
                "$mb MB RAM"
            }
        }
}

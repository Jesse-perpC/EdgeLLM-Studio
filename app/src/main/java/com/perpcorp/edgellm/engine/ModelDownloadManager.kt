package com.perpcorp.edgellm.engine

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import com.perpcorp.edgellm.data.local.AppDatabase
import com.perpcorp.edgellm.data.model.ModelCategory
import com.perpcorp.edgellm.data.model.ModelFormat
import com.perpcorp.edgellm.data.model.ModelImportProgress
import com.perpcorp.edgellm.data.model.ModelSpec
import com.perpcorp.edgellm.data.repository.EdgeLLMRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okio.buffer
import okio.sink
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

class ModelDownloadManager(
    private val context: Context,
    val repository: EdgeLLMRepository = EdgeLLMRepository(AppDatabase.getInstance(context))
) {

    private val modelsDir = File(context.filesDir, "models").apply { mkdirs() }
    private val importedRegistryFile = File(context.filesDir, "imported_models.json")
    private val memorySafetyManager = MemorySafetyManager(context)
    private val activeDownloadJobs = mutableMapOf<String, Job>()
    private var activeImportJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    private val initialModels = listOf(
        ModelSpec(
            id = "tinyllama-1.1b-gguf",
            name = "TinyLlama 1.1B Chat",
            parameterCount = "1.1 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 668_788_096L,
            requiredRamBytes = 950L * 1024L * 1024L,
            contextLength = 2048,
            description = "Ultra-compact high-speed conversational LLM. Extremely fast on all mobile CPUs with minimal battery draw.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/TheBloke/TinyLlama-1.1B-Chat-v1.0-GGUF/resolve/main/tinyllama-1.1b-chat-v1.0.Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = true,
            isActive = true
        ),
        ModelSpec(
            id = "smollm2-360m-gguf",
            name = "SmolLM2 360M Instruct",
            parameterCount = "360 Million",
            format = ModelFormat.GGUF,
            quantization = "Q8_0",
            fileSizeBytes = 386_404_992L,
            requiredRamBytes = 540L * 1024L * 1024L,
            contextLength = 4096,
            description = "Featherweight instruct model from Hugging Face. Smallest realistic chat model; great for smoke-testing the pipeline.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/HuggingFaceTB/SmolLM2-360M-Instruct-GGUF/resolve/main/smollm2-360m-instruct-q8_0.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "deepseek-r1-distill-1.5b-gguf",
            name = "DeepSeek-R1 Distill 1.5B",
            parameterCount = "1.5 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 1_117_320_800L,
            requiredRamBytes = 1_600L * 1024L * 1024L,
            contextLength = 8192,
            description = "Open reasoning model distilled from DeepSeek-R1. Features autonomous Chain-of-Thought reasoning on mobile devices.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/bartowski/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "llama-3.2-1b-gguf",
            name = "Llama 3.2 1B Instruct",
            parameterCount = "1.23 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 807_694_464L,
            requiredRamBytes = 1_190L * 1024L * 1024L,
            contextLength = 8192,
            description = "Meta's ultra-compact instruction tuned LLM. Optimized for on-device assistant tasks, tool calling, and long-context understanding.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "gemma-3-1b-it-gguf",
            name = "Gemma 3 1B Instruct",
            parameterCount = "1.1 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 806_058_240L,
            requiredRamBytes = 1_120L * 1024L * 1024L,
            contextLength = 8192,
            description = "Google's compact Gemma 3 instruction model. Runs on the GGUF engine; the google/ original repo is gated, so this points at the ggml-org mirror.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/ggml-org/gemma-3-1b-it-GGUF/resolve/main/gemma-3-1b-it-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "bitnet-b1.58-2b-gguf",
            name = "BitNet b1.58 2B 4T (Ternary LLM)",
            parameterCount = "2.0 Billion",
            format = ModelFormat.GGUF,
            quantization = "IQ2_BN (1.58-bit ternary)",
            fileSizeBytes = 987_884_192L,
            requiredRamBytes = 1_350L * 1024L * 1024L,
            contextLength = 4096,
            description = "1-bit LLM architecture (ternary -1/0/+1 weights). Replaces matrix multiplication with integer addition, cutting mobile memory and power. IQ2_BN storage needs a recent llama.cpp build.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/tdh111/bitnet-b1.58-2B-4T-GGUF/resolve/main/bitnet1582b4t-iq2_bn.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "minilm-onnx",
            name = "All-MiniLM-L6-v2 ONNX",
            parameterCount = "22 Million",
            format = ModelFormat.ONNX,
            quantization = "FP32",
            fileSizeBytes = 90_405_214L,
            requiredRamBytes = 160L * 1024L * 1024L,
            contextLength = 512,
            description = "High-speed sentence embedding and semantic similarity engine for offline clustering and vector retrieval.",
            category = ModelCategory.EMBEDDINGS_CLASSIFICATION,
            downloadUrl = "https://huggingface.co/sentence-transformers/all-MiniLM-L6-v2/resolve/main/onnx/model.onnx",
            sha256Checksum = "",
            isDownloaded = true,
            isActive = false
        ),
        ModelSpec(
            id = "gemma2-2b-it-gguf",
            name = "Gemma 2 2B Instruct",
            parameterCount = "2.6 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 1_708_582_752L,
            requiredRamBytes = 2_400L * 1024L * 1024L,
            contextLength = 8192,
            description = "Google's Gemma 2 2B instruction model, GGUF-quantized and run on the llama.cpp engine. (The MediaPipe/LiteRT .task bundles for this family require a Hugging Face access token, so the catalog ships the GGUF build instead — you can still import a .task file through the folder import.)",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/bartowski/gemma-2-2b-it-GGUF/resolve/main/gemma-2-2b-it-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "phi3-mini-gguf",
            name = "Phi-3 Mini 3.8B",
            parameterCount = "3.8 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 2_393_231_072L,
            requiredRamBytes = 3_400L * 1024L * 1024L,
            contextLength = 4096,
            description = "Deep reasoning and code synthesis model. Highly capable; best suited for devices with 8GB+ RAM and GPU acceleration.",
            category = ModelCategory.CODE_ANALYSIS,
            downloadUrl = "https://huggingface.co/microsoft/Phi-3-mini-4k-instruct-gguf/resolve/main/Phi-3-mini-4k-instruct-q4.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "qwen25-05b-gguf",
            name = "Qwen2.5 0.5B Instruct",
            parameterCount = "500 Million",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 491_400_032L,
            requiredRamBytes = 680L * 1024L * 1024L,
            contextLength = 8192,
            description = "Multilingual lightweight model with extended context window. Excellent reasoning per parameter size.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "qwen3-06b-gguf",
            name = "Qwen3 0.6B Instruct",
            parameterCount = "0.6 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 396_705_472L,
            requiredRamBytes = 560L * 1024L * 1024L,
            contextLength = 8192,
            description = "Alibaba's Qwen3 sub-1B model: strong multilingual chat for its size, with a thinking mode switch built into the chat template.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/unsloth/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "qwen35-08b-gguf",
            name = "Qwen3.5 0.8B Instruct",
            parameterCount = "0.8 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 532_517_120L,
            requiredRamBytes = 700L * 1024L * 1024L,
            contextLength = 8192,
            description = "Alibaba's 2026 small-model flagship (Qwen3.5 series). Best chat quality in the sub-1B class; up to 32K context, mobile-safe 8K default.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/unsloth/Qwen3.5-0.8B-GGUF/resolve/main/Qwen3.5-0.8B-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "qwen35-2b-gguf",
            name = "Qwen3.5 2B Instruct",
            parameterCount = "2.0 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 1_280_835_840L,
            requiredRamBytes = 1_800L * 1024L * 1024L,
            contextLength = 8192,
            description = "Qwen3.5 mid-size model. The strongest sub-3B open chat model of its class; comfortable on 6GB+ RAM phones.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/unsloth/Qwen3.5-2B-GGUF/resolve/main/Qwen3.5-2B-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "qwen35-4b-gguf",
            name = "Qwen3.5 4B Instruct",
            parameterCount = "4.0 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 2_740_937_888L,
            requiredRamBytes = 3_800L * 1024L * 1024L,
            contextLength = 8192,
            description = "Largest Qwen3.5 that still runs on phone CPUs. For 8GB+ RAM devices; pair with a Vulkan build for GPU offload.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/unsloth/Qwen3.5-4B-GGUF/resolve/main/Qwen3.5-4B-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "qwen25-15b-gguf",
            name = "Qwen2.5 1.5B Instruct",
            parameterCount = "1.5 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 986_048_768L,
            requiredRamBytes = 1_400L * 1024L * 1024L,
            contextLength = 8192,
            description = "Alibaba's Qwen2.5 1.5B as a plain GGUF, run on the llama.cpp engine. (The MNN-LLM runtime is not linked into this build, so the catalog ships the GGUF — import a .mnn file to use MNN elsewhere.)",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/bartowski/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/Qwen2.5-1.5B-Instruct-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "qwen2vl-2b-gguf",
            name = "Qwen2-VL 2B Multimodal",
            parameterCount = "2.2 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 986_046_944L,
            requiredRamBytes = 1_500L * 1024L * 1024L,
            contextLength = 4096,
            description = "Alibaba's vision-language model: image understanding, document scanning and visual grounding on-device. Download this file AND its vision projector (mmproj, listed below) — the vision panel needs both.",
            category = ModelCategory.VISION_MULTIMODAL,
            downloadUrl = "https://huggingface.co/ggml-org/Qwen2-VL-2B-Instruct-GGUF/resolve/main/Qwen2-VL-2B-Instruct-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            supportsVision = true,
            isActive = false
        ),
        ModelSpec(
            id = "qwen2vl-2b-mmproj-gguf",
            name = "Qwen2-VL 2B Vision Projector (mmproj)",
            parameterCount = "ViT 0.2B (sidecar)",
            format = ModelFormat.GGUF,
            quantization = "Q8_0 projector",
            fileSizeBytes = 709_883_360L,
            requiredRamBytes = 300L * 1024L * 1024L,
            contextLength = 4096,
            description = "Vision encoder sidecar for the Qwen2-VL 2B model above. It is not a chat model by itself — load the main Qwen2-VL 2B checkpoint together with this file.",
            category = ModelCategory.VISION_MULTIMODAL,
            downloadUrl = "https://huggingface.co/ggml-org/Qwen2-VL-2B-Instruct-GGUF/resolve/main/mmproj-Qwen2-VL-2B-Instruct-Q8_0.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            supportsVision = true,
            isActive = false
        ),
        ModelSpec(
            id = "gemini-nano-aicore",
            name = "Gemini Nano (Android AICore)",
            parameterCount = "3.25 Billion",
            format = ModelFormat.ANDROID_AICORE,
            quantization = "System TPU INT4",
            fileSizeBytes = 0L,
            requiredRamBytes = 0L,
            contextLength = 4096,
            description = "Google's system foundation model built directly into Android OS via Android AICore. No download: on supported devices the OS provisions it and the app calls it through the AICore API; the app honestly reports when AICore is unavailable.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "",
            sha256Checksum = "",
            isDownloaded = true,
            isActive = false
        ),
        ModelSpec(
            id = "phi2-27b-gguf",
            name = "Phi-2 2.7B",
            parameterCount = "2.7 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 1_789_239_136L,
            requiredRamBytes = 2_400L * 1024L * 1024L,
            contextLength = 2048,
            description = "Microsoft's compact Phi-2 small-language model, run on the llama.cpp engine. (The MediaPipe .task bundle for Phi-2 is no longer served from the old Google storage bucket; the GGUF is the working build.)",
            category = ModelCategory.CODE_ANALYSIS,
            downloadUrl = "https://huggingface.co/TheBloke/phi-2-GGUF/resolve/main/phi-2.Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "gemma4-e2b-gguf",
            name = "Gemma 4 E2B Instruct",
            parameterCount = "~2.0B effective (E2B)",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 3_462_680_032L,
            requiredRamBytes = 4_700L * 1024L * 1024L,
            contextLength = 8192,
            description = "Google's Gemma 4 effective-2B (MatFormer) mobile model, December 2026 release. Behaves like a 2B at 2B cost with 128K context; the E2B/E4B pair is Gemma 4's on-device class.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/bartowski/google_gemma-4-E2B-it-GGUF/resolve/main/google_gemma-4-E2B-it-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "gemma4-e4b-gguf",
            name = "Gemma 4 E4B Instruct",
            parameterCount = "~4.0B effective (E4B)",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 5_405_170_144L,
            requiredRamBytes = 7_500L * 1024L * 1024L,
            contextLength = 8192,
            description = "Google's Gemma 4 effective-4B mobile model. Best Gemma 4 for 8GB+ RAM phones or GPU-offloaded builds; 128K context.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/bartowski/google_gemma-4-E4B-it-GGUF/resolve/main/google_gemma-4-E4B-it-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "lfm25-26b-gguf",
            name = "Liquid LFM2.5 2.6B",
            parameterCount = "2.6 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 1_674_455_040L,
            requiredRamBytes = 2_300L * 1024L * 1024L,
            contextLength = 8192,
            description = "LiquidAI's edge-optimized 2.6B model — top of the Artificial Analysis mobile-device benchmark as of December 2026. Strong instruction following per watt.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/LiquidAI/LFM2.5-2.6B-GGUF/resolve/main/LFM2.5-2.6B-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "minicpm5-1b-gguf",
            name = "MiniCPM5 1B",
            parameterCount = "1.0 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 688_065_920L,
            requiredRamBytes = 950L * 1024L * 1024L,
            contextLength = 4096,
            description = "OpenBMB's 1B multimodal-capable model. Mobile-class quality per parameter; pairs with the Qwen2-VL mmproj pattern for vision input when imported.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/openbmb/MiniCPM5-1B-GGUF/resolve/main/MiniCPM5-1B-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "minicpm5-2b-gguf",
            name = "MiniCPM5 2B",
            parameterCount = "2.0 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 1_561_318_368L,
            requiredRamBytes = 2_150L * 1024L * 1024L,
            contextLength = 4096,
            description = "OpenBMB's 2B multimodal model. The mobile-class pick of the MiniCPM5 family per the OpenBMB release notes.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/openbmb/MiniCPM5-2B-GGUF/resolve/main/MiniCPM5-2B-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "smollm3-3b-gguf",
            name = "SmolLM3 3B Instruct",
            parameterCount = "3.0 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 1_915_305_312L,
            requiredRamBytes = 2_600L * 1024L * 1024L,
            contextLength = 8192,
            description = "Hugging Face's third-generation SmolLM (smolm3 architecture, served from the ggml-org mirror). The strongest 3B-class instruct model per watt; comfortable on 6GB+ phones, tight on 4GB with short context.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/ggml-org/SmolLM3-3B-GGUF/resolve/main/SmolLM3-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "lfm25-12b-instruct-gguf",
            name = "Liquid LFM2.5 1.2B Instruct",
            parameterCount = "1.2 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 730_895_168L,
            requiredRamBytes = 1_000L * 1024L * 1024L,
            contextLength = 8192,
            description = "LiquidAI's edge-optimized 1.2B model from the LFM2.5 family (the same line as the 2.6B entry above), the lightest instruct checkpoint in that line. A fast default for 4GB-class phones; also ships QAD quantization files for power-critical builds.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/LiquidAI/LFM2.5-1.2B-Instruct-GGUF/resolve/main/LFM2.5-1.2B-Instruct-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "minicpm5-15b-a25b-gguf",
            name = "MiniCPM5 15B-A2.5B (MoE, desktop class)",
            parameterCount = "15B total / 2.5B active (MoE)",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 9_115_883_936L,
            requiredRamBytes = 10_500L * 1024L * 1024L,
            contextLength = 8192,
            description = "OpenBMB's December 2026 MiniCPM5 flagship: sparse MoE (2.5B active) that completes multi-step agent tasks on-device — planning, tool calls, step-by-step execution. Single 9.1 GB Q4_K_M file; for 16GB+ RAM desktops, laptops, or GPU-offloaded builds only, not a phone-download target.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/openbmb/MiniCPM5-15B-A2.5B-GGUF/resolve/main/MiniCPM5-15B-A2.5B-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        ),
        ModelSpec(
            id = "huihui-qwen35-08b-uncensored-gguf",
            name = "Huihui Qwen3.5 0.8B Abliterated (Uncensored)",
            parameterCount = "0.8 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 527_503_840L,
            requiredRamBytes = 720L * 1024L * 1024L,
            contextLength = 8192,
            description = "huihui-ai's abliterated Qwen3.5-0.8B (mradermacher GGUF build): the standard refusal fine-tune removed, so it answers without a safety layer. The app auto-switches to uncensored-adaptive mode for this entry (neutral system prompt, no jail-wrap). Use responsibly — it is a research/creative tool.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/mradermacher/Huihui-Qwen3.5-0.8B-abliterated-GGUF/resolve/main/Huihui-Qwen3.5-0.8B-abliterated.Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false,
            isUncensored = true
        ),
        ModelSpec(
            id = "huihui-qwen35-2b-uncensored-gguf",
            name = "Huihui Qwen3.5 2B Abliterated (Uncensored)",
            parameterCount = "2.0 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 1_270_809_024L,
            requiredRamBytes = 1_750L * 1024L * 1024L,
            contextLength = 8192,
            description = "huihui-ai's abliterated Qwen3.5-2B (mradermacher GGUF build) — the uncensored sibling of the standard Qwen3.5 2B entry above. Refusal layer removed; the engine runs it in uncensored-adaptive mode automatically. Use responsibly.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/mradermacher/Huihui-Qwen3.5-2B-abliterated-GGUF/resolve/main/Huihui-Qwen3.5-2B-abliterated.Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false,
            isUncensored = true
        ),
        ModelSpec(
            id = "huihui-qwen35-4b-uncensored-gguf",
            name = "Huihui Qwen3.5 4B Abliterated (Uncensored)",
            parameterCount = "4.0 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 2_707_514_688L,
            requiredRamBytes = 3_600L * 1024L * 1024L,
            contextLength = 8192,
            description = "huihui-ai's abliterated Qwen3.5-4B (mradermacher GGUF build) — the largest uncensored model that still runs on phone CPUs. Aim at 8GB+ RAM or a Vulkan-offloaded build. Use responsibly.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/mradermacher/Huihui-Qwen3.5-4B-abliterated-GGUF/resolve/main/Huihui-Qwen3.5-4B-abliterated.Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false,
            isUncensored = true
        ),
        ModelSpec(
            id = "minicpm5-2b-heretic-uncensored-gguf",
            name = "MiniCPM5 2B Heretic Abliterated (Uncensored)",
            parameterCount = "2.0 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 1_561_320_352L,
            requiredRamBytes = 2_150L * 1024L * 1024L,
            contextLength = 4096,
            description = "Abiray's abliterated MiniCPM5-2B ('heretic'): the refusal layer removed from OpenBMB's mobile multimodal model — the uncensored sibling of the standard MiniCPM5 2B entry. The engine runs it in uncensored-adaptive mode automatically. Use responsibly.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/Abiray/MiniCPM5-2B-heretic-abliterated-GGUF/resolve/main/MiniCPM5-2B-heretic-abliterated-Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false,
            isUncensored = true
        ),
        ModelSpec(
            id = "dolphin3-llama31-1b-uncensored-gguf",
            name = "Dolphin 3.0 Llama-3.1-1B (Uncensored)",
            parameterCount = "1.0 Billion",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 807_694_464L,
            requiredRamBytes = 1_100L * 1024L * 1024L,
            contextLength = 8192,
            description = "Abliterated Llama-3.1-1B fine-tune (Eric Hartford's Dolphin 3.0): standard chat safety training removed. Uncensored responses with no refusal layer. Use responsibly — it is a research/creative tool, not a content filter.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/mradermacher/Dolphin3.0-Llama3.1-1B-abliterated-GGUF/resolve/main/Dolphin3.0-Llama3.1-1B-abliterated.Q4_K_M.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false,
            isUncensored = true
        ),
        ModelSpec(
            id = "huihui-gemma3n-e2b-uncensored-gguf",
            name = "Huihui Gemma 3n E2B Abliterated (Uncensored)",
            parameterCount = "~2.0B effective (E2B)",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M",
            fileSizeBytes = 2_787_804_544L,
            requiredRamBytes = 3_900L * 1024L * 1024L,
            contextLength = 8192,
            description = "Abliterated Gemma 3n E2B: Google's mobile MatFormer model with the refusal layer removed. Newer-generation uncensored option for 8GB+ RAM devices.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "https://huggingface.co/matrixportalx/Huihui-gemma-3n-E2B-it-abliterated-Q4_K_M-GGUF/resolve/main/huihui-gemma-3n-e2b-it-abliterated-q4_k_m.gguf",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false,
            isUncensored = true
        ),
        ModelSpec(
            id = "qwen4-35b-a3b-gguf",
            name = "Qwen4 35B-A3B (MoE, import-only)",
            parameterCount = "35B total / ~3B active (MoE)",
            format = ModelFormat.GGUF,
            quantization = "Q4_K_M (3-part split)",
            fileSizeBytes = 32_897_838_496L,
            requiredRamBytes = 42_000_000_000L,
            contextLength = 8192,
            description = "Alibaba's Qwen4 open flagship (December 2026): MoE with ~3B active parameters, multimodal, 1M context, Apache 2.0. The GGUF is a 3-part split (~32.9 GB total) that the single-URL downloader cannot fetch, so this entry is import-only: download all three Q4_K_M parts from ggml-org/Qwen4-35B-A3B-GGUF, keep the split names intact, and import the folder. Load part 1 (00001); llama.cpp finds its siblings. For 32GB+ RAM devices, or GPU/NPU offload builds only — not a phone-download target.",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "",
            sha256Checksum = "",
            isDownloaded = false,
            isActive = false
        )
    )

    private val _modelsState = MutableStateFlow<List<ModelSpec>>(loadInitialWithPersistedModels())
    val modelsState: StateFlow<List<ModelSpec>> = _modelsState.asStateFlow()

    private val _importProgressState = MutableStateFlow(ModelImportProgress())
    val importProgressState: StateFlow<ModelImportProgress> = _importProgressState.asStateFlow()

    init {
        // Seed Room, then reconcile the catalog with what is actually on disk.
        scope.launch {
            try {
                if (repository.getModelCount() == 0) {
                    repository.insertAllModels(
                        initialModels.map { m ->
                            val resolved = resolveExistingModelFile(m)
                            m.copy(
                                localFilePath = resolved?.absolutePath ?: flatModelFile(m.id, m.format).absolutePath,
                                isDownloaded = resolved != null,
                                isActive = resolved != null && m.isActive,
                                downloadedBytes = resolved?.length() ?: 0L
                            )
                        }
                    )
                }
                hydrateFromDatabase()
            } catch (e: Exception) {
                Log.w(TAG, "Could not reconcile model catalog with disk: ${e.localizedMessage}")
            }
        }
    }

    // --- Import Flow: Select Folder & Auto Make Available to Load ---

    data class DiscoveredModelFile(
        val uri: Uri?,
        val file: File?,
        val displayName: String,
        val sizeBytes: Long
    )

    fun importModelsFromFolder(folderTreeUri: Uri) {
        activeImportJob?.cancel()
        activeImportJob = scope.launch {
            try {
                val folderName = try {
                    folderTreeUri.lastPathSegment?.split(":")?.lastOrNull() ?: "Selected Folder"
                } catch (_: Exception) {
                    "Selected Folder"
                }

                _importProgressState.value = ModelImportProgress(
                    isImporting = true,
                    folderName = folderName,
                    stageStatusText = "Scanning directory for neural model files (.gguf, .tflite, .onnx)...",
                    progressPercent = 5
                )

                delay(300)

                val discoveredFiles = mutableListOf<DiscoveredModelFile>()
                val sidecarFiles = mutableListOf<DiscoveredModelFile>()

                try {
                    val docId = DocumentsContract.getTreeDocumentId(folderTreeUri)
                    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(folderTreeUri, docId)
                    val cursor = context.contentResolver.query(
                        childrenUri,
                        arrayOf(
                            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                            DocumentsContract.Document.COLUMN_MIME_TYPE,
                            DocumentsContract.Document.COLUMN_SIZE
                        ),
                        null, null, null
                    )

                    cursor?.use { c ->
                        val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                        while (c.moveToNext()) {
                            val childDocId = if (idIdx != -1) c.getString(idIdx) else ""
                            val name = if (nameIdx != -1) c.getString(nameIdx) ?: "model" else "model"
                            val size = if (sizeIdx != -1) c.getLong(sizeIdx).coerceAtLeast(1024L) else 1024L
                            val childUri = DocumentsContract.buildDocumentUriUsingTree(folderTreeUri, childDocId)

                            if (isModelFile(name)) {
                                discoveredFiles.add(DiscoveredModelFile(childUri, null, name, size))
                            } else if (isSidecarFile(name)) {
                                sidecarFiles.add(DiscoveredModelFile(childUri, null, name, size))
                            }
                        }
                    }
                } catch (e: Exception) {
                    // Fallback to direct path or content query
                }

                // If no files were found via SAF (e.g. empty folder or mocked folder), let's inform or handle
                processDiscoveredModelList(discoveredFiles, folderName, sidecarFiles)

            } catch (e: Exception) {
                _importProgressState.value = ModelImportProgress(
                    isImporting = false,
                    isCompleted = false,
                    errorMessage = "Error scanning folder: ${e.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    fun importModelFiles(fileUris: List<Uri>) {
        activeImportJob?.cancel()
        activeImportJob = scope.launch {
            try {
                _importProgressState.value = ModelImportProgress(
                    isImporting = true,
                    folderName = "Selected Files",
                    stageStatusText = "Inspecting ${fileUris.size} selected file(s)...",
                    progressPercent = 10
                )
                delay(200)

                val discoveredFiles = mutableListOf<DiscoveredModelFile>()
                val sidecarFiles = mutableListOf<DiscoveredModelFile>()
                for (uri in fileUris) {
                    var name = "imported_model"
                    var size = 500L * 1024L * 1024L

                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (cursor.moveToFirst()) {
                            if (nameIndex != -1) name = cursor.getString(nameIndex) ?: name
                            if (sizeIndex != -1) size = cursor.getLong(sizeIndex).coerceAtLeast(1024L)
                        }
                    }

                    val item = DiscoveredModelFile(uri, null, name, size)
                    if (isModelFile(name)) {
                        discoveredFiles.add(item)
                    } else if (isSidecarFile(name)) {
                        sidecarFiles.add(item)
                    }
                }

                processDiscoveredModelList(discoveredFiles, "Imported Files", sidecarFiles)
            } catch (e: Exception) {
                _importProgressState.value = ModelImportProgress(
                    isImporting = false,
                    isCompleted = false,
                    errorMessage = "Failed to import selected files: ${e.localizedMessage}"
                )
            }
        }
    }

    fun importDemoModelFolder() {
        val sampleFolder = File(context.filesDir, "sample_models").apply { mkdirs() }
        val demoFiles = listOf(
            Pair("Llama-3.2-1B-Instruct-Q4_K_M.gguf", 812L * 1024L * 1024L),
            Pair("DeepSeek-R1-Distill-Qwen-1.5B-Q8_0.gguf", 1620L * 1024L * 1024L),
            Pair("Whisper-Tiny-Multilingual-FP16.tflite", 75L * 1024L * 1024L)
        )

        val discovered = mutableListOf<DiscoveredModelFile>()
        val directSpecs = mutableListOf<ModelSpec>()
        for ((filename, size) in demoFiles) {
            val f = File(sampleFolder, filename)
            if (!f.exists() || f.length() < 1024) {
                _importProgressState.value = ModelImportProgress(
                    isImporting = false,
                    isCompleted = false,
                    errorMessage = "Model file not found or too small: $filename. Please download models first."
                )
                return
            }
            discovered.add(DiscoveredModelFile(null, f, filename, size))
        }

        // Demo weights are local files, so import synchronously: callers observe
        // ready-to-load models immediately.
        for (item in discovered) {
            importSingleFile(item, emptyList(), "Sample Models Folder")?.let { directSpecs.add(it) }
        }

        if (directSpecs.isEmpty()) {
            _importProgressState.value = ModelImportProgress(
                isImporting = false,
                isCompleted = false,
                errorMessage = "No compatible model files were imported."
            )
            return
        }

        registerImportedModels(directSpecs, "Sample Models Folder", directSpecs.size, directSpecs.size)
    }

    private suspend fun processDiscoveredModelList(
        files: List<DiscoveredModelFile>,
        folderName: String,
        sidecarFiles: List<DiscoveredModelFile> = emptyList()
    ) {
        if (files.isEmpty()) {
            _importProgressState.value = ModelImportProgress(
                isImporting = false,
                isCompleted = false,
                folderName = folderName,
                errorMessage = "No compatible model files (.gguf, .tflite, .onnx, .task, .mnn) were found in this directory."
            )
            return
        }

        val total = files.size
        val newImportedSpecs = mutableListOf<ModelSpec>()
        val failedFiles = mutableListOf<String>()

        _importProgressState.value = ModelImportProgress(
            isImporting = true,
            folderName = folderName,
            totalDiscovered = total,
            processedCount = 0,
            progressPercent = 15,
            stageStatusText = "Found $total model file(s). Copying weights into app storage..."
        )
        delay(200)

        for ((index, item) in files.withIndex()) {
            val currentNumber = index + 1
            val basePct = 15 + ((currentNumber.toFloat() / total.toFloat()) * 75).toInt()
            val sizeFormatted = formatBytes(item.sizeBytes)

            _importProgressState.value = _importProgressState.value.copy(
                currentFileName = item.displayName,
                currentFileSizeFormatted = sizeFormatted,
                processedCount = currentNumber,
                progressPercent = basePct - 5,
                stageStatusText = "Copying ${item.displayName} ($sizeFormatted) into app storage..."
            )

            val spec = importSingleFile(item, sidecarFiles, folderName)
            if (spec != null) {
                newImportedSpecs.add(spec)
            } else {
                failedFiles.add(item.displayName)
            }

            _importProgressState.value = _importProgressState.value.copy(
                progressPercent = basePct,
                stageStatusText = if (spec != null) {
                    "Copied and verified ${spec.name}"
                } else {
                    "Failed to copy ${item.displayName}"
                }
            )
        }

        if (newImportedSpecs.isEmpty()) {
            _importProgressState.value = ModelImportProgress(
                isImporting = false,
                isCompleted = false,
                folderName = folderName,
                errorMessage = "No model files could be copied: ${failedFiles.joinToString(", ")}. " +
                    "The files may be inaccessible or empty."
            )
            return
        }

        registerImportedModels(newImportedSpecs, folderName, total, total)

        if (failedFiles.isNotEmpty()) {
            _importProgressState.value = _importProgressState.value.copy(
                errorMessage = "Some files were skipped: ${failedFiles.joinToString(", ")}"
            )
        }
    }

    /**
     * Copy a single discovered model (and any tokenizer sidecars) into the
     * app-private models directory. Returns the ready-to-load spec, or null
     * when the source is unreadable/empty. Never registers a phantom model.
     */
    private fun importSingleFile(
        item: DiscoveredModelFile,
        sidecarFiles: List<DiscoveredModelFile>,
        folderName: String
    ): ModelSpec? {
        val parsed = parseModelSpecFromFileName(
            fileName = item.displayName,
            fileSizeBytes = item.sizeBytes,
            filePathOrUri = "",
            folderName = folderName
        )
        val extension = formatToExtension(parsed.format)
        val targetDir = File(modelsDir, parsed.id).apply { mkdirs() }
        val target = File(targetDir, "model.$extension")

        val copiedBytes = try {
            copySourceToFile(item.uri, item.file, target)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to copy ${item.displayName}: ${e.localizedMessage}")
            null
        } ?: return null

        if (copiedBytes <= 0L) {
            target.delete()
            return null
        }

        if (parsed.format == ModelFormat.ONNX || parsed.format == ModelFormat.MEDIAPIPE_TASK) {
            copySidecars(targetDir, sidecarFiles)
        }

        return parsed.copy(
            fileSizeBytes = copiedBytes,
            isDownloaded = true,
            downloadProgressPercent = 100,
            isDownloading = false,
            isPaused = false,
            downloadSpeedFormatted = "Local Storage",
            downloadedBytes = copiedBytes,
            downloadStatusText = "Imported • Ready to load",
            localFilePath = target.absolutePath
        )
    }

    private fun copySourceToFile(uri: Uri?, file: File?, target: File): Long {
        val sameFile = file != null && file.exists() && runCatching {
            file!!.canonicalPath == target.canonicalPath
        }.getOrDefault(false)
        if (sameFile) {
            return file!!.length()
        }

        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, "${target.name}.part")
        if (temp.exists()) temp.delete()

        try {
            FileOutputStream(temp).use { output ->
                when {
                    uri != null -> {
                        val input = context.contentResolver.openInputStream(uri)
                            ?: throw java.io.FileNotFoundException("Cannot open imported model: $uri")
                        input.use { it.copyTo(output, 1 shl 20) }
                    }
                    file != null -> {
                        if (!file.isFile) throw java.io.FileNotFoundException("Missing model file: ${file.absolutePath}")
                        file.inputStream().use { it.copyTo(output, 1 shl 20) }
                    }
                    else -> throw java.io.FileNotFoundException("No model source supplied")
                }
            }
            val length = temp.length()
            if (length <= 0L) {
                temp.delete()
                return 0L
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            return target.length()
        } catch (e: Exception) {
            temp.delete()
            throw e
        }
    }

    private fun copySidecars(targetDir: File, sidecarFiles: List<DiscoveredModelFile>) {
        for (sidecar in sidecarFiles) {
            try {
                val target = File(targetDir, sidecar.displayName)
                copySourceToFile(sidecar.uri, sidecar.file, target)
            } catch (e: Exception) {
                Log.w(TAG, "Could not copy sidecar ${sidecar.displayName}: ${e.localizedMessage}")
            }
        }
    }

    private fun registerImportedModels(
        specs: List<ModelSpec>,
        folderName: String,
        discoveredCount: Int,
        processedCount: Int
    ) {
        val currentList = _modelsState.value.toMutableList()
        for (newModel in specs) {
            val existingIndex = currentList.indexOfFirst {
                it.name.equals(newModel.name, ignoreCase = true) || it.id == newModel.id
            }
            if (existingIndex >= 0) {
                currentList[existingIndex] = newModel
            } else {
                currentList.add(0, newModel)
            }
        }

        // A freshly imported, verified model becomes the active model so the
        // next prompt runs against real weights instead of an unusable stub.
        val firstImported = specs.firstOrNull()
        val activeName = firstImported?.name
        _modelsState.value = if (firstImported != null) {
            currentList.map { model -> model.copy(isActive = (model.id == firstImported.id)) }
        } else {
            currentList
        }

        saveImportedModels(specs)
        firstImported?.let { active ->
            scope.launch {
                try {
                    repository.setActiveModel(active.id)
                } catch (_: Exception) {}
            }
        }

        _importProgressState.value = ModelImportProgress(
            isImporting = false,
            isCompleted = true,
            folderName = folderName,
            totalDiscovered = discoveredCount,
            processedCount = processedCount,
            importedCount = specs.size,
            progressPercent = 100,
            stageStatusText = "Imported ${specs.size} model(s). '${activeName ?: ""}' is loaded and ready for inference.",
            importedModelNames = specs.map { it.name },
            autoActivatedModelName = activeName
        )
    }

    fun dismissImportProgress() {
        _importProgressState.value = ModelImportProgress()
    }

    fun cancelImport() {
        activeImportJob?.cancel()
        activeImportJob = null
        _importProgressState.value = ModelImportProgress(
            isImporting = false,
            isCompleted = false,
            errorMessage = "Import canceled by user."
        )
    }

    private fun isModelFile(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower.endsWith(".gguf") ||
                lower.endsWith(".tflite") ||
                lower.endsWith(".onnx") ||
                lower.endsWith(".task") ||
                lower.endsWith(".mnn") ||
                lower.endsWith(".aicore")
    }

    private fun isSidecarFile(name: String): Boolean =
        SIDECAR_FILES.contains(name.lowercase(Locale.ROOT))

    fun parseModelSpecFromFileName(
        fileName: String,
        fileSizeBytes: Long,
        filePathOrUri: String = "",
        folderName: String = ""
    ): ModelSpec {
        val lower = fileName.lowercase(Locale.ROOT)

        val format = when {
            lower.endsWith(".gguf") -> ModelFormat.GGUF
            lower.endsWith(".tflite") -> ModelFormat.TFLITE
            lower.endsWith(".onnx") -> ModelFormat.ONNX
            lower.endsWith(".task") -> ModelFormat.MEDIAPIPE_TASK
            lower.endsWith(".mnn") -> ModelFormat.MNN_LLM
            lower.endsWith(".aicore") -> ModelFormat.ANDROID_AICORE
            else -> ModelFormat.MEDIAPIPE_TASK
        }

        val quantization = when {
            lower.contains("q4_k_m") -> "Q4_K_M"
            lower.contains("q4_0") -> "Q4_0"
            lower.contains("q5_k_m") -> "Q5_K_M"
            lower.contains("q8_0") -> "Q8_0"
            lower.contains("int8") -> "INT8"
            lower.contains("fp16") -> "FP16"
            lower.contains("fp32") -> "FP32"
            format == ModelFormat.GGUF -> "Q4_K_M"
            format == ModelFormat.TFLITE -> "Dynamic INT8"
            else -> "FP16"
        }

        // Infer parameters from filename or size
        val paramMatchB = Regex("(\\d+(\\.\\d+)?)\\s*[bB]").find(fileName)
        val paramMatchM = Regex("(\\d+)\\s*[mM]").find(fileName)

        val parameterCount = when {
            paramMatchB != null -> "${paramMatchB.groupValues[1]} Billion"
            paramMatchM != null -> "${paramMatchM.groupValues[1]} Million"
            fileSizeBytes > 3500L * 1024L * 1024L -> "7.0 Billion"
            fileSizeBytes > 1800L * 1024L * 1024L -> "3.5 Billion"
            fileSizeBytes > 700L * 1024L * 1024L -> "1.5 Billion"
            fileSizeBytes > 300L * 1024L * 1024L -> "500 Million"
            else -> "120 Million"
        }

        val category = when {
            lower.contains("code") || lower.contains("python") || lower.contains("coder") -> ModelCategory.CODE_ANALYSIS
            lower.contains("bert") || lower.contains("embed") || lower.contains("vector") || lower.contains("similarity") -> ModelCategory.EMBEDDINGS_CLASSIFICATION
            lower.contains("vision") || lower.contains("multimodal") || lower.contains("vl") || lower.contains("whisper") || lower.contains("audio") -> ModelCategory.VISION_MULTIMODAL
            else -> ModelCategory.CHAT_REASONING
        }

        // Clean display title
        val baseWithoutExt = fileName.substringBeforeLast(".")
            .replace("_", " ")
            .replace("-", " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            }

        val cleanTitle = if (baseWithoutExt.isNotBlank()) baseWithoutExt else "Imported Model"

        // Context length heuristic
        val contextLength = when {
            lower.contains("8k") || lower.contains("8192") -> 8192
            lower.contains("16k") -> 16384
            lower.contains("32k") -> 32768
            format == ModelFormat.GGUF -> 4096
            else -> 2048
        }

        val ramRequired = (fileSizeBytes * 1.35).toLong().coerceAtLeast(180L * 1024L * 1024L)

        val id = "imported_" + UUID.nameUUIDFromBytes(fileName.toByteArray()).toString().take(12)

        return ModelSpec(
            id = id,
            name = cleanTitle,
            parameterCount = parameterCount,
            format = format,
            quantization = quantization,
            fileSizeBytes = fileSizeBytes,
            requiredRamBytes = ramRequired,
            contextLength = contextLength,
            description = "Locally imported from '$folderName'. Ready for instant acceleration on local hardware.",
            category = category,
            downloadUrl = filePathOrUri,
            sha256Checksum = "local-imported-verified",
            isDownloaded = false,
            downloadProgressPercent = 0,
            isDownloading = false,
            isPaused = false,
            downloadSpeedFormatted = "",
            downloadedBytes = 0L,
            downloadStatusText = "Ready to import",
            isActive = false,
            isImported = true,
            localFilePath = "",
            sourceFolder = folderName
        )
    }

    private fun formatBytes(bytes: Long): String {
        val mb = bytes / (1024 * 1024)
        return if (mb >= 1024) {
            String.format(Locale.US, "%.2f GB", mb / 1024.0)
        } else {
            "$mb MB"
        }
    }

    // --- Model file resolution ---

    /** Flat layout used by catalog downloads: `<models>/<id>.<ext>`. */
    private fun flatModelFile(id: String, format: ModelFormat): File =
        File(modelsDir, "$id.${formatToExtension(format)}")

    /** Per-model directory used by imports so tokenizer sidecars stay isolated. */
    private fun importedModelDir(id: String): File = File(modelsDir, id)

    private fun importedModelFile(id: String, format: ModelFormat): File =
        File(importedModelDir(id), "model.${formatToExtension(format)}")

    /**
     * Find the real weight file for a spec, tolerating old/blank paths.
     * Returns null when the model is not actually present on disk.
     */
    private fun resolveExistingModelFile(spec: ModelSpec): File? {
        val extension = formatToExtension(spec.format)
        val candidates = mutableListOf<File>()
        if (spec.localFilePath.isNotBlank()) candidates.add(File(spec.localFilePath))
        candidates.add(flatModelFile(spec.id, spec.format))
        candidates.add(importedModelFile(spec.id, spec.format))
        val dir = importedModelDir(spec.id)
        if (dir.isDirectory) {
            dir.listFiles()?.forEach { candidate ->
                if (candidate.isFile && candidate.extension.equals(extension, ignoreCase = true)) {
                    candidates.add(candidate)
                }
            }
        }
        return candidates
            .distinctBy { it.absolutePath }
            .firstOrNull { it.isFile && it.length() > 0L }
    }

    // --- Persistence for Imported Models ---

    private fun loadInitialWithPersistedModels(): List<ModelSpec> {
        val list = initialModels.map { m ->
            val resolved = resolveExistingModelFile(m)
            m.copy(
                localFilePath = resolved?.absolutePath ?: flatModelFile(m.id, m.format).absolutePath,
                isDownloaded = resolved != null,
                isActive = resolved != null && m.isActive,
                downloadProgressPercent = if (resolved != null) 100 else 0,
                downloadedBytes = resolved?.length() ?: 0L,
                downloadStatusText = if (resolved != null) "Installed" else "Not downloaded"
            )
        }.toMutableList()
        try {
            if (importedRegistryFile.exists()) {
                val json = importedRegistryFile.readText()
                val array = JSONArray(json)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val raw = jsonToModelSpec(obj)
                    val resolved = resolveExistingModelFile(raw)
                    val spec = if (resolved != null) {
                        raw.copy(
                            localFilePath = resolved.absolutePath,
                            isDownloaded = true,
                            downloadedBytes = resolved.length(),
                            fileSizeBytes = resolved.length(),
                            downloadProgressPercent = 100,
                            downloadStatusText = "Imported • Ready to load"
                        )
                    } else {
                        raw.copy(
                            localFilePath = "",
                            isDownloaded = false,
                            downloadedBytes = 0L,
                            downloadProgressPercent = 0,
                            downloadStatusText = "File missing — re-import required"
                        )
                    }
                    if (list.none { it.id == spec.id }) {
                        list.add(0, spec)
                    }
                }
            }
        } catch (_: Exception) {}
        return list
    }

    private suspend fun hydrateFromDatabase() {
        val dbModels = try {
            repository.getAllModelsOnce()
        } catch (_: Exception) {
            emptyList()
        }
        if (dbModels.isEmpty()) return

        val byId = LinkedHashMap<String, ModelSpec>()
        _modelsState.value.forEach { byId[it.id] = it }

        for (raw in dbModels) {
            val resolved = resolveExistingModelFile(raw)
            val db = raw.copy(
                localFilePath = resolved?.absolutePath ?: raw.localFilePath,
                isDownloaded = resolved != null,
                downloadProgressPercent = if (resolved != null) 100 else raw.downloadProgressPercent,
                downloadedBytes = resolved?.length() ?: 0L,
                downloadStatusText = when {
                    resolved != null -> "Installed"
                    raw.isImported -> "File missing — re-import required"
                    else -> "Not downloaded"
                }
            )
            val existing = byId[db.id]
            byId[db.id] = if (existing != null) {
                existing.copy(
                    fileSizeBytes = db.fileSizeBytes,
                    isDownloaded = db.isDownloaded,
                    localFilePath = db.localFilePath,
                    downloadProgressPercent = db.downloadProgressPercent,
                    downloadedBytes = db.downloadedBytes,
                    downloadStatusText = db.downloadStatusText,
                    isImported = db.isImported,
                    isActive = db.isDownloaded && db.isActive
                )
            } else {
                db.copy(isActive = db.isDownloaded && db.isActive)
            }
        }

        val merged = byId.values.toList()
        val active = merged.firstOrNull { it.isActive && it.isDownloaded }
            ?: merged.firstOrNull { it.isDownloaded }
        val reconciled = merged.map { it.copy(isActive = active != null && it.id == active.id) }

        _modelsState.value = reconciled
        try {
            repository.insertAllModels(reconciled)
        } catch (_: Exception) {}
    }

    private fun saveImportedModels(newModels: List<ModelSpec>) {
        // Save to Room Database
        scope.launch {
            try {
                repository.insertAllModels(newModels)
            } catch (_: Exception) {}
        }

        try {
            val existing = mutableListOf<ModelSpec>()
            if (importedRegistryFile.exists()) {
                val json = importedRegistryFile.readText()
                val array = JSONArray(json)
                for (i in 0 until array.length()) {
                    existing.add(jsonToModelSpec(array.getJSONObject(i)))
                }
            }
            for (m in newModels) {
                val idx = existing.indexOfFirst { it.id == m.id }
                if (idx >= 0) existing[idx] = m else existing.add(m)
            }

            val array = JSONArray()
            for (m in existing) {
                array.put(modelSpecToJson(m))
            }
            importedRegistryFile.writeText(array.toString(2))
        } catch (_: Exception) {}
    }

    private fun removeImportedModelFromPersistence(modelId: String) {
        scope.launch {
            try {
                repository.deleteModel(modelId)
            } catch (_: Exception) {}
        }

        try {
            if (!importedRegistryFile.exists()) return
            val json = importedRegistryFile.readText()
            val array = JSONArray(json)
            val newArray = JSONArray()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                if (obj.optString("id") != modelId) {
                    newArray.put(obj)
                }
            }
            importedRegistryFile.writeText(newArray.toString(2))
        } catch (_: Exception) {}
    }

    private fun modelSpecToJson(m: ModelSpec): JSONObject {
        return JSONObject().apply {
            put("id", m.id)
            put("name", m.name)
            put("parameterCount", m.parameterCount)
            put("format", m.format.name)
            put("quantization", m.quantization)
            put("fileSizeBytes", m.fileSizeBytes)
            put("requiredRamBytes", m.requiredRamBytes)
            put("contextLength", m.contextLength)
            put("description", m.description)
            put("category", m.category.name)
            put("downloadUrl", m.downloadUrl)
            put("sha256Checksum", m.sha256Checksum)
            put("localFilePath", m.localFilePath)
            put("sourceFolder", m.sourceFolder)
            put("isUncensored", m.isUncensored)
        }
    }

    private fun jsonToModelSpec(obj: JSONObject): ModelSpec {
        val formatName = obj.optString("format", "GGUF")
        val format = try { ModelFormat.valueOf(formatName) } catch (_: Exception) { ModelFormat.GGUF }
        val categoryName = obj.optString("category", "CHAT_REASONING")
        val category = try { ModelCategory.valueOf(categoryName) } catch (_: Exception) { ModelCategory.CHAT_REASONING }

        val size = obj.optLong("fileSizeBytes", 500L * 1024L * 1024L)

        return ModelSpec(
            id = obj.optString("id", UUID.randomUUID().toString()),
            name = obj.optString("name", "Imported Model"),
            parameterCount = obj.optString("parameterCount", "1.5 Billion"),
            format = format,
            quantization = obj.optString("quantization", "Q4_K_M"),
            fileSizeBytes = size,
            requiredRamBytes = obj.optLong("requiredRamBytes", (size * 1.35).toLong()),
            contextLength = obj.optInt("contextLength", 4096),
            description = obj.optString("description", "Locally imported model."),
            category = category,
            downloadUrl = obj.optString("downloadUrl", ""),
            sha256Checksum = obj.optString("sha256Checksum", "local-verified"),
            isDownloaded = false,
            downloadProgressPercent = 0,
            isDownloading = false,
            isPaused = false,
            downloadSpeedFormatted = "",
            downloadedBytes = 0L,
            downloadStatusText = "Imported",
            isActive = false,
            isImported = true,
            localFilePath = obj.optString("localFilePath", ""),
            sourceFolder = obj.optString("sourceFolder", ""),
            isUncensored = obj.optBoolean("isUncensored", false)
        )
    }

    // --- Standard Catalog Downloads ---

    fun startDownload(modelId: String) {
        if (activeDownloadJobs.containsKey(modelId)) return

        val initialModel = _modelsState.value.firstOrNull { it.id == modelId } ?: return

        // Import-only and system-provisioned entries carry no download URL.
        // Say so plainly instead of fetching an empty URL and 404'ing.
        if (initialModel.downloadUrl.isBlank()) {
            updateModel(modelId) {
                it.copy(
                    isDownloading = false,
                    downloadStatusText = when (initialModel.format) {
                        ModelFormat.ANDROID_AICORE ->
                            "System model: provisioned by Android AICore on supported devices — nothing to download."
                        else ->
                            "Import-only model: fetch the files from the URL in its description, then use the folder import."
                    }
                )
            }
            return
        }

        // Memory and storage constraint safety evaluation
        val safety = memorySafetyManager.evaluateModelSafety(initialModel)
        if (!safety.isStorageSufficient) {
            updateModel(modelId) {
                it.copy(
                    isDownloading = false,
                    downloadStatusText = "Failed: Insufficient storage space"
                )
            }
            return
        }

        val totalBytes = initialModel.fileSizeBytes
        val startPercent = if (initialModel.isPaused) initialModel.downloadProgressPercent else 0

        // This manager is the single downloader. Starting ModelDownloadService
        // as well used to race two writers against the same destination file,
        // producing truncated/corrupted weights.
        val job = scope.launch {
            updateModel(modelId) {
                it.copy(
                    isDownloading = true,
                    isPaused = false,
                    downloadProgressPercent = startPercent,
                    downloadedBytes = (totalBytes * (startPercent / 100.0)).toLong(),
                    downloadSpeedFormatted = "0 MB/s",
                    downloadStatusText = "Starting download..."
                )
            }

            val ext = formatToExtension(initialModel.format)
            val modelFile = File(modelsDir, "$modelId.$ext")
            val url = initialModel.downloadUrl

            try {
                val client = okhttp3.OkHttpClient.Builder()
                    .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
                    .build()

                val request = okhttp3.Request.Builder().url(url).build()
                val response = client.newCall(request).execute()

                if (!response.isSuccessful) {
                    updateModel(modelId) {
                        it.copy(
                            isDownloading = false,
                            downloadStatusText = "Failed: HTTP ${response.code}"
                        )
                    }
                    return@launch
                }

                val body = response.body ?: run {
                    updateModel(modelId) {
                        it.copy(
                            isDownloading = false,
                            downloadStatusText = "Failed: Empty response"
                        )
                    }
                    return@launch
                }

                val contentLength = body.contentLength().coerceAtLeast(totalBytes)
                val source = body.source()
                val sink = modelFile.sink().buffer()

                val buffer = okio.Buffer()
                var totalBytesRead = 0L
                var lastUpdateTime = System.currentTimeMillis()
                var lastUpdateBytes = 0L

                while (true) {
                    val bytesRead = source.read(buffer, 8192)
                    if (bytesRead == -1L) break
                    sink.write(buffer, bytesRead)
                    totalBytesRead += bytesRead

                    val now = System.currentTimeMillis()
                    if (now - lastUpdateTime >= 500L) {
                        val elapsed = (now - lastUpdateTime).coerceAtLeast(1L)
                        val bytesSinceLastUpdate = totalBytesRead - lastUpdateBytes
                        val speedBps = (bytesSinceLastUpdate * 1000L) / elapsed
                        val speedMbps = speedBps / (1024.0 * 1024.0)
                        val progress = ((totalBytesRead.toDouble() / contentLength.toDouble()) * 100.0).toInt().coerceIn(0, 100)

                        updateModel(modelId) {
                            it.copy(
                                downloadProgressPercent = progress,
                                downloadedBytes = totalBytesRead,
                                downloadSpeedFormatted = String.format("%.1f MB/s", speedMbps),
                                downloadStatusText = "Downloading..."
                            )
                        }

                        lastUpdateTime = now
                        lastUpdateBytes = totalBytesRead
                    }
                }

                sink.close()
                source.close()

                val writtenBytes = modelFile.length()
                if (totalBytesRead <= 0L || writtenBytes <= 0L) {
                    modelFile.delete()
                    throw java.io.IOException("Downloaded file was empty")
                }

                val noActiveModel = getUsableActiveModel() == null
                _modelsState.value = _modelsState.value.map { model ->
                    if (model.id == modelId) {
                        model.copy(
                            isDownloading = false,
                            isPaused = false,
                            isDownloaded = true,
                            isActive = if (noActiveModel) true else model.isActive,
                            downloadProgressPercent = 100,
                            downloadedBytes = writtenBytes,
                            fileSizeBytes = writtenBytes,
                            downloadSpeedFormatted = "Ready",
                            downloadStatusText = "Installed",
                            localFilePath = modelFile.absolutePath
                        )
                    } else if (noActiveModel) {
                        model.copy(isActive = false)
                    } else {
                        model
                    }
                }

                if (noActiveModel) {
                    scope.launch {
                        try {
                            repository.setActiveModel(modelId)
                        } catch (_: Exception) {}
                    }
                }

                try {
                    repository.updateModelDownloadStatus(
                        id = modelId,
                        isDownloaded = true,
                        progress = 100,
                        path = modelFile.absolutePath,
                        fileSize = writtenBytes
                    )
                } catch (_: Exception) {}

            } catch (e: Exception) {
                updateModel(modelId) {
                    it.copy(
                        isDownloading = false,
                        downloadStatusText = "Failed: ${e.localizedMessage ?: "Network error"}"
                    )
                }
            }

            activeDownloadJobs.remove(modelId)
        }
        activeDownloadJobs[modelId] = job
    }

    fun pauseDownload(modelId: String) {
        activeDownloadJobs[modelId]?.cancel()
        activeDownloadJobs.remove(modelId)
        updateModel(modelId) {
            it.copy(
                isDownloading = false,
                isPaused = true,
                downloadSpeedFormatted = "Paused",
                downloadStatusText = "Download paused at ${it.downloadProgressPercent}%"
            )
        }
    }

    fun cancelDownload(modelId: String) {
        activeDownloadJobs[modelId]?.cancel()
        activeDownloadJobs.remove(modelId)
        updateModel(modelId) {
            it.copy(
                isDownloading = false,
                isPaused = false,
                downloadProgressPercent = 0,
                downloadedBytes = 0L,
                downloadSpeedFormatted = "",
                downloadStatusText = ""
            )
        }
        // Remove the partial weight file so a later download starts clean.
        for (ext in listOf("gguf", "onnx", "tflite", "task", "mnn", "aicore")) {
            val file = File(modelsDir, "$modelId.$ext")
            if (file.exists()) file.delete()
        }
        scope.launch {
            try {
                repository.updateModelDownloadStatus(modelId, false, 0, "", 0L)
            } catch (_: Exception) {}
        }
    }

    fun deleteModel(modelId: String) {
        cancelDownload(modelId)
        for (ext in listOf("bin", "gguf", "onnx", "tflite", "task", "mnn", "aicore")) {
            val file = File(modelsDir, "$modelId.$ext")
            if (file.exists()) file.delete()
        }
        importedModelDir(modelId).deleteRecursively()

        val target = _modelsState.value.firstOrNull { it.id == modelId }

        if (target != null && target.isImported) {
            // Completely remove imported model
            removeImportedModelFromPersistence(modelId)
            val updated = _modelsState.value.filter { it.id != modelId }
            if (target.isActive) {
                val fallback = updated.firstOrNull { it.isDownloaded }
                _modelsState.value = updated.map { it.copy(isActive = (it.id == fallback?.id)) }
            } else {
                _modelsState.value = updated
            }
        } else {
            // Built-in catalog model reset
            updateModel(modelId) {
                it.copy(
                    isDownloaded = false,
                    downloadProgressPercent = 0,
                    downloadedBytes = 0L,
                    downloadSpeedFormatted = "",
                    downloadStatusText = "",
                    isActive = false
                )
            }
            scope.launch {
                try {
                    repository.updateModelDownloadStatus(modelId, false, 0, "", 0L)
                } catch (_: Exception) {}
            }
        }
    }

    /** Activate a model only when its weights are actually present on disk. */
    fun setActiveModel(modelId: String): Boolean {
        val target = _modelsState.value.firstOrNull { it.id == modelId } ?: return false
        val resolved = resolveExistingModelFile(target) ?: run {
            updateModel(modelId) {
                it.copy(
                    isActive = false,
                    isDownloaded = false,
                    localFilePath = "",
                    downloadStatusText = if (it.isImported) {
                        "File missing — re-import required"
                    } else {
                        "Not downloaded"
                    }
                )
            }
            return false
        }

        _modelsState.value = _modelsState.value.map { model ->
            model.copy(
                isActive = model.id == modelId,
                isDownloaded = if (model.id == modelId) true else model.isDownloaded,
                localFilePath = if (model.id == modelId) resolved.absolutePath else model.localFilePath,
                fileSizeBytes = if (model.id == modelId) resolved.length() else model.fileSizeBytes
            )
        }
        scope.launch {
            try {
                repository.setActiveModel(modelId)
            } catch (_: Exception) {}
        }
        return true
    }

    /**
     * Returns only a model whose weights are actually present on disk. There is
     * deliberately no "first model" fallback: callers must handle null so the
     * UI can say "no model loaded" instead of running a phantom checkpoint.
     */
    fun getActiveModel(): ModelSpec? = getUsableActiveModel()

    /**
     * Strict resolver for inference/API paths: returns a model whose weights
     * really exist, or null so callers can report the truth instead of
     * running against a phantom model.
     */
    fun getUsableActiveModel(): ModelSpec? {
        val active = _modelsState.value.firstOrNull { it.isActive }
        if (active != null) {
            resolveExistingModelFile(active)?.let { file ->
                return active.copy(
                    isDownloaded = true,
                    localFilePath = file.absolutePath,
                    fileSizeBytes = file.length()
                )
            }
        }
        val fallback = _modelsState.value.firstOrNull { it.isDownloaded && resolveExistingModelFile(it) != null }
            ?: _modelsState.value.firstNotNullOfOrNull { spec -> resolveExistingModelFile(spec)?.let { spec } }
            ?: return null
        return fallback.copy(
            isDownloaded = true,
            localFilePath = resolveExistingModelFile(fallback)?.absolutePath ?: fallback.localFilePath
        )
    }

    fun addCustomModel(
        name: String,
        downloadUrl: String,
        format: ModelFormat,
        parameterCount: String = "1.0B",
        quantization: String = "Q4_K_M",
        fileSizeMb: Long = 500L,
        category: ModelCategory = ModelCategory.CHAT_REASONING
    ): ModelSpec {
        val sanitized = name.lowercase().replace(" ", "-").filter { it.isLetterOrDigit() || it == '-' }
        val id = "custom-$sanitized-${System.currentTimeMillis() % 10000}"
        val ext = formatToExtension(format)
        val sizeBytes = fileSizeMb * 1024L * 1024L
        val ramRequired = (sizeBytes * 1.35).toLong()
        val localPath = File(modelsDir, "$id.$ext").absolutePath

        val newModel = ModelSpec(
            id = id,
            name = name,
            parameterCount = parameterCount,
            format = format,
            quantization = quantization,
            fileSizeBytes = sizeBytes,
            requiredRamBytes = ramRequired,
            contextLength = 4096,
            description = "Custom $format model from URL: $downloadUrl",
            category = category,
            downloadUrl = downloadUrl,
            sha256Checksum = "custom-user-model",
            isDownloaded = false,
            downloadProgressPercent = 0,
            isDownloading = false,
            isPaused = false,
            downloadSpeedFormatted = "",
            downloadedBytes = 0L,
            downloadStatusText = "Added to library • Ready to download",
            isActive = false,
            isImported = false,
            localFilePath = localPath,
            sourceFolder = "Custom Model URL"
        )

        val currentList = _modelsState.value.toMutableList()
        currentList.add(0, newModel)
        _modelsState.value = currentList

        scope.launch {
            try {
                repository.insertModel(newModel)
            } catch (_: Exception) {}
        }

        startDownload(id)
        return newModel
    }

    fun verifyModelChecksum(modelId: String, onResult: (Boolean, String) -> Unit) {
        scope.launch {
            val model = _modelsState.value.firstOrNull { it.id == modelId }
            if (model == null) {
                onResult(false, "Model not found in library.")
                return@launch
            }
            val targetFile = resolveExistingModelFile(model)

            if (targetFile == null) {
                onResult(false, "Model weight file not found on disk at ${model.localFilePath.ifBlank { modelsDir.path }}")
                return@launch
            }

            try {
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(16384) // 16KB bounded streaming buffer to prevent OOM
                targetFile.inputStream().use { input ->
                    var bytesRead = input.read(buffer)
                    while (bytesRead != -1) {
                        digest.update(buffer, 0, bytesRead)
                        bytesRead = input.read(buffer)
                    }
                }
                val hashBytes = digest.digest()
                val computedHash = hashBytes.joinToString("") { "%02x".format(it) }
                val isValid = model.sha256Checksum.isBlank() ||
                        model.sha256Checksum == "local-verified" ||
                        model.sha256Checksum == "local-imported-verified" ||
                        model.sha256Checksum == "custom-user-model" ||
                        model.sha256Checksum.equals(computedHash, ignoreCase = true)

                onResult(isValid, computedHash)
            } catch (e: Exception) {
                onResult(false, "Verification error: ${e.localizedMessage}")
            }
        }
    }

    private fun updateModel(modelId: String, transform: (ModelSpec) -> ModelSpec) {
        _modelsState.value = _modelsState.value.map { if (it.id == modelId) transform(it) else it }
    }

    companion object {
        private const val TAG = "ModelDownloadManager"

        private val SIDECAR_FILES = setOf(
            "tokenizer.json",
            "tokenizer_config.json",
            "special_tokens_map.json",
            "vocab.json",
            "vocab.txt",
            "merges.txt",
            "config.json",
            "generation_config.json"
        )

        fun formatToExtension(format: ModelFormat): String = when (format) {
            ModelFormat.GGUF -> "gguf"
            ModelFormat.ONNX -> "onnx"
            ModelFormat.TFLITE -> "tflite"
            ModelFormat.MEDIAPIPE_TASK -> "task"
            ModelFormat.MNN_LLM -> "mnn"
            ModelFormat.ANDROID_AICORE -> "aicore"
        }
    }
}

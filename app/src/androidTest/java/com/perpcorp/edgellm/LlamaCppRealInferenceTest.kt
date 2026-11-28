package com.perpcorp.edgellm

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.perpcorp.edgellm.data.model.ComputeBackend
import com.perpcorp.edgellm.data.model.GenerationParameters
import com.perpcorp.edgellm.data.model.HardwareAccelerationSettings
import com.perpcorp.edgellm.data.model.ModelCategory
import com.perpcorp.edgellm.data.model.ModelFormat
import com.perpcorp.edgellm.data.model.ModelSpec
import com.perpcorp.edgellm.engine.GrammarMode
import com.perpcorp.edgellm.engine.LlamaCppEngine
import com.perpcorp.edgellm.engine.LlamaContext
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Real GGUF inference smoke test.
 *
 * The tiny Mistral Q2_K fixture is copied from PolyEngineInfer's llama.cpp
 * instrumentation tests. Unlike InferenceFlowTest, this loads actual weights
 * and asserts that llama.cpp decoded real tokens through the JNI bridge.
 */
@RunWith(AndroidJUnit4::class)
class LlamaCppRealInferenceTest {

    companion object {
        private const val ASSET_NAME = "tiny-mistral-test-Q2_K.gguf"
        private lateinit var modelFile: File
        private lateinit var engine: LlamaCppEngine

        @BeforeClass
        @JvmStatic
        fun setUpClass() {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val outputDir = context.getExternalFilesDir(null)
                ?: throw IllegalStateException("External files directory unavailable")
            val output = File(outputDir, ASSET_NAME)
            context.assets.open(ASSET_NAME).use { input ->
                output.outputStream().use { out -> input.copyTo(out) }
            }
            modelFile = output
            engine = LlamaCppEngine(context)
        }
    }

    @After
    fun tearDown() {
        engine.unload(modelFile.path)
    }

    @Test
    fun generatesRealTokensFromTinyGguf() = runBlocking {
        assertTrue(
            "APK must contain libllama-android.so (check externalNativeBuild in app/build.gradle.kts)",
            LlamaContext.isNativeLoaded
        )

        val model = ModelSpec(
            id = "tiny-mistral-test",
            name = "Tiny Mistral Test",
            parameterCount = "15M",
            format = ModelFormat.GGUF,
            quantization = "Q2_K",
            fileSizeBytes = modelFile.length(),
            requiredRamBytes = 256L * 1024L * 1024L,
            contextLength = 512,
            description = "Tiny GGUF fixture used to verify real on-device inference",
            category = ModelCategory.CHAT_REASONING,
            downloadUrl = "",
            sha256Checksum = "",
            isDownloaded = true,
            isActive = true,
            localFilePath = modelFile.path
        )
        val settings = HardwareAccelerationSettings(
            threadCount = 2,
            computeBackend = ComputeBackend.CPU_NEON,
            useFlashAttention = false,
            enableSpeculativeDecoding = false,
            enablePrefixCaching = false,
            chunkedPrefillBatchSize = 32
        )
        val params = GenerationParameters(
            temperature = 0.0f,
            topK = 1,
            maxNewTokens = 16,
            systemPrompt = "",
            grammarMode = GrammarMode.NONE,
            enablePrefixCaching = false,
            isTurboBoost = false,
            enableToolCalling = false
        )

        val chunks = engine.streamLlamaCppResponse(
            prompt = "Hello",
            model = model,
            settings = settings,
            params = params,
            useGbnfGrammar = false
        ).toList()

        assertTrue("Native decode should emit chunks", chunks.isNotEmpty())
        val last = chunks.last()
        assertTrue("Last chunk must be marked complete", last.isComplete)
        assertTrue("Decoded text must not be empty", last.accumulatedText.isNotBlank())
        assertTrue("Token count must be > 0", last.tokenCount > 0)
        assertTrue("Report a real llama.cpp backend", last.backendUsed.startsWith("llama.cpp"))
    }
}

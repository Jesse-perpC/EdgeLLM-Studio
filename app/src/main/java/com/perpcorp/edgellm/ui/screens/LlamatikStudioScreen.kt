package com.perpcorp.edgellm.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.llamatik.core.platform.GenStream
import com.llamatik.core.platform.LlamaBridge
import com.llamatik.core.platform.MultimodalBridge
import com.llamatik.core.platform.StableDiffusionBridge
import com.llamatik.core.platform.WhisperBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Llamatik engine lab.
 *
 * Uses the on-device bridges shipped in `com.llamatik:core` directly, so every
 * feature here runs locally. Models are supplied by the user as on-device file
 * paths; when a file is missing the bridge reports the failure and the app
 * shows it instead of fabricating an answer.
 */
@Composable
fun LlamatikStudioScreen() {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("Ready. Set local model paths below.") }
    var output by remember { mutableStateOf("") }
    var imageBytes by remember { mutableStateOf<ByteArray?>(null) }

    val tabs = listOf("LLM Chat", "Whisper STT", "Image Gen", "Vision")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Llamatik Engine Lab", style = MaterialTheme.typography.headlineSmall)
        Text(
            "On-device llama.cpp / whisper.cpp / stable-diffusion.cpp via Llamatik core",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        TabRow(selectedTabIndex = tab) {
            tabs.forEachIndexed { index, title ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title) })
            }
        }
        Spacer(Modifier.height(12.dp))

        when (tab) {
            0 -> LlmChatPanel(status) { modelPath, prompt ->
                scope.launch {
                    status = "Loading GGUF…"
                    val result = withContext(Dispatchers.IO) {
                        if (!File(modelPath).isFile) return@withContext "GGUF not found: $modelPath"
                        if (!LlamaBridge.initGenerateModel(modelPath)) return@withContext "Failed to load GGUF: $modelPath"
                        val sb = StringBuilder()
                        LlamaBridge.generateStream(
                            prompt,
                            object : GenStream {
                                override fun onDelta(text: String) { sb.append(text) }
                                override fun onComplete() {}
                                override fun onError(message: String) { sb.append("\n[error] ").append(message) }
                            }
                        )
                        sb.toString()
                    }
                    output = result
                    status = "Done"
                }
            }

            1 -> SttPanel(status) { modelPath, wavPath ->
                scope.launch {
                    status = "Loading Whisper model…"
                    val result = withContext(Dispatchers.IO) {
                        if (!File(modelPath).isFile) return@withContext "Whisper model not found: $modelPath"
                        if (!File(wavPath).isFile) return@withContext "WAV not found: $wavPath"
                        if (!WhisperBridge.initModel(modelPath)) return@withContext "Failed to load Whisper model"
                        WhisperBridge.transcribeWavSegments(wavPath)
                    }
                    output = result
                    status = "Done"
                }
            }

            2 -> ImagePanel(status) { modelPath, prompt ->
                scope.launch {
                    status = "Loading diffusion model…"
                    val bytes = withContext(Dispatchers.IO) {
                        if (!File(modelPath).isFile) {
                            status = "Model not found: $modelPath"
                            return@withContext null
                        }
                        if (!StableDiffusionBridge.initModel(modelPath)) {
                            status = "Failed to load diffusion model"
                            return@withContext null
                        }
                        StableDiffusionBridge.txt2img(prompt = prompt)
                    }
                    if (bytes != null && bytes.isNotEmpty()) {
                        imageBytes = bytes
                        output = ""
                        status = "Image generated (${bytes.size} bytes)"
                    } else {
                        status = "No image produced. Check model path and logcat."
                    }
                }
            }

            3 -> VisionPanel(status) { modelPath, mmprojPath, imagePath, prompt ->
                scope.launch {
                    status = "Loading vision model…"
                    val result = withContext(Dispatchers.IO) {
                        if (!File(modelPath).isFile || !File(mmprojPath).isFile) {
                            return@withContext "Model or mmproj not found"
                        }
                        if (!File(imagePath).isFile) return@withContext "Image not found: $imagePath"
                        if (!MultimodalBridge.initModel(modelPath, mmprojPath)) {
                            return@withContext "Failed to load vision model"
                        }
                        val sb = StringBuilder()
                        MultimodalBridge.analyzeImageBytesStream(
                            File(imagePath).readBytes(),
                            prompt,
                            object : GenStream {
                                override fun onDelta(text: String) { sb.append(text) }
                                override fun onComplete() {}
                                override fun onError(message: String) { sb.append("\n[error] ").append(message) }
                            }
                        )
                        sb.toString()
                    }
                    output = result
                    status = "Done"
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Status: $status", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        output.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
        val bitmap = imageBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        bitmap?.let {
            Spacer(Modifier.height(12.dp))
            Image(it.asImageBitmap(), contentDescription = "Generated image", modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PathField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun LlmChatPanel(status: String, onRun: (String, String) -> Unit) {
    var modelPath by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("Hello, who are you?") }
    PathField("GGUF model path", modelPath) { modelPath = it }
    PathField("Prompt", prompt) { prompt = it }
    Button(onClick = { onRun(modelPath, prompt) }, enabled = status != "Loading GGUF…") { Text("Generate") }
}

@Composable
private fun SttPanel(status: String, onRun: (String, String) -> Unit) {
    var modelPath by remember { mutableStateOf("") }
    var wavPath by remember { mutableStateOf("") }
    PathField("Whisper ggml model path", modelPath) { modelPath = it }
    PathField("16 kHz mono WAV path", wavPath) { wavPath = it }
    Button(onClick = { onRun(modelPath, wavPath) }, enabled = status != "Loading Whisper model…") { Text("Transcribe") }
}

@Composable
private fun ImagePanel(status: String, onRun: (String, String) -> Unit) {
    var modelPath by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("a llama in a field") }
    PathField("Diffusion model path (.gguf/.safetensors)", modelPath) { modelPath = it }
    PathField("Prompt", prompt) { prompt = it }
    Button(onClick = { onRun(modelPath, prompt) }, enabled = status != "Loading diffusion model…") { Text("Generate image") }
}

@Composable
private fun VisionPanel(status: String, onRun: (String, String, String, String) -> Unit) {
    var modelPath by remember { mutableStateOf("") }
    var mmprojPath by remember { mutableStateOf("") }
    var imagePath by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("Describe this image") }
    PathField("VLM GGUF path", modelPath) { modelPath = it }
    PathField("mmproj GGUF path", mmprojPath) { mmprojPath = it }
    PathField("Image path", imagePath) { imagePath = it }
    PathField("Prompt", prompt) { prompt = it }
    Button(onClick = { onRun(modelPath, mmprojPath, imagePath, prompt) }, enabled = status != "Loading vision model…") { Text("Analyze image") }
}

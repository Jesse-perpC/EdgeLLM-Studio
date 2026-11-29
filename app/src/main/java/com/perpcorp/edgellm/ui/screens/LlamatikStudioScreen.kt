package com.perpcorp.edgellm.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.llamatik.core.platform.GenStream
import com.llamatik.core.platform.LlamaBridge
import com.llamatik.core.platform.MultimodalBridge
import com.llamatik.core.platform.StableDiffusionBridge
import com.llamatik.core.platform.WhisperBridge
import com.llamatik.host.EmbeddedServer
import com.llamatik.host.HostConfig
import com.llamatik.host.HostDeviceStore
import com.llamatik.host.StoredDevice
import com.llamatik.sdk.framework.Agent
import com.llamatik.sdk.framework.AgentStreamChunk
import com.llamatik.sdk.rag.VectorStoreData
import com.llamatik.sdk.rag.VectorStoreItem
import com.llamatik.sdk.rag.buildPromptTight
import com.llamatik.sdk.rag.retrieveContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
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

    val tabs = listOf("LLM Chat", "Whisper STT", "Image Gen", "Vision", "Embeddings", "Video", "Voice", "Agent", "RAG", "Share Device")
    val context = LocalContext.current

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

        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp) {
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
                    var problem: String? = null
                    val bytes = withContext(Dispatchers.IO) {
                        if (!File(modelPath).isFile) {
                            problem = "Model not found: $modelPath"
                            return@withContext null
                        }
                        if (!StableDiffusionBridge.initModel(modelPath)) {
                            problem = "Failed to load diffusion model"
                            return@withContext null
                        }
                        StableDiffusionBridge.txt2img(prompt = prompt)
                    }
                    if (bytes != null && bytes.isNotEmpty()) {
                        imageBytes = bytes
                        output = ""
                        status = "Image generated (${bytes.size} bytes)"
                    } else {
                        status = problem ?: "No image produced. Check model path and logcat."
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

            4 -> EmbeddingsPanel(status) { modelPath, text ->
                scope.launch {
                    status = "Loading embedding model…"
                    val result = withContext(Dispatchers.IO) {
                        if (!File(modelPath).isFile) return@withContext "Embedding model not found: $modelPath"
                        if (!LlamaBridge.initEmbedModel(modelPath)) return@withContext "Failed to load embedding model"
                        val vector = LlamaBridge.embed(text)
                        "dimensions=${vector.size}\n" + vector.take(12).joinToString(", ") { "%.4f".format(it) }
                    }
                    output = result
                    status = "Done"
                }
            }

            5 -> VideoGenPanel(status) { modelPath, prompt ->
                scope.launch {
                    status = "Loading video model…"
                    val result = withContext(Dispatchers.IO) {
                        if (!File(modelPath).isFile) return@withContext "Video model not found: $modelPath"
                        if (!StableDiffusionBridge.initModel(modelPath)) return@withContext "Failed to load video model"
                        if (!StableDiffusionBridge.supportsVideoGeneration()) return@withContext "This model cannot generate video"
                        val bytes = StableDiffusionBridge.txt2video(prompt = prompt)
                        if (bytes.isEmpty()) return@withContext "No video produced. Check logcat."
                        val out = File(context.getExternalFilesDir(null), "llamatik-video-${System.currentTimeMillis()}.bin")
                        out.writeBytes(bytes)
                        "Saved ${bytes.size} bytes to ${out.absolutePath}"
                    }
                    output = result
                    status = "Done"
                }
            }

            6 -> VoicePanel()

            7 -> AgentPanel(status) { modelPath, prompt ->
                scope.launch {
                    status = "Running agent…"
                    val result = withContext(Dispatchers.IO) {
                        if (!File(modelPath).isFile) return@withContext "GGUF not found: $modelPath"
                        val agent = Agent {
                            name("Edge Assistant")
                            systemPrompt("You are a helpful, concise on-device assistant.")
                            model(modelPath)
                            tools { builtIns() }
                        }
                        val sb = StringBuilder()
                        agent.stream(prompt).collect { chunk ->
                            when (chunk) {
                                is AgentStreamChunk.Delta -> sb.append(chunk.text)
                                is AgentStreamChunk.Failure -> sb.append("\n[agent error] ").append(chunk.message)
                                else -> Unit
                            }
                        }
                        sb.toString()
                    }
                    output = result
                    status = "Done"
                }
            }

            8 -> RagPanel(status) { embedPath, genPath, docs, question ->
                scope.launch {
                    status = "Indexing documents…"
                    val result = withContext(Dispatchers.IO) {
                        if (!File(embedPath).isFile || !File(genPath).isFile) {
                            return@withContext "Embedding or generation model not found"
                        }
                        if (!LlamaBridge.initEmbedModel(embedPath)) return@withContext "Failed to load embedding model"
                        val lines = docs.lines().map { it.trim() }.filter { it.isNotBlank() }
                        val store = VectorStoreData(
                            lines.mapIndexed { index, line ->
                                VectorStoreItem(index.toString(), line, LlamaBridge.embed(line).toList())
                            }
                        )
                        val contexts = retrieveContext(LlamaBridge.embed(question).toList(), question, store)
                            .map { it.text }
                        if (!LlamaBridge.initGenerateModel(genPath)) return@withContext "Failed to load generation model"
                        LlamaBridge.generate(buildPromptTight(question, contexts))
                    }
                    output = result
                    status = "Done"
                }
            }

            9 -> ShareDevicePanel()
        }

        Spacer(Modifier.height(16.dp))
        Text("Status: $status", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        output.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
        val bitmap = remember(imageBytes) {
            // StableDiffusionBridge returns raw RGBA pixels (not PNG), so decode
            // it explicitly; BitmapFactory is only a fallback for encoded data.
            imageBytes?.let { bytes ->
                if (bytes.size == 512 * 512 * 4) {
                    rgbaToBitmap(bytes, 512, 512)
                } else {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }
        }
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
private fun EmbeddingsPanel(status: String, onRun: (String, String) -> Unit) {
    var modelPath by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("Thequickbrownfox") }
    PathField("Embedding GGUF path", modelPath) { modelPath = it }
    PathField("Text to embed", text) { text = it }
    Button(onClick = { onRun(modelPath, text) }, enabled = status != "Loading embedding model…") { Text("Embed") }
}

@Composable
private fun VideoGenPanel(status: String, onRun: (String, String) -> Unit) {
    var modelPath by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("a llama running through the snow") }
    PathField("Video-capable diffusion model path", modelPath) { modelPath = it }
    PathField("Prompt", prompt) { prompt = it }
    Button(onClick = { onRun(modelPath, prompt) }, enabled = status != "Loading video model…") { Text("Generate video") }
    Text(
        "Raw RGBA frames are saved to the app's external files directory.",
        style = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun AgentPanel(status: String, onRun: (String, String) -> Unit) {
    var modelPath by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("What is 17 * 23? Use a tool if needed.") }
    PathField("GGUF model path", modelPath) { modelPath = it }
    PathField("Task", prompt) { prompt = it }
    Button(onClick = { onRun(modelPath, prompt) }, enabled = status != "Running agent…") { Text("Run agent") }
    Text("Built-in tools are registered; a tool call needs an executor to run.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun RagPanel(status: String, onRun: (String, String, String, String) -> Unit) {
    var embedPath by remember { mutableStateOf("") }
    var genPath by remember { mutableStateOf("") }
    var docs by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }
    PathField("Embedding GGUF path", embedPath) { embedPath = it }
    PathField("Generation GGUF path", genPath) { genPath = it }
    OutlinedTextField(
        value = docs,
        onValueChange = { docs = it },
        label = { Text("Documents (one per line)") },
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
    PathField("Question", question) { question = it }
    Button(onClick = { onRun(embedPath, genPath, docs, question) }, enabled = status != "Indexing documents…") { Text("Answer from documents") }
}

@Composable
private fun ShareDevicePanel() {
    val scope = rememberCoroutineScope()
    val store = remember {
        object : HostDeviceStore {
            private var devices: List<StoredDevice> = emptyList()
            override fun load(): List<StoredDevice> = devices
            override fun save(devices: List<StoredDevice>) { this.devices = devices }
        }
    }
    val server = remember { EmbeddedServer(store) { false } }
    DisposableEffect(server) { onDispose { server.stop() } }
    val state by server.state.collectAsState()
    val pending by server.pendingRequests.collectAsState()
    val devices by server.devices.collectAsState()
    var genPath by remember { mutableStateOf("") }
    var embedPath by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }

    Text("Share this device's loaded models over the local network", style = MaterialTheme.typography.bodyMedium)
    Text(
        "Starts on port 8090 so it does not collide with EdgeLLM's own API server on 8080.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(8.dp))
    PathField("Generation GGUF to serve (blank = already loaded)", genPath) { genPath = it }
    PathField("Embedding GGUF to serve (optional)", embedPath) { embedPath = it }
    Row {
        Button(
            onClick = {
                scope.launch {
                    status = "Loading models…"
                    val problem = withContext(Dispatchers.IO) {
                        when {
                            genPath.isNotBlank() && !LlamaBridge.initGenerateModel(genPath) ->
                                "Could not load generation model: $genPath"
                            embedPath.isNotBlank() && !LlamaBridge.initEmbedModel(embedPath) ->
                                "Could not load embedding model: $embedPath"
                            else -> null
                        }
                    }
                    if (problem != null) {
                        status = problem
                        return@launch
                    }
                    server.setLoadedModels(genPath.ifBlank { null }, embedPath.ifBlank { null })
                    server.start(HostConfig(port = 8090))
                    status = "Starting server on port 8090"
                }
            }
        ) { Text("Load & start") }
        Spacer(Modifier.width(8.dp))
        Button(onClick = { server.stop() }) { Text("Stop") }
    }
    if (status.isNotBlank()) {
        Text(status, style = MaterialTheme.typography.bodySmall)
    }
    Text("State: $state", style = MaterialTheme.typography.bodySmall)
    Text("Approved devices: ${devices.size}", style = MaterialTheme.typography.bodySmall)
    pending.forEach { request ->
        Row {
            Text("${request.clientName} (${request.clientId})", modifier = Modifier.weight(1f))
            Button(onClick = { server.approve(request.id) }) { Text("Allow") }
            Button(onClick = { server.deny(request.id) }) { Text("Deny") }
        }
    }
    devices.forEach { device ->
        Row {
            Text(device.name, modifier = Modifier.weight(1f))
            Button(onClick = { server.revoke(device.clientId) }) { Text("Revoke") }
        }
    }
}

@Composable
private fun VoicePanel() {
    val context = LocalContext.current
    var text by remember { mutableStateOf("Hello from EdgeLLM and Llamatik.") }
    var ready by remember { mutableStateOf(false) }
    val tts = remember {
        TextToSpeech(context) { initStatus ->
            ready = initStatus == TextToSpeech.SUCCESS
        }
    }
    DisposableEffect(tts) { onDispose { tts.shutdown() } }
    PathField("Text to speak", text) { text = it }
    Button(
        onClick = { tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "llamatik-tts") },
        enabled = ready
    ) { Text(if (ready) "Speak on device" else "Initializing TTS…") }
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

/** Converts packed RGBA bytes (the format returned by stable-diffusion.cpp) to a Bitmap. */
private fun rgbaToBitmap(bytes: ByteArray, width: Int, height: Int): Bitmap {
    val pixels = IntArray(width * height)
    for (i in pixels.indices) {
        val offset = i * 4
        val r = bytes[offset].toInt() and 0xFF
        val g = bytes[offset + 1].toInt() and 0xFF
        val b = bytes[offset + 2].toInt() and 0xFF
        val a = bytes[offset + 3].toInt() and 0xFF
        pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

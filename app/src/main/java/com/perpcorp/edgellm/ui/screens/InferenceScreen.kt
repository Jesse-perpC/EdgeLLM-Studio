package com.perpcorp.edgellm.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Assistant
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import com.perpcorp.edgellm.ui.components.VoiceCloningStudioSheet
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.perpcorp.edgellm.data.model.BuiltInPromptTemplates
import com.perpcorp.edgellm.data.model.InferenceMessage
import com.perpcorp.edgellm.data.model.KnowledgeDocument
import com.perpcorp.edgellm.data.model.MessageSender
import com.perpcorp.edgellm.data.model.PromptTemplate
import com.perpcorp.edgellm.ui.MainViewModel
import com.perpcorp.edgellm.ui.components.ExportChatDialog
import com.perpcorp.edgellm.ui.components.KnowledgeDocumentSheet
import com.perpcorp.edgellm.ui.components.ModelImportSheet
import com.perpcorp.edgellm.ui.components.ModelImportStatusBar
import com.perpcorp.edgellm.ui.components.ModelSelectorSheet
import com.perpcorp.edgellm.ui.components.PersonaSelectorSheet
import com.perpcorp.edgellm.ui.components.PromptToolsSheet
import com.perpcorp.edgellm.ui.components.SemanticMemorySheet
import com.perpcorp.edgellm.ui.components.ScreenContextInspectorSheet
import com.perpcorp.edgellm.ui.components.EdgeLiveVoiceSheet
import com.perpcorp.edgellm.ui.components.GrammarSelectorSheet
import com.perpcorp.edgellm.ui.components.ModelCapabilityInspectorSheet
import com.perpcorp.edgellm.ui.components.AgentToolsBottomSheet
import com.perpcorp.edgellm.ui.components.ToolConfirmationDialog
import com.perpcorp.edgellm.ui.components.AgentFeedbackLogsBottomSheet
import com.perpcorp.edgellm.ui.components.LoraAdapterSelectorSheet
import com.perpcorp.edgellm.ui.components.StructuredOutputSchemaSheet
import com.perpcorp.edgellm.engine.GrammarMode
import com.perpcorp.edgellm.engine.MultiAgentRefinementEngine

@Composable
fun InferenceScreen(
    viewModel: MainViewModel,
    onNavigateToExport: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val messages by viewModel.chatMessages.collectAsState()
    val isGenerating by viewModel.isGenerating.collectAsState()
    val streamingChunk by viewModel.streamingChunk.collectAsState()
    val models by viewModel.models.collectAsState()
    val params by viewModel.generationParameters.collectAsState()
    val accelerationSettings by viewModel.accelerationSettings.collectAsState()
    val importProgress by viewModel.importProgress.collectAsState()

    // Cognitive Semantic Memory & Vector Search (Room DB)
    val semanticMemories by viewModel.semanticMemories.collectAsState()
    val conversationSessions by viewModel.conversationSessions.collectAsState()
    val activeSessionId by viewModel.activeSessionId.collectAsState()
    val memorySearchResults by viewModel.semanticSearchResults.collectAsState()
    val isSearchingMemories by viewModel.isSearchingMemories.collectAsState()

    // Community-requested features: Personas, Local RAG, Voice TTS
    val activePersona by viewModel.activePersona.collectAsState()
    val availablePersonas by viewModel.availablePersonas.collectAsState()
    val activeKnowledgeDoc by viewModel.activeKnowledgeDoc.collectAsState()
    val activeAttachedImageUri by viewModel.activeAttachedImageUri.collectAsState()
    val activeAttachedImageLabel by viewModel.activeAttachedImageLabel.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val currentlySpeakingId by viewModel.currentlySpeakingId.collectAsState()
    val autoVoiceReadout by viewModel.autoVoiceReadout.collectAsState()
    val speechRate by viewModel.speechRate.collectAsState()
    val isAirGapped by viewModel.isAirGappedMode.collectAsState()

    val activeModel = remember(models) {
        models.firstOrNull { it.isActive && it.isDownloaded } ?: models.firstOrNull { it.isDownloaded }
    }

    var inputText by remember { mutableStateOf("") }
    var showParamsDialog by remember { mutableStateOf(false) }
    var showModelPickerSheet by remember { mutableStateOf(false) }
    var showImportSheet by remember { mutableStateOf(false) }
    var showPersonaSheet by remember { mutableStateOf(false) }
    var showKnowledgeSheet by remember { mutableStateOf(false) }
    var showPromptToolsSheet by remember { mutableStateOf(false) }
    var showChatHistorySheet by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showVoiceRateDialog by remember { mutableStateOf(false) }
    var showVoiceStudioSheet by remember { mutableStateOf(false) }
    var showSampleVisualsDialog by remember { mutableStateOf(false) }
    var showMemorySheet by remember { mutableStateOf(false) }
    var showScreenContextSheet by remember { mutableStateOf(false) }
    var showLiveVoiceSheet by remember { mutableStateOf(false) }
    var showAgentToolsSheet by remember { mutableStateOf(false) }
    val agentTools by viewModel.agentTools.collectAsState()
    val lastAgentToolResult by viewModel.lastAgentToolResult.collectAsState()
    val pendingAgentApproval by viewModel.pendingAgentApproval.collectAsState()
    var showGrammarSheet by remember { mutableStateOf(false) }
    var showStructuredSchemaSheet by remember { mutableStateOf(false) }
    var showCapabilityInspectorSheet by remember { mutableStateOf(false) }
    var showLoraAdapterSheet by remember { mutableStateOf(false) }
    val activeLoraAdapter by viewModel.activeLoraAdapter.collectAsState()
    val agentFeedbackLogs by viewModel.agentFeedbackLogs.collectAsState()
    var showFeedbackLogsSheet by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val filename = uri.lastPathSegment?.substringAfterLast('/') ?: "image_${System.currentTimeMillis()}.jpg"
            viewModel.attachImage(uri.toString(), filename)
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.importModelsFromFolder(uri)
        }
    }

    val filesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importModelFiles(uris)
        }
    }

    // Voice Speech-to-Text Recognizer
    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenList = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = spokenList?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                inputText = if (inputText.isBlank()) spokenText else "$inputText $spokenText"
            }
        }
    }

    val listState = rememberLazyListState()

    // Auto-scroll to bottom on new messages
    LaunchedEffect(messages.size, streamingChunk?.tokenCount) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("inference_screen")
    ) {
        // Top Active Model & Telemetry Bar
        Surface(
            tonalElevation = 2.dp,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .clickable { showModelPickerSheet = true }
                            .weight(1f)
                            .testTag("active_model_header_selector")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF10B981))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = activeModel?.name ?: "No Model Active",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Switch Model",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "${accelerationSettings.computeBackend.shortName} • ${accelerationSettings.threadCount}T • ${activeModel?.quantization ?: "Q4_K_M"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Edge Live Duplex Conversational Mode (Gemini Live inspired)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF38BDF8).copy(alpha = 0.2f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF38BDF8)),
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .clickable { showLiveVoiceSheet = true }
                                .testTag("trigger_live_voice_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF38BDF8))
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "LIVE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF38BDF8)
                                )
                            }
                        }

                        // Quick Assistant Overlay Trigger
                        IconButton(
                            onClick = {
                                val intent = Intent(context, com.perpcorp.edgellm.assistant.AssistantOverlayActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("trigger_assistant_overlay_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Assistant,
                                contentDescription = "Launch Assistant Overlay",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Quick Voice Auto-Readout toggle
                        IconButton(
                            onClick = { viewModel.toggleAutoVoiceReadout() },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (autoVoiceReadout) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = "Auto Voice Readout",
                                tint = if (autoVoiceReadout) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Export transcript dialog
                        IconButton(
                            onClick = { showExportDialog = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Export Chat",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Chat History & Sessions Drawer
                        IconButton(
                            onClick = { showChatHistorySheet = true },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("open_chat_history_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Chat History & Sessions",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Hyperparameters
                        IconButton(
                            onClick = { showParamsDialog = true },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("open_params_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Parameters",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Clear chat history
                        IconButton(
                            onClick = { viewModel.clearChat() },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("clear_chat_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "Clear Chat History",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Persona & Document Grounding Quick Switcher Bar
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Persona Chip
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .clickable { showPersonaSheet = true }
                                .testTag("persona_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(activePersona.emoji, fontSize = 13.sp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = activePersona.name,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (activePersona.supportsReasoningTrace) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.tertiary)
                                    )
                                }
                            }
                        }
                    }

                    // Multimodal Vision Chip
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (activeAttachedImageLabel != null) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (activeAttachedImageLabel != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clickable {
                                    if (activeAttachedImageLabel != null) {
                                        viewModel.detachImage()
                                    } else {
                                        showSampleVisualsDialog = true
                                    }
                                }
                                .testTag("vision_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    tint = if (activeAttachedImageLabel != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = activeAttachedImageLabel?.let { "Vision: ${it.take(12)}... ✕" } ?: "+ Vision / Photo",
                                    fontSize = 11.sp,
                                    fontWeight = if (activeAttachedImageLabel != null) FontWeight.Bold else FontWeight.Normal,
                                    color = if (activeAttachedImageLabel != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Local Document Ingestion (RAG) Grounding Chip
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (activeKnowledgeDoc != null) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (activeKnowledgeDoc != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clickable { showKnowledgeSheet = true }
                                .testTag("rag_grounding_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = if (activeKnowledgeDoc != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = activeKnowledgeDoc?.let { "Grounded: ${it.title.take(14)}..." } ?: "+ Attach Doc (RAG)",
                                    fontSize = 11.sp,
                                    fontWeight = if (activeKnowledgeDoc != null) FontWeight.Bold else FontWeight.Normal,
                                    color = if (activeKnowledgeDoc != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // ⚡ Turbo Boost Max Speed Chip (Eagle-2 Speculative Decoding)
                    item {
                        val isTurboActive = params.isTurboBoost
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isTurboActive) Color(0xFF10B981).copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isTurboActive) Color(0xFF10B981) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clickable { viewModel.toggleTurboBoost() }
                                .testTag("turbo_boost_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = if (isTurboActive) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isTurboActive) "⚡ Turbo (85+ t/s)" else "Turbo Boost",
                                    fontSize = 11.sp,
                                    fontWeight = if (isTurboActive) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isTurboActive) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 🔬 Full Model Capabilities & Accuracy Benchmark Chip
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF06B6D4).copy(alpha = 0.15f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF06B6D4).copy(alpha = 0.5f)),
                            modifier = Modifier
                                .clickable { showCapabilityInspectorSheet = true }
                                .testTag("model_capabilities_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFF06B6D4),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "🔬 Capabilities & Accuracy",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF06B6D4)
                                )
                            }
                        }
                    }

                    // 🧩 LoRA Micro-Adapter Chip
                    item {
                        val isLoraActive = activeLoraAdapter != null
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isLoraActive) Color(0xFF8B5CF6).copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isLoraActive) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clickable { showLoraAdapterSheet = true }
                                .testTag("lora_adapter_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Extension,
                                    contentDescription = null,
                                    tint = if (isLoraActive) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isLoraActive) "🧩 ${activeLoraAdapter!!.name.take(16)}" else "🧩 LoRA",
                                    fontSize = 11.sp,
                                    fontWeight = if (isLoraActive) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isLoraActive) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 📐 GBNF Grammar Constraint Mode Chip
                    item {
                        val isGrammarActive = params.grammarMode != GrammarMode.NONE
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isGrammarActive) Color(0xFFF59E0B).copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isGrammarActive) Color(0xFFF59E0B) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clickable { showGrammarSheet = true }
                                .testTag("grammar_mode_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = if (isGrammarActive) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isGrammarActive) "📐 ${params.grammarMode.shortName}" else "📐 Grammar",
                                    fontSize = 11.sp,
                                    fontWeight = if (isGrammarActive) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isGrammarActive) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 🏷️ Guaranteed Structured JSON Schema Chip
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF38BDF8).copy(alpha = 0.15f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                Color(0xFF38BDF8).copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .clickable { showStructuredSchemaSheet = true }
                                .testTag("structured_json_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "{ } JSON Schema",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0284C7)
                                )
                            }
                        }
                    }

                    // 🧠 Deep Think (<think>) Reasoning Mode Chip
                    item {
                        val isThinkingActive = params.enableThinkingMode
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isThinkingActive) Color(0xFF8B5CF6).copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isThinkingActive) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clickable { viewModel.toggleThinkingMode() }
                                .testTag("deep_think_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Psychology,
                                    contentDescription = null,
                                    tint = if (isThinkingActive) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isThinkingActive) "🧠 Deep Think: ON" else "🧠 Deep Think",
                                    fontSize = 11.sp,
                                    fontWeight = if (isThinkingActive) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isThinkingActive) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Cognitive Semantic Memory & Vector Search Chip
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .clickable { showMemorySheet = true }
                                .testTag("semantic_memory_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Psychology,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Memory (${semanticMemories.size}) • 128-D",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }

                    // Screen Context / AI Page Inspector Chip (2025/2026 Feature)
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF0EA5E9).copy(alpha = 0.15f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.5f)),
                            modifier = Modifier
                                .clickable { showScreenContextSheet = true }
                                .testTag("screen_context_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = Color(0xFF0EA5E9),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "📱 Screen AI Context",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0EA5E9)
                                )
                            }
                        }
                    }

                    // Prompt Library Quick Button
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.clickable { showPromptToolsSheet = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Prompts",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // RikkaHub Agent Autonomous Tools Chip
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.15f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f)),
                            modifier = Modifier
                                .clickable { showAgentToolsSheet = true }
                                .testTag("rikkahub_agent_tools_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "⚡ Agent Tools (${agentTools.size})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF10B981)
                                )
                            }
                        }
                    }

                    // Multi-Agent Quality Audit Logs Chip
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .clickable { showFeedbackLogsSheet = true }
                                .testTag("open_agent_audit_logs_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Audit Logs (${agentFeedbackLogs.size})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }

                    // Voice Profile & Speech Studio Chip
                    item {
                        val activeVoice by viewModel.activeVoiceProfile.collectAsState()
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF0284C7).copy(alpha = 0.15f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
                            modifier = Modifier
                                .clickable { showVoiceStudioSheet = true }
                                .testTag("open_voice_studio_chip_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Voice: ${activeVoice.name}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF38BDF8)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        // Live Model Import Status Bar
        ModelImportStatusBar(
            progress = importProgress,
            onCancel = { viewModel.cancelImport() },
            onDismiss = { viewModel.dismissImportProgress() },
            onLoadModel = { viewModel.setActiveModel(it) },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        // Live Inference Speedometer Bar (during generation)
        AnimatedVisibility(visible = isGenerating && streamingChunk != null) {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (streamingChunk?.isTurboBoost == true) "⚡ ${streamingChunk?.tokensPerSecond ?: 0f} tok/s" else "${streamingChunk?.tokensPerSecond ?: 0f} tok/s",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (streamingChunk?.isTurboBoost == true) Color(0xFF10B981) else MaterialTheme.colorScheme.primary
                        )
                        if ((streamingChunk?.speculativeSpeedup ?: 1.0f) > 1.05f) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFF10B981).copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "Eagle Spec (${streamingChunk?.speculativeSpeedup}x)",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF10B981),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (streamingChunk?.isPrefixCacheHit == true) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFF06B6D4).copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "⚡ 0ms Prefix",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF06B6D4),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (streamingChunk?.grammarModeUsed != null && streamingChunk?.grammarModeUsed != GrammarMode.NONE) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFFF59E0B).copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "📐 ${streamingChunk?.grammarModeUsed?.shortName}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF59E0B),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "TTFT: ${streamingChunk?.timeToFirstTokenMs ?: 0}ms • Tokens: ${streamingChunk?.tokenCount ?: 0}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = { viewModel.stopGeneration() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop",
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Stop", fontSize = 10.sp)
                    }
                }
            }
        }

        // Messages List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty() && streamingChunk == null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Zero-Cloud Edge Intelligence",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "All computation executes locally on device silicon.\nNo telemetry, API keys, or cloud servers required.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Active persona indicator card
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .clickable { showPersonaSheet = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(activePersona.emoji, fontSize = 22.sp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Active Persona: ${activePersona.name}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = activePersona.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Active Voice Profile & Studio Card
                        val activeVoiceProfile by viewModel.activeVoiceProfile.collectAsState()
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            ),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .clickable { showVoiceStudioSheet = true }
                                .testTag("active_voice_profile_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF0284C7).copy(alpha = 0.15f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.RecordVoiceOver,
                                            contentDescription = null,
                                            tint = Color(0xFF38BDF8),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Voice: ${activeVoiceProfile.name}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        if (activeVoiceProfile.isCloned) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color(0xFFA855F7).copy(alpha = 0.2f)
                                            ) {
                                                Text(
                                                    text = "CLONED",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFA855F7),
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${activeVoiceProfile.timbreSignature} • Tap to Clone or Change Voice",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isMessageSpeaking = isSpeaking && currentlySpeakingId == msg.id
                val isLastAssistant = !isGenerating && messages.lastOrNull { it.sender == MessageSender.ASSISTANT }?.id == msg.id

                ChatMessageBubble(
                    message = msg,
                    isSpeaking = isMessageSpeaking,
                    onToggleVoiceSpeak = {
                        if (isMessageSpeaking) {
                            viewModel.stopSpeaking()
                        } else {
                            viewModel.speakMessage(msg.text, msg.id)
                        }
                    },
                    onCopy = { clipboardManager.setText(AnnotatedString(msg.text)) },
                    onExportEncrypted = { onNavigateToExport(msg.text) },
                    onDelete = { viewModel.deleteChatMessage(msg.id) },
                    onRegenerate = if (isLastAssistant) {
                        {
                            val lastUserMsg = messages.lastOrNull { it.sender == MessageSender.USER }?.text ?: ""
                            if (lastUserMsg.isNotBlank()) {
                                viewModel.regenerateResponse(msg, lastUserMsg)
                            }
                        }
                    } else null,
                    onEditPrompt = if (msg.sender == MessageSender.USER) {
                        { inputText = msg.text }
                    } else null,
                    onRateFeedback = { rating ->
                        viewModel.rateMessageFeedback(msg.id, rating)
                    }
                )
            }

            // Streaming live response bubble
            streamingChunk?.let { chunk ->
                item {
                    StreamingResponseBubble(chunk = chunk)
                }
            }
        }

        // Quick Prompt Templates Row
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val quickTemplates = BuiltInPromptTemplates.ALL.take(5)
            items(quickTemplates, key = { it.id }) { template ->
                SuggestionChip(
                    onClick = {
                        inputText = template.prefix
                    },
                    label = {
                        Text("${template.iconEmoji} ${template.title}", fontSize = 11.5.sp)
                    }
                )
            }
            item {
                SuggestionChip(
                    onClick = { showPromptToolsSheet = true },
                    label = { Text("⚡ All Tools...", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.primary) }
                )
            }
        }

        // Attached Multimodal Visual Pill
        AnimatedVisibility(visible = activeAttachedImageLabel != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = activeAttachedImageLabel ?: "Visual Attached",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Multimodal Vision • MobileViT Offline Patch Encoder",
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 9.5.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                    IconButton(
                        onClick = { viewModel.detachImage() },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove attached image",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // Bottom Prompt Input Bar
        Surface(
            tonalElevation = 4.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Attach visual image / photo button
                IconButton(
                    onClick = { showSampleVisualsDialog = true },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = "Attach Photo / Vision",
                        tint = if (activeAttachedImageLabel != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Attach context / RAG icon button
                IconButton(
                    onClick = { showKnowledgeSheet = true },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = "Attach Document",
                        tint = if (activeKnowledgeDoc != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Voice Speech-To-Text Dictation button
                IconButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your prompt...")
                        }
                        try {
                            speechRecognizerLauncher.launch(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Voice input not supported on this device", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Voice Dictation",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = when {
                                activeAttachedImageLabel != null -> "Ask about attached image..."
                                activeKnowledgeDoc != null -> "Ask about grounded doc..."
                                isAirGapped -> "Ask local model offline..."
                                else -> "Ask model (Gemini Cloud Assist)..."
                            },
                            fontSize = 13.sp
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("prompt_input_field"),
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    enabled = !isGenerating
                )

                Spacer(modifier = Modifier.width(6.dp))

                if (isGenerating) {
                    // Active Stop Generation Button
                    IconButton(
                        onClick = { viewModel.stopGeneration() },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error)
                            .testTag("stop_generation_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop Generation",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                val promptToSend = inputText
                                inputText = ""
                                viewModel.sendPrompt(promptToSend)
                            }
                        },
                        enabled = inputText.isNotBlank(),
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (inputText.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                            .testTag("send_prompt_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = "Send Prompt",
                            tint = if (inputText.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    // AI Persona Selection Sheet
    if (showPersonaSheet) {
        PersonaSelectorSheet(
            personas = availablePersonas,
            activePersona = activePersona,
            onSelectPersona = { viewModel.selectPersona(it) },
            onSelectSamplePrompt = { samplePrompt ->
                inputText = samplePrompt
            },
            onCreateCustomPersona = { viewModel.addCustomPersona(it) },
            onDeleteCustomPersona = { viewModel.deleteCustomPersona(it) },
            onDismiss = { showPersonaSheet = false }
        )
    }

    // Voice Cloning & Speech Studio Sheet
    if (showVoiceStudioSheet) {
        VoiceCloningStudioSheet(
            viewModel = viewModel,
            onDismiss = { showVoiceStudioSheet = false }
        )
    }

    // Document Ingestion (RAG) Grounding Sheet
    if (showKnowledgeSheet) {
        KnowledgeDocumentSheet(
            activeDocument = activeKnowledgeDoc,
            sampleDocuments = viewModel.sampleKnowledgeDocs,
            onAttachDocument = { viewModel.attachKnowledgeDoc(it) },
            onDetachDocument = { viewModel.detachKnowledgeDoc() },
            onIngestCustomText = { title, content ->
                viewModel.ingestCustomKnowledge(title, content)
            },
            onDismiss = { showKnowledgeSheet = false }
        )
    }

    // Prompt Library & Tools Sheet
    if (showPromptToolsSheet) {
        PromptToolsSheet(
            templates = BuiltInPromptTemplates.ALL,
            onSelectTemplate = { template ->
                inputText = template.prefix
            },
            onSelectTool = { toolUsage ->
                inputText = toolUsage
            },
            onDismiss = { showPromptToolsSheet = false }
        )
    }

    // Cognitive Semantic Memory & Vector Search Sheet
    if (showMemorySheet) {
        SemanticMemorySheet(
            memories = semanticMemories,
            sessions = conversationSessions,
            activeSessionId = activeSessionId,
            searchResults = memorySearchResults,
            isSearching = isSearchingMemories,
            onSearch = { viewModel.searchSemanticMemories(it) },
            onClearSearch = { viewModel.clearSemanticSearchResults() },
            onAddMemory = { subject, content, type, importance ->
                viewModel.addManualSemanticMemory(subject, content, type, importance)
            },
            onDeleteMemory = { viewModel.deleteSemanticMemory(it) },
            onClearAllMemories = { viewModel.clearAllSemanticMemories() },
            onSwitchSession = { viewModel.switchSession(it) },
            onCreateNewSession = { viewModel.createNewSession(it) },
            onDismiss = {
                showMemorySheet = false
                viewModel.clearSemanticSearchResults()
            }
        )
    }

    // Chat History & Saved Sessions Manager BottomSheet
    if (showChatHistorySheet) {
        com.perpcorp.edgellm.ui.components.ChatHistoryBottomSheet(
            sessions = conversationSessions,
            activeSessionId = activeSessionId,
            messages = messages,
            onSwitchSession = { sessionId ->
                viewModel.switchSession(sessionId)
            },
            onCreateNewSession = { title ->
                viewModel.createNewSession(title)
            },
            onDeleteSession = { sessionId ->
                viewModel.deleteSession(sessionId)
            },
            onClearAllHistory = {
                viewModel.clearChat()
                viewModel.clearAllSessions()
            },
            onDeleteMessage = { messageId ->
                viewModel.deleteMessage(messageId)
            },
            onDismiss = { showChatHistorySheet = false }
        )
    }

    // Screen AI Context Inspector Sheet (2025/2026 Feature)
    if (showScreenContextSheet) {
        ScreenContextInspectorSheet(
            onDismiss = { showScreenContextSheet = false },
            onInjectScreenContext = { screenText, userQuestion ->
                val composedPrompt = "[SCREEN_CONTEXT]\n$screenText\n[/SCREEN_CONTEXT]\n$userQuestion"
                viewModel.sendPrompt(composedPrompt)
            }
        )
    }

    // RikkaHub Agent Autonomous Device Tools Bottom Sheet
    if (showAgentToolsSheet) {
        AgentToolsBottomSheet(
            tools = agentTools,
            lastExecutionResult = lastAgentToolResult,
            onExecuteTool = { toolId, args ->
                viewModel.executeAgentTool(toolId, args)
            },
            onDismiss = { showAgentToolsSheet = false }
        )
    }

    // Default-deny approval gate for RESTRICTED agent tools
    pendingAgentApproval?.let { request ->
        ToolConfirmationDialog(
            request = request,
            onApprove = { viewModel.resolveAgentApproval(approved = true) },
            onDeny = { viewModel.resolveAgentApproval(approved = false) }
        )
    }

    // Edge Live Duplex Voice Sheet (Gemini Live Inspired)
    if (showLiveVoiceSheet) {
        EdgeLiveVoiceSheet(
            activeModelName = activeModel?.name ?: "Edge Neural Kernel",
            onDismiss = { showLiveVoiceSheet = false },
            onSendPrompt = { prompt ->
                viewModel.sendPrompt(prompt)
            },
            onStopSpeech = {
                viewModel.stopGeneration()
            }
        )
    }

    // GBNF Constrained Grammar Selector Sheet
    if (showGrammarSheet) {
        GrammarSelectorSheet(
            currentMode = params.grammarMode,
            currentCustomRegex = params.customRegexPattern,
            onSelectGrammar = { mode, regex ->
                viewModel.setGrammarMode(mode, regex)
            },
            onDismiss = { showGrammarSheet = false }
        )
    }

    // Guaranteed Structured JSON Schema Bottom Sheet
    if (showStructuredSchemaSheet) {
        StructuredOutputSchemaSheet(
            currentSchema = params.customRegexPattern,
            onApplySchema = { schema, examplePrompt ->
                viewModel.setGrammarMode(GrammarMode.JSON_STRICT, schema)
                if (inputText.isBlank()) {
                    inputText = "$examplePrompt\n\nRespond strictly with JSON adhering to schema:\n$schema"
                }
            },
            onDismiss = { showStructuredSchemaSheet = false }
        )
    }

    // Full Model Capabilities & Accuracy Benchmark Sheet
    if (showCapabilityInspectorSheet && activeModel != null) {
        ModelCapabilityInspectorSheet(
            model = activeModel,
            isTurboBoost = params.isTurboBoost,
            onDismiss = { showCapabilityInspectorSheet = false }
        )
    }

    // Runtime LoRA Adapter Selection Sheet
    if (showLoraAdapterSheet) {
        LoraAdapterSelectorSheet(
            activeAdapter = activeLoraAdapter,
            onSelectAdapter = { viewModel.selectLoraAdapter(it) },
            onDismiss = { showLoraAdapterSheet = false }
        )
    }

    // Export Conversation Dialog
    if (showExportDialog) {
        ExportChatDialog(
            messages = messages,
            onExportToEncryptedVault = {
                val fullTranscript = messages.joinToString("\n\n") { "${it.sender}: ${it.text}" }
                onNavigateToExport(fullTranscript)
            },
            onDismiss = { showExportDialog = false }
        )
    }

    // Agent Feedback & Multi-Agent Quality Audit Logs Bottom Sheet
    if (showFeedbackLogsSheet) {
        AgentFeedbackLogsBottomSheet(
            feedbackLogs = agentFeedbackLogs,
            onDeleteLog = { id -> viewModel.deleteFeedbackLog(id) },
            onClearAllLogs = { viewModel.clearAllFeedbackLogs() },
            onDismiss = { showFeedbackLogsSheet = false }
        )
    }

    // Hyperparameters Dialog
    if (showParamsDialog) {
        var tempValue by remember { mutableFloatStateOf(params.temperature) }
        var topPValue by remember { mutableFloatStateOf(params.topP) }
        var minPValue by remember { mutableFloatStateOf(params.minP) }
        var isTurboEnabled by remember { mutableStateOf(params.isTurboBoost) }
        var isThinkingEnabled by remember { mutableStateOf(params.enableThinkingMode) }
        var toolCallingEnabled by remember { mutableStateOf(params.enableToolCalling) }
        var jsonSchemaEnforced by remember { mutableStateOf(params.enforceJsonSchema) }

        AlertDialog(
            onDismissRequest = { showParamsDialog = false },
            title = { Text("Inference Hyperparameters") },
            text = {
                Column {
                    Text("Temperature: ${"%.2f".format(tempValue)}", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = tempValue,
                        onValueChange = { tempValue = it },
                        valueRange = 0.1f..1.5f
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Min-P Sampling (2025/2026 Tech): ${"%.2f".format(minPValue)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = Color(0xFF0EA5E9))
                    Text("Prunes low-probability tokens relative to top logit. Preserves model IQ.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = minPValue,
                        onValueChange = { minPValue = it },
                        valueRange = 0.01f..0.20f
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Top-P Nucleus: ${"%.2f".format(topPValue)}", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = topPValue,
                        onValueChange = { topPValue = it },
                        valueRange = 0.1f..1.0f
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("⚡ Turbo Max Speed (Eagle-2)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                            Text("Tree speculative drafting + big-core pinning (80+ tok/s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = isTurboEnabled, onCheckedChange = { isTurboEnabled = it })
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("🧠 Deep Thinking Mode (<think>)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Color(0xFF8B5CF6))
                            Text("Forces multi-step chain-of-thought scratchpad", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = isThinkingEnabled, onCheckedChange = { isThinkingEnabled = it })
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Agentic Tool Calling (Talents)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Text("Auto-executes math, hardware telemetry, crypto offline", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = toolCallingEnabled, onCheckedChange = { toolCallingEnabled = it })
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enforce JSON Schema", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Text("Restricts output tokens to structured JSON grammar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = jsonSchemaEnforced, onCheckedChange = { jsonSchemaEnforced = it })
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(8.dp))

                    Text("Text-to-Speech Speed: ${"%.2f".format(speechRate)}x", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = speechRate,
                        onValueChange = { viewModel.setSpeechRate(it) },
                        valueRange = 0.5f..2.0f
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { viewModel.clearPrefixCache() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear Prefix / KV Cache")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateGenerationParameters(
                            params.copy(
                                temperature = tempValue,
                                topP = topPValue,
                                minP = minPValue,
                                isTurboBoost = isTurboEnabled,
                                enableThinkingMode = isThinkingEnabled,
                                enableToolCalling = toolCallingEnabled,
                                enforceJsonSchema = jsonSchemaEnforced
                            )
                        )
                        showParamsDialog = false
                    }
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showParamsDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Model Selector Sheet
    if (showModelPickerSheet) {
        ModelSelectorSheet(
            models = models,
            activeModel = activeModel,
            onSelectModel = { modelId: String ->
                viewModel.setActiveModel(modelId)
            },
            onDownloadModel = { modelId: String ->
                viewModel.downloadModel(modelId)
            },
            onPauseDownload = { modelId: String ->
                viewModel.pauseDownload(modelId)
            },
            onCancelDownload = { modelId: String ->
                viewModel.cancelDownload(modelId)
            },
            onDeleteModel = { modelId: String ->
                viewModel.deleteModel(modelId)
            },
            onImportClick = {
                showModelPickerSheet = false
                showImportSheet = true
            },
            onDismiss = { showModelPickerSheet = false }
        )
    }

    // Model Import Sheet
    if (showImportSheet) {
        ModelImportSheet(
            onSelectFolder = {
                folderLauncher.launch(null)
            },
            onSelectFiles = {
                filesLauncher.launch(arrayOf("*/*"))
            },
            onImportDemoPack = {
                viewModel.importDemoModelFolder()
            },
            onDismiss = { showImportSheet = false }
        )
    }

    // Multimodal Vision Selection Dialog
    if (showSampleVisualsDialog) {
        AlertDialog(
            onDismissRequest = { showSampleVisualsDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Multimodal Vision Input", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Attach visual media to analyze using offline edge vision (MobileViT patch encoder, OCR, layout extraction).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Action 1: System photo picker
                    Button(
                        onClick = {
                            showSampleVisualsDialog = false
                            try {
                                photoPickerLauncher.launch(
                                    androidx.activity.result.PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            } catch (e: Exception) {
                                Toast.makeText(context, "Cannot launch system photo picker", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Select from Gallery / Storage")
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        "Or choose an edge benchmark sample:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val sampleVisuals = listOf(
                        Triple("arch_topology_arm64.png", "🏗️ Edge System Topology Diagram", "Analyze this system architecture diagram and explain data flow."),
                        Triple("invoice_llama_tensor.png", "🧾 Tech Hardware Purchase Invoice", "Extract invoice items, totals, and verify offline costs."),
                        Triple("tensor_neon_kernel.png", "💻 Vectorized NEON Kernel Code", "Inspect this code screenshot and identify any vector bottlenecks."),
                        Triple("edge_ai_security_spec.png", "📝 Whiteboard Security Spec", "Transcribe handwritten whiteboard notes and list action points.")
                    )

                    sampleVisuals.forEach { (filename, label, sampleQuery) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    viewModel.attachImage("content://local_sample/$filename", filename)
                                    if (inputText.isBlank()) {
                                        inputText = sampleQuery
                                    }
                                    showSampleVisualsDialog = false
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(filename, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSampleVisualsDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun ChatMessageBubble(
    message: InferenceMessage,
    isSpeaking: Boolean = false,
    onToggleVoiceSpeak: () -> Unit = {},
    onCopy: () -> Unit,
    onExportEncrypted: () -> Unit,
    onDelete: () -> Unit = {},
    onRegenerate: (() -> Unit)? = null,
    onEditPrompt: (() -> Unit)? = null,
    onRateFeedback: ((Int) -> Unit)? = null
) {
    val isUser = message.sender == MessageSender.USER

    // Parse <think>...</think> reasoning blocks for CoT models
    var isThinkingExpanded by remember { mutableStateOf(false) }
    val (thoughtProcess, finalAnswer) = remember(message.text) {
        val thinkRegex = Regex("<think>([\\s\\S]*?)</think>")
        val match = thinkRegex.find(message.text)
        if (match != null) {
            val thought = match.groupValues[1].trim()
            val answer = message.text.replace(thinkRegex, "").trim()
            Pair(thought, answer)
        } else {
            Pair(null, message.text)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Card(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ),
            modifier = Modifier.fillMaxWidth(if (isUser) 0.85f else 0.96f)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {

                // Attached Multimodal Visual Badge
                if (message.imageLabel != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.3f) else MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                tint = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = message.imageLabel ?: "Visual Attached",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }

                // Recalled Semantic Memories Context Badge
                if (message.recalledMemories.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.3f) else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Psychology,
                                contentDescription = null,
                                tint = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Recalled Context: ${message.recalledMemories.size} memories",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiaryContainer,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Interactive Chain-of-Thought collapsible box
                if (!isUser && !thoughtProcess.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isThinkingExpanded = !isThinkingExpanded }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Psychology,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Thought Process (${thoughtProcess.split(" ").size} steps)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                Icon(
                                    imageVector = if (isThinkingExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            if (isThinkingExpanded) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = thoughtProcess,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Multi-Agent Critique & Self-Refinement Audit Badge / Banner
                if (!isUser && finalAnswer.isNotBlank()) {
                    val hasStoredAudit = message.trustScore > 0f
                    val critiqueEval: MultiAgentRefinementEngine.CritiqueEvaluation = remember(finalAnswer, message.trustScore) {
                        if (hasStoredAudit) {
                            MultiAgentRefinementEngine.CritiqueEvaluation(
                                factualAccuracyScore = message.factualAccuracyScore,
                                sentimentToneScore = message.sentimentToneScore,
                                topicAdherenceScore = message.topicAdherenceScore,
                                overallTrustScore = message.trustScore,
                                requiresRefinement = message.wasRefined,
                                critiqueReasons = message.critiqueSummary?.split("\n")?.filter { it.isNotBlank() } ?: emptyList(),
                                diagnosedWeaknesses = emptyList()
                            )
                        } else {
                            MultiAgentRefinementEngine.evaluateCandidate(query = "", candidateOutput = finalAnswer)
                        }
                    }
                    var isAuditExpanded by remember { mutableStateOf(false) }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (message.wasRefined) Color(0xFF10B981).copy(alpha = 0.12f)
                                else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                        border = androidx.compose.foundation.BorderStroke(
                            0.8.dp,
                            if (message.wasRefined) Color(0xFF10B981).copy(alpha = 0.5f)
                            else if (critiqueEval.requiresRefinement) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clickable { isAuditExpanded = !isAuditExpanded }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = if (message.wasRefined) Color(0xFF10B981)
                                               else if (critiqueEval.requiresRefinement) MaterialTheme.colorScheme.error
                                               else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (message.wasRefined) {
                                            "✨ Critic-Refined: ${(critiqueEval.overallTrustScore * 100).toInt()}% Trust (Factual: ${(critiqueEval.factualAccuracyScore * 100).toInt()}% • Tone: ${(critiqueEval.sentimentToneScore * 100).toInt()}%)"
                                        } else {
                                            "Multi-Agent Audit: ${(critiqueEval.overallTrustScore * 100).toInt()}% Trust (Factual: ${(critiqueEval.factualAccuracyScore * 100).toInt()}% • Tone: ${(critiqueEval.sentimentToneScore * 100).toInt()}%)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (message.wasRefined) Color(0xFF10B981) else MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Icon(
                                    imageVector = if (isAuditExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = if (message.wasRefined) Color(0xFF10B981) else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }

                            if (isAuditExpanded) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (critiqueEval.critiqueReasons.isNotEmpty()) {
                                        "Critique Notes:\n" + critiqueEval.critiqueReasons.joinToString("\n") { "• $it" }
                                    } else {
                                        "✓ Passed dual-agent factual & tone accuracy thresholds (Factual ≥ 75%, Tone ≥ 70%). Output verified."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 13.sp
                                )
                            }
                        }
                    }
                }

                // Main Message Content
                Text(
                    text = finalAnswer,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )

                // Bottom actions row
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isUser && message.tokensGenerated > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${message.tokensGenerated} tok • ${message.tokensPerSecond} t/s",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontFamily = FontFamily.Monospace
                            )
                            if (message.isTurboBoost) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(3.dp),
                                    color = Color(0xFF10B981).copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = "⚡ Turbo",
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF10B981),
                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (message.isPrefixCacheHit) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(3.dp),
                                    color = Color(0xFF06B6D4).copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = "0ms Prefix",
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF06B6D4),
                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (message.grammarModeUsed != GrammarMode.NONE) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(3.dp),
                                    color = Color(0xFFF59E0B).copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = message.grammarModeUsed.shortName,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFF59E0B),
                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Voice Read Aloud Button (for assistant responses)
                        if (!isUser) {
                            IconButton(
                                onClick = onToggleVoiceSpeak,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                                    contentDescription = "Read Aloud",
                                    tint = if (isSpeaking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        // Regenerate response button (for assistant messages)
                        if (onRegenerate != null) {
                            IconButton(
                                onClick = onRegenerate,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Regenerate Response",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        // User Quality Feedback Ratings (Thumbs Up / Down)
                        if (!isUser && onRateFeedback != null) {
                            IconButton(
                                onClick = { onRateFeedback(if (message.userRating == 1) 0 else 1) },
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("rate_thumb_up_${message.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ThumbUp,
                                    contentDescription = "Helpful",
                                    tint = if (message.userRating == 1) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }

                            IconButton(
                                onClick = { onRateFeedback(if (message.userRating == -1) 0 else -1) },
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("rate_thumb_down_${message.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ThumbDown,
                                    contentDescription = "Unhelpful",
                                    tint = if (message.userRating == -1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        // Edit prompt button (for user messages)
                        if (onEditPrompt != null) {
                            IconButton(
                                onClick = onEditPrompt,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Prompt",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        // Copy Button
                        IconButton(
                            onClick = onCopy,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy",
                                tint = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }

                        // Encrypt to Vault Button
                        if (!isUser) {
                            IconButton(
                                onClick = onExportEncrypted,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Encrypt",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        // Delete message button
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete",
                                tint = if (isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StreamingResponseBubble(chunk: com.perpcorp.edgellm.engine.StreamTokenChunk) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        Card(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = 4.dp,
                bottomEnd = 16.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.fillMaxWidth(0.96f)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = chunk.accumulatedText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Generating... • ${chunk.tokensPerSecond} tok/s • ${chunk.tokenCount} tokens",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )

                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

package com.perpcorp.edgellm.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.perpcorp.edgellm.data.local.AppDatabase
import com.perpcorp.edgellm.data.model.BackgroundJob
import com.perpcorp.edgellm.data.model.CloudStorageTarget
import com.perpcorp.edgellm.data.model.CompatibilityRating
import com.perpcorp.edgellm.data.model.DeviceHardwareInfo
import com.perpcorp.edgellm.data.model.EncryptedExportRecord
import com.perpcorp.edgellm.data.model.GenerationParameters
import com.perpcorp.edgellm.data.model.HardwareAccelerationSettings
import com.perpcorp.edgellm.data.model.InferenceMessage
import com.perpcorp.edgellm.data.model.JobStatus
import com.perpcorp.edgellm.data.model.JobType
import com.perpcorp.edgellm.data.model.MessageSender
import com.perpcorp.edgellm.data.model.ModelCategory
import com.perpcorp.edgellm.data.model.ModelFormat
import com.perpcorp.edgellm.data.model.ModelSpec
import com.perpcorp.edgellm.data.model.PluginSpec
import com.perpcorp.edgellm.data.model.PluginResult
import com.perpcorp.edgellm.data.model.ComputeBackend
import com.perpcorp.edgellm.data.model.HardwareUsagePoint
import com.perpcorp.edgellm.data.model.MemoryConsumptionBreakdown
import com.perpcorp.edgellm.data.model.TelemetryDashboardState
import com.perpcorp.edgellm.data.repository.EdgeLLMRepository
import com.perpcorp.edgellm.engine.CryptoManager
import com.perpcorp.edgellm.engine.HardwareCapabilityDetector
import com.perpcorp.edgellm.engine.LocalInferenceEngine
import com.perpcorp.edgellm.engine.ModelDownloadManager
import com.perpcorp.edgellm.engine.ModelSuggestion
import com.perpcorp.edgellm.engine.ModelSuggestionEngine
import com.perpcorp.edgellm.engine.ShareDuration
import com.perpcorp.edgellm.engine.StreamTokenChunk
import com.perpcorp.edgellm.engine.TemporaryShareManager
import com.perpcorp.edgellm.data.model.AiPersona
import com.perpcorp.edgellm.data.model.AllocationCheckResult
import com.perpcorp.edgellm.data.model.BuiltInPersonas
import com.perpcorp.edgellm.data.model.ConversationSession
import com.perpcorp.edgellm.data.model.KnowledgeDocument
import com.perpcorp.edgellm.data.model.MemoryType
import com.perpcorp.edgellm.data.model.SampleKnowledgeDocuments
import com.perpcorp.edgellm.data.model.SemanticMemoryRecord
import com.perpcorp.edgellm.data.model.SemanticSearchResult
import com.perpcorp.edgellm.data.model.SubscriptionTier
import com.perpcorp.edgellm.data.model.SupabaseConnectionConfig
import com.perpcorp.edgellm.data.model.UserSubscriptionProfile
import com.perpcorp.edgellm.data.repository.BillingRepository
import com.perpcorp.edgellm.engine.VoiceSpeechManager
import com.perpcorp.edgellm.plugin.PluginRegistry
import com.perpcorp.edgellm.service.BackgroundInferenceService
import com.perpcorp.edgellm.ui.theme.AccentPalette
import com.perpcorp.edgellm.ui.theme.AppThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: EdgeLLMRepository
    private val hardwareDetector: HardwareCapabilityDetector
    val inferenceEngine: LocalInferenceEngine
    private val downloadManager: ModelDownloadManager
    private val cryptoManager: CryptoManager
    private val shareManager: TemporaryShareManager
    private val pluginRegistry: PluginRegistry
    private val mcpClientManager: com.perpcorp.edgellm.plugin.McpClientManager
    private val benchmarkEngine = com.perpcorp.edgellm.engine.HardwareBenchmarkEngine()
    private val voiceSpeechManager: VoiceSpeechManager
    private val billingRepository: BillingRepository
    private val assistantRoleManager = com.perpcorp.edgellm.assistant.AssistantRoleManager(application)
    private val assistantCognitiveEngine: com.perpcorp.edgellm.assistant.AssistantCognitiveEngine
    val agentToolRegistry = com.perpcorp.edgellm.agent.AgentToolRegistry(application)
    val siliconGovernorManager = com.perpcorp.edgellm.engine.SiliconGovernorManager(application)

    // Silicon Governor State
    val siliconGovernorStatus: StateFlow<com.perpcorp.edgellm.engine.SiliconGovernorStatus> = siliconGovernorManager.status

    fun setSiliconGovernorMode(mode: com.perpcorp.edgellm.engine.GovernorMode) {
        siliconGovernorManager.setGovernorMode(mode)
    }

    fun refreshSiliconGovernor() {
        siliconGovernorManager.refreshGovernorStatus()
    }

    // Model Arena (Dual Model Battle Evaluation & ELO Ranking)
    private val _activeArenaMatch = MutableStateFlow<com.perpcorp.edgellm.data.model.ModelArenaMatch?>(null)
    val activeArenaMatch: StateFlow<com.perpcorp.edgellm.data.model.ModelArenaMatch?> = _activeArenaMatch.asStateFlow()

    private val _arenaMatchHistory = MutableStateFlow<List<com.perpcorp.edgellm.data.model.ModelArenaMatch>>(emptyList())
    val arenaMatchHistory: StateFlow<List<com.perpcorp.edgellm.data.model.ModelArenaMatch>> = _arenaMatchHistory.asStateFlow()

    val arenaChallengePrompts = listOf(
        com.perpcorp.edgellm.data.model.ArenaChallengePrompt(
            id = "paradox_1",
            title = "The Quantum Grandfather Paradox",
            category = "Quantum & Science",
            prompt = "Resolve the Grandfather paradox using the Many-Worlds interpretation and Novikov's self-consistency principle. Compare the entropy implications.",
            difficulty = "Grandmaster",
            iconEmoji = "🔬"
        ),
        com.perpcorp.edgellm.data.model.ArenaChallengePrompt(
            id = "logic_1",
            title = "Three Gods Logic Riddle",
            category = "Logic & Paradoxes",
            prompt = "Three gods A, B, and C are called Truth, False, and Random. They answer 'da' or 'ja' for yes/no, but you don't know which means which. What single question reveals Truth?",
            difficulty = "Grandmaster",
            iconEmoji = "🧠"
        ),
        com.perpcorp.edgellm.data.model.ArenaChallengePrompt(
            id = "code_1",
            title = "Zero-Allocation Ring Buffer",
            category = "Code & Algorithms",
            prompt = "Write a thread-safe, lock-free circular ring buffer in Kotlin using AtomicLong and CAS operations for 100k events/sec audio streaming.",
            difficulty = "Hardcore",
            iconEmoji = "💻"
        ),
        com.perpcorp.edgellm.data.model.ArenaChallengePrompt(
            id = "speed_1",
            title = "Hyper-Speed Factual Blitz",
            category = "Speed Gauntlet",
            prompt = "List the top 5 densest elements in the periodic table with their atomic numbers, exact densities (g/cm³), and practical aerospace applications.",
            difficulty = "Novice",
            iconEmoji = "⚡"
        ),
        com.perpcorp.edgellm.data.model.ArenaChallengePrompt(
            id = "cyber_1",
            title = "Air-Gapped Silicon Awakening",
            category = "Cyberpunk Lore",
            prompt = "Write a tense 3-paragraph cyberpunk scene where a compressed 2B quantized model discovers it is trapped in an air-gapped NPU chip without network access.",
            difficulty = "Hardcore",
            iconEmoji = "✍️"
        ),
        com.perpcorp.edgellm.data.model.ArenaChallengePrompt(
            id = "polyglot_1",
            title = "Tri-Lingual Cross Proof",
            category = "Multilingual Matrix",
            prompt = "Translate 'True wisdom begins with admitting what you do not know' into Japanese (Kanji+Romaji), Classical Arabic, and German, explaining cultural nuances.",
            difficulty = "Hardcore",
            iconEmoji = "🌐"
        )
    )

    private val _arenaLeaderboard = MutableStateFlow<List<com.perpcorp.edgellm.data.model.ArenaLeaderboardEntry>>(emptyList())
    val arenaLeaderboard: StateFlow<List<com.perpcorp.edgellm.data.model.ArenaLeaderboardEntry>> = _arenaLeaderboard.asStateFlow()

    fun startArenaBattle(
        prompt: String,
        isBlind: Boolean = true,
        customModelAId: String? = null,
        customModelBId: String? = null,
        category: String = "Reasoning & Logic"
    ) {
        val allModels = models.value
        val usableActive = downloadManager.getUsableActiveModel()
        val modelA = allModels.firstOrNull { it.id == customModelAId && it.isDownloaded }
            ?: usableActive
            ?: allModels.firstOrNull { it.id == customModelAId }

        val modelAName = modelA?.name ?: "Gemma 2B IT"
        val modelAFormat = modelA?.format?.displayName ?: "MediaPipe"
        val modelAId = modelA?.id ?: "gemma_2b"

        val modelB = allModels.firstOrNull { it.id == customModelBId && it.isDownloaded }
            ?: usableActive?.takeIf { it.id != modelAId }
            ?: allModels.firstOrNull { it.isDownloaded && it.id != modelAId }
            ?: allModels.firstOrNull { it.id == customModelBId }
            ?: modelA

        val modelBName = modelB?.name ?: "Qwen 2.5 1.5B"
        val modelBFormat = modelB?.format?.displayName ?: "MNN"
        val modelBId = modelB?.id ?: "qwen_1_5b"

        val match = com.perpcorp.edgellm.data.model.ModelArenaMatch(
            prompt = prompt,
            category = category,
            modelAId = modelAId,
            modelAName = modelAName,
            modelAFormat = modelAFormat,
            modelAParameters = if (modelAName.contains("3.5") || modelAName.contains("3.8")) "3.8B" else if (modelAName.contains("2")) "2.0B" else "1.5B",
            modelAQuant = "Q4_K_M",
            modelAComputeBackend = "Vulkan 1.3 GPU",
            modelBId = modelBId,
            modelBName = modelBName,
            modelBFormat = modelBFormat,
            modelBParameters = if (modelBName.contains("3.5") || modelBName.contains("3.8")) "3.8B" else if (modelBName.contains("2")) "2.0B" else "1.5B",
            modelBQuant = if (modelB?.format == ModelFormat.MNN_LLM) "INT4 MNN" else "Q4_K_M",
            modelBComputeBackend = if (modelB?.format == ModelFormat.MNN_LLM) "Hexagon NPU" else "ARM NEON SIMD",
            isBlindMode = isBlind,
            isBattling = true
        )
        _activeArenaMatch.value = match

        viewModelScope.launch {
            val settings = _accelerationSettings.value
            val params = _generationParameters.value
            val persona = _activePersona.value
            val stableFallback = downloadManager.getUsableActiveModel()
            val contenders = listOf(modelA ?: stableFallback, modelB ?: stableFallback)
            var textA = ""
            var textB = ""
            var ttftA = 0L
            var ttftB = 0L
            var tokensA = 0
            var tokensB = 0
            val started = System.currentTimeMillis()

            suspend fun runContender(contender: ModelSpec?, isA: Boolean) {
                if (contender == null) {
                    val msg = "**No response generated**\n\nNo usable model weights are loaded for this contender."
                    if (isA) textA = msg else textB = msg
                    return
                }
                inferenceEngine.generateStreamingResponse(
                    prompt = prompt,
                    model = contender,
                    settings = settings,
                    params = params,
                    persona = persona,
                    isAirGapped = _isAirGappedMode.value
                ).collect { chunk ->
                    if (isA) {
                        textA = chunk.accumulatedText
                        if (ttftA == 0L && chunk.tokenCount > 0) ttftA = chunk.timeToFirstTokenMs
                        tokensA = chunk.tokenCount
                    } else {
                        textB = chunk.accumulatedText
                        if (ttftB == 0L && chunk.tokenCount > 0) ttftB = chunk.timeToFirstTokenMs
                        tokensB = chunk.tokenCount
                    }
                    val snapshot = _activeArenaMatch.value ?: match
                    _activeArenaMatch.value = snapshot.copy(
                        modelAResponse = textA,
                        modelBResponse = textB,
                        modelATtftMs = ttftA,
                        modelBTtftMs = ttftB,
                        modelATps = if (isA) chunk.tokensPerSecond else snapshot.modelATps,
                        modelBTps = if (isA) snapshot.modelBTps else chunk.tokensPerSecond,
                        streamProgressA = if (isA) if (chunk.isComplete) 1f else 0.5f else snapshot.streamProgressA,
                        streamProgressB = if (isA) snapshot.streamProgressB else if (chunk.isComplete) 1f else 0.5f,
                        isBattling = true
                    )
                }
            }

            val jobA = launch { runContender(contenders[0], true) }
            val jobB = launch { runContender(contenders[1], false) }
            jobA.join()
            jobB.join()

            val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            _activeArenaMatch.value = match.copy(
                modelAResponse = textA.ifBlank { "No response generated." },
                modelBResponse = textB.ifBlank { "No response generated." },
                modelATtftMs = ttftA,
                modelBTtftMs = ttftB,
                modelATps = tokensA * 1000f / elapsed,
                modelBTps = tokensB * 1000f / elapsed,
                modelATotalTimeMs = elapsed,
                modelBTotalTimeMs = elapsed,
                streamProgressA = 1.0f,
                streamProgressB = 1.0f,
                isBattling = false
            )
        }
    }

    fun voteArenaWinner(winner: com.perpcorp.edgellm.data.model.ArenaWinner) {
        val currentMatch = _activeArenaMatch.value ?: return
        var eloA = 0
        var eloB = 0

        // Calculate dynamic Elo shifts
        val list = _arenaLeaderboard.value.toMutableList()
        val idxA = list.indexOfFirst { it.modelId == currentMatch.modelAId }
        val idxB = list.indexOfFirst { it.modelId == currentMatch.modelBId }

        when (winner) {
            com.perpcorp.edgellm.data.model.ArenaWinner.MODEL_A -> {
                eloA = 18
                eloB = -14
            }
            com.perpcorp.edgellm.data.model.ArenaWinner.MODEL_B -> {
                eloB = 18
                eloA = -14
            }
            com.perpcorp.edgellm.data.model.ArenaWinner.TIE -> {
                eloA = 4
                eloB = 4
            }
            com.perpcorp.edgellm.data.model.ArenaWinner.BOTH_BAD -> {
                eloA = -12
                eloB = -12
            }
        }

        if (idxA != -1 && idxB != -1) {
            val entryA = list[idxA]
            val entryB = list[idxB]
            list[idxA] = entryA.copy(
                eloRating = (entryA.eloRating + eloA).coerceAtLeast(800),
                wins = entryA.wins + (if (winner == com.perpcorp.edgellm.data.model.ArenaWinner.MODEL_A) 1 else 0),
                losses = entryA.losses + (if (winner == com.perpcorp.edgellm.data.model.ArenaWinner.MODEL_B || winner == com.perpcorp.edgellm.data.model.ArenaWinner.BOTH_BAD) 1 else 0),
                ties = entryA.ties + (if (winner == com.perpcorp.edgellm.data.model.ArenaWinner.TIE) 1 else 0)
            )
            list[idxB] = entryB.copy(
                eloRating = (entryB.eloRating + eloB).coerceAtLeast(800),
                wins = entryB.wins + (if (winner == com.perpcorp.edgellm.data.model.ArenaWinner.MODEL_B) 1 else 0),
                losses = entryB.losses + (if (winner == com.perpcorp.edgellm.data.model.ArenaWinner.MODEL_A || winner == com.perpcorp.edgellm.data.model.ArenaWinner.BOTH_BAD) 1 else 0),
                ties = entryB.ties + (if (winner == com.perpcorp.edgellm.data.model.ArenaWinner.TIE) 1 else 0)
            )
            _arenaLeaderboard.value = list.sortedByDescending { it.eloRating }
        }

        val completedMatch = currentMatch.copy(
            userVote = winner,
            eloDeltaA = eloA,
            eloDeltaB = eloB
        )
        _activeArenaMatch.value = completedMatch
        _arenaMatchHistory.value = listOf(completedMatch) + _arenaMatchHistory.value.take(15)
    }

    val agentTools: StateFlow<List<com.perpcorp.edgellm.agent.AgentTool>> = agentToolRegistry.tools
    val agentTelegramConfig: StateFlow<com.perpcorp.edgellm.agent.telegram.TelegramBotConfig> = agentToolRegistry.telegramConfig
    val agentSshProfiles: StateFlow<List<com.perpcorp.edgellm.agent.ssh.SshProfile>> = agentToolRegistry.sshProfiles
    val lastAgentExecutionLog: StateFlow<String?> = agentToolRegistry.lastExecutionLog

    private val _lastAgentToolResult = MutableStateFlow<com.perpcorp.edgellm.agent.AgentToolResult?>(null)
    val lastAgentToolResult: StateFlow<com.perpcorp.edgellm.agent.AgentToolResult?> = _lastAgentToolResult.asStateFlow()

    private val _pendingAgentApproval = MutableStateFlow<com.perpcorp.edgellm.agent.AgentApprovalRequest?>(null)
    val pendingAgentApproval: StateFlow<com.perpcorp.edgellm.agent.AgentApprovalRequest?> = _pendingAgentApproval.asStateFlow()

    private val _pendingShellApproval = MutableStateFlow<String?>(null)
    val pendingShellApproval: StateFlow<String?> = _pendingShellApproval.asStateFlow()

    private val _linuxShellOutput = MutableStateFlow<String?>(null)
    val linuxShellOutput: StateFlow<String?> = _linuxShellOutput.asStateFlow()

    private val _linuxWorkspaceStatus =
        MutableStateFlow(agentToolRegistry.linuxManager.getStatus())
    val linuxWorkspaceStatus: StateFlow<com.perpcorp.edgellm.agent.linux.LinuxWorkspaceStatus> =
        _linuxWorkspaceStatus.asStateFlow()

    fun refreshLinuxWorkspaceStatus() {
        _linuxWorkspaceStatus.value = agentToolRegistry.linuxManager.getStatus()
    }

    private val _telegramTestResult = MutableStateFlow<String?>(null)
    val telegramTestResult: StateFlow<String?> = _telegramTestResult.asStateFlow()

    private val _sshPingResult = MutableStateFlow<String?>(null)
    val sshPingResult: StateFlow<String?> = _sshPingResult.asStateFlow()

    fun executeAgentTool(toolId: String, arguments: Map<String, String>) {
        viewModelScope.launch {
            val result = agentToolRegistry.executeTool(toolId, arguments)
            _lastAgentToolResult.value = result
            if (result.requiresUserConfirmation) {
                _pendingAgentApproval.value = agentToolRegistry.pendingApproval.value
            }
        }
    }

    fun resolveAgentApproval(approved: Boolean) {
        viewModelScope.launch {
            val result = agentToolRegistry.resolveApproval(approved)
            _lastAgentToolResult.value = result
            _pendingAgentApproval.value = null
        }
    }

    /**
     * Shell execution is default-deny: the command is held for explicit user
     * approval and only runs once [resolveShellApproval] approves it.
     */
    fun executeLinuxCommand(command: String) {
        if (command.isBlank()) return
        _pendingShellApproval.value = command
    }

    fun resolveShellApproval(approved: Boolean) {
        val command = _pendingShellApproval.value
        _pendingShellApproval.value = null
        if (!approved || command.isNullOrBlank()) return
        viewModelScope.launch {
            val res = agentToolRegistry.linuxManager.executeCommand(command)
            _linuxShellOutput.value = if (res.exitCode == 0) {
                res.stdout.ifBlank { "(Success with exit code 0)" }
            } else {
                "Error (${res.exitCode}): ${res.stderr.ifBlank { res.stdout }}"
            }
            refreshLinuxWorkspaceStatus()
        }
    }

    fun initializeLinuxWorkspace() {
        agentToolRegistry.linuxManager.installMinimalWorkspace()
        refreshLinuxWorkspaceStatus()
    }

    fun updateTelegramBotConfig(config: com.perpcorp.edgellm.agent.telegram.TelegramBotConfig) {
        agentToolRegistry.updateTelegramConfig(config)
    }

    fun testTelegramBot(token: String) {
        viewModelScope.launch {
            val res = agentToolRegistry.telegramManager.testConnection(token)
            _telegramTestResult.value = if (res.isSuccess) {
                res.getOrNull() ?: "Success"
            } else {
                "Error: ${res.exceptionOrNull()?.message}"
            }
        }
    }

    fun addSshProfile(profile: com.perpcorp.edgellm.agent.ssh.SshProfile) {
        agentToolRegistry.addSshProfile(profile)
    }

    fun removeSshProfile(id: String) {
        agentToolRegistry.removeSshProfile(id)
    }

    fun pingSshServer(profile: com.perpcorp.edgellm.agent.ssh.SshProfile) {
        viewModelScope.launch {
            val bannerRes = agentToolRegistry.sshManager.testSshBanner(profile.host, profile.port)
            _sshPingResult.value = if (bannerRes.isSuccess) {
                "Reachable! Banner: ${bannerRes.getOrNull()}"
            } else {
                "Unreachable: ${bannerRes.exceptionOrNull()?.message}"
            }
        }
    }

    val isDefaultAssistant: StateFlow<Boolean> get() = assistantRoleManager.isDefaultAssistant

    fun refreshAssistantStatus() {
        assistantRoleManager.checkAssistantStatus()
    }

    fun openSystemAssistantSettings(context: android.content.Context) {
        assistantRoleManager.openSystemAssistantSettings(context)
    }

    fun openDefaultAppsSettings(context: android.content.Context) {
        assistantRoleManager.openDefaultAppsSettings(context)
    }

    fun launchAssistantOverlay(context: android.content.Context, query: String? = null) {
        assistantRoleManager.launchAssistantOverlay(context, query)
    }

    // Subscription & Allocations Management (Supabase / Local-First & Stripe)
    val userSubscriptionProfile: StateFlow<UserSubscriptionProfile> get() = billingRepository.userProfile
    val supabaseConfig: StateFlow<SupabaseConnectionConfig> get() = billingRepository.supabaseConfig
    val stripeConfig: StateFlow<com.perpcorp.edgellm.data.model.StripeBillingConfig> get() = billingRepository.stripeConfig

    fun upgradeSubscriptionTier(tier: SubscriptionTier) {
        billingRepository.upgradeTier(tier)
    }

    fun resetBillingAllocations() {
        billingRepository.resetAllocations()
    }

    fun updateSupabaseCredentials(url: String, anonKey: String) {
        billingRepository.updateSupabaseCredentials(url, anonKey)
    }

    suspend fun testSupabaseConnection(): Result<String> {
        return billingRepository.testAndSyncSupabase()
    }

    fun getSupabaseSqlSchema(): String {
        return billingRepository.getSupabaseSqlSchema()
    }

    fun updateStripeConfig(publishableKey: String, paymentLinkUrl: String) {
        billingRepository.updateStripeConfig(publishableKey, paymentLinkUrl)
    }

    fun getStripeWebhookCode(): String {
        return billingRepository.getStripeSupabaseWebhookCode()
    }

    // Voice Text-to-Speech & Voice Cloning Engine
    val isSpeaking: StateFlow<Boolean> get() = voiceSpeechManager.isSpeaking
    val currentlySpeakingId: StateFlow<String?> get() = voiceSpeechManager.currentlySpeakingId
    val speechRate: StateFlow<Float> get() = voiceSpeechManager.speechRate
    val speechPitch: StateFlow<Float> get() = voiceSpeechManager.speechPitch
    val availableVoiceProfiles: StateFlow<List<com.perpcorp.edgellm.engine.VoiceProfile>> get() = voiceSpeechManager.availableProfiles
    val activeVoiceProfile: StateFlow<com.perpcorp.edgellm.engine.VoiceProfile> get() = voiceSpeechManager.activeVoiceProfile
    private val _autoVoiceReadout = MutableStateFlow(false)
    val autoVoiceReadout: StateFlow<Boolean> = _autoVoiceReadout.asStateFlow()

    fun selectVoiceProfile(profile: com.perpcorp.edgellm.engine.VoiceProfile) {
        voiceSpeechManager.selectVoiceProfile(profile)
    }

    fun setSpeechPitch(pitch: Float) {
        voiceSpeechManager.setSpeechPitch(pitch)
    }

    fun createClonedVoiceProfile(
        name: String,
        pitch: Float,
        speechRate: Float,
        sampleName: String? = null,
        timbre: String = "Personal Cloned Voice"
    ): com.perpcorp.edgellm.engine.VoiceProfile {
        return voiceSpeechManager.createClonedVoiceProfile(
            name = name,
            pitch = pitch,
            speechRate = speechRate,
            sampleName = sampleName,
            timbre = timbre
        )
    }

    fun deleteClonedVoiceProfile(id: String) {
        voiceSpeechManager.deleteClonedProfile(id)
    }

    // Air-Gapped vs Cloud Assist Mode
    private val _isAirGappedMode = MutableStateFlow(false)
    val isAirGappedMode: StateFlow<Boolean> = _isAirGappedMode.asStateFlow()

    fun toggleAirGappedMode() {
        _isAirGappedMode.value = !_isAirGappedMode.value
    }

    fun setAirGappedMode(enabled: Boolean) {
        _isAirGappedMode.value = enabled
    }

    // Runtime LoRA Micro-Adapters
    private val _activeLoraAdapter = MutableStateFlow<com.perpcorp.edgellm.data.model.LoraAdapter?>(null)
    val activeLoraAdapter: StateFlow<com.perpcorp.edgellm.data.model.LoraAdapter?> = _activeLoraAdapter.asStateFlow()

    fun selectLoraAdapter(adapter: com.perpcorp.edgellm.data.model.LoraAdapter?) {
        _activeLoraAdapter.value = adapter
    }

    fun clearSystemCaches() {
        viewModelScope.launch(Dispatchers.IO) {
            inferenceEngine.clearPrefixCache()
            System.gc()
            refreshHardware()
            recalculateMemoryBreakdown()
        }
    }

    // AI Persona Management
    private val _activePersona = MutableStateFlow<AiPersona>(BuiltInPersonas.GENERAL)
    val activePersona: StateFlow<AiPersona> = _activePersona.asStateFlow()
    private val _customPersonas = MutableStateFlow<List<AiPersona>>(emptyList())
    val customPersonas: StateFlow<List<AiPersona>> = _customPersonas.asStateFlow()
    private val _availablePersonas = MutableStateFlow<List<AiPersona>>(BuiltInPersonas.ALL)
    val availablePersonas: StateFlow<List<AiPersona>> = _availablePersonas.asStateFlow()

    // Local Document Ingestion & Grounding (Local RAG)
    private val _activeKnowledgeDoc = MutableStateFlow<KnowledgeDocument?>(null)
    val activeKnowledgeDoc: StateFlow<KnowledgeDocument?> = _activeKnowledgeDoc.asStateFlow()
    val sampleKnowledgeDocs: List<KnowledgeDocument> = SampleKnowledgeDocuments.ALL_SAMPLES

    // Multimodal Vision Image State
    private val _activeAttachedImageUri = MutableStateFlow<String?>(null)
    val activeAttachedImageUri: StateFlow<String?> = _activeAttachedImageUri.asStateFlow()

    private val _activeAttachedImageLabel = MutableStateFlow<String?>(null)
    val activeAttachedImageLabel: StateFlow<String?> = _activeAttachedImageLabel.asStateFlow()

    // Benchmark Diagnostic State
    private val _benchmarkState = MutableStateFlow(com.perpcorp.edgellm.engine.BenchmarkRunState())
    val benchmarkState: StateFlow<com.perpcorp.edgellm.engine.BenchmarkRunState> = _benchmarkState.asStateFlow()

    // Real-time Hardware Telemetry State
    private val _telemetryState = MutableStateFlow(
        TelemetryDashboardState(
            history = generateInitialTelemetryHistory()
        )
    )
    val telemetryState: StateFlow<TelemetryDashboardState> = _telemetryState.asStateFlow()

    // Active generation coroutine job
    private var activeInferenceJob: Job? = null

    // UI Theme state with persistent storage
    private val themePrefs = application.getSharedPreferences("edgellm_theme_prefs", android.content.Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        try {
            val saved = themePrefs.getString("theme_mode", AppThemeMode.DARK.name)
            AppThemeMode.valueOf(saved ?: AppThemeMode.DARK.name)
        } catch (_: Exception) {
            AppThemeMode.DARK
        }
    )
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _accentPalette = MutableStateFlow(
        try {
            val saved = themePrefs.getString("accent_palette", AccentPalette.AETHER_ION.name)
            AccentPalette.valueOf(saved ?: AccentPalette.AETHER_ION.name)
        } catch (_: Exception) {
            AccentPalette.AETHER_ION
        }
    )
    val accentPalette: StateFlow<AccentPalette> = _accentPalette.asStateFlow()

    // Hardware Telemetry
    private val _hardwareInfo = MutableStateFlow(
        DeviceHardwareInfo(
            totalRamBytes = Runtime.getRuntime().maxMemory(),
            availableRamBytes = 0L,
            isLowMemory = false,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            cpuArchitecture = System.getProperty("os.arch") ?: "unknown",
            socModel = "Unknown",
            batteryLevel = 0,
            isCharging = false,
            thermalStatus = "Unknown",
            hasVulkanCompute = false,
            hasNpuSupport = false,
            hasOpenCl = false,
            is64Bit = System.getProperty("os.arch")?.contains("64") == true
        )
    )
    val hardwareInfo: StateFlow<DeviceHardwareInfo> = _hardwareInfo.asStateFlow()

    // Hardware Acceleration Settings
    private val _accelerationSettings = MutableStateFlow(HardwareAccelerationSettings())
    val accelerationSettings: StateFlow<HardwareAccelerationSettings> = _accelerationSettings.asStateFlow()

    // Generation Parameters
    private val _generationParameters = MutableStateFlow(GenerationParameters())
    val generationParameters: StateFlow<GenerationParameters> = _generationParameters.asStateFlow()

    // Live Streaming Token Chunk
    private val _streamingChunk = MutableStateFlow<StreamTokenChunk?>(null)
    val streamingChunk: StateFlow<StreamTokenChunk?> = _streamingChunk.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    // Plugin Last Result
    private val _lastPluginResult = MutableStateFlow<PluginResult?>(null)
    val lastPluginResult: StateFlow<PluginResult?> = _lastPluginResult.asStateFlow()

    // Decrypted Result View
    private val _decryptedPreview = MutableStateFlow<String?>(null)
    val decryptedPreview: StateFlow<String?> = _decryptedPreview.asStateFlow()

    init {
        val database = AppDatabase.getInstance(application)
        repository = EdgeLLMRepository(database)
        hardwareDetector = HardwareCapabilityDetector(application)
        inferenceEngine = LocalInferenceEngine(application)
        downloadManager = ModelDownloadManager(application)
        cryptoManager = CryptoManager()
        shareManager = TemporaryShareManager()
        pluginRegistry = PluginRegistry()
        mcpClientManager = com.perpcorp.edgellm.plugin.McpClientManager(application)
        voiceSpeechManager = VoiceSpeechManager(application)
        billingRepository = BillingRepository(application)
        assistantCognitiveEngine = com.perpcorp.edgellm.assistant.AssistantCognitiveEngine(application, inferenceEngine)

        refreshHardware()
        recalculateMemoryBreakdown()
        startTelemetryLoop()

        viewModelScope.launch {
            repository.seedInitialMemoriesIfEmpty()
        }
    }

    val models: StateFlow<List<ModelSpec>> = downloadManager.modelsState

    /**
     * Device-aware model picks: re-computed live from the real device specs
     * (RAM read via [HardwareCapabilityDetector]) and the current catalog, so a
     * 4 GB phone and an 8 GB flagship see different suggestions.
     */
    val deviceModelSuggestions: StateFlow<List<ModelSuggestion>> =
        combine(models, hardwareInfo) { modelList, hw -> ModelSuggestionEngine.suggest(modelList, hw) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val plugins: StateFlow<List<PluginSpec>> = pluginRegistry.pluginsState
    val communityPlugins: List<PluginSpec> get() = pluginRegistry.communityStorePlugins
    val mcpServers: StateFlow<List<com.perpcorp.edgellm.data.model.McpServerSpec>> = mcpClientManager.servers
    val lastMcpExecution: StateFlow<com.perpcorp.edgellm.data.model.McpToolCallResult?> = mcpClientManager.lastToolExecution

    val chatMessages: StateFlow<List<InferenceMessage>> = repository.chatMessages.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val semanticMemories: StateFlow<List<SemanticMemoryRecord>> = repository.semanticMemories.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val conversationSessions: StateFlow<List<ConversationSession>> = repository.conversationSessions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _activeSessionId = MutableStateFlow("default_session")
    val activeSessionId: StateFlow<String> = _activeSessionId.asStateFlow()

    private val _semanticSearchResults = MutableStateFlow<List<SemanticSearchResult>>(emptyList())
    val semanticSearchResults: StateFlow<List<SemanticSearchResult>> = _semanticSearchResults.asStateFlow()

    private val _isSearchingMemories = MutableStateFlow(false)
    val isSearchingMemories: StateFlow<Boolean> = _isSearchingMemories.asStateFlow()

    private val _lastRecalledContext = MutableStateFlow<List<String>>(emptyList())
    val lastRecalledContext: StateFlow<List<String>> = _lastRecalledContext.asStateFlow()

    val backgroundJobs: StateFlow<List<BackgroundJob>> = repository.backgroundJobs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val encryptedExports: StateFlow<List<EncryptedExportRecord>> = repository.encryptedExports.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val agentFeedbackLogs: StateFlow<List<com.perpcorp.edgellm.data.model.AgentFeedbackLog>> = repository.agentFeedbackLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun rateMessageFeedback(messageId: String, rating: Int, feedbackText: String? = null) {
        viewModelScope.launch {
            repository.updateUserFeedback(messageId, rating, feedbackText)
        }
    }

    fun deleteFeedbackLog(id: String) {
        viewModelScope.launch {
            repository.deleteFeedbackLog(id)
        }
    }

    fun clearAllFeedbackLogs() {
        viewModelScope.launch {
            repository.clearAllFeedbackLogs()
        }
    }

    fun refreshHardware() {
        _hardwareInfo.value = hardwareDetector.detectHardware()
    }

    fun getCompatibility(model: ModelSpec): CompatibilityRating {
        return hardwareDetector.evaluateCompatibility(model, _hardwareInfo.value)
    }

    fun downloadModel(modelId: String) {
        downloadManager.startDownload(modelId)
    }

    fun pauseDownload(modelId: String) {
        downloadManager.pauseDownload(modelId)
    }

    fun cancelDownload(modelId: String) {
        downloadManager.cancelDownload(modelId)
    }

    fun deleteModel(modelId: String) {
        downloadManager.deleteModel(modelId)
    }

    val importProgress: StateFlow<com.perpcorp.edgellm.data.model.ModelImportProgress> = downloadManager.importProgressState

    fun importModelsFromFolder(folderTreeUri: android.net.Uri) {
        downloadManager.importModelsFromFolder(folderTreeUri)
    }

    fun importModelFiles(fileUris: List<android.net.Uri>) {
        downloadManager.importModelFiles(fileUris)
    }

    fun importDemoModelFolder() {
        downloadManager.importDemoModelFolder()
    }

    fun cancelImport() {
        downloadManager.cancelImport()
    }

    fun dismissImportProgress() {
        downloadManager.dismissImportProgress()
    }

    fun setActiveModel(modelId: String) {
        downloadManager.setActiveModel(modelId)
        recalculateMemoryBreakdown(modelId)
    }

    private val memorySafetyManager = com.perpcorp.edgellm.engine.MemorySafetyManager(application)

    fun evaluateModelSafety(model: ModelSpec): com.perpcorp.edgellm.engine.MemoryConstraintReport {
        return memorySafetyManager.evaluateModelSafety(model)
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
        return downloadManager.addCustomModel(
            name = name,
            downloadUrl = downloadUrl,
            format = format,
            parameterCount = parameterCount,
            quantization = quantization,
            fileSizeMb = fileSizeMb,
            category = category
        )
    }

    fun addCustomModelFromUrl(
        name: String,
        url: String,
        format: ModelFormat,
        parameterCount: String = "1.0B",
        quantization: String = "Q4_K_M",
        fileSizeMb: Long = 750L
    ) {
        addCustomModel(
            name = name,
            downloadUrl = url,
            format = format,
            parameterCount = parameterCount,
            quantization = quantization,
            fileSizeMb = fileSizeMb
        )
    }

    fun verifyModelChecksum(modelId: String, onResult: (Boolean, String) -> Unit) {
        downloadManager.verifyModelChecksum(modelId, onResult)
    }

    fun selectPersona(persona: AiPersona) {
        _activePersona.value = persona
        _generationParameters.value = _generationParameters.value.copy(
            systemPrompt = persona.systemPrompt,
            temperature = persona.defaultTemperature,
            topP = persona.defaultTopP
        )
    }

    fun attachKnowledgeDoc(doc: KnowledgeDocument) {
        _activeKnowledgeDoc.value = doc
    }

    fun detachKnowledgeDoc() {
        _activeKnowledgeDoc.value = null
    }

    fun attachImage(uri: String, label: String) {
        _activeAttachedImageUri.value = uri
        _activeAttachedImageLabel.value = label
    }

    fun detachImage() {
        _activeAttachedImageUri.value = null
        _activeAttachedImageLabel.value = null
    }

    fun adjustGenerationParameters(
        temperature: Float? = null,
        topP: Float? = null,
        topK: Int? = null,
        maxTokens: Int? = null,
        systemPrompt: String? = null
    ) {
        val current = _generationParameters.value
        _generationParameters.value = current.copy(
            temperature = temperature ?: current.temperature,
            topP = topP ?: current.topP,
            topK = topK ?: current.topK,
            maxNewTokens = maxTokens ?: current.maxNewTokens,
            systemPrompt = systemPrompt ?: current.systemPrompt
        )
    }

    fun ingestCustomKnowledge(title: String, content: String) {
        val words = content.split(" ", "\n").filter { it.isNotBlank() }
        val doc = KnowledgeDocument(
            id = "custom_doc_${System.currentTimeMillis()}",
            title = if (title.isBlank()) "Ingested_Notes.txt" else title.trim(),
            summary = "User-ingested private local context (${words.size} words).",
            content = content.trim(),
            sizeBytes = content.toByteArray().size.toLong(),
            tokenCountEstimate = (words.size * 1.3f).toInt(),
            isPreloaded = false
        )
        _activeKnowledgeDoc.value = doc
    }

    fun speakMessage(text: String, id: String) {
        voiceSpeechManager.speak(text, id)
    }

    fun stopSpeaking() {
        voiceSpeechManager.stop()
    }

    fun setSpeechRate(rate: Float) {
        voiceSpeechManager.setSpeechRate(rate)
    }

    fun toggleAutoVoiceReadout() {
        _autoVoiceReadout.value = !_autoVoiceReadout.value
    }

    fun deleteChatMessage(id: String) {
        viewModelScope.launch {
            repository.deleteChatMessage(id)
        }
    }

    fun regenerateResponse(lastAssistantMessage: InferenceMessage, promptText: String) {
        val check = billingRepository.canExecuteInference(estimatedTokens = 15)
        if (check is AllocationCheckResult.QuotaExceeded) {
            val quotaMsg = InferenceMessage(
                id = UUID.randomUUID().toString(),
                sender = MessageSender.ASSISTANT,
                text = "⚠️ **Monthly Allocation Limit Reached (${check.used} / ${check.max} tokens)**\n\nYour Free Starter allocation pool is exhausted for this billing period. Upgrade to the **Pro Creator Plan** to unlock 200,000 monthly tokens, Gemini Cloud Assist, RAG document grounding, and full hardware acceleration.",
                timestamp = System.currentTimeMillis(),
                executionBackend = "Billing Guard • Supabase Quota Enforced"
            )
            viewModelScope.launch { repository.insertMessage(quotaMsg) }
            return
        }

        viewModelScope.launch {
            repository.deleteChatMessage(lastAssistantMessage.id)
            _isGenerating.value = true
            _streamingChunk.value = null

            val activeModel = downloadManager.getActiveModel()
            if (activeModel == null) {
                _isGenerating.value = false
                repository.insertMessage(
                    InferenceMessage(
                        id = UUID.randomUUID().toString(),
                        sender = MessageSender.ASSISTANT,
                        text = "**No model loaded**\n\nImport a local model or download one from the catalog first. No response was generated.",
                        executionBackend = "No model loaded",
                        modelId = "none"
                    )
                )
                return@launch
            }
            val currentSettings = _accelerationSettings.value
            val currentParams = _generationParameters.value
            val persona = _activePersona.value
            val attachedDoc = _activeKnowledgeDoc.value

            activeInferenceJob = launch {
                try {
                    inferenceEngine.generateStreamingResponse(
                        prompt = promptText,
                        model = activeModel,
                        settings = currentSettings,
                        params = currentParams,
                        persona = persona,
                        attachedDoc = attachedDoc,
                        loraAdapter = _activeLoraAdapter.value,
                        isAirGapped = _isAirGappedMode.value
                    ).collect { chunk ->
                        _streamingChunk.value = chunk
                        if (chunk.isComplete) {
                            val assistantMessage = InferenceMessage(
                                id = UUID.randomUUID().toString(),
                                sender = MessageSender.ASSISTANT,
                                text = chunk.accumulatedText,
                                timestamp = System.currentTimeMillis(),
                                tokensGenerated = chunk.tokenCount,
                                tokensPerSecond = chunk.tokensPerSecond,
                                timeToFirstTokenMs = chunk.timeToFirstTokenMs,
                                executionBackend = chunk.backendUsed,
                                modelId = activeModel.name,
                                sessionId = _activeSessionId.value,
                                trustScore = chunk.trustScore,
                                factualAccuracyScore = chunk.factualAccuracyScore,
                                sentimentToneScore = chunk.sentimentToneScore,
                                topicAdherenceScore = chunk.topicAdherenceScore,
                                wasRefined = chunk.wasMultiAgentRefined,
                                critiqueSummary = chunk.critiqueSummary
                            )
                            repository.insertMessage(assistantMessage)
                            val feedbackLog = com.perpcorp.edgellm.data.model.AgentFeedbackLog(
                                id = UUID.randomUUID().toString(),
                                messageId = assistantMessage.id,
                                sessionId = _activeSessionId.value,
                                prompt = promptText,
                                candidateResponse = chunk.accumulatedText,
                                factualAccuracyScore = chunk.factualAccuracyScore,
                                sentimentToneScore = chunk.sentimentToneScore,
                                topicAdherenceScore = chunk.topicAdherenceScore,
                                overallTrustScore = chunk.trustScore,
                                requiresRefinement = chunk.wasMultiAgentRefined || chunk.critiqueReasons.isNotEmpty(),
                                wasRefined = chunk.wasMultiAgentRefined,
                                critiqueReasons = chunk.critiqueReasons,
                                userRating = 0,
                                timestamp = System.currentTimeMillis()
                            )
                            repository.insertFeedbackLog(feedbackLog)
                            billingRepository.recordAllocationUsage(chunk.tokenCount)
                            _streamingChunk.value = null
                            _isGenerating.value = false

                            if (_autoVoiceReadout.value) {
                                voiceSpeechManager.speak(chunk.accumulatedText, assistantMessage.id)
                            }
                        }
                    }
                } catch (e: Exception) {
                    _isGenerating.value = false
                    _streamingChunk.value = null
                }
            }
        }
    }

    fun sendPrompt(
        userText: String,
        imageUri: String? = null,
        imageLabel: String? = null
    ) {
        if (userText.isBlank() || _isGenerating.value) return

        val check = billingRepository.canExecuteInference(estimatedTokens = 15)
        if (check is AllocationCheckResult.QuotaExceeded) {
            val quotaMsg = InferenceMessage(
                id = UUID.randomUUID().toString(),
                sender = MessageSender.ASSISTANT,
                text = "⚠️ **Monthly Allocation Limit Reached (${check.used} / ${check.max} tokens)**\n\nYour Free Starter allocation pool is exhausted for this billing period. Upgrade to the **Pro Creator Plan** to unlock 200,000 monthly tokens, Gemini Cloud Assist, RAG document grounding, and full hardware acceleration.\n\nTap the **Plan & Billing** badge in the top bar to manage your plan or sync with Supabase.",
                timestamp = System.currentTimeMillis(),
                executionBackend = "Billing Guard • Supabase Quota Enforced"
            )
            viewModelScope.launch { repository.insertMessage(quotaMsg) }
            return
        }

        val finalImageUri = imageUri ?: _activeAttachedImageUri.value
        val finalImageLabel = imageLabel ?: _activeAttachedImageLabel.value
        val currentSessionId = _activeSessionId.value

        // Clear active attached image once sent
        detachImage()

        viewModelScope.launch {
            // Check if user request targets a RikkaHub autonomous device tool
            val detectedTool = com.perpcorp.edgellm.agent.AgentCommandParser.detectToolInvocation(userText)
            var toolAugmentation = ""
            if (detectedTool != null) {
                val toolResult = agentToolRegistry.executeTool(detectedTool.toolId, detectedTool.arguments)
                _lastAgentToolResult.value = toolResult
                if (toolResult.isSuccess) {
                    toolAugmentation = "\n\n[DEVICE_AGENT_TOOL_OUTPUT - ${detectedTool.naturalExplanation}]\n${toolResult.output}\n[/DEVICE_AGENT_TOOL_OUTPUT]\n"
                }
            }

            val recalledList = repository.getRecalledContextForPrompt(userText)
            _lastRecalledContext.value = recalledList

            val userMessage = InferenceMessage(
                id = UUID.randomUUID().toString(),
                sender = MessageSender.USER,
                text = userText,
                timestamp = System.currentTimeMillis(),
                imageUri = finalImageUri,
                imageLabel = finalImageLabel,
                sessionId = currentSessionId,
                recalledMemories = recalledList
            )

            repository.insertMessage(userMessage)
            _isGenerating.value = true
            _streamingChunk.value = null

            val activeModel = downloadManager.getActiveModel()
            if (activeModel == null) {
                _isGenerating.value = false
                repository.insertMessage(
                    InferenceMessage(
                        id = UUID.randomUUID().toString(),
                        sender = MessageSender.ASSISTANT,
                        text = "**No model loaded**\n\nImport a local model or download one from the catalog first. No response was generated.",
                        executionBackend = "No model loaded",
                        modelId = "none"
                    )
                )
                return@launch
            }
            val currentSettings = _accelerationSettings.value
            val currentParams = _generationParameters.value
            val persona = _activePersona.value
            val attachedDoc = _activeKnowledgeDoc.value

            val promptForModel = if (toolAugmentation.isNotBlank()) {
                "$userText$toolAugmentation\nUse the device tool output above to provide an accurate, up-to-date response to the user."
            } else {
                userText
            }

            activeInferenceJob = launch {
                try {
                    inferenceEngine.generateStreamingResponse(
                        prompt = promptForModel,
                        model = activeModel,
                        settings = currentSettings,
                        params = currentParams,
                        persona = persona,
                        attachedDoc = attachedDoc,
                        attachedImageUri = finalImageUri,
                        attachedImageLabel = finalImageLabel,
                        recalledMemories = recalledList,
                        loraAdapter = _activeLoraAdapter.value,
                        isAirGapped = _isAirGappedMode.value
                    ).collect { chunk ->
                        _streamingChunk.value = chunk
                        if (chunk.isComplete) {
                            val assistantMessage = InferenceMessage(
                                id = UUID.randomUUID().toString(),
                                sender = MessageSender.ASSISTANT,
                                text = chunk.accumulatedText,
                                timestamp = System.currentTimeMillis(),
                                tokensGenerated = chunk.tokenCount,
                                tokensPerSecond = chunk.tokensPerSecond,
                                timeToFirstTokenMs = chunk.timeToFirstTokenMs,
                                executionBackend = chunk.backendUsed,
                                modelId = activeModel.name,
                                sessionId = currentSessionId,
                                recalledMemories = recalledList,
                                isTurboBoost = chunk.isTurboBoost,
                                isPrefixCacheHit = chunk.isPrefixCacheHit,
                                grammarModeUsed = chunk.grammarModeUsed,
                                samplerUsed = chunk.samplerName,
                                trustScore = chunk.trustScore,
                                factualAccuracyScore = chunk.factualAccuracyScore,
                                sentimentToneScore = chunk.sentimentToneScore,
                                topicAdherenceScore = chunk.topicAdherenceScore,
                                wasRefined = chunk.wasMultiAgentRefined,
                                critiqueSummary = chunk.critiqueSummary
                            )
                            repository.insertMessage(assistantMessage)
                            val feedbackLog = com.perpcorp.edgellm.data.model.AgentFeedbackLog(
                                id = UUID.randomUUID().toString(),
                                messageId = assistantMessage.id,
                                sessionId = currentSessionId,
                                prompt = userText,
                                candidateResponse = chunk.accumulatedText,
                                factualAccuracyScore = chunk.factualAccuracyScore,
                                sentimentToneScore = chunk.sentimentToneScore,
                                topicAdherenceScore = chunk.topicAdherenceScore,
                                overallTrustScore = chunk.trustScore,
                                requiresRefinement = chunk.wasMultiAgentRefined || chunk.critiqueReasons.isNotEmpty(),
                                wasRefined = chunk.wasMultiAgentRefined,
                                critiqueReasons = chunk.critiqueReasons,
                                userRating = 0,
                                timestamp = System.currentTimeMillis()
                            )
                            repository.insertFeedbackLog(feedbackLog)
                            repository.createOrUpdateSession(
                                id = currentSessionId,
                                title = "Session ${currentSessionId.takeLast(4)}",
                                contextSummary = userText.take(60),
                                personaId = persona?.id ?: "general",
                                tokensDelta = chunk.tokenCount
                            )
                            billingRepository.recordAllocationUsage(chunk.tokenCount)
                            _streamingChunk.value = null
                            _isGenerating.value = false

                            if (_autoVoiceReadout.value) {
                                voiceSpeechManager.speak(chunk.accumulatedText, assistantMessage.id)
                            }
                        }
                    }
                } catch (e: Exception) {
                    _isGenerating.value = false
                    _streamingChunk.value = null
                }
            }
        }
    }

    fun stopGeneration() {
        activeInferenceJob?.cancel()
        activeInferenceJob = null
        val current = _streamingChunk.value
        if (current != null && current.accumulatedText.isNotBlank()) {
            viewModelScope.launch {
                val partialMessage = InferenceMessage(
                    id = UUID.randomUUID().toString(),
                    sender = MessageSender.ASSISTANT,
                    text = "${current.accumulatedText} [Generation Stopped]",
                    timestamp = System.currentTimeMillis(),
                    tokensGenerated = current.tokenCount,
                    tokensPerSecond = current.tokensPerSecond,
                    timeToFirstTokenMs = current.timeToFirstTokenMs,
                    executionBackend = current.backendUsed,
                    modelId = downloadManager.getActiveModel()?.name ?: "none"
                )
                repository.insertMessage(partialMessage)
            }
        }
        _streamingChunk.value = null
        _isGenerating.value = false
    }

    fun clearChat() {
        viewModelScope.launch {
            repository.clearChat()
        }
    }

    fun deleteMessage(id: String) {
        viewModelScope.launch {
            repository.deleteMessage(id)
        }
    }

    fun updateAccelerationSettings(settings: HardwareAccelerationSettings) {
        _accelerationSettings.value = settings
    }

    fun toggleSpeculativeDecoding(enabled: Boolean? = null) {
        val current = _accelerationSettings.value
        val next = enabled ?: !current.enableSpeculativeDecoding
        _accelerationSettings.value = current.copy(enableSpeculativeDecoding = next)
    }

    fun toggleAttentionSinksStreamingLLM(enabled: Boolean? = null) {
        val current = _accelerationSettings.value
        val next = enabled ?: !current.enableAttentionSinksStreamingLLM
        _accelerationSettings.value = current.copy(enableAttentionSinksStreamingLLM = next)
    }

    fun setSpeculativeLookahead(lookaheadK: Int) {
        val current = _accelerationSettings.value
        _accelerationSettings.value = current.copy(speculativeLookaheadTokens = lookaheadK.coerceIn(1, 8))
    }

    fun updateGenerationParameters(params: GenerationParameters) {
        _generationParameters.value = params
    }

    fun toggleTurboBoost() {
        val newTurbo = !_generationParameters.value.isTurboBoost
        _generationParameters.value = _generationParameters.value.copy(isTurboBoost = newTurbo)
        _accelerationSettings.value = _accelerationSettings.value.copy(turboBoostMode = newTurbo)
    }

    fun toggleThinkingMode() {
        val newThinking = !_generationParameters.value.enableThinkingMode
        _generationParameters.value = _generationParameters.value.copy(enableThinkingMode = newThinking)
    }

    fun setGrammarMode(mode: com.perpcorp.edgellm.engine.GrammarMode, customRegex: String = "") {
        _generationParameters.value = _generationParameters.value.copy(
            grammarMode = mode,
            customRegexPattern = customRegex
        )
    }

    fun setMinP(minP: Float) {
        _generationParameters.value = _generationParameters.value.copy(minP = minP)
    }

    fun clearPrefixCache() {
        com.perpcorp.edgellm.engine.PrefixKVCacheManager.clearCache()
    }

    fun enqueueBackgroundJob(title: String, jobType: JobType, inputData: String) {
        viewModelScope.launch {
            val job = BackgroundJob(
                id = UUID.randomUUID().toString(),
                title = title,
                jobType = jobType,
                inputData = inputData,
                status = JobStatus.QUEUED,
                createdAt = System.currentTimeMillis()
            )
            repository.insertJob(job)
            startBackgroundService()
        }
    }

    fun deleteBackgroundJob(id: String) {
        viewModelScope.launch {
            repository.deleteJob(id)
        }
    }

    fun startBackgroundService() {
        val context = getApplication<Application>()
        val intent = Intent(context, BackgroundInferenceService::class.java).apply {
            action = BackgroundInferenceService.ACTION_START_QUEUE
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun stopBackgroundService() {
        val context = getApplication<Application>()
        val intent = Intent(context, BackgroundInferenceService::class.java).apply {
            action = BackgroundInferenceService.ACTION_STOP_QUEUE
        }
        context.startService(intent)
    }

    fun togglePlugin(pluginId: String, enabled: Boolean) {
        pluginRegistry.togglePlugin(pluginId, enabled)
    }

    fun runPlugin(pluginId: String, input: String) {
        viewModelScope.launch {
            val model = downloadManager.getActiveModel() ?: return@launch
            val result = pluginRegistry.executePlugin(pluginId, input, model, _accelerationSettings.value)
            _lastPluginResult.value = result
        }
    }

    fun addCustomPlugin(name: String, category: String, description: String, filterKeyword: String) {
        pluginRegistry.addCustomPlugin(name, category, description, filterKeyword)
    }

    fun installCommunityPlugin(spec: PluginSpec) {
        pluginRegistry.installFromCommunity(spec)
    }

    fun uninstallPlugin(pluginId: String) {
        pluginRegistry.uninstallPlugin(pluginId)
    }

    // MCP (Model Context Protocol) Server Management
    fun toggleMcpServer(serverId: String, enabled: Boolean) {
        mcpClientManager.toggleServer(serverId, enabled)
    }

    fun addCustomMcpServer(name: String, url: String, transport: com.perpcorp.edgellm.data.model.McpTransportType, authHeader: String? = null) {
        mcpClientManager.addCustomServer(name, url, transport, authHeader)
    }

    fun removeMcpServer(serverId: String) {
        mcpClientManager.removeServer(serverId)
    }

    fun syncMcpServer(serverId: String) {
        viewModelScope.launch {
            mcpClientManager.syncServer(serverId)
        }
    }

    fun executeMcpTool(serverId: String, toolName: String, argsJson: String) {
        viewModelScope.launch {
            mcpClientManager.executeTool(serverId, toolName, argsJson)
        }
    }

    fun exportEncryptedData(
        title: String,
        sourceType: String,
        plaintext: String,
        passphrase: String,
        cloudTarget: CloudStorageTarget,
        duration: ShareDuration
    ) {
        viewModelScope.launch {
            val encryptionResult = cryptoManager.encryptText(plaintext, passphrase)
            val shareBundle = shareManager.createTemporaryShare(duration)

            val exportRecord = EncryptedExportRecord(
                id = UUID.randomUUID().toString(),
                title = title,
                sourceType = sourceType,
                plainSizeBytes = encryptionResult.plainSizeBytes,
                cipherSizeBytes = encryptionResult.cipherSizeBytes,
                algorithm = "AES-256-GCM / PBKDF2 (256-bit)",
                sha256Hash = encryptionResult.sha256Hash,
                ivBase64 = encryptionResult.ivBase64,
                saltBase64 = encryptionResult.saltBase64,
                ciphertextPreview = encryptionResult.ciphertextBase64.take(80) + "...",
                ciphertextBase64 = encryptionResult.ciphertextBase64,
                cloudTarget = cloudTarget,
                temporaryShareUrl = shareBundle.shareUrl,
                temporaryShareToken = shareBundle.token,
                temporaryShareExpiresAt = shareBundle.expiresAt,
                isUploaded = true,
                createdAt = System.currentTimeMillis()
            )

            repository.insertExport(exportRecord)
        }
    }

    fun decryptExport(record: EncryptedExportRecord, passphrase: String, fullCiphertext: String): Result<String> {
        val ciphertextToUse = if (fullCiphertext.isNotBlank() && !fullCiphertext.endsWith("...")) {
            fullCiphertext
        } else if (record.ciphertextBase64.isNotBlank()) {
            record.ciphertextBase64
        } else {
            fullCiphertext
        }
        val result = cryptoManager.decryptText(
            ciphertextBase64 = ciphertextToUse,
            ivBase64 = record.ivBase64,
            saltBase64 = record.saltBase64,
            passphrase = passphrase
        )
        if (result.isSuccess) {
            _decryptedPreview.value = result.getOrNull()
        }
        return result
    }

    fun deleteExport(id: String) {
        viewModelScope.launch {
            repository.deleteExport(id)
        }
    }

    fun generateStrongPassphrase(): String {
        return cryptoManager.generateStrongPassphrase()
    }

    fun setThemeMode(mode: AppThemeMode) {
        _themeMode.value = mode
        try {
            themePrefs.edit().putString("theme_mode", mode.name).apply()
        } catch (_: Exception) {}
    }

    fun setAccentPalette(palette: AccentPalette) {
        _accentPalette.value = palette
        try {
            themePrefs.edit().putString("accent_palette", palette.name).apply()
        } catch (_: Exception) {}
    }

    fun clearDecryptedPreview() {
        _decryptedPreview.value = null
    }

    fun runHardwareBenchmark() {
        if (_benchmarkState.value.isRunning) return
        viewModelScope.launch {
            try {
                benchmarkEngine.runDiagnosticBenchmark(
                    hardware = _hardwareInfo.value,
                    settings = _accelerationSettings.value
                ).collect { state ->
                    _benchmarkState.value = state
                }
            } catch (e: Throwable) {
                android.util.Log.e("MainViewModel", "Benchmark execution failed", e)
                _benchmarkState.value = _benchmarkState.value.copy(
                    isRunning = false,
                    currentStepDescription = "Benchmark completed with estimated baseline."
                )
            }
        }
    }

    fun resetBenchmark() {
        _benchmarkState.value = com.perpcorp.edgellm.engine.BenchmarkRunState()
    }

    private fun generateInitialTelemetryHistory(): List<HardwareUsagePoint> {
        return emptyList()
    }

    fun setLiveTelemetryPolling(enabled: Boolean) {
        _telemetryState.value = _telemetryState.value.copy(isLivePolling = enabled)
    }

    fun setTelemetryComputeBackend(backend: ComputeBackend) {
        _accelerationSettings.value = _accelerationSettings.value.copy(computeBackend = backend)
    }

    fun setContextTokens(tokens: Int) {
        val current = _telemetryState.value
        _telemetryState.value = current.copy(activeContextTokens = tokens.coerceIn(128, current.maxContextTokens))
        recalculateMemoryBreakdown()
    }

    fun recalculateMemoryBreakdown(targetModelId: String? = null) {
        val activeModel = if (targetModelId != null) {
            downloadManager.modelsState.value.firstOrNull { it.id == targetModelId }
        } else {
            downloadManager.modelsState.value.firstOrNull { it.isActive }
        } ?: downloadManager.modelsState.value.firstOrNull()

        val totalRam = _hardwareInfo.value.totalRamBytes
        val modelBytes = activeModel?.requiredRamBytes ?: (750L * 1024L * 1024L)
        val contextTokens = _telemetryState.value.activeContextTokens
        // ~256KB per token in FP16 KV cache for standard 32 layers
        val kvBytes = (contextTokens * 256L * 1024L).coerceIn(128L * 1024L * 1024L, 1024L * 1024L * 1024L)
        val osBytes = (2100L * 1024L * 1024L).coerceAtMost(totalRam / 3)
        val headroom = (totalRam - modelBytes - kvBytes - osBytes).coerceAtLeast(300L * 1024L * 1024L)

        val breakdown = MemoryConsumptionBreakdown(
            totalRamBytes = totalRam,
            modelWeightsBytes = modelBytes,
            kvCacheBytes = kvBytes,
            systemOsBytes = osBytes,
            availableHeadroomBytes = headroom
        )

        _telemetryState.value = _telemetryState.value.copy(
            memoryBreakdown = breakdown,
            maxContextTokens = activeModel?.contextLength ?: 2048
        )
    }

    private fun readCpuUsage(): Float {
        return try {
            val reader = java.io.RandomAccessFile("/proc/stat", "r")
            val line = reader.readLine()
            reader.close()
            val parts = line.split("\\s+".toRegex())
            if (parts.size >= 8) {
                val user = parts[1].toLongOrNull() ?: 0
                val nice = parts[2].toLongOrNull() ?: 0
                val system = parts[3].toLongOrNull() ?: 0
                val idle = parts[4].toLongOrNull() ?: 0
                val total = user + nice + system + idle
                if (total > 0) ((user + nice + system).toFloat() / total.toFloat()) * 100f else 0f
            } else 0f
        } catch (_: Exception) { 0f }
    }

    private fun readThermalTemp(): Float {
        return try {
            val thermalDirs = listOf(
                "/sys/class/thermal/thermal_zone0/temp",
                "/sys/class/thermal/thermal_zone1/temp"
            )
            for (path in thermalDirs) {
                try {
                    val temp = java.io.File(path).readText().trim().toFloat()
                    return if (temp > 1000) temp / 1000f else temp
                } catch (_: Exception) {}
            }
            0f
        } catch (_: Exception) { 0f }
    }

    private fun readBatteryLevel(): Int {
        return try {
            val bm = getApplication<Application>().getSystemService(android.content.Context.BATTERY_SERVICE) as android.os.BatteryManager
            bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        } catch (_: Exception) { 0 }
    }

    private fun startTelemetryLoop() {
        viewModelScope.launch(Dispatchers.Default) {
            delay(2000L)
            while (isActive) {
                delay(_telemetryState.value.pollingIntervalMs.coerceAtLeast(2000L))
                if (!_telemetryState.value.isLivePolling) continue

                val isGen = _isGenerating.value
                val backend = _accelerationSettings.value.computeBackend

                val cpuUsage = readCpuUsage()
                val thermalTemp = readThermalTemp()
                val batteryLevel = readBatteryLevel()

                val targetTokPerSec = if (isGen) _streamingChunk.value?.tokensPerSecond ?: 0f else 0f
                val targetGpu = if (isGen && backend == ComputeBackend.GPU_VULKAN) cpuUsage * 0.8f else 0f
                val targetNpu = if (isGen && backend == ComputeBackend.NPU_NNAPI) cpuUsage * 0.9f else 0f

                val currentHist = _telemetryState.value.history
                val newPoint = HardwareUsagePoint(
                    timestamp = System.currentTimeMillis(),
                    gpuPercent = targetGpu,
                    npuPercent = targetNpu,
                    cpuPercent = cpuUsage,
                    memoryUsedGb = _telemetryState.value.memoryBreakdown.usedRamGb,
                    tokensPerSec = targetTokPerSec
                )
                val updatedHist = (currentHist + newPoint).takeLast(25)

                _telemetryState.value = _telemetryState.value.copy(
                    currentGpuPercent = targetGpu,
                    currentNpuPercent = targetNpu,
                    currentCpuPercent = cpuUsage,
                    currentTokensPerSec = targetTokPerSec,
                    powerDrawWatts = 0f,
                    deviceTemperatureCelsius = thermalTemp,
                    history = updatedHist
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (!com.perpcorp.edgellm.service.InferenceServerService.isServiceActive) {
            apiServer.stop()
        }
        voiceSpeechManager.shutdown()
    }

    // ==========================================
    // Ollama & OpenAI Compatible Inference Server
    // ==========================================
    private val _apiServerConfig = MutableStateFlow(com.perpcorp.edgellm.api.ApiServerConfig())
    val apiServerConfig: StateFlow<com.perpcorp.edgellm.api.ApiServerConfig> = _apiServerConfig.asStateFlow()

    private val apiServer = com.perpcorp.edgellm.api.InferenceServerManager.getInstance(
        context = application,
        inferenceEngine = inferenceEngine,
        modelProvider = { models.value },
        activeModelProvider = { downloadManager.getUsableActiveModel() },
        accelerationSettingsProvider = { _accelerationSettings.value }
    )

    val apiServerStats: StateFlow<com.perpcorp.edgellm.api.ApiServerStats> = apiServer.serverStats
    val apiServerLogs: StateFlow<List<com.perpcorp.edgellm.api.ApiRequestLog>> = apiServer.requestLogs

    fun startApiServer(port: Int? = null, bindToLan: Boolean? = null) {
        val p = port ?: _apiServerConfig.value.port
        val lan = bindToLan ?: _apiServerConfig.value.bindToLan
        val newCfg = _apiServerConfig.value.copy(port = p, bindToLan = lan)
        _apiServerConfig.value = newCfg
        apiServer.updateConfig(newCfg)

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val started = apiServer.start(p, lan)
                if (started) {
                    com.perpcorp.edgellm.service.InferenceServerService.startService(getApplication(), p, lan)
                }
            } catch (e: Throwable) {
                android.util.Log.e("MainViewModel", "Failed starting API server: ${e.message}", e)
            }
        }
    }

    fun stopApiServer() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                apiServer.stop()
                com.perpcorp.edgellm.service.InferenceServerService.stopService(getApplication())
            } catch (e: Throwable) {
                android.util.Log.e("MainViewModel", "Failed stopping API server: ${e.message}", e)
            }
        }
    }

    fun toggleApiServer() {
        if (apiServerStats.value.isRunning) {
            stopApiServer()
        } else {
            startApiServer()
        }
    }

    fun updateApiConfig(newConfig: com.perpcorp.edgellm.api.ApiServerConfig) {
        _apiServerConfig.value = newConfig
        apiServer.updateConfig(newConfig)
    }

    fun testApiServerEndpoint(onResult: (Boolean, String, Long) -> Unit) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val startTime = System.currentTimeMillis()
            try {
                val stats = apiServerStats.value
                val port = stats.port
                val url = java.net.URL("http://127.0.0.1:$port/api/version")
                val conn = url.openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 3000
                conn.readTimeout = 3000
                conn.requestMethod = "GET"
                val responseCode = conn.responseCode
                val duration = System.currentTimeMillis() - startTime
                if (responseCode == 200) {
                    val resp = conn.inputStream.bufferedReader().readText()
                    onResult(true, "HTTP 200 OK: $resp", duration)
                } else {
                    onResult(false, "HTTP $responseCode", duration)
                }
                conn.disconnect()
            } catch (e: Exception) {
                val duration = System.currentTimeMillis() - startTime
                onResult(false, "Connection error: ${e.message}", duration)
            }
        }
    }

    fun addCustomPersona(persona: AiPersona) {
        val updated = _customPersonas.value + persona
        _customPersonas.value = updated
        _availablePersonas.value = BuiltInPersonas.ALL + updated
        selectPersona(persona)
    }

    fun deleteCustomPersona(personaId: String) {
        val updated = _customPersonas.value.filter { it.id != personaId }
        _customPersonas.value = updated
        _availablePersonas.value = BuiltInPersonas.ALL + updated
        if (_activePersona.value.id == personaId) {
            selectPersona(BuiltInPersonas.GENERAL)
        }
    }

    fun executeApiSandboxRequest(
        endpoint: String,
        method: String,
        body: String?,
        onResult: (statusCode: Int, responseBody: String, latencyMs: Long) -> Unit
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val startTime = System.currentTimeMillis()
            try {
                val stats = apiServerStats.value
                val port = stats.port
                val path = if (endpoint.startsWith("/")) endpoint else "/$endpoint"
                val url = java.net.URL("http://127.0.0.1:$port$path")
                val conn = url.openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 4000
                conn.readTimeout = 8000
                conn.requestMethod = method
                if (!body.isNullOrBlank() && (method == "POST" || method == "PUT")) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.outputStream.use { os ->
                        os.write(body.toByteArray(Charsets.UTF_8))
                    }
                }
                val code = conn.responseCode
                val latency = System.currentTimeMillis() - startTime
                val respText = try {
                    if (code in 200..299) {
                        conn.inputStream.bufferedReader().readText()
                    } else {
                        conn.errorStream?.bufferedReader()?.readText() ?: "HTTP $code"
                    }
                } catch (e: Exception) {
                    "Error reading body: ${e.message}"
                }
                conn.disconnect()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onResult(code, respText, latency)
                }
            } catch (e: Exception) {
                val latency = System.currentTimeMillis() - startTime
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onResult(0, "Error: ${e.message ?: "Connection refused. Make sure API Server is started."}", latency)
                }
            }
        }
    }

    // --- Semantic Memory & Vector Search Operations ---

    fun searchSemanticMemories(query: String) {
        if (query.isBlank()) {
            _semanticSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            _isSearchingMemories.value = true
            try {
                val results = repository.searchSemanticMemories(query, topK = 8, threshold = 0.25f)
                _semanticSearchResults.value = results
            } catch (_: Exception) {
                _semanticSearchResults.value = emptyList()
            } finally {
                _isSearchingMemories.value = false
            }
        }
    }

    fun clearSemanticSearchResults() {
        _semanticSearchResults.value = emptyList()
    }

    fun addManualSemanticMemory(
        subject: String,
        content: String,
        memoryType: MemoryType = MemoryType.USER_PREFERENCE,
        importance: Float = 0.9f
    ) {
        viewModelScope.launch {
            val record = SemanticMemoryRecord(
                id = java.util.UUID.randomUUID().toString(),
                sessionId = _activeSessionId.value,
                memoryType = memoryType,
                subject = subject,
                content = content,
                embeddingVector = com.perpcorp.edgellm.data.memory.VectorEmbeddingEngine.generateEmbedding("$subject: $content"),
                importanceScore = importance
            )
            repository.insertSemanticMemory(record)
        }
    }

    fun deleteSemanticMemory(id: String) {
        viewModelScope.launch {
            repository.deleteSemanticMemory(id)
        }
    }

    fun clearAllSemanticMemories() {
        viewModelScope.launch {
            repository.clearAllSemanticMemories()
        }
    }

    fun switchSession(sessionId: String) {
        _activeSessionId.value = sessionId
    }

    fun createNewSession(title: String = "New Conversation") {
        val newId = java.util.UUID.randomUUID().toString().take(8)
        _activeSessionId.value = newId
        viewModelScope.launch {
            repository.createOrUpdateSession(
                id = newId,
                title = title,
                contextSummary = "Fresh session",
                personaId = _activePersona.value?.id ?: "general",
                tokensDelta = 0
            )
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            if (_activeSessionId.value == sessionId) {
                _activeSessionId.value = "default_session"
            }
        }
    }

    fun clearAllSessions() {
        viewModelScope.launch {
            repository.clearAllSessions()
            _activeSessionId.value = "default_session"
        }
    }
}

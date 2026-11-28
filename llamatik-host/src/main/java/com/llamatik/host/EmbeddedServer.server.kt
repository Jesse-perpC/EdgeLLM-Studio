package com.llamatik.host

import com.llamatik.ApprovedDevice
import com.llamatik.DeviceStore
import com.llamatik.LlamatikServerConfig
import com.llamatik.PairingManager
import com.llamatik.ServerFeature
import com.llamatik.installLlamatikServer
import com.llamatik.network.discovery.NodeDiscovery
import com.llamatik.status.ModelRegistry
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Serves this device's already-loaded models to other Llamatik devices over Ktor CIO.
 * The HTTP API comes from the Llamatik-Server library: text generation and embeddings only,
 * admin endpoints disabled, and per-device approval required.
 */
class EmbeddedServer(
    store: HostDeviceStore,
    private val isLocalBusy: () -> Boolean,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val pairing = PairingManager(
        store = object : DeviceStore {
            override fun load() = store.load().map { ApprovedDevice(it.clientId, it.name, it.token, it.lastSeenMillis) }
            override fun save(devices: List<ApprovedDevice>) =
                store.save(devices.map { StoredDevice(it.clientId, it.name, it.token, it.lastSeenMillis) })
        },
    )
    private val serverConfig = LlamatikServerConfigHolder()

    private val _state = MutableStateFlow<EmbeddedServerState>(EmbeddedServerState.Stopped)
    private val engine = MutableStateFlow<io.ktor.server.engine.EmbeddedServer<*, *>?>(null)
    private val advertised = MutableStateFlow(false)

    val isSupported: Boolean = true
    val state: StateFlow<EmbeddedServerState> get() = _state
    val pendingRequests: StateFlow<List<PairingRequestInfo>> = pairing.pending
        .map { list -> list.map { PairingRequestInfo(it.id, it.clientId, it.clientName) } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())
    val devices: StateFlow<List<ApprovedDeviceInfo>> = pairing.devices
        .map { list -> list.map { ApprovedDeviceInfo(it.clientId, it.name, it.lastSeenMillis) } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())
    val activeRequests: StateFlow<Int> get() = serverConfig.metrics.activeRequests
    val totalRequests: StateFlow<Long> get() = serverConfig.metrics.totalRequests

    fun start(config: HostConfig) {
        // Atomic check-and-set so two quick taps cannot start two servers.
        val previous = _state.getAndUpdate {
            if (it is EmbeddedServerState.Starting || it is EmbeddedServerState.Running) it else EmbeddedServerState.Starting
        }
        if (previous is EmbeddedServerState.Starting || previous is EmbeddedServerState.Running) return
        scope.launch {
            @Suppress("TooGenericExceptionCaught")
            try {
                val features = buildSet {
                    if (config.shareText) add(ServerFeature.TEXT)
                    if (config.shareEmbeddings) add(ServerFeature.EMBEDDINGS)
                }
                val libConfig = LlamatikServerConfig(
                    features = features,
                    // Remote devices use what the user loaded; they can't load/unload/reconfigure it.
                    allowAdminEndpoints = false,
                    isBusy = isLocalBusy,
                    pairing = pairing,
                    metrics = serverConfig.metrics,
                )
                val server = embeddedServer(CIO, port = config.port, host = "0.0.0.0") {
                    installLlamatikServer(libConfig)
                }
                server.start(wait = false)
                engine.value = server

                if (config.advertise) {
                    runCatching { NodeDiscovery.startAdvertising(config.port, config.serviceName) }
                        .onSuccess { advertised.value = true }
                }

                _state.value = EmbeddedServerState.Running(config.port, localIpAddresses())
            } catch (e: Exception) {
                _state.value = EmbeddedServerState.Error(e.message ?: "Could not start the server")
            }
        }
    }

    fun stop() {
        val running = engine.getAndUpdate { null }
        if (advertised.getAndUpdate { false }) {
            runCatching { NodeDiscovery.stopAdvertising() }
        }
        if (running == null) {
            _state.value = EmbeddedServerState.Stopped
            return
        }
        scope.launch {
            runCatching { running.stop(gracePeriodMillis = 500, timeoutMillis = 2_000) }
            _state.value = EmbeddedServerState.Stopped
        }
    }

    fun approve(requestId: String) {
        pairing.approve(requestId)
    }

    fun deny(requestId: String) {
        pairing.deny(requestId)
    }

    fun revoke(clientId: String) {
        pairing.revoke(clientId)
    }

    fun setLoadedModels(generation: String?, embedding: String?) {
        if (generation != null) ModelRegistry.setGenerationLoaded(generation) else ModelRegistry.clearGeneration()
        if (embedding != null) ModelRegistry.setEmbeddingLoaded(embedding)
    }
}

/** Keeps the metrics object alive across start/stop so UI collectors never go stale. */
private class LlamatikServerConfigHolder {
    val metrics = com.llamatik.ServerMetrics()
}

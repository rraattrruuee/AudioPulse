package fr.ch720n.pulse.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.util.Log
import fr.ch720n.pulse.device.GenericBluetoothDriver
import fr.ch720n.pulse.device.HeadsetDriver
import fr.ch720n.pulse.device.HeadsetDriverCallbacks
import fr.ch720n.pulse.device.HeadsetProfile
import fr.ch720n.pulse.device.HeadsetProfileRegistry
import fr.ch720n.pulse.device.HeadsetProtocol
import fr.ch720n.pulse.model.AudioPriority
import fr.ch720n.pulse.model.ButtonMapping
import fr.ch720n.pulse.model.ButtonTrigger
import fr.ch720n.pulse.model.ConnectionStatus
import fr.ch720n.pulse.model.DeviceCapabilities
import fr.ch720n.pulse.model.EqPreset
import fr.ch720n.pulse.model.HeadsetState
import fr.ch720n.pulse.model.NcAmbToggleMode
import fr.ch720n.pulse.model.NoiseMode
import fr.ch720n.pulse.model.ProtocolLogEntry
import fr.ch720n.pulse.protocol.TandemV2Protocol
import fr.ch720n.pulse.system.AncTileService
import fr.ch720n.pulse.system.ButtonActionDispatcher
import fr.ch720n.pulse.system.HeadsetNotificationHelper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicLong

/**
 * Singleton multi-headset controller backed by [HeadsetProfileRegistry] and [HeadsetDriver].
 *   - Sony Tandem v2 headsets (WH-CH720N, WH-1000XM5/XM4, WF-1000XM5, WH-CH520, etc.) use RFCOMM Tandem v2.
 *   - All other Bluetooth headsets use [GenericBluetoothDriver] (battery, 2x/3x buttons, Like track, EQ).
 * Shared directly by UI, ForegroundService, Notification actions, Quick Settings Tile, and receivers.
 */
object HeadsetRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val txMutex = Mutex()
    private val logSeq = AtomicLong(1)

    private lateinit var appContext: Context
    private lateinit var prefs: AppPreferences

    private val _state = MutableStateFlow(HeadsetState())
    val state: StateFlow<HeadsetState> = _state.asStateFlow()

    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var outputStream: OutputStream? = null
    @Volatile private var readerJob: Job? = null
    @Volatile private var connectJob: Job? = null
    @Volatile private var txSeq: Byte = 0
    @Volatile private var lastTxTimeMs: Long = 0L
    @Volatile private var lastAppNcTxMs: Long = 0L
    @Volatile private var pendingAck: CompletableDeferred<Byte>? = null
    @Volatile private var activeDriver: HeadsetDriver? = null
    @Volatile private var activeProfile: HeadsetProfile = HeadsetProfileRegistry.SONY_WH_CH720N
    @Volatile private var initialized = false
    private const val TAG = "CH720NPulse"

    private val driverCallbacks = object : HeadsetDriverCallbacks {
        override fun onStatePatch(patch: (HeadsetState) -> HeadsetState) {
            _state.update(patch)
        }
        override fun onLog(direction: String, summary: String, hex: String) {
            addLog(direction, summary, hex)
        }
        override fun onHardwareButton(trigger: ButtonTrigger, source: String) {
            triggerButtonAction(trigger, source)
        }
        override fun onRefreshSurfaces() {
            refreshSystemSurfaces()
        }
    }

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            appContext = context.applicationContext
            prefs = AppPreferences(appContext)
            if (HeadsetProfileRegistry.getDriver(HeadsetProtocol.GENERIC_BLUETOOTH) == null) {
                HeadsetProfileRegistry.registerDriver(GenericBluetoothDriver())
            }
            val paired = runCatching { HeadsetProfileRegistry.findPairedAudioDevices(appContext) }.getOrDefault(emptyList())
            val initialAddr = prefs.preferredHeadsetAddress
            val initialEntry = paired.firstOrNull { it.address.equals(initialAddr, ignoreCase = true) } ?: paired.firstOrNull()
            val initialProfile = initialEntry?.let { HeadsetProfileRegistry.profileById(it.profileId) }
                ?: HeadsetProfileRegistry.SONY_WH_CH720N
            activeProfile = initialProfile
            _state.update {
                it.copy(
                    notificationEnabled = prefs.notificationEnabled,
                    autoConnectEnabled = prefs.autoConnectEnabled,
                    triggerActionOnButtonPress = prefs.triggerActionOnButtonPress,
                    useWaveletEq = prefs.useWaveletEq,
                    ambientLevel = prefs.lastAmbientLevel,
                    focusOnVoice = prefs.lastFocusOnVoice,
                    noiseMode = prefs.lastNoiseMode,
                    deviceAddress = initialAddr,
                    deviceName = initialEntry?.name ?: initialProfile.displayName,
                    activeProfileId = initialProfile.id,
                    activeProtocol = initialProfile.protocol,
                    profileCapabilities = initialProfile.capabilities,
                    pairedHeadsets = paired,
                    mappings = prefs.loadMappings()
                )
            }
            HeadsetNotificationHelper.ensureChannel(appContext)
            initialized = true
        }
    }

    fun getActiveProfile(): HeadsetProfile = activeProfile

    fun refreshPairedHeadsets() {
        if (!initialized) return
        val paired = runCatching { HeadsetProfileRegistry.findPairedAudioDevices(appContext) }.getOrDefault(emptyList())
        _state.update { it.copy(pairedHeadsets = paired) }
    }

    @SuppressLint("MissingPermission")
    fun selectHeadset(address: String) {
        if (!initialized) return
        prefs.preferredHeadsetAddress = address
        prefs.lastDeviceAddress = address
        disconnect()
        val device = HeadsetProfileRegistry.findPreferredDevice(appContext, address)
        if (device != null) {
            connect(deviceOverride = device)
        } else {
            refreshPairedHeadsets()
        }
    }

    @SuppressLint("MissingPermission")
    fun findPairedCh720n(): BluetoothDevice? =
        HeadsetProfileRegistry.findPreferredDevice(appContext, prefs.preferredHeadsetAddress)

    @SuppressLint("MissingPermission")
    fun connect(deviceOverride: BluetoothDevice? = null) {
        if (!initialized) return
        if (_state.value.connectionStatus == ConnectionStatus.CONNECTING ||
            _state.value.connectionStatus == ConnectionStatus.CONNECTED
        ) return

        connectJob?.cancel()
        connectJob = scope.launch {
            refreshPairedHeadsets()
            val target = deviceOverride ?: HeadsetProfileRegistry.findPreferredDevice(
                appContext,
                prefs.preferredHeadsetAddress
            )
            if (target == null) {
                _state.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.DISCONNECTED,
                        lastActionFeedback = "Aucun casque Bluetooth appairé détecté"
                    )
                }
                addLog("SYS", "Aucun casque Bluetooth appairé détecté", "")
                refreshSystemSurfaces()
                return@launch
            }

            val devName = runCatching { target.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: target.address
            val profile = HeadsetProfileRegistry.matchProfile(devName)
            activeProfile = profile
            prefs.lastDeviceAddress = target.address
            prefs.preferredHeadsetAddress = target.address

            // Delegate non-Sony or custom-vendor headsets to their registered HeadsetDriver
            if (profile.protocol != HeadsetProtocol.SONY_TANDEM_V2) {
                val driver = HeadsetProfileRegistry.getDriver(profile.protocol) ?: GenericBluetoothDriver()
                activeDriver = driver
                driver.connect(appContext, target, profile, driverCallbacks)
                return@launch
            }

            // Sony Tandem v2 RFCOMM backend (WH-CH720N, WH-1000XM5/XM4, WF-1000XM5, WH-CH520, etc.)
            activeDriver = null
            _state.update {
                it.copy(
                    connectionStatus = ConnectionStatus.CONNECTING,
                    deviceName = devName,
                    deviceAddress = target.address,
                    activeProfileId = profile.id,
                    activeProtocol = profile.protocol,
                    profileCapabilities = profile.capabilities,
                    isDemoMode = false
                )
            }
            addLog("SYS", "Connexion RFCOMM [${profile.displayName}] vers $devName (${target.address})…", TandemV2Protocol.TANDEM_V2_UUID.toString())
            refreshSystemSurfaces()

            try {
                val bm = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                runCatching { bm.adapter?.cancelDiscovery() }
                val btSocket = target.createRfcommSocketToServiceRecord(TandemV2Protocol.TANDEM_V2_UUID)
                btSocket.connect()
                socket = btSocket
                outputStream = btSocket.outputStream
                txSeq = 0

                _state.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        lastActionFeedback = "Connecté en RFCOMM Tandem v2 (${profile.displayName})"
                    )
                }
                addLog("SYS", "Socket Tandem v2 ouvert", "OK")
                refreshSystemSurfaces()
                startReader(btSocket.inputStream)
                runHandshakeAndProbe()
            } catch (e: IOException) {
                closeSocketQuietly()
                // Graceful fallback: if this Sony device doesn't expose Tandem v2 SPP, attach generic BT driver
                if (profile.id != HeadsetProfileRegistry.SONY_WH_CH720N.id) {
                    val generic = HeadsetProfileRegistry.getDriver(HeadsetProtocol.GENERIC_BLUETOOTH) ?: GenericBluetoothDriver()
                    activeDriver = generic
                    generic.connect(appContext, target, HeadsetProfileRegistry.GENERIC_BLUETOOTH_PROFILE, driverCallbacks)
                } else {
                    _state.update {
                        it.copy(
                            connectionStatus = ConnectionStatus.ERROR,
                            lastActionFeedback = "Échec connexion : ${e.message ?: "casque éteint ?"}"
                        )
                    }
                    addLog("SYS", "Échec RFCOMM : ${e.message}", "")
                    refreshSystemSurfaces()
                }
            } catch (se: SecurityException) {
                closeSocketQuietly()
                _state.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.ERROR,
                        lastActionFeedback = "Permission Bluetooth requise"
                    )
                }
                addLog("SYS", "Permission BLUETOOTH_CONNECT manquante", "")
                refreshSystemSurfaces()
            }
        }
    }

    fun disconnect() {
        connectJob?.cancel()
        readerJob?.cancel()
        val drv = activeDriver
        activeDriver = null
        if (drv != null) {
            drv.disconnect(driverCallbacks)
            return
        }
        closeSocketQuietly()
        _state.update {
            it.copy(
                connectionStatus = ConnectionStatus.DISCONNECTED,
                isDemoMode = false,
                rttMs = null
            )
        }
        addLog("SYS", "Déconnecté manuellement", "")
        refreshSystemSurfaces()
    }

    private fun closeSocketQuietly() {
        runCatching { outputStream?.close() }
        runCatching { socket?.close() }
        outputStream = null
        socket = null
    }

    private fun startReader(input: InputStream) {
        readerJob?.cancel()
        readerJob = scope.launch {
            val parser = TandemV2Protocol.FrameParser()
            val buf = ByteArray(1024)
            try {
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    parser.feed(buf, read) { frame ->
                        handleIncomingFrame(frame)
                    }
                }
            } catch (_: IOException) {
                // Socket closed
            } finally {
                if (!_state.value.isDemoMode) {
                    closeSocketQuietly()
                    _state.update { it.copy(connectionStatus = ConnectionStatus.DISCONNECTED, rttMs = null) }
                    addLog("SYS", "Lien RFCOMM fermé", "")
                    refreshSystemSurfaces()
                }
            }
        }
    }

    private suspend fun runHandshakeAndProbe() {
        sendMdr1(TandemV2Protocol.getProtocolInfo())
        sendMdr1(TandemV2Protocol.getDeviceInfo(TandemV2Protocol.DEVICE_INFO_MODEL_NAME))
        sendMdr1(TandemV2Protocol.getDeviceInfo(TandemV2Protocol.DEVICE_INFO_FW_VERSION))
        sendMdr1(TandemV2Protocol.getSupportFunction())
        sendMdr2(TandemV2Protocol.getSupportFunction())
        delay(120) // Allow CONNECT_RET_SUPPORT_FUNCTION to populate exact ncAsmInquiredType

        sendMdr1(TandemV2Protocol.getBatteryStatus())
        sendMdr1(TandemV2Protocol.getCommonStatus(TandemV2Protocol.COMMON_AUDIO_CODEC))
        sendMdr1(TandemV2Protocol.getCommonStatus(TandemV2Protocol.COMMON_UPSCALING_EFFECT))
        sendMdr1(TandemV2Protocol.getEqParam())
        sendMdr1(TandemV2Protocol.getAudioParam())

        val detected = _state.value.capabilities.ncAsmInquiredType
        if (detected != null) {
            sendMdr1(TandemV2Protocol.getNcAsmCapability(detected))
            sendMdr1(TandemV2Protocol.getNcAsmParam(detected))
        } else {
            // Fallback probe for common WH-CH720N / Sony NCASM types
            listOf(
                TandemV2Protocol.NCASM_MODE_DUAL_ASM_SEAMLESS,       // 0x17 (WH-CH720N!)
                TandemV2Protocol.NCASM_MODE_AUTO_ASM_SEAMLESS,       // 0x15
                TandemV2Protocol.NCASM_NC_MODE_ASM_SEAMLESS,         // 0x14
                TandemV2Protocol.NCASM_MODE_DUAL_SINGLE_ASM_SEAMLESS // 0x16
            ).forEach { t ->
                if (_state.value.capabilities.ncAsmInquiredType == null) {
                    sendMdr1(TandemV2Protocol.getNcAsmParam(t))
                }
            }
        }
        // Read native NC/AMB button cycle (0x30) supported by WH-CH720N (fn 0x69)
        sendMdr1(TandemV2Protocol.getNcAmbToggleParam())
        sendMdr1(TandemV2Protocol.getSystemCapability(TandemV2Protocol.SYSTEM_ASSIGNABLE_SETTINGS))
    }

    fun refreshStatus() {
        if (_state.value.isDemoMode) {
            _state.update { it.copy(rttMs = 14L, lastActionFeedback = "Sonde démo rafraîchie (14 ms)") }
            addLog("SYS", "Simulation sondage Tandem v2", "OK")
            return
        }
        scope.launch {
            if (_state.value.connectionStatus != ConnectionStatus.CONNECTED) {
                connect()
                return@launch
            }
            sendMdr1(TandemV2Protocol.getBatteryStatus())
            sendMdr1(TandemV2Protocol.getCommonStatus(TandemV2Protocol.COMMON_AUDIO_CODEC))
            val ncType = _state.value.capabilities.ncAsmInquiredType ?: TandemV2Protocol.NCASM_MODE_AUTO_ASM_SEAMLESS
            sendMdr1(TandemV2Protocol.getNcAsmParam(ncType))
        }
    }

    fun setNoiseMode(mode: NoiseMode, fromUserUi: Boolean = true) {
        prefs.lastNoiseMode = mode
        _state.update {
            it.copy(
                noiseMode = mode,
                lastActionFeedback = "${mode.label} activé"
            )
        }
        refreshSystemSurfaces()
        if (_state.value.isDemoMode) {
            addLog("TX", "NCASM_SET → ${mode.label} (niv. ${_state.value.ambientLevel})",
                TandemV2Protocol.toHex(
                    TandemV2Protocol.setNcAsmParam(
                        TandemV2Protocol.NCASM_MODE_AUTO_ASM_SEAMLESS,
                        mode,
                        _state.value.ambientLevel,
                        _state.value.focusOnVoice
                    )
                )
            )
            return
        }
        scope.launch {
            if (fromUserUi) lastAppNcTxMs = System.currentTimeMillis()
            val inquiredType = _state.value.capabilities.ncAsmInquiredType
                ?: TandemV2Protocol.NCASM_MODE_DUAL_ASM_SEAMLESS
            sendMdr1(
                TandemV2Protocol.setNcAsmParam(
                    inquiredType,
                    mode,
                    _state.value.ambientLevel,
                    _state.value.focusOnVoice
                )
            )
        }
    }

    fun cycleNoiseMode() {
        val next = when (_state.value.noiseMode) {
            NoiseMode.ANC -> NoiseMode.AMBIENT
            NoiseMode.AMBIENT -> NoiseMode.OFF
            NoiseMode.OFF -> NoiseMode.ANC
        }
        setNoiseMode(next)
    }

    fun setAmbientLevel(level: Int) {
        val clamped = level.coerceIn(0, 20)
        prefs.lastAmbientLevel = clamped
        _state.update { it.copy(ambientLevel = clamped, noiseMode = NoiseMode.AMBIENT) }
        refreshSystemSurfaces()
        if (_state.value.isDemoMode) return
        scope.launch {
            lastAppNcTxMs = System.currentTimeMillis()
            val inquiredType = _state.value.capabilities.ncAsmInquiredType
                ?: TandemV2Protocol.NCASM_MODE_DUAL_ASM_SEAMLESS
            sendMdr1(
                TandemV2Protocol.setNcAsmParam(
                    inquiredType,
                    NoiseMode.AMBIENT,
                    clamped,
                    _state.value.focusOnVoice
                )
            )
        }
    }

    fun setFocusOnVoice(enabled: Boolean) {
        prefs.lastFocusOnVoice = enabled
        _state.update { it.copy(focusOnVoice = enabled) }
        if (_state.value.isDemoMode) return
        if (_state.value.noiseMode == NoiseMode.AMBIENT) {
            scope.launch {
                lastAppNcTxMs = System.currentTimeMillis()
                val inquiredType = _state.value.capabilities.ncAsmInquiredType
                    ?: TandemV2Protocol.NCASM_MODE_DUAL_ASM_SEAMLESS
                sendMdr1(
                    TandemV2Protocol.setNcAsmParam(
                        inquiredType,
                        NoiseMode.AMBIENT,
                        _state.value.ambientLevel,
                        enabled
                    )
                )
            }
        }
    }

    fun setEqPreset(preset: EqPreset) {
        _state.update {
            it.copy(
                eqPreset = preset,
                eqBands = if (preset == EqPreset.CUSTOM) it.eqBands else preset.bands,
                lastActionFeedback = "EQ : ${preset.label}"
            )
        }
        refreshSystemSurfaces()
        if (_state.value.isDemoMode) {
            addLog("TX", "EQ_SET → ${preset.label}", TandemV2Protocol.toHex(TandemV2Protocol.setEqPreset(preset.code)))
            return
        }
        scope.launch {
            if (preset == EqPreset.CUSTOM) {
                sendMdr1(TandemV2Protocol.setCustomEq(_state.value.eqBass, _state.value.eqBands))
            } else {
                sendMdr1(TandemV2Protocol.setEqPreset(preset.code))
            }
        }
    }

    fun setEqBand(index: Int, value: Int) {
        val clamped = value.coerceIn(-10, 10)
        val newBands = _state.value.eqBands.toMutableList().also {
            if (index in it.indices) it[index] = clamped
        }
        _state.update { it.copy(eqPreset = EqPreset.CUSTOM, eqBands = newBands) }
        if (_state.value.isDemoMode) return
        scope.launch {
            sendMdr1(TandemV2Protocol.setCustomEq(_state.value.eqBass, newBands))
        }
    }

    fun setEqBass(value: Int) {
        val clamped = value.coerceIn(-10, 10)
        _state.update { it.copy(eqPreset = EqPreset.CUSTOM, eqBass = clamped) }
        if (_state.value.isDemoMode) return
        scope.launch {
            sendMdr1(TandemV2Protocol.setCustomEq(clamped, _state.value.eqBands))
        }
    }

    fun setAudioPriority(priority: AudioPriority) {
        _state.update {
            it.copy(
                audioPriority = priority,
                lastActionFeedback = "Priorité : ${priority.label}"
            )
        }
        val payload = TandemV2Protocol.setAudioPriority(priority.code)
        if (_state.value.isDemoMode) {
            addLog("TX", "AUDIO_SET → ${priority.label}", TandemV2Protocol.toHex(payload))
            return
        }
        scope.launch { sendMdr1(payload) }
    }

    fun setNcAmbToggleMode(mode: NcAmbToggleMode) {
        _state.update {
            it.copy(
                ncAmbToggleMode = mode,
                lastActionFeedback = "Bouton NC/AMB (firmware) : ${mode.label}"
            )
        }
        val payload = TandemV2Protocol.setNcAmbToggleParam(mode.code)
        if (_state.value.isDemoMode) {
            addLog("TX", "NC_AMB_TOGGLE → ${mode.label}", TandemV2Protocol.toHex(payload))
            return
        }
        scope.launch {
            sendMdr1(payload)
        }
    }

    fun setNotificationEnabled(enabled: Boolean) {
        prefs.notificationEnabled = enabled
        _state.update { it.copy(notificationEnabled = enabled) }
        refreshSystemSurfaces()
    }

    fun setAutoConnectEnabled(enabled: Boolean) {
        prefs.autoConnectEnabled = enabled
        _state.update { it.copy(autoConnectEnabled = enabled) }
    }

    fun setTriggerActionOnButtonPress(enabled: Boolean) {
        prefs.triggerActionOnButtonPress = enabled
        _state.update { it.copy(triggerActionOnButtonPress = enabled) }
    }

    fun setUseWaveletEq(enabled: Boolean) {
        prefs.useWaveletEq = enabled
        _state.update {
            it.copy(
                useWaveletEq = enabled,
                lastActionFeedback = if (enabled) "Égaliseur : Wavelet" else "Égaliseur : WH-CH720N (Tandem v2)"
            )
        }
        refreshSystemSurfaces()
    }

    fun saveMapping(mapping: ButtonMapping) {
        prefs.saveMapping(mapping)
        _state.update {
            it.copy(
                mappings = it.mappings + (mapping.trigger to mapping),
                lastActionFeedback = "${mapping.trigger.title} → ${mapping.targetLabel.ifBlank { mapping.actionType.label }}"
            )
        }
    }

    fun testTrigger(trigger: ButtonTrigger) {
        triggerButtonAction(trigger, "Test")
    }

    fun triggerButtonAction(trigger: ButtonTrigger, source: String) {
        val mapping = _state.value.mappings[trigger] ?: return
        val result = ButtonActionDispatcher.execute(appContext, mapping) { cycleNoiseMode() }
        _state.update { it.copy(lastActionFeedback = "${trigger.title} ($source) → $result") }
        Log.d(TAG, "Trigger ${trigger.name} [$source] -> $result")
        addLog("SYS", "${trigger.title} ($source) : $result", "KEY")
    }

    fun enableDemoMode(enabled: Boolean) {
        if (enabled) {
            _state.update {
                it.copy(
                    isDemoMode = true,
                    connectionStatus = ConnectionStatus.CONNECTED,
                    deviceName = "WH-CH720N",
                    deviceAddress = "00:11:22:33:44:55",
                    batteryPercent = 82,
                    codecLabel = "AAC",
                    upscalingLabel = "DSEE",
                    rttMs = 14L,
                    capabilities = DeviceCapabilities(
                        protocolVersion = "2.0 (simulé)",
                        modelName = "WH-CH720N",
                        firmwareVersion = "1.0.8",
                        ncAsmInquiredType = TandemV2Protocol.NCASM_MODE_AUTO_ASM_SEAMLESS,
                        supportedTable1 = listOf(0x10, 0x20, 0x50, 0x60, 0xE0, 0xF0),
                        supportsLowLatencyProbe = null,
                        supportsEq = true,
                        supportsAssignable = false
                    ),
                    lastActionFeedback = "Mode aperçu actif"
                )
            }
            addLog("SYS", "Mode aperçu activé (sans casque connecté)", "DEMO")
            refreshSystemSurfaces()
        } else {
            disconnect()
        }
    }

    fun clearLogs() {
        _state.update { it.copy(logs = emptyList()) }
    }

    fun reportAutomationEvent(message: String) {
        _state.update { it.copy(lastActionFeedback = message) }
        addLog("SYS", message, "AUTO")
    }

    private suspend fun sendMdr1(payload: ByteArray) =
        sendFrame(TandemV2Protocol.DATA_TYPE_DATA_MDR, payload)

    private suspend fun sendMdr2(payload: ByteArray) =
        sendFrame(TandemV2Protocol.DATA_TYPE_DATA_MDR_NO2, payload)

    private suspend fun sendFrame(dataType: Byte, payload: ByteArray) {
        txMutex.withLock {
            val out = outputStream ?: return
            val seq = txSeq
            val frame = TandemV2Protocol.encodeFrame(dataType, seq, payload)
            val ackDeferred = CompletableDeferred<Byte>()
            pendingAck = ackDeferred
            lastTxTimeMs = System.currentTimeMillis()
            val cmdName = payload.firstOrNull()?.let { TandemV2Protocol.commandName(it) } ?: "?"
            val hex = TandemV2Protocol.toHex(payload)
            Log.d(TAG, "TX seq=$seq dt=0x%02X $cmdName [$hex]".format(dataType))
            runCatching {
                out.write(frame)
                out.flush()
                addLog("TX", "$cmdName (seq=$seq)", hex)
                val acked = withTimeoutOrNull(450L) { ackDeferred.await() }
                if (acked != null) {
                    txSeq = if (seq == 0.toByte()) 1 else 0
                } else {
                    Log.w(TAG, "ACK timeout for $cmdName seq=$seq")
                    txSeq = if (seq == 0.toByte()) 1 else 0
                }
            }.onFailure { e ->
                Log.e(TAG, "TX error: ${e.message}")
                addLog("SYS", "Erreur TX : ${e.message}", "")
                closeSocketQuietly()
                _state.update { it.copy(connectionStatus = ConnectionStatus.DISCONNECTED, rttMs = null) }
                refreshSystemSurfaces()
            }
            pendingAck = null
        }
    }

    private suspend fun sendAck(seqNo: Byte) {
        val out = outputStream ?: return
        runCatching {
            val ackSeq = if (seqNo == 0.toByte()) 1.toByte() else 0.toByte()
            out.write(TandemV2Protocol.encodeAck(ackSeq))
            out.flush()
        }
    }

    private fun handleIncomingFrame(frame: TandemV2Protocol.Frame) {
        val now = System.currentTimeMillis()
        if (frame.dataType == TandemV2Protocol.DATA_TYPE_ACK) {
            pendingAck?.complete(frame.seqNo)
            if (lastTxTimeMs > 0) {
                val rtt = (now - lastTxTimeMs).coerceAtLeast(1L)
                _state.update { it.copy(rttMs = rtt) }
            }
            Log.d(TAG, "RX ACK seq=${frame.seqNo} rtt=${now - lastTxTimeMs}ms")
            return
        }

        // Immediately acknowledge incoming DATA frames per Tandem v2 spec
        scope.launch { sendAck(frame.seqNo) }

        val p = frame.payload
        if (p.isEmpty()) return
        val cmd = p[0]
        val cmdName = TandemV2Protocol.commandName(cmd)
        val hex = TandemV2Protocol.toHex(p)
        Log.d(TAG, "RX seq=${frame.seqNo} dt=0x%02X $cmdName [$hex]".format(frame.dataType))
        addLog("RX", "$cmdName (tbl=${if (frame.dataType == TandemV2Protocol.DATA_TYPE_DATA_MDR_NO2) 2 else 1})", hex)

        if (frame.dataType == TandemV2Protocol.DATA_TYPE_DATA_MDR_NO2) {
            if (cmd == TandemV2Protocol.CMD_CONNECT_RET_SUPPORT_FUNCTION && p.size > 2) {
                val fns = p.copyOfRange(2, p.size).map { it.toInt() and 0xFF }
                _state.update { it.copy(capabilities = it.capabilities.copy(supportedTable2 = fns)) }
            }
            return
        }

        when (cmd) {
            TandemV2Protocol.CMD_CONNECT_RET_PROTOCOL_INFO -> {
                if (p.size >= 4) {
                    val ver = "${p[2].toInt() and 0xFF}.${p[3].toInt() and 0xFF}"
                    _state.update { it.copy(capabilities = it.capabilities.copy(protocolVersion = ver)) }
                }
            }
            TandemV2Protocol.CMD_CONNECT_RET_DEVICE_INFO -> {
                if (p.size >= 3) {
                    val infoType = p[1]
                    val strLen = p[2].toInt() and 0xFF
                    if (p.size >= 3 + strLen) {
                        val str = String(p, 3, strLen, Charsets.UTF_8).trim()
                        if (infoType == TandemV2Protocol.DEVICE_INFO_MODEL_NAME) {
                            _state.update {
                                it.copy(
                                    deviceName = str.ifBlank { it.deviceName },
                                    capabilities = it.capabilities.copy(modelName = str)
                                )
                            }
                        } else if (infoType == TandemV2Protocol.DEVICE_INFO_FW_VERSION) {
                            _state.update {
                                it.copy(capabilities = it.capabilities.copy(firmwareVersion = str))
                            }
                        }
                    }
                }
            }
            TandemV2Protocol.CMD_CONNECT_RET_SUPPORT_FUNCTION -> {
                // Verified from Ltm0/l$b: [0x07, 0x00, count, (fnType, priority)...]
                if (p.size >= 3) {
                    val count = p[2].toInt() and 0xFF
                    val fns = mutableListOf<Int>()
                    var detectedNcAsm: Byte? = null
                    var idx = 3
                    var i = 0
                    while (i < count && idx + 1 < p.size) {
                        val fn = p[idx].toInt() and 0xFF
                        fns += fn
                        if (detectedNcAsm == null) {
                            detectedNcAsm = TandemV2Protocol.ncAsmTypeForFunctionType(fn)
                        }
                        idx += 2
                        i++
                    }
                    Log.d(TAG, "SUPPORT_FN count=$count fns=${fns.joinToString { "0x%02X".format(it) }} ncAsm=${detectedNcAsm?.let { "0x%02X".format(it) }}")
                    _state.update {
                        it.copy(
                            capabilities = it.capabilities.copy(
                                supportedTable1 = fns,
                                ncAsmInquiredType = detectedNcAsm ?: it.capabilities.ncAsmInquiredType
                            )
                        )
                    }
                }
            }
            TandemV2Protocol.CMD_POWER_RET_STATUS, TandemV2Protocol.CMD_POWER_NTFY_STATUS -> {
                if (p.size >= 4 && p[1] == TandemV2Protocol.POWER_BATTERY) {
                    val level = (p[2].toInt() and 0xFF).coerceIn(0, 100)
                    val charging = (p[3].toInt() and 0xFF) == 1
                    _state.update { it.copy(batteryPercent = level, isCharging = charging) }
                    refreshSystemSurfaces()
                }
            }
            TandemV2Protocol.CMD_COMMON_RET_STATUS, TandemV2Protocol.CMD_COMMON_NTFY_STATUS -> {
                if (p.size >= 3 && p[1] == TandemV2Protocol.COMMON_AUDIO_CODEC) {
                    _state.update { it.copy(codecLabel = TandemV2Protocol.codecName(p[2])) }
                } else if (p.size >= 4 && p[1] == TandemV2Protocol.COMMON_UPSCALING_EFFECT) {
                    val active = p[3] == 0x01.toByte()
                    val name = if (active) TandemV2Protocol.upscalingName(p[2]) else "Off"
                    _state.update { it.copy(upscalingLabel = name) }
                }
            }
            TandemV2Protocol.CMD_NCASM_RET_PARAM, TandemV2Protocol.CMD_NCASM_NTFY_PARAM -> {
                parseNcAsmParam(p, isNotify = cmd == TandemV2Protocol.CMD_NCASM_NTFY_PARAM)
            }
            TandemV2Protocol.CMD_AUDIO_RET_PARAM, TandemV2Protocol.CMD_AUDIO_NTFY_PARAM -> {
                if (p.size >= 3 && p[1] == TandemV2Protocol.AUDIO_CONNECTION_MODE) {
                    val pr = AudioPriority.entries.firstOrNull { it.code == p[2] }
                    if (pr != null) _state.update { it.copy(audioPriority = pr) }
                }
            }
            TandemV2Protocol.CMD_SYSTEM_RET_CAPABILITY -> {
                if (p.size >= 3 && p[1] == TandemV2Protocol.SYSTEM_ASSIGNABLE_SETTINGS) {
                    _state.update {
                        it.copy(
                            capabilities = it.capabilities.copy(supportsAssignable = true),
                            profileCapabilities = it.profileCapabilities.copy(supportsNcAmbLongPress = true)
                        )
                    }
                }
            }
        }
    }

    private fun parseNcAsmParam(p: ByteArray, isNotify: Boolean) {
        if (p.size < 3) return
        val type = p[1]

        // Native NC_AMB_TOGGLE (0x30): [cmd, 0x30, Function(0x01..0x04)]
        if (type == TandemV2Protocol.NCASM_AMB_TOGGLE) {
            val fnCode = p[2]
            val parsedToggle = NcAmbToggleMode.entries.firstOrNull { it.code == fnCode }
            if (parsedToggle != null) {
                Log.d(TAG, "NC_AMB_TOGGLE parsed: $parsedToggle (0x%02X)".format(fnCode))
                _state.update { it.copy(ncAmbToggleMode = parsedToggle) }
            }
            return
        }

        if (p.size < 4) return
        val onOff = p[3]
        var mode = _state.value.noiseMode
        var asmLevel = _state.value.ambientLevel
        var voice = _state.value.focusOnVoice

        if (onOff == TandemV2Protocol.ON_OFF_OFF) {
            mode = NoiseMode.OFF
        } else when (type) {
            // 7-byte Dual NC (NO NcValue byte) — Lfn0/f & Lfn0/m
            TandemV2Protocol.NCASM_MODE_DUAL_ASM_SEAMLESS,
            TandemV2Protocol.NCASM_MODE_NCSS_ASM_DUAL -> {
                if (p.size >= 7) {
                    mode = if (p[4] == TandemV2Protocol.MODE_ASM) NoiseMode.AMBIENT else NoiseMode.ANC
                    voice = p[5] == TandemV2Protocol.ASM_VOICE
                    asmLevel = (p[6].toInt() and 0xFF).coerceIn(0, 20)
                }
            }
            // 9-byte Dual NC with Noise Adaptation — Lfn0/g
            TandemV2Protocol.NCASM_MODE_DUAL_ASM_SEAMLESS_NA -> {
                if (p.size >= 9) {
                    mode = if (p[4] == TandemV2Protocol.MODE_ASM) NoiseMode.AMBIENT else NoiseMode.ANC
                    voice = p[5] == TandemV2Protocol.ASM_VOICE
                    asmLevel = (p[6].toInt() and 0xFF).coerceIn(0, 20)
                }
            }
            // 8-byte Auto / Dual-Single NC (includes NcValue byte) — Lfn0/i & Lfn0/h
            TandemV2Protocol.NCASM_MODE_AUTO_ASM_SEAMLESS,
            TandemV2Protocol.NCASM_MODE_DUAL_SINGLE_ASM_SEAMLESS -> {
                if (p.size >= 8) {
                    mode = if (p[4] == TandemV2Protocol.MODE_ASM) NoiseMode.AMBIENT else NoiseMode.ANC
                    voice = p[6] == TandemV2Protocol.ASM_VOICE
                    asmLevel = (p[7].toInt() and 0xFF).coerceIn(0, 20)
                }
            }
            // 7-byte NC mode/on-off + ASM seamless — Lfn0/l & Lfn0/p
            TandemV2Protocol.NCASM_NC_MODE_ASM_SEAMLESS,
            TandemV2Protocol.NCASM_NC_ON_OFF_ASM_SEAMLESS -> {
                if (p.size >= 7) {
                    mode = if (p[4] == TandemV2Protocol.NC_VAL_OFF) NoiseMode.AMBIENT else NoiseMode.ANC
                    voice = p[5] == TandemV2Protocol.ASM_VOICE
                    asmLevel = (p[6].toInt() and 0xFF).coerceIn(0, 20)
                }
            }
            // 7-byte NC mode/on-off + ASM on/off — Lfn0/k & Lfn0/o
            TandemV2Protocol.NCASM_NC_MODE_ASM_ON_OFF,
            TandemV2Protocol.NCASM_NC_ON_OFF_ASM_ON_OFF -> {
                if (p.size >= 7) {
                    mode = if (p[4] == TandemV2Protocol.NC_VAL_OFF) NoiseMode.AMBIENT else NoiseMode.ANC
                    voice = p[5] == TandemV2Protocol.ASM_VOICE
                }
            }
            TandemV2Protocol.NCASM_NC_ON_OFF -> {
                if (p.size >= 5) {
                    mode = if (p[4] == TandemV2Protocol.ON_OFF_ON) NoiseMode.ANC else NoiseMode.OFF
                }
            }
        }
        Log.d(TAG, "NCASM parsed type=0x%02X mode=$mode asm=$asmLevel voice=$voice notify=$isNotify".format(type))

        prefs.lastNoiseMode = mode
        prefs.lastAmbientLevel = asmLevel
        prefs.lastFocusOnVoice = voice

        _state.update {
            it.copy(
                noiseMode = mode,
                ambientLevel = asmLevel,
                focusOnVoice = voice,
                capabilities = it.capabilities.copy(ncAsmInquiredType = type)
            )
        }
        refreshSystemSurfaces()

        // Fire user's mapped Android action ONLY when physical NC/AMB button triggered the change
        val isEchoOfAppCommand = (System.currentTimeMillis() - lastAppNcTxMs) < 1200L
        if (isNotify && !isEchoOfAppCommand && _state.value.triggerActionOnButtonPress) {
            val mapping = _state.value.mappings[ButtonTrigger.NC_AMB_PRESS]
            if (mapping != null && mapping.actionType != fr.ch720n.pulse.model.AndroidActionType.NONE) {
                val feedback = ButtonActionDispatcher.execute(appContext, mapping) { cycleNoiseMode() }
                _state.update { it.copy(lastActionFeedback = "Bouton NC/AMB → $feedback") }
                addLog("SYS", "Action bouton NC/AMB : $feedback", "")
            }
        }
    }

    private fun addLog(dir: String, summary: String, hex: String) {
        val entry = ProtocolLogEntry(
            id = logSeq.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            direction = dir,
            summary = summary,
            hex = hex
        )
        _state.update { st ->
            st.copy(logs = (listOf(entry) + st.logs).take(60))
        }
    }

    private fun refreshSystemSurfaces() {
        if (!initialized) return
        HeadsetNotificationHelper.updateIfActive(appContext, _state.value)
        AncTileService.requestTileUpdate(appContext)
        fr.ch720n.pulse.audio.EmbeddedEqEngine.onHeadsetOutputChanged()
    }
}

package fr.ch720n.pulse.model

import fr.ch720n.pulse.device.HeadsetCapabilitiesSpec
import fr.ch720n.pulse.device.HeadsetProtocol
import fr.ch720n.pulse.device.PairedHeadsetInfo

enum class ConnectionStatus(val label: String) {
    DISCONNECTED("Tandem v2 • Déconnecté"),
    CONNECTING("Tandem v2 • Connexion…"),
    CONNECTED("Tandem v2 • Connecté"),
    ERROR("Tandem v2 • Erreur")
}

enum class NoiseMode(val label: String, val shortLabel: String) {
    ANC("Réduction de bruit", "ANC"),
    AMBIENT("Son ambiant", "Amb."),
    OFF("Désactivé", "Off")
}

/**
 * Native Sony firmware cycle for the physical NC/AMB button (NC_AMB_TOGGLE 0x30).
 * Verified from Lfn0/j;->b([B) in com.sony.songpal.mdr v13.4.0.
 */
enum class NcAmbToggleMode(val code: Byte, val label: String, val description: String) {
    NC_ASM_OFF(0x01, "ANC → Ambiant → Off", "Les 3 modes en boucle"),
    NC_ASM(0x02, "ANC ↔ Ambiant", "Saute Désactivé"),
    NC_OFF(0x03, "ANC ↔ Off", "Saute Son ambiant"),
    ASM_OFF(0x04, "Ambiant ↔ Off", "Saute Réduction de bruit")
}

enum class AudioPriority(val code: Byte, val label: String, val subtitle: String) {
    SOUND_QUALITY(0x00, "Qualité sonore", "Privilégie le débit AAC/SBC"),
    CONNECTION_QUALITY(0x01, "Connexion stable", "Anti-coupures en extérieur"),
    LOW_LATENCY_BETA(0x02, "Basse latence (bêta)", "Si supporté par le firmware")
}

enum class EqPreset(val code: Byte, val label: String, val bands: List<Int>) {
    OFF(0x00, "Off", listOf(0, 0, 0, 0, 0)),
    BASS_BOOST(0x16, "Bass Boost", listOf(4, 2, 0, 1, 2)),
    VOCAL(0x14, "Vocal", listOf(-2, 0, 3, 4, 2)),
    BRIGHT(0x10, "Bright", listOf(0, 1, 2, 4, 5)),
    EXCITED(0x11, "Excited", listOf(3, 2, -1, 3, 4)),
    RELAXED(0x13, "Relaxed", listOf(1, 0, -1, -2, -2)),
    CUSTOM(0xA0.toByte(), "Custom", listOf(0, 0, 0, 0, 0))
}

enum class ButtonTrigger(
    val id: String,
    val title: String,
    val description: String
) {
    SINGLE_PLAY(
        id = "single_play",
        title = "Simple appui Lecture (1×)",
        description = "Via PLAY_PAUSE / PLAY / PAUSE"
    ),
    DOUBLE_PLAY(
        id = "double_play",
        title = "Double appui Lecture (2×)",
        description = "Via AVRCP NEXT ou 2× PLAY_PAUSE rapides"
    ),
    TRIPLE_PLAY(
        id = "triple_play",
        title = "Triple appui Lecture (3×)",
        description = "Via AVRCP PREV ou 3× PLAY_PAUSE rapides"
    ),
    NC_AMB_PRESS(
        id = "nc_amb_press",
        title = "Bouton NC/AMB",
        description = "Détecté via notification Tandem v2 (changement de mode)"
    ),
    NC_AMB_LONG_PRESS(
        id = "nc_amb_long_press",
        title = "Appui long NC/AMB",
        description = "Disponible uniquement sur les casques compatibles (0x86)"
    ),
    VOICE_ASSISTANT(
        id = "voice_assistant",
        title = "Appui long Lecture / Assistant vocal",
        description = "Via interception Android VOICE_COMMAND (partagé avec Google Assistant)"
    )
}

enum class AndroidActionType(val id: String, val label: String) {
    NONE("none", "Par défaut (casque)"),
    OPEN_APP("open_app", "Ouvrir une app"),
    FLASHLIGHT("flashlight", "Lampe torche"),
    TOGGLE_DND("dnd", "Ne pas déranger"),
    MEDIA_PLAY_PAUSE("play_pause", "Lecture / Pause"),
    LIKE_TRACK("like_track", "Liker la musique en cours"),
    CYCLE_NOISE_MODE("cycle_anc", "Basculer ANC / Ambiant / Off"),
    TOGGLE_SILENT("silent", "Silence / Normal"),
    CUSTOM_URI("uri", "Raccourci système / Intent")
}

data class ButtonMapping(
    val trigger: ButtonTrigger,
    val actionType: AndroidActionType = AndroidActionType.NONE,
    val targetPackage: String = "",
    val targetLabel: String = "",
    val customUri: String = ""
)

data class ProtocolLogEntry(
    val id: Long,
    val timestampMs: Long,
    val direction: String, // "TX" | "RX" | "SYS"
    val summary: String,
    val hex: String
)

data class DeviceCapabilities(
    val protocolVersion: String = "—",
    val modelName: String = "WH-CH720N",
    val firmwareVersion: String = "—",
    val ncAsmInquiredType: Byte? = null,
    val supportedTable1: List<Int> = emptyList(),
    val supportedTable2: List<Int> = emptyList(),
    val supportsLowLatencyProbe: Boolean? = null,
    val supportsEq: Boolean = true,
    val supportsAssignable: Boolean = false
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String
)

data class HeadsetState(
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val deviceName: String = "WH-CH720N",
    val deviceAddress: String = "",
    val batteryPercent: Int? = null,
    val isCharging: Boolean = false,
    val codecLabel: String = "—",
    val upscalingLabel: String = "—",
    val rttMs: Long? = null,
    val noiseMode: NoiseMode = NoiseMode.ANC,
    val ncAmbToggleMode: NcAmbToggleMode = NcAmbToggleMode.NC_ASM_OFF,
    val ambientLevel: Int = 15, // 0..20
    val focusOnVoice: Boolean = false,
    val eqPreset: EqPreset = EqPreset.OFF,
    val eqBands: List<Int> = listOf(0, 0, 0, 0, 0), // 400, 1k, 2.5k, 6.3k, 16k (-10..+10)
    val eqBass: Int = 0, // Clear Bass (-10..+10)
    val useWaveletEq: Boolean = true,
    val audioPriority: AudioPriority = AudioPriority.SOUND_QUALITY,
    val notificationEnabled: Boolean = true,
    val autoConnectEnabled: Boolean = true,
    val triggerActionOnButtonPress: Boolean = true,
    val capabilities: DeviceCapabilities = DeviceCapabilities(),
    val mappings: Map<ButtonTrigger, ButtonMapping> = ButtonTrigger.entries.associateWith {
        ButtonMapping(it)
    },
    val lastActionFeedback: String? = null,
    val logs: List<ProtocolLogEntry> = emptyList(),
    val isDemoMode: Boolean = false,
    val activeProfileId: String = "sony_wh_ch720n",
    val activeProtocol: HeadsetProtocol = HeadsetProtocol.SONY_TANDEM_V2,
    val profileCapabilities: HeadsetCapabilitiesSpec = HeadsetCapabilitiesSpec(
        supportsAnc = true,
        supportsAmbientLevel = true,
        supportsFocusOnVoice = true,
        supportsNcAmbToggleCycle = true,
        supportsHardwareEq = true,
        supportsAudioPriority = true,
        supportsMultiTap = true,
        supportsLikeTrack = true
    ),
    val pairedHeadsets: List<PairedHeadsetInfo> = emptyList()
)

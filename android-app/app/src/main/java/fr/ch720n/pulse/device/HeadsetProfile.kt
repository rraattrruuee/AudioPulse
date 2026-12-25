package fr.ch720n.pulse.device

/**
 * Transport / vendor protocol family used to communicate with a headset.
 * Add new enum entries here when integrating additional vendors (Bose, Samsung, Sennheiser, etc.).
 */
enum class HeadsetProtocol(val label: String) {
    SONY_TANDEM_V2("Sony Tandem v2 (RFCOMM)"),
    GENERIC_BLUETOOTH("Bluetooth standard (A2DP / AVRCP)")
}

/**
 * Declares which controls are supported by a headset profile.
 * UI screens can inspect these flags to enable/hide vendor-specific controls cleanly.
 */
data class HeadsetCapabilitiesSpec(
    val supportsAnc: Boolean = false,
    val supportsAmbientLevel: Boolean = false,
    val supportsFocusOnVoice: Boolean = false,
    val supportsNcAmbToggleCycle: Boolean = false,
    val supportsNcAmbLongPress: Boolean = false,
    val supportsHardwareEq: Boolean = false,
    val supportsAudioPriority: Boolean = false,
    val supportsMultiTap: Boolean = true,
    val supportsLikeTrack: Boolean = true
)

/**
 * Declarative definition for a supported headset model or family.
 * Adding a new compatible headset only requires adding an entry in [HeadsetProfileRegistry]
 * (or calling [HeadsetProfileRegistry.registerProfile] at runtime).
 */
data class HeadsetProfile(
    val id: String,
    val displayName: String,
    val brand: String,
    val protocol: HeadsetProtocol,
    val matchPatterns: List<String>,
    val capabilities: HeadsetCapabilitiesSpec,
    val defaultAutoEqPresetId: String = "flat",
    val autoEqBandsDb: List<Float>? = null, // 10 bands: 31, 63, 125, 250, 500, 1k, 2k, 4k, 8k, 16k
    val imageResKey: String = "generic" // "wh_ch720n" | "generic"
)

data class PairedHeadsetInfo(
    val name: String,
    val address: String,
    val profileId: String,
    val profileLabel: String,
    val protocol: HeadsetProtocol
)

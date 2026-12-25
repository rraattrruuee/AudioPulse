package fr.ch720n.pulse.device

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Central registry mapping paired Bluetooth devices to [HeadsetProfile] specs
 * and [HeadsetDriver] implementations.
 *
 * To add a new headset model (Sony or another brand):
 *   1. Add a [HeadsetProfile] in [builtInProfiles] or call [registerProfile].
 *   2. If it uses a new vendor protocol, implement [HeadsetDriver] and call [registerDriver].
 */
object HeadsetProfileRegistry {

    val GENERIC_BLUETOOTH_PROFILE = HeadsetProfile(
        id = "generic_bluetooth",
        displayName = "Casque Bluetooth",
        brand = "Générique",
        protocol = HeadsetProtocol.GENERIC_BLUETOOTH,
        matchPatterns = emptyList(),
        capabilities = HeadsetCapabilitiesSpec(
            supportsAnc = false,
            supportsAmbientLevel = false,
            supportsFocusOnVoice = false,
            supportsNcAmbToggleCycle = false,
            supportsHardwareEq = false,
            supportsAudioPriority = false,
            supportsMultiTap = true,
            supportsLikeTrack = true
        ),
        defaultAutoEqPresetId = "flat",
        autoEqBandsDb = null,
        imageResKey = "generic"
    )

    val SONY_WH_CH720N = HeadsetProfile(
        id = "sony_wh_ch720n",
        displayName = "WH-CH720N",
        brand = "Sony",
        protocol = HeadsetProtocol.SONY_TANDEM_V2,
        matchPatterns = listOf("WH-CH720", "CH720N"),
        capabilities = HeadsetCapabilitiesSpec(
            supportsAnc = true,
            supportsAmbientLevel = true,
            supportsFocusOnVoice = true,
            supportsNcAmbToggleCycle = true,
            supportsNcAmbLongPress = false, // Verified: WH-CH720N lacks 0x86 assignable long-press
            supportsHardwareEq = true,
            supportsAudioPriority = true,
            supportsMultiTap = true,
            supportsLikeTrack = true
        ),
        defaultAutoEqPresetId = "autoeq_device",
        autoEqBandsDb = listOf(1.5f, -2.0f, -3.5f, -2.5f, 0.5f, 1.5f, 2.0f, 1.0f, -1.0f, 0.5f),
        imageResKey = "wh_ch720n"
    )

    private val builtInProfiles = listOf(
        SONY_WH_CH720N,
        HeadsetProfile(
            id = "sony_wh_1000xm5",
            displayName = "WH-1000XM5",
            brand = "Sony",
            protocol = HeadsetProtocol.SONY_TANDEM_V2,
            matchPatterns = listOf("WH-1000XM5"),
            capabilities = HeadsetCapabilitiesSpec(
                supportsAnc = true,
                supportsAmbientLevel = true,
                supportsFocusOnVoice = true,
                supportsNcAmbToggleCycle = true,
                supportsNcAmbLongPress = true,
                supportsHardwareEq = true,
                supportsAudioPriority = true
            ),
            defaultAutoEqPresetId = "autoeq_device",
            autoEqBandsDb = listOf(1.0f, -2.5f, -4.0f, -2.0f, 0.5f, 1.5f, 2.5f, 2.0f, 0.5f, -0.5f)
        ),
        HeadsetProfile(
            id = "sony_wh_1000xm4",
            displayName = "WH-1000XM4",
            brand = "Sony",
            protocol = HeadsetProtocol.SONY_TANDEM_V2,
            matchPatterns = listOf("WH-1000XM4"),
            capabilities = HeadsetCapabilitiesSpec(
                supportsAnc = true,
                supportsAmbientLevel = true,
                supportsFocusOnVoice = true,
                supportsNcAmbToggleCycle = true,
                supportsNcAmbLongPress = true,
                supportsHardwareEq = true,
                supportsAudioPriority = true
            ),
            defaultAutoEqPresetId = "autoeq_device",
            autoEqBandsDb = listOf(0.5f, -2.5f, -4.5f, -2.0f, 0.5f, 2.0f, 2.5f, 2.0f, 1.0f, -0.5f)
        ),
        HeadsetProfile(
            id = "sony_wf_1000xm5",
            displayName = "WF-1000XM5",
            brand = "Sony",
            protocol = HeadsetProtocol.SONY_TANDEM_V2,
            matchPatterns = listOf("WF-1000XM5"),
            capabilities = HeadsetCapabilitiesSpec(
                supportsAnc = true,
                supportsAmbientLevel = true,
                supportsFocusOnVoice = true,
                supportsNcAmbToggleCycle = true,
                supportsNcAmbLongPress = true,
                supportsHardwareEq = true,
                supportsAudioPriority = true
            ),
            defaultAutoEqPresetId = "autoeq_device",
            autoEqBandsDb = listOf(0.5f, -1.5f, -2.5f, -1.0f, 0.5f, 1.0f, 2.0f, 2.5f, 1.0f, 0.0f)
        ),
        HeadsetProfile(
            id = "sony_wh_ch520",
            displayName = "WH-CH520",
            brand = "Sony",
            protocol = HeadsetProtocol.SONY_TANDEM_V2,
            matchPatterns = listOf("WH-CH520", "CH520"),
            capabilities = HeadsetCapabilitiesSpec(
                supportsAnc = false,
                supportsAmbientLevel = false,
                supportsFocusOnVoice = false,
                supportsNcAmbToggleCycle = false,
                supportsHardwareEq = true,
                supportsAudioPriority = true
            ),
            defaultAutoEqPresetId = "flat"
        ),
        HeadsetProfile(
            id = "onemore_hq51",
            displayName = "1MORE HQ51",
            brand = "1MORE",
            protocol = HeadsetProtocol.GENERIC_BLUETOOTH,
            matchPatterns = listOf("1MORE HQ51", "HQ51"),
            capabilities = HeadsetCapabilitiesSpec(
                supportsAnc = false,
                supportsAmbientLevel = false,
                supportsFocusOnVoice = false,
                supportsNcAmbToggleCycle = false,
                supportsHardwareEq = false,
                supportsAudioPriority = false,
                supportsMultiTap = true,
                supportsLikeTrack = true
            ),
            defaultAutoEqPresetId = "flat"
        ),
        HeadsetProfile(
            id = "bose_generic",
            displayName = "Casque Bose",
            brand = "Bose",
            protocol = HeadsetProtocol.GENERIC_BLUETOOTH,
            matchPatterns = listOf("Bose", "QuietComfort", "QC45", "QC Ultra"),
            capabilities = HeadsetCapabilitiesSpec(supportsMultiTap = true, supportsLikeTrack = true),
            defaultAutoEqPresetId = "flat"
        ),
        HeadsetProfile(
            id = "sennheiser_generic",
            displayName = "Casque Sennheiser",
            brand = "Sennheiser",
            protocol = HeadsetProtocol.GENERIC_BLUETOOTH,
            matchPatterns = listOf("Sennheiser", "MOMENTUM", "ACCENTUM"),
            capabilities = HeadsetCapabilitiesSpec(supportsMultiTap = true, supportsLikeTrack = true),
            defaultAutoEqPresetId = "flat"
        ),
        HeadsetProfile(
            id = "soundcore_generic",
            displayName = "Casque Soundcore",
            brand = "Soundcore",
            protocol = HeadsetProtocol.GENERIC_BLUETOOTH,
            matchPatterns = listOf("Soundcore", "Anker", "Space Q", "Liberty"),
            capabilities = HeadsetCapabilitiesSpec(supportsMultiTap = true, supportsLikeTrack = true),
            defaultAutoEqPresetId = "flat"
        ),
        HeadsetProfile(
            id = "sony_tandem_generic",
            displayName = "Casque Sony",
            brand = "Sony",
            protocol = HeadsetProtocol.SONY_TANDEM_V2,
            matchPatterns = listOf("Sony", "WH-", "WF-", "LinkBuds", "ULT WEAR", "WI-"),
            capabilities = HeadsetCapabilitiesSpec(
                supportsAnc = true,
                supportsAmbientLevel = true,
                supportsFocusOnVoice = true,
                supportsNcAmbToggleCycle = true,
                supportsHardwareEq = true,
                supportsAudioPriority = true
            ),
            defaultAutoEqPresetId = "flat"
        )
    )

    private val customProfiles = CopyOnWriteArrayList<HeadsetProfile>()
    private val drivers = mutableMapOf<HeadsetProtocol, HeadsetDriver>()

    fun registerProfile(profile: HeadsetProfile) {
        customProfiles.removeAll { it.id == profile.id }
        customProfiles.add(0, profile)
    }

    fun registerDriver(driver: HeadsetDriver) {
        synchronized(drivers) {
            drivers[driver.protocol] = driver
        }
    }

    fun getDriver(protocol: HeadsetProtocol): HeadsetDriver? = synchronized(drivers) {
        drivers[protocol]
    }

    fun allProfiles(): List<HeadsetProfile> = customProfiles + builtInProfiles + GENERIC_BLUETOOTH_PROFILE

    fun profileById(id: String): HeadsetProfile =
        allProfiles().firstOrNull { it.id == id } ?: SONY_WH_CH720N

    fun matchProfile(deviceName: String?): HeadsetProfile {
        val name = deviceName?.trim().orEmpty()
        if (name.isEmpty()) return GENERIC_BLUETOOTH_PROFILE
        return (customProfiles + builtInProfiles).firstOrNull { profile ->
            profile.matchPatterns.any { pat -> name.contains(pat, ignoreCase = true) }
        } ?: GENERIC_BLUETOOTH_PROFILE
    }

    @SuppressLint("MissingPermission")
    fun isAudioHeadset(device: BluetoothDevice): Boolean {
        val major = runCatching { device.bluetoothClass?.majorDeviceClass }.getOrNull()
        if (major == BluetoothClass.Device.Major.AUDIO_VIDEO) return true
        val name = runCatching { device.name }.getOrNull().orEmpty()
        if (name.isBlank()) return false
        return matchProfile(name).protocol != HeadsetProtocol.GENERIC_BLUETOOTH ||
            listOf("pods", "buds", "headphone", "headset", "beats", "bose", "jbl", "sennheiser", "marshall", "anker", "soundcore", "jabra", "momentum")
                .any { name.contains(it, ignoreCase = true) }
    }

    @SuppressLint("MissingPermission")
    fun findPairedAudioDevices(context: Context): List<PairedHeadsetInfo> {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return emptyList()
        val adapter: BluetoothAdapter = bm.adapter ?: return emptyList()
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        return bonded
            .filter { isAudioHeadset(it) }
            .map { dev ->
                val name = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: dev.address
                val profile = matchProfile(name)
                PairedHeadsetInfo(
                    name = name,
                    address = dev.address,
                    profileId = profile.id,
                    profileLabel = if (profile.protocol == HeadsetProtocol.SONY_TANDEM_V2) "${profile.brand} • Tandem v2" else "Bluetooth universel",
                    protocol = profile.protocol
                )
            }
            .sortedWith(
                compareBy<PairedHeadsetInfo> { if (it.protocol == HeadsetProtocol.SONY_TANDEM_V2) 0 else 1 }
                    .thenBy { it.name.lowercase() }
            )
    }

    @SuppressLint("MissingPermission")
    fun findPreferredDevice(context: Context, preferredAddress: String?): BluetoothDevice? {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return null
        val adapter: BluetoothAdapter = bm.adapter ?: return null
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        if (!preferredAddress.isNullOrBlank()) {
            bonded.firstOrNull { it.address.equals(preferredAddress, ignoreCase = true) }?.let { return it }
        }
        return bonded.firstOrNull {
            matchProfile(runCatching { it.name }.getOrNull()).id == SONY_WH_CH720N.id
        } ?: bonded.firstOrNull {
            matchProfile(runCatching { it.name }.getOrNull()).protocol == HeadsetProtocol.SONY_TANDEM_V2
        } ?: bonded.firstOrNull { isAudioHeadset(it) }
    }
}

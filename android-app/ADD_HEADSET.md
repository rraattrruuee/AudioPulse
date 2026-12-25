# Adding a New Headset to AudioPulse

[![English](https://img.shields.io/badge/Language-English-2563EB?style=flat-square)](ADD_HEADSET.md)
[![Français](https://img.shields.io/badge/Langue-Fran%C3%A7ais-1E293B?style=flat-square)](ADD_HEADSET.fr.md)

The multi-headset architecture lives in the `fr.ch720n.pulse.device` package.
The application package ID (`fr.ch720n.pulse`) is intentionally kept so updates preserve existing user settings, automations, and Android permissions.

## 1. Standard Bluetooth Headset (10-band EQ, AutoEq, 1×/2×/3× buttons, Like, automations)

Add a `HeadsetProfile` entry in `HeadsetProfileRegistry.kt`:

```kotlin
HeadsetProfile(
    id = "my_headset",
    displayName = "Model Name",
    brand = "Brand",
    protocol = HeadsetProtocol.GENERIC_BLUETOOTH,
    matchPatterns = listOf("BLUETOOTH_NAME"),
    capabilities = HeadsetCapabilitiesSpec(
        supportsMultiTap = true,
        supportsLikeTrack = true
    ),
    defaultAutoEqPresetId = "flat",
    // Optional: 10-band AutoEq curve (31, 63, 125, 250, 500, 1k, 2k, 4k, 8k, 16k Hz)
    autoEqBandsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    imageResKey = "generic"
)
```

Any unlisted Bluetooth headset is also automatically supported via `GenericBluetoothDriver`
(standard Bluetooth battery reading, 10-band EQ, AutoEq, buttons, Like, and automations).

## 2. Sony Tandem v2 Headset (ANC, ambient sound, NC/AMB cycle, hardware EQ)

Use `protocol = HeadsetProtocol.SONY_TANDEM_V2` with the appropriate flags in
`HeadsetCapabilitiesSpec`. Supported opcodes are auto-probed during the
`CONNECT_RET_SUPPORT_FUNCTION` handshake.

## 3. New Vendor Protocol (Bose, Sennheiser, Samsung, etc.)

1. Add a new entry to `enum class HeadsetProtocol` (`HeadsetProfile.kt`).
2. Implement the `HeadsetDriver` interface (`HeadsetDriver.kt`).
3. Register your driver at startup:
   ```kotlin
   HeadsetProfileRegistry.registerDriver(MyNewDriver())
   ```
4. Add one or more `HeadsetProfile` entries referencing that protocol (built-in or via `HeadsetProfileRegistry.registerProfile(...)`).

# AudioPulse

[![English](https://img.shields.io/badge/Language-English-2563EB?style=flat-square)](README.md)
[![Français](https://img.shields.io/badge/Langue-Fran%C3%A7ais-1E293B?style=flat-square)](README.fr.md)

Ultra-fast, modular Android companion app for Bluetooth headphones (**Sony Tandem v2** and **universal Bluetooth**), built with Kotlin, Jetpack Compose, and Material 3.

> **Disclaimer**: No proprietary Sony APK, binary, firmware, or asset is included in this repository. Tandem v2 protocol frames are independently documented and implemented for personal interoperability.

## Key Features

- **Instant ANC / Ambient / Off control** over RFCOMM Tandem v2 (~50–100 ms latency), dark 2×2 persistent notification, and Android Quick Settings tile.
- **Native NC/AMB button cycle remapping** (`0x30`) on compatible Sony headsets (`ANC → Ambient → Off`, `ANC ↔ Ambient`, `ANC ↔ Off`, `Ambient ↔ Off`).
- **Embedded Wavelet-style 3-layer equalizer** powered by `DynamicsProcessing`:
  1. **AutoEq correction** — independent ON/OFF toggle + `0–150%` intensity slider (Harman target curve per headset profile).
  2. **10-band graphic EQ** — `Flat`, `Bass +`, `Warm`, `Vocal`, `Cinema`, `Custom`.
  3. **DSP Bass Boost** — integrated float-precision low-shelf boost (`31 / 63 / 125 Hz`, up to `+10 dB`) + soft anti-clipping limiter.
  - Per-output routing: **Active headset only**, **Any Bluetooth headset**, or **All audio outputs**.
  - Automatic fallback to the 5-band Android `Equalizer` if `DynamicsProcessing` is unavailable.
- **Button remapping & Android actions**:
  - `1×`, `2×`, `3×` Play/Pause, `NC/AMB button`, and `Long-press Play / Voice Assistant` (shared cleanly with Google Assistant).
  - `NC/AMB long press` shown automatically only on compatible headsets (`0x86`).
  - Actions: open any app (searchable picker with real app icons & categories), **Like current track** (via `PlaybackState.CustomAction`, Android `Rating` API, or media notification action), flashlight, Do Not Disturb, silent mode, cycle ANC, custom URI/Intent.
- **Automations** (zero default rules on fresh install): trigger rules from location, notifications, ringer/DND mode, system events, or external broadcasts (`fr.ch720n.pulse.AUTOMATION`).
- **Extensible multi-headset architecture**: Sony Tandem v2 driver + `GenericBluetoothDriver` for any Bluetooth headphones/earbuds (standard battery level, 10-band EQ, buttons, Like, automations).

## Supported Headsets

| Family | Examples | Protocol | Status |
| --- | --- | --- | --- |
| **Sony WH-CH720N** | `WH-CH720N` (live-tested on FW `1.1.4`) | Tandem v2 (RFCOMM) | **Official** |
| Sony XM / CH | `WH-1000XM5`, `WH-1000XM4`, `WF-1000XM5`, `WH-CH520` | Tandem v2 (RFCOMM) | Beta |
| Generic Sony | `WH-`, `WF-`, `LinkBuds`, `ULT WEAR` | Tandem v2 + universal fallback | Beta |
| Other brands | `1MORE HQ51`, `Bose`, `Sennheiser`, `Soundcore` & any BT headset | Universal Bluetooth (A2DP / AVRCP) | Beta |

To add a new model or vendor protocol, see [android-app/ADD_HEADSET.md](android-app/ADD_HEADSET.md) ([version française](android-app/ADD_HEADSET.fr.md)).

## Known Limitations (Hardware & Android 16)

- On the **Sony WH-CH720N**, the firmware does not expose `ASSIGNABLE_SETTINGS (0x86)`:
  - No programmable long press on the NC/AMB button (the headset only emits `NCASM_NTFY` after already switching modes internally).
  - The Play/Pause button natively emits `1× = PLAY/PAUSE`, `2× = NEXT`, `3× = PREVIOUS` (no hardware `4×`/`5×`).
- On Android 14–16, while a media player is actively outputting audio (e.g. SimpMusic), Android pins `Media button session` to that player, so AVRCP `2×`/`3×` presses on Play/Pause may go directly to the active player. The **NC/AMB** button (RFCOMM) remains intercepted at all times.

## Project Structure

```text
android-app/
├── ADD_HEADSET.md          # Developer guide (EN)
├── ADD_HEADSET.fr.md       # Developer guide (FR)
├── app/
│   ├── build.gradle.kts
│   └── src/main/java/fr/ch720n/pulse/
│       ├── audio/          # EmbeddedEqEngine (3-layer DynamicsProcessing)
│       ├── data/           # HeadsetRepository, AppPreferences, AutomationStore
│       ├── device/         # HeadsetProfile, HeadsetProfileRegistry, HeadsetDriver, GenericBluetoothDriver
│       ├── model/          # State & automation models
│       ├── protocol/       # TandemV2Protocol
│       ├── system/         # ForegroundService, notification, tile, MediaSession, MultiTapDetector, actions
│       └── ui/             # Jetpack Compose Material 3 screens
├── build.gradle.kts
└── settings.gradle.kts
```

*(The package ID `fr.ch720n.pulse` is intentionally kept to preserve Android updates, saved settings, and granted permissions for existing installs.)*

## Build from Source

### Prerequisites
- JDK 17+
- Android SDK (`compileSdk = 36`, `minSdk = 30`, `targetSdk = 36`)
- `ANDROID_HOME` environment variable (or `android-app/local.properties` containing `sdk.dir=/path/to/Android/Sdk`)

### Build Debug APK
```bash
cd android-app
./gradlew assembleDebug
```
Output APK: `android-app/app/build/outputs/apk/debug/app-debug.apk`.

### Install via ADB
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Android Permissions

- `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` (`neverForLocation`): headset discovery and connection.
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`, `POST_NOTIFICATIONS`: low-latency persistent notification.
- `MODIFY_AUDIO_SETTINGS`: embedded `DynamicsProcessing` equalizer attachment.
- `ACCESS_NOTIFICATION_POLICY` (optional): Do Not Disturb & ringer actions/automations.
- `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, `ACCESS_BACKGROUND_LOCATION` (optional): location-based automation rules.
- `NotificationListenerService` (optional): notification triggers, **Like current track** (`MediaSession`), and active player tracking.
- Minimal `AccessibilityService` (`flagRequestFilterKeyEvents`, `canRetrieveWindowContent="false"`) (optional): media key interception without reading any screen content.

## License

Licensed under the [MIT License](LICENSE).

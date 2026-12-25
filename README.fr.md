# AudioPulse

[![English](https://img.shields.io/badge/Language-English-1E293B?style=flat-square)](README.md)
[![Français](https://img.shields.io/badge/Langue-Fran%C3%A7ais-2563EB?style=flat-square)](README.fr.md)

Application Android compagnon ultra-rapide et modulaire pour casques Bluetooth (**Sony Tandem v2** et **Bluetooth universel**), conçue en Kotlin + Jetpack Compose + Material 3.

> **Avertissement** : Aucun fichier APK, binaire, firmware ou ressource propriétaire de Sony n'est inclus dans ce dépôt. Les trames du protocole Tandem v2 sont documentées et implémentées indépendamment à des fins d'interopérabilité personnelle.

## Fonctionnalités principales

- **Contrôle instantané ANC / Son ambiant / Off** via RFCOMM Tandem v2 (latence ~50–100 ms), notification persistante sombre 2×2 et tuile des Paramètres rapides Android.
- **Reprogrammation native du cycle NC/AMB** (`0x30`) sur les casques Sony compatibles (`ANC → Ambiant → Off`, `ANC ↔ Ambiant`, `ANC ↔ Off`, `Ambiant ↔ Off`).
- **Égaliseur intégré style Wavelet (3 couches cumulables)** basé sur `DynamicsProcessing` :
  1. **Correction AutoEq** indépendante (ON/OFF + intensité `0–150 %`, courbe Harman adaptée au profil du casque).
  2. **Égaliseur graphique 10 bandes** (`Neutre`, `Basses +`, `Chaleureux`, `Voix`, `Cinéma`, `Perso`).
  3. **Bass Boost DSP** intégré (`31 / 63 / 125 Hz`, jusqu'à `+10 dB`) + limiteur anti-saturation.
  - Filtrage par sortie audio : **Casque actif uniquement**, **Tout casque Bluetooth** ou **Toutes sorties audio**.
  - Repli automatique vers `Equalizer` système 5 bandes si `DynamicsProcessing` est indisponible.
- **Actions & raccourcis boutons** :
  - `1×`, `2×`, `3×` Lecture/Pause, `Bouton NC/AMB`, `Appui long Lecture / Assistant vocal` (partagé avec Google Assistant).
  - `Appui long NC/AMB` affiché automatiquement uniquement sur les casques compatibles (`0x86`).
  - Actions Android : ouvrir une app (sélecteur avec recherche, icônes réelles et catégories), **Liker la musique en cours** (via `PlaybackState.CustomAction`, `Rating` Android ou action de notification), lampe torche, Ne pas déranger, silence, cycle ANC, URI/Intent personnalisé.
- **Automatisations** (aucune règle par défaut à l'installation) : déclenchement selon localisation, notifications, mode silencieux / Ne pas déranger, événements système ou broadcast externe (`fr.ch720n.pulse.AUTOMATION`).
- **Architecture multi-casque extensible** : pilote Sony Tandem v2 + pilote `GenericBluetoothDriver` compatible avec tout casque/écouteurs Bluetooth (batterie standard, EQ 10 bandes, boutons, Like, automatisations).

## Casques intégrés

| Famille | Exemples | Protocole | Statut |
| --- | --- | --- | --- |
| **Sony WH-CH720N** | `WH-CH720N` (testé en direct sur FW `1.1.4`) | Tandem v2 (RFCOMM) | **Officiel** |
| Sony XM / CH | `WH-1000XM5`, `WH-1000XM4`, `WF-1000XM5`, `WH-CH520` | Tandem v2 (RFCOMM) | Bêta |
| Sony générique | `WH-`, `WF-`, `LinkBuds`, `ULT WEAR` | Tandem v2 + repli universel | Bêta |
| Autres marques | `1MORE HQ51`, `Bose`, `Sennheiser`, `Soundcore` & tout casque BT | Bluetooth universel (A2DP / AVRCP) | Bêta |

Pour ajouter un nouveau modèle ou un nouveau protocole constructeur, consultez [android-app/ADD_HEADSET.fr.md](android-app/ADD_HEADSET.fr.md) ([English version](android-app/ADD_HEADSET.md)).

## Limitations connues (matériel & Android 16)

- Sur le **Sony WH-CH720N**, le firmware n'expose pas `ASSIGNABLE_SETTINGS (0x86)` :
  - Il n'y a pas d'appui long programmable sur le bouton NC/AMB (le casque envoie uniquement `NCASM_NTFY` après avoir changé de mode).
  - Le bouton Lecture/Pause envoie nativement `1× = PLAY/PAUSE`, `2× = NEXT`, `3× = PREVIOUS` (pas de `4×`/`5×` matériel).
- Sur Android 14–16, lorsqu'un lecteur audio diffuse activement (ex. SimpMusic), Android épingle `Media button session` sur ce lecteur ; les raccourcis `2×`/`3×` sur Lecture/Pause peuvent donc être captés directement par ce lecteur pendant la lecture. Le bouton **NC/AMB** (RFCOMM) reste intercepté à tout moment.

## Structure du projet

```text
android-app/
├── ADD_HEADSET.md          # Guide développeur (EN)
├── ADD_HEADSET.fr.md       # Guide développeur (FR)
├── app/
│   ├── build.gradle.kts
│   └── src/main/java/fr/ch720n/pulse/
│       ├── audio/          # EmbeddedEqEngine (DynamicsProcessing 3 couches)
│       ├── data/           # HeadsetRepository, AppPreferences, AutomationStore
│       ├── device/         # HeadsetProfile, HeadsetProfileRegistry, HeadsetDriver, GenericBluetoothDriver
│       ├── model/          # Modèles d'état et d'automatisations
│       ├── protocol/       # TandemV2Protocol
│       ├── system/         # Service, notification, tuile, MediaSession, MultiTapDetector, actions
│       └── ui/             # Écrans Jetpack Compose Material 3
├── build.gradle.kts
└── settings.gradle.kts
```

*(L'identifiant de paquet `fr.ch720n.pulse` est conservé afin de préserver les mises à jour et autorisations Android des installations existantes.)*

## Compiler le projet

### Prérequis
- JDK 17+
- Android SDK (`compileSdk = 36`, `minSdk = 30`, `targetSdk = 36`)
- Variable d'environnement `ANDROID_HOME` (ou fichier `android-app/local.properties` contenant `sdk.dir=/chemin/vers/Android/Sdk`)

### Build debug
```bash
cd android-app
./gradlew assembleDebug
```
L'APK est généré dans `android-app/app/build/outputs/apk/debug/app-debug.apk`.

### Installer via ADB
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Permissions Android utilisées

- `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` (`neverForLocation`) : détection et connexion au casque.
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`, `POST_NOTIFICATIONS` : notification persistante à faible latence.
- `MODIFY_AUDIO_SETTINGS` : attachement de l'égaliseur intégré `DynamicsProcessing`.
- `ACCESS_NOTIFICATION_POLICY` (optionnel) : actions / automatisations Ne pas déranger & mode silencieux.
- `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, `ACCESS_BACKGROUND_LOCATION` (optionnel) : règles d'automatisation par localisation.
- `NotificationListenerService` (optionnel) : automatisations sur notifications, action **Like** (`MediaSession`) et suivi du lecteur actif.
- `AccessibilityService` minimal (`flagRequestFilterKeyEvents`, `canRetrieveWindowContent="false"`) (optionnel) : interception des touches média sans lire aucun contenu d'écran.

## Licence

Distribué sous licence [MIT](LICENSE).

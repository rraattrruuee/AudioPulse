# Ajouter un nouveau casque dans AudioPulse

[![English](https://img.shields.io/badge/Language-English-1E293B?style=flat-square)](ADD_HEADSET.md)
[![Français](https://img.shields.io/badge/Langue-Fran%C3%A7ais-2563EB?style=flat-square)](ADD_HEADSET.fr.md)

L'architecture multi-casque est regroupée dans le paquet `fr.ch720n.pulse.device`.
L'identifiant de paquet (`fr.ch720n.pulse`) est conservé pour ne pas perdre vos réglages,
automatisations ni autorisations Android lors des mises à jour.

## 1. Casque Bluetooth standard (EQ 10 bandes, AutoEq, boutons 1×/2×/3×, Like, automatisations)

Ajoutez simplement une entrée `HeadsetProfile` dans `HeadsetProfileRegistry.kt` :

```kotlin
HeadsetProfile(
    id = "mon_casque",
    displayName = "Nom du modèle",
    brand = "Marque",
    protocol = HeadsetProtocol.GENERIC_BLUETOOTH,
    matchPatterns = listOf("NOM_BLUETOOTH"),
    capabilities = HeadsetCapabilitiesSpec(
        supportsMultiTap = true,
        supportsLikeTrack = true
    ),
    defaultAutoEqPresetId = "flat",
    // Optionnel : courbe AutoEq 10 bandes (31, 63, 125, 250, 500, 1k, 2k, 4k, 8k, 16k Hz)
    autoEqBandsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    imageResKey = "generic"
)
```

Tout casque non listé est aussi automatiquement géré par `GenericBluetoothDriver`
(batterie Bluetooth standard, égaliseur 10 bandes, AutoEq, boutons, Like et automatisations).

## 2. Casque Sony Tandem v2 (ANC, son ambiant, cycle NC/AMB, EQ matériel)

Utilisez `protocol = HeadsetProtocol.SONY_TANDEM_V2` avec les capacités adaptées dans
`HeadsetCapabilitiesSpec`. Les opcodes supportés par le modèle sont détectés automatiquement
pendant le handshake `CONNECT_RET_SUPPORT_FUNCTION`.

## 3. Nouveau protocole constructeur (Bose, Sennheiser, Samsung, etc.)

1. Ajoutez un membre dans `enum class HeadsetProtocol` (`HeadsetProfile.kt`).
2. Implémentez l'interface `HeadsetDriver` (`HeadsetDriver.kt`).
3. Enregistrez votre pilote au démarrage :
   ```kotlin
   HeadsetProfileRegistry.registerDriver(MonNouveauDriver())
   ```
4. Ajoutez un ou plusieurs `HeadsetProfile` pointant vers ce protocole (en dur ou via `HeadsetProfileRegistry.registerProfile(...)`).

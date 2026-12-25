package fr.ch720n.pulse.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Battery5Bar
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.ch720n.pulse.R
import fr.ch720n.pulse.model.AudioPriority
import fr.ch720n.pulse.model.ConnectionStatus
import fr.ch720n.pulse.model.EqPreset
import fr.ch720n.pulse.model.HeadsetState
import fr.ch720n.pulse.model.NoiseMode
import fr.ch720n.pulse.system.WaveletHelper
import fr.ch720n.pulse.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControlsScreen(
    state: HeadsetState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRefresh: () -> Unit,
    onSelectNoiseMode: (NoiseMode) -> Unit,
    onAmbientLevelChange: (Int) -> Unit,
    onFocusVoiceToggle: (Boolean) -> Unit,
    onSelectEqPreset: (EqPreset) -> Unit,
    onSelectAudioPriority: (AudioPriority) -> Unit,
    onNotificationToggle: (Boolean) -> Unit,
    onAutoConnectToggle: (Boolean) -> Unit,
    onToggleDemo: (Boolean) -> Unit,
    onOpenButtonsTab: () -> Unit,
    onSelectHeadset: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = isSystemInDarkTheme()
    val scroll = rememberScrollState()
    var showTilesSheet by remember { mutableStateOf(false) }
    var showConnectionSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Top Header (matches OptionACockpit.html)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = state.deviceName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = "AudioPulse • Cockpit",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(
                status = state.connectionStatus,
                isDemoMode = state.isDemoMode,
                compact = true,
                onClick = { showConnectionSheet = true }
            )
        }

        // 2. Compact 3-Column RFCOMM & Battery Telemetry Strip
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CockpitMetric(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Battery5Bar,
                    label = "Batterie",
                    value = state.batteryPercent?.let { "$it %" } ?: "—",
                    highlight = false
                )
                CockpitMetric(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.GraphicEq,
                    label = "Codec",
                    value = if (state.codecLabel == "—") "—" else "${state.codecLabel} 48k",
                    highlight = false,
                    mono = true
                )
                CockpitMetric(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Bolt,
                    label = "RFCOMM",
                    value = state.rttMs?.let { "$it ms" } ?: "—",
                    highlight = true,
                    mono = true
                )
            }
        }

        // 3. Quick System Shortcuts Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onOpenButtonsTab() },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Remapping boutons",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showTilesSheet = true },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Tuile rapide",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }

        // 4. Centered WH-CH720N Product Showcase Card (real image from Stitch)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.activeProfileId == "sony_wh_ch720n") {
                    Image(
                        painter = painterResource(
                            id = if (isDark) R.drawable.wh_ch720n_headphones_dark
                            else R.drawable.wh_ch720n_headphones
                        ),
                        contentDescription = "Casque sans fil ${state.deviceName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(172.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(156.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = state.deviceName,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(64.dp)
                            )
                            Text(
                                text = state.deviceName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = state.activeProtocol.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        val fw = state.capabilities.firmwareVersion.ifBlank { "—" }
                        Text(
                            text = "FW $fw • RFCOMM",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Tandem v2",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 5. Instant EQ Preset Strip (4 equal-width icon chips)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Égaliseur instantané",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Text(
                    text = if (state.useWaveletEq) {
                        val embedded = fr.ch720n.pulse.audio.EmbeddedEqEngine.state.value
                        if (embedded.autoEqEnabled) "AutoEq + ${embedded.activePreset.label}"
                        else embedded.activePreset.label
                    } else "Profil : ${state.eqPreset.label}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.useWaveletEq) {
                val embeddedEq by fr.ch720n.pulse.audio.EmbeddedEqEngine.state.collectAsState()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EqPresetChip(
                        modifier = Modifier.weight(1f),
                        label = "AutoEq",
                        icon = Icons.Rounded.GraphicEq,
                        selected = embeddedEq.enabled && embeddedEq.autoEqEnabled,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            fr.ch720n.pulse.audio.EmbeddedEqEngine.setEnabled(true)
                            fr.ch720n.pulse.audio.EmbeddedEqEngine.setAutoEqEnabled(!embeddedEq.autoEqEnabled)
                        }
                    )
                    listOf(
                        fr.ch720n.pulse.audio.EmbeddedEqPreset.BASS to "Basses",
                        fr.ch720n.pulse.audio.EmbeddedEqPreset.VOCAL to "Voix",
                        fr.ch720n.pulse.audio.EmbeddedEqPreset.FLAT to "Neutre"
                    ).forEach { (preset, shortLabel) ->
                        EqPresetChip(
                            modifier = Modifier.weight(1f),
                            label = shortLabel,
                            icon = when (preset) {
                                fr.ch720n.pulse.audio.EmbeddedEqPreset.BASS -> Icons.Rounded.Speaker
                                fr.ch720n.pulse.audio.EmbeddedEqPreset.VOCAL -> Icons.Rounded.RecordVoiceOver
                                else -> Icons.Rounded.Block
                            },
                            selected = embeddedEq.enabled && embeddedEq.activePreset == preset,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                fr.ch720n.pulse.audio.EmbeddedEqEngine.setEnabled(true)
                                fr.ch720n.pulse.audio.EmbeddedEqEngine.selectPreset(preset)
                            }
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EqPresetChip(
                        modifier = Modifier.weight(1f),
                        label = "Off",
                        icon = Icons.Rounded.Block,
                        selected = state.eqPreset == EqPreset.OFF,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectEqPreset(EqPreset.OFF)
                        }
                    )
                    EqPresetChip(
                        modifier = Modifier.weight(1f),
                        label = "Bass",
                        icon = Icons.Rounded.Speaker,
                        selected = state.eqPreset == EqPreset.BASS_BOOST,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectEqPreset(EqPreset.BASS_BOOST)
                        }
                    )
                    EqPresetChip(
                        modifier = Modifier.weight(1f),
                        label = "Vocal",
                        icon = Icons.Rounded.RecordVoiceOver,
                        selected = state.eqPreset == EqPreset.VOCAL,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectEqPreset(EqPreset.VOCAL)
                        }
                    )
                    EqPresetChip(
                        modifier = Modifier.weight(1f),
                        label = "Custom",
                        icon = Icons.Rounded.Tune,
                        selected = state.eqPreset == EqPreset.CUSTOM,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectEqPreset(EqPreset.CUSTOM)
                        }
                    )
                }
            }
        }

        // 6. Quick Ambient Level Slider
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Hearing,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Niveau son ambiant",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Text(
                        text = "${state.ambientLevel} / 20",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = state.ambientLevel.toFloat(),
                    onValueChange = { onAmbientLevelChange(it.toInt()) },
                    valueRange = 1f..20f,
                    steps = 18,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                )
            }
        }

        // 7. Large Thumb-Reach Noise Control Buttons (Hero ANC + 2-col Ambient/Off)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val ancActive = state.noiseMode == NoiseMode.ANC
            val ancBg by animateColorAsState(
                if (ancActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                animationSpec = tween(100),
                label = "ancBg"
            )
            val ancFg by animateColorAsState(
                if (ancActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                animationSpec = tween(100),
                label = "ancFg"
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSelectNoiseMode(NoiseMode.ANC)
                    },
                shape = RoundedCornerShape(20.dp),
                color = ancBg
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NoiseControlOff,
                            contentDescription = null,
                            tint = ancFg,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Réduction de bruit",
                            style = MaterialTheme.typography.titleMedium,
                            color = ancFg
                        )
                    }
                    Text(
                        text = if (ancActive) "ACTIF" else "ANC",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium
                        ),
                        color = ancFg.copy(alpha = 0.9f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SecondaryNoiseButton(
                    modifier = Modifier.weight(1f),
                    label = "Son ambiant",
                    icon = Icons.Rounded.Hearing,
                    selected = state.noiseMode == NoiseMode.AMBIENT,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSelectNoiseMode(NoiseMode.AMBIENT)
                    }
                )
                SecondaryNoiseButton(
                    modifier = Modifier.weight(1f),
                    label = "Désactivé",
                    icon = Icons.Rounded.PowerSettingsNew,
                    selected = state.noiseMode == NoiseMode.OFF,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSelectNoiseMode(NoiseMode.OFF)
                    }
                )
            }
        }

        Spacer(Modifier.height(6.dp))
    }

    // Connection / Preview ModalBottomSheet
    if (showConnectionSheet) {
        ModalBottomSheet(
            onDismissRequest = { showConnectionSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Connexion • ${state.deviceName}",
                    style = MaterialTheme.typography.titleMedium
                )
                StatusPill(
                    status = state.connectionStatus,
                    isDemoMode = state.isDemoMode
                )
                Text(
                    text = "${state.activeProtocol.label}${if (state.deviceAddress.isNotBlank()) " • ${state.deviceAddress}" else ""}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state.pairedHeadsets.isNotEmpty()) {
                    Text(
                        text = "Casques Bluetooth appairés",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.pairedHeadsets.forEach { headset ->
                            val selected = headset.address.equals(state.deviceAddress, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSelectHeadset(headset.address)
                                        showConnectionSheet = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Headphones,
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                            else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = headset.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = headset.profileLabel,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (selected) {
                                        Text(
                                            text = "ACTIF",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.connectionStatus == ConnectionStatus.CONNECTED) {
                        OutlinedButton(
                            onClick = {
                                onDisconnect()
                                showConnectionSheet = false
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Déconnecter") }
                    } else {
                        Button(
                            onClick = {
                                onConnect()
                                showConnectionSheet = false
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Connecter") }
                    }
                    OutlinedButton(
                        onClick = {
                            onRefresh()
                            showConnectionSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Actualiser") }
                }
                OutlinedButton(
                    onClick = {
                        onToggleDemo(!state.isDemoMode)
                        showConnectionSheet = false
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.isDemoMode) "Quitter le mode aperçu" else "Activer le mode aperçu (démo)")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Notifications & Tuile Android dark preview sheet (matches NotificationsTuile.html!)
    if (showTilesSheet) {
        val darkBg = Color(0xFF11131A)
        val darkCard = Color(0xFF1D2026)
        val darkTileOff = Color(0xFF272A31)
        val darkPrimary = Color(0xFFADC6FF)
        val darkOnPrimary = Color(0xFF002E69)
        val darkText = Color(0xFFE1E2EB)
        val darkSub = Color(0xFFC2C6D5)
        val darkOutline = Color(0xFF424753)

        ModalBottomSheet(
            onDismissRequest = { showTilesSheet = false },
            containerColor = darkBg,
            contentColor = darkText,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tuile rapide • Paramètres Pixel",
                        style = MaterialTheme.typography.labelSmall,
                        color = darkSub
                    )
                    Text(
                        text = "TileService",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = darkPrimary
                    )
                }

                // 2x2 Quick Settings Tiles
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QsTilePreview(
                            modifier = Modifier.weight(1f),
                            title = "Réduction de bruit",
                            subtitle = state.deviceName,
                            icon = Icons.Rounded.NoiseControlOff,
                            active = state.noiseMode == NoiseMode.ANC,
                            onClick = { onSelectNoiseMode(NoiseMode.ANC) }
                        )
                        QsTilePreview(
                            modifier = Modifier.weight(1f),
                            title = "Son ambiant",
                            subtitle = "Niveau ${state.ambientLevel}",
                            icon = Icons.Rounded.Hearing,
                            active = state.noiseMode == NoiseMode.AMBIENT,
                            onClick = { onSelectNoiseMode(NoiseMode.AMBIENT) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QsTilePreview(
                            modifier = Modifier.weight(1f),
                            title = "Mode jeu",
                            subtitle = "Basse latence",
                            icon = Icons.Rounded.SportsEsports,
                            active = state.audioPriority == AudioPriority.LOW_LATENCY_BETA,
                            secondaryHighlight = true,
                            onClick = {
                                val next = if (state.audioPriority == AudioPriority.LOW_LATENCY_BETA)
                                    AudioPriority.SOUND_QUALITY else AudioPriority.LOW_LATENCY_BETA
                                onSelectAudioPriority(next)
                            }
                        )
                        QsTilePreview(
                            modifier = Modifier.weight(1f),
                            title = "Ne pas déranger",
                            subtitle = "Action rapide",
                            icon = Icons.Rounded.DoNotDisturbOn,
                            active = false,
                            onClick = { showTilesSheet = false; onOpenButtonsTab() }
                        )
                    }
                }

                // Notification permanente card
                Text(
                    text = "Notification permanente (${if (state.notificationEnabled) "Active" else "Désactivée"})",
                    style = MaterialTheme.typography.labelSmall,
                    color = darkSub
                )
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = darkCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, darkOutline, RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(darkPrimary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Headphones,
                                        contentDescription = null,
                                        tint = darkOnPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text("AudioPulse", style = MaterialTheme.typography.labelSmall, color = darkSub)
                            }
                            Text(
                                text = state.rttMs?.let { "RFCOMM $it ms" } ?: "RFCOMM",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = darkPrimary
                            )
                        }
                        Text(
                            text = "${state.deviceName} • ${if (state.connectionStatus == ConnectionStatus.CONNECTED) "Tandem v2 • Connecté" else "Déconnecté"}",
                            style = MaterialTheme.typography.titleMedium,
                            color = darkText
                        )
                        Text(
                            text = "Batterie ${state.batteryPercent?.let { "$it %" } ?: "—"} • ${state.codecLabel} • Actif : ${state.noiseMode.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = darkSub
                        )
                        // 2x2 Notification Action Buttons
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NotifPreviewBtn(
                                modifier = Modifier.weight(1f),
                                label = "ANC",
                                icon = Icons.Rounded.NoiseControlOff,
                                active = state.noiseMode == NoiseMode.ANC,
                                onClick = { onSelectNoiseMode(NoiseMode.ANC) }
                            )
                            NotifPreviewBtn(
                                modifier = Modifier.weight(1f),
                                label = "Ambiant",
                                icon = Icons.Rounded.Hearing,
                                active = state.noiseMode == NoiseMode.AMBIENT,
                                onClick = { onSelectNoiseMode(NoiseMode.AMBIENT) }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NotifPreviewBtn(
                                modifier = Modifier.weight(1f),
                                label = "Off",
                                icon = Icons.Rounded.PowerSettingsNew,
                                active = state.noiseMode == NoiseMode.OFF,
                                onClick = { onSelectNoiseMode(NoiseMode.OFF) }
                            )
                            NotifPreviewBtn(
                                modifier = Modifier.weight(1f),
                                label = "EQ ${state.eqPreset.label}",
                                icon = Icons.Rounded.Equalizer,
                                active = false,
                                onClick = {
                                    val cycle = listOf(EqPreset.OFF, EqPreset.BASS_BOOST, EqPreset.VOCAL, EqPreset.CUSTOM)
                                    val next = cycle[(cycle.indexOf(state.eqPreset) + 1) % cycle.size]
                                    onSelectEqPreset(next)
                                }
                            )
                        }
                    }
                }

                // Toggles for notification & auto-connect
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Notification permanente", color = darkText, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = state.notificationEnabled, onCheckedChange = onNotificationToggle)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Connexion auto Bluetooth", color = darkText, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = state.autoConnectEnabled, onCheckedChange = onAutoConnectToggle)
                }

                Button(
                    onClick = { showTilesSheet = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = darkTileOff,
                        contentColor = darkText
                    ),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Retour à AudioPulse")
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun CockpitMetric(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    highlight: Boolean,
    mono: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = if (mono) FontFamily.Monospace else FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EqPresetChip(
    modifier: Modifier = Modifier,
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.secondaryContainer
    else MaterialTheme.colorScheme.surfaceContainerLow
    val fg = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
    else MaterialTheme.colorScheme.onSurface

    Surface(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (!selected) Modifier.border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(10.dp)
                ) else Modifier
            )
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = bg
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SecondaryNoiseButton(
    modifier: Modifier = Modifier,
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(100),
        label = "secNoiseBg"
    )
    val fg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(100),
        label = "secNoiseFg"
    )

    Surface(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = bg
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QsTilePreview(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    secondaryHighlight: Boolean = false,
    onClick: () -> Unit
) {
    val bg = when {
        active && secondaryHighlight -> Color(0xFF354970)
        active -> Color(0xFFADC6FF)
        else -> Color(0xFF272A31)
    }
    val fg = when {
        active && secondaryHighlight -> Color(0xFFD8E2FF)
        active -> Color(0xFF002E69)
        else -> Color(0xFFE1E2EB)
    }
    Surface(
        modifier = modifier
            .height(72.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = fg.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun NotifPreviewBtn(
    modifier: Modifier = Modifier,
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    val bg = if (active) Color(0xFFADC6FF) else Color(0xFF32353C)
    val fg = if (active) Color(0xFF002E69) else Color(0xFFE1E2EB)
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = bg
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

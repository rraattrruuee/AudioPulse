package fr.ch720n.pulse.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.ch720n.pulse.audio.EmbeddedEqEngine
import fr.ch720n.pulse.audio.EmbeddedEqPreset
import fr.ch720n.pulse.audio.EqTargetMode
import fr.ch720n.pulse.model.AudioPriority
import fr.ch720n.pulse.model.EqPreset
import fr.ch720n.pulse.model.HeadsetState
import fr.ch720n.pulse.ui.components.StatusPill
import fr.ch720n.pulse.ui.theme.PulseColors
import kotlin.math.roundToInt

private val EQ_FREQ_LABELS = listOf("400", "1k", "2.5k", "6.3k", "16k")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioDiagScreen(
    state: HeadsetState,
    onUseWaveletChange: (Boolean) -> Unit,
    onSelectEqPreset: (EqPreset) -> Unit,
    onEqBandChange: (Int, Int) -> Unit,
    onEqBassChange: (Int) -> Unit,
    onAmbientLevelChange: (Int) -> Unit,
    onFocusVoiceToggle: (Boolean) -> Unit,
    onSelectAudioPriority: (AudioPriority) -> Unit,
    onClearLogs: () -> Unit
) {
    val eqState by EmbeddedEqEngine.state.collectAsState()
    var showBassSlider by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top App Bar (matches AudioEqDiagnostic.html)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Audio & Diagnostic",
                    style = MaterialTheme.typography.headlineSmall
                )
                val fw = state.capabilities.firmwareVersion.ifBlank { "—" }
                Text(
                    text = "${state.deviceName} • Firmware v$fw",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(
                status = state.connectionStatus,
                isDemoMode = state.isDemoMode,
                compact = true
            )
        }

        // Section 1: Wavelet Equalizer (primary) + Optional Sony Tandem v2 5-Band EQ
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text("Égaliseur intégré", style = MaterialTheme.typography.titleMedium)
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (eqState.engineActive) PulseColors.SuccessContainer else PulseColors.WarningContainer
                    ) {
                        Text(
                            text = if (eqState.engineActive) "AutoEq actif" else "Inactif",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = if (eqState.engineActive) PulseColors.OnSuccessContainer else PulseColors.OnWarningContainer
                        )
                    }
                }

                // Engine toggle chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.useWaveletEq,
                        onClick = { onUseWaveletChange(true) },
                        label = { Text("AutoEq 10 bandes") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !state.useWaveletEq,
                        onClick = { onUseWaveletChange(false) },
                        label = { Text("EQ casque Sony") },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (state.useWaveletEq) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val activeLayers = buildList {
                                if (eqState.autoEqEnabled) add("AutoEq ${eqState.autoEqStrength}%")
                                add(eqState.activePreset.label)
                                if (eqState.bassBoostStrength > 0) add("Bass +${"%.1f".format(eqState.bassAddedDbAt31Hz)} dB")
                            }.joinToString(" + ")
                            Text(
                                text = activeLayers,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = eqState.engineStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (eqState.readbackSummary.isNotBlank()) {
                                Text(
                                    text = "${eqState.backendName} • ctrl=${if (eqState.hasControl) "OK" else "NON"} • ${eqState.readbackSummary}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    ),
                                    color = if (eqState.hasControl) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Switch(
                            checked = eqState.enabled,
                            onCheckedChange = { EmbeddedEqEngine.setEnabled(it) }
                        )
                    }

                    // Layer 1: Independent AutoEq correction card (can be combined with ANY EQ preset!)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (eqState.autoEqEnabled) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Couche 1 • Correction AutoEq (${eqState.autoEqProfileLabel})",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        "Cumulée avec l'égaliseur 10 bandes ci-dessous",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = eqState.autoEqEnabled,
                                    onCheckedChange = { EmbeddedEqEngine.setAutoEqEnabled(it) }
                                )
                            }
                            if (eqState.autoEqEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Intensité AutoEq", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "${eqState.autoEqStrength} %",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = eqState.autoEqStrength.toFloat(),
                                    onValueChange = { EmbeddedEqEngine.setAutoEqStrength(it.roundToInt()) },
                                    valueRange = 0f..150f
                                )
                            }
                        }
                    }

                    Text(
                        "Couche 2 • Égaliseur 10 bandes (cumulé avec AutoEq)",
                        style = MaterialTheme.typography.labelLarge
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        EmbeddedEqPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = eqState.activePreset == preset,
                                onClick = { EmbeddedEqEngine.selectPreset(preset) },
                                label = { Text(preset.label, style = MaterialTheme.typography.bodySmall) }
                            )
                        }
                    }

                    // 10-band interactive vertical EQ sliders (DynamicsProcessing!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        EmbeddedEqEngine.BAND_LABELS.forEachIndexed { idx, freq ->
                            val bandVal = eqState.bandsDb.getOrElse(idx) { 0f }
                            EqVerticalBarFloat(
                                freqLabel = freq,
                                valueDb = bandVal,
                                onChange = { EmbeddedEqEngine.setBandDb(idx, it) }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.8.dp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Couche 3 • Bass Boost (DSP 31/63/125 Hz)", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${eqState.bassBoostStrength} % (+${"%.1f".format(eqState.bassAddedDbAt31Hz)} dB)",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = eqState.bassBoostStrength.toFloat(),
                        onValueChange = { EmbeddedEqEngine.setBassBoost(it.roundToInt()) },
                        valueRange = 0f..100f
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Activation selon la sortie audio", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Sortie actuelle : ${eqState.activeOutputName} • ${if (eqState.targetOutputActive) "EQ autorisé" else "EQ en veille"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            EqTargetMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = eqState.targetMode == mode,
                                    onClick = { EmbeddedEqEngine.setTargetMode(mode) },
                                    label = { Text(mode.label, style = MaterialTheme.typography.bodySmall) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Limiteur anti-saturation", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = eqState.limiterEnabled,
                            onCheckedChange = { EmbeddedEqEngine.setLimiterEnabled(it) }
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Égaliseur 5 bandes (matériel)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Clear Bass ${if (state.eqBass > 0) "+${state.eqBass}" else "${state.eqBass}"}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showBassSlider = !showBassSlider }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    // 4-column preset strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(EqPreset.OFF, EqPreset.BASS_BOOST, EqPreset.VOCAL, EqPreset.CUSTOM).forEach { preset ->
                            val selected = state.eqPreset == preset
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .then(
                                        if (!selected) Modifier.border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant,
                                            RoundedCornerShape(8.dp)
                                        ) else Modifier
                                    )
                                    .clickable { onSelectEqPreset(preset) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (showBassSlider) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Clear Bass", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${if (state.eqBass > 0) "+" else ""}${state.eqBass} dB",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = state.eqBass.toFloat(),
                                onValueChange = { onEqBassChange(it.roundToInt()) },
                                valueRange = -10f..10f,
                                steps = 19
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        EQ_FREQ_LABELS.forEachIndexed { idx, freq ->
                            val bandVal = state.eqBands.getOrElse(idx) { 0 }
                            EqVerticalBar(
                                freqLabel = freq,
                                value = bandVal,
                                onChange = { onEqBandChange(idx, it) }
                            )
                        }
                    }
                }
            }
        }

        // Section 2: Ambient Sound + Focus on Voice (only shown for headsets supporting ambient control)
        if (state.profileCapabilities.supportsAmbientLevel || state.isDemoMode) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Son ambiant", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${state.ambientLevel} / 20",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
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
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.8.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Focalisation sur la voix", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = state.focusOnVoice, onCheckedChange = onFocusVoiceToggle)
                }
            }
        }
        } // end supportsAmbientLevel

        // Section 3: Audio Priority 3-Column Cards
        if (state.profileCapabilities.supportsAudioPriority || state.isDemoMode) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Priorité audio", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val meta = mapOf(
                    AudioPriority.SOUND_QUALITY to ("AAC 256k"),
                    AudioPriority.CONNECTION_QUALITY to ("Adaptatif"),
                    AudioPriority.LOW_LATENCY_BETA to ("~48 ms")
                )
                AudioPriority.entries.forEach { priority ->
                    val selected = state.audioPriority == priority
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .then(
                                if (!selected) Modifier.border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(14.dp)
                                ) else Modifier
                            )
                            .clickable { onSelectAudioPriority(priority) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = priority.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 14.sp
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 2
                            )
                            Text(
                                text = meta[priority] ?: "",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        } // end supportsAudioPriority

        // Section 4: Dark Inverted Tandem v2 Protocol Capability Log (matches AudioEqDiagnostic.html!)
        val consoleBg = Color(0xFF2E3037)
        val consoleFg = Color(0xFFEFF0F9)
        val consoleAccent = Color(0xFFADC6FF)
        val consoleMuted = Color(0xFFC2C6D5)
        val consoleDivider = Color(0xFF424753)

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = consoleBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Inspecteur Tandem v2 • RFCOMM",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        ),
                        color = consoleAccent
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "FW ${state.capabilities.firmwareVersion}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            ),
                            color = consoleMuted
                        )
                        IconButton(
                            onClick = onClearLogs,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Effacer logs",
                                tint = consoleMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = consoleDivider, thickness = 1.dp)

                val cap = state.capabilities
                val ncHex = cap.ncAsmInquiredType?.let { "0x%02X".format(it) } ?: "auto"
                Text(
                    text = "CAP: NC_AMB[$ncHex] EQ_5B[0x58] PRIO[0xE8] DSEE[${state.upscalingLabel}]",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    ),
                    color = consoleFg
                )

                if (state.logs.isEmpty()) {
                    Text(
                        text = "En attente de trames RFCOMM…",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        ),
                        color = consoleMuted
                    )
                } else {
                    state.logs.take(12).forEach { entry ->
                        val hexPart = if (entry.hex.isNotBlank()) " → ${entry.hex.take(26)}" else ""
                        Text(
                            text = "[${entry.direction}] ${entry.summary}$hexPart",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            ),
                            color = if (entry.direction == "TX") consoleAccent else consoleFg,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun EqVerticalBar(
    freqLabel: String,
    value: Int,
    onChange: (Int) -> Unit
) {
    val frac = ((value + 10).toFloat() / 20f).coerceIn(0.06f, 1f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.width(52.dp)
    ) {
        Text(
            text = if (value > 0) "+$value" else "$value",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp
            ),
            color = MaterialTheme.colorScheme.primary
        )
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(104.dp)
                .pointerInput(freqLabel) {
                    detectTapGestures { offset ->
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val ratio = 1f - (offset.y / h).coerceIn(0f, 1f)
                        onChange((ratio * 20f - 10f).roundToInt().coerceIn(-10, 10))
                    }
                }
                .pointerInput(freqLabel) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val ratio = 1f - (change.position.y / h).coerceIn(0f, 1f)
                        onChange((ratio * 20f - 10f).roundToInt().coerceIn(-10, 10))
                    }
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .width(14.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(frac)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
        Text(
            text = freqLabel,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EqVerticalBarFloat(
    freqLabel: String,
    valueDb: Float,
    onChange: (Float) -> Unit
) {
    val frac = ((valueDb + 12f) / 24f).coerceIn(0.05f, 1f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.width(31.dp)
    ) {
        Text(
            text = if (valueDb > 0f) "+%.0f".format(valueDb) else "%.0f".format(valueDb),
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            ),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .width(28.dp)
                .height(104.dp)
                .pointerInput(freqLabel) {
                    detectTapGestures { offset ->
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val ratio = 1f - (offset.y / h).coerceIn(0f, 1f)
                        onChange((ratio * 24f - 12f).coerceIn(-12f, 12f))
                    }
                }
                .pointerInput(freqLabel) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val ratio = 1f - (change.position.y / h).coerceIn(0f, 1f)
                        onChange((ratio * 24f - 12f).coerceIn(-12f, 12f))
                    }
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(frac)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
        Text(
            text = freqLabel,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

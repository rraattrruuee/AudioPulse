package fr.ch720n.pulse.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.ch720n.pulse.model.AndroidActionType
import fr.ch720n.pulse.model.ButtonMapping
import fr.ch720n.pulse.model.ButtonTrigger
import fr.ch720n.pulse.model.HeadsetState
import fr.ch720n.pulse.model.NcAmbToggleMode
import fr.ch720n.pulse.system.ButtonActionDispatcher
import fr.ch720n.pulse.system.HeadsetMediaSessionManager
import fr.ch720n.pulse.system.MultiTapDetector
import fr.ch720n.pulse.system.PulseMediaKeyService
import fr.ch720n.pulse.ui.components.OpenAppPickerSheet
import fr.ch720n.pulse.ui.components.StatusPill
import fr.ch720n.pulse.ui.theme.PulseColors

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ButtonsScreen(
    state: HeadsetState,
    onSelectNcAmbToggleMode: (NcAmbToggleMode) -> Unit,
    onToggleTriggerEnabled: (Boolean) -> Unit,
    onSaveMapping: (ButtonMapping) -> Unit,
    onTestTrigger: (ButtonTrigger) -> Unit
) {
    val context = LocalContext.current
    var editingTrigger by remember { mutableStateOf<ButtonTrigger?>(null) }
    var appPickerForTrigger by remember { mutableStateOf<ButtonTrigger?>(null) }
    var uriDialogForTrigger by remember { mutableStateOf<ButtonTrigger?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top App Bar (matches BoutonsActions.html)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Boutons & Actions",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "${state.deviceName} • Remapping boutons",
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

        // Native Sony firmware NC/AMB button cycle (only shown when headset supports it)
        if (state.profileCapabilities.supportsNcAmbToggleCycle || state.isDemoMode) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Cycle du bouton physique NC/AMB (firmware)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Enregistré directement dans ${state.deviceName} : fonctionne même hors ligne.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NcAmbToggleMode.entries.forEach { mode ->
                        val selected = state.ncAmbToggleMode == mode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectNcAmbToggleMode(mode) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = mode.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Text(
                                        text = "ACTIF",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        } // end supportsNcAmbToggleCycle

        // Intercept RFCOMM Switch Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Interception RFCOMM directe",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Remplace l'action firmware Sony par vos actions Android.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = state.triggerActionOnButtonPress,
                    onCheckedChange = onToggleTriggerEnabled
                )
            }
        }

        // Accessibility key filter & live multi-tap diagnostic card
        val keyServiceActive = remember(state.lastActionFeedback) {
            PulseMediaKeyService.isEnabled(context)
        }
        val lastKeyInfo by MultiTapDetector.lastEventInfo.collectAsState()
        val activeOtherPlayer = remember(state.lastActionFeedback) {
            HeadsetMediaSessionManager.getActiveOtherPlayerName(context)
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (keyServiceActive) PulseColors.SuccessContainer else PulseColors.WarningContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (keyServiceActive) "✓ Boutons Lecture (1× / 2× / 3×) actifs"
                            else "Activez le service de touches média",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (keyServiceActive) PulseColors.OnSuccessContainer else PulseColors.OnWarningContainer
                        )
                        Text(
                            text = "Gère 1×, 2× (NEXT) & 3× (PREV). L'appui long Lecture est géré par « Appui long Lecture / Assistant vocal ». " +
                                if (activeOtherPlayer != null) "Lecteur actif : $activeOtherPlayer."
                                else "Google Assistant reste par défaut.",
                            style = MaterialTheme.typography.bodySmall,
                            color = (if (keyServiceActive) PulseColors.OnSuccessContainer else PulseColors.OnWarningContainer).copy(alpha = 0.88f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Ouvrir Accessibilité",
                        tint = if (keyServiceActive) PulseColors.OnSuccessContainer else PulseColors.OnWarningContainer,
                        modifier = Modifier.clickable {
                            context.startActivity(
                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    )
                }
                Text(
                    text = "Dernière touche : $lastKeyInfo",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    ),
                    color = (if (keyServiceActive) PulseColors.OnSuccessContainer else PulseColors.OnWarningContainer).copy(alpha = 0.92f)
                )
                OutlinedButton(
                    onClick = { HeadsetMediaSessionManager.reclaimMediaButtonFocus() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (activeOtherPlayer != null) "Prioriser les touches casque (au lieu de $activeOtherPlayer)"
                        else "Tester / Reprendre priorité touches casque",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        // Grouped 4 Headphone Triggers List Card (matches BoutonsActions.html)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Déclencheurs du casque",
                style = MaterialTheme.typography.titleSmall
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    val visibleTriggers = ButtonTrigger.entries.filter { trig ->
                        when (trig) {
                            ButtonTrigger.NC_AMB_PRESS ->
                                state.profileCapabilities.supportsAnc ||
                                    state.profileCapabilities.supportsNcAmbToggleCycle ||
                                    state.isDemoMode
                            ButtonTrigger.NC_AMB_LONG_PRESS ->
                                state.profileCapabilities.supportsNcAmbLongPress || state.isDemoMode
                            else -> true
                        }
                    }
                    visibleTriggers.forEachIndexed { idx, trigger ->
                        val mapping = state.mappings[trigger] ?: ButtonMapping(trigger)
                        val actionSubtitle = when (mapping.actionType) {
                            AndroidActionType.OPEN_APP ->
                                "Ouvrir une app (${mapping.targetLabel.ifBlank { "non choisie" }})"
                            AndroidActionType.CUSTOM_URI ->
                                "Intent (${mapping.customUri.ifBlank { "non défini" }})"
                            else -> mapping.actionType.label
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingTrigger = trigger }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = actionIcon(mapping.actionType),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = trigger.title,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = actionSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Configurer",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (idx < visibleTriggers.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = 0.8.dp
                            )
                        }
                    }
                }
            }
        }

        // Available Android Actions Palette
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Actions Android disponibles",
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    AndroidActionType.OPEN_APP,
                    AndroidActionType.LIKE_TRACK,
                    AndroidActionType.FLASHLIGHT,
                    AndroidActionType.TOGGLE_DND,
                    AndroidActionType.MEDIA_PLAY_PAUSE,
                    AndroidActionType.CUSTOM_URI
                ).forEach { act ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { editingTrigger = ButtonTrigger.NC_AMB_PRESS }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = actionIcon(act),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = act.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        state.lastActionFeedback?.let { feedback ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = feedback,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    // Trigger Configuration ModalBottomSheet
    editingTrigger?.let { trigger ->
        val current = state.mappings[trigger] ?: ButtonMapping(trigger)
        val likeSummary = remember(trigger) { ButtonActionDispatcher.getLikeSupportSummary(context) }
        ModalBottomSheet(
            onDismissRequest = { editingTrigger = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(trigger.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            trigger.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = { onTestTrigger(trigger) }) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tester")
                    }
                }

                Spacer(Modifier.height(4.dp))
                AndroidActionType.entries.forEach { actionType ->
                    val selected = current.actionType == actionType
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                when (actionType) {
                                    AndroidActionType.OPEN_APP -> {
                                        appPickerForTrigger = trigger
                                        editingTrigger = null
                                    }
                                    AndroidActionType.CUSTOM_URI -> {
                                        uriDialogForTrigger = trigger
                                        editingTrigger = null
                                    }
                                    else -> {
                                        onSaveMapping(
                                            current.copy(
                                                actionType = actionType,
                                                targetPackage = "",
                                                targetLabel = ""
                                            )
                                        )
                                        editingTrigger = null
                                    }
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = actionIcon(actionType),
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.primary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = actionType.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                if (actionType == AndroidActionType.LIKE_TRACK) {
                                    Text(
                                        text = likeSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Completely redesigned Open App Picker ModalBottomSheet
    appPickerForTrigger?.let { trigger ->
        val base = state.mappings[trigger] ?: ButtonMapping(trigger)
        OpenAppPickerSheet(
            trigger = trigger,
            currentlySelectedPackage = base.targetPackage,
            onDismiss = { appPickerForTrigger = null },
            onSelectApp = { pkg, label ->
                onSaveMapping(
                    base.copy(
                        actionType = AndroidActionType.OPEN_APP,
                        targetPackage = pkg,
                        targetLabel = label
                    )
                )
                appPickerForTrigger = null
            },
            onTestCurrent = { onTestTrigger(trigger) }
        )
    }

    // Custom Intent URI Dialog
    uriDialogForTrigger?.let { trigger ->
        val existing = state.mappings[trigger]?.customUri.orEmpty()
        var uri by remember { mutableStateOf(existing.ifBlank { "spotify://" }) }
        AlertDialog(
            onDismissRequest = { uriDialogForTrigger = null },
            title = { Text("Raccourci système / Intent") },
            text = {
                OutlinedTextField(
                    value = uri,
                    onValueChange = { uri = it },
                    label = { Text("URI (ex. spotify://, tel:…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val base = state.mappings[trigger] ?: ButtonMapping(trigger)
                    onSaveMapping(
                        base.copy(
                            actionType = AndroidActionType.CUSTOM_URI,
                            customUri = uri.trim(),
                            targetLabel = uri.trim()
                        )
                    )
                    uriDialogForTrigger = null
                }) { Text("Enregistrer") }
            },
            dismissButton = {
                TextButton(onClick = { uriDialogForTrigger = null }) { Text("Annuler") }
            }
        )
    }
}

private fun actionIcon(type: AndroidActionType): ImageVector = when (type) {
    AndroidActionType.NONE -> Icons.Rounded.Headphones
    AndroidActionType.OPEN_APP -> Icons.AutoMirrored.Rounded.OpenInNew
    AndroidActionType.FLASHLIGHT -> Icons.Rounded.FlashlightOn
    AndroidActionType.TOGGLE_DND -> Icons.Rounded.DoNotDisturbOn
    AndroidActionType.MEDIA_PLAY_PAUSE -> Icons.Rounded.PlayArrow
    AndroidActionType.LIKE_TRACK -> Icons.Rounded.Favorite
    AndroidActionType.CYCLE_NOISE_MODE -> Icons.Rounded.NoiseControlOff
    AndroidActionType.TOGGLE_SILENT -> Icons.AutoMirrored.Rounded.VolumeMute
    AndroidActionType.CUSTOM_URI -> Icons.Rounded.Terminal
}

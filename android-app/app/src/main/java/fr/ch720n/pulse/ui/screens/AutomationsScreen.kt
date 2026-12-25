package fr.ch720n.pulse.ui.screens

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import fr.ch720n.pulse.model.AutomationActionType
import fr.ch720n.pulse.model.AutomationRule
import fr.ch720n.pulse.model.AutomationTriggerType
import fr.ch720n.pulse.model.HeadsetState
import fr.ch720n.pulse.model.PhoneEventKind
import fr.ch720n.pulse.model.RingerTriggerMode
import fr.ch720n.pulse.system.AutomationEngine
import fr.ch720n.pulse.ui.components.StatusPill
import fr.ch720n.pulse.ui.theme.PulseColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AutomationsScreen(
    state: HeadsetState
) {
    val context = LocalContext.current
    val rules by AutomationEngine.rules.collectAsState()
    val masterEnabled by AutomationEngine.masterEnabled.collectAsState()

    var showEditor by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<AutomationRule?>(null) }

    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { AutomationEngine.refreshLocationTracking() }

    val hasLocationPerm = ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val hasNotifListener = NotificationManagerCompat.getEnabledListenerPackages(context)
        .contains(context.packageName)
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val hasDndPerm = nm.isNotificationPolicyAccessGranted

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar matching Stitch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Automatisations", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${state.deviceName} • Règles intelligentes",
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

            // Master Engine Switch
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
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text("Moteur d'automatisation", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${rules.count { it.enabled }} règle(s) active(s) • Lieu, notif, silencieux",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = masterEnabled,
                        onCheckedChange = { AutomationEngine.setMasterEnabled(it) }
                    )
                }
            }

            // Android Permissions Status Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Autorisations Android", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PermChip(
                        label = "Localisation",
                        granted = hasLocationPerm,
                        onClick = {
                            locPermLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    )
                    PermChip(
                        label = "Notifications",
                        granted = hasNotifListener,
                        onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    )
                    PermChip(
                        label = "Ne pas déranger",
                        granted = hasDndPerm,
                        onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    )
                }
            }

            // Quick 1-tap Templates
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Modèles rapides", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TemplateChip("Bureau / Lieu → ANC", Icons.Rounded.LocationOn) {
                        editingRule = AutomationRule(
                            id = UUID.randomUUID().toString(),
                            name = "Bureau → ANC",
                            triggerType = AutomationTriggerType.LOCATION,
                            locationLabel = "Bureau",
                            radiusMeters = 150,
                            actionType = AutomationActionType.SET_ANC
                        )
                        showEditor = true
                    }
                    TemplateChip("Notif → Ambiant 15s", Icons.Rounded.Notifications) {
                        editingRule = AutomationRule(
                            id = UUID.randomUUID().toString(),
                            name = "Notification → Son ambiant",
                            triggerType = AutomationTriggerType.NOTIFICATION,
                            actionType = AutomationActionType.SET_AMBIENT,
                            ambientLevel = 16,
                            restoreAfterSeconds = 15
                        )
                        showEditor = true
                    }
                    TemplateChip("Silencieux → ANC", Icons.Rounded.DoNotDisturbOn) {
                        AutomationEngine.upsertRule(
                            AutomationRule(
                                id = UUID.randomUUID().toString(),
                                name = "Silencieux → ANC",
                                triggerType = AutomationTriggerType.RINGER_MODE,
                                ringerMode = RingerTriggerMode.SILENT,
                                actionType = AutomationActionType.SET_ANC
                            )
                        )
                    }
                    TemplateChip("Nuit 22h–07h → Off", Icons.Rounded.Schedule) {
                        AutomationEngine.upsertRule(
                            AutomationRule(
                                id = UUID.randomUUID().toString(),
                                name = "Nuit → Désactivé",
                                triggerType = AutomationTriggerType.TIME_WINDOW,
                                startHour = 22,
                                endHour = 7,
                                actionType = AutomationActionType.SET_OFF
                            )
                        )
                    }
                }
            }

            // Active Rules List
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Vos règles (${rules.size})", style = MaterialTheme.typography.titleSmall)
                if (rules.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Aucune règle configurée. Appuyez sur « + Nouvelle règle » ou sur un modèle rapide.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    rules.forEach { rule ->
                        RuleCard(
                            rule = rule,
                            onEdit = { editingRule = rule; showEditor = true },
                            onToggle = { AutomationEngine.toggleRule(rule.id, it) },
                            onTest = { AutomationEngine.triggerRuleManually(rule) },
                            onDelete = { AutomationEngine.deleteRule(rule.id) }
                        )
                    }
                }
            }

            // Tasker / MacroDroid / ADB tip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Compatible Tasker / MacroDroid / Routines",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Broadcast : fr.ch720n.pulse.AUTOMATION  (extras : mode=anc|ambient|off, ambient_level=1..20, eq=off|bass|vocal|custom)",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(72.dp))
        }

        FloatingActionButton(
            onClick = {
                editingRule = AutomationRule(
                    id = UUID.randomUUID().toString(),
                    name = "Nouvelle règle",
                    triggerType = AutomationTriggerType.RINGER_MODE,
                    actionType = AutomationActionType.SET_ANC
                )
                showEditor = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Nouvelle règle")
        }
    }

    if (showEditor && editingRule != null) {
        RuleEditorSheet(
            initial = editingRule!!,
            onDismiss = { showEditor = false },
            onSave = {
                AutomationEngine.upsertRule(it)
                showEditor = false
            }
        )
    }
}

@Composable
private fun PermChip(label: String, granted: Boolean, onClick: () -> Unit) {
    val bg = if (granted) PulseColors.SuccessContainer else PulseColors.WarningContainer
    val fg = if (granted) PulseColors.OnSuccessContainer else PulseColors.OnWarningContainer
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = "${if (granted) "✓" else "!"} $label",
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

@Composable
private fun TemplateChip(label: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun RuleCard(
    rule: AutomationRule,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit
) {
    val icon = when (rule.triggerType) {
        AutomationTriggerType.LOCATION -> Icons.Rounded.LocationOn
        AutomationTriggerType.NOTIFICATION -> Icons.Rounded.Notifications
        AutomationTriggerType.RINGER_MODE -> Icons.Rounded.DoNotDisturbOn
        AutomationTriggerType.PHONE_EVENT -> Icons.Rounded.Bolt
        AutomationTriggerType.TIME_WINDOW -> Icons.Rounded.Schedule
    }
    val conditionText = when (rule.triggerType) {
        AutomationTriggerType.LOCATION -> {
            val dir = if (rule.triggerOnEnter) "Entrée" else "Sortie"
            val name = rule.locationLabel.ifBlank { "%.4f, %.4f".format(rule.latitude, rule.longitude) }
            "$dir • $name (${rule.radiusMeters} m)"
        }
        AutomationTriggerType.NOTIFICATION -> {
            val app = rule.notificationPackage.ifBlank { "Toutes apps" }
            val kw = if (rule.notificationKeyword.isNotBlank()) " • « ${rule.notificationKeyword} »" else ""
            "$app$kw"
        }
        AutomationTriggerType.RINGER_MODE -> rule.ringerMode.label
        AutomationTriggerType.PHONE_EVENT -> rule.phoneEvent.label
        AutomationTriggerType.TIME_WINDOW ->
            "Plage %02d:%02d → %02d:%02d".format(rule.startHour, rule.startMinute, rule.endHour, rule.endMinute)
    }
    val restoreText = if (rule.restoreAfterSeconds > 0) " (${rule.restoreAfterSeconds} s)" else ""

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            rule.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            conditionText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Switch(checked = rule.enabled, onCheckedChange = onToggle)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "→ ${rule.actionType.label}$restoreText",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (rule.lastTriggeredAt > 0L) {
                        val fmt = SimpleDateFormat("HH:mm", Locale.FRANCE)
                        Text(
                            fmt.format(Date(rule.lastTriggeredAt)),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onTest, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Tester", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RuleEditorSheet(
    initial: AutomationRule,
    onDismiss: () -> Unit,
    onSave: (AutomationRule) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var triggerType by remember { mutableStateOf(initial.triggerType) }
    var actionType by remember { mutableStateOf(initial.actionType) }
    var locLabel by remember { mutableStateOf(initial.locationLabel) }
    var lat by remember { mutableStateOf(initial.latitude) }
    var lon by remember { mutableStateOf(initial.longitude) }
    var radius by remember { mutableIntStateOf(initial.radiusMeters) }
    var onEnter by remember { mutableStateOf(initial.triggerOnEnter) }
    var notifPkg by remember { mutableStateOf(initial.notificationPackage) }
    var notifKw by remember { mutableStateOf(initial.notificationKeyword) }
    var ringerMode by remember { mutableStateOf(initial.ringerMode) }
    var phoneEvent by remember { mutableStateOf(initial.phoneEvent) }
    var startHour by remember { mutableIntStateOf(initial.startHour) }
    var endHour by remember { mutableIntStateOf(initial.endHour) }
    var ambientLevel by remember { mutableIntStateOf(initial.ambientLevel) }
    var restoreSec by remember { mutableIntStateOf(initial.restoreAfterSeconds) }
    var locStatus by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Configurer la règle", style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nom de la règle") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Déclencheur", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AutomationTriggerType.entries.forEach { t ->
                    FilterChip(
                        selected = triggerType == t,
                        onClick = { triggerType = t },
                        label = { Text(t.shortLabel) }
                    )
                }
            }

            // Trigger-specific fields
            when (triggerType) {
                AutomationTriggerType.LOCATION -> {
                    OutlinedTextField(
                        value = locLabel,
                        onValueChange = { locLabel = it },
                        label = { Text("Nom du lieu (ex. Maison, Bureau, Fac)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            locStatus = "Localisation en cours…"
                            AutomationEngine.captureCurrentLocation { pair ->
                                if (pair != null) {
                                    lat = pair.first
                                    lon = pair.second
                                    locStatus = "Position enregistrée : %.4f, %.4f".format(lat, lon)
                                } else {
                                    locStatus = "Activez la localisation Android"
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Utiliser ma position actuelle")
                    }
                    if (locStatus.isNotBlank() || (lat != 0.0 || lon != 0.0)) {
                        Text(
                            locStatus.ifBlank { "%.4f, %.4f".format(lat, lon) },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = onEnter, onClick = { onEnter = true }, label = { Text("À l'arrivée") })
                        FilterChip(selected = !onEnter, onClick = { onEnter = false }, label = { Text("Au départ") })
                    }
                    Text("Rayon : $radius m", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = radius.toFloat(),
                        onValueChange = { radius = it.toInt() },
                        valueRange = 50f..1000f
                    )
                }
                AutomationTriggerType.NOTIFICATION -> {
                    OutlinedTextField(
                        value = notifPkg,
                        onValueChange = { notifPkg = it },
                        label = { Text("Package app (vide = toutes)") },
                        placeholder = { Text("ex. com.whatsapp") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notifKw,
                        onValueChange = { notifKw = it },
                        label = { Text("Mot-clé optionnel") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                AutomationTriggerType.RINGER_MODE -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RingerTriggerMode.entries.forEach { m ->
                            FilterChip(
                                selected = ringerMode == m,
                                onClick = { ringerMode = m },
                                label = { Text(m.label) }
                            )
                        }
                    }
                }
                AutomationTriggerType.PHONE_EVENT -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PhoneEventKind.entries.forEach { ev ->
                            FilterChip(
                                selected = phoneEvent == ev,
                                onClick = { phoneEvent = ev },
                                label = { Text(ev.label) }
                            )
                        }
                    }
                }
                AutomationTriggerType.TIME_WINDOW -> {
                    Text("Début : %02d:00".format(startHour), style = MaterialTheme.typography.bodySmall)
                    Slider(value = startHour.toFloat(), onValueChange = { startHour = it.toInt() }, valueRange = 0f..23f, steps = 22)
                    Text("Fin : %02d:00".format(endHour), style = MaterialTheme.typography.bodySmall)
                    Slider(value = endHour.toFloat(), onValueChange = { endHour = it.toInt() }, valueRange = 0f..23f, steps = 22)
                }
            }

            Text("Action sur le casque", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AutomationActionType.entries.forEach { act ->
                    FilterChip(
                        selected = actionType == act,
                        onClick = { actionType = act },
                        label = { Text(act.label, style = MaterialTheme.typography.bodySmall) }
                    )
                }
            }

            if (actionType == AutomationActionType.SET_AMBIENT) {
                Text("Niveau son ambiant : $ambientLevel / 20", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = ambientLevel.toFloat(),
                    onValueChange = { ambientLevel = it.toInt() },
                    valueRange = 1f..20f,
                    steps = 18
                )
            }

            Text("Durée & retour auto", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "Permanent", 10 to "10 s", 15 to "15 s", 30 to "30 s", 60 to "60 s").forEach { (sec, lbl) ->
                    FilterChip(
                        selected = restoreSec == sec,
                        onClick = { restoreSec = sec },
                        label = { Text(lbl) }
                    )
                }
            }

            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.ifBlank { triggerType.label },
                            triggerType = triggerType,
                            latitude = lat,
                            longitude = lon,
                            radiusMeters = radius,
                            locationLabel = locLabel.trim(),
                            triggerOnEnter = onEnter,
                            notificationPackage = notifPkg.trim(),
                            notificationKeyword = notifKw.trim(),
                            ringerMode = ringerMode,
                            phoneEvent = phoneEvent,
                            startHour = startHour,
                            endHour = endHour,
                            actionType = actionType,
                            ambientLevel = ambientLevel,
                            restoreAfterSeconds = restoreSec
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Enregistrer la règle")
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

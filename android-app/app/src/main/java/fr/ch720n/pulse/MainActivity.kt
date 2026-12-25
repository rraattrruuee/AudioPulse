package fr.ch720n.pulse

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import fr.ch720n.pulse.data.HeadsetRepository
import fr.ch720n.pulse.system.HeadsetForegroundService
import fr.ch720n.pulse.ui.screens.AudioDiagScreen
import fr.ch720n.pulse.ui.screens.AutomationsScreen
import fr.ch720n.pulse.ui.screens.ButtonsScreen
import fr.ch720n.pulse.ui.screens.ControlsScreen
import fr.ch720n.pulse.ui.theme.PulseTheme

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val btGranted = results[Manifest.permission.BLUETOOTH_CONNECT] == true ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S
        if (btGranted) {
            if (HeadsetRepository.state.value.notificationEnabled) {
                HeadsetForegroundService.start(this, autoConnect = true)
            } else {
                HeadsetRepository.connect()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        HeadsetRepository.init(this)
        requestPermissionsAndStart()

        setContent {
            PulseTheme {
                val state by HeadsetRepository.state.collectAsState()
                var selectedTab by rememberSaveable { mutableIntStateOf(0) }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surface,
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            val itemColors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                colors = itemColors,
                                icon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                                label = { Text("Contrôle") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                colors = itemColors,
                                icon = { Icon(Icons.Rounded.TouchApp, contentDescription = null) },
                                label = { Text("Boutons") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                colors = itemColors,
                                icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                                label = { Text("Auto") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                colors = itemColors,
                                icon = { Icon(Icons.Rounded.Equalizer, contentDescription = null) },
                                label = { Text("Audio") }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (selectedTab) {
                            0 -> ControlsScreen(
                                state = state,
                                onConnect = { requestPermissionsAndStart(forceConnect = true) },
                                onDisconnect = { HeadsetRepository.disconnect() },
                                onRefresh = { HeadsetRepository.refreshStatus() },
                                onSelectNoiseMode = { HeadsetRepository.setNoiseMode(it) },
                                onAmbientLevelChange = { HeadsetRepository.setAmbientLevel(it) },
                                onFocusVoiceToggle = { HeadsetRepository.setFocusOnVoice(it) },
                                onSelectEqPreset = { HeadsetRepository.setEqPreset(it) },
                                onSelectAudioPriority = { HeadsetRepository.setAudioPriority(it) },
                                onNotificationToggle = { enabled ->
                                    HeadsetRepository.setNotificationEnabled(enabled)
                                    if (enabled) HeadsetForegroundService.start(this@MainActivity, autoConnect = false)
                                    else HeadsetForegroundService.stop(this@MainActivity)
                                },
                                onAutoConnectToggle = { HeadsetRepository.setAutoConnectEnabled(it) },
                                onToggleDemo = { HeadsetRepository.enableDemoMode(it) },
                                onOpenButtonsTab = { selectedTab = 1 },
                                onSelectHeadset = { HeadsetRepository.selectHeadset(it) }
                            )
                            1 -> ButtonsScreen(
                                state = state,
                                onSelectNcAmbToggleMode = { HeadsetRepository.setNcAmbToggleMode(it) },
                                onToggleTriggerEnabled = { HeadsetRepository.setTriggerActionOnButtonPress(it) },
                                onSaveMapping = { HeadsetRepository.saveMapping(it) },
                                onTestTrigger = { HeadsetRepository.testTrigger(it) }
                            )
                            2 -> AutomationsScreen(state = state)
                            3 -> AudioDiagScreen(
                                state = state,
                                onUseWaveletChange = { HeadsetRepository.setUseWaveletEq(it) },
                                onSelectEqPreset = { HeadsetRepository.setEqPreset(it) },
                                onEqBandChange = { idx, v -> HeadsetRepository.setEqBand(idx, v) },
                                onEqBassChange = { HeadsetRepository.setEqBass(it) },
                                onAmbientLevelChange = { HeadsetRepository.setAmbientLevel(it) },
                                onFocusVoiceToggle = { HeadsetRepository.setFocusOnVoice(it) },
                                onSelectAudioPriority = { HeadsetRepository.setAudioPriority(it) },
                                onClearLogs = { HeadsetRepository.clearLogs() }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun requestPermissionsAndStart(forceConnect: Boolean = false) {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED
            ) {
                needed += Manifest.permission.BLUETOOTH_CONNECT
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN)
                != PackageManager.PERMISSION_GRANTED
            ) {
                needed += Manifest.permission.BLUETOOTH_SCAN
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                needed += Manifest.permission.POST_NOTIFICATIONS
            }
        }

        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        } else if (forceConnect || HeadsetRepository.state.value.autoConnectEnabled) {
            if (HeadsetRepository.state.value.notificationEnabled) {
                HeadsetForegroundService.start(this, autoConnect = true)
            } else {
                HeadsetRepository.connect()
            }
        }
    }
}

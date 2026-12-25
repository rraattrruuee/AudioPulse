package fr.ch720n.pulse.system

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.os.Bundle
import android.os.Looper
import fr.ch720n.pulse.data.AutomationStore
import fr.ch720n.pulse.data.HeadsetRepository
import fr.ch720n.pulse.model.AutomationActionType
import fr.ch720n.pulse.model.AutomationRule
import fr.ch720n.pulse.model.AutomationTriggerType
import fr.ch720n.pulse.model.EqPreset
import fr.ch720n.pulse.model.NoiseMode
import fr.ch720n.pulse.model.PhoneEventKind
import fr.ch720n.pulse.model.RingerTriggerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, zero-Play-Services automation engine for WH-CH720N.
 * Handles: Location/Geofence, Incoming Notifications, Ringer/DND, Phone Events, Time Windows.
 */
object AutomationEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var appContext: Context
    private lateinit var store: AutomationStore
    @Volatile private var initialized = false

    private val _rules = MutableStateFlow<List<AutomationRule>>(emptyList())
    val rules: StateFlow<List<AutomationRule>> = _rules.asStateFlow()

    private val _masterEnabled = MutableStateFlow(true)
    val masterEnabled: StateFlow<Boolean> = _masterEnabled.asStateFlow()

    private val _lastLocation = MutableStateFlow<Pair<Double, Double>?>(null)
    val lastLocation: StateFlow<Pair<Double, Double>?> = _lastLocation.asStateFlow()

    private val insideZoneState = ConcurrentHashMap<String, Boolean>()
    private val activeTimeState = ConcurrentHashMap<String, Boolean>()
    private var restoreJob: Job? = null
    private var timeWatcherJob: Job? = null
    private var locationListenerRegistered = false

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            _lastLocation.value = location.latitude to location.longitude
            evaluateLocationRules(location)
        }
        @Deprecated("Deprecated in API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            appContext = context.applicationContext
            store = AutomationStore(appContext)
            _masterEnabled.value = store.masterEnabled
            _rules.value = store.loadRules()
            initialized = true
            startTimeWatcher()
            refreshLocationTracking()
        }
    }

    fun setMasterEnabled(enabled: Boolean) {
        if (!initialized) return
        store.masterEnabled = enabled
        _masterEnabled.value = enabled
        refreshLocationTracking()
    }

    fun upsertRule(rule: AutomationRule) {
        if (!initialized) return
        val updated = _rules.value.toMutableList()
        val idx = updated.indexOfFirst { it.id == rule.id }
        if (idx >= 0) updated[idx] = rule else updated.add(0, rule)
        _rules.value = updated
        store.saveRules(updated)
        refreshLocationTracking()
    }

    fun toggleRule(ruleId: String, enabled: Boolean) {
        if (!initialized) return
        val updated = _rules.value.map {
            if (it.id == ruleId) it.copy(enabled = enabled) else it
        }
        _rules.value = updated
        store.saveRules(updated)
        refreshLocationTracking()
    }

    fun deleteRule(ruleId: String) {
        if (!initialized) return
        val updated = _rules.value.filterNot { it.id == ruleId }
        _rules.value = updated
        store.saveRules(updated)
        insideZoneState.remove(ruleId)
        activeTimeState.remove(ruleId)
        refreshLocationTracking()
    }

    fun triggerRuleManually(rule: AutomationRule) {
        executeRule(rule, source = "Test manuel")
    }

    fun onNotificationPosted(packageName: String, title: String, text: String) {
        if (!initialized || !_masterEnabled.value) return
        if (packageName == appContext.packageName) return
        val haystack = "$title $text".lowercase()
        _rules.value.forEach { rule ->
            if (!rule.enabled || rule.triggerType != AutomationTriggerType.NOTIFICATION) return@forEach
            val pkgMatch = rule.notificationPackage.isBlank() ||
                rule.notificationPackage.equals(packageName, ignoreCase = true)
            val kwMatch = rule.notificationKeyword.isBlank() ||
                haystack.contains(rule.notificationKeyword.trim().lowercase())
            if (pkgMatch && kwMatch) {
                executeRule(rule, source = "Notif $packageName")
            }
        }
    }

    fun onRingerOrDndChanged() {
        if (!initialized || !_masterEnabled.value) return
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val dndActive = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        val activeMode = when {
            dndActive -> RingerTriggerMode.DND_ON
            am.ringerMode == AudioManager.RINGER_MODE_SILENT -> RingerTriggerMode.SILENT
            am.ringerMode == AudioManager.RINGER_MODE_VIBRATE -> RingerTriggerMode.VIBRATE
            else -> RingerTriggerMode.NORMAL
        }
        _rules.value.forEach { rule ->
            if (!rule.enabled || rule.triggerType != AutomationTriggerType.RINGER_MODE) return@forEach
            if (rule.ringerMode == activeMode) {
                executeRule(rule, source = activeMode.label)
            }
        }
    }

    fun onPhoneEvent(event: PhoneEventKind) {
        if (!initialized || !_masterEnabled.value) return
        _rules.value.forEach { rule ->
            if (!rule.enabled || rule.triggerType != AutomationTriggerType.PHONE_EVENT) return@forEach
            if (rule.phoneEvent == event) {
                executeRule(rule, source = event.label)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun captureCurrentLocation(onResult: (Pair<Double, Double>?) -> Unit) {
        if (!initialized) { onResult(null); return }
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) { onResult(null); return }
        runCatching {
            val best = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
                .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                .maxByOrNull { it.time }
            if (best != null) {
                val pair = best.latitude to best.longitude
                _lastLocation.value = pair
                onResult(pair)
            } else {
                lm.getCurrentLocation(
                    LocationManager.NETWORK_PROVIDER,
                    null,
                    appContext.mainExecutor
                ) { loc ->
                    if (loc != null) {
                        val pair = loc.latitude to loc.longitude
                        _lastLocation.value = pair
                        onResult(pair)
                    } else {
                        onResult(null)
                    }
                }
            }
        }.onFailure { onResult(null) }
    }

    @SuppressLint("MissingPermission")
    fun refreshLocationTracking() {
        if (!initialized) return
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        val needsLocation = _masterEnabled.value && _rules.value.any {
            it.enabled && it.triggerType == AutomationTriggerType.LOCATION
        }
        if (needsLocation && !locationListenerRegistered) {
            runCatching {
                lm.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    30_000L,
                    25f,
                    locationListener,
                    Looper.getMainLooper()
                )
                locationListenerRegistered = true
            }
            runCatching {
                lm.requestLocationUpdates(
                    LocationManager.PASSIVE_PROVIDER,
                    15_000L,
                    20f,
                    locationListener,
                    Looper.getMainLooper()
                )
                locationListenerRegistered = true
            }
        } else if (!needsLocation && locationListenerRegistered) {
            runCatching { lm.removeUpdates(locationListener) }
            locationListenerRegistered = false
        }
    }

    private fun evaluateLocationRules(location: Location) {
        if (!_masterEnabled.value) return
        val results = FloatArray(1)
        _rules.value.forEach { rule ->
            if (!rule.enabled || rule.triggerType != AutomationTriggerType.LOCATION) return@forEach
            if (rule.latitude == 0.0 && rule.longitude == 0.0) return@forEach
            Location.distanceBetween(
                location.latitude, location.longitude,
                rule.latitude, rule.longitude,
                results
            )
            val insideNow = results[0] <= rule.radiusMeters
            val wasInside = insideZoneState[rule.id]
            insideZoneState[rule.id] = insideNow
            if (wasInside != null && wasInside != insideNow) {
                if ((rule.triggerOnEnter && insideNow) || (!rule.triggerOnEnter && !insideNow)) {
                    val dir = if (insideNow) "Entrée" else "Sortie"
                    executeRule(rule, source = "$dir : ${rule.locationLabel.ifBlank { "Zone" }}")
                }
            }
        }
    }

    private fun startTimeWatcher() {
        timeWatcherJob?.cancel()
        timeWatcherJob = scope.launch {
            while (true) {
                if (_masterEnabled.value) {
                    val cal = Calendar.getInstance()
                    val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                    _rules.value.forEach { rule ->
                        if (!rule.enabled || rule.triggerType != AutomationTriggerType.TIME_WINDOW) return@forEach
                        val startMin = rule.startHour * 60 + rule.startMinute
                        val endMin = rule.endHour * 60 + rule.endMinute
                        val inWindow = if (startMin <= endMin) {
                            nowMin in startMin until endMin
                        } else {
                            nowMin >= startMin || nowMin < endMin
                        }
                        val prev = activeTimeState[rule.id]
                        activeTimeState[rule.id] = inWindow
                        if (prev == false && inWindow) {
                            executeRule(rule, source = "Horaire %02d:%02d".format(rule.startHour, rule.startMinute))
                        }
                    }
                }
                delay(30_000L)
            }
        }
    }

    private fun executeRule(rule: AutomationRule, source: String) {
        HeadsetRepository.init(appContext)
        val previousNoise = HeadsetRepository.state.value.noiseMode
        val previousAmbient = HeadsetRepository.state.value.ambientLevel

        when (rule.actionType) {
            AutomationActionType.SET_ANC -> HeadsetRepository.setNoiseMode(NoiseMode.ANC, fromUserUi = true)
            AutomationActionType.SET_AMBIENT -> {
                HeadsetRepository.setAmbientLevel(rule.ambientLevel)
                HeadsetRepository.setNoiseMode(NoiseMode.AMBIENT, fromUserUi = true)
            }
            AutomationActionType.SET_OFF -> HeadsetRepository.setNoiseMode(NoiseMode.OFF, fromUserUi = true)
            AutomationActionType.SET_EQ_BASS -> HeadsetRepository.setEqPreset(EqPreset.BASS_BOOST)
            AutomationActionType.SET_EQ_VOCAL -> HeadsetRepository.setEqPreset(EqPreset.VOCAL)
            AutomationActionType.SET_EQ_OFF -> HeadsetRepository.setEqPreset(EqPreset.OFF)
        }

        // Update lastTriggeredAt
        val now = System.currentTimeMillis()
        val updated = _rules.value.map {
            if (it.id == rule.id) it.copy(lastTriggeredAt = now) else it
        }
        _rules.value = updated
        store.saveRules(updated)

        HeadsetRepository.reportAutomationEvent("Auto « ${rule.name} » ($source)")

        // Temporary restore support (e.g. notification -> ambient 15s -> restore ANC)
        if (rule.restoreAfterSeconds > 0 && rule.actionType in listOf(
                AutomationActionType.SET_ANC,
                AutomationActionType.SET_AMBIENT,
                AutomationActionType.SET_OFF
            )
        ) {
            restoreJob?.cancel()
            restoreJob = scope.launch {
                delay(rule.restoreAfterSeconds * 1000L)
                HeadsetRepository.setAmbientLevel(previousAmbient)
                HeadsetRepository.setNoiseMode(previousNoise, fromUserUi = true)
                HeadsetRepository.reportAutomationEvent("Auto : retour à ${previousNoise.label}")
            }
        }
    }
}

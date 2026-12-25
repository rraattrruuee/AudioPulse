package fr.ch720n.pulse.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.util.Log
import fr.ch720n.pulse.data.HeadsetRepository
import fr.ch720n.pulse.device.HeadsetProfileRegistry
import fr.ch720n.pulse.model.ConnectionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class EqTargetMode(val id: String, val label: String, val subtitle: String) {
    ACTIVE_HEADSET_ONLY("active_headset", "Casque actif uniquement", "S'active seulement sur le casque sélectionné"),
    ANY_BLUETOOTH("any_bt", "Tout casque Bluetooth", "Actif sur A2DP, en veille sur haut-parleur"),
    ALL_OUTPUTS("all", "Toutes sorties audio", "Actif partout (casque & haut-parleur)")
}

/**
 * Graphic 10-band EQ presets layered ADDITIVELY on top of the headset AutoEq correction.
 */
enum class EmbeddedEqPreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val gainsDb: List<Float> // 10 bands: 31, 63, 125, 250, 500, 1k, 2k, 4k, 8k, 16k
) {
    FLAT(
        id = "flat",
        label = "Neutre",
        subtitle = "Aucune coloration ajoutée",
        gainsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
    ),
    BASS(
        id = "bass",
        label = "Basses +",
        subtitle = "Sub-graves profonds & punch",
        gainsDb = listOf(6.0f, 5.0f, 2.5f, -0.5f, 0f, 0f, 0.5f, 1.0f, 0.5f, 0f)
    ),
    WARM(
        id = "warm",
        label = "Chaleureux",
        subtitle = "Rondeur & aigus doux",
        gainsDb = listOf(3.0f, 2.5f, 1.5f, 0.5f, 0f, -0.5f, -1.0f, -1.0f, -1.5f, -1.5f)
    ),
    VOCAL(
        id = "vocal",
        label = "Voix",
        subtitle = "Clarté podcasts & chant",
        gainsDb = listOf(-2.5f, -2.0f, -1.0f, 1.0f, 3.0f, 4.5f, 4.0f, 2.0f, 0f, -1.0f)
    ),
    CINEMA(
        id = "cinema",
        label = "Cinéma",
        subtitle = "Dynamique & scène large",
        gainsDb = listOf(5.0f, 3.5f, 0f, -2.0f, 0f, 1.5f, 3.0f, 4.0f, 3.0f, 2.0f)
    ),
    CUSTOM(
        id = "custom",
        label = "Perso",
        subtitle = "Réglage 10 bandes libre",
        gainsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
    )
}

data class EmbeddedEqState(
    val enabled: Boolean = true,
    // Layer 1: Independent AutoEq correction (Harman curve for active headset)
    val autoEqEnabled: Boolean = true,
    val autoEqStrength: Int = 100, // 0..150 %
    val autoEqProfileLabel: String = "Casque",
    val autoEqBandsDb: List<Float> = EmbeddedEqEngine.DEFAULT_AUTOEQ_CH720N,
    // Layer 2: Independent 10-band Graphic EQ (summed on top of AutoEq!)
    val activePreset: EmbeddedEqPreset = EmbeddedEqPreset.FLAT,
    val bandsDb: List<Float> = EmbeddedEqPreset.FLAT.gainsDb,
    // Layer 3: Independent DSP Bass Boost (summed on top of Layers 1 + 2!)
    val bassBoostStrength: Int = 20, // 0..100 % (up to +10 dB @ 31 Hz, +8 dB @ 63 Hz, +4 dB @ 125 Hz)
    // Computed sum of all 3 layers actually sent to DynamicsProcessing
    val combinedBandsDb: List<Float> = List(10) { 0f },
    val bassAddedDbAt31Hz: Float = 0f,
    val targetMode: EqTargetMode = EqTargetMode.ACTIVE_HEADSET_ONLY,
    val targetOutputActive: Boolean = false,
    val activeOutputName: String = "Haut-parleur",
    val limiterEnabled: Boolean = true,
    val engineActive: Boolean = false,
    val hasControl: Boolean = false,
    val backendName: String = "—",
    val readbackSummary: String = "",
    val engineStatus: String = "En attente"
) {
    val onlyOnCh720n: Boolean get() = targetMode != EqTargetMode.ALL_OUTPUTS
    val ch720nOutputActive: Boolean get() = targetOutputActive
}

/**
 * Embedded Wavelet-style 3-layer audio processor using Android's DynamicsProcessing API:
 *   Layer 1: Independent Headset AutoEq correction (ON/OFF + 0–150% intensity)
 *   Layer 2: Independent 10-band Graphic EQ (preset or custom sliders)
 *   Layer 3: Independent float-precision DSP Bass Boost (31 / 63 / 125 Hz low-shelf)
 * All 3 layers are SUMMED in real time and protected by a soft limiter.
 */
object EmbeddedEqEngine {

    private const val TAG = "CH720NPulse"
    val BAND_FREQS_HZ = listOf(31.5f, 63f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
    val BAND_LABELS = listOf("31", "63", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    val DEFAULT_AUTOEQ_CH720N = listOf(1.5f, -2.0f, -3.5f, -2.5f, 0.5f, 1.5f, 2.0f, 1.0f, -1.0f, 0.5f)

    private lateinit var appContext: Context
    private var prefs: android.content.SharedPreferences? = null
    @Volatile private var initialized = false

    private val sessionDp = ConcurrentHashMap<Int, DynamicsProcessing>()
    private val sessionEq = ConcurrentHashMap<Int, Equalizer>()
    private val sessionBass = ConcurrentHashMap<Int, BassBoost>()

    private val _state = MutableStateFlow(EmbeddedEqState())
    val state: StateFlow<EmbeddedEqState> = _state.asStateFlow()

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            appContext = context.applicationContext
            val p = appContext.getSharedPreferences("ch720n_embedded_eq", Context.MODE_PRIVATE)
            prefs = p
            val enabled = p.getBoolean("eq_enabled", true)
            val savedModeId = p.getString("target_mode", null)
            val targetMode = if (savedModeId != null) {
                EqTargetMode.entries.firstOrNull { it.id == savedModeId } ?: EqTargetMode.ACTIVE_HEADSET_ONLY
            } else {
                if (p.getBoolean("only_ch720n", true)) EqTargetMode.ACTIVE_HEADSET_ONLY else EqTargetMode.ALL_OUTPUTS
            }

            // Migrate legacy "autoeq_ch720n" preset cleanly to stacked AutoEq layer + Flat EQ layer
            val rawPresetId = p.getString("eq_preset", EmbeddedEqPreset.FLAT.id)
            val autoEqEnabled = p.getBoolean("autoeq_enabled", true)
            val autoEqStrength = p.getInt("autoeq_strength", 100).coerceIn(0, 150)
            val preset = when {
                rawPresetId == "autoeq_ch720n" -> EmbeddedEqPreset.FLAT
                else -> EmbeddedEqPreset.entries.firstOrNull { it.id == rawPresetId } ?: EmbeddedEqPreset.FLAT
            }
            val bands = if (preset == EmbeddedEqPreset.CUSTOM) {
                (0 until 10).map { i -> p.getFloat("band_$i", 0f).coerceIn(-12f, 12f) }
            } else {
                preset.gainsDb
            }
            val bass = p.getInt("bass_boost", 20).coerceIn(0, 100)
            val limiter = p.getBoolean("limiter_enabled", true)
            val (autoLabel, autoCurve) = currentAutoEqProfile()

            _state.value = EmbeddedEqState(
                enabled = enabled,
                autoEqEnabled = autoEqEnabled,
                autoEqStrength = autoEqStrength,
                autoEqProfileLabel = autoLabel,
                autoEqBandsDb = autoCurve,
                activePreset = preset,
                bandsDb = bands,
                bassBoostStrength = bass,
                targetMode = targetMode,
                limiterEnabled = limiter
            )
            initialized = true
            ensureAttachedAndApply()
        }
    }

    private fun currentAutoEqProfile(): Pair<String, List<Float>> {
        val profile = runCatching { HeadsetRepository.getActiveProfile() }.getOrNull()
        val curve = profile?.autoEqBandsDb?.takeIf { it.size == 10 } ?: DEFAULT_AUTOEQ_CH720N
        val label = profile?.displayName ?: "Casque"
        return label to curve
    }

    fun setEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean("eq_enabled", enabled)?.apply()
        _state.update { it.copy(enabled = enabled) }
        ensureAttachedAndApply()
    }

    fun setAutoEqEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean("autoeq_enabled", enabled)?.apply()
        _state.update { it.copy(autoEqEnabled = enabled) }
        ensureAttachedAndApply()
    }

    fun setAutoEqStrength(percent: Int) {
        val clamped = percent.coerceIn(0, 150)
        prefs?.edit()?.putInt("autoeq_strength", clamped)?.apply()
        _state.update { it.copy(autoEqStrength = clamped) }
        ensureAttachedAndApply()
    }

    fun setTargetMode(mode: EqTargetMode) {
        prefs?.edit()
            ?.putString("target_mode", mode.id)
            ?.putBoolean("only_ch720n", mode != EqTargetMode.ALL_OUTPUTS)
            ?.apply()
        _state.update { it.copy(targetMode = mode) }
        ensureAttachedAndApply()
    }

    fun setOnlyOnCh720n(only: Boolean) {
        setTargetMode(if (only) EqTargetMode.ACTIVE_HEADSET_ONLY else EqTargetMode.ALL_OUTPUTS)
    }

    fun onHeadsetOutputChanged() {
        if (!initialized) return
        val (autoLabel, autoCurve) = currentAutoEqProfile()
        _state.update { it.copy(autoEqProfileLabel = autoLabel, autoEqBandsDb = autoCurve) }
        ensureAttachedAndApply()
    }

    fun forceReattach() {
        if (!initialized) return
        Log.d(TAG, "EmbeddedEqEngine forceReattach requested")
        release()
        ensureAttachedAndApply()
    }

    fun selectPreset(preset: EmbeddedEqPreset) {
        val nextBands = if (preset == EmbeddedEqPreset.CUSTOM) {
            (0 until 10).map { i -> prefs?.getFloat("band_$i", _state.value.bandsDb.getOrElse(i) { 0f }) ?: 0f }
        } else {
            preset.gainsDb
        }
        prefs?.edit()?.putString("eq_preset", preset.id)?.apply()
        _state.update { it.copy(activePreset = preset, bandsDb = nextBands) }
        ensureAttachedAndApply()
    }

    fun setBandDb(index: Int, gainDb: Float) {
        if (index !in 0..9) return
        val clamped = ((gainDb.coerceIn(-12f, 12f)) * 2f).roundToInt() / 2f
        val next = _state.value.bandsDb.toMutableList()
        next[index] = clamped
        prefs?.edit()
            ?.putString("eq_preset", EmbeddedEqPreset.CUSTOM.id)
            ?.putFloat("band_$index", clamped)
            ?.apply()
        _state.update { it.copy(activePreset = EmbeddedEqPreset.CUSTOM, bandsDb = next) }
        ensureAttachedAndApply()
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 100)
        prefs?.edit()?.putInt("bass_boost", clamped)?.apply()
        _state.update { it.copy(bassBoostStrength = clamped) }
        ensureAttachedAndApply()
    }

    fun setLimiterEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean("limiter_enabled", enabled)?.apply()
        _state.update { it.copy(limiterEnabled = enabled) }
        ensureAttachedAndApply()
    }

    fun onAudioSessionOpened(sessionId: Int, packageName: String) {
        if (!initialized || sessionId < 0) return
        val (targetActive, outputName) = evaluateOutput()
        val st = _state.value
        val effectiveEnabled = st.enabled && targetActive
        Log.d(TAG, "AudioEffect session opened id=$sessionId pkg=$packageName out=$outputName active=$targetActive effective=$effectiveEnabled")
        attachToSession(sessionId, effectiveEnabled)
    }

    fun onAudioSessionClosed(sessionId: Int) {
        if (sessionId <= 0) return
        runCatching { sessionDp.remove(sessionId)?.release() }
        runCatching { sessionEq.remove(sessionId)?.release() }
        runCatching { sessionBass.remove(sessionId)?.release() }
        Log.d(TAG, "AudioEffect session closed id=$sessionId")
    }

    private fun evaluateOutput(): Pair<Boolean, String> {
        val mode = _state.value.targetMode
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val outputs = am?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
        val a2dpDevices = outputs.filter { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
        val activeA2dp = a2dpDevices.firstOrNull()
        val wiredHeadset = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val outputName = when {
            activeA2dp != null -> activeA2dp.productName.toString().ifBlank { "Bluetooth A2DP" }
            wiredHeadset != null -> wiredHeadset.productName.toString().ifBlank { "Casque filaire" }
            else -> "Haut-parleur"
        }

        val activeAllowed = when (mode) {
            EqTargetMode.ALL_OUTPUTS -> true
            EqTargetMode.ANY_BLUETOOTH -> activeA2dp != null || wiredHeadset != null
            EqTargetMode.ACTIVE_HEADSET_ONLY -> {
                val repoState = HeadsetRepository.state.value
                val expectedName = repoState.deviceName.trim()
                val profile = HeadsetProfileRegistry.profileById(repoState.activeProfileId)
                val nameMatch = activeA2dp != null && (
                    (expectedName.isNotBlank() && outputName.contains(expectedName, ignoreCase = true)) ||
                        profile.matchPatterns.any { outputName.contains(it, ignoreCase = true) }
                    )
                val rfcommMatch = repoState.connectionStatus == ConnectionStatus.CONNECTED &&
                    !repoState.isDemoMode &&
                    activeA2dp != null
                nameMatch || rfcommMatch
            }
        }
        return activeAllowed to outputName
    }

    private fun computeEffectiveBands(st: EmbeddedEqState): Pair<List<Float>, Float> {
        val autoScale = if (st.autoEqEnabled) st.autoEqStrength.coerceIn(0, 150) / 100f else 0f
        val bassNorm = st.bassBoostStrength.coerceIn(0, 100) / 100f
        val bassAt31 = bassNorm * 10.0f
        val combined = (0 until 10).map { i ->
            val autoGain = st.autoEqBandsDb.getOrElse(i) { 0f } * autoScale
            val eqGain = st.bandsDb.getOrElse(i) { 0f }
            val bassGain = when (i) {
                0 -> bassNorm * 10.0f // 31.5 Hz: up to +10 dB sub-bass
                1 -> bassNorm * 8.0f  // 63 Hz:   up to +8 dB punch
                2 -> bassNorm * 4.0f  // 125 Hz:  up to +4 dB warmth/body
                else -> 0f
            }
            (autoGain + eqGain + bassGain).coerceIn(-15f, 15f)
        }
        return combined to bassAt31
    }

    fun ensureAttachedAndApply() {
        val st = _state.value
        val (targetActive, outputName) = evaluateOutput()
        val (combinedBands, bass31) = computeEffectiveBands(st)
        val effectiveEnabled = st.enabled && targetActive
        val activeSessions = (setOf(0) + sessionDp.keys + sessionEq.keys).toList()
        var attachedCount = 0
        var anyControl = false
        var lastBackend = "—"
        var lastReadback = ""
        var lastError: String? = null

        activeSessions.forEach { sid ->
            val res = attachToSession(sid, effectiveEnabled, combinedBands)
            if (res.ok) {
                attachedCount++
                if (res.hasControl) anyControl = true
                if (sid == 0 || lastBackend == "—") {
                    lastBackend = res.backend
                    lastReadback = res.readback
                }
            } else if (sid == 0) {
                lastError = "Conflit effet global — désactivez Wavelet"
            }
        }

        _state.update {
            it.copy(
                combinedBandsDb = combinedBands,
                bassAddedDbAt31Hz = bass31,
                targetOutputActive = targetActive,
                activeOutputName = outputName,
                engineActive = effectiveEnabled && attachedCount > 0 && anyControl,
                hasControl = anyControl,
                backendName = lastBackend,
                readbackSummary = lastReadback,
                engineStatus = when {
                    !st.enabled -> "Désactivé"
                    !targetActive -> "En veille ($outputName)"
                    attachedCount > 0 && anyControl -> "Actif sur $outputName ($lastBackend)"
                    attachedCount > 0 -> "Contrôle audio repris par une autre app"
                    else -> lastError ?: "En attente d'une session audio"
                }
            )
        }
    }

    private data class AttachResult(
        val ok: Boolean,
        val hasControl: Boolean,
        val backend: String,
        val readback: String
    )

    private fun createDynamicsProcessing(sessionId: Int): DynamicsProcessing? {
        val priorities = listOf(1000, 100, 0)
        for (prio in priorities) {
            val created = runCatching {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    false, 0,
                    false, 0,
                    true, 10,
                    true
                ).build()
                DynamicsProcessing(prio, sessionId, config)
            }.onFailure { e ->
                Log.w(TAG, "DynamicsProcessing create prio=$prio session=$sessionId failed: ${e.message}")
            }.getOrNull()
            if (created != null) {
                Log.d(TAG, "DynamicsProcessing created session=$sessionId prio=$prio hasControl=${created.hasControl()}")
                return created
            }
        }
        return null
    }

    private fun attachToSession(
        sessionId: Int,
        effectiveEnabled: Boolean,
        effectiveBands: List<Float> = computeEffectiveBands(_state.value).first
    ): AttachResult {
        val st = _state.value

        // 1) Preferred: DynamicsProcessing 10-band float EQ + Limiter + stacked AutoEq + Bass Boost
        var dp = sessionDp[sessionId]
        if (dp != null && !runCatching { dp.hasControl() }.getOrDefault(false)) {
            Log.w(TAG, "DynamicsProcessing lost control on session=$sessionId -> recreating")
            runCatching { dp.release() }
            sessionDp.remove(sessionId)
            dp = null
        }
        if (dp == null) {
            dp = createDynamicsProcessing(sessionId)?.also { sessionDp[sessionId] = it }
        }

        if (dp != null) {
            val applied = runCatching {
                sessionBass.remove(sessionId)?.let { runCatching { it.release() } }
                sessionEq.remove(sessionId)?.let { runCatching { it.release() } }

                val eq = DynamicsProcessing.Eq(true, effectiveEnabled, 10)
                val maxBoost = effectiveBands.maxOrNull()?.coerceAtLeast(0f) ?: 0f
                // Light smart preamp so Bass Boost & presets feel unmistakably strong without clipping
                val preamp = if (effectiveEnabled && maxBoost > 1.5f) {
                    (-maxBoost * 0.25f).coerceAtLeast(-3.5f)
                } else 0f

                for (i in 0 until 10) {
                    val cutoff = if (i < 9) {
                        sqrt(BAND_FREQS_HZ[i] * BAND_FREQS_HZ[i + 1])
                    } else 20000f
                    eq.setBand(i, DynamicsProcessing.EqBand(true, cutoff, if (effectiveEnabled) effectiveBands[i] else 0f))
                }

                dp.setInputGainAllChannelsTo(preamp)
                dp.setPostEqAllChannelsTo(eq)
                for (i in 0 until 10) {
                    val cutoff = if (i < 9) {
                        sqrt(BAND_FREQS_HZ[i] * BAND_FREQS_HZ[i + 1])
                    } else 20000f
                    dp.setPostEqBandAllChannelsTo(
                        i,
                        DynamicsProcessing.EqBand(true, cutoff, if (effectiveEnabled) effectiveBands[i] else 0f)
                    )
                }
                dp.setLimiterAllChannelsTo(
                    DynamicsProcessing.Limiter(
                        true,
                        effectiveEnabled && st.limiterEnabled,
                        0,
                        1f,
                        60f,
                        4f,
                        -0.5f,
                        0f
                    )
                )
                dp.enabled = effectiveEnabled

                val b0 = dp.getPostEqBandByChannelIndex(0, 0).gain
                val b1 = dp.getPostEqBandByChannelIndex(0, 1).gain
                val b5 = dp.getPostEqBandByChannelIndex(0, 5).gain
                val b9 = dp.getPostEqBandByChannelIndex(0, 9).gain
                val ctrl = dp.hasControl()
                val readback = "31Hz=%+.1f 63Hz=%+.1f 1k=%+.1f 16k=%+.1f pré=%+.1f".format(b0, b1, b5, b9, preamp)
                Log.d(
                    TAG,
                    "DynamicsProcessing OK session=$sessionId enabled=${dp.enabled} ctrl=$ctrl " +
                        "autoEq=${st.autoEqEnabled}(${st.autoEqStrength}%) eq=${st.activePreset.id} bass=${st.bassBoostStrength}% $readback"
                )
                AttachResult(
                    ok = true,
                    hasControl = ctrl,
                    backend = "DynamicsProcessing 10b",
                    readback = readback
                )
            }.onFailure { e ->
                Log.w(TAG, "DynamicsProcessing apply error session=$sessionId: ${e.message}")
                runCatching { sessionDp.remove(sessionId)?.release() }
            }.getOrNull()

            if (applied != null) return applied
        }

        // 2) Fallback: standard Android Equalizer (5 bands) with full combined curve
        val eq = sessionEq[sessionId] ?: runCatching {
            Equalizer(1000, sessionId).also { sessionEq[sessionId] = it }
        }.onFailure { e ->
            Log.w(TAG, "Equalizer fallback session=$sessionId failed: ${e.message}")
        }.getOrNull()

        if (eq != null) {
            val eqRes = runCatching {
                val numBands = eq.numberOfBands.toInt()
                val minMb = eq.bandLevelRange[0].toInt()
                val maxMb = eq.bandLevelRange[1].toInt()
                for (b in 0 until numBands) {
                    val centerHz = eq.getCenterFreq(b.toShort()) / 1000f
                    val nearestIdx = BAND_FREQS_HZ.indices.minByOrNull {
                        abs(BAND_FREQS_HZ[it] - centerHz)
                    } ?: 0
                    val mb = (effectiveBands.getOrElse(nearestIdx) { 0f } * 100f).toInt().coerceIn(minMb, maxMb)
                    eq.setBandLevel(b.toShort(), mb.toShort())
                }
                eq.enabled = effectiveEnabled
                val ctrl = eq.hasControl()
                val b0Db = eq.getBandLevel(0) / 100f
                val readback = "EQ ${numBands}b (B0=%+.1fdB)".format(b0Db)
                Log.d(TAG, "Equalizer fallback OK session=$sessionId enabled=$effectiveEnabled ctrl=$ctrl $readback")
                AttachResult(
                    ok = true,
                    hasControl = ctrl,
                    backend = "EQ système ${numBands}b",
                    readback = readback
                )
            }.getOrNull()
            if (eqRes != null) return eqRes
        }

        return AttachResult(ok = false, hasControl = false, backend = "Indisponible", readback = "")
    }

    fun release() {
        sessionDp.values.forEach { runCatching { it.release() } }
        sessionEq.values.forEach { runCatching { it.release() } }
        sessionBass.values.forEach { runCatching { it.release() } }
        sessionDp.clear()
        sessionEq.clear()
        sessionBass.clear()
    }
}

package fr.ch720n.pulse.protocol

import java.io.ByteArrayOutputStream
import java.util.UUID

/**
 * Sony Tandem v2 RFCOMM protocol codec.
 * Verified directly from com.sony.songpal.mdr v13.4.0 bytecode:
 *   - Lwl0/i$b; (UUID 956C7B26-D49A-4BA8-B03F-B17D393CB6E2)
 *   - Lbm0/a;, Lbm0/b;, Lbm0/e; (framing 0x3E ... 0x3C, escape 0x3D XOR 0x10)
 *   - Lmo0/f; (8-bit additive checksum)
 *   - v2/table1/Command & v2/table2/Command
 *   - Ldn0/z0$b;, Ldn0/f1$b;, Ldn0/i1$b;, Ldn0/h1$b;, Lfn0/i;, Lfn0/l;
 */
object TandemV2Protocol {

    val TANDEM_V2_UUID: UUID = UUID.fromString("956C7B26-D49A-4BA8-B03F-B17D393CB6E2")
    val TANDEM_V1_UUID: UUID = UUID.fromString("96CC203E-5068-46ad-B32D-E316F5E069BA")
    val AIROHA_FOTA_SPP_UUID: UUID = UUID.fromString("8901dfa8-5c7e-4d8f-9f0c-c2b70683f5f0")

    const val START_MARKER: Byte = 0x3E
    const val END_MARKER: Byte = 0x3C
    const val ESCAPE_BYTE: Byte = 0x3D
    const val ESCAPE_MASK: Int = 0x10

    // DataType (verified in DataType enum)
    const val DATA_TYPE_ACK: Byte = 0x01
    const val DATA_TYPE_DATA_MDR: Byte = 0x0C       // table 1
    const val DATA_TYPE_DATA_COMMON: Byte = 0x0D
    const val DATA_TYPE_DATA_MDR_NO2: Byte = 0x0E   // table 2

    // Table 1 Commands (verified in v2/table1/Command)
    const val CMD_CONNECT_GET_PROTOCOL_INFO: Byte = 0x00
    const val CMD_CONNECT_RET_PROTOCOL_INFO: Byte = 0x01
    const val CMD_CONNECT_GET_CAPABILITY_INFO: Byte = 0x02
    const val CMD_CONNECT_RET_CAPABILITY_INFO: Byte = 0x03
    const val CMD_CONNECT_GET_DEVICE_INFO: Byte = 0x04
    const val CMD_CONNECT_RET_DEVICE_INFO: Byte = 0x05
    const val CMD_CONNECT_GET_SUPPORT_FUNCTION: Byte = 0x06
    const val CMD_CONNECT_RET_SUPPORT_FUNCTION: Byte = 0x07

    const val CMD_COMMON_GET_CAPABILITY: Byte = 0x10
    const val CMD_COMMON_GET_STATUS: Byte = 0x12
    const val CMD_COMMON_RET_STATUS: Byte = 0x13
    const val CMD_COMMON_NTFY_STATUS: Byte = 0x15

    const val CMD_POWER_GET_CAPABILITY: Byte = 0x20
    const val CMD_POWER_GET_STATUS: Byte = 0x22
    const val CMD_POWER_RET_STATUS: Byte = 0x23
    const val CMD_POWER_NTFY_STATUS: Byte = 0x25

    const val CMD_EQEBB_GET_CAPABILITY: Byte = 0x50
    const val CMD_EQEBB_RET_CAPABILITY: Byte = 0x51
    const val CMD_EQEBB_GET_PARAM: Byte = 0x56
    const val CMD_EQEBB_RET_PARAM: Byte = 0x57
    const val CMD_EQEBB_SET_PARAM: Byte = 0x58
    const val CMD_EQEBB_NTFY_PARAM: Byte = 0x59

    const val CMD_NCASM_GET_CAPABILITY: Byte = 0x60
    const val CMD_NCASM_RET_CAPABILITY: Byte = 0x61
    const val CMD_NCASM_GET_STATUS: Byte = 0x62
    const val CMD_NCASM_RET_STATUS: Byte = 0x63
    const val CMD_NCASM_NTFY_STATUS: Byte = 0x65
    const val CMD_NCASM_GET_PARAM: Byte = 0x66
    const val CMD_NCASM_RET_PARAM: Byte = 0x67
    const val CMD_NCASM_SET_PARAM: Byte = 0x68
    const val CMD_NCASM_NTFY_PARAM: Byte = 0x69

    const val CMD_AUDIO_GET_CAPABILITY: Byte = 0xE0.toByte()
    const val CMD_AUDIO_RET_CAPABILITY: Byte = 0xE1.toByte()
    const val CMD_AUDIO_GET_PARAM: Byte = 0xE6.toByte()
    const val CMD_AUDIO_RET_PARAM: Byte = 0xE7.toByte()
    const val CMD_AUDIO_SET_PARAM: Byte = 0xE8.toByte()
    const val CMD_AUDIO_NTFY_PARAM: Byte = 0xE9.toByte()

    const val CMD_SYSTEM_GET_CAPABILITY: Byte = 0xF0.toByte()
    const val CMD_SYSTEM_RET_CAPABILITY: Byte = 0xF1.toByte()
    const val CMD_SYSTEM_GET_PARAM: Byte = 0xF6.toByte()
    const val CMD_SYSTEM_RET_PARAM: Byte = 0xF7.toByte()
    const val CMD_SYSTEM_SET_PARAM: Byte = 0xF8.toByte()
    const val CMD_SYSTEM_NTFY_PARAM: Byte = 0xF9.toByte()

    // DeviceInfoType (v2/table1/connect/param/DeviceInfoType)
    const val DEVICE_INFO_MODEL_NAME: Byte = 0x01
    const val DEVICE_INFO_FW_VERSION: Byte = 0x02
    const val DEVICE_INFO_SERIES_AND_COLOR: Byte = 0x03

    // CommonInquiredType (v2/table1/common/param/CommonInquiredType)
    const val COMMON_AUDIO_CODEC: Byte = 0x02
    const val COMMON_UPSCALING_EFFECT: Byte = 0x03

    // PowerInquiredType
    const val POWER_BATTERY: Byte = 0x00

    // EqEbbInquiredType
    const val EQ_PRESET_EQ: Byte = 0x00

    // AudioInquiredType
    const val AUDIO_CONNECTION_MODE: Byte = 0x00

    // SystemInquiredType
    const val SYSTEM_ASSIGNABLE_SETTINGS: Byte = 0x03
    const val SYSTEM_QUICK_ACCESS: Byte = 0x0D

    // NcAsmInquiredType (verified in v2/table1/ncasm/param/NcAsmInquiredType)
    const val NCASM_NC_ON_OFF: Byte = 0x01
    const val NCASM_NC_ON_OFF_ASM_ON_OFF: Byte = 0x11
    const val NCASM_NC_MODE_ASM_ON_OFF: Byte = 0x12
    const val NCASM_NC_ON_OFF_ASM_SEAMLESS: Byte = 0x13
    const val NCASM_NC_MODE_ASM_SEAMLESS: Byte = 0x14
    const val NCASM_MODE_AUTO_ASM_SEAMLESS: Byte = 0x15
    const val NCASM_MODE_DUAL_SINGLE_ASM_SEAMLESS: Byte = 0x16
    const val NCASM_MODE_DUAL_ASM_SEAMLESS: Byte = 0x17
    const val NCASM_MODE_NCSS_ASM_DUAL: Byte = 0x18
    const val NCASM_MODE_DUAL_ASM_SEAMLESS_NA: Byte = 0x19
    const val NCASM_ASM_ON_OFF: Byte = 0x21
    const val NCASM_ASM_SEAMLESS: Byte = 0x22
    const val NCASM_AMB_TOGGLE: Byte = 0x30

    /**
     * Maps a FunctionType byte reported by CONNECT_RET_SUPPORT_FUNCTION (0x07)
     * directly to its corresponding NcAsmInquiredType byte.
     * Verified from FunctionType enum in com.sony.songpal.mdr v13.4.0.
     */
    fun ncAsmTypeForFunctionType(fnCode: Int): Byte? = when (fnCode) {
        0x61 -> NCASM_NC_ON_OFF
        0x62 -> NCASM_NC_ON_OFF_ASM_ON_OFF
        0x63 -> NCASM_NC_MODE_ASM_ON_OFF
        0x64 -> NCASM_NC_ON_OFF_ASM_SEAMLESS
        0x65 -> NCASM_NC_MODE_ASM_SEAMLESS
        0x66 -> NCASM_ASM_ON_OFF
        0x67 -> NCASM_ASM_SEAMLESS
        0x68 -> NCASM_MODE_AUTO_ASM_SEAMLESS
        0x6A -> NCASM_MODE_DUAL_SINGLE_ASM_SEAMLESS
        0x6B -> NCASM_MODE_DUAL_ASM_SEAMLESS
        0x6C -> NCASM_MODE_NCSS_ASM_DUAL
        0x6D -> NCASM_MODE_DUAL_ASM_SEAMLESS_NA
        else -> null
    }

    // ValueChangeStatus
    const val VALUE_CHANGED: Byte = 0x01
    const val VALUE_FIXED: Byte = 0x00

    // NcAsmOnOffValue
    const val ON_OFF_OFF: Byte = 0x00
    const val ON_OFF_ON: Byte = 0x01

    // NcAsmMode
    const val MODE_NC: Byte = 0x00
    const val MODE_ASM: Byte = 0x01

    // NcValue
    const val NC_VAL_OFF: Byte = 0x00
    const val NC_VAL_ON_SINGLE: Byte = 0x01
    const val NC_VAL_ON_DUAL: Byte = 0x02

    // AmbientSoundMode
    const val ASM_NORMAL: Byte = 0x00
    const val ASM_VOICE: Byte = 0x01

    data class Frame(
        val dataType: Byte,
        val seqNo: Byte,
        val payload: ByteArray
    )

    fun checksum(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size): Byte {
        var sum = 0
        for (i in offset until offset + length) {
            sum += (bytes[i].toInt() and 0xFF)
        }
        return (sum and 0xFF).toByte()
    }

    fun escape(raw: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(raw.size + 8)
        for (b in raw) {
            if (b == START_MARKER || b == END_MARKER || b == ESCAPE_BYTE) {
                out.write(ESCAPE_BYTE.toInt())
                out.write((b.toInt() and 0xFF) xor ESCAPE_MASK)
            } else {
                out.write(b.toInt() and 0xFF)
            }
        }
        return out.toByteArray()
    }

    fun unescape(escaped: ByteArray): ByteArray? {
        val out = ByteArrayOutputStream(escaped.size)
        var i = 0
        while (i < escaped.size) {
            val b = escaped[i]
            if (b == ESCAPE_BYTE) {
                if (i + 1 >= escaped.size) return null
                out.write((escaped[i + 1].toInt() and 0xFF) xor ESCAPE_MASK)
                i += 2
            } else {
                out.write(b.toInt() and 0xFF)
                i += 1
            }
        }
        return out.toByteArray()
    }

    fun encodeFrame(dataType: Byte, seqNo: Byte, payload: ByteArray): ByteArray {
        val body = ByteArrayOutputStream(6 + payload.size + 1)
        body.write(dataType.toInt() and 0xFF)
        body.write(seqNo.toInt() and 0xFF)
        val len = payload.size
        body.write((len ushr 24) and 0xFF)
        body.write((len ushr 16) and 0xFF)
        body.write((len ushr 8) and 0xFF)
        body.write(len and 0xFF)
        body.write(payload)
        val headerAndPayload = body.toByteArray()
        val chk = checksum(headerAndPayload)
        body.write(chk.toInt() and 0xFF)

        val escaped = escape(body.toByteArray())
        val frame = ByteArray(escaped.size + 2)
        frame[0] = START_MARKER
        System.arraycopy(escaped, 0, frame, 1, escaped.size)
        frame[frame.size - 1] = END_MARKER
        return frame
    }

    fun encodeAck(seqNo: Byte): ByteArray {
        return encodeFrame(DATA_TYPE_ACK, seqNo, ByteArray(0))
    }

    fun decodeFrame(escapedInner: ByteArray): Frame? {
        val raw = unescape(escapedInner) ?: return null
        if (raw.size < 7) return null
        val receivedChk = raw[raw.size - 1]
        val computedChk = checksum(raw, 0, raw.size - 1)
        if (receivedChk != computedChk) return null
        val dataType = raw[0]
        val seqNo = raw[1]
        val len = ((raw[2].toInt() and 0xFF) shl 24) or
            ((raw[3].toInt() and 0xFF) shl 16) or
            ((raw[4].toInt() and 0xFF) shl 8) or
            (raw[5].toInt() and 0xFF)
        if (len < 0 || 6 + len + 1 != raw.size) return null
        val payload = raw.copyOfRange(6, 6 + len)
        return Frame(dataType, seqNo, payload)
    }

    // Payload builders
    fun getProtocolInfo(): ByteArray = byteArrayOf(CMD_CONNECT_GET_PROTOCOL_INFO, 0x00)
    fun getCapabilityInfo(): ByteArray = byteArrayOf(CMD_CONNECT_GET_CAPABILITY_INFO, 0x00)
    fun getDeviceInfo(type: Byte): ByteArray = byteArrayOf(CMD_CONNECT_GET_DEVICE_INFO, type)
    fun getSupportFunction(): ByteArray = byteArrayOf(CMD_CONNECT_GET_SUPPORT_FUNCTION, 0x00)
    fun getBatteryStatus(): ByteArray = byteArrayOf(CMD_POWER_GET_STATUS, POWER_BATTERY)
    fun getCommonStatus(type: Byte): ByteArray = byteArrayOf(CMD_COMMON_GET_STATUS, type)
    fun getNcAsmCapability(inquiredType: Byte): ByteArray =
        byteArrayOf(CMD_NCASM_GET_CAPABILITY, inquiredType)
    fun getNcAsmParam(inquiredType: Byte): ByteArray =
        byteArrayOf(CMD_NCASM_GET_PARAM, inquiredType)
    fun getNcAmbToggleParam(): ByteArray =
        byteArrayOf(CMD_NCASM_GET_PARAM, NCASM_AMB_TOGGLE)
    fun setNcAmbToggleParam(functionCode: Byte): ByteArray =
        byteArrayOf(CMD_NCASM_SET_PARAM, NCASM_AMB_TOGGLE, functionCode)
    fun getEqParam(): ByteArray = byteArrayOf(CMD_EQEBB_GET_PARAM, EQ_PRESET_EQ)
    fun getAudioParam(): ByteArray = byteArrayOf(CMD_AUDIO_GET_PARAM, AUDIO_CONNECTION_MODE)
    fun getSystemCapability(type: Byte): ByteArray = byteArrayOf(CMD_SYSTEM_GET_CAPABILITY, type)

    /**
     * Builds NCASM_SET_PARAM for the EXACT inquiredType reported by the connected headset.
     * Byte layouts verified directly against Sony Lfn0 payload encoders:
     *   - 0x17 (MODE_DUAL_ASM_SEAMLESS, Lfn0/f):            7B [0x68, 0x17, 0x01, onOff, ncAsmMode, asmMode, asmLevel]
     *   - 0x18 (MODE_NCSS_ASM_DUAL, Lfn0/m):                7B [0x68, 0x18, 0x01, onOff, ncNcssAsmMode, asmMode, asmLevel]
     *   - 0x19 (MODE_DUAL_ASM_SEAMLESS_NA, Lfn0/g):         9B [0x68, 0x19, 0x01, onOff, ncAsmMode, asmMode, asmLevel, naMode, naSens]
     *   - 0x15 (MODE_AUTO_ASM_SEAMLESS, Lfn0/i):            8B [0x68, 0x15, 0x01, onOff, ncAsmMode, ncValue, asmMode, asmLevel]
     *   - 0x16 (MODE_DUAL_SINGLE_ASM_SEAMLESS, Lfn0/h):     8B [0x68, 0x16, 0x01, onOff, ncAsmMode, ncValue, asmMode, asmLevel]
     *   - 0x14 (NC_MODE_ASM_SEAMLESS, Lfn0/l):              7B [0x68, 0x14, 0x01, onOff, ncValue, asmMode, asmLevel]
     *   - 0x13 (NC_ON_OFF_ASM_SEAMLESS, Lfn0/p):            7B [0x68, 0x13, 0x01, onOff, ncOnOff, asmMode, asmLevel]
     *   - 0x12 (NC_MODE_ASM_ON_OFF, Lfn0/k):                7B [0x68, 0x12, 0x01, onOff, ncValue, asmMode, asmOnOff]
     *   - 0x11 (NC_ON_OFF_ASM_ON_OFF, Lfn0/o):              7B [0x68, 0x11, 0x01, onOff, ncOnOff, asmMode, asmOnOff]
     *   - 0x01 (NC_ON_OFF, Lfn0/n):                         5B [0x68, 0x01, 0x01, onOff, ncOnOff]
     */
    fun setNcAsmParam(
        inquiredType: Byte,
        mode: fr.ch720n.pulse.model.NoiseMode,
        ambientLevel: Int,
        focusOnVoice: Boolean
    ): ByteArray {
        val clampedLevel = ambientLevel.coerceIn(1, 20).toByte()
        val asmMode = if (focusOnVoice) ASM_VOICE else ASM_NORMAL
        val isOn = if (mode == fr.ch720n.pulse.model.NoiseMode.OFF) ON_OFF_OFF else ON_OFF_ON
        val ncAsmMode = if (mode == fr.ch720n.pulse.model.NoiseMode.AMBIENT) MODE_ASM else MODE_NC
        val ncValue = when (mode) {
            fr.ch720n.pulse.model.NoiseMode.ANC -> NC_VAL_ON_DUAL
            fr.ch720n.pulse.model.NoiseMode.AMBIENT -> NC_VAL_OFF
            fr.ch720n.pulse.model.NoiseMode.OFF -> NC_VAL_OFF
        }
        val asmLevelForMode = if (mode == fr.ch720n.pulse.model.NoiseMode.AMBIENT) clampedLevel else 0x00.toByte()

        return when (inquiredType) {
            // 7-byte Dual NC (NO NcValue byte!) — WH-CH720N / WF-C700N / WH-1000XM5 family
            NCASM_MODE_DUAL_ASM_SEAMLESS, NCASM_MODE_NCSS_ASM_DUAL -> byteArrayOf(
                CMD_NCASM_SET_PARAM, inquiredType, VALUE_CHANGED, isOn,
                ncAsmMode, asmMode, asmLevelForMode
            )
            // 9-byte Dual NC with Noise Adaptation
            NCASM_MODE_DUAL_ASM_SEAMLESS_NA -> byteArrayOf(
                CMD_NCASM_SET_PARAM, inquiredType, VALUE_CHANGED, isOn,
                ncAsmMode, asmMode, asmLevelForMode,
                0x01, 0x00 // NoiseAdaptiveMode.OFF, NoiseAdaptiveSensitivity.STANDARD
            )
            // 8-byte Auto / Dual-Single NC (includes NcValue byte)
            NCASM_MODE_AUTO_ASM_SEAMLESS, NCASM_MODE_DUAL_SINGLE_ASM_SEAMLESS -> byteArrayOf(
                CMD_NCASM_SET_PARAM, inquiredType, VALUE_CHANGED, isOn,
                ncAsmMode, ncValue, asmMode, asmLevelForMode
            )
            // 7-byte NC mode switch + ASM seamless
            NCASM_NC_MODE_ASM_SEAMLESS -> byteArrayOf(
                CMD_NCASM_SET_PARAM, inquiredType, VALUE_CHANGED, isOn,
                ncValue, asmMode, asmLevelForMode
            )
            // 7-byte NC mode switch + ASM on/off
            NCASM_NC_MODE_ASM_ON_OFF -> byteArrayOf(
                CMD_NCASM_SET_PARAM, inquiredType, VALUE_CHANGED, isOn,
                ncValue, asmMode,
                if (mode == fr.ch720n.pulse.model.NoiseMode.AMBIENT) ON_OFF_ON else ON_OFF_OFF
            )
            // 7-byte NC on/off + ASM seamless
            NCASM_NC_ON_OFF_ASM_SEAMLESS -> byteArrayOf(
                CMD_NCASM_SET_PARAM, inquiredType, VALUE_CHANGED, isOn,
                if (mode == fr.ch720n.pulse.model.NoiseMode.ANC) ON_OFF_ON else ON_OFF_OFF,
                asmMode, asmLevelForMode
            )
            // 7-byte NC on/off + ASM on/off
            NCASM_NC_ON_OFF_ASM_ON_OFF -> byteArrayOf(
                CMD_NCASM_SET_PARAM, inquiredType, VALUE_CHANGED, isOn,
                if (mode == fr.ch720n.pulse.model.NoiseMode.ANC) ON_OFF_ON else ON_OFF_OFF,
                asmMode,
                if (mode == fr.ch720n.pulse.model.NoiseMode.AMBIENT) ON_OFF_ON else ON_OFF_OFF
            )
            // 5-byte simple NC on/off
            NCASM_NC_ON_OFF -> byteArrayOf(
                CMD_NCASM_SET_PARAM, inquiredType, VALUE_CHANGED, isOn,
                if (mode == fr.ch720n.pulse.model.NoiseMode.ANC) ON_OFF_ON else ON_OFF_OFF
            )
            // Fallback: 7-byte Dual NC (0x17) layout
            else -> byteArrayOf(
                CMD_NCASM_SET_PARAM, NCASM_MODE_DUAL_ASM_SEAMLESS, VALUE_CHANGED, isOn,
                ncAsmMode, asmMode, asmLevelForMode
            )
        }
    }

    fun setEqPreset(presetCode: Byte): ByteArray {
        return byteArrayOf(CMD_EQEBB_SET_PARAM, EQ_PRESET_EQ, presetCode, 0x00)
    }

    /**
     * Custom 5-band EQ + Clear Bass (-10..+10 encoded with +10 offset: 0..20).
     */
    fun setCustomEq(clearBass: Int, bands: List<Int>): ByteArray {
        val out = ByteArrayOutputStream(9)
        out.write(CMD_EQEBB_SET_PARAM.toInt())
        out.write(EQ_PRESET_EQ.toInt())
        out.write(0xA0) // EqPresetId.CUSTOM
        out.write(6)    // 1 bass + 5 bands
        out.write((clearBass.coerceIn(-10, 10) + 10))
        for (i in 0 until 5) {
            val g = bands.getOrElse(i) { 0 }.coerceIn(-10, 10)
            out.write(g + 10)
        }
        return out.toByteArray()
    }

    fun setAudioPriority(priorityCode: Byte): ByteArray {
        return byteArrayOf(CMD_AUDIO_SET_PARAM, AUDIO_CONNECTION_MODE, priorityCode)
    }

    fun codecName(code: Byte): String = when (code) {
        0x01.toByte() -> "SBC"
        0x02.toByte() -> "AAC"
        0x10.toByte() -> "LDAC"
        0x20.toByte() -> "aptX"
        0x21.toByte() -> "aptX HD"
        0x30.toByte() -> "LC3"
        else -> "0x%02X".format(code)
    }

    fun upscalingName(code: Byte): String = when (code) {
        0x00.toByte() -> "DSEE HX"
        0x01.toByte() -> "DSEE"
        0x02.toByte() -> "DSEE HX AI"
        0x03.toByte() -> "DSEE Ultimate"
        else -> "—"
    }

    fun commandName(cmd: Byte): String = when (cmd) {
        CMD_CONNECT_GET_PROTOCOL_INFO -> "PROTOCOL_INFO?"
        CMD_CONNECT_RET_PROTOCOL_INFO -> "PROTOCOL_INFO"
        CMD_CONNECT_GET_CAPABILITY_INFO -> "CAPABILITY_INFO?"
        CMD_CONNECT_RET_CAPABILITY_INFO -> "CAPABILITY_INFO"
        CMD_CONNECT_GET_DEVICE_INFO -> "DEVICE_INFO?"
        CMD_CONNECT_RET_DEVICE_INFO -> "DEVICE_INFO"
        CMD_CONNECT_GET_SUPPORT_FUNCTION -> "SUPPORT_FN?"
        CMD_CONNECT_RET_SUPPORT_FUNCTION -> "SUPPORT_FN"
        CMD_COMMON_GET_STATUS -> "COMMON_STATUS?"
        CMD_COMMON_RET_STATUS -> "COMMON_STATUS"
        CMD_COMMON_NTFY_STATUS -> "COMMON_NTFY"
        CMD_POWER_GET_STATUS -> "BATTERY?"
        CMD_POWER_RET_STATUS -> "BATTERY"
        CMD_POWER_NTFY_STATUS -> "BATTERY_NTFY"
        CMD_EQEBB_GET_PARAM -> "EQ_GET"
        CMD_EQEBB_RET_PARAM -> "EQ_RET"
        CMD_EQEBB_SET_PARAM -> "EQ_SET"
        CMD_EQEBB_NTFY_PARAM -> "EQ_NTFY"
        CMD_NCASM_GET_CAPABILITY -> "NCASM_CAP?"
        CMD_NCASM_RET_CAPABILITY -> "NCASM_CAP"
        CMD_NCASM_GET_PARAM -> "NCASM_GET"
        CMD_NCASM_RET_PARAM -> "NCASM_RET"
        CMD_NCASM_SET_PARAM -> "NCASM_SET"
        CMD_NCASM_NTFY_PARAM -> "NCASM_NTFY"
        CMD_AUDIO_GET_PARAM -> "AUDIO_GET"
        CMD_AUDIO_RET_PARAM -> "AUDIO_RET"
        CMD_AUDIO_SET_PARAM -> "AUDIO_SET"
        CMD_AUDIO_NTFY_PARAM -> "AUDIO_NTFY"
        CMD_SYSTEM_GET_CAPABILITY -> "SYS_CAP?"
        CMD_SYSTEM_RET_CAPABILITY -> "SYS_CAP"
        CMD_SYSTEM_NTFY_PARAM -> "SYS_NTFY"
        else -> "CMD_0x%02X".format(cmd)
    }

    fun toHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it) }

    /**
     * Streaming byte-by-byte frame extractor for RFCOMM InputStream.
     */
    class FrameParser {
        private val buffer = ByteArrayOutputStream(256)
        private var inFrame = false

        fun feed(bytes: ByteArray, length: Int, onFrame: (Frame) -> Unit) {
            for (i in 0 until length) {
                val b = bytes[i]
                if (!inFrame) {
                    if (b == START_MARKER) {
                        buffer.reset()
                        inFrame = true
                    }
                } else {
                    if (b == END_MARKER) {
                        val inner = buffer.toByteArray()
                        buffer.reset()
                        inFrame = false
                        decodeFrame(inner)?.let(onFrame)
                    } else if (b == START_MARKER) {
                        buffer.reset()
                    } else {
                        buffer.write(b.toInt() and 0xFF)
                    }
                }
            }
        }
    }
}

package fr.ch720n.pulse.model

enum class AutomationTriggerType(val id: String, val label: String, val shortLabel: String) {
    LOCATION("location", "Lieu précis (GPS)", "Lieu"),
    NOTIFICATION("notification", "Notification reçue", "Notification"),
    RINGER_MODE("ringer", "Mode silencieux / DND", "Silencieux"),
    PHONE_EVENT("phone_event", "Événement téléphone", "Événement"),
    TIME_WINDOW("time_window", "Plage horaire", "Horaire")
}

enum class RingerTriggerMode(val id: String, val label: String) {
    SILENT("silent", "Mode silencieux"),
    VIBRATE("vibrate", "Mode vibreur"),
    DND_ON("dnd_on", "Ne pas déranger activé"),
    NORMAL("normal", "Sonnerie normale")
}

enum class PhoneEventKind(val id: String, val label: String) {
    POWER_CONNECTED("power_connected", "Chargeur branché"),
    POWER_DISCONNECTED("power_disconnected", "Chargeur débranché"),
    SCREEN_OFF("screen_off", "Écran éteint"),
    SCREEN_ON("screen_on", "Écran allumé")
}

enum class AutomationActionType(val id: String, val label: String) {
    SET_ANC("anc", "Activer Réduction de bruit"),
    SET_AMBIENT("ambient", "Activer Son ambiant"),
    SET_OFF("off", "Désactiver (Off)"),
    SET_EQ_BASS("eq_bass", "EQ : Bass Boost"),
    SET_EQ_VOCAL("eq_vocal", "EQ : Vocal"),
    SET_EQ_OFF("eq_off", "EQ : Off")
}

data class AutomationRule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val triggerType: AutomationTriggerType,
    // Location trigger fields
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radiusMeters: Int = 150,
    val locationLabel: String = "",
    val triggerOnEnter: Boolean = true,
    // Notification trigger fields
    val notificationPackage: String = "", // empty = any app
    val notificationKeyword: String = "", // empty = any text
    // Ringer trigger field
    val ringerMode: RingerTriggerMode = RingerTriggerMode.SILENT,
    // Phone event field
    val phoneEvent: PhoneEventKind = PhoneEventKind.POWER_CONNECTED,
    // Time window fields (minutes since midnight)
    val startHour: Int = 22,
    val startMinute: Int = 0,
    val endHour: Int = 7,
    val endMinute: Int = 0,
    // Action fields
    val actionType: AutomationActionType = AutomationActionType.SET_ANC,
    val ambientLevel: Int = 15,
    val restoreAfterSeconds: Int = 0, // 0 = permanent
    // Runtime metadata
    val lastTriggeredAt: Long = 0L
)

package fr.ch720n.pulse.data

import android.content.Context
import fr.ch720n.pulse.model.AutomationActionType
import fr.ch720n.pulse.model.AutomationRule
import fr.ch720n.pulse.model.AutomationTriggerType
import fr.ch720n.pulse.model.PhoneEventKind
import fr.ch720n.pulse.model.RingerTriggerMode
import org.json.JSONArray
import org.json.JSONObject

class AutomationStore(context: Context) {
    private val prefs = context.getSharedPreferences("ch720n_automations", Context.MODE_PRIVATE)

    var masterEnabled: Boolean
        get() = prefs.getBoolean("master_enabled", true)
        set(value) = prefs.edit().putBoolean("master_enabled", value).apply()

    fun loadRules(): List<AutomationRule> {
        val raw = prefs.getString("rules_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val trigger = AutomationTriggerType.entries.firstOrNull {
                        it.id == o.optString("triggerType")
                    } ?: continue
                    val action = AutomationActionType.entries.firstOrNull {
                        it.id == o.optString("actionType")
                    } ?: AutomationActionType.SET_ANC
                    val ringer = RingerTriggerMode.entries.firstOrNull {
                        it.id == o.optString("ringerMode")
                    } ?: RingerTriggerMode.SILENT
                    val event = PhoneEventKind.entries.firstOrNull {
                        it.id == o.optString("phoneEvent")
                    } ?: PhoneEventKind.POWER_CONNECTED

                    add(
                        AutomationRule(
                            id = o.getString("id"),
                            name = o.optString("name", "Règle"),
                            enabled = o.optBoolean("enabled", true),
                            triggerType = trigger,
                            latitude = o.optDouble("lat", 0.0),
                            longitude = o.optDouble("lon", 0.0),
                            radiusMeters = o.optInt("radius", 150),
                            locationLabel = o.optString("locLabel", ""),
                            triggerOnEnter = o.optBoolean("onEnter", true),
                            notificationPackage = o.optString("notifPkg", ""),
                            notificationKeyword = o.optString("notifKw", ""),
                            ringerMode = ringer,
                            phoneEvent = event,
                            startHour = o.optInt("startH", 22),
                            startMinute = o.optInt("startM", 0),
                            endHour = o.optInt("endH", 7),
                            endMinute = o.optInt("endM", 0),
                            actionType = action,
                            ambientLevel = o.optInt("ambientLevel", 15),
                            restoreAfterSeconds = o.optInt("restoreSec", 0),
                            lastTriggeredAt = o.optLong("lastTriggered", 0L)
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    fun saveRules(rules: List<AutomationRule>) {
        val arr = JSONArray()
        rules.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("name", r.name)
                    put("enabled", r.enabled)
                    put("triggerType", r.triggerType.id)
                    put("lat", r.latitude)
                    put("lon", r.longitude)
                    put("radius", r.radiusMeters)
                    put("locLabel", r.locationLabel)
                    put("onEnter", r.triggerOnEnter)
                    put("notifPkg", r.notificationPackage)
                    put("notifKw", r.notificationKeyword)
                    put("ringerMode", r.ringerMode.id)
                    put("phoneEvent", r.phoneEvent.id)
                    put("startH", r.startHour)
                    put("startM", r.startMinute)
                    put("endH", r.endHour)
                    put("endM", r.endMinute)
                    put("actionType", r.actionType.id)
                    put("ambientLevel", r.ambientLevel)
                    put("restoreSec", r.restoreAfterSeconds)
                    put("lastTriggered", r.lastTriggeredAt)
                }
            )
        }
        prefs.edit().putString("rules_json", arr.toString()).apply()
    }
}

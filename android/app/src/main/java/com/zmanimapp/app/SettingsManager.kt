package com.zmanimapp.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ZmanimSettings(
    val mainScreenZmanim: List<String> = ZmanimConfig.DEFAULT_MAIN_SCREEN_ZMANIM,
    val nextZmanNotification: Boolean = false,
    val shabbatReminderMinutes: Int = 0,
    val offlineDays: Int = 0,
    val useHebrewCalendar: Boolean = false,
    /** Degrees below the horizon the user picked, by zman key. */
    val customDegrees: Map<String, Double> = emptyMap(),
    /** Minutes before the zman to ring, by zman key. */
    val zmanAlarms: Map<String, Int> = emptyMap(),
    val alarmsSkipShabbos: Boolean = true
)

object SettingsManager {
    private const val PREFS_NAME = "CapacitorStorage"
    private const val KEY = "zmanim_settings"

    fun load(context: Context): ZmanimSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null) ?: return ZmanimSettings()
        return try {
            val obj = JSONObject(raw)
            val zmanimArray = obj.optJSONArray("mainScreenZmanim")
            val zmanimList = if (zmanimArray != null) {
                (0 until zmanimArray.length()).map { zmanimArray.getString(it) }
            } else ZmanimConfig.DEFAULT_MAIN_SCREEN_ZMANIM

            ZmanimSettings(
                mainScreenZmanim = zmanimList,
                nextZmanNotification = obj.optBoolean("nextZmanNotification", false),
                shabbatReminderMinutes = obj.optInt("shabbatReminderMinutes", 0),
                offlineDays = obj.optInt("offlineDays", 0),
                useHebrewCalendar = obj.optBoolean("useHebrewCalendar", false),
                customDegrees = obj.optJSONObject("customDegrees")?.let { o ->
                    o.keys().asSequence().associateWith { o.getDouble(it) }
                } ?: emptyMap(),
                zmanAlarms = obj.optJSONObject("zmanAlarms")?.let { o ->
                    o.keys().asSequence().associateWith { o.getInt(it) }
                } ?: emptyMap(),
                alarmsSkipShabbos = obj.optBoolean("alarmsSkipShabbos", true)
            )
        } catch (e: Exception) {
            ZmanimSettings()
        }
    }

    fun save(context: Context, settings: ZmanimSettings) {
        val obj = JSONObject()
        obj.put("mainScreenZmanim", JSONArray(settings.mainScreenZmanim))
        obj.put("nextZmanNotification", settings.nextZmanNotification)
        obj.put("shabbatReminderMinutes", settings.shabbatReminderMinutes)
        obj.put("offlineDays", settings.offlineDays)
        obj.put("useHebrewCalendar", settings.useHebrewCalendar)
        obj.put("customDegrees", JSONObject(settings.customDegrees))
        obj.put("zmanAlarms", JSONObject(settings.zmanAlarms))
        obj.put("alarmsSkipShabbos", settings.alarmsSkipShabbos)

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY, obj.toString()).apply()
    }
}
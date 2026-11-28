package ru.badkiko.ubergal

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import org.json.JSONArray
import java.time.LocalDate
import java.time.LocalTime
import java.io.IOException

private val Context.plannerStore by preferencesDataStore("planner")
private val planKey = stringPreferencesKey("plan_v1")

class Store(context: Context) {
    private val store = context.applicationContext.plannerStore
    val plans: Flow<Plan> = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { decode(it[planKey]) }
    suspend fun read() = plans.first()
    suspend fun change(transform: (Plan) -> Plan): Plan {
        var result = Plan()
        store.edit {
            result = transform(decode(it[planKey]))
            it[planKey] = encode(result)
        }
        return result
    }
    private fun decode(raw: String?): Plan = runCatching {
        if (raw == null) return Plan()
        val j = JSONObject(raw)
        val overrides = j.optJSONObject("overrides") ?: JSONObject()
        val starts = j.optJSONArray("starts") ?: JSONArray()
        Plan(
            anchor = LocalDate.parse(j.getString("anchor")),
            overrides = overrides.keys().asSequence().associate { LocalDate.parse(it) to Shift.valueOf(overrides.getString(it)) },
            workAlarm = LocalTime.parse(j.optString("workAlarm", "07:00")),
            freeAlarm = LocalTime.parse(j.optString("freeAlarm", "09:00")),
            workEnabled = j.optBoolean("workEnabled"),
            freeEnabled = j.optBoolean("freeEnabled"),
            vibrate = j.optBoolean("vibrate", true),
            ringtone = j.optString("ringtone"),
            cycleStarts = (0 until starts.length()).map { LocalDate.parse(starts.getString(it)) }.toSet(),
            cycleLength = j.optInt("cycleLength", 28).coerceIn(21, 60),
            periodLength = j.optInt("periodLength", 5).coerceIn(1, 14),
            palette = Palette.valueOf(j.optString("palette", "DYNAMIC")),
            appearance = Appearance.valueOf(j.optString("appearance", "SYSTEM")),
            widgetCycle = j.optBoolean("widgetCycle")
        )
    }.getOrElse { Plan() }
    private fun encode(p: Plan): String = JSONObject().apply {
        put("anchor", p.anchor.toString())
        put("overrides", JSONObject().apply { p.overrides.forEach { (date, shift) -> put(date.toString(), shift.name) } })
        put("workAlarm", p.workAlarm.toString())
        put("freeAlarm", p.freeAlarm.toString())
        put("workEnabled", p.workEnabled)
        put("freeEnabled", p.freeEnabled)
        put("vibrate", p.vibrate)
        put("ringtone", p.ringtone)
        put("starts", JSONArray(p.cycleStarts.map { it.toString() }))
        put("cycleLength", p.cycleLength)
        put("periodLength", p.periodLength)
        put("palette", p.palette.name)
        put("appearance", p.appearance.name)
        put("widgetCycle", p.widgetCycle)
    }.toString()
}

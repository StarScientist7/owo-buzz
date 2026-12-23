package com.owo.buzz

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Alarm(val id: Int, val hour: Int, val minute: Int, val label: String, val enabled: Boolean,
                 val days: Int = 0, val pat: String = "steady", val gentle: Boolean = false, val firm: Boolean = false)   // days: Mon=1…Sun=64, 0 = once

/** Alarms saved as JSON in files/alarms.json, read fresh every time: the buzz runs in its own ":buzz"
 *  process, and SharedPreferences caches don't see each other's changes (a fired buzz still showed "on"). */
object AlarmStore {
    private fun prefs(c: Context) = @Suppress("DEPRECATION") c.getSharedPreferences("owo_buzz", Context.MODE_MULTI_PROCESS)
    private fun file(c: Context) = java.io.File(c.filesDir, "alarms.json")
    private val lock = Any()

    private fun read(c: Context): String = synchronized(lock) {
        val f = file(c)
        if (!f.exists()) prefs(c).getString("alarms", "[]")!!.also { f.writeText(it) }   // one-time move from prefs
        else f.readText().ifBlank { "[]" }
    }

    fun all(c: Context): MutableList<Alarm> {
        val arr = JSONArray(read(c))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Alarm(o.getInt("id"), o.getInt("h"), o.getInt("m"), o.optString("label"), o.getBoolean("on"),
                o.optInt("d"), o.optString("p", "steady"), o.optBoolean("g"), o.optBoolean("f"))
        }.toMutableList()
    }

    private fun saveAll(c: Context, list: List<Alarm>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("h", it.hour).put("m", it.minute)
                .put("label", it.label).put("on", it.enabled).put("d", it.days).put("p", it.pat).put("g", it.gentle).put("f", it.firm))
        }
        synchronized(lock) {
            val tmp = java.io.File(c.filesDir, "alarms.json.tmp"); tmp.writeText(arr.toString()); tmp.renameTo(file(c))
        }
    }

    fun get(c: Context, id: Int) = all(c).find { it.id == id }

    fun put(c: Context, a: Alarm) {
        val l = all(c)
        val i = l.indexOfFirst { it.id == a.id }
        if (i >= 0) l[i] = a else l.add(a)
        saveAll(c, l)
    }

    fun add(c: Context, h: Int, m: Int, label: String, days: Int = 0, pat: String = "steady", gentle: Boolean = false, firm: Boolean = false): Alarm {
        val a = Alarm((all(c).maxOfOrNull { it.id } ?: 0) + 1, h, m, label, true, days, pat, gentle, firm)
        put(c, a)
        Love.saved(c)
        return a
    }

    fun remove(c: Context, id: Int) = saveAll(c, all(c).filter { it.id != id })
}

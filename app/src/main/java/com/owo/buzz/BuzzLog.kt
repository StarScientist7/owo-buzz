package com.owo.buzz

// BUZZ LOG + FIRM STOP + PATTERNS (STAR, 2026-12-23; Buzz features #2, #4, #5)
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object BuzzLog {
    private fun f(c: Context) = File(c.filesDir, "log.json")
    @Synchronized fun all(c: Context): JSONArray = try { JSONArray(f(c).readText()) } catch (_: Exception) { JSONArray() }
    /** what: buzzed, stopped, snoozed (late = minutes late, from Clock) */
    @Synchronized fun add(c: Context, label: String, what: String) {
        val n = JSONArray().put(JSONObject().put("l", label).put("w", what).put("t", System.currentTimeMillis()))
        val a = all(c); for (i in 0 until minOf(a.length(), 199)) n.put(a.get(i))
        try { f(c).writeText(n.toString()) } catch (_: Exception) {}
    }
    // snoozes so far for one buzz (firm stop allows 3)
    private fun sp(c: Context) = File(c.filesDir, "snoozes.json")
    @Synchronized fun snoozes(c: Context, id: Int) = try { JSONObject(sp(c).readText()).optInt("$id") } catch (_: Exception) { 0 }
    @Synchronized fun setSnoozes(c: Context, id: Int, n: Int) {
        val o = try { JSONObject(sp(c).readText()) } catch (_: Exception) { JSONObject() }
        o.put("$id", n); try { sp(c).writeText(o.toString()) } catch (_: Exception) {}
    }
    const val MAX_SNOOZES = 3
}

/** vibration patterns (timings repeat from index 1). Heartbeat stays the Gold Crown perk. */
object Patterns {
    val all = linkedMapOf(
        "steady" to ("Steady" to BuzzService.PATTERN),
        "gentle" to ("Gentle" to longArrayOf(0, 350, 900, 350, 1600)),
        "urgent" to ("Urgent" to longArrayOf(0, 900, 200, 900, 200, 900, 600)),
        "sos" to ("SOS" to longArrayOf(0, 150, 150, 150, 150, 150, 400, 450, 150, 450, 150, 450, 400, 150, 150, 150, 150, 150, 1200)),
        "double" to ("Double tap" to longArrayOf(0, 120, 120, 120, 1400)),
    )
    fun of(c: Context, a: Alarm?): LongArray = all[a?.pat]?.second?.takeIf { a?.pat != "steady" } ?: BuzzService.pattern(c)
}

/** "Mon–Fri", "Weekends", "Every day", "Mon, Wed, Fri", or "" for once. Bits: Mon=1 … Sun=64 */
object Days {
    val short = listOf("M", "T", "W", "T", "F", "S", "S")
    private val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    fun text(d: Int) = when (d) { 0 -> ""; 127 -> "Every day"; 31 -> "Mon–Fri"; 96 -> "Weekends"; else -> (0..6).filter { d and (1 shl it) != 0 }.joinToString(", ") { names[it] } }
    /** Calendar.DAY_OF_WEEK (Sun=1 … Sat=7) -> our bit */
    fun bit(dow: Int) = 1 shl ((dow + 5) % 7)
}

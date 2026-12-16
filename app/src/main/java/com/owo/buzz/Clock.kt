package com.owo.buzz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import java.util.TimeZone

/** Two promises: a late buzz is owned up to (not blamed on Buzz), and a clock change never leaves alarms at old times. */
object Clock {
    private const val LATE_MS = 2 * 60_000L
    private const val CH = "clock"
    private fun prefs(c: Context) = c.getSharedPreferences("clock", Context.MODE_PRIVATE)

    /** wall clock minus time since boot: jumps when someone changes the time */
    private fun base() = System.currentTimeMillis() - SystemClock.elapsedRealtime()

    fun remember(c: Context) = prefs(c).edit().putLong("base", base()).putString("zone", TimeZone.getDefault().id).apply()

    // ---- late buzzes ----
    fun checkLate(c: Context, at: Long, label: String) {
        if (at <= 0L) return
        val lateMs = System.currentTimeMillis() - at
        if (lateMs < LATE_MS || lateMs > 12 * 3600_000L) return        // on time (or a clock change, not lateness)
        val hm = android.text.format.DateFormat.getTimeFormat(c).format(java.util.Date(at))
        prefs(c).edit().putString("lateAt", hm).putInt("lateMin", (lateMs / 60_000L).toInt()).apply()
    }
    /** (time, minutes late) of the last late buzz the person hasn't seen yet */
    fun late(c: Context): Pair<String, Int>? { val p = prefs(c); val t = p.getString("lateAt", null) ?: return null; return t to p.getInt("lateMin", 0) }
    fun lateSeen(c: Context) = prefs(c).edit().remove("lateAt").remove("lateMin").apply()

    // ---- clock changes ----
    class Changed : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val p = prefs(c)
            val zoneMoved = i.action == Intent.ACTION_TIMEZONE_CHANGED && p.getString("zone", null) != TimeZone.getDefault().id
            val jumped = kotlin.math.abs(base() - p.getLong("base", base())) > LATE_MS      // the network's small corrections don't count
            val on = AlarmStore.all(c).filter { it.enabled }
            on.forEach { Scheduler.schedule(c, it) }                                         // back at the right local times
            remember(c)
            if (on.isEmpty() || !(zoneMoved || jumped)) return
            val next = on.minOf { Scheduler.nextTrigger(it.hour, it.minute) }
            val hm = android.text.format.DateFormat.getTimeFormat(c).format(java.util.Date(next))
            val why = if (zoneMoved) "Your time zone changed" else "Your phone's clock changed"
            tell(c, "$why. Alarms moved too", "OWO Buzz set ${if (on.size == 1) "your alarm" else "all ${on.size} alarms"} to the new time. Next buzz: $hm.")
        }
    }

    private fun tell(c: Context, title: String, text: String) = try {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Clock changes", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(c, 7, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        nm.notify(7301, Notification.Builder(c, CH).setSmallIcon(R.drawable.ic_stat_buzz).setContentTitle(title).setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).build())
    } catch (_: Exception) { }
}

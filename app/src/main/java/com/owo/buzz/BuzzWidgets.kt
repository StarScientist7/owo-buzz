package com.owo.buzz

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.widget.Toast
import java.util.Date

/** Buzz's widgets: soft night card, thin type, one lilac accent. */
private fun Canvas.night(w: Float, h: Float) = card(w, h, Pal.card, 24f, Pal.line)
/** the sky just before dawn (indigo, lavender, soft rose) rising from the bottom into the space below [end] */
private fun Canvas.dawn(w: Float, h: Float, end: Float) = glow(w, h, h - 2f, end + 8f, (if (Perk.on) intArrayOf(0xFFB8860B.toInt(), 0xFFFFE08A.toInt(), 0xFFB8860B.toInt()) else intArrayOf(0xFF4F5BD5.toInt(), Pal.accent, 0xFFE59BBE.toInt())), 24f, 0x70)
private fun clock(c: Context, at: Long) = android.text.format.DateFormat.getTimeFormat(c).format(Date(at))
private fun upcoming(c: Context) = AlarmStore.all(c).filter { it.enabled }.map { it to Scheduler.nextTrigger(it.hour, it.minute) }.sortedBy { it.second }

/** the next buzz: time, label, and how long until it.
 *  More than an hour away: "in about 8 h" (true enough between redraws). In the last hour it redraws itself every minute. */
class NextWidget : OwoWidget() {
    companion object { const val TICK = "com.owo.buzz.WIDGET_TICK" }
    override fun onReceive(c: Context, i: Intent) { if (i.action == TICK) Widgets.refresh(c) else super.onReceive(c, i) }
    private fun wakeAt(c: Context, t: Long?) {
        val am = c.getSystemService(android.app.AlarmManager::class.java) ?: return
        val pi = Widgets.broadcast(c, NextWidget::class.java, TICK)
        if (t == null) { am.cancel(pi); return }
        try { am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC, t, pi) } catch (_: SecurityException) { am.set(android.app.AlarmManager.RTC, t, pi) }
    }
    private fun until(c: Context, at: Long): String {
        val now = System.currentTimeMillis(); val left = at - now
        return if (left >= 3_600_000L) {
            wakeAt(c, at - 3_600_000L + 1000)                                   // switch to minutes when the last hour starts
            "in about ${((left + 1_800_000L) / 3_600_000L)} h"
        } else {
            wakeAt(c, (now / 60_000L + 1) * 60_000L + 1000)                    // the next minute
            "in ${((left + 59_999L) / 60_000L).coerceAtLeast(1)} min"
        }
    }
    override fun paint(c: Context, cv: Canvas, w: Float, h: Float) {
        cv.night(w, h)
        val n = upcoming(c).firstOrNull()
        if (n == null) wakeAt(c, null)
        cv.text("NEXT BUZZ", 18f, 26f, 10f, Pal.muted, Fonts.medium, spacing = 0.15f)
        if (n == null) { cv.text("none set", 18f, h / 2 + 16f, 20f, Pal.ink, Fonts.light, max = w - 36f); return }
        val (a, at) = n
        val big = minOf(h * 0.32f, 34f, (w - 32f) / 4.2f)
        cv.text(clock(c, at), 16f, 22f + big + 4f, big, Pal.ink, Fonts.thin, max = w - 32f)
        val sub = until(c, at) + if (a.label.isNotBlank()) " · ${a.label}" else ""
        cv.text(sub, 18f, minOf(22f + big + 22f, h - 10f), 12f, Pal.accent, Fonts.regular, max = w - 36f)
    }
}

/** every buzz that's on, soonest first */
class TonightWidget : OwoWidget() {
    override fun paint(c: Context, cv: Canvas, w: Float, h: Float) {
        cv.night(w, h)
        val list = upcoming(c)
        cv.text("Your buzzes", 18f, 32f, 17f, Pal.ink, Fonts.light)
        cv.text(if (list.isEmpty()) "" else "${list.size} on", w - 18f, 31f, 11.5f, Pal.accent, Fonts.regular, Paint.Align.RIGHT)
        if (list.isEmpty()) { cv.dawn(w, h, 66f); cv.text("All quiet. Tap to set one.", 18f, 60f, 13f, Pal.muted, Fonts.light, max = w - 36f); return }
        val rows = ((h - 50f) / 26f).toInt().coerceAtLeast(1)
        cv.dawn(w, h, 64f + 26f * (minOf(rows, list.size) - 1) + 6f)
        var y = 64f
        for ((a, at) in list.take(rows)) {
            cv.dot(22f, y - 5f, 3f, Pal.accent)
            val tw = cv.text(clock(c, at), 32f, y, 16f, Pal.ink, Fonts.regular)
            cv.text(a.label.ifBlank { "buzz" }, 32f + tw + 10f, y, 12.5f, Pal.muted, Fonts.light, max = w - tw - 60f)
            y += 26f
        }
    }
}

/** a 20-minute silent nap in one tap; tap again to cancel */
class NapWidget : OwoWidget() {
    companion object { const val NAP = "Nap"; const val MINUTES = 20; const val ACT = "com.owo.buzz.NAP" }
    private fun nap(c: Context) = AlarmStore.all(c).find { it.label == NAP }
    private fun napAt(c: Context): Long? = nap(c)?.takeIf { it.enabled }?.let { Scheduler.nextTrigger(it.hour, it.minute) }
        ?.takeIf { it - System.currentTimeMillis() <= (MINUTES + 2) * 60_000L }
    override fun tap(c: Context) = Widgets.broadcast(c, NapWidget::class.java, ACT)
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != ACT) { super.onReceive(c, i); return }
        val old = nap(c)
        if (napAt(c) != null && old != null) {
            val off = old.copy(enabled = false); AlarmStore.put(c, off); Scheduler.cancel(c, off)
            Toast.makeText(c, "Nap cancelled", Toast.LENGTH_SHORT).show()
        } else {
            val t = java.util.Calendar.getInstance().apply { add(java.util.Calendar.MINUTE, MINUTES + 1); set(java.util.Calendar.SECOND, 0) }
            val h = t.get(java.util.Calendar.HOUR_OF_DAY); val m = t.get(java.util.Calendar.MINUTE)
            val a = if (old == null) AlarmStore.add(c, h, m, NAP) else old.copy(hour = h, minute = m, enabled = true).also { AlarmStore.put(c, it) }
            val at = Scheduler.schedule(c, a)
            Toast.makeText(c, "Nap set: a soft buzz at ${clock(c, at)}", Toast.LENGTH_SHORT).show()
        }
        GuardService.sync(c)
        Widgets.refresh(c)
    }
    override fun paint(c: Context, cv: Canvas, w: Float, h: Float) {
        cv.night(w, h)
        val at = napAt(c)
        val r = minOf(w, h) * 0.17f; val cx = if (w > h * 1.6f) 18f + r else w / 2; val cy = if (w > h * 1.6f) h / 2 else h * 0.42f
        // a crescent: a lilac moon with a card-coloured bite
        cv.dot(cx, cy, r, if (at != null) Pal.accent else withAlpha(Pal.accent, 0.55f)); cv.dot(cx + r * 0.45f, cy - r * 0.3f, r * 0.85f, Pal.card)
        val title = if (at != null) clock(c, at) else "Nap $MINUTES min"
        val sub = if (at != null) "tap to cancel" else "tap to doze"
        if (w > h * 1.6f) {
            cv.text(title, cx + r + 14f, h / 2 - 1f, 15f, Pal.ink, Fonts.regular, max = w - cx - r - 26f)
            cv.text(sub, cx + r + 14f, h / 2 + 16f, 11.5f, Pal.muted, Fonts.light, max = w - cx - r - 26f)
        } else {
            cv.text(title, w / 2, cy + r + 22f, 13f, Pal.ink, Fonts.regular, Paint.Align.CENTER, w - 16f)
            if (cy + r + 38f < h) cv.text(sub, w / 2, cy + r + 38f, 10.5f, Pal.muted, Fonts.light, Paint.Align.CENTER, w - 16f)
        }
    }
}

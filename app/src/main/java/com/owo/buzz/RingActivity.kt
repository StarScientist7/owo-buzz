package com.owo.buzz

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextClock

/** Full-screen Stop / Snooze over the lock screen. Kept dim on purpose: it must not light up a meeting room. */
class RingActivity : Activity() {
    private var id = -1
    private var label = ""

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        else @Suppress("DEPRECATION") window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply { screenBrightness = 0.12f }   // dim

        id = intent.getIntExtra(Scheduler.EXTRA_ID, -1)
        label = intent.getStringExtra(Scheduler.EXTRA_LABEL) ?: ""
        BuzzService.onFinished = { runOnUiThread { finish() } }
        if (!BuzzService.running) { finish(); return }

        Fonts.load(this); Pal.night()
        window.statusBarColor = Color.TRANSPARENT; window.navigationBarColor = Pal.bg
        window.setBackgroundDrawable(ColorDrawable(Pal.bg))

        val frame = FrameLayout(this).apply { setBackgroundColor(Pal.bg) }
        val clockBox = FrameLayout(this)
        val al = AlarmStore.get(this, id)
        val pat = Patterns.of(this, al)
        clockBox.addView(Ripples(this, pat), FrameLayout.LayoutParams(MATCH, MATCH))
        // big time without AM/PM (it fell onto a second line), AM/PM small underneath
        val times = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        times.addView(TextClock(this).apply {
            format12Hour = "h:mm"; format24Hour = "HH:mm"; isSingleLine = true
            textSize = 92f; setTextColor(Pal.ink); typeface = Fonts.thin; gravity = Gravity.CENTER; includeFontPadding = false
        })
        times.addView(TextClock(this).apply {
            format12Hour = "a"; format24Hour = ""; isSingleLine = true
            textSize = 20f; setTextColor(Pal.muted); typeface = Fonts.light; gravity = Gravity.CENTER; letterSpacing = 0.2f
        })
        clockBox.addView(times, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER))

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dpi(30), dpi(70), dpi(30), dpi(40))
        }
        col.addView(caps("Buzzing · silent", Pal.accent).apply { gravity = Gravity.CENTER })
        col.addView(clockBox, lin(MATCH, 0, 1f))
        col.addView(label(label.ifBlank { "Time" }, 26f, Pal.ink, Fonts.light).apply { gravity = Gravity.CENTER })
        col.addView(Wave(this, pat).apply { live = true }, lin(dpi(140), dpi(30)).apply { topMargin = dpi(14) })
        col.addView(View(this), lin(1, dpi(36)))
        // FIRM STOP (Buzz feature #4): hold Stop for 2 s; at most 3 snoozes
        val firm = al?.firm == true
        val stop = pill(if (firm) "Hold to stop" else "Stop", true) { if (!firm) send(BuzzService.ACTION_STOP) }.apply { textSize = 20f; setPadding(0, dpi(22), 0, dpi(22)) }
        if (firm) {
            val fill = android.graphics.drawable.ClipDrawable(shape(alpha(Pal.onAccent, 0.35f), dp(30f)), Gravity.START, android.graphics.drawable.ClipDrawable.HORIZONTAL)
            stop.foreground = fill
            val ui = android.os.Handler(mainLooper); var t0 = 0L
            val tick = object : Runnable { override fun run() {
                val f = ((System.currentTimeMillis() - t0) / 2000f).coerceIn(0f, 1f); fill.level = (f * 10000).toInt()
                if (f >= 1f) send(BuzzService.ACTION_STOP) else ui.postDelayed(this, 30) } }
            stop.setOnTouchListener { _, e ->
                when (e.action) {
                    android.view.MotionEvent.ACTION_DOWN -> { t0 = System.currentTimeMillis(); ui.post(tick) }
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> { ui.removeCallbacks(tick); fill.level = 0 }
                }; true }
        }
        col.addView(stop, lin(MATCH, WRAP))
        val left = BuzzLog.MAX_SNOOZES - BuzzLog.snoozes(this, id)
        if (!firm || left > 0) col.addView(pill("Snooze ${Scheduler.SNOOZE_MIN} min" + if (firm) " · $left left" else "", false) { send(BuzzService.ACTION_SNOOZE) }.apply {
            textSize = 18f; setPadding(0, dpi(20), 0, dpi(20)) }, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        else col.addView(label("No more snoozes. Up you get!", 15f, Pal.muted, Fonts.light).apply { gravity = Gravity.CENTER }, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        frame.addView(col)
        setContentView(frame)
    }

    private fun send(action: String) {
        startService(Intent(this, BuzzService::class.java).setAction(action)
            .putExtra(Scheduler.EXTRA_ID, id).putExtra(Scheduler.EXTRA_LABEL, label))
        finish()
    }

    @Deprecated("Back does nothing here: use Stop or Snooze")
    override fun onBackPressed() { }

    override fun onDestroy() {
        BuzzService.onFinished = null
        super.onDestroy()
        BuzzProcess.endSoon()
    }
}

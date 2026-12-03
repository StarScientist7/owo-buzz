@file:Suppress("DEPRECATION")

package com.owo.buzz

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.text.format.DateFormat
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Calendar

class MainActivity : Activity() {
    private lateinit var list: LinearLayout
    private lateinit var banner: LinearLayout
    private lateinit var bannerHead: TextView
    private lateinit var bannerText: TextView
    private lateinit var status: TextView
    private val ui = Handler(Looper.getMainLooper())
    private val tick = object : Runnable { override fun run() { refresh(); ui.postDelayed(this, 30_000) } }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Pal.load(this); Fonts.load(this)
        whisperWindow()
        val frame = FrameLayout(this)
        frame.addView(GlowBg(this), FrameLayout.LayoutParams(MATCH, MATCH))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        frame.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; clipToPadding = false; addView(col) },
            FrameLayout.LayoutParams(MATCH, MATCH))
        val scrim = scrim(); frame.addView(scrim, FrameLayout.LayoutParams(MATCH, 0))
        frame.setOnApplyWindowInsetsListener { _, ins ->
            col.setPadding(dpi(22), dpi(26) + ins.systemWindowInsetTop, dpi(22), dpi(40))
            scrim.layoutParams = scrim.layoutParams.apply { height = ins.systemWindowInsetTop + dpi(16) }
            ins
        }

        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(caps(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE · d MMMM"))), lin(0, WRAP, 1f))
        top.addView(label("i", 16f, Pal.muted, Fonts.light).apply {
            gravity = Gravity.CENTER; contentDescription = "About"
            background = ripple(shape(0, dp(17f), dpi(1), Pal.line), dp(17f)); setOnClickListener { about() }
        }, lin(dpi(34), dpi(34)))
        col.addView(top, lin(MATCH, WRAP))
        val t = android.text.SpannableStringBuilder("OWO ")
        val st = t.length; t.append("Buzz")
        t.setSpan(android.text.style.ForegroundColorSpan(Pal.accent), st, t.length, 0)
        col.addView(label(t, 42f, Pal.ink, Fonts.light), lin(MATCH, WRAP).apply { topMargin = dpi(6) })
        col.addView(label("Silent alarms. Vibration only.", 16f, Pal.muted, Fonts.light))
        status = label("", 14f, Pal.ink, Fonts.regular)
        col.addView(status, lin(MATCH, WRAP).apply { topMargin = dpi(14) })

        banner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
            background = ripple(shape(alpha(Pal.accent, 0.10f), dp(20f), dpi(1), alpha(Pal.accent, 0.6f)), dp(20f))
            setPadding(dpi(16), dpi(12), dpi(16), dpi(12))
        }
        bannerHead = caps("", Pal.accent); banner.addView(bannerHead)
        bannerText = label("", 14f).apply { setLineSpacing(0f, 1.2f) }
        banner.addView(bannerText, lin(MATCH, WRAP).apply { topMargin = dpi(4) })
        col.addView(banner, lin(MATCH, WRAP).apply { topMargin = dpi(14) })

        col.addView(pill("+  New buzz", true) { newBuzz() }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(list, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
        col.addView(label("Long-press a buzz to remove it.", 13f, Pal.muted, Fonts.light).apply { gravity = Gravity.CENTER },
            lin(MATCH, WRAP).apply { topMargin = dpi(6) })
        setContentView(frame)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        Updater.resume(this); Love.resume(this)
        Updater.check(this, "owo-buzz", false) { it?.let { r -> offerUpdate(r) } }
        val keepAlive = (Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "")
            .contains("$packageName/")
        val fullScreen = Build.VERSION.SDK_INT < 34 || getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        val overlay = Settings.canDrawOverlays(this)
        // TECNO / Infinix / itel (HiOS): this switch freezes every downloaded app at screen-off, so a locked
        // phone held buzzes until it was woken (proved in the log, Alarmy too). Off = buzzes on time.
        val hiosSaver = Settings.System.getInt(contentResolver, "background_power_saving_enable", 0) == 1
        when {
            hiosSaver -> {
                bannerHead.text = "BUZZES WILL BE LATE WHILE LOCKED"
                bannerText.text = "Your phone's \"Background power saving\" holds alarms until you wake the screen. " +
                    "Tap, search Settings for \"background power saving\" and switch it off."
                banner.setOnClickListener { startActivity(Intent(Settings.ACTION_SETTINGS)) }
                banner.visibility = View.VISIBLE
            }
            !overlay -> {
                bannerHead.text = "ONE SWITCH NEEDED"
                bannerText.text = "Allow \"Display over other apps\" so a buzz can wake a locked phone. Tap, then switch OWO Buzz on."
                banner.setOnClickListener { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }
                banner.visibility = View.VISIBLE
            }
            !keepAlive -> {
                bannerHead.text = "KEEP-ALIVE IS OFF"
                bannerText.text = "While it's off, your phone can hold a buzz until you wake the screen. Tap, then Accessibility → OWO Buzz keep-alive → On."
                banner.setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                banner.visibility = View.VISIBLE
            }
            !fullScreen -> {
                bannerHead.text = "ONE PERMISSION NEEDED"
                bannerText.text = "Tap to allow full-screen alerts, so Stop and Snooze show on the lock screen."
                banner.setOnClickListener { if (Build.VERSION.SDK_INT >= 34) startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName"))) }
                banner.visibility = View.VISIBLE
            }
            else -> banner.visibility = View.GONE
        }
        tick.run()
    }

    override fun onPause() { Love.pause(this); ui.removeCallbacks(tick); super.onPause() }

    private fun haptic(v: View) = v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)

    private fun countdown(at: Long): String {
        val mins = ((at - System.currentTimeMillis()) / 60_000L).toInt() + 1
        return if (mins >= 60) "${mins / 60} h ${mins % 60} min" else "$mins min"
    }

    private fun timeText(h: Int, m: Int): String {
        val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m) }
        return DateFormat.getTimeFormat(this).format(c.time)
    }

    private fun refresh() {
        GuardService.sync(this)
        list.removeAllViews()
        val alarms = AlarmStore.all(this).sortedWith(compareBy({ it.hour }, { it.minute }))
        val armed = alarms.filter { it.enabled }
        val next = armed.minByOrNull { Scheduler.nextTrigger(it.hour, it.minute) }
        status.text = if (next == null) "Nothing set. Your phone will stay still."
            else "${armed.size} buzz${if (armed.size > 1) "es" else ""} set · next in ${countdown(Scheduler.nextTrigger(next.hour, next.minute))}"
        if (alarms.isEmpty()) {
            list.addView(label("A quiet day.\nAdd a buzz for your next meeting.", 20f, Pal.muted, Fonts.light).apply {
                gravity = Gravity.CENTER; setLineSpacing(0f, 1.2f); setPadding(0, dpi(40), 0, dpi(20)) })
            return
        }
        for (a in alarms) {
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            card(row, 20)
            row.background = ripple(row.background, dp(26f))
            val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(label(timeText(a.hour, a.minute), 50f, if (a.enabled) Pal.ink else Pal.muted, Fonts.thin).apply {
                includeFontPadding = false })
            if (a.label.isNotBlank()) texts.addView(label(a.label, 16f, if (a.enabled) Pal.ink else Pal.muted, Fonts.medium),
                lin(WRAP, WRAP).apply { topMargin = dpi(4) })
            texts.addView(label(if (a.enabled) "in ${countdown(Scheduler.nextTrigger(a.hour, a.minute))}" else "off",
                13f, Pal.muted), lin(WRAP, WRAP).apply { topMargin = dpi(2) })
            row.addView(texts, lin(0, WRAP, 1f))
            val side = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.END }
            val sw = SoftSwitch(this).apply { set(a.enabled, false) }
            side.addView(sw)
            side.addView(Wave(this, BuzzService.PATTERN, if (a.enabled) Pal.accent else alpha(Pal.muted, 0.5f)),
                lin(dpi(78), dpi(26)).apply { topMargin = dpi(14) })
            row.addView(side)
            val toggle = {
                val n = a.copy(enabled = !a.enabled)
                AlarmStore.put(this, n)
                if (n.enabled) toast(Scheduler.schedule(this, n)) else Scheduler.cancel(this, n)
                sw.set(n.enabled, true); haptic(row)
                ui.postDelayed({ refresh() }, 230)
            }
            row.setOnClickListener { toggle() }
            row.setOnLongClickListener {
                ask("Remove this buzz?", "${timeText(a.hour, a.minute)}${if (a.label.isNotBlank()) " · ${a.label}" else ""}",
                    "Remove", "Keep") {
                    Scheduler.cancel(this, a); AlarmStore.remove(this, a.id); refresh()
                }
                true
            }
            list.addView(row, lin(MATCH, WRAP).apply { bottomMargin = dpi(12) })
        }
    }

    private fun toast(at: Long) = Toast.makeText(this, "Buzz set · in ${countdown(at)}", Toast.LENGTH_SHORT).show()

    // ---------------------------------------------------------------- new buzz sheet
    @SuppressLint("ClickableViewAccessibility")
    private fun newBuzz() {
        val (dlg, box) = openSheet()
        val now = Calendar.getInstance().apply { add(Calendar.MINUTE, 30) }
        var h = now.get(Calendar.HOUR_OF_DAY); var m = now.get(Calendar.MINUTE) / 5 * 5
        val h24 = DateFormat.is24HourFormat(this)
        box.addView(label("New buzz", 28f, Pal.ink, Fonts.light))
        box.addView(label("It will only vibrate. Never a sound.", 14.5f, Pal.muted, Fonts.light),
            lin(WRAP, WRAP).apply { bottomMargin = dpi(16) })

        val clock = LinearLayout(this).apply { gravity = Gravity.CENTER }
        // fixed width + one line: two digits like "30" or "12" must never wrap (the 0 was hiding on a 2nd line)
        fun num(): TextView = label("", 64f, Pal.ink, Fonts.thin).apply {
            gravity = Gravity.CENTER; includeFontPadding = false; isSingleLine = true; minWidth = dpi(104) }
        val hv = num(); val mv = num()
        val ampm = label("", 16f, Pal.accent, Fonts.medium).apply {
            setPadding(dpi(12), dpi(8), dpi(12), dpi(8)); background = ripple(shape(0, dp(18f), dpi(1), Pal.line), dp(18f))
        }
        val inLbl = label("", 14f, Pal.muted).apply { gravity = Gravity.CENTER }
        fun show() {
            hv.text = if (h24) "%02d".format(h) else "${(h + 11) % 12 + 1}"
            mv.text = "%02d".format(m)
            ampm.text = if (h < 12) "AM" else "PM"
            inLbl.text = "rings in ${countdown(Scheduler.nextTrigger(h, m))}"
        }
        /** ▲ / ▼ keys: tap for one step, hold to run */
        fun stepper(v: TextView, step: (Int) -> Unit): LinearLayout {
            val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
            for ((sym, d) in listOf("︿" to 1, "﹀" to -1)) {
                val k = label(sym, 22f, Pal.muted, Fonts.light).apply {
                    gravity = Gravity.CENTER; background = ripple(null, dp(24f))
                    var run: Runnable? = null
                    setOnTouchListener { vv, e ->
                        when (e.action) {
                            MotionEvent.ACTION_DOWN -> { step(d); show(); haptic(vv)
                                run = object : Runnable { override fun run() { step(d); show(); ui.postDelayed(this, 90) } }
                                ui.postDelayed(run!!, 450) }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> run?.let { ui.removeCallbacks(it) }
                        }
                        false
                    }
                    setOnClickListener { }
                }
                if (d == 1) { c.addView(k, lin(dpi(72), dpi(40))); c.addView(v, lin(dpi(104), WRAP)) } else c.addView(k, lin(dpi(72), dpi(40)))
            }
            return c
        }
        clock.addView(stepper(hv) { h = (h + it + 24) % 24 })
        clock.addView(label(":", 54f, Pal.muted, Fonts.thin).apply { setPadding(dpi(4), 0, dpi(4), dpi(8)) })
        clock.addView(stepper(mv) { m = (m + it + 60) % 60 })
        if (!h24) {
            ampm.setOnClickListener { h = (h + 12) % 24; show(); haptic(ampm) }
            clock.addView(ampm, lin(WRAP, WRAP).apply { leftMargin = dpi(10) })
        }
        box.addView(clock)
        box.addView(inLbl, lin(MATCH, WRAP).apply { topMargin = dpi(4) })

        // quick picks for meetings
        val quick = LinearLayout(this).apply { gravity = Gravity.CENTER }
        for ((txt, add) in listOf("+15 min" to 15, "+30 min" to 30, "+1 h" to 60, "+2 h" to 120)) {
            quick.addView(label(txt, 13.5f, Pal.ink, Fonts.medium).apply {
                setPadding(dpi(12), dpi(8), dpi(12), dpi(8)); background = ripple(shape(0, dp(16f), dpi(1), Pal.line), dp(16f))
                setOnClickListener {
                    val c = Calendar.getInstance().apply { add(Calendar.MINUTE, add) }
                    h = c.get(Calendar.HOUR_OF_DAY); m = c.get(Calendar.MINUTE); show(); haptic(this)
                }
            }, lin(WRAP, WRAP).apply { leftMargin = dpi(4); rightMargin = dpi(4) })
        }
        box.addView(quick, lin(MATCH, WRAP).apply { topMargin = dpi(14) })

        val name = EditText(this).apply {
            hint = "Label (optional), e.g. Staff meeting"; setHintTextColor(Pal.muted); setTextColor(Pal.ink)
            typeface = Fonts.regular; textSize = 16f; isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            background = shape(alpha(Pal.muted, 0.10f), dp(18f)); setPadding(dpi(16), dpi(14), dpi(16), dpi(14))
        }
        box.addView(name, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
        box.addView(pill("Set buzz", true) {
            val a = AlarmStore.add(this, h, m, name.text.toString().trim())
            toast(Scheduler.schedule(this, a)); dlg.dismiss(); refresh()
        }, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        show()
        dlg.show()
    }

    private fun about() = aboutSheet("OWO Buzz", "Silent alarms. Vibration only.",
        "An alarm that only vibrates, never rings: for meetings, class and church. It shows over the lock screen " +
            "and stays dim so it never lights up the room.",
        listOf(), "StarScientist7/owo-buzz", onUpdate = { checkUpdates() }, onSupport = { supportSheet() }, love = true)

    private fun supportSheet() {
        val (dlg, box) = openSheet()
        box.addView(label("Support OWO", 30f, Pal.ink, Fonts.light))
        box.addView(label(Support.NOTE, 14.5f, Pal.muted).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.3f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(caps(Support.NETWORK, Pal.accent), lin(WRAP, WRAP).apply { topMargin = dpi(22) })
        box.addView(label(Support.NUMBER, 40f, Pal.ink, Fonts.thin), lin(WRAP, WRAP).apply { topMargin = dpi(2) })
        box.addView(pill("Send with MTN MoMo", true) { Support.dial(this) }, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
        box.addView(pill("Copy number", false) { Support.copy(this) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        dlg.show()
    }

    private fun offerUpdate(r: Updater.Release) {
        val (dlg, box) = openSheet()
        box.addView(caps("Update available", Pal.accent))
        box.addView(label("OWO Buzz ${r.version}", 30f, Pal.ink, Fonts.light), lin(WRAP, WRAP).apply { topMargin = dpi(6) })
        box.addView(label("You have ${Updater.current(this)}", 14.5f, Pal.muted, Fonts.light))
        if (r.notes.isNotBlank()) box.addView(label(r.notes.replace("**", "").take(600), 14f, alpha(Pal.ink, 0.8f)).apply {
            setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        val info = label("%.1f MB".format(r.size / 1048576.0) + if (Updater.metered(this)) " · on mobile data" else " · on Wi-Fi", 13.5f, Pal.muted).apply { gravity = Gravity.CENTER }
        box.addView(info, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        box.addView(pill("Update now", true) { Updater.start(this, r) { info.text = it } }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(pill("Later", false) { Updater.later(this, r); dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        dlg.show()
    }

    private fun checkUpdates() {
        if (!Updater.online(this)) { android.widget.Toast.makeText(this, "No internet right now", android.widget.Toast.LENGTH_SHORT).show(); return }
        Updater.check(this, "owo-buzz", true) { r ->
            if (r != null) offerUpdate(r)
            else android.widget.Toast.makeText(this, "You're up to date (v${Updater.current(this)})", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

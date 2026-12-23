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
    private lateinit var owo: Owo
    private lateinit var updSlot: FrameLayout
    private lateinit var tipSlot: FrameLayout
    private lateinit var scroll: ScrollView
    private lateinit var newBtn: View
    private lateinit var aboutView: View
    private lateinit var shareView: View
    private var entered = false
    private val ui = Handler(Looper.getMainLooper())
    private val tick = object : Runnable { override fun run() { refresh(); ui.postDelayed(this, 30_000) } }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        wasWelcomed = getSharedPreferences("tour", MODE_PRIVATE).getBoolean("welcomed", false)
        Pal.load(this); Fonts.load(this)
        whisperWindow()
        val frame = FrameLayout(this)
        frame.addView(GlowBg(this), FrameLayout.LayoutParams(MATCH, MATCH))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false; clipToPadding = false; addView(col) }
        frame.addView(scroll, FrameLayout.LayoutParams(MATCH, MATCH))
        val scrim = scrim(); frame.addView(scrim, FrameLayout.LayoutParams(MATCH, 0))
        frame.setOnApplyWindowInsetsListener { _, ins ->
            col.setPadding(dpi(22), dpi(26) + ins.systemWindowInsetTop, dpi(22), dpi(40) + (if (android.os.Build.VERSION.SDK_INT >= 35) ins.systemWindowInsetBottom else 0))   // Android 15+: clear of the nav bar
            scrim.layoutParams = scrim.layoutParams.apply { height = ins.systemWindowInsetTop + dpi(16) }
            ins
        }

        // OWO's stage: the date row, title and tagline, with OWO on a see-through layer on top
        val head = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(caps(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE · d MMMM"))), lin(0, WRAP, 1f))
        shareView = ShareGlyph(this, Pal.muted, 1.4f).apply {
            contentDescription = "Share ${ShareApp.NAME} with a friend"
            background = ripple(shape(0, dp(17f), dpi(1), Pal.line), dp(17f)); setOnClickListener { v -> (v as ShareGlyph).fly(); v.postDelayed({ shareSheet() }, 380) }
        }
        top.addView(shareView, lin(dpi(34), dpi(34)).apply { rightMargin = dpi(8) })
        val aboutBtn = label("i", 16f, Pal.muted, Fonts.light).apply {
            gravity = Gravity.CENTER; contentDescription = "About"
            background = ripple(shape(0, dp(17f), dpi(1), Pal.line), dp(17f)); setOnClickListener { about() }
        }
        top.addView(aboutBtn, lin(dpi(34), dpi(34))); aboutView = aboutBtn
        head.addView(top, lin(MATCH, WRAP))
        val t = android.text.SpannableStringBuilder("OWO ")
        val st = t.length; t.append("Buzz")
        t.setSpan(android.text.style.ForegroundColorSpan(Pal.accent), st, t.length, 0)
        val title = label(t, 42f, Pal.ink, Fonts.light)
        head.addView(title, lin(WRAP, WRAP).apply { topMargin = dpi(6) })
        val tagline = label("Silent alarms. Vibration only.", 16f, Pal.muted, Fonts.light)
        head.addView(tagline, lin(WRAP, WRAP))
        val stage = FrameLayout(this).apply { clipChildren = false; clipToPadding = false }
        stage.addView(head, FrameLayout.LayoutParams(MATCH, WRAP))
        owo = Owo(this); stage.addView(owo, FrameLayout.LayoutParams(MATCH, MATCH))
        col.clipChildren = false; col.clipToPadding = false
        stage.translationZ = 1f                                  // OWO and his bubbles draw above the rows below
        col.addView(stage, lin(MATCH, WRAP))
        fun inStage(v: View) = android.graphics.Rect(0, 0, v.width, v.height).also { stage.offsetDescendantRectToMyCoords(v, it) }
        fun textRight(v: TextView) = inStage(v).left + v.paddingLeft + (v.layout?.getLineWidth(0) ?: v.width.toFloat())
        fun baseline(v: TextView) = inStage(v).top + v.baseline + dp(3f)
        owo.scene(
            floors = {
                val gap = dp(14f)
                listOf(android.graphics.RectF(textRight(title) + gap, 0f, stage.width - dp(2f), baseline(title)),       // beside "OWO Buzz"
                       android.graphics.RectF(textRight(tagline) + gap, 0f, stage.width - dp(2f), baseline(tagline)))   // beside the tagline
            },
            hide = { android.graphics.RectF(inStage(aboutBtn)) },
            avoid = { listOf(title, tagline).map { v -> val r = inStage(v); android.graphics.RectF(r.left.toFloat(), r.top.toFloat(), textRight(v), r.bottom.toFloat()) } })
        owo.talk = { if (it.isNotEmpty()) owoSay(it) }
        if (b != null) { entered = true; top.post { owo.enter() } }
        status = label("", 14f, Pal.ink, Fonts.regular)
        col.addView(status, lin(MATCH, WRAP).apply { topMargin = dpi(14) })

        updSlot = FrameLayout(this)
        col.addView(updSlot, lin(MATCH, WRAP))
        banner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
            background = ripple(shape(alpha(Pal.accent, 0.10f), dp(20f), dpi(1), alpha(Pal.accent, 0.6f)), dp(20f))
            setPadding(dpi(16), dpi(12), dpi(16), dpi(12))
        }
        bannerHead = caps("", Pal.accent); banner.addView(bannerHead)
        bannerText = label("", 14f).apply { setLineSpacing(0f, 1.2f) }
        banner.addView(bannerText, lin(MATCH, WRAP).apply { topMargin = dpi(4) })
        col.addView(banner, lin(MATCH, WRAP).apply { topMargin = dpi(14) })

        tipSlot = FrameLayout(this)
        col.addView(tipSlot, lin(MATCH, WRAP))
        newBtn = pill("+  New buzz", true) { newBuzz() }
        col.addView(newBtn, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(list, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
        col.addView(label("Long-press a buzz to remove it.", 13f, Pal.muted, Fonts.light).apply { gravity = Gravity.CENTER },
            lin(MATCH, WRAP).apply { topMargin = dpi(6) })
        col.addView(label("Buzz log ›", 14f, Pal.accent, Fonts.medium).apply { gravity = Gravity.CENTER; setPadding(0, dpi(10), 0, dpi(10)); setOnClickListener { logSheet() } },
            lin(MATCH, WRAP).apply { topMargin = dpi(4) })
        setContentView(frame)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        Updater.resume(this); Love.onReply = { replySheet(it) }; Love.resume(this)
        if (Crash.unseen(this)) owo.post { if (!isFinishing) crashSheet() }
        else { val nf = Love.newFriends(this)
            val ks = if (wasWelcomed) Love.newKeepsake(this) else 0     // never on top of the welcome tour
            if (ks > 0) owo.post { if (!isFinishing) keepsakeSheet(ks) }
            else if (nf > 0) owo.post { if (!isFinishing) cheerSheet() }
            else if (wasWelcomed && Love.shouldAskInvite(this)) owo.post { if (!isFinishing) inviteAskSheet() }
            else if (wasWelcomed && Brag.due(this) != null) Brag.due(this)?.let { m -> owo.post { if (!isFinishing) bragSheet(m) } }
            else if (wasWelcomed && !WhatsNew.shownNow && TipJar.due(this)) owo.post { if (!isFinishing) tipSheet() }
            else if (wasWelcomed && !WhatsNew.shownNow) Love.shareNudge(this)?.let { line -> owo.postDelayed({ if (!isFinishing) owo.say(line) }, 1800) }
        }
        owoTest(intent)
        lastTouch = System.currentTimeMillis(); factsThisVisit = 0; owo.removeCallbacks(idle); owo.postDelayed(idle, 5_000)
        Updater.check(this, "owo-buzz", false) { r -> updStrip(); r?.let { offerUpdate(it) } }
        // Play build has no Accessibility keep-alive (Play bans it): it asks for Battery: Unrestricted instead
        val keepAlive = BuildConfig.PLAY || (Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "")
            .contains("$packageName/")
        val battFree = !BuildConfig.PLAY || getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        val fullScreen = Build.VERSION.SDK_INT < 34 || getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        val overlay = Settings.canDrawOverlays(this)
        // TECNO / Infinix / itel (HiOS): this switch freezes every downloaded app at screen-off, so a locked
        // phone held buzzes until it was woken (proved in the log, Alarmy too). Off = buzzes on time.
        val hiosSaver = Settings.System.getInt(contentResolver, "background_power_saving_enable", 0) == 1
        val late = Clock.late(this)
        when {
            late != null -> {
                bannerHead.text = "YOUR ${late.first} BUZZ CAME ${late.second} MIN LATE"
                bannerText.text = "Your phone held it back to save battery. Tap to switch on what keeps OWO Buzz on time." +
                    if (hiosSaver) " (Search Settings for \"background power saving\" and turn it off.)" else ""
                banner.setOnClickListener {
                    Clock.lateSeen(this)
                    startActivity(when {
                        hiosSaver -> Intent(Settings.ACTION_SETTINGS)
                        !keepAlive -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                    })
                }
                banner.visibility = View.VISIBLE
            }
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
            !battFree -> {
                bannerHead.text = "ONE BATTERY SWITCH"
                bannerText.text = "So your phone never holds a buzz back: tap, then Battery → Unrestricted."
                banner.setOnClickListener { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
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
        if (BuildConfig.DEBUG) banner.visibility = View.GONE        // the OWO test copy skips setup by design
        tick.run()
    }

    override fun onPause() { Widgets.refresh(this); owo.removeCallbacks(idle); Love.onReply = null; Love.pause(this); ui.removeCallbacks(tick); super.onPause() }

    // ---------------------------------------------------------------- OWO
    /** he hops down from behind the (i) once the screen is really on show */
    override fun onWindowFocusChanged(f: Boolean) {
        super.onWindowFocusChanged(f)
        if (!f || entered) return
        entered = true
        owo.postDelayed({ owo.enter() }, 500)
        owo.postDelayed({ if (Tour.welcomed(this)) greet() }, 2600)
        scroll.postDelayed({ welcomeOrTip() }, 1400)
    }
    private var lastSay = 0L; private var lastTouch = 0L; private var lastFact = 0L; private var factsThisVisit = 0
    private fun owoSay(text: String, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastSay < 20_000) return
        lastSay = now; owo.say(text)
    }
    /** a hello on opening: at most every 30 min, and only when there's something kind to say */
    private fun greet() {
        val pr = getSharedPreferences("owo", MODE_PRIVATE)
        if (System.currentTimeMillis() - pr.getLong("greeted", 0) < 30 * 60_000) return
        val armed = AlarmStore.all(this).filter { it.enabled }
        val next = armed.minOfOrNull { Scheduler.next(it) }
        val h = java.time.LocalTime.now().hour
        val line = when {
            next != null && (h >= 21 || h < 2) -> OwoLines.night(countdown(next))
            h in 5..10 -> OwoLines.morning()
            armed.isEmpty() -> OwoLines.none()
            else -> return
        }
        pr.edit().putLong("greeted", System.currentTimeMillis()).apply()
        owoSay(line, force = true)
    }
    override fun dispatchTouchEvent(e: MotionEvent): Boolean { lastTouch = System.currentTimeMillis(); return super.dispatchTouchEvent(e) }
    /** idle for 45 s: a short sleepy fact (at most every 3 minutes, 3 per visit) */
    private val idle = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            if (now - lastTouch > 45_000 && now - lastFact > 180_000 && factsThisVisit < 3 && hasWindowFocus()) {
                lastFact = now; factsThisVisit++; owoSay(OwoLines.fact())
            }
            owo.postDelayed(this, 5_000)
        }
    }
    /** test copies only: adb shell am start -n com.owo.buzz.test/com.owo.buzz.MainActivity --es owo_act doze */
    private fun owoTest(i: Intent?) {
        if (!BuildConfig.DEBUG) return
        val a = i?.getStringExtra("owo_act") ?: return
        i.removeExtra("owo_act")
        owo.postDelayed({
            when (a) {
                "set" -> { owo.react("set"); owoSay(OwoLines.set("6:30 AM", "", "7 h 12 min"), true) }
                "setlabel" -> { owo.react("set"); owoSay(OwoLines.set("9:00 AM", "Staff meeting", "2 h"), true) }
                "removed" -> { owo.react("removed"); owoSay(OwoLines.removed(), true) }
                "off" -> { owo.react("toggle"); owoSay(OwoLines.off(), true) }
                "night" -> owoSay(OwoLines.night("7 h 12 min"), true)
                "fact" -> owoSay(OwoLines.fact(), true)
                "tour" -> tour()
                "welcome" -> Tour.welcome(this, "OWO Buzz") { tour() }
                "tip" -> { tipSlot.removeAllViews(); tipSlot.addView(Tour.tipCard(this, scroll, (tips().firstOrNull { it.id.startsWith("promo") } ?: tips().first())),
                    FrameLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dpi(14) }) }
                else -> owo.doAct(a)
            }
        }, 300)
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i) }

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
        val next = armed.minByOrNull { Scheduler.next(it) }
        status.text = if (next == null) "Nothing set. Your phone will stay still."
            else "${armed.size} buzz${if (armed.size > 1) "es" else ""} set · next in ${countdown(Scheduler.next(next))}"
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
            val extra = listOfNotNull(Days.text(a.days).ifBlank { null }, Patterns.all[a.pat]?.first?.takeIf { a.pat != "steady" }, "soft start".takeIf { a.gentle }, "firm".takeIf { a.firm }).joinToString(" · ")
            if (extra.isNotEmpty()) texts.addView(label(extra, 13f, if (a.enabled) Pal.accent else Pal.muted, Fonts.medium), lin(WRAP, WRAP).apply { topMargin = dpi(2) })
            texts.addView(label(if (a.enabled) "in ${countdown(Scheduler.next(a))}" else "off",
                13f, Pal.muted), lin(WRAP, WRAP).apply { topMargin = dpi(2) })
            row.addView(texts, lin(0, WRAP, 1f))
            val side = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.END }
            val sw = SoftSwitch(this).apply { set(a.enabled, false) }
            side.addView(sw)
            side.addView(Wave(this, Patterns.of(this, a), if (a.enabled) Pal.accent else alpha(Pal.muted, 0.5f)),
                lin(dpi(78), dpi(26)).apply { topMargin = dpi(14) })
            row.addView(side)
            val toggle = {
                val n = a.copy(enabled = !a.enabled)
                AlarmStore.put(this, n)
                if (n.enabled) toast(Scheduler.schedule(this, n)) else Scheduler.cancel(this, n)
                Tour.used(this, "toggle"); owo.react("toggle"); owoSay(if (n.enabled) OwoLines.on() else OwoLines.off(), force = true)
                sw.set(n.enabled, true); haptic(row)
                ui.postDelayed({ refresh() }, 230)
            }
            row.setOnClickListener { toggle() }
            row.setOnLongClickListener {
                ask("Remove this buzz?", "${timeText(a.hour, a.minute)}${if (a.label.isNotBlank()) " · ${a.label}" else ""}",
                    "Remove", "Keep") {
                    Scheduler.cancel(this, a); AlarmStore.remove(this, a.id); refresh()
                    owo.react("removed"); owoSay(OwoLines.removed(), force = true)
                }
                true
            }
            list.addView(row, lin(MATCH, WRAP).apply { bottomMargin = dpi(12) })
        }
    }

    /** a short taste of a pattern (twice through, no repeat) */
    private fun feel(p: LongArray) {
        val v = if (android.os.Build.VERSION.SDK_INT >= 31) getSystemService(android.os.VibratorManager::class.java).defaultVibrator else getSystemService(android.os.Vibrator::class.java)
        try { v.vibrate(android.os.VibrationEffect.createWaveform(p + p.drop(1).toLongArray(), -1)) } catch (_: Exception) {}
    }
    /** BUZZ LOG (Buzz feature #5) */
    private fun logSheet() {
        val (dlg, box) = openSheet()
        box.addView(label("Buzz log", 28f, Pal.ink, Fonts.light))
        box.addView(label("When each buzz went off, and what you did.", 14f, Pal.muted, Fonts.light), lin(WRAP, WRAP).apply { bottomMargin = dpi(12) })
        val a = BuzzLog.all(this)
        if (a.length() == 0) box.addView(label("Nothing yet. Your phone has been very still.", 15f, Pal.muted, Fonts.light), lin(WRAP, WRAP).apply { topMargin = dpi(10) })
        val day = java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.getDefault()); var last = ""
        for (i in 0 until minOf(a.length(), 80)) {
            val e = a.getJSONObject(i); val t = e.optLong("t")
            val d = day.format(java.util.Date(t)); if (d != last) { last = d; box.addView(caps(d), lin(WRAP, WRAP).apply { topMargin = dpi(12) }) }
            val what = when (e.optString("w")) { "buzzed" -> "Buzzed"; "stopped" -> "Stopped ✓"; "snoozed" -> "Snoozed"; else -> e.optString("w") }
            box.addView(LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dpi(6), 0, dpi(6))
                addView(label(DateFormat.getTimeFormat(this@MainActivity).format(java.util.Date(t)), 16f, Pal.ink, Fonts.light), lin(dpi(86), WRAP))
                addView(label(e.optString("l").ifBlank { "Buzz" }, 15f, Pal.ink, Fonts.regular).apply { maxLines = 1 }, lin(0, WRAP, 1f))
                addView(label(what, 13.5f, if (what.startsWith("Stopped")) Pal.accent else Pal.muted, Fonts.medium)) })
        }
        dlg.show()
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
                    h = c.get(Calendar.HOUR_OF_DAY); m = c.get(Calendar.MINUTE); show(); haptic(this); Tour.used(this@MainActivity, "quick")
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
        // REPEAT DAYS (Buzz feature #1)
        var days = 0
        box.addView(caps("Repeat"), lin(WRAP, WRAP).apply { topMargin = dpi(18) })
        val dayRow = LinearLayout(this).apply { gravity = Gravity.CENTER }
        val dayLbl = label("Once", 13f, Pal.muted).apply { gravity = Gravity.CENTER }
        val dayViews = ArrayList<TextView>()
        fun paintDays() { dayViews.forEachIndexed { i, v -> val on = days and (1 shl i) != 0
            v.setTextColor(if (on) Pal.onAccent else Pal.ink); v.background = if (on) shape(Pal.accent, dp(20f)) else shape(0, dp(20f), dpi(1), Pal.line) }
            dayLbl.text = Days.text(days); dayLbl.visibility = if (days == 0 || days in listOf(31, 96, 127)) View.GONE else View.VISIBLE }   // presets already say it
        Days.short.forEachIndexed { i, d -> dayRow.addView(label(d, 14f, Pal.ink, Fonts.medium).apply { gravity = Gravity.CENTER; contentDescription = listOf("Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday")[i]
            setOnClickListener { days = days xor (1 shl i); paintDays(); haptic(this) } }.also { dayViews += it }, lin(dpi(38), dpi(38)).apply { leftMargin = dpi(3); rightMargin = dpi(3) }) }
        box.addView(dayRow, lin(MATCH, WRAP).apply { topMargin = dpi(8) })
        val presets = LinearLayout(this).apply { gravity = Gravity.CENTER }
        for ((t, v) in listOf("Once" to 0, "Mon–Fri" to 31, "Weekends" to 96, "Every day" to 127))
            presets.addView(label(t, 12.5f, Pal.muted, Fonts.medium).apply { setPadding(dpi(10), dpi(6), dpi(10), dpi(6)); setOnClickListener { days = v; paintDays() } })
        box.addView(presets); box.addView(dayLbl); paintDays()
        // PATTERN (Buzz feature #2): tap to feel it
        var pat = "steady"
        box.addView(caps("Pattern"), lin(WRAP, WRAP).apply { topMargin = dpi(16) })
        val patRow = LinearLayout(this)
        val patViews = HashMap<String, TextView>()
        fun paintPat() { patViews.forEach { (k, v) -> val on = k == pat
            v.setTextColor(if (on) Pal.onAccent else Pal.ink); v.background = if (on) shape(Pal.accent, dp(18f)) else shape(0, dp(18f), dpi(1), Pal.line) } }
        Patterns.all.forEach { (k, nv) -> patRow.addView(label(nv.first, 14f, Pal.ink, Fonts.medium).apply { setPadding(dpi(14), dpi(8), dpi(14), dpi(8))
            setOnClickListener { pat = k; paintPat(); feel(if (k == "steady") BuzzService.pattern(this@MainActivity) else nv.second) } }.also { patViews[k] = it }, lin(WRAP, WRAP).apply { rightMargin = dpi(8) }) }
        box.addView(android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(patRow) }, lin(MATCH, WRAP).apply { topMargin = dpi(8) }); paintPat()
        // GENTLE START (#3) and FIRM STOP (#4)
        var gentle = false; var firm = false
        fun opt(t: String, sub: String, set: (Boolean) -> Unit) = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dpi(10), 0, dpi(4))
            val tx = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; addView(label(t, 15.5f, Pal.ink, Fonts.medium)); addView(label(sub, 12.5f, Pal.muted, Fonts.light)) }
            addView(tx, lin(0, WRAP, 1f)); val sw = SoftSwitch(this@MainActivity); addView(sw)
            setOnClickListener { sw.set(!sw.on, true); set(sw.on); haptic(this) } }
        box.addView(opt("Gentle start", "Starts soft, full strength after 30 s") { gentle = it }, lin(MATCH, WRAP).apply { topMargin = dpi(8) })
        box.addView(opt("Firm stop", "Hold Stop 2 s · 3 snoozes max. For heavy sleepers") { firm = it })
        box.addView(pill("Set buzz", true) {
            val a = AlarmStore.add(this, h, m, name.text.toString().trim(), days, pat, gentle, firm)
            if (a.label.isNotBlank()) Tour.used(this, "label")
            val at = Scheduler.schedule(this, a)
            toast(at); dlg.dismiss(); refresh()
            owo.react("set"); owoSay(OwoLines.set(timeText(a.hour, a.minute), a.label, countdown(at)), force = true)
        }, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        show()
        dlg.show()
    }

    private fun about() = Tour.used(this, "about").let { aboutSheet("OWO Buzz", "Silent alarms. Vibration only.",
        "An alarm that only vibrates, never rings: for meetings, class and church. It shows over the lock screen " +
            "and stays dim so it never lights up the room.",
        listOf(), "StarScientist7/owo-buzz", onUpdate = { checkUpdates() }, onSupport = { supportSheet() }, onBackup = { backupSheet() }, love = true,
        onTour = { tour() }) }

    // ---------------------------------------------------------------- showing people around
    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        scroll.postDelayed({ welcomeOrTip() }, 400)
    }
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (!Tour.back()) super.onBackPressed() }

    private var welcomedNow = false
    private fun welcomeOrTip() {
        if (welcomedNow || isFinishing) return
        welcomedNow = true
        if (!Tour.welcomed(this)) { WhatsNew.mark(this); Tour.welcome(this, "OWO Buzz") { tour() }; return }
        if (WhatsNew.due(this)) { whatsNewSheet(); return }
        val t = Tour.pickTip(this, tips()) ?: return
        tipSlot.addView(Tour.tipCard(this, scroll, t), FrameLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dpi(14) })
    }

    private fun stNew() = Stop("set a buzz",
        "Tap here, pick a time (or +15 min, +30 min, +1 h, +2 h for meetings) and add a label if you like.", { listOf(newBtn) })
    private fun stList() = Stop("your buzzes",
        "Tap a buzz to pause it or switch it back on. Long-press to remove it. The little wave shows how it will vibrate.", { listOf(list) })
    private fun stAbout() = Stop("share and  i ",
        "The paper plane shares OWO Buzz with a friend. The  i  holds updates, Support OWO, and this tour again whenever you want it.", { listOf(shareView, aboutView) },
        extra = "Show me the About page" to { Tour.aboutNext = true; about() })
    private fun stKeep() = Stop("keepsakes", "Friends who type your invite code earn you keepsakes: 5 friends get you the Silver Pin, 20 get you the Gold Crown plus the Heartbeat buzz. Your code and how close you are live under the paper plane.", { listOf(shareView) })
    private fun tourStops() = listOfNotNull(
        stNew(), stList(),
        if (banner.visibility == View.VISIBLE) Stop("one thing to fix",
            "When this card shows, tap it: it takes you to the phone setting that would otherwise make buzzes late on a locked phone.",
            { listOf(banner) }) else null,
        stKeep(), stAbout())
    private fun tour() { scroll.smoothScrollTo(0, 0); Tour.run(this, scroll, tourStops()) }

    private fun has(pkg: String) = try { packageManager.getPackageInfo(pkg, 0); true } catch (e: Exception) { false }
    private val site = "https://starscientist7.github.io/owo/"
    /** OWO recommends his siblings, but only the apps this phone doesn't already have */
    private fun promos() = listOf(
        Triple("com.owo.tik", "promo_tik", "My friend OWO TIK saves videos, songs and pictures from a link in almost any app, in the best quality, and shows the data cost first."),
        Triple("com.owo.volt", "promo_volt", "OWO Volt guards your battery and tells you the moment the power goes off."),
        Triple("com.owo.planner", "promo_planner", "Got goals? OWO Planner breaks them into small steps and keeps a 🔥 streak for daily habits."),
        Triple("com.owo.sentinel", "promo_sentinel", "If a thief swaps your SIM, OWO Sentinel quietly texts you where your phone is."),
    ).filter { !has(it.first) }.map { (_, id, text) -> Tip(id, text, link = "Get it free →" to site) }

    /** two Buzz tips, then one OWO sibling, and so on */
    private fun tips(): List<Tip> {
        val t = listOfNotNull(
            if (Love.friends(this) >= 20) null else Tip("keepsakes", "Bring 5 friends with your invite code and you get the Silver Pin. Bring 20 for the Gold Crown and the Heartbeat buzz. Bragging rights included.", stKeep()),
            Tip("quick", "In a hurry? In New buzz, tap +15 min, +30 min, +1 h or +2 h and you're set.", stNew()),
            Tip("toggle", "Tap a buzz to pause it without deleting it. Tap again to switch it back on.", stList()),
            Tip("label", "Give a buzz a label like “Staff meeting”: it shows big on the buzz screen so you know why it's buzzing."),
            Tip("snooze", "When it buzzes, Snooze ${Scheduler.SNOOZE_MIN} min is a big button you can hit without looking."),
            Tip("silent", "Buzz never makes a sound, even with your ringer on. Made for class, church and meetings."),
            Tip("about", "Tap  i  for updates, Support OWO, and this tour again.", stAbout()))
        val pr = promos().shuffled().toMutableList(); val out = ArrayList<Tip>()
        t.forEachIndexed { i, tip -> out += tip; if (i % 2 == 1 && pr.isNotEmpty()) out += pr.removeAt(0) }
        return out + pr
    }

    /** "Tell OWO what you think": anonymous, straight to STAR's inbox (kept and sent later when offline) */
    private fun feedbackCard(box: LinearLayout, dlg: android.app.Dialog) {
        box.addView(caps("Tell OWO what you think", Pal.accent))
        fun field(h: String, lines: Int) = android.widget.EditText(this).apply {
            hint = h; setHintTextColor(alpha(Pal.muted, 0.85f)); setTextColor(Pal.ink); textSize = 15f; typeface = Fonts.regular
            background = shape(alpha(Pal.ink, 0.06f), dp(18f), dpi(1), alpha(Pal.ink, 0.14f))
            setPadding(dpi(14), dpi(12), dpi(14), dpi(12)); gravity = Gravity.TOP or Gravity.START
            if (lines == 1) isSingleLine = true else minLines = lines
            filters = arrayOf(android.text.InputFilter.LengthFilter(if (lines == 1) 120 else 1000))
        }
        val msg = field("An idea, a bug, a kind word…", 3)
        val reach = field("How can STAR reach you? (optional)", 1)
        box.addView(msg, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        box.addView(reach, lin(MATCH, WRAP).apply { topMargin = dpi(8) })
        val note = label("Anonymous, unless you add a way to reach you.", 12.5f, Pal.muted).apply { gravity = Gravity.CENTER }
        var busy = false
        box.addView(pill("Send to OWO", true) {
            val m = msg.text.toString().trim()
            if (m.length < 2) { msg.requestFocus(); note.text = "Write a few words first." }
            else if (!busy) {
                busy = true; note.text = "Sending…"
                Love.feedback(this, m, reach.text.toString()) { ok ->
                    busy = false; dlg.dismiss(); owo.react("set")
                    owoSay(if (ok) "thank you! STAR will read this ♥" else "got it! it's saved and will reach STAR soon ♥", true)
                }
            }
        }, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        box.addView(note, lin(MATCH, WRAP).apply { topMargin = dpi(8) })
        box.addView(label("Prefer email? starscientist.contact@gmail.com", 12.5f, Pal.muted).apply {
            gravity = Gravity.CENTER; setPadding(0, dpi(6), 0, dpi(6)); paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
            setOnClickListener {
                val mail = "starscientist.contact@gmail.com"
                try { startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO,
                    android.net.Uri.parse("mailto:$mail?subject=" + android.net.Uri.encode("OWO Buzz feedback")))) }
                catch (_: Exception) {
                    getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("email", mail))
                    note.text = "No email app here, so the address is copied ✓"
                }
            }
        }, lin(MATCH, WRAP).apply { topMargin = dpi(2) })
        box.addView(android.view.View(this).apply { setBackgroundColor(alpha(Pal.ink, 0.12f)) }, lin(MATCH, dpi(1)).apply { topMargin = dpi(20); bottomMargin = dpi(18) })
    }

    private val REQ_BACKUP = 4401
    private val REQ_RESTORE = 4402
    // ---- back up & restore (a .owo file the user keeps wherever they like) ----
    private fun backupSheet() {
        val (dlg, box) = openSheet()
        box.addView(caps("Back up & restore", Pal.accent))
        box.addView(label("One small file with " + Backup.WHAT + ". Keep it somewhere safe (Downloads, Google Drive…) and restore it on a new phone.",
            14f, Pal.muted, Fonts.regular).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(pill("Back up now", true) { dlg.dismiss()
            try { startActivityForResult(android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).addCategory(android.content.Intent.CATEGORY_OPENABLE)
                .setType("application/octet-stream").putExtra(android.content.Intent.EXTRA_TITLE, Backup.fileName()), REQ_BACKUP) }
            catch (_: Exception) { toastIt("This phone has no file picker") } }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        box.addView(pill("Restore from a file", false) { dlg.dismiss()
            try { startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).addCategory(android.content.Intent.CATEGORY_OPENABLE)
                .setType("*/*"), REQ_RESTORE) }
            catch (_: Exception) { toastIt("This phone has no file picker") } }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        dlg.show()
    }

    private fun toastIt(t: String) = android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_LONG).show()

    @Deprecated("simple and enough here")
    override fun onActivityResult(req: Int, res: Int, data: android.content.Intent?) {
        super.onActivityResult(req, res, data)
        val uri = data?.data
        if (res != RESULT_OK || uri == null || (req != REQ_BACKUP && req != REQ_RESTORE)) return
        if (req == REQ_BACKUP) {
            val ok = try { contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Backup.export(this).toByteArray()) }; true } catch (_: Exception) { false }
            toastIt(if (ok) "Backed up ✓ Keep that file safe." else "Couldn't save there. Try another place?")
            if (ok) owo.react("set")
            return
        }
        val text = try { contentResolver.openInputStream(uri)!!.use { s -> s.readBytes().takeIf { it.size < 2_000_000 }?.toString(Charsets.UTF_8) } } catch (_: Exception) { null }
        if (text == null) { toastIt("Couldn't read that file."); return }
        val (dlg, box) = openSheet()
        box.addView(caps("Back up & restore", Pal.accent))
        box.addView(label("This replaces " + Backup.WHAT + " on this phone with what's in the backup.", 14f, Pal.muted, Fonts.regular).apply { setLineSpacing(0f, 1.25f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(pill("Restore it", true) { dlg.dismiss()
            val err = try { Backup.restore(this, text) } catch (_: Exception) { "Something in that backup didn't fit." }
            if (err != null) toastIt(err) else { toastIt("Restored ✓ Welcome back!"); recreate() } }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        box.addView(pill("Cancel", false) { dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        dlg.show()
    }

    /** once after an update: what changed, in a short list */
    private fun whatsNewSheet() {
        val (dlg, box) = openSheet()
        box.addView(caps("What's new ✨", Pal.accent))
        box.addView(label("You're on ${Updater.current(this)}. Here's what OWO has been up to:", 13.5f, Pal.muted, Fonts.regular), lin(MATCH, WRAP).apply { topMargin = dpi(6) })
        for ((t, l) in WhatsNew.ITEMS) {
            box.addView(label(t, 15.5f, Pal.accent, Fonts.regular).apply { paint.isFakeBoldText = true }, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
            box.addView(label(l, 14f, Pal.ink, Fonts.regular).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(2) })
        }
        box.addView(pill("Got it, OWO", true) { dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(22) })
        dlg.show(); owo.react("set")
    }

    /** a reply from STAR to this phone's feedback (shown once) */
    /** the app crashed last time: say sorry once, and offer to tell STAR what happened */
    /** Share: send the app itself (offline, no data for the friend) or just a link */
    private var wasWelcomed = false     // true from the second launch on: never ask for a code on top of the welcome

    private fun shareSheet() {
        Tour.used(this, "keepsakes")
        val (dlg, box) = openSheet()
        box.addView(caps("Share OWO Buzz", Pal.accent))
        Love.myCode(this)?.let { code ->
            val n = Love.brought(this)
            box.addView(label(if (n > 0) "Your invite code: $code · you've brought $n friend${if (n == 1) "" else "s"} 🏆" else "Your invite code: $code. Friends type it once and you get the credit 🏆",
                14f, Pal.ink, Fonts.regular).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        }
        box.addView(android.widget.LinearLayout(this).apply { gravity = Gravity.CENTER
            for ((t, art, need) in listOf(Triple("Silver Pin", R.drawable.keepsake_pin, 5), Triple("Gold Crown", R.drawable.keepsake_crown, 20))) { val got = Love.friends(this@MainActivity) >= need
                addView(android.widget.ImageView(this@MainActivity).apply { setImageResource(art); alpha = if (got) 1f else 0.35f; if (!got) colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) }) }, android.widget.LinearLayout.LayoutParams(dpi(30), dpi(30)).apply { marginStart = dpi(8) })
                addView(label(t, 14f, Pal.ink, Fonts.regular).apply { alpha = if (got) 1f else 0.35f; setPadding(dpi(6), 0, dpi(8), 0) }) }
        }, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        box.addView(label(Love.ladderLine(this), 13.5f, Pal.accent, Fonts.regular).apply { gravity = Gravity.CENTER }, lin(MATCH, WRAP).apply { topMargin = dpi(6) })
        if (Perk.on) box.addView(label("", 13.5f, Pal.ink, Fonts.regular).apply { gravity = Gravity.CENTER; setPadding(0, dpi(8), 0, dpi(8))
            fun bind() { text = if (Perk.heartbeat(this@MainActivity)) "💛 Heartbeat buzz is on · tap for the classic buzz" else "Classic buzz is on · tap for your Heartbeat buzz 💛" }
            bind(); setOnClickListener { Perk.setHeartbeat(this@MainActivity, !Perk.heartbeat(this@MainActivity)); bind(); recreate() } }, lin(MATCH, WRAP))
        if (Love.canThankFriend(this)) box.addView(label("Got a friend's code? Type it here ›", 14.5f, Pal.accent, Fonts.regular).apply { setPadding(0, dpi(12), 0, dpi(2)); setOnClickListener { dlg.dismiss(); inviteAskSheet() } }, lin(MATCH, WRAP))
        box.addView(pill("Send the app itself", true) { dlg.dismiss(); if (!ShareApp.sendApk(this)) ShareApp.send(this) }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        box.addView(label(ShareApp.offlineLine(this), 14f, Pal.muted, Fonts.regular).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(label("Send a link instead", 15f, Pal.ink, Fonts.regular).apply { gravity = Gravity.CENTER; setPadding(0, dpi(16), 0, dpi(6)); setOnClickListener { dlg.dismiss(); ShareApp.send(this@MainActivity) } }, lin(MATCH, WRAP))
        box.addView(label("Not now", 15f, Pal.muted, Fonts.regular).apply { gravity = Gravity.CENTER; setPadding(0, dpi(10), 0, dpi(6)); setOnClickListener { dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.show()
    }

    /** asked once, on a new install's second launch: who sent you OWO? (credits the friend's code) */
    private fun inviteAskSheet() {
        Love.askedInvite(this)
        val (dlg, box) = openSheet()
        box.addView(caps("Did a friend send you OWO?", Pal.accent))
        box.addView(label("Type their invite code. They get a trophy, you get OWO's eternal gratitude.", 15f, Pal.ink, Fonts.regular).apply { setLineSpacing(0f, 1.3f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        val code = android.widget.EditText(this).apply {
            hint = "Their code, like K7F2X"; setHintTextColor(alpha(Pal.muted, 0.85f)); setTextColor(Pal.ink); textSize = 17f; typeface = Fonts.regular
            background = shape(alpha(Pal.ink, 0.06f), dp(18f), dpi(1), alpha(Pal.ink, 0.14f)); setPadding(dpi(14), dpi(12), dpi(14), dpi(12))
            isSingleLine = true; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            filters = arrayOf(android.text.InputFilter.LengthFilter(8), android.text.InputFilter.AllCaps()); letterSpacing = 0.12f
        }
        box.addView(code, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        val why = label("", 13.5f, Pal.muted, Fonts.regular).apply { visibility = View.GONE }
        box.addView(why, lin(MATCH, WRAP).apply { topMargin = dpi(8) })
        var busy = false
        box.addView(pill("Thank my friend", true) {
            if (busy) return@pill
            busy = true; why.visibility = View.GONE
            Love.redeem(this, code.text.toString()) { r ->
                busy = false
                if (r == null) { dlg.dismiss(); android.widget.Toast.makeText(this, "Done! Your friend just got a trophy 🏆", android.widget.Toast.LENGTH_LONG).show() }
                else { why.text = r; why.visibility = View.VISIBLE }
            }
        }, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        box.addView(label("No, I found it myself", 15f, Pal.muted, Fonts.regular).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.show()
    }

    /** a milestone reached: a square card for socials (each milestone offered once) */
    private fun bragSheet(n: Int) {
        val bmp = Brag.card(this, n)
        val (dlg, box) = openSheet()
        box.addView(caps("Show it off? 🌙", Pal.accent))
        box.addView(label("A card for your socials. Your friends see you're up, OWO gets a tiny ad. Everyone wins.", 14.5f, Pal.muted, Fonts.regular).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        val pic = android.widget.ImageView(this).apply {
            setImageBitmap(bmp); scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            clipToOutline = true; outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(14f)) }
            }
        }
        box.addView(pic, lin(dpi(270), dpi(270)).apply { topMargin = dpi(16); gravity = Gravity.CENTER_HORIZONTAL })
        box.addView(pill("Share it", true) { Brag.answered(this, n); dlg.dismiss(); Brag.share(this, bmp) }, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
        box.addView(label("Not now", 15f, Pal.muted, Fonts.regular).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { Brag.answered(this@MainActivity, n); dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.setOnCancelListener { Brag.answered(this, n) }
        dlg.show()
    }

    /** a friend used this phone's code: celebrate once, nudge another share */
    private fun cheerSheet() {
        val n = Love.brought(this)
        val (dlg, box) = openSheet()
        box.addView(caps("You brought a friend! 🏆", Pal.accent))
        box.addView(label(if (n == 1) "Someone joined OWO with your invite code. OWO is proud of you." else "$n friends have joined OWO with your code. OWO is considering naming a sandwich after you.",
            16f, Pal.ink, Fonts.regular).apply { setLineSpacing(0f, 1.3f) }, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        box.addView(pill("Send it to one more", true) { dlg.dismiss(); shareSheet() }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        box.addView(label("Nice", 15f, Pal.muted, Fonts.regular).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.show()
    }

    /** a keepsake reached (5 friends = Silver Pin, 20 = Gold Crown): shown once, a proper moment */
    private fun keepsakeSheet(tier: Int) {
        val n = Love.friends(this)
        val (dlg, box) = openSheet()
        if (tier >= 20 && !Perk.on) dlg.setOnDismissListener { if (!isFinishing) recreate() }   // put the gold on
        box.addView(android.widget.ImageView(this).apply { setImageResource(if (tier >= 20) R.drawable.keepsake_crown else R.drawable.keepsake_pin); scaleX = .5f; scaleY = .5f; alpha = 0f; animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(150).setDuration(650).setInterpolator(android.view.animation.OvershootInterpolator(2.2f)).start() }, lin(dpi(150), dpi(150)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        box.addView(caps(Love.keepsakeTitle(tier), Pal.accent))
        box.addView(label(Love.keepsakeLine(tier, n) + (if (tier >= 20) "\n\nPerk unlocked: the Heartbeat buzz (lub-DUB, made for crown wearers) and a golden sleep mask for OWO. Switch it under Share." else ""),
            16f, Pal.ink, Fonts.regular).apply { setLineSpacing(0f, 1.3f) }, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        box.addView(pill("Show it off", true) { dlg.dismiss(); if (!Brag.shareKeepsake(this, tier)) shareSheet() }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        box.addView(label("Wear it proudly", 15f, Pal.muted, Fonts.regular).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.show()
    }

    private fun crashSheet() {
        val (dlg, box) = openSheet()
        box.addView(caps("Oops, OWO tripped 🙈", Pal.accent))
        box.addView(label("OWO tripped over a cable and the app closed. Sorry! A short note about what broke (nothing personal) is on its way to STAR, so the fix comes in the next update.", 16f, Pal.ink, Fonts.regular).apply { setLineSpacing(0f, 1.3f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        box.addView(label("Remember what you tapped just before? Telling STAR gets it fixed twice as fast. (Fixing speed not scientifically measured.)", 14f, Pal.muted, Fonts.regular).apply { setLineSpacing(0f, 1.25f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(pill("Tell STAR what happened", true) { dlg.dismiss(); supportSheet() }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        box.addView(label("Not now", 15f, Pal.muted, Fonts.regular).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.show()
    }

    private fun replySheet(r: Love.Reply) {
        val (dlg, box) = openSheet()
        dlg.setOnDismissListener { Love.replyRead(this, r.id) }      // counted as read only once it was on screen
        box.addView(caps("STAR replied ♥", Pal.accent))
        if (r.quote.isNotBlank()) box.addView(label("You wrote: “${r.quote}”", 13.5f, Pal.muted, Fonts.regular).apply { setLineSpacing(0f, 1.25f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        box.addView(label(r.message, 16.5f, Pal.ink, Fonts.regular).apply { setLineSpacing(0f, 1.3f); setTextIsSelectable(true) },
            lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        box.addView(pill("Thanks, OWO", true) { dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(20) })
        dlg.show(); owo.react("set")
    }

    /** right after a happy moment: a tip (or, where tipping can't work, a friend share). Once a month at most. */
    private fun tipSheet() {
        val (dlg, box) = openSheet()
        val tip = TipJar.canTip(this)
        box.addView(caps("OWO did good today? 🌙", Pal.accent))
        box.addView(label(TipJar.line(this), 14.5f, Pal.muted, Fonts.regular).apply { setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        val go: () -> Unit = if (tip) ({ supportSheet() }) else ({ shareSheet() })
        box.addView(pill(if (tip) "Tip STAR ☕" else "Tell a friend", true) { TipJar.answered(this, true); dlg.dismiss(); go() }, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
        box.addView(label("Maybe later", 15f, Pal.muted, Fonts.regular).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { TipJar.answered(this@MainActivity, false); dlg.dismiss() } }, lin(MATCH, WRAP))
        dlg.setOnCancelListener { TipJar.answered(this, false) }
        dlg.show()
    }

    private fun supportSheet() {
        val (dlg, box) = openSheet()
        feedbackCard(box, dlg)
        box.addView(label("Support OWO", 30f, Pal.ink, Fonts.light))
        box.addView(label(Support.NOTE, 14.5f, Pal.muted).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.3f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(label(Support.SOON, 14.5f, alpha(Pal.ink, 0.8f)).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.25f) },
            lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        box.addView(pill("Tell a friend", true) { dlg.dismiss(); shareSheet() }, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
        dlg.show()
    }

    /** after "Later": a small strip stays until they update (says "ready" once it's pre-downloaded on Wi-Fi) */
    private fun updStrip() {
        updSlot.removeAllViews()
        val r = Updater.available(this) ?: return
        val ready = Updater.ready(this, r)
        updSlot.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dpi(16), dpi(12), dpi(14), dpi(12))
            background = ripple(shape(alpha(Pal.accent, 0.10f), dp(20f), dpi(1), alpha(Pal.accent, 0.5f)), dp(20f))
            addView(label("✦  Buzz ${r.version} is " + (if (ready) "ready to install" else "out"), 14f, Pal.ink, Fonts.regular), lin(0, WRAP, 1f))
            addView(label(if (ready) "Install →" else "Update →", 13.5f, Pal.accent, Fonts.medium))
            setOnClickListener { offerUpdate(r) }
        }, FrameLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dpi(14) })
    }

    private fun offerUpdate(r: Updater.Release) {
        val (dlg, box) = openSheet()
        box.addView(caps("Update available", Pal.accent))
        box.addView(label("OWO Buzz ${r.version}", 30f, Pal.ink, Fonts.light), lin(WRAP, WRAP).apply { topMargin = dpi(6) })
        box.addView(label("You have ${Updater.current(this)}", 14.5f, Pal.muted, Fonts.light))
        if (r.notes.isNotBlank()) box.addView(label(r.notes.replace("**", "").take(600), 14f, alpha(Pal.ink, 0.8f)).apply {
            setLineSpacing(0f, 1.25f) }, lin(MATCH, WRAP).apply { topMargin = dpi(14) })
        val ready = Updater.ready(this, r)
        val info = label(if (ready) "Already downloaded · installs in seconds"
            else "%.1f MB".format(r.size / 1048576.0) + if (Updater.metered(this)) " · on mobile data" else " · on Wi-Fi", 13.5f, Pal.muted).apply { gravity = Gravity.CENTER }
        box.addView(info, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        box.addView(pill(if (ready) "Install now" else "Update now", true) { Updater.start(this, r) { info.text = it } }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        box.addView(pill("Later", false) { Updater.later(this, r); dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
        dlg.setOnDismissListener { updStrip() }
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

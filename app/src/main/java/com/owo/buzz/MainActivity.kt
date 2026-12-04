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
    private var entered = false
    private val ui = Handler(Looper.getMainLooper())
    private val tick = object : Runnable { override fun run() { refresh(); ui.postDelayed(this, 30_000) } }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Pal.load(this); Fonts.load(this)
        whisperWindow()
        val frame = FrameLayout(this)
        frame.addView(GlowBg(this), FrameLayout.LayoutParams(MATCH, MATCH))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false; clipToPadding = false; addView(col) }
        frame.addView(scroll, FrameLayout.LayoutParams(MATCH, MATCH))
        val scrim = scrim(); frame.addView(scrim, FrameLayout.LayoutParams(MATCH, 0))
        frame.setOnApplyWindowInsetsListener { _, ins ->
            col.setPadding(dpi(22), dpi(26) + ins.systemWindowInsetTop, dpi(22), dpi(40))
            scrim.layoutParams = scrim.layoutParams.apply { height = ins.systemWindowInsetTop + dpi(16) }
            ins
        }

        // OWO's stage: the date row, title and tagline, with OWO on a see-through layer on top
        val head = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(caps(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE · d MMMM"))), lin(0, WRAP, 1f))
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
        setContentView(frame)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        Updater.resume(this); Love.resume(this)
        owoTest(intent)
        lastTouch = System.currentTimeMillis(); factsThisVisit = 0; owo.removeCallbacks(idle); owo.postDelayed(idle, 5_000)
        Updater.check(this, "owo-buzz", false) { r -> updStrip(); r?.let { offerUpdate(it) } }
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
        if (BuildConfig.DEBUG) banner.visibility = View.GONE        // the OWO test copy skips setup by design
        tick.run()
    }

    override fun onPause() { owo.removeCallbacks(idle); Love.pause(this); ui.removeCallbacks(tick); super.onPause() }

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
        val next = armed.minOfOrNull { Scheduler.nextTrigger(it.hour, it.minute) }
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
        box.addView(pill("Set buzz", true) {
            val a = AlarmStore.add(this, h, m, name.text.toString().trim())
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
        listOf(), "StarScientist7/owo-buzz", onUpdate = { checkUpdates() }, onSupport = { supportSheet() }, love = true,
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
        if (!Tour.welcomed(this)) { Tour.welcome(this, "OWO Buzz") { tour() }; return }
        val t = Tour.pickTip(this, tips()) ?: return
        tipSlot.addView(Tour.tipCard(this, scroll, t), FrameLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dpi(14) })
    }

    private fun stNew() = Stop("set a buzz",
        "Tap here, pick a time (or +15 min, +30 min, +1 h, +2 h for meetings) and add a label if you like.", { listOf(newBtn) })
    private fun stList() = Stop("your buzzes",
        "Tap a buzz to pause it or switch it back on. Long-press to remove it. The little wave shows how it will vibrate.", { listOf(list) })
    private fun stAbout() = Stop("the  i  button",
        "Updates, Support OWO, and this tour again whenever you want it.", { listOf(aboutView) })
    private fun tourStops() = listOfNotNull(
        stNew(), stList(),
        if (banner.visibility == View.VISIBLE) Stop("one thing to fix",
            "When this card shows, tap it: it takes you to the phone setting that would otherwise make buzzes late on a locked phone.",
            { listOf(banner) }) else null,
        stAbout())
    private fun tour() { scroll.smoothScrollTo(0, 0); Tour.run(this, scroll, tourStops()) }

    private fun has(pkg: String) = try { packageManager.getPackageInfo(pkg, 0); true } catch (e: Exception) { false }
    private val site = "https://starscientist7.github.io/owo/"
    /** OWO recommends his siblings, but only the apps this phone doesn't already have */
    private fun promos() = listOf(
        Triple("com.owo.tik", "promo_tik", "My friend OWO TIK saves videos and songs from TikTok and YouTube, and shows the data cost first."),
        Triple("com.owo.volt", "promo_volt", "OWO Volt guards your battery and tells you the moment the power goes off."),
        Triple("com.owo.planner", "promo_planner", "Got goals? OWO Planner breaks them into small steps and keeps a 🔥 streak for daily habits."),
        Triple("com.owo.sentinel", "promo_sentinel", "If a thief swaps your SIM, OWO Sentinel quietly texts you where your phone is."),
    ).filter { !has(it.first) }.map { (_, id, text) -> Tip(id, text, link = "Get it free →" to site) }

    /** two Buzz tips, then one OWO sibling, and so on */
    private fun tips(): List<Tip> {
        val t = listOf(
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

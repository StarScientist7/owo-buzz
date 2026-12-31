package com.owo.buzz

// OWO BUZZ "Whisper" kit: quiet and calm, like a watch face. Midnight ink + one soft lavender
// (a lilac version for light mode). Thin Outfit numerals (SIL OFL).

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt
import kotlin.math.sin

/** Buzz's perk for the Gold Crown (20 friends): the "Heartbeat" buzz (switchable) and a golden sleep mask */
object Perk {
    var on = false
    fun heartbeat(c: Context) = on && c.getSharedPreferences("perk", Context.MODE_PRIVATE).getBoolean("heartbeat", true)
    fun setHeartbeat(c: Context, v: Boolean) = c.getSharedPreferences("perk", Context.MODE_PRIVATE).edit().putBoolean("heartbeat", v).apply()
}

object Pal {
    var dark = true
    var bg = 0; var card = 0; var ink = 0; var muted = 0; var line = 0; var accent = 0; var onAccent = 0
    private fun c(v: Long) = v.toInt()
    fun load(ctx: Context) {
        dark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        if (dark) {
            bg = c(0xFF0E1020); card = c(0xFF171A2E); ink = c(0xFFE9E6F5); muted = c(0xFF7F7B99)
            line = c(0xFF262A42); accent = c(0xFFA99DFF); onAccent = c(0xFF0E1020)
        } else {
            bg = c(0xFFF1EEF6); card = c(0xFFFFFFFF); ink = c(0xFF221E33); muted = c(0xFF8C86A0)
            line = c(0xFFE3DEEC); accent = c(0xFF7D6BEA); onAccent = c(0xFFFFFFFF)
        }
        Perk.on = Love.friends(ctx) >= 20
    }
    /** the ring screen is always dim and dark, so it never lights up a meeting room */
    fun night() { dark = true; bg = c(0xFF06070D); card = c(0xFF111321); ink = c(0xFFB9B4D6); muted = c(0xFF5E5A78)
        line = c(0xFF1E2133); accent = c(0xFF8F82E6); onAccent = c(0xFF06070D) }
}

object Fonts {
    lateinit var thin: Typeface; lateinit var light: Typeface; lateinit var regular: Typeface; lateinit var medium: Typeface
    private fun v(ctx: Context, w: Int) = Typeface.Builder(ctx.assets, "fonts/outfit.ttf").setFontVariationSettings("'wght' $w").build()
    fun load(ctx: Context) {
        if (::thin.isInitialized) return
        thin = v(ctx, 150); light = v(ctx, 300); regular = v(ctx, 400); medium = v(ctx, 550)
    }
}

fun Context.dp(v: Float) = v * resources.displayMetrics.density
fun Context.dpi(v: Number) = dp(v.toFloat()).roundToInt()
fun alpha(c: Int, a: Float) = (c and 0x00FFFFFF) or ((a * 255).roundToInt() shl 24)
fun shape(color: Int, radius: Float, stroke: Int = 0, strokeColor: Int = 0) = GradientDrawable().apply {
    setColor(color); cornerRadius = radius; if (stroke > 0) setStroke(stroke, strokeColor)
}
fun ripple(content: Drawable?, radius: Float) =
    RippleDrawable(ColorStateList.valueOf(alpha(Pal.accent, 0.18f)), content, shape(Color.WHITE, radius))
fun Context.label(text: CharSequence, sp: Float, color: Int = Pal.ink, tf: Typeface = Fonts.regular) = TextView(this).apply {
    this.text = text; textSize = sp; setTextColor(color); typeface = tf
}
fun Context.caps(text: String, color: Int = Pal.muted) = label(text.uppercase(), 11f, color, Fonts.medium).apply { letterSpacing = 0.18f }
fun lin(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)
const val MATCH = -1
const val WRAP = -2

fun Context.card(v: View, pad: Int = 18) = v.apply {
    background = shape(Pal.card, dp(26f), if (Pal.dark) dpi(1) else 0, Pal.line)
    elevation = if (Pal.dark) 0f else dp(2f)
    if (android.os.Build.VERSION.SDK_INT >= 28) outlineSpotShadowColor = alpha(Pal.accent, 0.35f)     // Android 8 has no coloured shadows
    setPadding(dpi(pad), dpi(pad), dpi(pad), dpi(pad))
}

/** soft pill button: filled lavender, or a quiet outline */
fun Context.pill(t: String, filled: Boolean, click: () -> Unit) =
    label(t, 16f, if (filled) Pal.onAccent else Pal.ink, Fonts.medium).apply {
        gravity = Gravity.CENTER; setPadding(dpi(20), dpi(15), dpi(20), dpi(15))
        background = ripple(if (filled) shape(Pal.accent, dp(30f)) else shape(0, dp(30f), dpi(1), Pal.line), dp(30f))
        setOnClickListener { click() }
    }

/** the buzz pattern drawn as a soft waveform: wavy where it vibrates, flat where it rests */
class Wave(ctx: Context, private val pattern: LongArray, var color: Int = Pal.accent) : View(ctx) {
    var live = false
        set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val path = Path()
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val total = pattern.sum().toFloat()
        val phase = if (live) (SystemClock.uptimeMillis() % 400) / 400f * 6.283f else 0f
        path.reset(); path.moveTo(0f, h / 2)
        var t = 0L
        for ((i, seg) in pattern.withIndex()) {
            val x0 = w * t / total; val x1 = w * (t + seg) / total
            if (i % 2 == 1) {                          // odd entries vibrate
                var x = x0
                while (x <= x1) {
                    val env = sin(((x - x0) / (x1 - x0).coerceAtLeast(1f)) * Math.PI).toFloat()
                    path.lineTo(x, h / 2 + sin(x / context.dp(2.2f) + phase) * h * 0.42f * env); x += 1.5f
                }
            } else path.lineTo(x1, h / 2)
            t += seg
        }
        p.strokeWidth = context.dp(1.6f); p.color = color
        c.drawPath(path, p)
        if (live) postInvalidateOnAnimation()
    }
}

/** rings that ripple out in step with the real vibration: a new ring each time the motor starts */
class Ripples(ctx: Context, private val pattern: LongArray) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val t0 = SystemClock.uptimeMillis()
    private val starts: List<Long>
    private val cycle = pattern.drop(1).sum()           // first entry is the start delay; the rest repeats
    init {
        var t = 0L; val s = ArrayList<Long>()
        for ((i, seg) in pattern.withIndex().drop(1)) { if (i % 2 == 1) s += t; t += seg }
        starts = s
    }
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val cx = w / 2; val cy = h / 2
        val now = (SystemClock.uptimeMillis() - t0) % cycle
        val life = 2200f; val maxR = w * 0.62f
        for (k in -1..1) for (s in starts) {
            val age = now - s - k * cycle
            if (age < 0 || age > life) continue
            val f = age / life
            p.strokeWidth = context.dp(1.5f + 2f * (1 - f)); p.color = alpha(Pal.accent, 0.55f * (1 - f))
            c.drawCircle(cx, cy, context.dp(40f) + f * maxR, p)
        }
        postInvalidateOnAnimation()
    }
}

/** soft toggle */
class SoftSwitch(ctx: Context) : View(ctx) {
    var on = false
        private set
    private var pos = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()
    fun set(v: Boolean, animate: Boolean) {
        on = v
        if (!animate) { pos = if (v) 1f else 0f; invalidate(); return }
        ValueAnimator.ofFloat(pos, if (v) 1f else 0f).apply {
            duration = 220; interpolator = DecelerateInterpolator()
            addUpdateListener { pos = it.animatedValue as Float; invalidate() }; start()
        }
    }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(context.dpi(50), context.dpi(30))
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        r.set(0f, 0f, w, h)
        p.color = if (pos > 0.5f) alpha(Pal.accent, 0.35f + 0.65f * pos) else alpha(Pal.muted, 0.25f)
        c.drawRoundRect(r, h / 2, h / 2, p)
        p.color = if (pos > 0.5f) Pal.onAccent else Pal.card
        c.drawCircle(h / 2 + (w - h) * pos, h / 2, h / 2 - context.dp(3.5f), p)
    }
}

@Suppress("DEPRECATION")
fun Activity.whisperWindow() {
    window.statusBarColor = Color.TRANSPARENT
    window.navigationBarColor = Pal.bg
    window.setBackgroundDrawable(ColorDrawable(Pal.bg))
    var f = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
    if (!Pal.dark) f = f or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    window.decorView.systemUiVisibility = f
}

/** soft moon glow at the top of the page */
class GlowBg(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        c.drawColor(Pal.bg)
        val w = width.toFloat()
        p.shader = RadialGradient(w * 0.85f, 0f, w * 0.9f, intArrayOf(alpha(Pal.accent, if (Pal.dark) 0.16f else 0.14f), alpha(Pal.accent, 0f)),
            null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, height.toFloat(), p)
    }
}

fun Context.scrim() = View(this).apply {
    background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Pal.bg, alpha(Pal.bg, 0.92f), alpha(Pal.bg, 0f)))
}

fun Activity.openSheet(): Pair<Dialog, LinearLayout> {
    val dlg = Dialog(this)
    val r = dp(30f)
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dpi(22), dpi(10), dpi(22), dpi(26))
        background = GradientDrawable().apply { setColor(Pal.card); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) }
    }
    box.addView(View(this).apply { background = shape(Pal.line, dp(2f)) }, lin(dpi(38), dpi(4)).apply { bottomMargin = dpi(18) })
    dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dlg.setContentView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(box) })
    dlg.window!!.apply {
        setBackgroundDrawable(ColorDrawable(0)); setLayout(MATCH, WRAP); setGravity(Gravity.BOTTOM)
        if (android.os.Build.VERSION.SDK_INT >= 35) { val t0 = box; val pb0 = t0.paddingBottom   // Android 15+ (edge to edge): keep the sheet clear of the nav bar and keyboard
            decorView.setOnApplyWindowInsetsListener { v, ins -> t0.setPadding(t0.paddingLeft, t0.paddingTop, t0.paddingRight, pb0 + ins.getInsets(android.view.WindowInsets.Type.navigationBars() or android.view.WindowInsets.Type.ime()).bottom); v.onApplyWindowInsets(ins) } }
        setWindowAnimations(android.R.style.Animation_InputMethod); setDimAmount(0.5f)
        setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }
    return dlg to box
}

fun Activity.ask(title: String, msg: String, yes: String, no: String, onYes: () -> Unit) {
    val (dlg, box) = openSheet()
    box.addView(label(title, 26f, Pal.ink, Fonts.light).apply { gravity = Gravity.CENTER })
    box.addView(label(msg, 15f, Pal.muted).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.25f) },
        lin(MATCH, WRAP).apply { topMargin = dpi(8) })
    box.addView(pill(yes, true) { dlg.dismiss(); onYes() }, lin(MATCH, WRAP).apply { topMargin = dpi(22) })
    box.addView(pill(no, false) { dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(10) })
    dlg.show()
}

fun Activity.aboutSheet(name: String, tagline: String, blurb: String, rows: List<Pair<String, String>>, repo: String,
                        onUpdate: (() -> Unit)? = null, onSupport: (() -> Unit)? = null, love: Boolean = false,
                        onTour: (() -> Unit)? = null, onBackup: (() -> Unit)? = null) {
    val (dlg, box) = openSheet()
    val stops = ArrayList<Stop>(); val details = ArrayList<View>()      // the About tour, built alongside the sheet
    box.addView(ImageView(this).apply { setImageResource(applicationInfo.icon) }, lin(dpi(68), dpi(68)))
    box.addView(label(name, 30f, Pal.ink, Fonts.light), lin(WRAP, WRAP).apply { topMargin = dpi(8) })
    val ver = packageManager.getPackageInfo(packageName, 0).versionName
    box.addView(caps("Version $ver", Pal.accent).apply { gravity = Gravity.CENTER }, lin(MATCH, WRAP))
    box.addView(label(tagline, 16f, Pal.muted, Fonts.light), lin(WRAP, WRAP).apply { topMargin = dpi(6) })
    box.addView(label(blurb, 14.5f, alpha(Pal.ink, 0.8f)).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.25f) },
        lin(MATCH, WRAP).apply { topMargin = dpi(12) })
    // love tracker card is TIK-only now; Love.kt still sends the anonymous stats for OWO STATS
    box.addView(View(this), lin(1, dpi(14)))
    val all = listOf("PART OF" to "The OWO apps") + rows +
        listOf("FONT" to "Outfit (SIL Open Font Licence)")   // SOURCE row removed: Play builds (STAR, 2026-12-23)
    for ((k, v) in all) {
        box.addView(View(this).apply { setBackgroundColor(Pal.line) }, lin(MATCH, dpi(1)))
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dpi(11), 0, dpi(11)) }
        r.addView(caps(k), lin(dpi(92), WRAP))
        r.addView(label(v, 14f, if (k == "SOURCE") Pal.accent else Pal.ink), lin(0, WRAP, 1f))
        if (k == "SOURCE") r.setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$repo"))) }
        box.addView(r, lin(MATCH, WRAP)); details += r
    }
    stops += Stop("the details", "What this app is part of, its fonts, and its source code: tap SOURCE to see every line on GitHub.", { details })
    // About's buttons are a size smaller than the main screen's
    fun small(t: String, filled: Boolean, click: () -> Unit) = pill(t, filled, click).apply {
        textSize = 14.5f; setPadding(dpi(18), dpi(11), dpi(18), dpi(11)) }
    onSupport?.let { f -> (small("Support & feedback ♥", true) { dlg.dismiss(); f() }).let { b -> box.addView(b, lin(MATCH, WRAP).apply { topMargin = dpi(16) })
        stops += Stop("support & feedback", "Tell OWO what you think (an idea, a bug, a kind word), straight to the person who makes it. And if OWO helps you, a small tip is welcome. Totally optional.", { listOf(b) }) } }
    box.addView(Love.shareRow(this, { t, s, c -> label(t, s, c) }, Pal.ink, Pal.muted, Pal.accent, Pal.line, ask = { off -> countsOffSheet(off) }))
    // the little tools: one row of drawn tiles instead of a stack of buttons (room for more later, same height)
    val tools = LinearLayout(this)
    val doodles = mutableListOf<Doodle>()
    fun tile(word: String, d: Doodle, go: () -> Unit) {
        val t = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(0, dpi(12), 0, dpi(10)); background = shape(Pal.card, dp(22f), dpi(1), Pal.line)
            contentDescription = word; isClickable = true
            setOnClickListener { d.sketch(0, 300); performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY); postDelayed({ dlg.dismiss(); go() }, 330) }
        }
        t.addView(d, lin(dpi(40), dpi(40)))
        t.addView(TextView(this).apply { text = word; textSize = 12.5f; setTextColor(Pal.muted); typeface = Fonts.light; gravity = Gravity.CENTER },
            lin(MATCH, WRAP).apply { topMargin = dpi(6) })
        tools.addView(t, lin(0, WRAP, 1f).apply { if (tools.childCount > 0) leftMargin = dpi(8) })
        doodles += d
    }
    onUpdate?.let { f -> tile("Updates", Doodle(this, "M58,14 C32,18 22,52 40,72 C54,88 78,84 88,70 C64,76 44,58 48,36 C50,26 54,18 58,14 Z", accent = "M76,20 L76,36 M68,28 L84,28", inkC = Pal.ink, accentC = Pal.accent, stroke = 1.4f), f) }
    onBackup?.let { f -> tile("Back up", Doodle(this, "M14,36 C14,24 30,28 50,28 C70,28 86,24 86,36 L86,64 C86,76 70,72 50,72 C30,72 14,76 14,64 Z", accent = "M50,62 C40,54 37,48 41,43 C45,39 50,42 50,46 C50,42 55,39 59,43 C63,48 60,54 50,62 Z", inkC = Pal.ink, accentC = Pal.accent, stroke = 1.4f), f) }
    onTour?.let { f -> tile("Tour", Doodle(this, "M42,12 L58,12 M50,12 L50,20 M36,20 L64,20 C72,36 72,54 64,64 L36,64 C28,54 28,36 36,20 Z M43,64 L57,64 L55,70 L45,70 Z", accent = "M14,90 C34,80 66,80 86,90", mark = "M50,50 C43,44 47,36 50,32 C53,36 57,44 50,50 Z", inkC = Pal.ink, accentC = Pal.accent, dashed = true, stroke = 1.4f), f) }
    if (tools.childCount > 0) {
        box.addView(tools, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
        stops += Stop("the little tools", "Updates checks for a new version right now. Back up saves your alarms to a file. Tour replays the walk-through.", { listOf(tools) })
    }
    dlg.setOnShowListener { doodles.forEachIndexed { n, d -> d.sketch(250L + n * 110L) } }
    var touring = false
    dlg.setOnDismissListener { if (touring) Tour.back() }      // closing the sheet mid-About-tour ends that tour (only that one)
    dlg.show()
    if (Tour.aboutNext) { Tour.aboutNext = false
        box.postDelayed({ touring = true
            Tour.run(this, box.parent as ScrollView, stops, onEnd = { touring = false }, root = dlg.findViewById(android.R.id.content)) }, 450) }
}

/** the tiny "why" before counts go off, in this app's own sheet style */
fun Activity.countsOffSheet(off: () -> Unit) {
    val (dlg, box) = openSheet()
    box.addView(caps("Before you switch off…", Pal.accent))
    box.addView(label(Love.WHY, 15f, Pal.ink, Fonts.regular).apply { setLineSpacing(0f, 1.3f) }, lin(MATCH, WRAP).apply { topMargin = dpi(12) })
    box.addView(pill("Keep sharing ♥", true) { dlg.dismiss() }, lin(MATCH, WRAP).apply { topMargin = dpi(18) })
    box.addView(label("Switch off", 15f, Pal.muted, Fonts.regular).apply { gravity = Gravity.CENTER; setPadding(0, dpi(14), 0, dpi(6)); setOnClickListener { dlg.dismiss(); off() } }, lin(MATCH, WRAP))
    dlg.show()
}

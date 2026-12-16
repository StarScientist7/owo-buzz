package com.owo.buzz

// OWO, the night-shift edition: Buzz's little mascot. Same OWO as in TIK (two round "O" eyes, a "w" mouth),
// but he wears a lavender sleep mask pushed up on his forehead and his acts are quiet, sleepy ones.
// Drawn in code, no images, never makes a sound or vibrates. Two ways to use him:
//   • stage: a see-through layer over the header. scene() tells him where the floors are (the gap after
//     "OWO Buzz" and beside the tagline) and where the (i) is: he hops down from behind it.
//   • portrait = true: a still OWO inside a card (welcome, tour, tips) who waves hello.
// Acts every 8-15 s: doze (mask slides down), buzz practice (his pocket watch buzzes in Buzz's real
// pattern), counting sheep, stargazing (evening/night), morning stretch with tea (morning).
// Animates only while visible; still and smiling when "Remove animations" is on. Never on the ring screen.

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class Owo(c: Context, private val portrait: Boolean = false) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rr = RectF()
    private val moving = ValueAnimator.areAnimatorsEnabled()

    // his own little palette, tuned to Buzz's Whisper look
    private val lav get() = Pal.accent
    private val pink = 0xFFFF9EBB.toInt()
    private val gold = 0xFFFFD98A.toInt()
    private val star = 0xFFDCD6FF.toInt()

    // ---- the scene (stage mode) ----
    private var floorsOf: (() -> List<RectF>)? = null
    private var hideOf: (() -> RectF?)? = null
    private var avoidOf: (() -> List<RectF>)? = null
    fun scene(floors: () -> List<RectF>, hide: () -> RectF?, avoid: () -> List<RectF> = { emptyList() }) {
        floorsOf = floors; hideOf = hide; avoidOf = avoid
    }

    // ---- speech ----
    private var speech = ""; private var speechT = -1f; private var speechDur = 0f
    private var speechLayout: android.text.StaticLayout? = null
    private val tp = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG)
    private var held = ""
    private fun sayHeld() { if (held.isNotEmpty()) { val h = held; held = ""; postDelayed({ say(h) }, 900) } }
    fun say(text: String) {
        if (!portrait && !onStage && text.isNotBlank()) { held = text; return }   // not out yet: say it when he walks on
        if (portrait || !onStage || text.isBlank()) return
        speech = text; speechT = 0f; speechLayout = null
        speechDur = (2.4f + text.length * 0.055f).coerceIn(2.8f, 6.5f)
        if (!moving) postDelayed({ speech = ""; speechT = -1f; invalidate() }, (speechDur * 1000).toLong())
        kick(); invalidate()
    }
    var talk: ((String) -> Unit)? = null
    private fun floors() = floorsOf?.invoke()?.filter { it.width() >= body * 3.2f }.orEmpty()

    // ---- where he is ----
    private var x = -1f; private var gy = -1f
    private var target = -1f
    private var floor = 0
    private var face = -1f
    private var onStage = !moving || portrait
    private var last = 0L
    private var clock = 0f
    private var hopT = -1f; private var hx0 = 0f; private var hy0 = 0f; private var hx1 = 0f; private var hy1 = 0f; private var hopTo = 0
    private var hopDur = 0.6f

    private var nextBlink = 2f; private var blinkT = -1f
    private var nextGlance = 3f; private var look = 0f; private var lookTo = 0f; private var lookDown = 0f
    private var nextStroll = 6f
    private var jumpT = -1f; private var waveT = -1f
    private var mask = 0f                                   // 0 = up on his forehead, 1 = over his eyes
    // ---- picked up by a finger ----
    private var pressed = false; private var dragging = false
    private var downX = 0f; private var downY = 0f
    private var dragX = 0f; private var dragG = 0f; private var swing = 0f; private var lastDragX = 0f
    private var fallT = -1f; private var fx0 = 0f; private var fg0 = 0f; private var fx1 = 0f; private var fg1 = 0f
    private var fallFloor = 0; private var fallDur = 0.4f; private var landT = -1f
    private val slop = android.view.ViewConfiguration.get(c).scaledTouchSlop

    // ---- acts ----
    private var act = ""; private var actT = 0f; private var actReady = false; private var nextAct = 9f
    private class Bit(val x: Float, val glyph: String, val color: Int, val life: Float, val rise: Float, var t: Float = 0f, val dy: Float = 0f)
    private val bits = ArrayList<Bit>(); private var bitEvery = 0f
    private var counted = 0

    private fun d(v: Float) = context.dp(v)
    private val body get() = d(13f)
    private val k get() = if (portrait) height / context.dp(56f) else 1f
    private val wide get() = width / k
    private fun cur() = floors().getOrNull(floor) ?: floors().firstOrNull()
    private fun lo() = (cur()?.left ?: 0f) + body * 1.5f
    private fun hi() = (cur()?.right ?: wide) - body * 1.5f

    init {
        contentDescription = "OWO, Buzz's little mascot"
        if (portrait) nextAct = 1e9f
    }

    override fun onMeasure(w: Int, h: Int) =
        if (portrait) setMeasuredDimension(resolveSize(context.dpi(56), w), resolveSize(context.dpi(56), h))
        else setMeasuredDimension(MeasureSpec.getSize(w),
            if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) MeasureSpec.getSize(h) else 0)

    fun wave() { if (moving) { waveT = 0f; kick() } }

    /** on opening: he hops down from behind the (i) onto the gap beside the title */
    fun enter() {
        if (!moving || portrait) { onStage = true; place(); invalidate(); sayHeld(); return }
        if (onStage) return
        val f = floors().firstOrNull() ?: return
        val h = hideOf?.invoke()
        onStage = true; floor = 0; face = -1f; sayHeld()
        if (h == null) { place(); kick(); return }
        x = h.centerX(); gy = h.bottom - d(2f)
        hx0 = x; hy0 = gy; hopTo = 0
        hx1 = (f.left + f.width() * (0.55f + Random.nextFloat() * 0.25f)).coerceIn(f.left + body * 1.5f, f.right - body * 1.5f)
        hy1 = f.bottom; hopDur = 0.75f; hopT = 0f
        kick()
    }
    private fun place() {
        if (portrait) return
        val f = floors().firstOrNull() ?: return
        floor = 0; gy = f.bottom; x = (lo() + hi()) / 2; target = x
    }

    // ---------------------------------------------------------------- reactions (called by Buzz)
    fun react(what: String) {
        if (!onStage || portrait || !moving) return
        when (what) {
            "set" -> { endAct(); jumpT = 0f; startAct("cheer") }
            "removed" -> { endAct(); waveT = 0f }
            "toggle" -> { endAct(); lookTo = -0.6f; lookDown = 1f; nextGlance = 1.2f }
        }
        kick()
    }

    // ---------------------------------------------------------------- touch: only OWO himself is touchable
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (portrait || !onStage || !moving) return false
        val r = body
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val near = hopT < 0 && fallT < 0 && abs(e.x - x) < r * 2.2f && abs(e.y - (gy - r * 1.3f)) < r * 2.2f
                if (!near) return false
                pressed = true; downX = e.x; downY = e.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!pressed) return false
                if (!dragging && kotlin.math.hypot(e.x - downX, e.y - downY) > slop) {
                    dragging = true; parent?.requestDisallowInterceptTouchEvent(true)
                    endAct(); jumpT = -1f; waveT = -1f; mask = 0f
                    lastDragX = x
                }
                if (dragging) { holdAt(e.x, e.y); kick() }
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) drop()
                else if (pressed) {
                    val wasDozing = act == "doze" && mask > 0.5f
                    endAct(); jumpT = 0f; waveT = if (wasDozing) -1f else 0f
                    if (wasDozing) { mask = 0f; bits += Bit(x, "!", pink, 0.9f, d(12f)) }
                    face = if (Random.nextBoolean()) -1f else 1f; kick(); performClick()
                    talk?.invoke(if (wasDozing) OwoLines.wake() else if (Random.nextInt(3) == 0) OwoLines.tap() else "")
                }
                pressed = false
            }
            MotionEvent.ACTION_CANCEL -> { if (dragging) drop(); pressed = false }
        }
        return true
    }

    private fun holdAt(fx: Float, fy: Float) {
        val r = body
        dragX = fx.coerceIn(r * 1.3f, width - r * 1.3f)
        dragG = (fy + r * 2.2f).coerceIn(r * 2.4f, height.toFloat() + r * 0.5f)
    }

    private fun drop() {
        dragging = false; pressed = false
        val fl = floors()
        if (fl.isEmpty()) { x = dragX; gy = dragG; target = x; return }
        val r = body
        fun cost(f: RectF): Float {
            val out = when { dragX < f.left -> f.left - dragX; dragX > f.right -> dragX - f.right; else -> 0f }
            val below = f.bottom - dragG
            return out + (if (below >= -r) below * 0.6f else -below * 2f)
        }
        val i = fl.indices.minBy { cost(fl[it]) }
        val f = fl[i]
        fx0 = dragX; fg0 = dragG
        fx1 = dragX.coerceIn(f.left + r * 1.5f, f.right - r * 1.5f); fg1 = f.bottom
        fallFloor = i
        fallDur = (0.18f + kotlin.math.sqrt(abs(fg1 - fg0) / d(300f))).coerceIn(0.18f, 0.6f)
        fallT = 0f; kick()
        if (Random.nextInt(3) == 0) talk?.invoke(OwoLines.drop())
    }
    override fun performClick(): Boolean { super.performClick(); return true }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        if (portrait) { x = wide / 2; target = x; return }
        if (onStage && gy < 0) post { place(); invalidate() }
    }

    // ---- runs only while visible ----
    private val seen = Rect()
    private fun visible() = isAttachedToWindow && windowVisibility == VISIBLE && isShown && getGlobalVisibleRect(seen)
    private var ticking = false
    private fun kick() { if (moving && !ticking) { ticking = true; last = 0L; postInvalidateOnAnimation() } }
    private val retry = Runnable { if (visible()) kick() else recheck() }
    private fun recheck() { removeCallbacks(retry); postDelayed(retry, 600) }
    override fun onWindowVisibilityChanged(v: Int) { super.onWindowVisibilityChanged(v); if (v == VISIBLE) kick() }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        kick(); if (portrait) postDelayed({ wave() }, 250)
    }
    override fun onDetachedFromWindow() { removeCallbacks(retry); ticking = false; super.onDetachedFromWindow() }

    // ---------------------------------------------------------------- life
    private fun hour() = java.time.LocalTime.now().hour

    private fun step(dt: Float) {
        clock += dt
        val dozing = act == "doze" && mask > 0.5f
        nextBlink -= dt
        if (nextBlink <= 0 && !dozing) { blinkT = 0f; nextBlink = 2.5f + Random.nextFloat() * 2.5f; if (Random.nextInt(5) == 0) nextBlink = 0.35f }
        if (blinkT >= 0) { blinkT += dt; if (blinkT > 0.16f) blinkT = -1f }
        nextGlance -= dt
        if (nextGlance <= 0 && act.isEmpty()) {
            lookTo = listOf(-1f, -0.5f, 0f, 0f, 0.5f, 1f).random(); lookDown = 0f
            nextGlance = 1.5f + Random.nextFloat() * 3f
        }
        look += (lookTo - look) * (dt * 6f).coerceAtMost(1f)
        bits.forEach { it.t += dt }; bits.removeAll { it.t > it.life }
        if (jumpT >= 0) { jumpT += dt; if (jumpT > 0.45f) jumpT = -1f }
        if (waveT >= 0) { waveT += dt; if (waveT > 1.1f) waveT = -1f }
        if (speechT >= 0) { speechT += dt; if (speechT > speechDur) { speechT = -1f; speech = "" } }
        // the mask follows the doze: slides down at the start, back up at the end
        val maskTo = if (act == "doze" && actReady && actT in 0.3f..(dozeLen - 0.5f)) 1f else 0f
        mask += (maskTo - mask) * (dt * 5f).coerceAtMost(1f)
        if (portrait || !onStage) return

        if (landT >= 0) { landT += dt; if (landT > 0.3f) landT = -1f }
        if (dragging) {
            swing += ((lastDragX - dragX) * 0.9f - swing) * (dt * 8f).coerceAtMost(1f)
            lastDragX = dragX; lookTo = 0f
            return
        }
        if (fallT >= 0) {
            fallT += dt / fallDur
            if (fallT >= 1f) { fallT = -1f; x = fx1; gy = fg1; floor = fallFloor; target = x; landT = 0f; swing = 0f; nextStroll = 3f }
            return
        }
        if (hopT >= 0) {
            hopT += dt / hopDur
            if (hopT >= 1f) { hopT = -1f; x = hx1; gy = hy1; floor = hopTo; target = x; hopDur = 0.6f; landT = 0f }
            return
        }
        val fl = floors()
        if (fl.isEmpty()) return
        if (floor >= fl.size) { hopTo(0); return }
        gy = fl[floor].bottom
        if (target > hi() + 1 && x <= hi() + 1) target = hi()
        if (target < lo() - 1 && x >= lo() - 1) target = lo()

        if (act.isEmpty() && abs(target - x) < 1f && jumpT < 0) {
            nextAct -= dt
            if (nextAct <= 0) {
                val h = hour()
                val pool = mutableListOf("practice", "sheep", "doze")
                if (h >= 22 || h < 5) { pool += "doze"; pool += "doze"; pool += "stars" }
                if (h >= 18 || h < 6) pool += "stars"
                if (h in 5..10) { pool += "stretch"; pool += "stretch" }
                startAct(pool.random())
            }
        }
        if (act.isNotEmpty()) runAct(dt)

        if (act.isEmpty() && abs(target - x) < 1f) {
            nextStroll -= dt
            if (nextStroll <= 0) {
                nextStroll = 6f + Random.nextFloat() * 8f
                if (fl.size > 1 && Random.nextFloat() < 0.4f) hopTo((floor + 1) % fl.size)
                else target = lo() + Random.nextFloat() * (hi() - lo()).coerceAtLeast(0f)
            }
        }
        val dx = target - x
        if (abs(dx) >= 1f) {
            face = if (dx < 0) -1f else 1f; if (act.isEmpty()) lookTo = face
            x += dx.coerceIn(-d(30f) * dt, d(30f) * dt)
        }
    }

    private fun hopTo(n: Int) {
        val f = floors().getOrNull(n) ?: return
        hx0 = x; hy0 = gy; hopTo = n
        hx1 = (f.left + body * 1.5f + Random.nextFloat() * (f.width() - body * 3f).coerceAtLeast(0f))
        hy1 = f.bottom; hopT = 0f
        face = if (hx1 < x) -1f else 1f; lookTo = face
    }

    // ---------------------------------------------------------------- acts
    fun doAct(a: String) {
        if (!onStage || portrait || !moving) return
        endAct(); if (a == "hop") { if (hopT < 0) hopTo((floor + 1) % floors().size.coerceAtLeast(1)) } else startAct(a); kick()
    }

    private val dozeLen get() = if (hour().let { it >= 22 || it < 5 }) 10f else 7f
    // Buzz's real pattern (BuzzService.PATTERN): 0.6 s buzz, 0.25 s rest, 0.6 s buzz, then a pause
    private fun buzzing(t: Float): Boolean { val m = t % 2.65f; return m < 0.6f || (m in 0.85f..1.45f) }

    private fun startAct(a: String) {
        act = a; actT = 0f; bitEvery = 0.2f; actReady = true; counted = 0
        if (a == "sheep") {                                  // step aside so the sheep have room on his left
            val room = d(64f)
            target = if (x - lo() >= room) x else (lo() + room).coerceAtMost(hi())
            actReady = false
        }
    }
    private fun endAct() { act = ""; actReady = false; nextAct = 8f + Random.nextFloat() * 7f; lookDown = 0f }
    private fun runAct(dt: Float) {
        if (!actReady) {
            if (abs(target - x) < 1f) { actReady = true; face = -1f } else return
        }
        actT += dt
        bitEvery -= dt
        when (act) {
            "doze" -> {
                if (mask > 0.6f && bitEvery <= 0) { bitEvery = 0.9f; bits += Bit(x + body * 0.7f, listOf("z", "Z", "z").random(), Pal.muted, 2.2f, d(30f)) }
                if (actT > dozeLen) endAct()
            }
            "practice" -> {                                  // two rounds of the real Buzz pattern, then "!"
                lookTo = 0f; lookDown = 1f
                if (actT > 0.4f && actT < 5.7f && buzzing(actT - 0.4f) && bitEvery <= 0) {
                    bitEvery = 0.3f
                    bits += Bit(x + (if (Random.nextBoolean()) -1 else 1) * body * 1.3f, listOf("(", ")").random(), lav, 0.5f, d(4f), dy = body * 0.6f)
                }
                if (actT > 5.7f && counted == 0) { counted = 1; lookDown = 0f; jumpT = 0f; bits += Bit(x, "!", pink, 0.9f, d(12f)) }
                if (actT > 6.6f) endAct()
            }
            "sheep" -> {
                lookTo = -1f
                val n = ((actT - 0.3f) / 1.1f).toInt()          // a sheep clears the fence every 1.1 s
                if (actT > 0.85f && n >= counted && counted < 3) {
                    counted++
                    bits += Bit(x - body * 2.9f, "$counted", lav, 1.2f, d(16f), dy = -body * 1.4f)
                }
                if (actT > 4.4f) endAct()
            }
            "stars" -> {
                lookTo = 0.2f; lookDown = -1f
                if (bitEvery <= 0 && actT < 4.5f) {
                    bitEvery = 0.35f
                    bits += Bit(x + (Random.nextFloat() - 0.5f) * body * 5f, listOf("✦", "·", "✧", "·").random(),
                        if (Random.nextInt(4) == 0) gold else star, 1.3f, d(6f), dy = -body * (1.6f + Random.nextFloat() * 1.4f))
                }
                if (actT > 5.2f) endAct()
            }
            "stretch" -> {
                if (actT in 2.4f..4.6f && bitEvery <= 0) { bitEvery = 0.5f; bits += Bit(x + face * body * 1.15f, "~", Pal.muted, 1.2f, d(14f), dy = body * 0.1f) }
                if (actT > 5f) endAct()
            }
            "cheer" -> {
                if (bitEvery <= 0 && actT < 0.8f) {
                    bitEvery = 0.12f
                    bits += Bit(x + (Random.nextFloat() - 0.5f) * body * 3f, "✦", listOf(gold, lav, pink).random(), 0.9f, d(22f))
                }
                if (actT > 1.4f) endAct()
            }
        }
    }

    // ---------------------------------------------------------------- drawing
    override fun onDraw(c: Canvas) {
        if (moving && ticking) {
            if (!visible()) { ticking = false; recheck(); return }
            val now = SystemClock.uptimeMillis()
            val dt = if (last == 0L) 0f else ((now - last) / 1000f).coerceAtMost(0.05f)
            last = now; step(dt)
            postInvalidateOnAnimation()
        }
        if (!onStage) return
        if (!portrait && gy < 0) return
        c.save(); c.scale(k, k)
        if (!dragging && fallT < 0) hideOf?.invoke()?.let { h ->   // invisible inside the (i): he's behind it
            path.reset(); path.addCircle(h.centerX(), h.centerY(), h.width() / 2 + d(1.5f), Path.Direction.CW)
            c.clipOutPath(path)
        }
        val r = body
        val hopping = hopT >= 0
        val walking = !hopping && abs(target - x) >= 1f
        var cxBase = x; var ground = if (portrait) height / k - d(5f) else gy
        var lift = 0f
        val held = dragging
        if (held) { cxBase = dragX; ground = dragG }
        if (fallT >= 0) { val t = fallT * fallT; cxBase = fx0 + (fx1 - fx0) * fallT; ground = fg0 + (fg1 - fg0) * t }
        if (hopping) {
            val t = hopT
            cxBase = hx0 + (hx1 - hx0) * t
            ground = hy0 + (hy1 - hy0) * t
            lift = sin(PI * t).toFloat() * d(16f)
        }
        val hop = if (jumpT >= 0) sin(PI * jumpT / 0.45f).toFloat() * d(12f) else 0f
        val bob = if (walking) abs(sin(clock * 9f)) * d(1.8f) else 0f
        val dozing = act == "doze" && mask > 0.5f
        val breathe = when { !moving || walking -> 0f; dozing -> sin(clock * 1.3f) * 0.06f; else -> sin(clock * 2.4f) * 0.035f }
        val buzz = act == "practice" && actReady && actT in 0.4f..5.7f && buzzing(actT - 0.4f)
        val shake = if (buzz) sin(clock * 90f) * d(1.1f) else 0f
        val cx = cxBase + shake
        val cy = ground - d(4f) - r - hop - bob - lift
        val airborne = held || fallT >= 0

        // floating bits (z's, stars, sparkles, sheep numbers, steam) behind him
        if (bits.isNotEmpty()) {
            p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.typeface = Fonts.medium
            for (b in bits) {
                val f = b.t / b.life
                val zz = b.glyph == "z" || b.glyph == "Z"
                val twinkle = b.glyph == "✦" || b.glyph == "✧" || b.glyph == "·"
                p.textSize = d(when { zz -> 11f + 5f * f; b.glyph == "·" -> 16f; twinkle && act == "stars" -> 9f + 3f * sin(PI.toFloat() * f); else -> 12f + 4f * f })
                val fade = if (twinkle && act == "stars") sin(PI.toFloat() * f) else (if (f < 0.15f) f / 0.15f else 1f - (f - 0.15f) / 0.85f)
                p.color = alpha(b.color, fade.coerceIn(0f, 1f))
                val drift = if (zz) f * d(14f) else if (b.glyph == "~") sin(b.t * 6f) * d(2f) else sin(b.t * 5f) * d(4f) * (if (twinkle && act == "stars") 0f else 1f)
                c.drawText(b.glyph, b.x + drift, cy - r * 0.7f - f * b.rise + b.dy, p)
            }
        }
        if (act == "sheep" && actReady) drawSheep(c, cx, ground, r)
        if (act == "stars" && actReady) drawMoon(c, cx, cy, r)

        if (!airborne) {
            p.style = Paint.Style.FILL; p.color = alpha(0xFF000000.toInt(), if (Pal.dark) 0.45f else 0.12f)
            val sw = r * (0.95f - (hop + lift) / d(40f)).coerceAtLeast(0.4f)
            rr.set(cx - sw, ground - d(2.2f), cx + sw, ground + d(1.8f)); c.drawOval(rr, p)
        }

        // feet
        val step = if (walking) sin(clock * 9f) * d(2.5f) else 0f
        p.color = if (Pal.dark) 0xFF4E4A66.toInt() else 0xFF3A3550.toInt()
        for ((i, side) in listOf(-1f, 1f).withIndex()) {
            val fx = cx + side * r * 0.45f + (if (i == 0) step else -step)
            val up = when {
                airborne -> -d(1.5f) + (if (held) sin(clock * 8f + i * 2f) * d(1.6f) else 0f)
                hop > 0 || lift > 0 -> (hop + lift) * 0.7f
                walking && (i == 0) == (step > 0) -> abs(step) * 0.6f
                else -> 0f
            }
            val fy = ground - d(3.2f) - up
            rr.set(fx - d(4f), fy - d(2.6f), fx + d(4f), fy + d(2.6f)); c.drawOval(rr, p)
        }

        c.save()
        val stretching = act == "stretch" && actReady && actT < 2.2f
        val stretchK = if (stretching) sin(PI.toFloat() * (actT / 2.2f)) else 0f
        if (act == "stars" && actReady) c.rotate(-7f * sin(PI.toFloat() * (actT / 5.2f).coerceIn(0f, 1f)), cx, ground)   // leans back
        if (held) c.rotate((swing * 0.6f).coerceIn(-28f, 28f) + sin(clock * 5f) * 3f, cx, cy - r)
        if (landT >= 0) { val q = sin(PI * landT / 0.3f).toFloat() * 0.16f; c.scale(1f + q, 1f - q, cx, ground) }
        c.scale(1f - breathe * 0.6f - stretchK * 0.06f, 1f + breathe + stretchK * 0.12f, cx, cy + r)

        // body: a soft, faintly lavender cream
        p.style = Paint.Style.FILL; p.color = cream()
        rr.set(cx - r * 1.08f, cy - r, cx + r * 1.08f, cy + r); c.drawOval(rr, p)
        if (!Pal.dark) { p.style = Paint.Style.STROKE; p.strokeWidth = d(1.2f); p.color = alpha(0xFF000000.toInt(), 0.2f); c.drawOval(rr, p) }

        // face
        val fx = cx + look * r * 0.22f + face * r * 0.06f
        val ey = cy - r * 0.08f + lookDown * r * 0.08f
        val eo = r * 0.36f; val er = r * 0.24f
        val ink = 0xFF1C1A2B.toInt()
        val happy = act == "cheer" || (act == "stars" && actReady && actT > 0.6f) || (act == "stretch" && actT > 2.4f) || (act == "practice" && counted == 1)
        p.strokeCap = Paint.Cap.ROUND
        for (side in listOf(-1f, 1f)) {
            val ex = fx + side * eo
            p.style = Paint.Style.STROKE; p.strokeWidth = d(1.8f); p.color = ink
            when {
                airborne -> { c.drawCircle(ex, ey, er * 1.15f, p); p.style = Paint.Style.FILL; c.drawCircle(ex, ey, er * 0.3f, p) }
                stretching -> c.drawLine(ex - er, ey, ex + er, ey, p)
                happy -> { rr.set(ex - er, ey - er * 0.6f, ex + er, ey + er * 1.2f); c.drawArc(rr, 200f, 140f, false, p) }
                act == "sheep" && actT > 3.4f -> c.drawLine(ex - er, ey + er * 0.25f, ex + er, ey + er * 0.25f, p)   // sleepy after 3 sheep
                blinkT >= 0 -> c.drawLine(ex - er, ey, ex + er, ey, p)
                else -> {
                    c.drawCircle(ex, ey, er, p)
                    p.style = Paint.Style.FILL
                    c.drawCircle(ex + look * er * 0.35f, ey + er * (0.1f + 0.3f * lookDown), er * 0.42f, p)
                }
            }
        }
        p.style = Paint.Style.FILL; p.color = alpha(pink, if (happy) 0.6f else 0.38f)
        for (side in listOf(-1f, 1f)) { rr.set(fx + side * r * 0.72f - d(3f), ey + r * 0.22f, fx + side * r * 0.72f + d(3f), ey + r * 0.42f); c.drawOval(rr, p) }
        // mouth
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1.6f); p.strokeJoin = Paint.Join.ROUND; p.color = ink
        val my = cy + r * 0.36f
        val talking = speechT in 0f..(0.35f + speech.length * 0.045f).coerceAtMost(3f) && ((speechT * 8f).toInt() % 2 == 0)
        when {
            airborne -> c.drawCircle(fx, my + r * 0.1f, r * 0.13f, p)
            stretching -> { p.style = Paint.Style.FILL; rr.set(fx - r * 0.15f, my - r * 0.06f, fx + r * 0.15f, my + r * 0.06f + r * 0.3f * stretchK); c.drawOval(rr, p) }  // yawn
            talking && !dozing -> { p.style = Paint.Style.FILL; rr.set(fx - r * 0.16f, my - r * 0.02f, fx + r * 0.16f, my + r * 0.26f); c.drawOval(rr, p) }
            dozing -> c.drawCircle(fx, my + r * 0.08f, r * 0.08f, p)
            else -> {
                val mw = r * 0.26f; val mh = r * (if (hop > d(4f) || act == "cheer") 0.26f else 0.16f)
                path.reset()
                path.moveTo(fx - mw, my); path.lineTo(fx - mw / 2, my + mh); path.lineTo(fx, my)
                path.lineTo(fx + mw / 2, my + mh); path.lineTo(fx + mw, my)
                c.drawPath(path, p)
            }
        }

        drawMask(c, cx, cy, fx, ey, eo, er, r)

        when {
            airborne -> { arm(c, cx, cy, r, -1f, 0.9f + sin(clock * 9f) * 0.3f); arm(c, cx, cy, r, 1f, 0.9f + sin(clock * 9f + 2f) * 0.3f) }
            waveT >= 0 -> arm(c, cx, cy, r, face, Math.toRadians(45.0 + 28.0 * sin(waveT * 14f)).toFloat())
            act == "cheer" -> { arm(c, cx, cy, r, -1f, 1.2f + 0.2f * sin(actT * 16f)); arm(c, cx, cy, r, 1f, 1.2f + 0.2f * sin(actT * 16f + 1f)) }
            stretching -> { arm(c, cx, cy, r, -1f, 1.15f + 0.35f * stretchK); arm(c, cx, cy, r, 1f, 1.15f + 0.35f * stretchK) }
            act == "practice" && actReady -> drawWatch(c, cx, cy, r, buzz)
            act == "stretch" && actT > 2.2f -> drawTea(c, cx, cy, r)
        }
        c.restore()
        c.restore()
        if (speechT >= 0 && speech.isNotEmpty() && !portrait) drawSpeech(c, cx, cy, r)
    }

    /** the lavender sleep mask: a band round his head, the mask on his forehead; it slides over his eyes to doze */
    private fun drawMask(c: Canvas, cx: Float, cy: Float, fx: Float, ey: Float, eo: Float, er: Float, r: Float) {
        val lav = if (Perk.on) 0xFFE8B84A.toInt() else this.lav     // Gold Crown: a golden sleep mask
        val upY = cy - r * 0.62f
        val my = upY + (ey - upY) * mask
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1.8f); p.strokeCap = Paint.Cap.ROUND; p.color = alpha(lav, 0.85f)
        // the strap, hugging the sides of his head
        c.drawLine(cx - r * 1.02f, my + r * 0.05f, fx - eo - er * 1.1f, my, p)
        c.drawLine(fx + eo + er * 1.1f, my, cx + r * 1.02f, my + r * 0.05f, p)
        // the mask: two soft lobes joined in the middle
        val lw = er * 1.35f; val lh = er * (0.95f + 0.35f * mask)
        p.style = Paint.Style.FILL; p.color = lav
        path.reset()
        path.addOval(fx - eo - lw, my - lh, fx - eo + lw, my + lh, Path.Direction.CW)
        path.addOval(fx + eo - lw, my - lh, fx + eo + lw, my + lh, Path.Direction.CW)
        path.addRect(fx - eo, my - lh * 0.75f, fx + eo, my + lh * 0.45f, Path.Direction.CW)
        c.drawPath(path, p)
        // a tiny stitched crescent moon on the mask
        p.color = alpha(0xFFFFFFFF.toInt(), 0.75f)
        val mx = fx + eo; val mr = er * 0.42f
        c.save(); path.reset(); path.addCircle(mx + mr * 0.45f, my - mr * 0.3f, mr * 0.85f, Path.Direction.CW); c.clipOutPath(path)
        c.drawCircle(mx, my, mr, p); c.restore()
        // closed eyes drawn on the mask once it's down (- -)
        if (mask > 0.8f) {
            p.style = Paint.Style.STROKE; p.strokeWidth = d(1.2f); p.color = alpha(0xFF1C1A2B.toInt(), 0.45f * mask)
            rr.set(fx - eo - er * 0.7f, my - er * 0.5f, fx - eo + er * 0.7f, my + er * 0.4f); c.drawArc(rr, 20f, 140f, false, p)
        }
    }

    /** handwritten-free bubble in Buzz's own type, with a tail pointing at his head; avoids the title and (i) */
    private fun drawSpeech(c: Canvas, cx: Float, cy: Float, r: Float) {
        tp.typeface = Fonts.regular; tp.textSize = d(14.5f); tp.color = Pal.ink
        val maxW = (width * 0.55f).toInt().coerceAtLeast(d(120f).toInt())
        val lay = speechLayout ?: android.text.StaticLayout.Builder.obtain(speech, 0, speech.length, tp, maxW)
            .setLineSpacing(0f, 1.05f).setIncludePad(false).build().also { speechLayout = it }
        var tw = 0f; for (i in 0 until lay.lineCount) tw = maxOf(tw, lay.getLineWidth(i))
        val padX = d(11f); val padY = d(7f); val tail = d(7f)
        val bw = tw + padX * 2; val bh = lay.height + padY * 2
        val headY = cy - r * 0.4f
        val cands = listOf(
            RectF(cx - r * 1.5f - tail - bw, headY - bh / 2, cx - r * 1.5f - tail, headY + bh / 2),
            RectF(cx - bw / 2, cy - r * 1.35f - tail - bh, cx + bw / 2, cy - r * 1.35f - tail),
            RectF(cx + r * 1.5f + tail, headY - bh / 2, cx + r * 1.5f + tail + bw, headY + bh / 2),
            RectF(cx - bw + r, cy + r + tail + d(4f), cx + r, cy + r + tail + d(4f) + bh),
            RectF(cx + r * 0.6f - bw, cy - r * 1.35f - tail - bh, cx + r * 0.6f, cy - r * 1.35f - tail))   // above-left: clear of the (i)
        val avoid = avoidOf?.invoke().orEmpty() + listOfNotNull(hideOf?.invoke())
        fun cost(b: RectF): Float {
            var k = 0f
            if (b.left < 0) k += -b.left * 40; if (b.right > width) k += (b.right - width) * 40
            if (b.top < -d(26f)) k += (-d(26f) - b.top) * 40; if (b.bottom > height + d(4f)) k += (b.bottom - height - d(4f)) * 40
            for (a in avoid) { val o = RectF(); if (o.setIntersect(a, b)) k += o.width() * o.height() / d(1f) }
            return k
        }
        val (bi, best) = cands.withIndex().minBy { cost(it.value) }
        val b = RectF(best); if (b.left < d(2f)) b.offset(d(2f) - b.left, 0f); if (b.right > width - d(2f)) b.offset(width - d(2f) - b.right, 0f)
        val a = (minOf(speechT / 0.18f, (speechDur - speechT) / 0.3f)).coerceIn(0f, 1f)
        val pop = 0.85f + 0.15f * (speechT / 0.18f).coerceAtMost(1f)
        c.save(); c.scale(pop, pop, b.centerX(), b.centerY())
        path.reset()
        val tx: Float; val ty: Float
        when (bi) {
            0 -> { tx = b.right; ty = headY.coerceIn(b.top + d(8f), b.bottom - d(8f)); path.moveTo(tx - d(1f), ty - d(5f)); path.lineTo(tx + tail, ty + d(1f)); path.lineTo(tx - d(1f), ty + d(5f)) }
            1 -> { tx = cx.coerceIn(b.left + d(12f), b.right - d(12f)); ty = b.bottom; path.moveTo(tx - d(5f), ty - d(1f)); path.lineTo(tx, ty + tail); path.lineTo(tx + d(5f), ty - d(1f)) }
            2 -> { tx = b.left; ty = headY.coerceIn(b.top + d(8f), b.bottom - d(8f)); path.moveTo(tx + d(1f), ty - d(5f)); path.lineTo(tx - tail, ty + d(1f)); path.lineTo(tx + d(1f), ty + d(5f)) }
            4 -> { tx = (cx - r * 0.2f).coerceIn(b.left + d(12f), b.right - d(12f)); ty = b.bottom; path.moveTo(tx - d(5f), ty - d(1f)); path.lineTo(tx + d(2f), ty + tail); path.lineTo(tx + d(5f), ty - d(1f)) }
            else -> { tx = (cx - r * 0.3f).coerceIn(b.left + d(12f), b.right - d(12f)); ty = b.top; path.moveTo(tx - d(5f), ty + d(1f)); path.lineTo(tx + d(2f), ty - tail); path.lineTo(tx + d(5f), ty + d(1f)) }
        }
        path.close()
        val bubble = Path().apply { addRoundRect(b, d(14f), d(14f), Path.Direction.CW) }
        bubble.op(path, Path.Op.UNION); path.set(bubble)
        p.style = Paint.Style.FILL; p.color = alpha(Pal.card, a)
        p.setShadowLayer(d(8f), 0f, d(2f), alpha(0xFF000000.toInt(), 0.35f * a)); c.drawPath(path, p); p.clearShadowLayer()
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1.2f); p.color = alpha(lav, 0.6f * a); c.drawPath(path, p)
        tp.alpha = (255 * a).toInt()      // each line by hand: Layout.draw() skips lines that fall outside OWO's own box
        for (i in 0 until lay.lineCount)
            c.drawText(speech, lay.getLineStart(i), lay.getLineEnd(i), b.left + padX + lay.getLineLeft(i), b.top + padY + lay.getLineBaseline(i), tp)
        c.restore()
    }

    private fun arm(c: Canvas, cx: Float, cy: Float, r: Float, side: Float, a: Float) {
        val len = r * 0.85f
        val sx = cx + side * r * 0.92f; val sy = cy + r * 0.38f
        val ex = sx + side * cos(a) * len; val ey = sy - sin(a) * len
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = d(3.4f); p.color = cream()
        c.drawLine(sx, sy, ex, ey, p)
        p.style = Paint.Style.FILL; c.drawCircle(ex, ey, d(2.8f), p)
        if (!Pal.dark) { p.style = Paint.Style.STROKE; p.strokeWidth = d(1f); p.color = alpha(0xFF000000.toInt(), 0.2f); c.drawCircle(ex, ey, d(2.8f), p) }
    }

    /** his pocket watch, held up in front; it shivers in time with Buzz's pattern */
    private fun drawWatch(c: Canvas, cx: Float, cy: Float, r: Float, buzz: Boolean) {
        val up = (actT / 0.35f).coerceAtMost(1f) * (if (actT > 6.2f) (1f - (actT - 6.2f) / 0.3f).coerceAtLeast(0f) else 1f)
        if (up <= 0f) return
        val jit = if (buzz) sin(clock * 120f) * d(1.2f) else 0f
        val wx = cx + face * r * 0.2f + jit; val wy = cy + r * 0.95f - up * r * 0.35f
        val wr = r * 0.48f
        p.style = Paint.Style.FILL; p.color = lav; c.drawCircle(wx, wy - wr - d(1.5f), d(1.8f), p)          // crown
        p.color = 0xFFF7F5FF.toInt(); c.drawCircle(wx, wy, wr, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1.6f); p.color = lav; c.drawCircle(wx, wy, wr, p)
        p.strokeWidth = d(1.1f); p.color = 0xFF1C1A2B.toInt()
        c.drawLine(wx, wy, wx, wy - wr * 0.6f, p); c.drawLine(wx, wy, wx + wr * 0.45f, wy + wr * 0.1f, p)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = d(3.2f); p.color = cream()   // hands
        for (s in listOf(-1f, 1f)) c.drawLine(cx + s * r * 0.85f, cy + r * 0.35f, wx + s * wr * 0.9f, wy + wr * 0.2f, p)
    }

    /** a little mug of tea after the morning stretch */
    private fun drawTea(c: Canvas, cx: Float, cy: Float, r: Float) {
        val mx = cx + face * r * 1.05f; val my = cy + r * 0.45f
        p.style = Paint.Style.FILL; p.color = lav
        rr.set(mx - r * 0.32f, my - r * 0.34f, mx + r * 0.32f, my + r * 0.34f); c.drawRoundRect(rr, d(2f), d(2f), p)
        p.style = Paint.Style.STROKE; p.strokeWidth = d(1.4f)
        rr.set(mx + face * r * 0.22f - r * 0.15f, my - r * 0.18f, mx + face * r * 0.22f + r * 0.15f, my + r * 0.12f)
        c.drawArc(rr, if (face > 0) -90f else 90f, 180f, false, p)
        arm(c, cx, cy, r, face, 0.25f)
    }

    /** three sheep, one after another, hop over a tiny fence on his left */
    private fun drawSheep(c: Canvas, cx: Float, ground: Float, r: Float) {
        val fenceX = cx - r * 2.9f
        val fh = r * 1.0f
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = d(1.4f); p.color = alpha(Pal.muted, 0.9f)
        for (s in listOf(-1f, 1f)) c.drawLine(fenceX + s * r * 0.3f, ground - d(1f), fenceX + s * r * 0.3f, ground - fh, p)
        c.drawLine(fenceX - r * 0.45f, ground - fh * 0.7f, fenceX + r * 0.45f, ground - fh * 0.7f, p)
        for (i in 0 until 3) {
            val t = (actT - 0.3f - i * 1.1f) / 1.1f
            if (t !in 0f..1f) continue
            val sx = fenceX - r * 2.2f + t * r * 3.6f
            val sy = ground - d(3f) - sin(PI.toFloat() * t).coerceAtLeast(0f) * fh * 1.5f
            val a = minOf(t / 0.15f, (1f - t) / 0.15f).coerceIn(0f, 1f)
            val sr = r * 0.52f
            p.style = Paint.Style.FILL; p.color = alpha(0xFFFFFFFF.toInt(), a)                         // fluffy body
            for ((ox, oy) in listOf(-0.5f to 0f, 0f to -0.25f, 0.5f to 0f, 0f to 0.2f)) c.drawCircle(sx + ox * sr, sy - sr + oy * sr, sr * 0.62f, p)
            p.color = alpha(0xFF2B2840.toInt(), a); c.drawCircle(sx + sr * 0.95f, sy - sr * 1.1f, sr * 0.38f, p)  // head
            p.strokeWidth = d(1.2f); p.style = Paint.Style.STROKE
            val legs = if (t in 0.25f..0.75f) 0.2f else 0.45f
            for (lx in listOf(-0.35f, 0.35f)) c.drawLine(sx + lx * sr, sy - sr * 0.4f, sx + lx * sr, sy - sr * 0.4f + sr * legs, p)
        }
    }

    /** a soft crescent moon above him while he stargazes */
    private fun drawMoon(c: Canvas, cx: Float, cy: Float, r: Float) {
        val a = (minOf(actT / 0.6f, (5.2f - actT) / 0.6f)).coerceIn(0f, 1f)
        if (a <= 0f) return
        val mx = cx + r * 1.9f; val my = cy - r * 1.9f; val mr = r * 0.48f
        c.save(); path.reset(); path.addCircle(mx + mr * 0.5f, my - mr * 0.3f, mr * 0.9f, Path.Direction.CW); c.clipOutPath(path)
        p.style = Paint.Style.FILL; p.color = alpha(gold, 0.9f * a); c.drawCircle(mx, my, mr, p); c.restore()
    }

    private fun cream() = if (Pal.dark) 0xFFF1EEFA.toInt() else 0xFFFFFDFF.toInt()
}

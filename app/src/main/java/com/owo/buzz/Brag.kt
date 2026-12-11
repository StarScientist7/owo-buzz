package com.owo.buzz

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File

/**
 * Brag cards: a square picture (1080x1080, survives every Status crop) when a milestone is reached.
 * BUZZ edition: a quiet lavender night, a thin crescent moon, a soft number. Every card carries the download page and this phone's invite code.
 */
object Brag {
    private const val S = 1080
    private val MILESTONES = intArrayOf(7, 30, 100, 365)

    /** the newest milestone reached and not answered yet, or null */
    fun due(c: Context): Int? {
        val n = count(c); val m = MILESTONES.lastOrNull { n >= it } ?: return null
        return m.takeIf { it > c.getSharedPreferences("brag", Context.MODE_PRIVATE).getInt("milestone", 0) }
    }
    /** the person answered (shared, Not now, or back): never offer this one again. A sheet that closed by itself
     *  (first open after an install or update) is offered again next time. */
    fun answered(c: Context, m: Int) { c.getSharedPreferences("brag", Context.MODE_PRIVATE).edit().putInt("milestone", m).apply() }

    private fun text(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, font: android.graphics.Typeface, width: Int,
                     align: Layout.Alignment = Layout.Alignment.ALIGN_CENTER, maxLines: Int = 3, spacing: Float = 1.12f, letter: Float = 0f): Float {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = font; letterSpacing = letter }
        val l = StaticLayout.Builder.obtain(s, 0, s.length, p, width).setAlignment(align).setLineSpacing(0f, spacing)
            .setMaxLines(maxLines).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        c.save(); c.translate(x, y); l.draw(c); c.restore()
        return l.height.toFloat()
    }
    private fun pick(list: List<String>, n: Int) = list[((n % list.size) + list.size) % list.size]
    private fun footer(ctx: Context) = "starscientist7.github.io/owo" + (Love.myCode(ctx)?.let { "  ·  code $it" } ?: "")

    /** a buzz was stopped (someone woke up): counted for the mornings card */
    fun woke(c: Context) { val p = c.getSharedPreferences("brag", Context.MODE_PRIVATE); p.edit().putInt("woke", p.getInt("woke", 0) + 1).apply() }
    fun count(c: Context) = c.getSharedPreferences("brag", Context.MODE_PRIVATE).getInt("woke", 0)

    private val TOP = Color.rgb(0x16, 0x18, 0x33); private val BOT = Color.rgb(0x0E, 0x10, 0x20); private val INK = Color.rgb(0xE9, 0xE6, 0xF5)
    private val MUTED = Color.rgb(0x9A, 0x96, 0xB8); private val LAV = Color.rgb(0xA9, 0x9D, 0xFF)
    private val QUIPS = listOf("0 roommates disturbed.", "The whole house slept in. Except me.", "Silent alarm. Loud results.")

    fun card(ctx: Context, n: Int): Bitmap {
        Fonts.load(ctx)
        val b = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.drawPaint(Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 0f, S.toFloat(), TOP, BOT, android.graphics.Shader.TileMode.CLAMP) })
        // stars
        val star = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK }
        val rnd = java.util.Random(7)
        repeat(46) { star.alpha = 40 + rnd.nextInt(120); c.drawCircle(rnd.nextFloat() * S, rnd.nextFloat() * 420f, 1.5f + rnd.nextFloat() * 2.5f, star) }
        // a thin crescent moon
        val moon = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LAV }
        val mp = Path().apply { addCircle(S / 2f, 230f, 92f, Path.Direction.CW) }
        val cut = Path().apply { addCircle(S / 2f + 44f, 200f, 86f, Path.Direction.CW) }
        mp.op(cut, Path.Op.DIFFERENCE); c.drawPath(mp, moon)
        val m = 90f; val w = (S - 2 * m).toInt()
        text(c, "$n", m, 360f, 230f, INK, Fonts.thin, w, maxLines = 1, spacing = 1f)
        text(c, "MORNINGS", m, 640f, 40f, LAV, Fonts.medium, w, letter = 0.35f)
        text(c, "woken by a quiet vibration", m, 704f, 40f, MUTED, Fonts.light, w)
        text(c, pick(QUIPS, n), m, 786f, 48f, INK, Fonts.regular, w, maxLines = 2)
        text(c, "Made with OWO Buzz", m, S - 170f, 36f, INK, Fonts.medium, w)
        text(c, footer(ctx), m, S - 116f, 28f, MUTED, Fonts.light, w)
        return b
    }

    /** share the card as a picture (any app: WhatsApp, Instagram, Facebook, X...) */
    fun share(a: Activity, b: Bitmap): Boolean = try {
        val dir = File(a.cacheDir, "card").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val f = File(dir, "OWO-BUZZ-mornings.png"); f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = android.net.Uri.parse("content://${a.packageName}.apkshare/${f.name}")
        val code = Love.myCode(a)?.let { " (my invite code: $it)" } ?: ""
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "Woken quietly by OWO Buzz. Free, no ads: https://starscientist7.github.io/owo/#buzz$code")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = android.content.ClipData.newRawUri(f.name, uri)
        TipJar.happy(a, strong = true)
        a.startActivity(Intent.createChooser(i, "Share it").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); true
    } catch (_: Exception) { false }

    /** keepsake brag card: Silver Pin (5 friends) or Gold Crown (20), the invite code is the way in for whoever sees it */
    fun keepsakeCard(ctx: Context, tier: Int): Bitmap {
        Fonts.load(ctx); val b = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.drawPaint(Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 0f, S.toFloat(), TOP, BOT, android.graphics.Shader.TileMode.CLAMP) })
        val crown = tier >= 20; val m = 90f; val w = (S - 2 * m).toInt()
        text(c, "OWO BUZZ · KEEPSAKE", m, 70f, 32f, MUTED, Fonts.light, w, letter = 0.25f)
        ctx.getDrawable(if (crown) R.drawable.keepsake_crown else R.drawable.keepsake_pin)?.apply { setBounds(300, 130, 780, 610); draw(c) }
        text(c, if (crown) "Gold Crown" else "Silver Pin", m, 615f, 100f, LAV, Fonts.medium, w, maxLines = 1, spacing = 1f)
        text(c, "${maxOf(Love.friends(ctx), tier)} friends joined OWO with my code", m, 745f, 42f, INK, Fonts.light, w)
        text(c, if (crown) "OWO royalty. Bow politely." else "Only the well-connected wear this.", m, 810f, 48f, INK, Fonts.regular, w, maxLines = 2)
        text(c, Love.myCode(ctx)?.let { "Get OWO free · use my code $it" } ?: "Get OWO free", m, S - 175f, 40f, INK, Fonts.medium, w)
        text(c, "starscientist7.github.io/owo", m, S - 112f, 30f, MUTED, Fonts.light, w)
        return b
    }
    fun shareKeepsake(a: Activity, tier: Int): Boolean = try {
        val dir = File(a.cacheDir, "card").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val f = File(dir, "OWO-BUZZ-keepsake.png"); f.outputStream().use { keepsakeCard(a, tier).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = android.net.Uri.parse("content://${a.packageName}.apkshare/${f.name}")
        val what = if (tier >= 20) "the Gold Crown 👑" else "the Silver Pin 🥈"
        val code = Love.myCode(a)?.let { " Use my code $it when OWO asks." } ?: ""
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "I earned $what in OWO Buzz: ${maxOf(Love.friends(a), tier)} friends joined with my code. Free, no ads: https://starscientist7.github.io/owo/#buzz$code")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = android.content.ClipData.newRawUri(f.name, uri)
        TipJar.happy(a, strong = true)
        a.startActivity(Intent.createChooser(i, "Show it off").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); true
    } catch (_: Exception) { false }
}

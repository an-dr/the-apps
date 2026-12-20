package com.quickdrawer.app.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import kotlin.math.abs
import kotlin.math.sqrt

/** Single-colour silhouette of an app icon (white, alpha = shape) plus the app's main colour. */
object IconGlyph {

    /**
     * Uses the app's own monochrome (themed-icon) layer when it ships one (Android 13+);
     * otherwise cuts the logo out of [full] by keeping pixels that differ from the icon's background colour.
     */
    fun glyph(d: Drawable, full: Bitmap, size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        if (Build.VERSION.SDK_INT >= 33 && d is AdaptiveIconDrawable && d.monochrome != null) {
            val c = Canvas(out)
            val m = d.monochrome!!
            val inset = size / 4
            val old = android.graphics.Rect(m.bounds)
            m.setBounds(-inset, -inset, size + inset, size + inset)
            m.draw(c)
            m.bounds = old
            c.drawColor(Color.WHITE, PorterDuff.Mode.SRC_IN)
            return out
        }
        val src = if (full.width == size) full else Bitmap.createScaledBitmap(full, size, size, true)
        val px = IntArray(size * size)
        src.getPixels(px, 0, size, 0, 0, size, size)
        val bg = cornerColour(px, size)
        for (i in px.indices) {
            val p = px[i]
            val a = Color.alpha(p)
            val dist = colourDistance(p, bg)
            val keep = ((dist - 45f) / 70f).coerceIn(0f, 1f) * (a / 255f)
            px[i] = Color.argb((keep * 255).toInt(), 255, 255, 255)
        }
        val mask = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        mask.setPixels(px, 0, size, 0, 0, size, size)
        // Cut-out logos fill the whole icon; shrink to the ~68% safe area real monochrome layers use
        val c = Canvas(out)
        val inset = size * 0.16f
        c.drawBitmap(mask, null, android.graphics.RectF(inset, inset, size - inset, size - inset),
            android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** Average of the most colourful pixels: the brand colour (grey if the icon has none). */
    fun mainColour(full: Bitmap): Int {
        val s = 32
        val small = Bitmap.createScaledBitmap(full, s, s, true)
        val px = IntArray(s * s)
        small.getPixels(px, 0, s, 0, 0, s, s)
        var r = 0f; var g = 0f; var b = 0f; var w = 0f
        val hsv = FloatArray(3)
        for (p in px) {
            if (Color.alpha(p) < 128) continue
            Color.colorToHSV(p, hsv)
            val weight = hsv[1] * hsv[1] * (if (hsv[2] > 0.25f) 1f else 0f)
            r += Color.red(p) * weight; g += Color.green(p) * weight; b += Color.blue(p) * weight; w += weight
        }
        return if (w < 1f) Color.rgb(200, 200, 205) else Color.rgb((r / w).toInt(), (g / w).toInt(), (b / w).toInt())
    }

    private fun cornerColour(px: IntArray, size: Int): Int {
        var r = 0; var g = 0; var b = 0; var n = 0
        val k = (size * 0.08f).toInt().coerceAtLeast(2)
        for ((cx, cy) in listOf(0 to 0, size - k to 0, 0 to size - k, size - k to size - k)) {
            for (y in cy until cy + k) for (x in cx until cx + k) {
                val p = px[y * size + x]
                r += Color.red(p); g += Color.green(p); b += Color.blue(p); n++
            }
        }
        return Color.rgb(r / n, g / n, b / n)
    }

    private fun colourDistance(a: Int, b: Int): Float {
        val dr = (Color.red(a) - Color.red(b)).toFloat()
        val dg = (Color.green(a) - Color.green(b)).toFloat()
        val db = (Color.blue(a) - Color.blue(b)).toFloat()
        return sqrt(dr * dr + dg * dg + db * db) + abs(0f)
    }
}

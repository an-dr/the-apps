package dev.an_dr.theapps.ui

import android.graphics.Bitmap
import kotlin.math.roundToInt
import kotlin.math.abs

/**
 * What the background of another app's widget looks like: any shape, in one or more parts, of one or more colours.
 * [outline]: everything the widget draws, as a mask. [behind]: only its backgrounds with what is on them, without text that
 * stands right on the wallpaper. [through]: they are see-through as they are. [colours]: those that a good part of it is
 * filled with, the main one first; none for a photo and the like. [ground]: which of them is behind each place, one pixel for [cell].
 */
internal class WidgetShape(val outline: Bitmap, val behind: Bitmap, val through: Boolean, val colours: List<Int>, val ground: Bitmap?, val cell: Int)

internal fun alike(a: Int, b: Int, by: Int) = abs((a shr 16 and 255) - (b shr 16 and 255)) <= by && abs((a shr 8 and 255) - (b shr 8 and 255)) <= by && abs((a and 255) - (b and 255)) <= by

/** A coarse picture of a widget, to work out areas on. */
private class Grid(val w: Int, val h: Int) {
    val size = w * h

    inline fun around(i: Int, what: (Int) -> Unit) {
        val x = i % w
        if (x > 0) what(i - 1); if (x < w - 1) what(i + 1); if (i >= w) what(i - w); if (i < size - w) what(i + w)
    }

    /** [on], with everything in it that is closed in: text on a card belongs to the card. */
    fun filled(on: BooleanArray): BooleanArray {
        val out = BooleanArray(size); val queue = IntArray(size); var from = 0; var to = 0
        for (i in 0 until size) if (!on[i] && (i < w || i >= size - w || i % w == 0 || i % w == w - 1)) { out[i] = true; queue[to++] = i }
        while (from < to) around(queue[from++]) { if (!on[it] && !out[it]) { out[it] = true; queue[to++] = it } }
        return BooleanArray(size) { !out[it] }
    }

    /** Connected parts of [on], as numbers from 1, and for each the side of the largest square that fits in: text is thin, backgrounds aren't. */
    fun parts(on: BooleanArray): Pair<IntArray, IntArray> {
        val part = IntArray(size); val queue = IntArray(size); var n = 0
        for (start in 0 until size) if (on[start] && part[start] == 0) {
            n++; var from = 0; var to = 0; queue[to++] = start; part[start] = n
            while (from < to) around(queue[from++]) { if (on[it] && part[it] == 0) { part[it] = n; queue[to++] = it } }
        }
        val side = IntArray(size); val most = IntArray(n + 1)
        for (i in 0 until size) if (on[i]) {
            side[i] = if (i < w || i % w == 0) 1 else 1 + minOf(side[i - 1], side[i - w], side[i - w - 1])
            most[part[i]] = maxOf(most[part[i]], side[i])
        }
        return part to most
    }
}

/** Finds that in the picture of a widget, [w] pixels wide. Null if there is no background: only text on the wallpaper. */
internal fun shapeOf(w: Int, h: Int, all: IntArray): WidgetShape? {
    if (w < 24 || h < 24) return null
    val cell = maxOf(1, minOf(w, h) / 96); val g = Grid((w + cell - 1) / cell, (h + cell - 1) / cell)
    val px = IntArray(g.size) { all[minOf(h - 1, it / g.w * cell + cell / 2) * w + minOf(w - 1, it % g.w * cell + cell / 2)] }
    val short = minOf(g.w, g.h)
    // most of what is there is the background; a shadow around it is a lot fainter
    val there = px.map { it ushr 24 }.filter { it > 7 }.sorted()
    if (there.isEmpty()) return null
    val solid = maxOf(8, there[there.size / 2] / 2)
    val (part, thick) = g.parts(BooleanArray(g.size) { px[it] ushr 24 >= solid })
    val back = BooleanArray(g.size) { part[it] > 0 && thick[part[it]] >= short * 0.22f }
    val cells = (0 until g.size).filter { back[it] }
    if (cells.isEmpty()) return null
    val alphas = cells.map { px[it] ushr 24 }.sorted()

    // soft edges stay soft, but a see-through background counts in full
    val full = (alphas[alphas.size / 10] * 0.85f).toInt().coerceAtLeast(2); val none = full / 5
    val near = BooleanArray(g.size) { i -> var n = back[i]; g.around(i) { a -> if (back[a]) n = true; g.around(a) { if (back[it]) n = true } }; n }
    val outline = IntArray(w * h) { (((all[it] ushr 24) - none) * 255 / (full - none)).coerceIn(0, 255) shl 24 }
    val behind = IntArray(w * h) { if (near[it / w / cell * g.w + it % w / cell]) outline[it] else 0 }
    fun mask(of: IntArray) = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8).apply { setPixels(of, 0, w, 0, 0, w, h) }

    val colours = coloursOf(g, px, back, cells.size, short)
    return WidgetShape(mask(outline), mask(behind), cells.count { px[it] ushr 24 <= 242 } >= cells.size * 0.1f, colours, groundOf(g, px, back, colours, short), cell)
}

/** Colours that fill a fifth of it, or a large area whatever is written on that: a card, a circle, but not a line of text. */
private fun coloursOf(g: Grid, px: IntArray, back: BooleanArray, all: Int, short: Int): List<Int> {
    val left = back.copyOf(); val found = mutableListOf<Pair<Int, Int>>()
    val often = (0 until g.size).filter { back[it] }.map { px[it] }.groupBy { (it shr 19 and 31 shl 10) or (it shr 11 and 31 shl 5) or (it shr 3 and 31) }.values.filter { it.size >= all * 0.02f }.sortedByDescending { it.size }
    for (bin in often) {
        if (found.size == 4) break
        val c = bin[bin.size / 2]
        if (found.any { alike(it.first, c, 20) }) continue
        val those = (0 until g.size).filter { left[it] && alike(px[it], c, 16) }
        if (those.size < all * 0.2f) {
            val on = BooleanArray(g.size) { left[it] && alike(px[it], c, 8) }
            val (part, thick) = g.parts(g.filled(on))
            val whole = IntArray(thick.size); val own = IntArray(thick.size)
            for (i in 0 until g.size) { whole[part[i]]++; if (on[i]) own[part[i]]++ }
            // a large 0 is mostly hole
            if ((1 until thick.size).none { thick[it] >= short * 0.25f && own[it] >= whole[it] * 0.6f }) continue
        }
        fun mean(shift: Int) = those.sumOf { px[it] shr shift and 255 } / those.size
        found += ((0xFF shl 24) or (mean(16) shl 16) or (mean(8) shl 8) or mean(0)) to those.size
        those.forEach { left[it] = false }
    }
    return found.sortedByDescending { it.second }.map { it.first }
}

/** For each place the background there; under text, the one around it. */
private fun groundOf(g: Grid, px: IntArray, back: BooleanArray, colours: List<Int>, short: Int): Bitmap? {
    if (colours.isEmpty()) return null
    val of = IntArray(g.size) // 0: not known yet
    for (c in colours) {
        // text can have the colour of another background
        val (part, thick) = g.parts(BooleanArray(g.size) { back[it] && of[it] == 0 && alike(px[it], c, 20) })
        for (i in 0 until g.size) if (part[i] > 0 && thick[part[i]] >= short * 0.1f) of[i] = c
    }
    val queue = IntArray(g.size); var to = 0; var from = 0
    for (i in 0 until g.size) if (of[i] != 0) queue[to++] = i
    if (to == 0) of.fill(colours[0])
    while (from < to) { val i = queue[from++]; g.around(i) { if (of[it] == 0) { of[it] = of[i]; queue[to++] = it } } }
    return Bitmap.createBitmap(of, g.w, g.h, Bitmap.Config.ARGB_8888)
}

/** A line of [width] pixels along the inside of the edges of a [mask], as a mask itself. */
internal fun edgeOf(mask: Bitmap, width: Float): Bitmap {
    val w = mask.width; val h = mask.height
    val m = IntArray(w * h).also { mask.getPixels(it, 0, w, 0, 0, w, h) }; for (i in m.indices) m[i] = m[i] ushr 24
    // how far each pixel is from the outside; where the edge runs through a pixel, only the part that is covered
    val far = FloatArray(w * h)
    fun out(x: Int, y: Int) = x < 0 || y < 0 || x >= w || y >= h || m[y * w + x] < 128
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x
        far[i] = if (m[i] < 128) 0f else if (out(x - 1, y) || out(x + 1, y) || out(x, y - 1) || out(x, y + 1)) m[i] / 255f else 1e6f
    }
    fun step(i: Int, x: Int, dx: Int, j: Int, by: Float) { if (x + dx in 0 until w && j in far.indices && far[j] + by < far[i]) far[i] = far[j] + by }
    for (y in 0 until h) for (x in 0 until w) { val i = y * w + x; if (far[i] > 1f) { step(i, x, -1, i - 1, 1f); step(i, x, 0, i - w, 1f); step(i, x, -1, i - w - 1, 1.41f); step(i, x, 1, i - w + 1, 1.41f) } }
    for (y in h - 1 downTo 0) for (x in w - 1 downTo 0) { val i = y * w + x; if (far[i] > 1f) { step(i, x, 1, i + 1, 1f); step(i, x, 0, i + w, 1f); step(i, x, 1, i + w + 1, 1.41f); step(i, x, -1, i + w - 1, 1.41f) } }
    for (i in m.indices) m[i] = (m[i] * (width + 1f - far[i]).coerceIn(0f, 1f)).toInt() shl 24
    return Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8).apply { setPixels(m, 0, w, 0, 0, w, h) }
}

/** The same for another size: corners and edges stay as they are, only the middle gets longer or shorter. */
internal fun WidgetShape.fitted(w: Int, h: Int): WidgetShape {
    val (ow, oh) = outline.width to outline.height
    val corner = minOf(minOf(w, ow), minOf(h, oh)) / 2f
    fun Bitmap.fit(smooth: Boolean): Bitmap {
        val (sx, sy) = width / ow.toFloat() to height / oh.toFloat()
        val to = Bitmap.createBitmap((w * sx).roundToInt().coerceAtLeast(1), (h * sy).roundToInt().coerceAtLeast(1), config ?: Bitmap.Config.ARGB_8888)
        fun cuts(length: Int, by: Float) = (corner * by).roundToInt().coerceIn(0, length / 2).let { intArrayOf(0, it, length - it, length) }
        val fx = cuts(width, sx); val fy = cuts(height, sy); val tx = cuts(to.width, sx); val ty = cuts(to.height, sy)
        val c = android.graphics.Canvas(to); val p = android.graphics.Paint().apply { isFilterBitmap = smooth; isAntiAlias = false }
        for (y in 0..2) for (x in 0..2) {
            // where there was no middle, the line next to it is what gets longer
            val from = android.graphics.Rect(fx[x], fy[y], fx[x + 1], fy[y + 1])
            if (from.width() == 0) { from.left = (from.left - 1).coerceAtLeast(0); from.right = from.left + 1 }
            if (from.height() == 0) { from.top = (from.top - 1).coerceAtLeast(0); from.bottom = from.top + 1 }
            val at = android.graphics.Rect(tx[x], ty[y], tx[x + 1], ty[y + 1])
            if (!at.isEmpty) c.drawBitmap(this, from, at, p)
        }
        return to
    }
    return WidgetShape(outline.fit(true), behind.fit(true), through, colours, ground?.fit(false), cell)
}

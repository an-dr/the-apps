package me.agramakov.theapps.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import me.agramakov.theapps.PictureBlur
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

/** How much of something is in sight, in its own coordinates. [frame] has round corners like the thing itself, [cut] is a straight edge. */
internal class Seen(val frame: Rect?, val cut: Rect?) {
    fun moved(x: Float, y: Float) = Seen(frame?.translate(x, y), cut?.translate(x, y))
}

/**
 * The wallpaper, blurred by [radius] pixels, behind the part of this that [plate] says, with corners of [corner] times its
 * shorter side; if there is a [mask], only where that is, stretched over all of this. [strength] fades it. Nothing if the app has no picture of the wallpaper: then things are just see-through.
 */
@androidx.compose.runtime.Composable
internal fun Modifier.frosted(radius: Int, corner: Float, plate: (Size) -> Rect, seen: ((Size) -> Seen?)? = null, /** Corners in pixels instead. */ round: (() -> Float)? = null, mask: Bitmap? = null, strength: () -> Float): Modifier =
    if (radius <= 0 || !PictureBlur.on) this else this then PictureWindow(androidx.compose.ui.platform.LocalView.current, radius, corner, plate, seen, round, mask, strength)

/** Shows the blurred wallpaper picture ([PictureBlur]) like a window would, wherever this is on the screen. The rest is as in [frosted]. */
internal data class PictureWindow(
    val view: View, val radius: Int, val corner: Float, val plate: (Size) -> Rect, val seen: ((Size) -> Seen?)?, val round: (() -> Float)?, val mask: Bitmap?, val strength: () -> Float
) : ModifierNodeElement<PictureWindowNode>() {
    override fun create() = PictureWindowNode(this)
    override fun update(node: PictureWindowNode) { node.set = this; node.invalidateDraw() }
    override fun InspectorInfo.inspectableProperties() { name = "pictureWindow" }
}

internal class PictureWindowNode(var set: PictureWindow) : Modifier.Node(), DrawModifierNode, LayoutAwareModifierNode {
    private var place: LayoutCoordinates? = null
    private val now = androidx.compose.ui.graphics.Matrix()
    private val drawn = FloatArray(16)
    private val local = Matrix(); private val back = Matrix(); private val nine = FloatArray(9)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val path = Path(); private val box = RectF()

    /** What was drawn last, if anything: where, how strong from 0 to 255, and whether an edge cut it. */
    internal class Shown(val at: Rect, val alpha: Int, val cut: Boolean)
    internal var shown: Shown? = null
        private set

    override fun onAttach() { PictureWindows.of(set.view).nodes += this }
    override fun onDetach() { PictureWindows.of(set.view).nodes -= this }
    override fun onPlaced(coordinates: LayoutCoordinates) { place = coordinates }

    /** Where this is on the screen, with everything that turns or enlarges it. */
    private fun find(): LayoutCoordinates? {
        val c = place?.takeIf { it.isAttached } ?: return null
        val root = c.findRootCoordinates()
        now.reset(); root.transformFrom(c, now)
        return root
    }

    /** Moved by something it doesn't know of: it has to show another part. */
    fun look() {
        if (find() != null && now.values.indices.any { abs(now.values[it] - drawn[it]) > 0.01f }) invalidateDraw()
    }

    override fun ContentDrawScope.draw() { window(); drawContent() }

    private fun ContentDrawScope.window() {
        shown = null
        val s = set.strength()
        val root = find() ?: return
        now.values.copyInto(drawn)
        if (s <= 0f) return
        val b = PictureBlur.blurred(set.radius, root.size.width, root.size.height) ?: return
        val (at, framed) = visiblePart(size, set.plate, set.seen)
        if (at.width < 1f || at.height < 1f) return
        val v = now.values
        nine[0] = v[0]; nine[1] = v[4]; nine[2] = v[12]; nine[3] = v[1]; nine[4] = v[5]; nine[5] = v[13]; nine[6] = v[3]; nine[7] = v[7]; nine[8] = v[15]
        local.setValues(nine)
        if (!local.invert(back)) return
        back.preScale(b.small.toFloat(), b.small.toFloat())
        b.shader.setLocalMatrix(back)
        paint.shader = b.shader; paint.alpha = (s.coerceAtMost(1f) * 255).roundToInt()
        val r = minOf(set.round?.invoke() ?: (set.plate(size).minDimension * set.corner), at.minDimension / 2)
        val l = if (at.left > framed.left) 0f else r; val e = if (at.right < framed.right) 0f else r
        box.set(at.left, at.top, at.right, at.bottom)
        path.rewind(); path.addRoundRect(box, floatArrayOf(l, l, e, e, e, e, l, l), Path.Direction.CW)
        shown = Shown(at, paint.alpha, l != e || l != r)
        val mask = set.mask
        drawIntoCanvas {
            val c = it.nativeCanvas
            if (mask == null) return@drawIntoCanvas c.drawPath(path, paint)
            // a mask is filled with what the paint has
            val some = at.width < size.width || at.height < size.height
            if (some) { c.save(); c.clipPath(path) }
            box.set(0f, 0f, size.width, size.height); c.drawBitmap(mask, null, box, paint)
            if (some) c.restore()
        }
    }
}

/** What of the plate is in sight, and what would be if no straight edge cut it. */
internal fun visiblePart(size: Size, plate: (Size) -> Rect, seen: ((Size) -> Seen?)?): Pair<Rect, Rect> {
    val all = plate(size); val s = seen?.invoke(size)
    val framed = s?.frame?.let(all::intersect) ?: all
    return (s?.cut?.let(framed::intersect) ?: framed) to framed
}

/** All of them in one window. Before each frame they are asked whether they have moved. */
internal class PictureWindows private constructor(root: View) {
    val nodes = LinkedHashSet<PictureWindowNode>()
    init { root.viewTreeObserver.addOnPreDrawListener(ViewTreeObserver.OnPreDrawListener { nodes.forEach(PictureWindowNode::look); true }) }

    companion object {
        private val all = WeakHashMap<View, PictureWindows>()
        fun of(view: View) = all.getOrPut(view.rootView) { PictureWindows(view.rootView) }
    }
}

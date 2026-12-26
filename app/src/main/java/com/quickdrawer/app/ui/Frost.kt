package com.quickdrawer.app.ui

import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.roundToInt

/**
 * Blurs what is behind the window (here: the wallpaper) within one rounded shape. Android does this for its own quick
 * settings and notifications, but offers apps only the blur of a whole window. The rest has no public access, so it is
 * reached around that, and wherever it isn't there everything simply stays without blur.
 */
@RequiresApi(31)
internal class Frost private constructor(private val region: Drawable) {
    private var radius = -1
    private var corner = -1f

    private var straight = false to false

    /** [left], [right]: that side is cut off, so it has no round corners. */
    fun shape(at: Rect, corner: Float, radius: Int, left: Boolean = false, right: Boolean = false) {
        region.setBounds(at.left.roundToInt(), at.top.roundToInt(), at.right.roundToInt(), at.bottom.roundToInt())
        if (corner != this.corner || straight != (left to right)) {
            this.corner = corner; straight = left to right
            val l = if (left) 0f else corner; val r = if (right) 0f else corner
            if (left || right) runCatching { call(region, "setCornerRadius", l, r, l, r) } else attempt { call(region, "setCornerRadius", corner) }
        }
        if (radius != this.radius) { this.radius = radius; attempt { call(region, "setBlurRadius", radius) } }
    }

    /** Android leaves a fully faded region out of the picture, so it has to be drawn anew once it is back. */
    private var there by mutableStateOf(false)

    /** Kept here: the region itself always says 255 when asked. */
    private var alpha = 255

    fun strength(s: Float) {
        alpha = (s.coerceIn(0f, 1f) * 255).roundToInt()
        region.alpha = alpha
        there = alpha > 0
    }
    /** Reads [there]: whoever draws this does it again when that changes. */
    fun draw(canvas: android.graphics.Canvas) { if (there) region.draw(canvas) }
    /**
     * Sends the region again. Android sends only changes, and with the screen off the window loses its surface: the new
     * one knew nothing of the blur until something happened to change.
     */
    fun renew() {
        if (alpha > 0) { region.alpha = alpha - 1; region.alpha = alpha }
    }
    fun gone() { region.setVisible(false, false) }

    companion object {
        /** Calls a method that isn't public; tests replace it, as the way around works on a real Android only. */
        var call: (Any, String, Array<out Any>) -> Any? = { on, name, args -> org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(on.javaClass, on, name, *args) }
        private fun call(on: Any, name: String, vararg args: Any) = call.invoke(on, name, args)
        private var missing = false

        private fun <T> attempt(f: () -> T): T? = try { f() } catch (_: Throwable) { missing = true; null }

        fun of(view: View): Frost? {
            val root = view.rootView.parent
            return if (missing || root == null) null else attempt { Frost(call(root, "createBackgroundBlurDrawable") as Drawable) }
        }
    }
}

/**
 * How much of something is in sight, in its own coordinates. Blur is behind the window and no clip stops it, so it has
 * to be told. [frame] has round corners like the thing itself, [cut] is a straight edge.
 */
internal class Seen(val frame: Rect?, val cut: Rect?) {
    fun moved(x: Float, y: Float) = Seen(frame?.translate(x, y), cut?.translate(x, y))
}

/**
 * Blur by [radius] pixels behind the part of this that [plate] says, with corners of [corner] times its shorter side.
 * [strength] fades it: being behind the window, it doesn't fade with what is in front of it.
 */
@Composable
internal fun Modifier.frosted(radius: Int, corner: Float, plate: (Size) -> Rect, seen: ((Size) -> Seen?)? = null, /** Corners in pixels instead. */ round: Float? = null, strength: () -> Float): Modifier {
    if (radius <= 0 || Build.VERSION.SDK_INT < 31) return this
    val view = LocalView.current
    val frost = remember(view) { arrayOfNulls<Frost>(1) }
    val strengthNow by rememberUpdatedState(strength)
    LaunchedEffect(view) {
        snapshotFlow { strengthNow() }.collect { frost[0]?.let { f -> f.strength(it); view.invalidate() } }
    }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(view, owner) {
        owner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            // the new surface is there from the first frames on, or a little later after unlocking
            for (wait in listOf(0L, 40L, 100L, 250L, 600L)) { kotlinx.coroutines.delay(wait); frost[0]?.renew(); view.invalidate() }
        }
    }
    DisposableEffect(view) { onDispose { frost[0]?.gone(); frost[0] = null } }
    return drawBehind {
        drawIntoCanvas { c ->
            if (!c.nativeCanvas.isHardwareAccelerated) return@drawIntoCanvas
            val f = frost[0] ?: Frost.of(view)?.also { it.strength(strengthNow()); frost[0] = it } ?: return@drawIntoCanvas
            val all = plate(size); val s = seen?.invoke(size)
            val framed = s?.frame?.let(all::intersect) ?: all
            val at = s?.cut?.let(framed::intersect) ?: framed
            if (at.width < 1f || at.height < 1f) return@drawIntoCanvas
            f.shape(at, minOf(round ?: (all.minDimension * corner), at.minDimension / 2), radius, at.left > framed.left, at.right < framed.right)
            f.draw(c.nativeCanvas)
        }
    }
}

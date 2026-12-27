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
import com.quickdrawer.app.BlurLog
import kotlin.math.roundToInt

/**
 * Blurs what is behind the window (here: the wallpaper) within one rounded shape. Android does this for its own quick
 * settings and notifications, but offers apps only the blur of a whole window. The rest has no public access, so it is
 * reached around that, and wherever it isn't there everything simply stays without blur.
 */
@RequiresApi(31)
internal class Frost private constructor(first: Drawable, private val view: View, private val keeper: BlurKeeper) {
    /** Read while drawing: another one is drawn at once. */
    private var region by mutableStateOf(first)
    private var radius = -1
    private var corner = -1f

    private var straight = false to false

    /** [left], [right]: that side is cut off, so it has no round corners. */
    fun shape(at: Rect, corner: Float, radius: Int, left: Boolean = false, right: Boolean = false) {
        region.setBounds(at.left.roundToInt(), at.top.roundToInt(), at.right.roundToInt(), at.bottom.roundToInt())
        // remembered only once it worked: the next time tries again
        if (corner != this.corner || straight != (left to right)) {
            val l = if (left) 0f else corner; val r = if (right) 0f else corner
            if (attempt("corners") { if (left || right) call(region, "setCornerRadius", l, r, l, r) else call(region, "setCornerRadius", corner); true } == true) { this.corner = corner; straight = left to right }
        }
        if (radius != this.radius && attempt("radius") { call(region, "setBlurRadius", radius); true } == true) this.radius = radius
    }

    /** Android leaves a fully faded region out of the picture, so it has to be drawn anew once it is back. */
    private var there by mutableStateOf(false)

    /** Kept here: the region itself always says 255 when asked. */
    private var alpha = 255

    fun strength(s: Float) {
        alpha = (s.coerceIn(0f, 1f) * 255).roundToInt()
        region.alpha = if (skipped) 0 else alpha
        if (there != alpha > 0) BlurLog.add(if (alpha > 0) "blur fades in" else "blur faded out")
        there = alpha > 0
    }
    /** Whether [region] was part of the last picture. */
    private var drawn = false
    /** Reads [there]: whoever draws this does it again when that changes. */
    fun draw(canvas: android.graphics.Canvas) {
        if (skipped) { skipped = false; region.alpha = alpha; view.postInvalidateOnAnimation() }
        drawn = there; if (there) region.draw(canvas)
    }
    private var skipped = false
    /** Nothing of it is in sight. Android counts it all the same, unless it is faded out. */
    fun skip() {
        drawn = false
        if (!skipped) { skipped = true; region.alpha = 0; view.postInvalidateOnAnimation() }
    }
    /** One of those that Android counts. */
    val counted get() = alpha > 0 && !skipped
    val inUse get() = drawn && alpha > 0
    /** It should be seen, but Android has forgotten where it is. False if that can't be told. */
    val lost get() = inUse && (BlurKeeper.peek(region, "mRect") as? android.graphics.Rect)?.isEmpty == true

    /**
     * Starts over with a new region. Android's note that a region has lost its place waits for the frame it was made for,
     * by number. A new surface counts from 1 again, so a note from the old one comes true much later, in the middle of
     * everything, and as nothing has moved, the place isn't told again. It hits only the region it was made for.
     */
    fun startOver() {
        val new = make(view) ?: return
        region.setVisible(false, false)
        radius = -1; corner = -1f; drawn = false
        new.alpha = if (skipped) 0 else alpha
        region = new
    }
    /**
     * Sends the region again. Android sends only changes, and with the screen off the window loses its surface: the new
     * one knew nothing of the blur until something happened to change.
     */
    fun renew() {
        if (counted) { region.alpha = alpha - 1; region.alpha = alpha }
    }
    fun gone() { region.setVisible(false, false); keeper.remove(this) }
    override fun toString() = "at ${region.bounds.toShortString()}, for Android at ${BlurKeeper.peek(region, "mRect")}, radius $radius (${BlurKeeper.peek(region, "mBlurRadius")}), strength $alpha (${BlurKeeper.peek(region, "mAlpha")}), drawn $there, visible ${region.isVisible}"

    companion object {
        /** Calls a method that isn't public; tests replace it, as the way around works on a real Android only. */
        var call: (Any, String, Array<out Any>) -> Any? = { on, name, args ->
            val m = known.getOrPut(Triple(on.javaClass, name, args.size)) { runCatching { find(on.javaClass, name, args.size) }.getOrNull() }
            if (m != null) m.invoke(on, *args) else org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(on.javaClass, on, name, *args)
        }
        /** Finding one means going through all methods of the class, so it is done once. */
        private val known = HashMap<Triple<Class<*>, String, Int>, java.lang.reflect.Method?>()
        internal fun find(c: Class<*>, name: String, args: Int) = org.lsposed.hiddenapibypass.HiddenApiBypass.getDeclaredMethods(c)
            .filterIsInstance<java.lang.reflect.Method>().firstOrNull { it.name == name && it.parameterTypes.size == args }?.apply { isAccessible = true }

        private fun call(on: Any, name: String, vararg args: Any) = call.invoke(on, name, args)

        /** In a row. One failure used to switch the blur off until the app was started anew. */
        private var failures = 0
        private const val ENOUGH = 20

        private fun <T> attempt(what: String, f: () -> T): T? = try { f().also { failures = 0 } } catch (e: Throwable) {
            failures++; BlurLog.add("FAILED: $what, ${e.cause ?: e}"); null
        }

        fun of(view: View): Frost? {
            val region = make(view) ?: return null
            val keeper = BlurKeeper.make(view)
            return Frost(region, view, keeper).also(keeper::add)
        }

        private fun make(view: View): Drawable? {
            val root = view.rootView.parent
            return if (root == null || failures >= ENOUGH) null else attempt("make") { call(root, "createBackgroundBlurDrawable") as Drawable }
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
    if (radius <= 0) return this
    val view = LocalView.current
    if (com.quickdrawer.app.PictureBlur.on) return this then PictureWindow(view, radius, corner, plate, seen, round, strength)
    if (Build.VERSION.SDK_INT < 31) return this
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
            val (at, framed) = visiblePart(size, plate, seen)
            if (at.width < 1f || at.height < 1f) { f.skip(); return@drawIntoCanvas }
            f.shape(at, minOf(round ?: (plate(size).minDimension * corner), at.minDimension / 2), radius, at.left > framed.left, at.right < framed.right)
            f.draw(c.nativeCanvas)
        }
    }
}

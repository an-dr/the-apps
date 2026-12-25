package com.quickdrawer.app.ui

import android.graphics.drawable.Drawable
import android.os.Build
import android.view.SurfaceControl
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
import com.quickdrawer.app.LandingBlur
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

    fun shape(at: Rect, corner: Float, radius: Int) {
        region.setBounds(at.left.roundToInt(), at.top.roundToInt(), at.right.roundToInt(), at.bottom.roundToInt())
        if (corner != this.corner) { this.corner = corner; attempt { call(region, "setCornerRadius", corner) } }
        if (radius != this.radius) { this.radius = radius; attempt { call(region, "setBlurRadius", radius) } }
    }

    /** Android leaves a fully faded region out of the picture, so it has to be drawn anew once it is back. */
    private var there by mutableStateOf(false)

    fun strength(s: Float) {
        region.alpha = (s.coerceIn(0f, 1f) * 255).roundToInt()
        there = region.alpha > 0
    }
    /** Reads [there]: whoever draws this does it again when that changes. */
    fun draw(canvas: android.graphics.Canvas) { if (there) region.draw(canvas) }
    fun gone() { region.setVisible(false, false) }

    companion object {
        /** Calls a method that isn't public; tests replace it, as the way around works on a real Android only. */
        var call: (Any, String, Array<out Any>) -> Any? = { on, name, args -> org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(on.javaClass, on, name, *args) }
        private fun call(on: Any, name: String, vararg args: Any) = call.invoke(on, name, args)
        private var missing = false

        private fun <T> attempt(f: () -> T): T? = try { f() } catch (_: Throwable) { missing = true; null }

        private val shown = mutableSetOf<() -> Unit>()
        /** Everything takes its strength right now, to be part of the next frame for certain. */
        fun refresh() = shown.toList().forEach { it() }
        internal fun follow(f: () -> Unit): () -> Unit { shown += f; return { shown -= f } }

        /**
         * A layer that blurs whatever is behind the part of [parent] that [blur] says, and moves and grows with it.
         * Null where that isn't possible.
         */
        fun behind(parent: SurfaceControl, blur: LandingBlur): SurfaceControl? = runCatching {
            val b = SurfaceControl.Builder().setName("Blur of the closing icon").setParent(parent)
            call(b, "setEffectLayer") // it has nothing to show of its own
            val layer = b.build()
            val at = blur.at
            // as Android's BackgroundBlurDrawable writes it down: radius, alpha, place, four corners
            val region = floatArrayOf(blur.radius.toFloat(), 1f, at.left, at.top, at.right, at.bottom, blur.corner, blur.corner, blur.corner, blur.corner)
            SurfaceControl.Transaction().use { t ->
                call(t, "setBlurRegions", layer, arrayOf(region))
                t.setLayer(layer, -1).setVisibility(layer, true).apply()
            }
            layer
        }.getOrNull()

        fun of(view: View): Frost? {
            val root = view.rootView.parent
            return if (missing || root == null) null else attempt { Frost(call(root, "createBackgroundBlurDrawable") as Drawable) }
        }
    }
}

/**
 * Blur by [radius] pixels behind the part of this that [plate] says, with corners of [corner] times its shorter side.
 * [strength] fades it: being behind the window, it doesn't fade with what is in front of it.
 */
@Composable
internal fun Modifier.frosted(radius: Int, corner: Float, plate: (Size) -> Rect, strength: () -> Float): Modifier {
    if (radius <= 0 || Build.VERSION.SDK_INT < 31) return this
    val view = LocalView.current
    val frost = remember(view) { arrayOfNulls<Frost>(1) }
    val strengthNow by rememberUpdatedState(strength)
    LaunchedEffect(view) {
        snapshotFlow { strengthNow() }.collect { frost[0]?.let { f -> f.strength(it); view.invalidate() } }
    }
    DisposableEffect(view) {
        val leave = Frost.follow { frost[0]?.let { f -> f.strength(strengthNow()); view.invalidate() } }
        onDispose { leave(); frost[0]?.gone(); frost[0] = null }
    }
    return drawBehind {
        drawIntoCanvas { c ->
            if (!c.nativeCanvas.isHardwareAccelerated) return@drawIntoCanvas
            val f = frost[0] ?: Frost.of(view)?.also { it.strength(strengthNow()); frost[0] = it } ?: return@drawIntoCanvas
            val at = plate(size)
            f.shape(at, at.minDimension * corner, radius)
            f.draw(c.nativeCanvas)
        }
    }
}

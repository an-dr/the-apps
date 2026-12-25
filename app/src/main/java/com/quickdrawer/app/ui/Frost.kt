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
    DisposableEffect(view) { onDispose { frost[0]?.gone(); frost[0] = null } }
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

package com.quickdrawer.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Matrix
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat

/** Quarter turns that menus and windows opened from here need to be upright; see [com.quickdrawer.app.Turning]. */
val LocalQuarter = compositionLocalOf { 0 }

/** Lays the content out for the turned direction, width and height swapped, and rotates it into its place. */
fun Modifier.turned(quarter: Int, angle: () -> Float = { quarter * 90f }): Modifier = layout { m, c ->
    val p = m.measure(if (quarter == 0) c else Constraints(c.minHeight, c.maxHeight, c.minWidth, c.maxWidth))
    val w = if (quarter == 0) p.width else p.height
    val h = if (quarter == 0) p.height else p.width
    val x = (w - p.width) / 2; val y = (h - p.height) / 2
    layout(w, h) {
        p.placeWithLayer(x, y) {
            rotationZ = angle()
            // half a pixel where the difference is odd; without it everything turned would be blurred
            translationX = w / 2f - x - p.width / 2f; translationY = h / 2f - y - p.height / 2f
        }
    }
}

/** Translates between a place of [size] on the screen and its turned content, whose top left corner is (0, 0) too. */
class Upright(private val quarter: Int, private val size: Size) {
    val content: Size get() = if (quarter == 0) size else Size(size.height, size.width)

    fun toContent(p: Offset): Offset = when (quarter) { -1 -> Offset(size.height - p.y, p.x); 1 -> Offset(p.y, size.width - p.x); else -> p }
    fun toScreen(p: Offset): Offset = when (quarter) { -1 -> Offset(p.y, size.height - p.x); 1 -> Offset(size.width - p.y, p.x); else -> p }
    fun toContent(r: Rect): Rect = around(toContent(r.topLeft), toContent(r.bottomRight))
    fun toScreen(r: Rect): Rect = around(toScreen(r.topLeft), toScreen(r.bottomRight))

    private fun around(a: Offset, b: Offset) = Rect(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))
}

internal fun Bitmap.turned(quarter: Int): Bitmap =
    if (quarter == 0) this else Bitmap.createBitmap(this, 0, 0, width, height, Matrix().apply { postRotate(quarter * 90f) }, true)

/**
 * Holds one view and turns it. For things that have to be real views to work turned: widgets, whose touches Compose
 * would pass on unturned, and whole screens that work with positions of their own.
 */
class TurnedFrame(context: Context) : FrameLayout(context) {
    var quarter = 0
        private set

    fun turn(to: Int, animate: Boolean) {
        if (to == quarter) return
        val was = quarter
        quarter = to
        requestLayout()
        requestApplyInsets()
        val child = getChildAt(0) ?: return
        child.animate().cancel()
        if (animate) {
            child.rotation = was * 90f
            child.animate().rotation(to * 90f).setDuration(320).start()
        } else child.rotation = to * 90f
    }

    override fun onMeasure(w: Int, h: Int) {
        val child = getChildAt(0)
        if (quarter == 0 || child == null) return super.onMeasure(w, h)
        child.measure(h, w)
        setMeasuredDimension(resolveSize(child.measuredHeight, w), resolveSize(child.measuredWidth, h))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val child = getChildAt(0)
        if (quarter == 0 || child == null) { child?.translationX = 0f; child?.translationY = 0f; return super.onLayout(changed, left, top, right, bottom) }
        val x = (right - left - child.measuredWidth) / 2
        val y = (bottom - top - child.measuredHeight) / 2
        child.layout(x, y, x + child.measuredWidth, y + child.measuredHeight)
        // half a pixel where the difference is odd; without it everything turned would be blurred
        child.translationX = (right - left) / 2f - x - child.measuredWidth / 2f
        child.translationY = (bottom - top) / 2f - y - child.measuredHeight / 2f
    }

    /** The status bar stays where it is, so for the content it is at the side. */
    @SuppressLint("WrongConstant") // each type is one of Android's own
    override fun dispatchApplyWindowInsets(insets: WindowInsets): WindowInsets {
        if (quarter == 0) return super.dispatchApplyWindowInsets(insets)
        val all = WindowInsetsCompat.toWindowInsetsCompat(insets)
        val out = WindowInsetsCompat.Builder(all)
        for (type in listOf(WindowInsetsCompat.Type.statusBars(), WindowInsetsCompat.Type.navigationBars(), WindowInsetsCompat.Type.displayCutout()))
            out.setInsets(type, all.getInsets(type).turned(quarter))
        super.dispatchApplyWindowInsets(out.build().toWindowInsets() ?: insets)
        return insets
    }
}

internal fun Insets.turned(quarter: Int): Insets = when (quarter) { -1 -> Insets.of(bottom, left, top, right); 1 -> Insets.of(top, right, bottom, left); else -> this }

/** A whole screen of its own, turned: inside, it is an ordinary one in landscape. [hidden]: waiting off screen, not to be read out. */
@Composable
fun TurnedArea(quarter: Int, hidden: Boolean = false, content: @Composable () -> Unit) {
    val parent = rememberCompositionContext()
    val now by rememberUpdatedState(content)
    val held = LocalConfiguration.current
    val turned = remember(held) {
        Configuration(held).apply {
            screenWidthDp = held.screenHeightDp; screenHeightDp = held.screenWidthDp
            orientation = Configuration.ORIENTATION_LANDSCAPE
        }
    }
    AndroidView(
        factory = { c ->
            TurnedFrame(c).apply {
                addView(ComposeView(c).apply {
                    setParentCompositionContext(parent)
                    setContent { CompositionLocalProvider(LocalConfiguration provides turned) { now() } }
                }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            }
        },
        update = {
            it.turn(quarter, animate = false)
            it.importantForAccessibility = if (hidden) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        },
        modifier = Modifier.fillMaxSize()
    )
}

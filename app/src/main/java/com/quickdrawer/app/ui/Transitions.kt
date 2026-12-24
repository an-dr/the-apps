package com.quickdrawer.app.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import com.quickdrawer.app.data.AppOpening
import com.quickdrawer.app.data.LaunchBackdrop
import com.quickdrawer.app.data.PageTransition
import kotlin.math.abs

/**
 * Where a page is on its way, in page widths. [offset]: 0 = in place, -1 = gone to the left, 1 = waiting on the right.
 * Some styles keep a page where it is while it disappears.
 */
internal fun PageTransition.position(offset: Float): Float =
    if (abs(offset) < 1f && (this == PageTransition.FADE || this == PageTransition.STACK && offset < 0f)) 0f else offset

/** How it looks there. */
internal fun GraphicsLayerScope.pageTransition(style: PageTransition, offset: Float) {
    val away = abs(offset).coerceAtMost(1f)
    // pages out of sight stay as they are
    if (offset == 0f || abs(offset) >= 1f) return
    when (style) {
        PageTransition.SLIDE -> Unit
        PageTransition.SHRINK -> { scaleX = 1f - 0.12f * away; scaleY = scaleX; alpha = 1f - 0.5f * away }
        PageTransition.FADE -> { alpha = (1f - 2f * away).coerceAtLeast(0f); scaleX = 1f - 0.05f * away; scaleY = scaleX }
        // the left one sinks back while the right one slides over it
        PageTransition.STACK -> if (offset < 0f) { scaleX = 1f - 0.2f * away; scaleY = scaleX; alpha = 1f - away }
        PageTransition.CUBE -> { cameraDistance = 24f; transformOrigin = TransformOrigin(if (offset < 0f) 1f else 0f, 0.5f); rotationY = 90f * offset; alpha = 1f - 0.4f * away }
        PageTransition.CAROUSEL -> { cameraDistance = 24f; transformOrigin = TransformOrigin(if (offset < 0f) 1f else 0f, 0.5f); rotationY = -35f * offset; scaleX = 1f - 0.1f * away; scaleY = scaleX }
    }
}

/** Size and visibility of the home screen behind an app that has opened ([t] = 1) or is closed (0). */
internal fun LaunchBackdrop.scale(t: Float): Float = when (this) { LaunchBackdrop.ZOOM -> 1f + 0.1f * t; LaunchBackdrop.SINK -> 1f - 0.12f * t; LaunchBackdrop.STILL -> 1f }
internal fun LaunchBackdrop.alpha(t: Float): Float = if (this == LaunchBackdrop.STILL) 1f else 1f - 0.75f * t

/** For the settings preview: where the window of an opening app is on a [w] × [h] screen, and how visible, at [t]. */
internal fun openingWindow(style: AppOpening, icon: Rect, w: Float, h: Float, t: Float): Pair<Rect, Float> {
    val full = Rect(0f, 0f, w, h)
    return when (style) {
        AppOpening.GROW, AppOpening.REVEAL -> lerpRect(icon, full, t) to (t * 4f).coerceAtMost(1f)
        AppOpening.SLIDE -> lerpRect(Rect(w * 0.04f, h * 0.4f, w * 0.96f, h * 1.32f), full, t) to (t * 1.7f).coerceAtMost(1f)
        AppOpening.ZOOM -> full.scaled(0.8f + 0.2f * t) to (t * 1.7f).coerceAtMost(1f)
        AppOpening.FADE, AppOpening.SYSTEM -> full to t
        AppOpening.NONE -> full to if (t > 0f) 1f else 0f
    }
}

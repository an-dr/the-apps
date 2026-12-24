package com.quickdrawer.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.quickdrawer.app.AppOpener
import com.quickdrawer.app.StartColours
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.IconShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Draws the sheet an opening app grows out of. It goes over everything else in the window. */
@Composable
fun OpeningLayer(opener: AppOpener, apps: List<AppEntry>) {
    val s = opener.sheet ?: return
    key(s) {
        val ctx = LocalContext.current
        val iconFor = rememberIconProvider(s.look)
        // for a widget: the app it belongs to
        val app = remember { s.app ?: apps.firstOrNull { it.packageName == s.owner?.packageName } }
        val icon = remember { app?.let(iconFor) }
        var known by remember { mutableStateOf(StartColours.plain(ctx)) }
        val colour by animateColorAsState(known, tween(90), label = "sheet")
        val t = remember { Animatable(0f) }
        LaunchedEffect(Unit) { s.owner?.let { o -> withContext(Background.dispatcher) { StartColours.of(ctx, o) }?.let { known = it } } }
        LaunchedEffect(Unit) {
            // most of the way at once: a running app is ready within a few frames
            t.animateTo(1f, tween(300, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)))
            // normally cleared by the window going out of sight; this is for an app that didn't come
            delay(700)
            t.animateTo(0f, tween(220))
            opener.clear(s)
        }
        Canvas(Modifier.fillMaxSize()) {
            val p = t.value
            val full = Rect(Offset.Zero, size)
            val r = lerpRect(s.from, full, p)
            val fromCorner = if (s.app == null) 20.dp.toPx() else s.from.minDimension * if (s.look.iconShape == IconShape.CIRCLE) 0.5f else 0.27f
            val corner = fromCorner + (24.dp.toPx() - fromCorner) * p
            drawRoundRect(colour, r.topLeft, r.size, CornerRadius(corner), alpha = (p * 6f).coerceIn(0f, 1f))
            if (icon != null) {
                // an icon starts as itself; over a widget it comes in as the sheet grows
                val start = if (s.app != null) s.from.minDimension else s.from.minDimension.coerceAtMost(48.dp.toPx())
                val i = start + (96.dp.toPx() - start) * p
                withTransform({ translate(r.center.x - i / 2, r.center.y - i / 2); scale(i / icon.width, i / icon.height, Offset.Zero) }) {
                    drawImage(icon, alpha = if (s.app != null) 1f else (p * 3f).coerceAtMost(1f))
                }
            }
        }
    }
}

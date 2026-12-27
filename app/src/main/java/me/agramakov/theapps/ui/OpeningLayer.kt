package me.agramakov.theapps.ui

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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import me.agramakov.theapps.AppOpener
import me.agramakov.theapps.StartColours
import me.agramakov.theapps.data.AppEntry
import me.agramakov.theapps.data.AppOpening
import me.agramakov.theapps.data.IconShape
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
            // an icon starts as itself; over a widget it comes in as the sheet grows
            val at = s.tile?.at(s.from) ?: s.from
            val start = if (s.app != null) s.from.minDimension else s.from.minDimension.coerceAtMost(48.dp.toPx())
            val corner = s.tile?.corner(at) ?: if (s.app == null) 20.dp.toPx() else s.from.minDimension * if (s.look.iconShape == IconShape.CIRCLE) 0.5f else 0.27f
            openingSheet(s.style, at, corner, t.value, colour, icon, start, s.app != null, s.tile)
        }
    }
}

/** One moment ([p] from 0 to 1) of an app opening; the settings preview draws the same. */
internal fun DrawScope.openingSheet(style: AppOpening, from: Rect, fromCorner: Float, p: Float, colour: Color, icon: ImageBitmap?, iconStart: Float = from.minDimension, iconStays: Boolean = true, tile: StartTile? = null) {
    val iconEnd = size.width * 0.23f
    fun icon(at: Offset, side: Float, alpha: Float) = icon?.let {
        withTransform({ translate(at.x - side / 2, at.y - side / 2); scale(side / it.width, side / it.height, Offset.Zero) }) { drawImage(it, alpha = alpha.coerceIn(0f, 1f)) }
    }
    if (style == AppOpening.REVEAL) {
        val reach = from.minDimension / 2 + (size.getDistanceTo(from.center) - from.minDimension / 2) * p
        drawCircle(colour, reach, from.center, alpha = (p * 6f).coerceIn(0f, 1f))
        clipPath(Path().apply { addOval(Rect(from.center, reach)) }) { icon(size.center, iconEnd, p * 3f) }
        return
    }
    val (r, visible) = openingWindow(style, from, size.width, size.height, p)
    val grows = style == AppOpening.GROW
    // gone once it fills the screen
    val corner = (if (grows) fromCorner + (size.width * 0.06f - fromCorner) * p else size.width * 0.06f) * (1f - p * p * p * p)
    // one with a shape of its own is that shape, growing
    if (grows && tile != null) return growingTile(tile, from, r, corner, p, colour, iconEnd)
    drawRoundRect(colour, r.topLeft, r.size, CornerRadius(corner), alpha = if (grows) (p * 6f).coerceIn(0f, 1f) else visible)
    if (grows) icon(r.center, iconStart + (iconEnd - iconStart) * p, if (iconStays) 1f else p * 3f)
    else icon(r.center, iconEnd * r.width / size.width, visible)
}

/** From [p] to the corner farthest away. */
private fun Size.getDistanceTo(p: Offset) = Offset(maxOf(p.x, width - p.x), maxOf(p.y, height - p.y)).getDistance()

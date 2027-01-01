package dev.an_dr.theapps.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import dev.an_dr.theapps.data.DrawerConfig
import dev.an_dr.theapps.data.PageNameLook
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

/** Where names of pages can be: [bar] is the indicator, [area] what pages move in, [top] where that is free of Android's bars. */
internal data class PageNamePlace(val bar: Rect, val area: Rect, val top: Float, val turn: Turn)

/** The names while pages move or the indicator is used ([told]), and for a moment after. */
@Composable
internal fun PageNamesOverHome(config: DrawerConfig, names: List<String>, count: Int, pager: HomePages, told: Boolean, place: PageNamePlace, shift: (Float) -> Float) {
    val toldNow by rememberUpdatedState(told)
    var shown by remember { mutableStateOf(false) }
    /** Used by its indicator: then every page says which one it is. */
    var byBar by remember { mutableStateOf(false) }
    LaunchedEffect(config.pageNamesStay) {
        snapshotFlow { pager.position to toldNow }.drop(1).collectLatest { (_, told) ->
            if (told) byBar = true
            shown = true
            if (told || pager.currentPageOffsetFraction != 0f) return@collectLatest // a finger has it
            delay(config.pageNamesStay.toLong()); shown = false; delay(200); byBar = false
        }
    }
    // without names the indicator still tells where the finger is on it
    val look = if (config.pageNameLook == PageNameLook.NONE && byBar) PageNameLook.PILL else config.pageNameLook
    val seen = animateFloatAsState(if (shown) 1f else 0f, label = "page names")
    if (look != PageNameLook.NONE && (shown || seen.value > 0f))
        PageNames(look, List(count) { if (config.pageNumbers || byBar) pageName(names, it) else names.getOrElse(it) { "" } }, { pager.position }, { seen.value }, place, shift)
}

/** [shift]: how far a page that is so many pages from the middle is moved. */
@Composable
internal fun PageNames(look: PageNameLook, names: List<String>, position: () -> Float, alpha: () -> Float, place: PageNamePlace, shift: (Float) -> Float, small: Boolean = false) {
    val (b, area, top, turn) = place
    val style = TextStyle(color = Color.White, fontWeight = FontWeight.SemiBold, shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 1f), 6f))
    val clips = look == PageNameLook.STRIP || look == PageNameLook.CORNER
    Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha() }.drawWithContent { if (clips) clipRect(area.left, area.top, area.right, area.bottom) { this@drawWithContent.drawContent() } else drawContent() }) {
        names.forEachIndexed { i, name ->
            if (name.isNotEmpty()) key(i) {
                val away = { i - position() }
                Text(
                    name, style = if (look == PageNameLook.PILL) style.copy(shadow = null) else style, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontSize = when (look) { PageNameLook.STRIP, PageNameLook.CORNER -> 18.sp; PageNameLook.PILL -> 15.sp; else -> 13.sp } * (if (small) 0.6f else 1f),
                    modifier = Modifier.layout { m, c ->
                        val edge = (if (small) 4.dp else 8.dp).toPx()
                        val most = when {
                            look == PageNameLook.INDICATOR && turn == Turn.NONE -> b.width / names.size - 4.dp.toPx()
                            look == PageNameLook.INDICATOR || look == PageNameLook.PILL -> area.width * 0.6f
                            else -> area.width - 4 * edge
                        }
                        val p = m.measure(c.copy(minWidth = 0, minHeight = 0, maxWidth = most.roundToInt().coerceAtLeast(0)))
                        layout(c.maxWidth, c.maxHeight) {
                            val d = away()
                            /** Next to the indicator, [at] so far along it. */
                            fun byBar(at: Float, gap: Float) = if (turn == Turn.NONE) Offset(b.left + at * b.width - p.width / 2, b.center.y - gap - p.height)
                            else Offset(if (turn == Turn.LEFT) b.center.x - gap - p.width else b.center.x + gap, b.bottom - at * b.height - p.height / 2)
                            val at = when (look) {
                                PageNameLook.STRIP -> Offset(area.center.x + d * maxOf(area.width * 0.4f, (if (small) 50.dp else 110.dp).toPx()) - p.width / 2, top)
                                PageNameLook.CORNER -> Offset(area.right - p.width - 2.5f * edge + shift(d), top)
                                PageNameLook.INDICATOR -> byBar((i + 0.5f) / names.size, edge)
                                else -> byBar((position() + 0.5f) / names.size, 2.5f * edge).let {
                                    Offset(it.x.coerceIn(area.left + edge, maxOf(area.left + edge, area.right - p.width - edge)).let { x -> if (turn == Turn.NONE) x else it.x }, if (turn == Turn.NONE) it.y else it.y.coerceIn(edge, maxOf(edge, area.bottom - p.height - edge)))
                                }
                            }
                            p.place(at.x.roundToInt(), at.y.roundToInt())
                        }
                    }.graphicsLayer {
                        val far = abs(away())
                        this.alpha = when (look) {
                            PageNameLook.STRIP -> (1f - 0.6f * far).coerceAtLeast(0f)
                            PageNameLook.INDICATOR -> lerp(1f, 0.6f, far.coerceAtMost(1f))
                            PageNameLook.PILL -> if (position().roundToInt() == i) 1f else 0f
                            else -> 1f
                        }
                        if (look == PageNameLook.STRIP) { scaleX = 1f - 0.2f * far.coerceAtMost(1f); scaleY = scaleX }
                    }.then(if (look == PageNameLook.PILL) Modifier.background(Color(0xE6101820), RoundedCornerShape(50)).padding(horizontal = if (small) 8.dp else 14.dp, vertical = if (small) 3.dp else 6.dp) else Modifier)
                )
            }
        }
    }
}

/** The ways to show names as pictures of themselves: names are short bright lines there. */
@Composable
internal fun PageNameLookRow(chosen: PageNameLook, onChoose: (PageNameLook) -> Unit) =
    PictureRow(PageNameLook.entries, chosen, onChoose, 46.dp) { nameLookPicture(it) }

private fun DrawScope.nameLookPicture(look: PageNameLook) {
    fun line(x: Float, y: Float, w: Dp, alpha: Float, h: Dp = 4.dp) = drawRoundRect(Color.White, Offset(x - w.toPx() / 2, y), Size(w.toPx(), h.toPx()), CornerRadius(h.toPx() / 2), alpha = alpha)
    val w = size.width; val foot = size.height - 4.dp.toPx()
    repeat(3) { line(w * (it + 0.5f) / 3, foot, (w / 3).toDp() - 3.dp, if (it == 1) 0.6f else 0.2f, 3.dp) }
    when (look) {
        PageNameLook.STRIP -> { line(w / 2, 0f, 22.dp, 1f); line(w * 0.06f, 0f, 14.dp, 0.4f); line(w * 0.94f, 0f, 14.dp, 0.4f) }
        PageNameLook.CORNER -> line(w - 11.dp.toPx(), 0f, 22.dp, 1f)
        PageNameLook.PILL -> { line(w / 2, foot - 16.dp.toPx(), 30.dp, 0.25f, 11.dp); line(w / 2, foot - 12.5f.dp.toPx(), 20.dp, 1f) }
        PageNameLook.INDICATOR -> repeat(3) { line(w * (it + 0.5f) / 3, foot - 9.dp.toPx(), 14.dp, if (it == 1) 1f else 0.45f) }
        PageNameLook.NONE -> Unit
    }
}

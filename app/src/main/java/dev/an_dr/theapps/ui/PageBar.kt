package dev.an_dr.theapps.ui

import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import dev.an_dr.theapps.data.DrawerConfig
import kotlin.math.roundToInt
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.an_dr.theapps.data.PageLook
import kotlin.math.abs
import kotlin.math.floor

/** The page a finger is on that is [along] (0 to 1) the indicator. It has to be well past an edge to leave [last]. */
internal fun pageAlong(along: Float, count: Int, last: Int? = null): Int {
    val at = along * count
    if (last != null && at > last - 0.12f && at < last + 1.12f) return last
    return floor(at).toInt().coerceIn(0, count - 1)
}

/** What a page is called; its number if it has no name. */
internal fun pageName(names: List<String>, page: Int) = names.getOrNull(page)?.ifEmpty { null } ?: "Page ${page + 1}"

/**
 * The indicator of the home screen's pages, along all of this canvas: from left to right or, [upwards], from the bottom to
 * the top. [held] from 0 to 1 makes it thicker, for a finger on it.
 */
internal fun DrawScope.pageBar(look: PageLook, count: Int, position: Float, held: Float, upwards: Boolean) {
    val length = if (upwards) size.height else size.width
    val middle = (if (upwards) size.width else size.height) / 2
    fun bar(from: Float, long: Float, thick: Float, alpha: Float) = drawRoundRect(
        Color.White, if (upwards) Offset(middle - thick / 2, length - from - long) else Offset(from, middle - thick / 2),
        if (upwards) Size(thick, long) else Size(long, thick), CornerRadius(thick / 2), alpha = alpha
    )
    val cell = length / count
    val gap = minOf(6.dp.toPx(), cell / 4)
    fun grown(rest: Float, most: Float) = (rest + (most - rest) * held).dp.toPx()
    when (look) {
        PageLook.SEGMENTS -> {
            val thick = grown(5f, 12f)
            repeat(count) { bar(it * cell + gap / 2, cell - gap, thick, 0.35f) }
            bar(position * cell + gap / 2, cell - gap, thick, 0.95f)
        }
        PageLook.LINE -> {
            bar(0f, length, grown(2.5f, 6f), 0.35f)
            bar(position * cell, cell, grown(5f, 12f), 0.95f)
        }
        PageLook.DOTS -> repeat(count) {
            val near = (1f - abs(it - position)).coerceAtLeast(0f)
            val thick = grown(6f, 10f); val long = thick + 12.dp.toPx() * near
            bar((it + 0.5f) * cell - long / 2, long, thick, 0.4f + 0.55f * near)
        }
    }
}

/** The looks as pictures of themselves. */
@Composable
internal fun PageLookRow(chosen: PageLook, onChoose: (PageLook) -> Unit) = PictureRow(PageLook.entries, chosen, onChoose, 14.dp) { pageBar(it, 3, 1f, 0f, false) }

/** One of several, each shown by a picture of it. */
@Composable
internal fun <T : Enum<T>> PictureRow(all: List<T>, chosen: T, onChoose: (T) -> Unit, height: Dp, columns: Int = 3, picture: DrawScope.(T) -> Unit) = Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    all.chunked(columns).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { l ->
                val shape = RoundedCornerShape(14.dp)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).clip(shape).background(Color.White.copy(alpha = 0.06f))
                        .border(if (l == chosen) 2.dp else 1.dp, if (l == chosen) Accent else TextSecondary.copy(alpha = 0.25f), shape)
                        .clickable { onChoose(l) }.semantics { selected = l == chosen }.padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Canvas(Modifier.fillMaxWidth().height(height)) { picture(l) }
                    Text(prettyEnum(l), color = if (l == chosen) TextPrimary else TextSecondary, fontSize = 13.sp, maxLines = 1)
                }
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
internal fun PageNameDialog(page: Int, name: String, onName: (String) -> Unit, onDismiss: () -> Unit) {
    var now by remember { mutableStateOf(name) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = DialogBg, titleContentColor = TextPrimary,
        title = { Text("Name of page ${page + 1}") },
        text = { OutlinedTextField(now, { now = it.take(30) }, singleLine = true, placeholder = { Text("Page ${page + 1}") }, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton({ onName(now.trim()); onDismiss() }) { Text("Save", color = Accent) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = TextSecondary) } }
    )
}

/** The indicator on the home screen. */
@Composable
internal fun PageBarLayer(
    config: DrawerConfig, names: List<String>, pageCount: Int, pager: HomePages, b: Rect, turn: Turn, over: () -> Float,
    barHeld: Boolean, barUsed: Boolean, goTo: (Int) -> Unit
) {
    val upwards = turn != Turn.NONE
    val thick = animateFloatAsState(if (barHeld) 1f else 0f, label = "bar")
    val seen = animateFloatAsState(if (!config.pageBarHides || barUsed) 1f else 0f, label = "bar seen")
    // it goes along with the finger, without composing anything
    Canvas(
        Modifier.offset { IntOffset(b.left.roundToInt(), b.top.roundToInt()) }.size(with(LocalDensity.current) { b.width.toDp() }, with(LocalDensity.current) { b.height.toDp() }).semantics {
            contentDescription = "Pages"
            stateDescription = pageName(names, pager.currentPage)
            progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(pager.currentPage.toFloat(), 0f..(pageCount - 1).toFloat(), (pageCount - 2).coerceAtLeast(0))
            setProgress { to -> goTo(to.roundToInt().coerceIn(0, pageCount - 1)); true }
        }.graphicsLayer { alpha = seen.value * (1f - over()) }
    ) { if (seen.value > 0f) pageBar(config.pageLook, pageCount, pager.position, thick.value, upwards) }
}

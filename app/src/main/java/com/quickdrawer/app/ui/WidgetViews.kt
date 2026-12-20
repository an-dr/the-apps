package com.quickdrawer.app.ui

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import com.quickdrawer.app.Widgets
import com.quickdrawer.app.data.WidgetDef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A group's widgets, side by side: each takes span/4 of the width and `rows` icon rows of height.
 * Long-press a widget for resize/remove. [bounds] receives each widget's area so drawer gestures can skip it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetArea(
    widgets: List<WidgetDef>,
    rowHeight: Dp,
    bounds: MutableMap<Int, Rect>,
    onLongPress: (WidgetDef) -> Unit
) {
    if (widgets.isEmpty()) return
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        val unit = maxWidth / 4
        FlowRow(modifier = Modifier.fillMaxWidth()) {
            widgets.forEach { w ->
                val width = unit * w.span
                val height = rowHeight * w.rows
                Box(
                    Modifier
                        .width(width)
                        .height(height)
                        .padding(4.dp)
                        .onGloballyPositioned { bounds[w.id] = it.boundsInRoot() }
                        .pointerInput(w.id) {
                            // Long-press anywhere on the widget (before the widget sees it) opens its menu
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val long = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                    while (true) {
                                        val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed || (ch.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                                    }
                                    false
                                } ?: true
                                if (long) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongPress(w)
                                    while (true) {
                                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                                        ev.changes.forEach { it.consume() }
                                        if (ev.changes.none { it.pressed }) break
                                    }
                                }
                            }
                        }
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    val info = remember(w.id) { Widgets.info(ctx, w.id) }
                    if (info == null) {
                        Text("Widget unavailable", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.align(Alignment.Center))
                    } else {
                        AndroidView(
                            factory = { c ->
                                Widgets.host(c).createView(c, w.id, info).apply { setPadding(0, 0, 0, 0) }
                            },
                            update = { v -> v.reportSize(width.value, height.value) },
                            modifier = Modifier.fillMaxWidth().height(height)
                        )
                    }
                }
            }
        }
    }
}

private fun AppWidgetHostView.reportSize(wDp: Float, hDp: Float) {
    if (android.os.Build.VERSION.SDK_INT >= 31) {
        updateAppWidgetSize(Bundle(), listOf(SizeF(wDp, hDp)))
    } else {
        @Suppress("DEPRECATION")
        updateAppWidgetSize(null, wDp.toInt(), hDp.toInt(), wDp.toInt(), hDp.toInt())
    }
}

/** Picker of installed widgets, grouped by app, with their preview images. */
@Composable
fun WidgetPicker(onPick: (AppWidgetProviderInfo) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var items by remember { mutableStateOf<List<Triple<AppWidgetProviderInfo, String, ImageBitmap?>>?>(null) }
    LaunchedEffect(Unit) {
        items = withContext(Dispatchers.IO) {
            val dpi = ctx.resources.displayMetrics.densityDpi
            Widgets.providers(ctx).map { p ->
                val preview = runCatching { (p.loadPreviewImage(ctx, dpi) ?: p.loadIcon(ctx, dpi))?.toBitmap(360, 220)?.asImageBitmap() }.getOrNull()
                Triple(p, Widgets.appLabel(ctx, p), preview)
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogBg,
        titleContentColor = TextPrimary,
        title = { Text("Add widget") },
        text = {
            val list = items
            if (list == null) Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
            else LazyColumn(Modifier.heightIn(max = 520.dp)) {
                var lastApp = ""
                list.forEach { (p, app, preview) ->
                    if (app != lastApp) {
                        lastApp = app
                        item(key = "h:${p.provider}") {
                            Text(app, color = Accent, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                        }
                    }
                    item(key = p.provider.flattenToString()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPick(p) }
                                .padding(vertical = 6.dp)
                        ) {
                            Box(Modifier.size(96.dp, 60.dp).clip(RoundedCornerShape(8.dp)).background(SearchBg), contentAlignment = Alignment.Center) {
                                if (preview != null) Image(preview, null, Modifier.fillMaxWidth())
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.loadLabel(ctx.packageManager), color = TextPrimary, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${p.targetCellWidthOr()}×${p.targetCellHeightOr()}", color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Accent) } }
    )
}

private fun AppWidgetProviderInfo.targetCellWidthOr(): Int =
    if (android.os.Build.VERSION.SDK_INT >= 31 && targetCellWidth > 0) targetCellWidth else ((minWidth + 30) / 70).coerceIn(1, 4)

private fun AppWidgetProviderInfo.targetCellHeightOr(): Int =
    if (android.os.Build.VERSION.SDK_INT >= 31 && targetCellHeight > 0) targetCellHeight else ((minHeight + 30) / 70).coerceIn(1, 4)

/** Suggested size in our grid: quarter-width units and icon rows. */
fun AppWidgetProviderInfo.suggestedSpan(): Int = targetCellWidthOr().coerceIn(1, 4)
fun AppWidgetProviderInfo.suggestedRows(): Int = targetCellHeightOr().coerceIn(1, 4)

/** Long-press menu for a widget: width (quarters), height (rows), remove. */
@Composable
fun WidgetMenu(w: WidgetDef, onChange: (WidgetDef) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogBg,
        titleContentColor = TextPrimary,
        title = { Text("Widget") },
        text = {
            Column {
                Text("Width", color = TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1 to "¼", 2 to "½", 3 to "¾", 4 to "Full").forEach { (v, l) ->
                        androidx.compose.material3.FilterChip(selected = w.span == v, onClick = { onChange(w.copy(span = v)) }, label = { Text(l) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Height (rows)", color = TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..4).forEach { v ->
                        androidx.compose.material3.FilterChip(selected = w.rows == v, onClick = { onChange(w.copy(rows = v)) }, label = { Text("$v") })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = Accent) } },
        dismissButton = { TextButton(onClick = onRemove) { Text("Remove", color = androidx.compose.ui.graphics.Color(0xFFF7768E)) } }
    )
}

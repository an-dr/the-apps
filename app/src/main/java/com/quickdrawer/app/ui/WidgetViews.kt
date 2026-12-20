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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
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

/** Fullscreen widget picker: search, apps collapsed with their widgets folded underneath. */
@Composable
fun WidgetPicker(onPick: (AppWidgetProviderInfo) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var groups by remember { mutableStateOf<List<Triple<String, ImageBitmap?, List<AppWidgetProviderInfo>>>?>(null) }
    var query by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(Unit) {
        groups = withContext(Dispatchers.IO) {
            Widgets.providers(ctx).groupBy { it.provider.packageName }.map { (pkg, list) ->
                val icon = runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
                Triple(Widgets.appLabel(ctx, list.first()), icon, list)
            }.sortedBy { it.first.lowercase() }
        }
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        androidx.compose.material3.Surface(color = CardBg.copy(alpha = 1f), modifier = Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    androidx.compose.material3.IconButton(onClick = onDismiss) {
                        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = TextPrimary)
                    }
                    Text("Add widget", color = TextPrimary, fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                }
                androidx.compose.material3.OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search apps or widgets") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                val all = groups
                if (all == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
                } else {
                    val q = query.trim().lowercase()
                    val shown = if (q.isEmpty()) all else all.mapNotNull { (app, icon, list) ->
                        if (app.lowercase().contains(q)) Triple(app, icon, list)
                        else list.filter { it.loadLabel(ctx.packageManager).lowercase().contains(q) }
                            .takeIf { it.isNotEmpty() }?.let { Triple(app, icon, it) }
                    }
                    LazyColumn(Modifier.fillMaxSize()) {
                        shown.forEach { (app, icon, list) ->
                            val open = q.isNotEmpty() || app in expanded
                            item(key = "app:$app") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { expanded = if (app in expanded) expanded - app else expanded + app }
                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    if (icon != null) Image(icon, null, Modifier.size(36.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Text(app, color = TextPrimary, fontSize = 16.sp, modifier = Modifier.weight(1f))
                                    Text("${list.size}", color = TextSecondary, fontSize = 13.sp)
                                    androidx.compose.material3.Icon(
                                        if (open) androidx.compose.material.icons.Icons.Rounded.ExpandLess else androidx.compose.material.icons.Icons.Rounded.ExpandMore,
                                        null, tint = TextSecondary
                                    )
                                }
                            }
                            if (open) items(list, key = { it.provider.flattenToString() }) { p -> WidgetChoice(p) { onPick(p) } }
                        }
                    }
                }
            }
        }
    }
}

/** Compact entry for the app long-press menu: preview, name, size, and where to add it. */
@Composable
fun AppWidgetEntry(p: AppWidgetProviderInfo, onAddToGroup: () -> Unit) {
    val ctx = LocalContext.current
    var preview by remember(p.provider) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(p.provider) {
        preview = withContext(Dispatchers.IO) {
            runCatching {
                val d = p.loadPreviewImage(ctx, ctx.resources.displayMetrics.densityDpi) ?: p.loadIcon(ctx, ctx.resources.displayMetrics.densityDpi)
                val w = d.intrinsicWidth.takeIf { it > 0 } ?: 300
                val h = d.intrinsicHeight.takeIf { it > 0 } ?: 300
                val scale = minOf(1f, 500f / maxOf(w, h))
                d.toBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1)).asImageBitmap()
            }.getOrNull()
        }
    }
    val mgr = android.appwidget.AppWidgetManager.getInstance(ctx)
    val canPin = runCatching { mgr.isRequestPinAppWidgetSupported }.getOrDefault(false)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SearchBg)
            .padding(10.dp)
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 40.dp, max = 110.dp), contentAlignment = Alignment.Center) {
            preview?.let { Image(it, null, contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.heightIn(max = 110.dp)) }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.loadLabel(ctx.packageManager), color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${p.targetCellWidthOr()}×${p.targetCellHeightOr()}", color = TextSecondary, fontSize = 11.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
            androidx.compose.material3.FilledTonalButton(
                onClick = onAddToGroup,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                modifier = Modifier.weight(1f).height(34.dp)
            ) { Text("To group", fontSize = 12.sp, maxLines = 1) }
            if (canPin) androidx.compose.material3.FilledTonalButton(
                // asks the default launcher (e.g. Smart Launcher) to place it on its home screen
                onClick = { runCatching { mgr.requestPinAppWidget(p.provider, null, null) } },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                modifier = Modifier.weight(1f).height(34.dp)
            ) { Text("To home screen", fontSize = 12.sp, maxLines = 1) }
        }
    }
}

/** One widget: its preview at its real proportions, name and size. Preview loads when it scrolls into view. */
@Composable
private fun WidgetChoice(p: AppWidgetProviderInfo, onClick: () -> Unit) {
    val ctx = LocalContext.current
    var preview by remember(p.provider) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(p.provider) {
        preview = withContext(Dispatchers.IO) {
            runCatching {
                val d = p.loadPreviewImage(ctx, ctx.resources.displayMetrics.densityDpi) ?: p.loadIcon(ctx, ctx.resources.displayMetrics.densityDpi)
                val w = d.intrinsicWidth.takeIf { it > 0 } ?: 300
                val h = d.intrinsicHeight.takeIf { it > 0 } ?: 300
                val scale = minOf(1f, 600f / maxOf(w, h))
                d.toBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1)).asImageBitmap()
            }.getOrNull()
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 4.dp, bottom = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SearchBg)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 60.dp, max = 170.dp), contentAlignment = Alignment.Center) {
            preview?.let {
                Image(it, null, contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.heightIn(max = 170.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.loadLabel(ctx.packageManager), color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${p.targetCellWidthOr()}×${p.targetCellHeightOr()}", color = TextSecondary, fontSize = 12.sp)
        }
    }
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

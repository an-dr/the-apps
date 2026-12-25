package com.quickdrawer.app.ui

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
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
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlinx.coroutines.withContext

/** Fullscreen widget picker: search, apps collapsed with their widgets folded underneath. */
@Composable
fun WidgetPicker(ownStyle: com.quickdrawer.app.data.Style? = null, onOwn: ((com.quickdrawer.app.data.OwnKind) -> Unit)? = null, onPick: (AppWidgetProviderInfo) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var groups by remember { mutableStateOf<List<Triple<String, ImageBitmap?, List<AppWidgetProviderInfo>>>?>(null) }
    var query by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(setOf("own")) }
    LaunchedEffect(Unit) {
        groups = withContext(Background.dispatcher) {
            Widgets.providers(ctx).groupBy { it.provider.packageName to it.profile }.map { (from, list) ->
                val icon = Widgets.appIcon(ctx, list.first())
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
                    val kinds = if (onOwn == null) emptyList() else com.quickdrawer.app.data.OwnKind.entries.filter { q.isEmpty() || "the apps ${it.title} ${it.about}".lowercase().contains(q) }
                    LazyColumn(Modifier.fillMaxSize()) {
                        if (kinds.isNotEmpty()) {
                            val open = q.isNotEmpty() || "own" in expanded
                            item(key = "own") { PickerHeader("The Apps", null, kinds.size, open) { expanded = if ("own" in expanded) expanded - "own" else expanded + "own" } }
                            if (open) item(key = "own-widgets") { OwnWidgetChoices(kinds, ownStyle ?: com.quickdrawer.app.data.BuiltInStyles.first()) { onOwn!!(it) } }
                        }
                        shown.forEach { (app, icon, list) ->
                            // two apps can have the same name, so the name can't identify them
                            val id = list.first().let { "${it.provider.packageName}|${it.profile}" }
                            val open = q.isNotEmpty() || id in expanded
                            item(key = "app:$id") {
                                PickerHeader(app, icon, list.size, open) { expanded = if (id in expanded) expanded - id else expanded + id }
                            }
                            if (open) items(list, key = { "${it.provider.flattenToString()}|${it.profile}" }) { p -> WidgetChoice(p) { onPick(p) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerHeader(name: String, icon: ImageBitmap?, count: Int, open: Boolean, onClick: () -> Unit) = Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp)
) {
    if (icon != null) Image(icon, null, Modifier.size(36.dp))
    else androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Widgets, null, tint = Accent, modifier = Modifier.size(36.dp).padding(4.dp))
    Spacer(Modifier.width(12.dp))
    Text(name, color = TextPrimary, fontSize = 16.sp, modifier = Modifier.weight(1f))
    Text("$count", color = TextSecondary, fontSize = 13.sp)
    androidx.compose.material3.Icon(if (open) androidx.compose.material.icons.Icons.Rounded.ExpandLess else androidx.compose.material.icons.Icons.Rounded.ExpandMore, null, tint = TextSecondary)
}

/** Compact entry for the app long-press menu: preview, name, size, and where to add it. */
@Composable
fun AppWidgetEntry(p: AppWidgetProviderInfo, onAddToGroup: () -> Unit) {
    val ctx = LocalContext.current
    val preview = widgetPreview(p)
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
            ) { Text("Add to this group", fontSize = 12.sp, maxLines = 1) }
        }
    }
}

/** The picture an app has for its widget, or the app's icon; null while it loads. */
@Composable
private fun widgetPreview(p: AppWidgetProviderInfo): ImageBitmap? {
    val ctx = LocalContext.current
    var preview by remember(p.provider) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(p.provider) {
        preview = withContext(Background.dispatcher) {
            runCatching {
                val d = p.loadPreviewImage(ctx, ctx.resources.displayMetrics.densityDpi) ?: p.loadIcon(ctx, ctx.resources.displayMetrics.densityDpi)
                val w = d.intrinsicWidth.takeIf { it > 0 } ?: 300
                val h = d.intrinsicHeight.takeIf { it > 0 } ?: 300
                val scale = minOf(1f, 600f / maxOf(w, h))
                d.toBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1)).asImageBitmap()
            }.getOrNull()
        }
    }
    return preview
}

/** The widgets of one app in a window of their own; small ones share a row. A tap picks one. */
@Composable
fun AppWidgetsDialog(app: com.quickdrawer.app.data.AppEntry, icon: ImageBitmap, border: androidx.compose.foundation.BorderStroke?, onPick: (AppWidgetProviderInfo) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val widgets = remember(app.owner) { Widgets.of(ctx, app).sortedBy { it.targetCellWidthOr() * it.targetCellHeightOr() } }
    val appear = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.75f, stiffness = 450f)) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 480.dp)
                .heightIn(max = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.78f).dp)
                .graphicsLayer { val s = 0.88f + 0.12f * appear.value; scaleX = s; scaleY = s; alpha = appear.value.coerceIn(0f, 1f) }
                .then(if (border != null) Modifier.border(border, shape) else Modifier)
                .clip(shape)
                .background(DialogBg)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, bottom = 14.dp)) {
                Image(icon, null, Modifier.size(40.dp))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(app.label, color = TextPrimary, fontSize = 19.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Tap a widget to add it to the home screen", color = TextSecondary, fontSize = 12.sp)
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2), modifier = Modifier.weight(1f, fill = false),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                widgets.forEach { p ->
                    val half = widgets.size > 1 && p.targetCellWidthOr() <= 2
                    item(key = p.provider.flattenToString(), span = { GridItemSpan(if (half) 1 else 2) }) { WidgetChoice(p, Modifier) { onPick(p) } }
                }
            }
        }
    }
}

/** Another app asks to add its widget: what it is, and the decision. */
@Composable
fun PinWidgetSheet(info: AppWidgetProviderInfo, border: androidx.compose.foundation.BorderStroke?, onCancel: () -> Unit, onAdd: () -> Unit) {
    val ctx = LocalContext.current
    PinSheet("Add this widget?", remember(info) { Widgets.appLabel(ctx, info) }, remember(info) { Widgets.appIcon(ctx, info) }, border, onCancel, onAdd) {
        WidgetChoice(info, Modifier, onAdd)
    }
}

/** The same for a shortcut, such as a website or a chat. */
@Composable
fun PinShortcutSheet(shortcut: com.quickdrawer.app.data.AppEntry?, border: androidx.compose.foundation.BorderStroke?, onCancel: () -> Unit, onAdd: () -> Unit) {
    val ctx = LocalContext.current
    val app = remember(shortcut) { runCatching { ctx.packageManager.run { getApplicationLabel(getApplicationInfo(shortcut!!.packageName, 0)).toString() } }.getOrDefault("") }
    PinSheet("Add this shortcut?", app, shortcut?.badge, border, onCancel, onAdd) {
        if (shortcut != null) Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBg).clickable(onClick = onAdd).padding(20.dp)
        ) {
            Image(shortcut.icon, null, Modifier.size(64.dp))
            Spacer(Modifier.height(10.dp))
            Text(shortcut.label, color = TextPrimary, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PinSheet(title: String, app: String, icon: ImageBitmap?, border: androidx.compose.foundation.BorderStroke?, onCancel: () -> Unit, onAdd: () -> Unit, content: @Composable () -> Unit) {
    val still = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(Modifier.fillMaxSize().clickable(still, null, onClick = onCancel).windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.safeDrawing).padding(12.dp), contentAlignment = Alignment.BottomCenter) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier.fillMaxWidth().widthIn(max = 480.dp)
                .then(if (border != null) Modifier.border(border, shape) else Modifier)
                .clip(shape).background(DialogBg).clickable(still, null) {}.padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, bottom = 14.dp)) {
                if (icon != null) { Image(icon, null, Modifier.size(40.dp)); Spacer(Modifier.width(14.dp)) }
                Column {
                    Text(title, color = TextPrimary, fontSize = 19.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Text(app, color = TextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            content()
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onCancel) { Text("Cancel", color = TextSecondary) }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onAdd) { Text("Add to home screen", color = Accent) }
            }
        }
    }
}

/** One widget: its preview at its real proportions, name and size. Preview loads when it scrolls into view. */
@Composable
private fun WidgetChoice(p: AppWidgetProviderInfo, modifier: Modifier = Modifier.padding(start = 20.dp, end = 4.dp, bottom = 10.dp), onClick: () -> Unit) {
    val ctx = LocalContext.current
    val preview = widgetPreview(p)
    Column(
        modifier
            .fillMaxWidth()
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

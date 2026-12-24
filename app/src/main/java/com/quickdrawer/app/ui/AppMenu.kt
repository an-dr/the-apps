package com.quickdrawer.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.Widgets
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.CategoryDef
import com.quickdrawer.app.data.TileShape
import kotlin.math.roundToInt

/** Pixel-launcher-style popup next to the long-pressed icon. */
@Composable
fun AppMenu(
    app: AppEntry,
    icon: ImageBitmap,
    anchor: Rect?,
    categories: List<CategoryDef>,
    currentGroupId: String,
    border: BorderStroke?,
    onMoveTo: ((String) -> Unit)?,
    onEdit: () -> Unit,
    onHide: () -> Unit,
    onSelect: () -> Unit,
    onSplit: (() -> Unit)?,
    onAddWidget: (android.appwidget.AppWidgetProviderInfo) -> Unit = {},
    editMode: Boolean = false,
    onAddToHome: (() -> Unit)? = null,
    /** Shows the app's widgets to put one on the home screen; the entry is left out if it has none. */
    onHomeWidgets: (() -> Unit)? = null,
    onRemoveFromHome: (() -> Unit)? = null,
    /** On the home screen: size and outline of the icon. */
    onResize: (() -> Unit)? = null,
    shape: TileShape? = null,
    onShape: ((TileShape?) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showGroups by remember { mutableStateOf(false) }
    var showWidgets by remember { mutableStateOf(false) }
    val appWidgets = remember(app.owner) { if (app.shortcut != null) emptyList() else Widgets.of(context, app) }
    val run: (() -> Unit) -> Unit = { action -> onDismiss(); action() }

    MenuPopup(app.label, icon, anchor, border, onDismiss) {
        // Android has no way to open a work app next to another one
        if (onSplit != null && app.work == null) MenuItem(Icons.Rounded.VerticalSplit, "Open in split screen") { run(onSplit) }
        if (onAddToHome != null) MenuItem(Icons.Rounded.Home, "Add to home screen") { run(onAddToHome) }
        if (onHomeWidgets != null && appWidgets.isNotEmpty()) MenuItem(Icons.Rounded.Widgets, "Add widget to home screen") { run(onHomeWidgets) }
        if (onShape != null) ShapeRow(shape) { run { onShape(it) } }
        if (onResize != null) MenuItem(Icons.Rounded.OpenInFull, "Resize") { run(onResize) }
        if (onRemoveFromHome != null) MenuItem(Icons.Rounded.Close, "Remove from home screen") { run(onRemoveFromHome) }
        if (editMode && appWidgets.isNotEmpty()) {
            MenuItem(
                Icons.Rounded.Dashboard, "Drawer widgets (${appWidgets.size})",
                trailing = if (showWidgets) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore
            ) { showWidgets = !showWidgets; if (showWidgets) showGroups = false }
            if (showWidgets) {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    appWidgets.forEach { w -> AppWidgetEntry(w) { run { onAddWidget(w) } } }
                }
            }
        }
        if (app.work != null && remember { com.quickdrawer.app.WorkProfile.canPause(context) }) {
            val paused = remember { com.quickdrawer.app.WorkProfile.isPaused(context, app.work) }
            MenuItem(Icons.Rounded.Work, if (paused) "Turn on work apps" else "Pause work apps") {
                run { com.quickdrawer.app.WorkProfile.setPaused(context, app.work, !paused) }
            }
        }
        MenuItem(Icons.Rounded.Info, "App info") { run { openAppInfo(context, app) } }
        // for a shortcut this would remove the whole app behind it
        if (app.shortcut == null) MenuItem(Icons.Rounded.Delete, "Uninstall") { run { uninstall(context, app) } }
        if (editMode) {
            MenuItem(Icons.Rounded.Edit, "Edit name") { run(onEdit) }
            MenuItem(Icons.Rounded.VisibilityOff, "Hide") { run(onHide) }
        }
        if (onMoveTo != null) MenuItem(
            Icons.Rounded.DriveFileMove, "Move to group",
            trailing = if (showGroups) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore
        ) { showGroups = !showGroups; if (showGroups) showWidgets = false }
        if (showGroups && onMoveTo != null) {
            Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                categories.forEach { cat ->
                    val sel = cat.id == currentGroupId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { run { onMoveTo(cat.id) } }
                            .background(if (sel) Accent.copy(alpha = 0.15f) else Color.Transparent)
                            .padding(start = 48.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)
                    ) {
                        Icon(iconForKey(cat.iconKey), null, tint = if (sel) Accent else TextSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(cat.name.ifBlank { "(unnamed)" }, color = if (sel) TextPrimary else TextSecondary, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

/** The frame of a menu: a popup next to [anchor], above it if there is room, with a title. */
@Composable
private fun MenuPopup(title: String, icon: ImageBitmap?, anchor: Rect?, border: BorderStroke?, onDismiss: () -> Unit, items: @Composable () -> Unit) =
    PopupFrame(anchor, border, onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (icon != null) Image(icon, null, Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)))
            if (icon != null) Spacer(Modifier.width(12.dp))
            Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        HorizontalDivider(color = TextSecondary.copy(alpha = 0.15f), modifier = Modifier.padding(vertical = 4.dp))
        items()
    }

/** Android's own small menu; it can't be turned, so with the phone on its side it is one of ours next to [anchor]. */
@Composable
internal fun TurnableMenu(open: Boolean, anchor: Rect?, onDismiss: () -> Unit, items: @Composable () -> Unit) {
    if (LocalQuarter.current == 0) androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = onDismiss, containerColor = DialogBg, shape = RoundedCornerShape(20.dp)) { items() }
    else if (open) PopupFrame(anchor, null, onDismiss, items)
}

/** Next to [anchor] (in the window), and upright however the phone is held. */
@Composable
private fun PopupFrame(anchor: Rect?, border: BorderStroke?, onDismiss: () -> Unit, items: @Composable () -> Unit) {
    val quarter = LocalQuarter.current
    val density = LocalDensity.current
    // turned, the bars are at the sides
    val topInset = if (quarter != 0) 0 else androidx.compose.foundation.layout.WindowInsets.systemBars.getTop(density)
    val bottomInset = if (quarter != 0) 0 else androidx.compose.foundation.layout.WindowInsets.systemBars.getBottom(density)
    val sideInset = if (quarter == 0) 0 else with(density) { 40.dp.roundToPx() }
    var above by remember { mutableStateOf(true) }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 700f)) }

    val margin = with(density) { 12.dp.roundToPx() }
    val gap = with(density) { 8.dp.roundToPx() }
    val provider = remember(anchor, quarter) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                val upright = Upright(quarter, androidx.compose.ui.geometry.Size(windowSize.width.toFloat(), windowSize.height.toFloat()))
                val w = upright.content.width.roundToInt(); val h = upright.content.height.roundToInt()
                val size = if (quarter == 0) popupContentSize else IntSize(popupContentSize.height, popupContentSize.width)
                val a = anchor?.let(upright::toContent) ?: Rect(w / 2f, h / 2f, w / 2f, h / 2f)
                val top = topInset + margin
                val bottom = h - bottomInset - margin
                val x = (a.center.x - size.width / 2f).roundToInt()
                    .coerceIn(margin + sideInset, (w - size.width - margin - sideInset).coerceAtLeast(margin + sideInset))
                val fitsAbove = a.top - gap - size.height >= top
                above = fitsAbove
                val y = (if (fitsAbove) a.top - gap - size.height else a.bottom + gap).roundToInt()
                    .coerceIn(top, (bottom - size.height).coerceAtLeast(top))
                val at = upright.toScreen(Rect(x.toFloat(), y.toFloat(), (x + size.width).toFloat(), (y + size.height).toFloat()))
                return IntOffset(at.left.roundToInt(), at.top.roundToInt())
            }
        }
    }
    // A real popup window: any touch outside (or Back) dismisses it
    Popup(popupPositionProvider = provider, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier
                .turned(quarter)
                .width(260.dp)
                .graphicsLayer {
                    val s = 0.85f + 0.15f * appear.value
                    scaleX = s; scaleY = s; alpha = appear.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0.5f, if (above) 1f else 0f)
                }
                .then(if (border != null) Modifier.border(border, shape) else Modifier)
                .clip(shape)
                .background(DialogBg)
                .heightIn(max = if (quarter == 0) androidx.compose.ui.unit.Dp.Unspecified else 340.dp)
                .verticalScroll(rememberScrollState(), enabled = quarter != 0)
                .padding(vertical = 8.dp)
        ) {
            items()
        }
    }
}

/** Menu of a widget: its own settings, size, app and removal. [onResize] and [onRemove] are null where the layout is locked. */
@Composable
fun WidgetMenu(
    widgetId: Int, anchor: Rect?, border: BorderStroke?, onResize: (() -> Unit)?, onRemove: (() -> Unit)?,
    onStack: (() -> Unit)? = null, onUnstack: (() -> Unit)? = null, onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val info = remember(widgetId) { Widgets.info(context, widgetId) }
    val title = remember(info) { info?.let { "${Widgets.appLabel(context, it)}: ${it.loadLabel(context.packageManager)}" } ?: "Widget unavailable" }
    val icon = remember(info) { info?.let { Widgets.appIcon(context, it) } }
    MenuPopup(title, icon, anchor, border, onDismiss) {
        val run: (() -> Unit) -> Unit = { action -> onDismiss(); action() }
        if (info?.configure != null) MenuItem(Icons.Rounded.Tune, "Widget settings") {
            run { if (!Widgets.configure(context, widgetId)) Toast.makeText(context, "This widget's settings can't be opened", Toast.LENGTH_LONG).show() }
        } else if (info != null) Text(
            "This widget has no settings of its own", color = TextSecondary, fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        if (onResize != null) MenuItem(Icons.Rounded.OpenInFull, "Resize") { run(onResize) }
        if (onStack != null) MenuItem(Icons.Rounded.Layers, "Stack another widget") { run(onStack) }
        if (onUnstack != null) MenuItem(Icons.Rounded.LayersClear, "Take out of the stack") { run(onUnstack) }
        if (info != null) MenuItem(Icons.Rounded.Info, "App info") {
            run {
                runCatching {
                    context.getSystemService(android.content.pm.LauncherApps::class.java)
                        .startAppDetailsActivity(info.provider, info.profile, null, null)
                }
            }
        }
        if (onRemove != null) MenuItem(Icons.Rounded.Delete, "Remove widget") { run(onRemove) }
    }
}

@Composable
private fun MenuItem(icon: ImageVector, text: String, trailing: ImageVector? = null, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Icon(icon, null, tint = TextSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(text, color = TextPrimary, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (trailing != null) Icon(trailing, null, tint = TextSecondary, modifier = Modifier.size(20.dp))
    }
}

private fun openAppInfo(context: Context, app: AppEntry) {
    if (app.work != null) {
        runCatching {
            context.getSystemService(android.content.pm.LauncherApps::class.java)
                .startAppDetailsActivity(android.content.ComponentName(app.packageName, if (app.shortcut != null) app.packageName else app.activityName), app.work, null, null)
        }
        return
    }
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

internal fun uninstall(context: Context, app: AppEntry) {
    try {
        context.startActivity(
            Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null))
                .apply { app.work?.let { putExtra(Intent.EXTRA_USER, it) } }
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
        Toast.makeText(context, "Can't uninstall ${app.label}", Toast.LENGTH_SHORT).show()
    }
}

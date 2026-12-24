package com.quickdrawer.app.ui

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.drawToBitmap
import com.quickdrawer.app.DrawerSlide
import com.quickdrawer.app.HomeDrag
import com.quickdrawer.app.Widgets
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.FolderDef
import com.quickdrawer.app.data.HomeItem
import com.quickdrawer.app.data.HomeLayout
import com.quickdrawer.app.data.HomeLayout.Companion.DOCK
import com.quickdrawer.app.data.TileShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

/** Pixel geometry of the grid and the dock. */
private class HomeGeometry(val grid: Rect, val dock: Rect, val layout: HomeLayout) {
    val cellW = grid.width / layout.cols
    val cellH = grid.height / layout.rows
    val slotW = dock.width / layout.dockSlots

    fun rect(i: HomeItem): Rect =
        if (i.page == DOCK) Rect(Offset(dock.left + i.x * slotW, dock.top), Size(slotW, dock.height))
        else Rect(Offset(grid.left + i.x * cellW, grid.top + i.y * cellH), Size(i.w * cellW, i.h * cellH))

    fun hit(p: Offset, page: Int): HomeItem? =
        layout.items.firstOrNull { (it.page == page || it.page == DOCK) && rect(it).contains(p) }
}

private sealed interface DropTarget {
    data object Remove : DropTarget
    data class Merge(val id: String) : DropTarget
    data class Cell(val page: Int, val x: Int, val y: Int) : DropTarget
}

/** An item in the air: where the finger is, and where on the item it grabbed. */
private data class Drag(val item: HomeItem, val size: Size, val grab: Offset, val at: Offset, val picture: ImageBitmap?,
    /** Folder the app is being taken out of. */
    val folder: String? = null
) {
    val center: Offset get() = at - grab + Offset(size.width / 2, size.height / 2)
}

/**
 * The home screen: pages of apps, folders and widgets, a dock, and the drawer on swipe up.
 *
 * One gesture handler covers the whole screen and works from the grid's geometry. Widgets are real Android views
 * that would otherwise swallow swipes and long-presses that start on them.
 */
@Composable
fun HomeScreen(
    apps: List<AppEntry>,
    config: DrawerConfig,
    layout: HomeLayout,
    onLayout: (HomeLayout) -> Unit,
    homePresses: Int,
    /** Counts up each time the user comes back from an app. */
    returns: Int,
    slide: DrawerSlide,
    onLaunch: (AppEntry, Rect?) -> Unit,
    onNotifications: () -> Unit,
    onSettings: () -> Unit,
    /** The last one is the widget to stack it on, if any. */
    onAddWidget: (AppWidgetProviderInfo, page: Int, stack: String?) -> Unit
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val iconFor = rememberIconProvider(config)
    val folderLook = folderLookFor(config)
    val byKey = remember(apps) { apps.associateBy { it.key() } }
    // an update can rename an app's main activity, so fall back to the package
    val byPackage = remember(apps) { apps.associateBy { it.owner } }
    val appOf: (String) -> AppEntry? = { byKey[it] ?: byPackage[com.quickdrawer.app.data.ownerOf(it)] }

    var screen by remember { mutableStateOf(IntSize.Zero) }
    var drag by remember { mutableStateOf<Drag?>(null) }
    /** Layout as it would be if the finger let go now, shown while dragging or resizing. */
    var preview by remember { mutableStateOf<HomeLayout?>(null) }
    var target by remember { mutableStateOf<DropTarget?>(null) }
    var pressed by remember { mutableStateOf<String?>(null) }
    var resizing by remember { mutableStateOf<String?>(null) }
    var appMenu by remember { mutableStateOf<HomeItem?>(null) }
    var widgetMenu by remember { mutableStateOf<HomeItem?>(null) }
    var folderMenu by remember { mutableStateOf<HomeItem?>(null) }
    var screenMenu by remember { mutableStateOf<Offset?>(null) }
    var openFolder by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }
    /** Widget that gets the next picked one stacked on it. */
    var stackOn by remember { mutableStateOf<String?>(null) }
    /** Stack being swiped, and how far, in widths. */
    var turning by remember { mutableStateOf<String?>(null) }
    val turned = remember { Animatable(0f) }
    /** Where the apps inside enlarged folders are, by "folder/app". */
    val spots = remember { mutableMapOf<String, Rect>() }
    val iconBounds = remember { mutableMapOf<String, Rect>() }
    // leaving for an app and coming back: the whole screen zooms and fades a little
    val zoom = remember { Animatable(1f) }
    val fade = remember { Animatable(1f) }
    var launching by remember { mutableStateOf<String?>(null) }
    /** Item that was just dropped and where, so it glides from the finger into its cell. */
    var landing by remember { mutableStateOf<Pair<String, Offset>?>(null) }
    /** Folder that just took an app in: it bounces. */
    var popped by remember { mutableStateOf<String?>(null) }
    /** Items already seen; others grow in. */
    val known = remember { layout.items.mapTo(HashSet()) { it.id } }
    val widgetViews = remember { mutableMapOf<Int, AppWidgetHostView>() }

    val shown = preview ?: layout
    val pageCount = maxOf(shown.pages, layout.pages) + if (drag != null) 1 else 0
    val currentPageCount by rememberUpdatedState(pageCount)
    val pager = rememberPagerState { currentPageCount }

    val statusTop = WindowInsets.systemBars.getTop(density)
    val navBottom = WindowInsets.systemBars.getBottom(density)
    val removeH = with(density) { 44.dp.toPx() }
    val geo = remember(screen, statusTop, navBottom, shown, config.iconSize) {
        with(density) {
            val side = 12.dp.toPx()
            val dockH = (config.iconSize + 28).dp.toPx()
            val dockBottom = screen.height - navBottom - 8.dp.toPx()
            val dock = Rect(side, dockBottom - dockH, screen.width - side, dockBottom)
            // the strip above the grid holds "Remove" while dragging
            HomeGeometry(Rect(side, statusTop + removeH, screen.width - side, dock.top - 28.dp.toPx()), dock, shown)
        }
    }

    // The gesture handler and drag loop outlive recompositions, and references to the functions below can be kept
    // from an earlier one. So they never use the parameters directly, only these always-current values.
    val geoNow by rememberUpdatedState(geo)
    val layoutNow by rememberUpdatedState(layout)
    val onLayoutNow by rememberUpdatedState(onLayout)
    val onLaunchNow by rememberUpdatedState(onLaunch)
    val appOfNow by rememberUpdatedState(appOf)
    val notificationsNow by rememberUpdatedState(onNotifications)
    val animateNow by rememberUpdatedState(config.inAppAnimations)
    val removeBelow by rememberUpdatedState(statusTop + removeH)
    val iconPx by rememberUpdatedState(with(density) { config.iconSize.dp.toPx() })
    val navNow by rememberUpdatedState(navBottom)

    /** The layout including the dragged item, which isn't part of it yet when it comes from the drawer. */
    fun carrying(d: Drag): HomeLayout = layoutNow.let { l ->
        val base = if (d.folder != null) l.without(d.folder, d.item.appKey) else l
        if (base[d.item.id] != null) base else base.copy(items = base.items + d.item)
    }

    fun commit(l: HomeLayout?) {
        if (l == null) Toast.makeText(ctx, "No room there", Toast.LENGTH_SHORT).show() else onLayoutNow(l.compact())
    }
    fun remove(item: HomeItem) {
        item.widgetIds.forEach { Widgets.delete(ctx, it) }
        commit(layoutNow.remove(item.id))
    }
    fun launchFrom(app: AppEntry, id: String, from: Rect? = iconBounds[id]) {
        onLaunchNow(app, from)
        if (!animateNow) return
        launching = id
        scope.launch { zoom.animateTo(1.1f, tween(260)) }
        scope.launch {
            fade.animateTo(0.25f, tween(220))
            delay(900) // still here: the app didn't open
            launching = null
            launch { zoom.animateTo(1f) }
            fade.animateTo(1f)
        }
    }
    /** The app under the finger in an enlarged folder. */
    fun appAt(item: HomeItem, at: Offset?): Pair<AppEntry, Rect>? = if (at == null || !item.isTile) null else item.folderApps.firstNotNullOfOrNull { k ->
        val app = appOfNow(k)
        val r = app?.let { spots["${item.id}/${it.key()}"] }
        // a bit of room around it counts too
        if (app != null && r != null && r.inflate(r.width * 0.12f).contains(at)) app to r else null
    }
    fun open(item: HomeItem, at: Offset? = null) {
        val inside = if (item.isFolder) appAt(item, at) else null
        if (inside != null) launchFrom(inside.first, item.id, inside.second)
        else if (item.isFolder) openFolder = item.id
        else if (item.isApp) appOfNow(item.appKey)?.let { launchFrom(it, item.id) }
    }

    fun targetFor(d: Drag): DropTarget? {
        if (d.at.y < removeBelow) return DropTarget.Remove
        val c = d.center
        val onDock = c.y >= geoNow.dock.top && !d.item.isWidget
        val page = if (onDock) DOCK else pager.currentPage
        val x = if (onDock) ((c.x - geoNow.dock.left) / geoNow.slotW).toInt().coerceIn(0, layoutNow.dockSlots - 1)
            else ((c.x - d.size.width / 2 - geoNow.grid.left) / geoNow.cellW).roundToInt().coerceIn(0, layoutNow.cols - d.item.w)
        val y = if (onDock) 0 else ((c.y - d.size.height / 2 - geoNow.grid.top) / geoNow.cellH).roundToInt().coerceIn(0, layoutNow.rows - d.item.h)
        if (d.item.isApp) layoutNow.itemAt(page, x, y)?.takeIf { it.id != d.item.id && !it.isWidget }?.let { other ->
            // over the icon itself = folder; beside it = push it aside
            val near = if (other.isTile) geoNow.rect(other).minDimension * 0.35f else iconPx * 0.5f
            if ((geoNow.rect(other).center - c).getDistance() < near) return DropTarget.Merge(other.id)
        }
        // widget on the middle of another widget = stack
        if (d.item.isWidget) geoNow.hit(c, pager.currentPage)?.takeIf { it.id != d.item.id && it.isWidget }?.let { other ->
            val r = geoNow.rect(other)
            if ((r.center - c).getDistance() < r.minDimension * 0.25f) return DropTarget.Merge(other.id)
        }
        return DropTarget.Cell(page, x, y)
    }

    fun drop(d: Drag) {
        landing = d.item.id to d.at - d.grab
        popped = null
        when (val t = targetFor(d)) {
            DropTarget.Remove -> if (d.folder != null) commit(carrying(d).remove(d.item.id)) else remove(d.item)
            // dropped back on its own folder: nothing changes
            is DropTarget.Merge -> if (t.id != d.folder) { popped = t.id; commit(carrying(d).merge(d.item.id, t.id)) }
            is DropTarget.Cell -> commit(carrying(d).move(d.item.id, t.page, t.x, t.y))
            null -> Unit
        }
        drag = null; preview = null; target = null
    }

    // While dragging: items make room once the finger rests, and resting at an edge turns the page
    LaunchedEffect(drag?.item?.id) {
        if (drag == null) return@LaunchedEffect
        var since = SystemClock.uptimeMillis()
        var edgeSince = 0L
        val edge = with(density) { 22.dp.toPx() }
        while (true) {
            withFrameNanos {}
            val d = drag ?: break
            val now = SystemClock.uptimeMillis()
            val dir = if (d.at.x < edge) -1 else if (d.at.x > screen.width - edge) 1 else 0
            if (dir == 0) edgeSince = 0L
            else if (edgeSince == 0L) edgeSince = now
            else if (now - edgeSince > 500 && !pager.isScrollInProgress) {
                edgeSince = now + 300
                val to = pager.currentPage + dir
                if (to in 0 until currentPageCount) scope.launch { pager.animateScrollToPage(to) }
            }
            val t = if (pager.isScrollInProgress) null else targetFor(d)
            if (t != target) {
                target = t; since = now
                if (preview != null) preview = null
                if (t is DropTarget.Merge || t == DropTarget.Remove) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else if (t is DropTarget.Cell && preview == null && now - since > 220) {
                preview = carrying(d).move(d.item.id, t.page, t.x, t.y)
            }
        }
    }

    // An app dragged out of the drawer arrives here
    LaunchedEffect(Unit) {
        snapshotFlow { HomeDrag.state }.collect { s ->
            if (s == null) return@collect
            val size = Size(geoNow.cellW, geoNow.cellH)
            val d = drag?.copy(at = s.at) ?: Drag(
                HomeItem(UUID.randomUUID().toString(), page = FROM_DRAWER, appKey = s.appKey, folderName = s.folderName, folderApps = s.folderApps), size, Offset(size.width / 2, size.height / 2), s.at, null
            )
            when (s.phase) {
                HomeDrag.Phase.MOVING -> drag = d
                HomeDrag.Phase.DROPPED -> { drop(d); HomeDrag.state = null }
                HomeDrag.Phase.CANCELLED -> { drag = null; preview = null; target = null; HomeDrag.state = null }
            }
        }
    }

    LaunchedEffect(returns) {
        launching = null
        if (returns <= 1 || !animateNow) { zoom.snapTo(1f); fade.snapTo(1f); return@LaunchedEffect }
        zoom.snapTo(0.9f); fade.snapTo(0.2f)
        launch { zoom.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 320f)) }
        fade.animateTo(1f, tween(260))
    }

    LaunchedEffect(homePresses) {
        if (homePresses == 0) return@LaunchedEffect
        openFolder = null; resizing = null; appMenu = null; widgetMenu = null; folderMenu = null; screenMenu = null; picking = false
        pager.animateScrollToPage(0)
    }
    // a folder that dissolved (one app left) must not count as open any more
    LaunchedEffect(layout) { if (openFolder != null && layout[openFolder!!]?.isFolder != true) openFolder = null }
    // Back never leaves the home screen
    BackHandler { if (resizing != null) resizing = null else scope.launch { pager.animateScrollToPage(0) } }

    // ---- gestures
    val gestures = Modifier.pointerInput(Unit) {
        val handle = 26.dp.toPx()
        awaitEachGesture {
            // Initial pass: we see touches before the widgets do; consuming one cancels it for them
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val start = down.position

            // the strip at the very bottom belongs to Android's own home and recents gestures
            if (start.y > size.height - navNow) return@awaitEachGesture

            // Follow the finger until it lifts, keeping the events to ourselves. False = the system took the gesture away.
            suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.follow(onMove: (Offset, Offset, Long) -> Unit): Boolean {
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: return false
                    val cancelled = ch.isConsumed
                    ev.changes.forEach { it.consume() }
                    if (!ch.pressed) return !cancelled
                    onMove(ch.position, ch.position - ch.previousPosition, ch.uptimeMillis)
                }
            }

            resizing?.let { id ->
                val item = layoutNow[id]
                if (item != null && item.page == pager.currentPage) {
                    val r = geoNow.rect(item)
                    val right = abs(start.x - r.right) < handle && start.y > r.top - handle && start.y < r.bottom + handle
                    val bottom = abs(start.y - r.bottom) < handle && start.x > r.left - handle && start.x < r.right + handle
                    if (right || bottom) {
                        down.consume()
                        val done = follow { p, _, _ ->
                            val w = if (right) ((p.x - r.left) / geoNow.cellW).roundToInt() else item.w
                            val h = if (bottom) ((p.y - r.top) / geoNow.cellH).roundToInt() else item.h
                            val now = preview?.get(id) ?: item
                            if (w != now.w || h != now.h) layoutNow.resize(id, w, h)?.let {
                                preview = it
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        if (done) preview?.let(onLayoutNow)
                        preview = null
                        return@awaitEachGesture
                    }
                }
                resizing = null
            }

            val hit = geoNow.hit(start, pager.currentPage)
            val scrollsItself = hit != null && hit.isWidget && widgetViews[hit.widgetId]?.scrollsVertically() == true
            if (hit != null && !hit.isWidget) pressed = hit.id
            var moved: Offset? = null
            var lifted = false
            val longPress = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                    if (ch == null || !ch.pressed) { lifted = ch != null && !ch.isConsumed; break }
                    if ((ch.position - start).getDistance() > viewConfiguration.touchSlop) { moved = ch.position - start; break }
                }
            } == null
            pressed = null

            val m = moved
            when {
                lifted -> if (hit != null && !hit.isWidget) open(hit, start)

                // up: the drawer comes with the finger; it can be pushed back before letting go
                // (a list inside a widget keeps its own scrolling)
                m != null && abs(m.y) > abs(m.x) && scrollsItself -> Unit

                m != null && abs(m.y) > abs(m.x) && m.y < 0 -> {
                    val speed = VelocityTracker()
                    val from = start.y + m.y
                    val travel = slide.travel.takeIf { it > 0f } ?: size.height.toFloat()
                    val finished = follow { p, _, t ->
                        speed.addPosition(t, p)
                        slide.drag((from - p.y) / travel)
                    }
                    val v = -speed.calculateVelocity().y
                    val fast = 300.dp.toPx()
                    slide.settle(finished && (v > fast || (slide.shown > 0.22f && v > -fast)), v / travel)
                }

                // down: notifications
                m != null && abs(m.y) > abs(m.x) -> {
                    var opened = false
                    follow { p, _, _ -> if (!opened && p.y - start.y > 24.dp.toPx()) { opened = true; notificationsNow() } }
                }

                // sideways on a stack of widgets: the next or previous one
                m != null && hit != null && hit.stack.size > 1 -> {
                    val speed = VelocityTracker()
                    val width = geoNow.rect(hit).width
                    var dx = m.x
                    turning = hit.id
                    val finished = follow { p, d, t ->
                        speed.addPosition(t, p); dx += d.x
                        scope.launch { turned.snapTo((dx / width).coerceIn(-1f, 1f)) }
                    }
                    val v = speed.calculateVelocity().x
                    val fast = 350.dp.toPx()
                    val step = when {
                        !finished -> 0
                        v < -fast || (dx < -width * 0.35f && v < fast) -> 1
                        v > fast || (dx > width * 0.35f && v > -fast) -> -1
                        else -> 0
                    }
                    scope.launch {
                        turned.animateTo(-step.toFloat(), spring(stiffness = 600f))
                        if (step != 0) onLayoutNow(layoutNow.turnStack(hit.id, step))
                        turned.snapTo(0f)
                        turning = null
                    }
                }

                m != null -> {
                    val from = pager.currentPage
                    val speed = VelocityTracker()
                    pager.dispatchRawDelta(-m.x)
                    var dx = m.x
                    follow { p, d, t -> speed.addPosition(t, p); dx += d.x; pager.dispatchRawDelta(-d.x) }
                    val v = speed.calculateVelocity().x
                    val fast = 350.dp.toPx()
                    val to = when {
                        v < -fast || (dx < -size.width * 0.35f && v < fast) -> from + 1
                        v > fast || (dx > size.width * 0.35f && v > -fast) -> from - 1
                        else -> from
                    }.coerceIn(0, currentPageCount - 1)
                    scope.launch { pager.animateScrollToPage(to, animationSpec = spring(stiffness = 500f)) }
                }

                longPress -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (hit == null) {
                        screenMenu = start
                        follow { _, _, _ -> }
                        return@awaitEachGesture
                    }
                    if (hit.isApp) appMenu = hit
                    if (hit.isWidget) widgetMenu = hit
                    val locked = layoutNow.locked
                    val finished = follow { p, _, _ ->
                        val d = drag
                        if (d != null) drag = d.copy(at = p)
                        else if (!locked && (p - start).getDistance() > 12.dp.toPx()) {
                            appMenu = null; widgetMenu = null
                            val r = geoNow.rect(hit)
                            // widgets are carried as a picture; some can't be drawn that way and travel as a plain block
                            val picture = if (!hit.isWidget) null else widgetViews[hit.widgetId]?.let { v -> runCatching { v.drawToBitmap().asImageBitmap() }.getOrNull() }
                            // between dock and grid the cell size differs, so carry apps at the grid's
                            val size = if (hit.isWidget || hit.isTile) r.size else Size(geoNow.cellW, geoNow.cellH)
                            val grab = if (hit.isWidget || hit.isTile) start - r.topLeft else Offset(size.width / 2, size.height / 2) + (start - r.center)
                            drag = Drag(hit, size, grab, p, picture)
                        }
                    }
                    val d = drag
                    if (!finished) { drag = null; preview = null; target = null }
                    else if (d != null) drop(d)
                    else if (!locked && hit.isWidget) resizing = hit.id
                    else if (hit.isFolder) folderMenu = hit
                }
            }
        }
    }

    // ---- drawing
    val label = TextStyle(
        color = Color.White, fontSize = config.labelSize.sp, lineHeight = (config.labelSize + 2).sp, textAlign = TextAlign.Center,
        shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 1f), 5f)
    )

    val face: @Composable (HomeItem, Boolean, Boolean) -> Unit = { item, named, merging ->
        val name = if (item.isFolder) item.folderName else appOf(item.appKey)?.label.orEmpty()
        val scale by animateFloatAsState(
            when {
                launching == item.id -> 1.3f
                merging -> 1.18f
                pressed == item.id -> 0.88f
                else -> 1f
            },
            spring(dampingRatio = 0.55f, stiffness = 700f), label = "press"
        )
        val bounce = remember { Animatable(1f) }
        LaunchedEffect(popped) { if (popped == item.id && config.inAppAnimations) { bounce.snapTo(1.25f); bounce.animateTo(1f, spring(0.4f, 420f)) } }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp)
        ) {
            val place = Modifier
                .onGloballyPositioned { iconBounds[item.id] = it.boundsInWindow() }
                .graphicsLayer { scaleX = scale * bounce.value; scaleY = scaleX }
            val icon = place.size(config.iconSize.dp)
            val app = if (item.isApp) appOf(item.appKey) else null
            val inside = item.folderApps.mapNotNull(appOf)
            when {
                item.isTile && item.isFolder -> Box(Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 4.dp)) {
                    FolderTile(inside, item.shape, config, folderLook, iconFor, { a -> Modifier.onGloballyPositioned { spots["${item.id}/${a.key()}"] = it.boundsInWindow() } }, place)
                }
                item.isTile && app != null -> Box(Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 4.dp)) {
                    AppTile(app, item.shape, config, iconFor(app), place)
                }
                item.isFolder -> FolderIcon(inside, config.iconSize.dp, iconFor, null, if (item.shape == null) folderLook else folderLook.copy(shape = tileShape(item.shape, config, config.iconSize.dp)), icon)
                app != null && item.shape != null -> AppTile(app, item.shape, config, iconFor(app), icon)
                app != null -> Image(iconFor(app), null, icon)
                // still loading, or the app is unavailable right now
                else -> Box(icon.clip(CircleShape).background(Color.White.copy(alpha = 0.12f)))
            }
            if (named) {
                Spacer(Modifier.height(5.dp))
                Text(name, style = label, maxLines = config.labelLines, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    val placed: @Composable (HomeItem) -> Unit = { item ->
        val r = geo.rect(item)
        val landed = landing?.takeIf { it.first == item.id }
        val at = remember { Animatable(landed?.second ?: r.topLeft, Offset.VectorConverter) }
        LaunchedEffect(r.topLeft, landed) {
            if (landed != null) { at.snapTo(landed.second); landing = null }
            if (config.inAppAnimations) at.animateTo(r.topLeft, spring(dampingRatio = 0.78f, stiffness = 420f)) else at.snapTo(r.topLeft)
        }
        val grow = remember { Animatable(if (item.id in known || landed != null || !config.inAppAnimations) 1f else 0.3f) }
        LaunchedEffect(Unit) { known += item.id; grow.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 420f)) }
        val w = with(density) { r.width.toDp() }
        val h = with(density) { r.height.toDp() }
        Box(
            Modifier
                .offset { IntOffset(at.value.x.roundToInt(), at.value.y.roundToInt()) }
                .size(w, h)
                .graphicsLayer { alpha = if (drag?.item?.id == item.id) 0f else 1f; scaleX = grow.value; scaleY = grow.value }
                .then(
                    if (item.isWidget) Modifier else Modifier.semantics(mergeDescendants = true) {
                        contentDescription = if (item.isFolder) "Folder ${item.folderName}" else appOf(item.appKey)?.label ?: "App"
                        role = Role.Button
                        onClick { open(item); true }
                    }
                )
        ) {
            if (item.isWidget) Box(Modifier.fillMaxSize().padding(4.dp).clip(RoundedCornerShape(20.dp))) {
                val view: @Composable (Int) -> Unit = { id -> WidgetView(id, w - 8.dp, h - 8.dp, refresh = apps) { widgetViews[id] = it } }
                if (item.stack.size > 1) WidgetStack(item.stack, item.widgetId, { if (turning == item.id) turned.value else 0f }, widget = view)
                else view(item.widgetId)
            } else face(item, layout.showLabels && item.page != DOCK, (target as? DropTarget.Merge)?.id == item.id)
        }
    }

    Box(Modifier.fillMaxSize().onSizeChanged { screen = it }) {
        if (screen != IntSize.Zero) Box(Modifier.fillMaxSize().then(gestures)) {
          Box(
              Modifier.fillMaxSize().graphicsLayer {
                  val l = slide.level
                  scaleX = zoom.value * (1f - 0.07f * l); scaleY = scaleX
                  // out of the way by the time the drawer is two thirds up; fading is free, blurring all this isn't
                  alpha = fade.value * (1f - 1.5f * l).coerceAtLeast(0f)
              }
          ) {
            HorizontalPager(pager, userScrollEnabled = false, beyondViewportPageCount = 2, modifier = Modifier.fillMaxSize()) { page ->
                Box(Modifier.fillMaxSize().graphicsLayer {
                    // pages shrink and fade a little as they leave
                    val away = if (config.inAppAnimations) abs(pager.currentPage - page + pager.currentPageOffsetFraction).coerceIn(0f, 1f) else 0f
                    scaleX = 1f - 0.12f * away; scaleY = scaleX; alpha = 1f - 0.5f * away
                }) {
                    // where the item will land
                    val t = target
                    val d = drag
                    if (d != null && t is DropTarget.Cell && t.page == page) Landing(geo.rect(d.item.copy(page = page, x = t.x, y = t.y)))
                    shown.items.filter { it.page == page }.forEach { key(it.id) { placed(it) } }
                    if (page == 0 && layout.items.none { it.page >= 0 } && drag == null) Text(
                        "Swipe up for your apps, then hold and drag one here\nHold an empty spot to add widgets",
                        style = label.copy(fontSize = 15.sp, lineHeight = 22.sp), modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
            if (pageCount > 1) Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.align(Alignment.TopCenter).offset { IntOffset(0, (geo.dock.top - 17.dp.toPx()).roundToInt()) }
            ) {
                repeat(pageCount) {
                    val here = it == pager.currentPage
                    val dot by animateFloatAsState(if (here) 1f else 0f, spring(stiffness = 500f), label = "dot")
                    Box(Modifier.size((6 + 12 * dot).dp, 6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.4f + 0.55f * dot)))
                }
            }
            (target as? DropTarget.Cell)?.takeIf { it.page == DOCK }?.let { t ->
                drag?.let { Landing(geo.rect(it.item.copy(page = DOCK, x = t.x, y = 0))) }
            }
            shown.items.filter { it.page == DOCK }.forEach { key(it.id) { placed(it) } }

            // resize frame around a widget
            shown.items.firstOrNull { it.id == resizing && it.page == pager.currentPage }?.let { ResizeFrame(geo.rect(it)) }

          }
            if (drag != null) Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, statusTop + 2.dp.roundToPx()) }
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (target == DropTarget.Remove) RemoveRed else Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 18.dp, vertical = 9.dp)
            ) {
                Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (drag?.item?.page == FROM_DRAWER && drag?.folder == null) "Cancel" else "Remove", color = Color.White, fontSize = 14.sp)
            }

            drag?.let { d ->
                val lift = remember(d.item.id) { Animatable(1f) }
                LaunchedEffect(d.item.id) { lift.animateTo(1.12f, spring(dampingRatio = 0.5f, stiffness = 500f)) }
                val sz = with(density) { androidx.compose.ui.unit.DpSize(d.size.width.toDp(), d.size.height.toDp()) }
                Box(
                    Modifier
                        .offset { (d.at - d.grab).let { IntOffset(it.x.roundToInt(), it.y.roundToInt()) } }
                        .size(sz)
                        .graphicsLayer { scaleX = lift.value; scaleY = scaleX; alpha = 0.92f }
                ) {
                    if (!d.item.isWidget) face(d.item, false, false)
                    else if (d.picture != null) Image(d.picture, null, Modifier.fillMaxSize().padding(4.dp).clip(RoundedCornerShape(20.dp)))
                    else Box(Modifier.fillMaxSize().padding(4.dp).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.3f)))
                }
            }
        }

        // ---- menus, folder, dialogs
        appMenu?.let { item ->
            val app = appOf(item.appKey)
            if (app == null) HomePopup(geo.rect(item).center, { appMenu = null }) {
                HomeMenuItem(Icons.Rounded.Close, "Remove from home screen") { appMenu = null; remove(item) }
            } else AppMenu(
                app = app, icon = iconFor(app), anchor = iconBounds[item.id], categories = emptyList(), currentGroupId = "",
                border = drawerBorderFor(config), onMoveTo = null, onEdit = {}, onHide = {}, onSelect = {}, onSplit = null,
                onRemoveFromHome = if (layout.locked) null else { { remove(item) } },
                onResize = if (layout.locked || item.page == DOCK) null else { { resizing = item.id } },
                shape = item.shape, onShape = if (layout.locked) null else { { onLayout(layout.replace(item.copy(shape = it))) } },
                onDismiss = { appMenu = null }
            )
        }
        widgetMenu?.let { item ->
            WidgetMenu(
                item.widgetId, geo.rect(item), drawerBorderFor(config),
                // letting go after the long press already showed the frame; closing the menu uncovers it
                onResize = if (layout.locked) null else { { resizing = item.id } },
                onRemove = if (layout.locked) null else { {
                    resizing = null
                    Widgets.delete(ctx, item.widgetId)
                    onLayout(layout.dropFront(item.id).compact())
                } },
                onStack = if (layout.locked) null else { { resizing = null; stackOn = item.id; picking = true } },
                onUnstack = if (layout.locked || item.stack.size < 2) null else { { resizing = null; onLayout(layout.unstack(item.id, "w${item.widgetId}-${UUID.randomUUID()}")) } },
                onDismiss = { widgetMenu = null }
            )
        }
        folderMenu?.let { item ->
            HomePopup(geo.rect(item).center, { folderMenu = null }) {
                HomeMenuItem(Icons.Rounded.FolderOpen, "Open folder") { folderMenu = null; openFolder = item.id }
                if (!layout.locked) {
                    ShapeRow(item.shape) { folderMenu = null; onLayout(layout.replace(item.copy(shape = it))) }
                    if (item.page != DOCK) HomeMenuItem(Icons.Rounded.OpenInFull, "Resize") { folderMenu = null; resizing = item.id }
                    HomeMenuItem(Icons.Rounded.Close, "Remove from home screen") { folderMenu = null; remove(item) }
                }
            }
        }
        screenMenu?.let { at ->
            HomePopup(at, { screenMenu = null }) {
                if (!layout.locked) HomeMenuItem(Icons.Rounded.Widgets, "Add widget") { screenMenu = null; picking = true }
                HomeMenuItem(Icons.Rounded.Wallpaper, "Wallpaper") {
                    screenMenu = null
                    runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")) }
                }
                HomeMenuItem(Icons.Rounded.Settings, "Home settings") { screenMenu = null; onSettings() }
            }
        }
        if (picking) WidgetPicker(onPick = { picking = false; onAddWidget(it, pager.currentPage, stackOn); stackOn = null }, onDismiss = { picking = false; stackOn = null })
        layout.items.firstOrNull { it.id == openFolder && it.isFolder }?.let { f ->
            FolderDialog(
                folder = FolderItem(FolderDef(f.id, f.folderName, "", f.folderApps), f.folderApps.mapNotNull(appOf)),
                iconFor = iconFor, iconFilter = null, iconShape = RectangleShape, look = folderLook,
                onLaunch = { openFolder = null; launchFrom(it, f.id) },
                onRemoveApp = { app ->
                    // the stored key can differ from the app's current one after an update
                    val key = f.folderApps.firstOrNull { appOf(it)?.key() == app.key() }
                    if (key != null && !layout.locked) onLayout(layout.takeOut(f.id, key, UUID.randomUUID().toString()))
                },
                dragOut = if (layout.locked) null else FolderDragOut(
                    possible = { true },
                    start = { app, at ->
                        val key = f.folderApps.firstOrNull { appOfNow(it)?.key() == app.key() }
                        val size = Size(geoNow.cellW, geoNow.cellH)
                        if (key != null) drag = Drag(HomeItem(UUID.randomUUID().toString(), page = FROM_DRAWER, appKey = key), size, Offset(size.width / 2, size.height / 2), at, null, folder = f.id)
                    },
                    move = { at -> drag = drag?.copy(at = at) },
                    end = { dropped ->
                        val d = drag
                        openFolder = null
                        if (dropped && d != null) drop(d) else { drag = null; preview = null; target = null }
                    }
                ),
                onRename = { onLayoutNow(layoutNow.replace(f.copy(folderName = it))) },
                origin = iconBounds[f.id], border = drawerBorderFor(config), anchored = config.folderAnchored,
                tileCornerFraction = when (f.shape) {
                    TileShape.CIRCLE -> 0.5f; TileShape.ROUNDED -> 0.26f; TileShape.SQUARE -> 0.07f; null -> folderLook.cornerFraction
                },
                starts = if (f.isTile) f.folderApps.mapNotNull(appOf).mapNotNull { a -> spots["${f.id}/${a.key()}"]?.let { a.key() to it } }.toMap() else emptyMap(),
                icons = FolderIconsStyle(config.iconSize.dp, config.labelSize, config.labelLines, config.folderColumns, config.showAppNames),
                onDismiss = { openFolder = null }
            )
        }
    }
}

/** Page of an app that is still in the air from the drawer; never shown or saved. */
private const val FROM_DRAWER = -2

private val RemoveRed = Color(0xFFD9485F)

@Composable
private fun Landing(r: Rect) {
    val d = LocalDensity.current
    Box(
        Modifier
            .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
            .size(with(d) { r.width.toDp() }, with(d) { r.height.toDp() })
            .padding(4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.5.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
    )
}

/** Outline with grips on the right and bottom edges; dragging them is handled by the screen's gesture code. */
@Composable
private fun ResizeFrame(r: Rect) {
    val d = LocalDensity.current
    Box(
        Modifier
            .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
            .size(with(d) { r.width.toDp() }, with(d) { r.height.toDp() })
            .border(2.dp, Accent, RoundedCornerShape(22.dp))
    ) {
        val grip = Modifier.clip(CircleShape).background(Accent)
        Box(Modifier.align(Alignment.CenterEnd).offset(x = 4.dp).then(grip).size(8.dp, 28.dp))
        Box(Modifier.align(Alignment.BottomCenter).offset(y = 4.dp).then(grip).size(28.dp, 8.dp))
        Box(Modifier.align(Alignment.BottomEnd).offset(x = 5.dp, y = 5.dp).then(grip).size(20.dp).border(2.dp, Color.White, CircleShape))
    }
}

@Composable
private fun HomePopup(at: Offset, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.offset { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }.size(1.dp)) {
        DropdownMenu(expanded = true, onDismissRequest = onDismiss, containerColor = DialogBg, shape = RoundedCornerShape(20.dp)) { content() }
    }
}

@Composable
private fun HomeMenuItem(icon: ImageVector, text: String, onClick: () -> Unit) = DropdownMenuItem(
    text = { Text(text, color = TextPrimary, fontSize = 15.sp) },
    leadingIcon = { Icon(icon, null, tint = TextSecondary, modifier = Modifier.size(20.dp)) },
    onClick = onClick
)

/** True if this view or anything in it is a list that can scroll up or down. */
private fun View.scrollsVertically(): Boolean =
    canScrollVertically(1) || canScrollVertically(-1) ||
        (this is ViewGroup && (0 until childCount).any { getChildAt(it).scrollsVertically() })

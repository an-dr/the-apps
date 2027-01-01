package dev.an_dr.theapps.ui

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.horizontalScrollAxisRange
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.mutableIntStateOf
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewCarousel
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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.Canvas
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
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
import dev.an_dr.theapps.DrawerSlide
import dev.an_dr.theapps.HomeDrag
import dev.an_dr.theapps.Landing
import dev.an_dr.theapps.opening
import dev.an_dr.theapps.Widgets
import dev.an_dr.theapps.data.AppEntry
import dev.an_dr.theapps.data.DrawerConfig
import dev.an_dr.theapps.data.FolderDef
import dev.an_dr.theapps.data.HomeItem
import dev.an_dr.theapps.data.HomeLayout
import dev.an_dr.theapps.data.HomeLayout.Companion.DOCK
import dev.an_dr.theapps.data.BuiltInStyles
import dev.an_dr.theapps.data.StyleStore
import dev.an_dr.theapps.data.StyleUse
import dev.an_dr.theapps.data.TileShape
import dev.an_dr.theapps.data.openFolder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pixel geometry of the grid and the dock. Both are laid out for portrait, and in landscape keep the place they have
 * on the phone: [held] knows where that is on the screen.
 */
private class HomeGeometry(private val upGrid: Rect, private val upDock: Rect, val layout: HomeLayout, val held: Held, /** Size of an icon. */ icon: Float, /** Room around a widget. */ private val gap: Float) {
    private val col = upGrid.width / layout.cols
    private val row = upGrid.height / layout.rows
    private val slot = upDock.width / layout.dockSlots
    val grid = held.now(upGrid)
    val cell = held.swap(Size(col, row))

    fun rect(i: HomeItem): Rect = held.now(
        if (i.page == DOCK) Rect(Offset(upDock.left + i.x * slot, upDock.top), Size(slot, upDock.height))
        else Rect(Offset(upGrid.left + i.x * col, upGrid.top + i.y * row), Size(i.w * col, i.h * row))
    )

    // The outermost icons don't fill their cells. Widgets end where those do, whatever is left of the cell.
    private val inset = minOf((col - icon) / 2 - gap, col * 0.45f).coerceAtLeast(0f)
    /** What a widget takes of its [rect], with the room around it. */
    fun box(i: HomeItem): Rect = if (i.page == DOCK) rect(i) else held.now(held.portrait(rect(i)).let {
        Rect(maxOf(it.left, upGrid.left + inset), it.top, minOf(it.right, upGrid.right - inset), it.bottom)
    })

    /** The page indicator, between grid and dock: in line with the outermost icons of the dock. */
    private val upBar = ((slot - icon) / 2).coerceAtLeast(0f).let { Rect(upDock.left + it, upDock.top - 7 * gap, upDock.right - it, upDock.top) }
    val bar = held.now(upBar)
    /** How far along the indicator, from 0 to 1: from the left, or from the bottom with the phone on its side. */
    fun alongBar(p: Offset) = (if (held.turn == Turn.NONE) (p.x - bar.left) / bar.width else (bar.bottom - p.y) / bar.height).coerceIn(0f, 1f)
    /** A little more than what is seen of it. */
    fun onBar(p: Offset) = held.portrait(p).y.let { it > upBar.top - 1.5f * gap && it < upBar.bottom + 2 * gap }

    fun hit(p: Offset, page: Int): HomeItem? =
        layout.items.firstOrNull { (it.page == page || it.page == DOCK) && rect(it).contains(p) }

    /** Over the strip above the grid. */
    fun removes(p: Offset) = held.portrait(p).y < upGrid.top
    fun onDock(p: Offset) = held.portrait(p).y >= upDock.top
    fun slotAt(p: Offset) = ((held.portrait(p).x - upDock.left) / slot).toInt().coerceIn(0, layout.dockSlots - 1)
    /** The cell where something at [r] starts. */
    fun cellAt(r: Rect): Pair<Int, Int> = held.portrait(r).let { ((it.left - upGrid.left) / col).roundToInt() to ((it.top - upGrid.top) / row).roundToInt() }
    /** The cells [r] covers: x, y, width, height. */
    fun cells(r: Rect): List<Int> = held.portrait(r).let {
        val (x, y) = cellAt(r)
        listOf(x, y, ((it.right - upGrid.left) / col).roundToInt() - x, ((it.bottom - upGrid.top) / row).roundToInt() - y)
    }
}

/**
 * Margin of a grid as wide as the screen ([width]) whose outermost icons are right above those of the dock. It can be
 * below zero, as icons don't fill their cells. The cells stay at least [least] wide.
 */
internal fun marginLikeDock(width: Float, cols: Int, dockMargin: Float, slots: Int, least: Float): Float {
    val first = dockMargin + (width - 2 * dockMargin) / slots / 2
    val same = (first - width / cols / 2) / (1 - 1f / cols)
    return minOf(same, maxOf(dockMargin, (width - cols * least) / 2))
}

/**
 * With the phone on its side, the status bar is over one long edge of the layout. Returns the margin there and the one
 * across from it, which is as large if [need] pixels remain for the dock.
 */
internal fun marginsTurned(width: Float, side: Float, status: Float, need: Float): Pair<Float, Float> {
    if (status <= side) return side to side
    return status to (width - status - need).coerceIn(side / 3, status)
}

/** Blur behind icons while the drawer comes up. It is gone early: the drawer brings its own, and two of them at once are the most expensive thing there is. */
private fun behindDrawer(level: Float) = (1f - 3f * level).coerceAtLeast(0f)

/** What the bars at the top and bottom take in portrait. In landscape they are elsewhere, but nothing may move. */
private object UprightBars { var top = -1; var bottom = -1 }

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

/** Lets the activity ask where an app's icon is, without waiting for a frame. */
class HomeIcons {
    internal var find: (android.content.ComponentName, android.os.UserHandle, Int?) -> Landing? = { _, _, _ -> null }
    internal var onLanded: () -> Unit = {}

    /** The tile of the app that is being opened, if it has a shape of its own. */
    var start: StartTile? = null
        internal set

    /**
     * What the closing [app] should shrink into; the home screen hides it until [landed]. Null if nothing is in view.
     * [widget]: the one the app was opened from, if it was.
     */
    fun closing(app: android.content.ComponentName, user: android.os.UserHandle, widget: Int? = null): Landing? = find(app, user, widget)
    fun landed() = onLanded()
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
    onAddWidget: (AppWidgetProviderInfo, page: Int, stack: String?) -> Unit,
    icons: HomeIcons = remember { HomeIcons() }
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val iconFor = rememberIconProvider(config)
    val folderLook = folderLookFor(config)
    val byKey = remember(apps) { apps.associateBy { it.key() } }
    // an update can rename an app's main activity, so fall back to the package
    val byPackage = remember(apps) { apps.filter { it.shortcut == null }.associateBy { it.owner } }
    val appOf: (String) -> AppEntry? = { byKey[it] ?: if (dev.an_dr.theapps.data.isShortcut(it)) null else byPackage[dev.an_dr.theapps.data.ownerOf(it)] }

    var measured by remember { mutableStateOf(IntSize.Zero) }
    val turn = rememberTurn()
    // when the phone was just turned, the new size isn't measured yet
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val screen by rememberUpdatedState(if (turn == Turn.NONE || wide == measured.width > measured.height) measured else IntSize(measured.height, measured.width))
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
    /** It was let go and is on its way to the next (1) or previous (-1) widget. */
    var turnTo by remember { mutableIntStateOf(0) }
    val iconBounds = remember { mutableMapOf<String, Spot>() }
    /** Where in its cells each icon is. Unlike [iconBounds] this knows nothing of zooming, swiping or gliding. */
    val iconInCells = remember { mutableMapOf<String, Rect>() }
    /** The pictures enlarged or reshaped icons are drawn from. */
    val tileIcons = remember { mutableMapOf<String, ImageBitmap>() }
    // leaving for an app and coming back: the whole screen zooms and fades a little
    val zoom = remember { Animatable(1f) }
    val fade = remember { Animatable(1f) }
    var launching by remember { mutableStateOf<String?>(null) }
    /** Item the last app was opened from. */
    var openedFrom by remember { mutableStateOf<String?>(null) }
    /** Item an app is shrinking into right now. */
    var closingInto by remember { mutableStateOf<String?>(null) }
    // The icon that an app has just closed into: it lands without blur, which then fades in
    var clearing by remember { mutableStateOf<String?>(null) }
    var cleared by remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    LaunchedEffect(clearing) {
        if (clearing == null) return@LaunchedEffect
        androidx.compose.animation.core.animate(0f, 1f, animationSpec = tween(280)) { v, _ -> cleared = v }
        clearing = null
    }
    /** The home screen must be in its resting place when it comes into view: an app is shrinking into it. */
    var settled by remember { mutableStateOf(false) }
    /** App that was just dropped and where, for a folder taking it in. */
    var dropped by remember { mutableStateOf<Pair<String, Rect>?>(null) }
    /** Folders being made or coming apart. */
    var morphs by remember { mutableStateOf(emptyList<FolderMorph>()) }
    /** Edges of the item being resized, exactly under the finger. */
    var pulled by remember { mutableStateOf<Rect?>(null) }
    /** One of our own widgets being set up. */
    var settingUp by remember { mutableStateOf<Int?>(null) }
    /** Widget of another app whose blur is being set. */
    var blurring by remember { mutableStateOf<Int?>(null) }
    var widgetsOf by remember { mutableStateOf<AppEntry?>(null) }
    /** Item that was just dropped and where, so it glides from the finger into its cell. */
    var landing by remember { mutableStateOf<Pair<String, Offset>?>(null) }
    /** Folder that just took an app in: it bounces. */
    var popped by remember { mutableStateOf<String?>(null) }
    /** Items already seen; others grow in. */
    val known = remember { layout.items.mapTo(HashSet()) { it.id } }
    val widgetViews = remember { mutableMapOf<Int, AppWidgetHostView>() }

    val shown = preview ?: layout
    val pageCount = maxOf(shown.pages, layout.pages)
    val currentPageCount by rememberUpdatedState(pageCount)
    val pager = androidx.compose.runtime.saveable.rememberSaveable(saver = HomePages.saver { currentPageCount }) { HomePages(layout.home) { currentPageCount } }
    LaunchedEffect(pageCount) { pager.fit() }
    /** 0: the home screen, 1: the overview of its pages. Read where things are placed and drawn only. */
    val over = remember { Animatable(0f) }
    var overview by remember { mutableStateOf(false) }
    val overSeen by remember { androidx.compose.runtime.derivedStateOf { over.value > 0f } }
    /** Number of a page that stays with it when others come and go, so that its widgets needn't be built again. */
    val pageIds = remember { ArrayList<Int>() }
    while (pageIds.size < pageCount) pageIds += (pageIds.maxOrNull() ?: -1) + 1
    androidx.compose.runtime.SideEffect { slide.pagesMoving = { pager.currentPageOffsetFraction != 0f } }

    val topNow = WindowInsets.systemBars.getTop(density)
    val bottomNow = WindowInsets.systemBars.getBottom(density)
    val cutout = WindowInsets.displayCutout
    val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
    if (turn == Turn.NONE) { UprightBars.top = topNow; UprightBars.bottom = bottomNow }
    else if (UprightBars.top < 0) { UprightBars.top = maxOf(topNow, cutout.getLeft(density, direction), cutout.getRight(density, direction)); UprightBars.bottom = bottomNow }
    val statusTop = UprightBars.top
    val navBottom = UprightBars.bottom
    val removeH = with(density) { 44.dp.toPx() }
    val held = Held(turn, Size(screen.width.toFloat(), screen.height.toFloat()).let { if (turn == Turn.NONE) it else Size(it.height, it.width) })
    val statusTurned = if (turn == Turn.NONE) 0 else topNow
    val geo = remember(held, statusTop, navBottom, statusTurned, shown, config.iconSize, config.labelSize, config.labelLines) {
        with(density) {
            val side = 12.dp.toPx()
            val dockH = (config.iconSize + 28).dp.toPx()
            val dockBottom = held.upright.height - navBottom - 8.dp.toPx()
            val width = held.upright.width
            val (high, low) = marginsTurned(width, side, statusTurned.toFloat(), shown.dockSlots * (config.iconSize + 4).dp.toPx())
            val left = if (turn == Turn.RIGHT) high else low
            val right = if (turn == Turn.RIGHT) low else high
            val dock = Rect(left, dockBottom - dockH, width - right, dockBottom)
            fun margin(room: Float) = marginLikeDock(room, shown.cols, side, shown.dockSlots, (config.iconSize + 6).dp.toPx())
            val room = width - left - right + 2 * side
            val across = room - 2 * margin(room)
            // the strip above the grid holds "Remove" while dragging
            val top = statusTop + removeH; val bottom = dock.top - 28.dp.toPx()
            // narrower because of the status bar: then as much shorter, so that everything keeps its proportions
            val less = ((bottom - top) * (1f - across / (width - 2 * margin(width))) / 2).coerceAtLeast(0f)
            // names push the icons up in their cells: then the grid is that much lower on the screen, next to the dock's icons
            val names = if (statusTurned <= 0 || !shown.showLabels) 0f else (5.dp.toPx() + (config.labelSize + 2).sp.toPx() * config.labelLines) / 2
            val start = left - side + margin(room) + if (turn == Turn.RIGHT) names else -names
            HomeGeometry(Rect(start, top + less, start + across, bottom - less), dock, shown, held, config.iconSize.dp.toPx(), 4.dp.toPx())
        }
    }
    /** Between the grid and the dock: where the page indicator starts. */
    val dotsAt = held.upright.height - navBottom - with(density) { (8 + config.iconSize + 28 + 17).dp.toPx() }
    // On its side, the phone has the dock next to the pages. They end there, so none passes over it.
    val pagesIn = if (turn == Turn.NONE) null else with(density) { dotsAt - 6.dp.toPx() }.let { end ->
        if (turn == Turn.LEFT) Rect(0f, 0f, end, screen.height.toFloat()) else Rect(screen.width - end, 0f, screen.width.toFloat(), screen.height.toFloat())
    }
    val pageWidth = pagesIn?.width ?: screen.width.toFloat()
    val pageWidthNow by rememberUpdatedState(pageWidth)
    val pageStyle = if (config.inAppAnimations) config.pageTransition else dev.an_dr.theapps.data.PageTransition.SLIDE
    val overviewPlace = remember(geo, screen, pageWidth) { with(density) { OverviewPlace(geo.grid.inflate(4.dp.toPx()), Size(screen.width.toFloat(), screen.height.toFloat()), pageWidth, 18.dp.toPx()) } }
    val pageShift = { page: Int -> pageStyle.position(page - pager.position) * pageWidth }
    /** What of the screen is left for something at [at] on [page], in its own coordinates; null while no page is moving. */
    val cutAt = { page: Int, at: Offset -> if (pagesIn == null || page < 0 || over.value > 0f || pager.currentPageOffsetFraction == 0f) null else pagesIn.translate(-at.x - pageShift(page), -at.y) }
    /** Where the apps of a folder are in its closed icon [box]; null for those that aren't shown. */
    fun spotsIn(item: HomeItem, box: Rect): List<Rect?> {
        val n = item.folderApps.mapNotNull(appOf).size
        if (!item.isTile) return List(n) { previewRect(box, it, folderLook.style, n) }
        val plan = folderPlan(item, n, config, box.width, box.height, density.density)
        return List(n) { plan.spot(it)?.translate(box.topLeft) }
    }
    /** The background of a folder within [box], which is wider or taller than it for some enlarged ones. */
    fun plateIn(item: HomeItem, box: Rect): Rect =
        if (item.isTile) folderPlan(item, item.folderApps.size, config, box.width, box.height, density.density).plate.translate(box.topLeft) else box

    // An item that turned from an app into a folder or back: animate from what was on screen a moment ago
    val before = remember { arrayOf(layout) }
    if (before[0] !== layout) {
        val old = before[0]
        before[0] = layout
        val drop = dropped
        dropped = null
        if (config.inAppAnimations) layout.items.forEach { now ->
            val was = old[now.id] ?: return@forEach
            val folder = if (now.isFolder) now else was
            if (!folder.isFolder || iconBounds[now.id]?.inWindow == null) return@forEach
            val box = { iconBounds[now.id]?.inWindow }
            val shape = tileShape(folder.shape, config, with(density) { plateIn(folder, box()!!).minDimension.toDp() }).let { if (folder.shape == null && !folder.isTile) folderLook.shape ?: it else it }
            val apps = folder.folderApps.mapNotNull(appOf)
            val change = when {
                was.isApp && now.isFolder -> FolderMorph(true, setOf(now.id), folderLook, shape, { box()?.let { plateIn(now, it) } }, apps.mapIndexedNotNull { i, a ->
                    val from = drop?.second?.takeIf { appOf(drop.first) == a } ?: iconBounds[now.id]?.inWindow?.square()?.takeIf { appOf(was.appKey) == a }?.let { if (drop != null && !was.isTile) it.scaled(FORMING_ICON) else it }
                    from?.let { Flight(a, it) { box()?.let { b -> spotsIn(now, b).getOrNull(i) ?: b.scaled(0.1f) } } }
                })
                was.isFolder && now.isApp -> {
                    val from = spotsIn(was, box()!!)
                    val plate = plateIn(was, box()!!)
                    // one goes on in the folder's place; another that was let go in place finds its own
                    val out = layout.items.filter { old[it.id] == null && it.isApp && it.appKey in was.folderApps && it.id != landing?.first }
                    val stays = listOf(now) + out
                    FolderMorph(false, stays.mapTo(HashSet()) { it.id }, folderLook, shape, { plate }, stays.mapNotNull { s ->
                        val app = appOf(s.appKey) ?: return@mapNotNull null
                        Flight(app, from.getOrNull(apps.indexOf(app)) ?: plate.scaled(0.1f)) { iconBounds[s.id]?.inWindow?.square() }
                    }, soft = now.isTile)
                }
                was.isFolder && now.isFolder && drop != null && drop.first !in was.folderApps && drop.first in now.folderApps ->
                    appOf(drop.first)?.let { FolderMorph(true, emptySet(), folderLook, shape, null, listOf(Flight(it, drop.second, vanish = true) { box()?.square()?.scaled(0.3f) })) }
                else -> null
            }
            if (change != null) morphs = morphs + change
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
    val configNow by rememberUpdatedState(config)
    val iconPx by rememberUpdatedState(with(density) { config.iconSize.dp.toPx() })
    val navNow by rememberUpdatedState(navBottom)

    /** The layout including the dragged item, which isn't part of it yet when it comes from the drawer. */
    fun carrying(d: Drag): HomeLayout = layoutNow.let { l ->
        val base = if (d.folder != null) l.without(d.folder, d.item.appKey) else l
        if (base[d.item.id] != null) base else base.copy(items = base.items + d.item)
    }

    fun commit(l: HomeLayout?) {
        if (l == null) Toast.makeText(ctx, "No room there", Toast.LENGTH_SHORT).show() else onLayoutNow(l)
    }
    fun remove(item: HomeItem) {
        item.widgetIds.forEach { Widgets.delete(ctx, it) }
        commit(layoutNow.remove(item.id))
    }
    fun showOverview(show: Boolean) {
        overview = show
        scope.launch { if (animateNow) over.animateTo(if (show) 1f else 0f, restingSpring(1f, 500f)) else over.snapTo(if (show) 1f else 0f) }
    }
    fun addPage(at: Int) {
        pageIds.add(at, (pageIds.maxOrNull() ?: -1) + 1)
        if (at <= pager.currentPage) pager.shift(1)
        commit(layoutNow.withPage(at))
        scope.launch { withFrameNanos {}; withFrameNanos {}; pager.animateScrollToPage(at) } // once it is there
    }
    fun deletePage(page: Int) {
        layoutNow.items.filter { it.page == page }.forEach { i -> i.widgetIds.forEach { Widgets.delete(ctx, it) } }
        if (page < pageIds.size) pageIds.removeAt(page)
        if (page < pager.currentPage) pager.shift(-1)
        commit(layoutNow.withoutPage(page))
    }
    fun launchFrom(app: AppEntry, id: String, from: Rect? = iconBounds[id]?.inWindow) {
        icons.start = layoutNow.items.firstOrNull { it.id == id && it.isApp }?.let { StartTile.of(app, it.shape, configNow, tileIcons[id].takeIf { _ -> it.isTile || it.shape != null }, from) }
        onLaunchNow(app, from)
        if (!animateNow) return
        launching = id; openedFrom = id; popped = null
        val behind = configNow.launchBackdrop
        scope.launch { zoom.animateTo(behind.scale(1f), tween(260)) }
        scope.launch {
            fade.animateTo(behind.alpha(1f), tween(220))
            delay(900) // still here: the app didn't open
            launching = null
            launch { zoom.animateTo(1f, restingSpring(1f, 1500f)) }
            fade.animateTo(1f)
        }
    }
    /** The app under the finger in an enlarged folder. */
    fun appAt(item: HomeItem, at: Offset?): Pair<AppEntry, Rect>? {
        val box = iconBounds[item.id]?.inWindow
        if (at == null || box == null || !item.isTile) return null
        val apps = item.folderApps.mapNotNull(appOfNow)
        val large = folderPlan(item, apps.size, configNow, box.width, box.height, density.density).large
        // a bit of room around it counts too; the small ones open the folder
        val i = large.indexOfFirst { it.translate(box.topLeft).inflate(it.width * 0.07f).contains(at) }
        return if (i < 0) null else apps[i] to large[i].translate(box.topLeft)
    }
    fun open(item: HomeItem, at: Offset? = null) {
        val inside = if (item.isFolder) appAt(item, at) else null
        if (inside != null) launchFrom(inside.first, item.id, inside.second)
        else if (item.isFolder) openFolder = item.id
        else if (item.isApp) appOfNow(item.appKey)?.let { launchFrom(it, item.id) }
    }

    fun targetFor(d: Drag): DropTarget? {
        if (geoNow.removes(d.at)) return DropTarget.Remove
        val c = d.center
        val onDock = geoNow.onDock(c) && !d.item.isWidget
        val page = if (onDock) DOCK else pager.currentPage
        val (cx, cy) = geoNow.cellAt(Rect(c - Offset(d.size.width / 2, d.size.height / 2), d.size))
        val x = if (onDock) geoNow.slotAt(c) else cx.coerceIn(0, layoutNow.cols - d.item.w)
        val y = if (onDock) 0 else cy.coerceIn(0, layoutNow.rows - d.item.h)
        if (d.item.isApp) layoutNow.itemAt(page, x, y)?.takeIf { it.id != d.item.id && !it.isWidget }?.let { other ->
            // over the icon itself = folder; beside it = push it aside
            val near = if (other.isTile) geoNow.rect(other).minDimension * 0.35f else iconPx * 0.5f
            if ((geoNow.rect(other).center - c).getDistance() < near) return DropTarget.Merge(other.id)
        }
        return DropTarget.Cell(page, x, y)
    }

    fun drop(d: Drag) {
        landing = d.item.id to d.at - d.grab
        popped = null; dropped = null
        when (val t = targetFor(d)) {
            DropTarget.Remove -> if (d.folder != null) commit(carrying(d).remove(d.item.id)) else remove(d.item)
            // dropped back on its own folder: nothing changes
            is DropTarget.Merge -> if (t.id != d.folder) {
                if (layoutNow[t.id]?.isApp != true) popped = t.id
                if (d.item.isApp) dropped = d.item.appKey to Rect(d.center - Offset(iconPx * 0.55f, iconPx * 0.55f), Size(iconPx * 1.1f, iconPx * 1.1f))
                commit(carrying(d).merge(d.item.id, t.id))
            }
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
            val size = geoNow.cell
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

    // Which icon belongs to the app that is closing: the one it was opened from, else any in view
    androidx.compose.runtime.SideEffect {
        icons.onLanded = { closingInto?.let { cleared = 0f; clearing = it }; closingInto = null }
        icons.find = { app, user, widget ->
            fun AppEntry.isIt() = packageName == app.packageName && (work ?: android.os.Process.myUserHandle()) == user
            val here = layoutNow.items.filter { !it.isWidget && (it.page == DOCK || it.page == pager.currentPage) && it.id in iconInCells }
                .sortedBy { if (it.id == openedFrom) 0 else if (it.isApp) 1 else 2 }
            // opened from a widget: back into that one
            val own = if (widget == null) null else layoutNow.items.firstOrNull { it.widgetId == widget && it.page == pager.currentPage }
            val picture = widgetViews[widget]?.takeIf { own != null && Widgets.info(ctx, own.widgetId)?.provider?.packageName == app.packageName }
                ?.let { v -> pictureOfWidget(v, widget!!, with(density) { 20.dp.toPx() }) }
            if (own != null && picture != null) {
                closingInto = own.id; settled = true
                Landing(geoNow.box(own).deflate(with(density) { 4.dp.toPx() }), picture, Veil.paint(picture, WidgetPlates.found[widget], layoutNow.blurOf(own.widgetId).with(StyleStore.book.of(StyleUse.HOME_WIDGETS) ?: BuiltInStyles.first()).solid / 100f))
            } else here.firstNotNullOfOrNull { item ->
                val inside = item.appKeys.mapNotNull(appOfNow)
                val i = inside.indexOfFirst { it.isIt() && it.activityName == app.className }.takeIf { it >= 0 } ?: inside.indexOfFirst { it.isIt() }
                if (i < 0) null else {
                    // where it is at rest: right now the screen is still zoomed, as it was left for the app
                    val box = iconInCells.getValue(item.id).translate(geoNow.rect(item).topLeft.let { Offset(it.x.roundToInt().toFloat(), it.y.roundToInt().toFloat()) }) // as it is placed
                    closingInto = item.id
                    settled = true
                    // exactly what is there, as it takes its place until it has landed
                    if (item.isFolder) {
                        val plate = plateIn(item, box)
                        val shape = if (item.isTile || item.shape != null) tileShape(item.shape, configNow, with(density) { plate.minDimension.toDp() }) else folderLook.shape ?: RoundedCornerShape(28)
                        // the badge sticks out a little
                        val badge = !item.isTile && folderLook.hasBadge
                        val at = if (badge) plate.inflate(with(density) { 4.dp.toPx() }) else plate
                        Landing(at, pictureOf(at.size, density) { inset(plate.left - at.left) {
                            folderPlate(Rect(Offset.Zero, size), folderLook, shape, 1f)
                            if (item.isTile) folderPlan(item, inside.size, configNow, box.width, box.height, density.density).rest?.let { folderRest(it.translate(box.topLeft - plate.topLeft)) }
                            // the first one is in front where they overlap
                            spotsIn(item, box).withIndex().reversed().forEach { (n, r) ->
                                if (r != null && (item.isTile || n < previewCount(folderLook.style))) picture(iconFor(inside[n]), r.translate(-plate.left, -plate.top), if (item.isTile) null else folderLook.miniShape)
                            }
                            if (badge) folderBadge(inside.size)
                        } })
                    } else {
                        val tile = tileIcons[item.id].takeIf { item.isTile || item.shape != null }
                        val at = if (tile != null && !nearlySquare(box.width / box.height)) box else box.square()
                        Landing(at, if (tile == null) iconFor(inside[i]).asAndroidBitmap() else pictureOf(at.size, density) { appTile(inside[i], item.shape, configNow, tile) })
                    }
                }
            }
        }
    }

    LaunchedEffect(returns) {
        launching = null
        val still = settled
        settled = false
        if (returns <= 1 || !animateNow) { zoom.snapTo(1f); fade.snapTo(1f); return@LaunchedEffect }
        if (still) { zoom.snapTo(1f); fade.snapTo(1f); return@LaunchedEffect }
        val behind = configNow.launchBackdrop
        if (behind == dev.an_dr.theapps.data.LaunchBackdrop.STILL) { zoom.snapTo(1f); fade.snapTo(1f); return@LaunchedEffect }
        zoom.snapTo(0.9f); fade.snapTo(0.2f)
        launch { zoom.animateTo(1f, restingSpring(0.75f, 320f)) }
        fade.animateTo(1f, tween(260))
    }

    LaunchedEffect(homePresses) {
        if (homePresses == 0) return@LaunchedEffect
        openFolder = null; resizing = null; appMenu = null; widgetMenu = null; folderMenu = null; screenMenu = null; picking = false; widgetsOf = null; settingUp = null
        if (overview) showOverview(false)
        pager.animateScrollToPage(layoutNow.home)
    }
    // a folder that dissolved (one app left) must not count as open any more
    LaunchedEffect(layout) { if (openFolder != null && layout[openFolder!!]?.isFolder != true) openFolder = null }
    // a widget that was just added, from here or from the drawer, may be on another page
    val widgetsSeen = remember { layout.items.filter { it.isWidget }.mapTo(HashSet()) { it.id } }
    LaunchedEffect(layout) {
        val new = layout.items.lastOrNull { it.isWidget && it.id !in widgetsSeen }
        layout.items.forEach { if (it.isWidget) widgetsSeen += it.id }
        if (new != null && new.page != pager.currentPage) pager.animateScrollToPage(new.page)
    }
    // Back never leaves the home screen
    BackHandler { if (overview) showOverview(false) else if (resizing != null) resizing = null else scope.launch { pager.animateScrollToPage(layoutNow.home) } }

    // ---- gestures
    /** A finger is on the page indicator. */
    var barHeld by remember { mutableStateOf(false) }
    /** It says which page it is at, and does so for a moment after it was let go. */
    var barTells by remember { mutableStateOf(false) }
    LaunchedEffect(barTells, barHeld) { if (barTells && !barHeld) { delay(700); barTells = false } }
    /** With auto-hide: pages move or the indicator is touched, or did so a moment ago. */
    var barUsed by remember { mutableStateOf(true) }
    LaunchedEffect(config.pageBarHides) {
        if (config.pageBarHides) snapshotFlow { pager.position to barHeld }.collectLatest { (_, held) ->
            barUsed = true
            if (!held) { delay(1200); barUsed = false }
        }
    }
    var naming by remember { mutableStateOf<Int?>(null) }
    var deleting by remember { mutableStateOf<Int?>(null) }
    fun goTo(page: Int) { barTells = true; scope.launch { pager.animateScrollToPage(page, stiffness = 600f) } }

    /** The one finger that began is busy with something: a second one changes nothing. */
    val busy = remember { booleanArrayOf(false) }
    fun pinched(to: Float) { scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { over.snapTo(to.coerceIn(0f, 1f)) } }
    val pinches = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                if (ev.changes.none { it.pressed }) return@awaitEachGesture
                if (ev.twoFingers() && !busy[0] && drag == null && slide.shown == 0f) {
                    resizing = null
                    pinch(ev) { pinched((1f - it) / 0.45f) }
                    showOverview(over.value > 0.3f)
                    return@awaitEachGesture
                }
            }
        }
    }
    val gestures = pinches.pointerInput(Unit) {
        val handle = 26.dp.toPx()
        awaitEachGesture {
            // Initial pass: we see touches before the widgets do; consuming one cancels it for them
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val start = down.position

            // the strip at the very bottom belongs to Android's own home and recents gestures
            if (start.y > size.height - navNow) return@awaitEachGesture

            // Follow the finger until it lifts, keeping the events to ourselves. False = the system took the gesture away.
            suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.follow(onMove: (Offset, Offset, Long) -> Unit): Boolean = try {
                busy[0] = true
                var done: Boolean? = null
                while (done == null) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val ch = ev.changes.firstOrNull { it.id == down.id }
                    val cancelled = ch == null || ch.isConsumed
                    ev.changes.forEach { it.consume() }
                    if (ch == null || !ch.pressed) done = !cancelled
                    else onMove(ch.position, ch.position - ch.previousPosition, ch.uptimeMillis)
                }
                done
            } finally { busy[0] = false }

            resizing?.let { id ->
                val item = layoutNow[id]
                if (item != null && item.page == pager.currentPage) {
                    val r = geoNow.box(item)
                    val beside = start.y > r.top - handle && start.y < r.bottom + handle
                    val over = start.x > r.left - handle && start.x < r.right + handle
                    // near a corner both edges move; on a narrow item the closer one of two opposite edges does
                    val right = beside && abs(start.x - r.right) < handle && start.x > r.center.x
                    val left = beside && abs(start.x - r.left) < handle && !right
                    val bottom = over && abs(start.y - r.bottom) < handle && start.y > r.center.y
                    val top = over && abs(start.y - r.top) < handle && !bottom
                    if (left || right || top || bottom) {
                        down.consume()
                        val g = geoNow
                        pulled = r
                        val done = follow { p, _, _ ->
                            val by = p - start
                            val at = Rect(
                                if (left) (r.left + by.x).coerceIn(g.grid.left, r.right - g.cell.width) else r.left,
                                if (top) (r.top + by.y).coerceIn(g.grid.top, r.bottom - g.cell.height) else r.top,
                                if (right) (r.right + by.x).coerceIn(r.left + g.cell.width, g.grid.right) else r.right,
                                if (bottom) (r.bottom + by.y).coerceIn(r.top + g.cell.height, g.grid.bottom) else r.bottom
                            )
                            pulled = at
                            val (x, y, w, h) = g.cells(at)
                            val now = preview?.get(id) ?: item
                            if (x != now.x || y != now.y || w != now.w || h != now.h) layoutNow.resize(id, x, y, w, h)?.let {
                                preview = it
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        pulled = null
                        if (done) preview?.let(onLayoutNow)
                        preview = null
                        return@awaitEachGesture
                    }
                }
                resizing = null
            }

            // the page indicator: the page there, if the finger is on it
            val here = pager.currentPage
            val onBar = if (currentPageCount > 1 && drag == null && geoNow.onBar(start)) pageAlong(geoNow.alongBar(start), currentPageCount) else null
            if (onBar != null) { down.consume(); barHeld = true }
            fun goesAlong(by: Offset) = if (geoNow.held.turn == Turn.NONE) abs(by.x) > abs(by.y) else abs(by.y) > abs(by.x)
            /** Page by page, as the finger gets to them. */
            suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.travel(from: Int, begun: Boolean): Boolean {
                var last = from; var slides = begun
                fun to(p: Offset) {
                    val page = pageAlong(geoNow.alongBar(p), currentPageCount, last)
                    if (page != last) { last = page; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); goTo(page) }
                }
                val finished = follow { p, _, _ ->
                    if ((p - start).getDistance() > viewConfiguration.touchSlop) slides = true
                    if (slides) to(p)
                }
                return finished && !slides
            }

            val hit = if (onBar != null) null else geoNow.hit(start, pager.currentPage)
            val scrollsItself = hit != null && hit.isWidget && widgetViews[hit.widgetId]?.scrollsVertically() == true
            if (hit != null && !hit.isWidget) pressed = hit.id
            var moved: Offset? = null
            var lifted = false
            var second = false
            val longPress = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    if (ev.twoFingers()) { second = true; break }
                    val ch = ev.changes.firstOrNull { it.id == down.id }
                    if (ch == null || !ch.pressed) { lifted = ch != null && !ch.isConsumed; break }
                    if ((ch.position - start).getDistance() > viewConfiguration.touchSlop) { moved = ch.position - start; break }
                }
            } == null
            pressed = null
            if (second) { barHeld = false; return@awaitEachGesture } // a pinch

            val m = moved
            if (!longPress && (m == null || !goesAlong(m))) barHeld = false
            when {
                lifted && onBar != null -> goTo(onBar)
                onBar != null && m != null && goesAlong(m) -> try {
                    barTells = true
                    val page = pageAlong(geoNow.alongBar(start + m), currentPageCount)
                    if (page != here) goTo(page)
                    travel(page, true)
                } finally { barHeld = false }
                onBar != null && longPress -> try {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (onBar != here) goTo(onBar) else barTells = true
                    if (travel(onBar, false) && onBar == here) { barTells = false; naming = here }
                } finally { barHeld = false }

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
                    val width = geoNow.box(hit).width
                    var dx = m.x
                    // touched again while still turning: that turn counts, and this one goes on from where it is
                    if (turning != null && turnTo != 0) {
                        onLayoutNow(layoutNow.turnStack(turning!!, turnTo))
                        if (turning == hit.id) dx += (turned.value + turnTo) * width
                    }
                    turning = hit.id; turnTo = 0
                    val pull = { scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { turned.snapTo((dx / width).coerceIn(-1f, 1f)) } }
                    pull()
                    val finished = follow { p, d, t -> speed.addPosition(t, p); dx += d.x; pull() }
                    val v = speed.calculateVelocity().x
                    val fast = 350.dp.toPx()
                    val step = when {
                        !finished -> 0
                        v < -fast || (dx < -width * 0.35f && v < fast) -> 1
                        v > fast || (dx > width * 0.35f && v > -fast) -> -1
                        else -> 0
                    }
                    turnTo = step
                    scope.launch {
                        turned.animateTo(-step.toFloat(), restingSpring(1f, 500f), initialVelocity = v / width)
                        if (step != 0) onLayoutNow(layoutNow.turnStack(hit.id, step))
                        turnTo = 0
                        turned.snapTo(0f)
                        turning = null
                    }
                }

                m != null -> {
                    val from = pager.currentPage
                    val speed = VelocityTracker()
                    scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { pager.stop() }
                    pager.drag(-m.x / pageWidthNow)
                    var dx = m.x
                    follow { p, d, t -> speed.addPosition(t, p); dx += d.x; pager.drag(-d.x / pageWidthNow) }
                    val v = speed.calculateVelocity().x
                    val fast = 350.dp.toPx()
                    val to = when {
                        v < -fast || (dx < -size.width * 0.35f && v < fast) -> from + 1
                        v > fast || (dx > size.width * 0.35f && v > -fast) -> from - 1
                        else -> from
                    }.coerceIn(0, currentPageCount - 1)
                    scope.launch { pager.animateScrollToPage(to, -v / pageWidthNow, 500f) }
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
                            val r = if (hit.isWidget) geoNow.box(hit) else geoNow.rect(hit)
                            // widgets are carried as a picture; some can't be drawn that way and travel as a plain block
                            val picture = if (!hit.isWidget) null else widgetViews[hit.widgetId]?.let { v -> pictureOfWidget(v, hit.widgetId, 20.dp.toPx())?.asImageBitmap() }
                            // between dock and grid the cell size differs, so carry apps at the grid's
                            val size = if (hit.isWidget || hit.isTile) r.size else geoNow.cell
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

    // an open folder that lets something shine through must not show its own closed icon
    val seeThrough = openFolder?.takeIf { config.openFolder.opacity < 1f && drag == null }
    val widgetStyle = StyleStore.book.of(StyleUse.HOME_WIDGETS) ?: BuiltInStyles.first()
    // the wallpaper can be blurred behind a fill that lets it through
    fun iconBlurOf(item: HomeItem): Int {
        val through = if (item.isFolder) folderLook.fill != Color.Unspecified && folderLook.fill.alpha < 1f else hasPlate(config) && config.plateOpacity < 1f
        return if (through) (if (item.isFolder) config.folderBlur else config.iconBlur) ?: layout.iconBlur else 0
    }
    val face: @Composable (HomeItem, Boolean, Boolean, Boolean) -> Unit = { item, named, merging, inAir ->
        val cells = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
        val name = if (item.isFolder) item.folderName else appOf(item.appKey)?.label.orEmpty()
        val scale by animateFloatAsState(
            when {
                merging && !(item.isApp && !item.isTile) -> 1.18f
                pressed == item.id -> 0.88f
                else -> 1f
            },
            spring(dampingRatio = 0.55f, stiffness = 700f), label = "press"
        )
        val forming by animateFloatAsState(if (merging && item.isApp && !item.isTile) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "forming")
        val bounce = remember { Animatable(1f) }
        LaunchedEffect(popped) { if (popped == item.id && config.inAppAnimations) { bounce.snapTo(1.25f); bounce.animateTo(1f, spring(0.4f, 420f)) } }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().onPlaced { cells[0] = it }.padding(horizontal = 2.dp)
        ) {
            val visible = { if (item.id == seeThrough || item.id == closingInto || (item.id == launching && item.isApp && config.opening == dev.an_dr.theapps.data.AppOpening.GROW)) 0f else morphs.shows(item.id) }
            val frost = Modifier.frosted(
                with(density) { iconBlurOf(item).dp.roundToPx() },
                if (item.isApp && item.shape == null) cornerOf(config.iconShape) else if (item.isFolder && item.shape == null) folderLook.cornerFraction else tileCorner(item.shape, config),
                { size ->
                    val all = Rect(Offset.Zero, size)
                    if (item.isTile && item.isFolder) plateIn(item, all) else if (nearlySquare(size.width / size.height)) all.square() else all
                },
                { if (inAir) null else iconInCells[item.id]?.let { c -> cutAt(item.page, geo.rect(item).topLeft + c.topLeft) }?.let { Seen(null, it) } }
            ) {
                val away = if (item.page < 0 || inAir) 0f else abs(item.page - pager.position) - if (over.value > 0f) 1f else 0f
                // not behind an icon on its way: Android moves that one, and it would show the wrong part of the wallpaper
                if (away >= 1f || (!inAir && drag?.item?.id == item.id)) 0f else (if (item.id == seeThrough || item.id == closingInto) 0f else if (item.id == clearing) cleared else morphs.shows(item.id)) * fade.value * behindDrawer(slide.level)
            }
            val place = Modifier
                .onPlaced {
                    // the one under the finger while dragging isn't in any cells
                    if (!inAir) iconBounds.getOrPut(item.id) { Spot() }.put(it)
                    if (!inAir) cells[0]?.takeIf { c -> c.isAttached }?.let { c -> iconInCells[item.id] = Rect(c.localPositionOf(it, Offset.Zero), Size(it.size.width.toFloat(), it.size.height.toFloat())) }
                }
                .graphicsLayer { scaleX = scale * bounce.value; scaleY = scaleX; alpha = visible() }
            val icon = place.size(config.iconSize.dp).formingFolder(folderLook) { forming }
                .graphicsLayer { val s = 1f - (1f - FORMING_ICON) * forming; scaleX = s; scaleY = s }.then(frost)
            val app = if (item.isApp) appOf(item.appKey) else null
            val inside = item.folderApps.mapNotNull(appOf)
            // from the outer edge of the first icon it covers to that of the last: in line with those next to it
            val across = if (!item.isTile) Modifier else geo.rect(item).let { r ->
                val one = with(density) { config.iconSize.dp.roundToPx() }
                with(density) { Modifier.size((r.width - geo.cell.width + one).toDp(), (r.height - geo.cell.height + one).toDp()) }
            }
            when {
                item.isTile && item.isFolder -> Box(across) {
                    FolderTile(item, inside, config, folderLook, iconFor, place.then(frost))
                }
                item.isTile && app != null -> Box(across) {
                    AppTile(app, item.shape, config, iconFor(app), place.then(frost)) { tileIcons[item.id] = it }
                }
                item.isFolder -> FolderIcon(inside, config.iconSize.dp, iconFor, null, if (item.shape == null) folderLook else folderLook.copy(shape = tileShape(item.shape, config, config.iconSize.dp)), icon)
                app != null && item.shape != null -> AppTile(app, item.shape, config, iconFor(app), icon) { tileIcons[item.id] = it }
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
        val r = if (item.isWidget) geo.box(item) else geo.rect(item)
        val landed = landing?.takeIf { it.first == item.id }
        // turning the phone is not a move: there it is at once
        val at = remember(geo.held) { Animatable(landed?.second ?: r.topLeft, Offset.VectorConverter) }
        LaunchedEffect(r.topLeft, landed) {
            if (landed != null) { at.snapTo(landed.second); landing = null }
            if (config.inAppAnimations && resizing != item.id) at.animateTo(r.topLeft, spring(dampingRatio = 0.78f, stiffness = 420f)) else at.snapTo(r.topLeft)
        }
        val grow = remember { Animatable(if (item.id in known || landed != null || !config.inAppAnimations) 1f else 0.3f) }
        LaunchedEffect(Unit) { known += item.id; grow.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 420f)) }
        val w = with(density) { r.width.toDp() }
        val h = with(density) { r.height.toDp() }
        Box(
            Modifier
                // while its size changes, position and size have to change in the same frame
                .offset { (if (resizing == item.id && landing == null) r.topLeft else at.value).let { IntOffset(it.x.roundToInt(), it.y.roundToInt()) } }
                .size(w, h)
                .graphicsLayer { alpha = if (drag?.item?.id == item.id || (item.isWidget && closingInto == item.id)) 0f else 1f; scaleX = grow.value; scaleY = grow.value }
                .then(
                    if (item.isWidget) Modifier else Modifier.semantics(mergeDescendants = true) {
                        contentDescription = if (item.isFolder) "Folder ${item.folderName}" else appOf(item.appKey)?.label ?: "App"
                        role = Role.Button
                        onClick { open(item); true }
                    }
                )
        ) {
            // our own widgets have corners of their own
            if (item.isWidget) Box(Modifier.fillMaxSize().padding(4.dp).then(if (item.stack.size > 1 || item.widgetIds.all { it < 0 }) Modifier else Modifier.clip(RoundedCornerShape(20.dp)))) {
                val strength = {
                    val away = abs(item.page - pager.position) - if (over.value > 0f) 1f else 0f
                    if (away >= 1f || drag?.item?.id == item.id || closingInto == item.id) 0f else (if (clearing == item.id) cleared else 1f) * fade.value * behindDrawer(slide.level)
                }
                val pull = { if (turning == item.id) turned.value else 0f }
                fun seenOf(item: HomeItem, id: Int, full: Size): Seen {
                    val x = if (item.stack.size < 2) 0f else stackPlace(item.stack.indexOf(id), item.stack.indexOf(item.widgetId).coerceAtLeast(0), item.stack.size, pull()) * (full.width + with(density) { STACK_GAP.toPx() })
                    val room = with(density) { 4.dp.toPx() }
                    return Seen(if (item.stack.size < 2) null else Rect(Offset(-x, 0f), full), cutAt(item.page, geo.box(item).topLeft + Offset(room + x, room)))
                }
                val view: @Composable (Int) -> Unit = { id ->
                    if (id < 0) androidx.compose.runtime.CompositionLocalProvider(LocalWidgetPlace provides remember(item, id, geo, cutAt) { WidgetPlace(StyleUse.HOME_WIDGETS, frost = strength, seen = { full -> seenOf(item, id, full) }, onSearch = slide::search, onSetup = { settingUp = it }, onOpen = { key, day -> appOfNow(key)?.let { a -> openFromWidget(ctx, a, day) { launchFrom(it, item.id, null) } } != null }) }) { OwnWidgetHost(id) }
                    else BlurredWidget(
                        id, layout.blurOf(id).with(widgetStyle), look = blurring == id, view = { widgetViews[id] },
                        atRest = {
                            over.value == 0f && pager.currentPage == item.page && pager.currentPageOffsetFraction == 0f && slide.level == 0f && zoom.value == 1f && fade.value == 1f && grow.value == 1f &&
                                drag == null && landing == null && resizing == null && turning == null && closingInto == null && item.widgetId == id && !at.isRunning
                        },
                        seen = { full -> seenOf(item, id, full) }, strength = strength
                    ) { WidgetView(id, w - 8.dp, h - 8.dp, refresh = apps) { widgetViews[id] = it } }
                }
                if (item.stack.size > 1) WidgetStack(item.stack, item.widgetId, widgetCorners(item.widgetId), pull, widget = view)
                else view(item.widgetId)
            } else face(item, layout.showLabels && item.page != DOCK, (target as? DropTarget.Merge)?.id == item.id, false)
        }
    }

    Box(Modifier.fillMaxSize().onSizeChanged { measured = it }) {
        if (screen != IntSize.Zero) Box(Modifier.fillMaxSize().then(gestures)) {
          Box(
              Modifier.fillMaxSize().graphicsLayer {
                  val l = slide.level
                  scaleX = zoom.value * (1f - 0.07f * l); scaleY = scaleX
                  // out of the way by the time the drawer is two thirds up; fading is free, blurring all this isn't
                  alpha = fade.value * (1f - 1.5f * l).coerceAtLeast(0f)
                  // while it fades or shrinks it is one picture; else every name and icon would be drawn anew at each size
                  compositingStrategy = if (scaleX != 1f || alpha < 1f) androidx.compose.ui.graphics.CompositingStrategy.Offscreen else androidx.compose.ui.graphics.CompositingStrategy.Auto
              }.drawBehind { if (over.value > 0f) drawRect(Color.Black, alpha = 0.45f * over.value) }
          ) {
            Box(Modifier.fillMaxSize().semantics {
                horizontalScrollAxisRange = androidx.compose.ui.semantics.ScrollAxisRange({ pager.position }, { (currentPageCount - 1).toFloat() })
                scrollBy { x, _ -> scope.launch { pager.animateScrollToPage(pager.currentPage + if (x > 0) 1 else -1) }; true }
            }.drawWithContent {
                val cut = pagesIn?.takeIf { over.value == 0f && pager.currentPageOffsetFraction != 0f }
                if (cut == null) drawContent() else clipRect(cut.left, cut.top, cut.right, cut.bottom) { this@drawWithContent.drawContent() }
            }) { for (page in 0 until pageCount) key(pageIds[page]) { // all of them: asking for the current one here would compose the whole screen anew in mid swipe
                Box(Modifier.fillMaxSize().graphicsLayer {
                    val offset = page - pager.position
                    val o = over.value
                    if (o > 0f) { // on the way to its card in the overview
                        val s = overviewPlace.scale(o); val c = overviewPlace.card(offset, o).center
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f); scaleX = s; scaleY = s
                        translationX = c.x - s * overviewPlace.area.center.x; translationY = c.y - s * overviewPlace.area.center.y
                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                        return@graphicsLayer
                    }
                    pageTransition(pageStyle, offset)
                    // whole pixels, or small text would tremble
                    translationX = pageShift(page).roundToInt().toFloat()
                    if (pageStyle != dev.an_dr.theapps.data.PageTransition.SLIDE && offset != 0f && abs(offset) < 1f) compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                }.drawBehind {
                    val o = over.value
                    if (o > 0f) overviewPlace.area.let { a ->
                        val round = androidx.compose.ui.geometry.CornerRadius(CARD.toPx() / overviewPlace.scale(1f))
                        drawRoundRect(Color.White, a.topLeft, a.size, round, alpha = 0.12f * o)
                        drawRoundRect(Color.White, a.topLeft, a.size, round, alpha = (if (page == layout.home) 0.9f else 0.3f) * o, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx() / overviewPlace.scale(1f)))
                    }
                }) {
                    // where the item will land
                    val t = target
                    val d = drag
                    if (d != null && t is DropTarget.Cell && t.page == page) LandingSpot(geo.box(d.item.copy(page = page, x = t.x, y = t.y)))
                    shown.items.filter { it.page == page }.forEach { key(it.id) { placed(it) } }
                    if (page == layout.home && layout.items.none { it.page >= 0 } && drag == null) Text(
                        "Swipe up for your apps, then hold and drag one here\nHold an empty spot to add widgets",
                        style = label.copy(fontSize = 15.sp, lineHeight = 22.sp), modifier = Modifier.align(Alignment.Center)
                    )
                }
            } }
            if (pageCount > 1) {
                val upwards = turn != Turn.NONE
                val thick = animateFloatAsState(if (barHeld) 1f else 0f, label = "bar")
                val seen = animateFloatAsState(if (!config.pageBarHides || barUsed) 1f else 0f, label = "bar seen")
                val b = geo.bar
                // it goes along with the finger, without composing anything
                Canvas(
                    Modifier.offset { IntOffset(b.left.roundToInt(), b.top.roundToInt()) }.size(with(density) { b.width.toDp() }, with(density) { b.height.toDp() }).semantics {
                        contentDescription = "Pages"
                        stateDescription = pageName(shown.pageNames, pager.currentPage)
                        progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(pager.currentPage.toFloat(), 0f..(pageCount - 1).toFloat(), (pageCount - 2).coerceAtLeast(0))
                        setProgress { to -> goTo(to.roundToInt().coerceIn(0, currentPageCount - 1)); true }
                    }.graphicsLayer { alpha = seen.value * (1f - over.value) }
                ) { if (seen.value > 0f) pageBar(config.pageLook, pageCount, pager.position, thick.value, upwards) }
                val tells = animateFloatAsState(if (barTells) 1f else 0f, label = "page name")
                if (barTells || tells.value > 0f) Text(
                    pageName(shown.pageNames, pager.currentPage), color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.layout { m, c ->
                        val away = 8.dp.roundToPx()
                        val p = m.measure(c.copy(minWidth = 0, minHeight = 0, maxWidth = (c.maxWidth * 0.6f).roundToInt()))
                        layout(c.maxWidth, c.maxHeight) {
                            val at = (pager.position + 0.5f) / pageCount
                            if (!upwards) p.place((b.left + at * b.width - p.width / 2).roundToInt().coerceIn(away, maxOf(away, c.maxWidth - p.width - away)), b.top.roundToInt() - p.height - away)
                            else p.place(if (turn == Turn.LEFT) b.left.roundToInt() - p.width - away else b.right.roundToInt() + away, (b.bottom - at * b.height - p.height / 2).roundToInt().coerceIn(away, maxOf(away, c.maxHeight - p.height - away)))
                        }
                    }.graphicsLayer { alpha = tells.value }.background(Color(0xE6101820), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
            (target as? DropTarget.Cell)?.takeIf { it.page == DOCK }?.let { t ->
                drag?.let { LandingSpot(geo.rect(it.item.copy(page = DOCK, x = t.x, y = 0))) }
            }
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - over.value }) { shown.items.filter { it.page == DOCK }.forEach { key(it.id) { placed(it) } } }

            MorphLayer(morphs, iconFor) { done -> morphs = morphs - done }
            // resize frame around an item
            shown.items.firstOrNull { it.id == resizing && it.page == pager.currentPage }?.let { key(it.id) { ResizeFrame(geo.box(it), pulled) } }

          }
            if (drag != null) Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(when (turn) { Turn.NONE -> Alignment.TopCenter; Turn.LEFT -> Alignment.CenterStart; Turn.RIGHT -> Alignment.CenterEnd })
                    .offset { (statusTop + 2.dp.roundToPx()).let { when (turn) { Turn.NONE -> IntOffset(0, it); Turn.LEFT -> IntOffset(it, 0); Turn.RIGHT -> IntOffset(-it, 0) } } }
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (target == DropTarget.Remove) RemoveRed else Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = if (turn == Turn.NONE) 18.dp else 9.dp, vertical = 9.dp)
            ) {
                val what = if (drag?.item?.page == FROM_DRAWER && drag?.folder == null) "Cancel" else "Remove"
                // at the side there is only room for the cross
                Icon(Icons.Rounded.Close, if (turn == Turn.NONE) null else what, tint = Color.White, modifier = Modifier.size(18.dp))
                if (turn == Turn.NONE) Spacer(Modifier.width(8.dp))
                if (turn == Turn.NONE) Text(what, color = Color.White, fontSize = 14.sp)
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
                    if (!d.item.isWidget) face(d.item, false, false, true)
                    else if (d.item.widgetId < 0) Box(Modifier.fillMaxSize().padding(4.dp)) { OwnWidgetHost(d.item.widgetId) }
                    else if (d.picture != null) Image(d.picture, null, Modifier.fillMaxSize().padding(4.dp).graphicsLayer { renderEffect = Veil.of(WidgetPlates.found[d.item.widgetId], layout.blurOf(d.item.widgetId).with(widgetStyle).solid / 100f) })
                    else Box(Modifier.fillMaxSize().padding(4.dp).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.3f)))
                }
            }
        }

        if (screen != IntSize.Zero && (overview || overSeen)) HomeOverview(
            overviewPlace, { over.value }, pager, layout,
            onDrag = { scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { pager.stop() }; pager.drag(it) },
            onDragEnd = { v -> scope.launch { pager.animateScrollToPage((pager.position + v * 0.15f).roundToInt(), v, 500f) } },
            onPinch = { pinched(1f - (it - 1f) / 0.8f) }, onPinchEnd = { showOverview(over.value > 0.7f) },
            onOpen = { page -> showOverview(false); scope.launch { pager.animateScrollToPage(page, stiffness = 500f) } }, onClose = { showOverview(false) },
            onName = { naming = it }, onHome = { commit(layoutNow.copy(homePage = it)) }, onDelete = { if (layoutNow.isEmpty(it)) deletePage(it) else deleting = it }, onAdd = ::addPage
        )
        deleting?.let { page -> PageDeleteDialog(layout, page, { deletePage(page) }) { deleting = null } }

        // ---- menus, folder, dialogs
        appMenu?.let { item ->
            val app = appOf(item.appKey)
            if (app == null) HomePopup(geo.rect(item).center, { appMenu = null }) {
                HomeMenuItem(Icons.Rounded.Close, "Remove from home screen") { appMenu = null; remove(item) }
            } else AppMenu(
                app = app, icon = iconFor(app), anchor = iconBounds[item.id]?.inWindow, categories = emptyList(), currentGroupId = "",
                border = drawerBorderFor(config), onMoveTo = null, onEdit = {}, onHide = {}, onSelect = {}, onSplit = null,
                onHomeWidgets = if (layout.locked) null else { { widgetsOf = app } },
                onRemoveFromHome = if (layout.locked) null else { { remove(item) } },
                onResize = if (layout.locked || item.page == DOCK) null else { { resizing = item.id } },
                shape = item.shape, onShape = if (layout.locked) null else { { onLayout(layout.replace(item.copy(shape = it))) } },
                onDismiss = { appMenu = null }
            )
        }
        widgetMenu?.let { item ->
            WidgetMenu(
                item.widgetId, geo.box(item), drawerBorderFor(config),
                // letting go after the long press already showed the frame; closing the menu uncovers it
                onResize = if (layout.locked) null else { { resizing = item.id } },
                onRemove = if (layout.locked) null else { {
                    resizing = null
                    Widgets.delete(ctx, item.widgetId)
                    onLayout(layout.dropFront(item.id))
                } },
                onSetup = { resizing = null; settingUp = item.widgetId },
                onBlur = if (android.os.Build.VERSION.SDK_INT < 31) null else { { resizing = null; blurring = item.widgetId } },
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
        naming?.let { page -> PageNameDialog(page, layout.nameOf(page), { onLayoutNow(layoutNow.named(page, it)) }) { naming = null } }
        screenMenu?.let { at ->
            HomePopup(at, { screenMenu = null }) {
                if (!layout.locked) HomeMenuItem(Icons.Rounded.Widgets, "Add widget") { screenMenu = null; picking = true }
                if (layout.pages > 1) HomeMenuItem(Icons.Rounded.Edit, "Name this page") { screenMenu = null; naming = pager.currentPage }
                HomeMenuItem(Icons.Rounded.ViewCarousel, "All pages") { screenMenu = null; showOverview(true) }
                HomeMenuItem(Icons.Rounded.Wallpaper, "Wallpaper") {
                    screenMenu = null
                    runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")) }
                }
                HomeMenuItem(Icons.Rounded.Settings, "Settings") { screenMenu = null; onSettings() }
            }
        }
        widgetsOf?.let { app ->
            AppWidgetsDialog(app, iconFor(app), drawerBorderFor(config), onPick = { widgetsOf = null; onAddWidget(it, pager.currentPage, null) }, onDismiss = { widgetsOf = null })
        }
        blurring?.let { id ->
            val item = layout.items.firstOrNull { id in it.widgetIds } ?: return@let
            WidgetBlurPanel(
                id, remember(id) { Widgets.info(ctx, id)?.loadLabel(ctx.packageManager) ?: "Widget" }, layout.blurOf(id), widgetStyle, atTop = geo.box(item).center.y > screen.height / 2,
                drawerBorderFor(config), onChange = { onLayoutNow(layoutNow.withBlur(id, it)) }, onDismiss = { blurring = null }
            )
        }
        settingUp?.let { OwnWidgetEditor(it, StyleUse.HOME_WIDGETS, apps) { settingUp = null } }
        if (picking) WidgetPicker(ownStyle = StyleStore.book.of(StyleUse.HOME_WIDGETS), onOwn = { kind ->
            picking = false
            val id = StyleStore.add(ctx, kind)
            val onto = stackOn?.takeIf { layout[it] != null }
            stackOn = null
            onLayout(if (onto != null) layout.stackOn(onto, id) else layout.add(HomeItem("w$id-${UUID.randomUUID()}", w = kind.w, h = kind.h, widgetId = id), fromPage = pager.currentPage))
            if (kind.needsSetup) settingUp = id
        }, onPick = { picking = false; onAddWidget(it, pager.currentPage, stackOn); stackOn = null }, onDismiss = { picking = false; stackOn = null })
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
                        val size = geoNow.cell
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
                origin = iconBounds[f.id]?.inWindow?.let { plateIn(f, it) }, border = folderBorder(config, folderLook), view = config.openFolder,
                tileCornerFraction = when (f.shape) {
                    TileShape.CIRCLE -> 0.5f; TileShape.ROUNDED -> 0.26f; TileShape.SQUARE -> 0.07f; null -> folderLook.cornerFraction
                },
                starts = iconBounds[f.id]?.takeIf { f.isTile }?.inWindow?.let { box ->
                    f.folderApps.mapNotNull(appOf).zip(spotsIn(f, box)).mapNotNull { (a, r) -> r?.let { a.key() to it } }.toMap()
                }.orEmpty(),
                icons = folderIcons(config), blur = with(density) { config.openFolder.blur.dp.roundToPx() }, blurredClosed = iconBlurOf(f) > 0,
                onDismiss = { openFolder = null }
            )
        }
    }
}

/** Page of an app that is still in the air from the drawer; never shown or saved. */
private const val FROM_DRAWER = -2

private val RemoveRed = Color(0xFFD9485F)

@Composable
private fun LandingSpot(r: Rect) {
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

/** Outline with a grip on every side; dragging them is handled by the screen's gesture code. */
@Composable
private fun ResizeFrame(r: Rect, pulled: Rect?) {
    val d = LocalDensity.current
    // under the finger while it pulls, then into the cells
    val at by animateRectAsState(pulled ?: r, if (pulled != null) snap() else spring(dampingRatio = 0.75f, stiffness = 500f), label = "frame")
    Box(
        Modifier
            .offset { IntOffset(at.left.roundToInt(), at.top.roundToInt()) }
            .size(with(d) { at.width.toDp() }, with(d) { at.height.toDp() })
            .border(2.dp, Accent, RoundedCornerShape(22.dp))
    ) {
        val grip = Modifier.clip(CircleShape).background(Accent).border(1.5.dp, Color.White, CircleShape)
        // the side grips can be right at the edge of the screen, where a swipe would otherwise mean "back"
        val side = Modifier.systemGestureExclusion().size(48.dp, 96.dp)
        Box(Modifier.align(Alignment.CenterStart).offset(x = (-24).dp).then(side), contentAlignment = Alignment.Center) { Box(grip.size(10.dp, 34.dp)) }
        Box(Modifier.align(Alignment.CenterEnd).offset(x = 24.dp).then(side), contentAlignment = Alignment.Center) { Box(grip.size(10.dp, 34.dp)) }
        Box(Modifier.align(Alignment.TopCenter).offset(y = (-5).dp).then(grip).size(34.dp, 10.dp))
        Box(Modifier.align(Alignment.BottomCenter).offset(y = 5.dp).then(grip).size(34.dp, 10.dp))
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

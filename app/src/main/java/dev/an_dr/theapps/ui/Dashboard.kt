package dev.an_dr.theapps.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import android.appwidget.AppWidgetHostView
import android.os.Bundle
import android.util.SizeF
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import dev.an_dr.theapps.Widgets
import dev.an_dr.theapps.createView
import dev.an_dr.theapps.data.AppEntry
import dev.an_dr.theapps.data.DashGrid
import dev.an_dr.theapps.data.DashStrip
import dev.an_dr.theapps.data.DashItem
import kotlin.math.roundToInt

/** Height of one widget-area row: the same as a row of apps. */
fun dashRowHeight(c: dev.an_dr.theapps.data.DrawerConfig): Dp =
    (c.iconSize + c.rowSpacing + (if (c.showAppNames) (c.labelSize * 1.4f + 17).toInt() else 12)).dp

enum class Side { LEFT, RIGHT }

/**
 * Where the widget area above ([atBottom]: below) the apps goes with the phone on its side: it stays at the edge of
 * the phone where it was. Null while the phone is upright.
 */
@Composable
internal fun dashSide(atBottom: Boolean): Side? {
    val turn = rememberTurn()
    return if (androidx.compose.ui.platform.LocalConfiguration.current.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE) null
    else sideFor(atBottom, turn == Turn.RIGHT)
}

/** Turned [clockwise], the top of the phone is on the right. */
internal fun sideFor(atBottom: Boolean, clockwise: Boolean) = if (atBottom == clockwise) Side.LEFT else Side.RIGHT

/** How wide the strip gets in a pane of [pane]. */
internal fun stripWidth(c: dev.an_dr.theapps.data.DrawerConfig, rows: Int, pane: Dp): Dp = minOf(dashRowHeight(c) * rows + 8.dp, pane * 0.5f)

/** Beside a strip there is less room for apps; the icons stay about as far apart. */
internal fun columnsBeside(c: dev.an_dr.theapps.data.DrawerConfig, rows: Int, pane: Dp): Int =
    if (c.columnsLandscape == 0) 0 else (c.columnsLandscape * (1f - (stripWidth(c, rows, pane) + 12.dp) / pane)).roundToInt().coerceAtLeast(2)

/** The widget area as a strip as high as the pane. [content] gets the height of a cell, a quarter of it unless that is less than [minCell]. */
@Composable
internal fun SideArea(side: Side, style: dev.an_dr.theapps.data.DashStyle, width: Dp, minCell: Dp, content: @Composable (Dp, androidx.compose.foundation.gestures.ScrollableState) -> Unit) {
    val state = androidx.compose.foundation.rememberScrollState()
    val line = TextSecondary.copy(alpha = 0.25f)
    val left = side == Side.LEFT
    BoxWithConstraints(
        Modifier
            .padding(start = if (left) 0.dp else 12.dp, end = if (left) 12.dp else 0.dp)
            .width(width)
            .fillMaxHeight()
            .then(
                when (style) {
                    dev.an_dr.theapps.data.DashStyle.CARD -> Modifier.clip(RoundedCornerShape(22.dp)).background(Color.Black.copy(alpha = 0.22f))
                    // up to the edges of the panel, over the padding of the pane
                    dev.an_dr.theapps.data.DashStyle.BAND -> Modifier.drawBehind {
                        val b = PaneBleed.toPx()
                        drawRect(Color.Black.copy(alpha = 0.22f), Offset(if (left) -b else 0f, -b), androidx.compose.ui.geometry.Size(size.width + b, size.height + b * 2))
                    }
                    dev.an_dr.theapps.data.DashStyle.LINE -> Modifier.drawBehind {
                        val x = if (left) size.width + 5.dp.toPx() else -5.dp.toPx()
                        drawLine(line, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                    }
                    dev.an_dr.theapps.data.DashStyle.NONE -> Modifier
                }
            )
    ) {
        val cell = maxOf((maxHeight - 8.dp) / DashGrid.COLS, minCell)
        Box(Modifier.verticalScroll(state, enabled = state.maxValue in 1 until Int.MAX_VALUE)) { content(cell, state) }
    }
}

/** Numbers the areas so each only cleans up after itself. */
private var nextSlot = 0

/** Where the area sits on screen, so app drags from the grid below can drop into a cell. */
data class DashTarget(val bounds: Rect, val cellW: Float, val cellH: Float, val rows: Int, val cols: Int = DashGrid.COLS, /** Of the first cell, which may be scrolled out of [bounds]. */ val origin: Offset = bounds.topLeft)

/**
 * A group's top area: a 4-column grid of widgets and label-less app icons.
 * Long-press an item to select it: drag to move (snaps to cells), drag the corner handle to resize a widget,
 * ✕ to remove. Tap elsewhere in the area to deselect.
 */
@Composable
fun Dashboard(
    items: List<DashItem>,
    rows: Int,
    cellH: Dp,
    style: dev.an_dr.theapps.data.DashStyle,
    apps: Map<String, AppEntry>,
    iconFor: (AppEntry) -> ImageBitmap,
    iconSize: Dp,
    drag: DragState,
    editable: Boolean,
    /** false draws a plain block instead of the real widget (settings preview). */
    liveWidgets: Boolean = true,
    atBottom: Boolean = false,
    joinRail: Boolean = false,
    /** Beside the apps instead of above or below them: [SideArea] draws the background and [AreaControls] are elsewhere. */
    strip: DashStrip? = null,
    /** Edit mode takes all touches here, so a swipe over an item has to scroll through this. */
    scroll: androidx.compose.foundation.gestures.ScrollableState? = null,
    gestureBounds: MutableMap<Int, Spot>,
    onLaunch: (AppEntry, Rect?) -> Unit,
    onUpdate: (DashItem) -> Unit,
    onRowsChange: ((Int) -> Unit)? = null,
    onPositionChange: ((Boolean) -> Unit)? = null,
    onUpdateAll: (List<DashItem>) -> Unit = { l -> l.forEach(onUpdate) },
    onMenu: (AppEntry, Rect?) -> Unit = { _, _ -> },
    onMenuDismiss: () -> Unit = {},
    menuBorder: androidx.compose.foundation.BorderStroke? = null,
    /** The area scrolls together with the app list. */
    scrolls: Boolean = false,
    /** Edit mode: apps selected by tapping them, here as in the list. */
    picked: Set<String> = emptySet(),
    onPick: (AppItem) -> Unit = {},
    /** Edit mode: an app was dropped on a tab, on something in the app list, or (both null) on the list itself. */
    onDropOut: (AppItem, tab: String?, target: GridItem?) -> Unit = { _, _, _ -> },
    /** Outside edit mode: an app is being dragged out to the home screen (null = not possible). */
    onDragHome: (() -> Unit)? = null,
    onDragHomeEnd: () -> Unit = {},
    onRemove: (DashItem) -> Unit
) {
    // From here on everything is as it's shown; what is stored is the area in portrait
    val stored = items
    @Suppress("NAME_SHADOWING") val items = if (strip == null) items else remember(items, strip.clockwise, strip.rows) { items.map(strip::shown) }
    val stripNow by rememberUpdatedState(strip)
    val storedNow by rememberUpdatedState(stored)
    fun toStored(i: DashItem) = stripNow?.stored(i) ?: i
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var selected by remember { mutableStateOf<String?>(null) }
    /** Widget whose menu is open, and where it is in the window. */
    var widgetMenu by remember { mutableStateOf<Pair<String, Rect?>?>(null) }
    val allRows = if (strip != null) DashGrid.COLS else maxOf(rows, items.maxOfOrNull { it.y + it.h } ?: 0)
    val cols = strip?.rows ?: DashGrid.COLS
    /** Free for [i], as shown? In portrait an area grows when something in it does; a strip keeps its width. */
    fun fits(i: DashItem) = toStored(i).let { DashGrid.fits(storedNow, it.id, it.x, it.y, it.w, it.h, stripNow?.rows ?: (allRows + 2)) }
    // Gesture handlers live longer than one composition. Calling an old callback would save an old config
    // and undo everything changed since, so they only use these.
    val appsNow by rememberUpdatedState(apps)
    val onLaunchNow by rememberUpdatedState(onLaunch)
    val onMenuNow by rememberUpdatedState(onMenu)
    val onMenuDismissNow by rememberUpdatedState(onMenuDismiss)
    val onUpdateNow by rememberUpdatedState(onUpdate)
    val onPickNow by rememberUpdatedState(onPick)
    val onDropOutNow by rememberUpdatedState(onDropOut)
    val onDragHomeNow by rememberUpdatedState(onDragHome)
    val onDragHomeEndNow by rememberUpdatedState(onDragHomeEnd)
    val onUpdateAllNow by rememberUpdatedState(onUpdateAll)
    val scrollNow by rememberUpdatedState(scroll)
    val slot = remember { nextSlot++ }
    val area = remember { Spot() }
    androidx.compose.runtime.DisposableEffect(slot) { gestureBounds[slot] = area; onDispose { gestureBounds.remove(slot); drag.dashTargets.remove(slot) } }
    androidx.compose.runtime.SideEffect { if (!editable) drag.dashTargets.remove(slot) }
    // live layout while an item is dragged: other items shift out of the way
    var preview by remember { mutableStateOf<List<DashItem>?>(null) }
    val previewPos = preview?.associate { it.id to (it.x to it.y) }

    val toEdges = strip == null && (style == dev.an_dr.theapps.data.DashStyle.BAND || style == dev.an_dr.theapps.data.DashStyle.LINE)
    val lineColour = TextSecondary.copy(alpha = 0.25f)
    BoxWithConstraints(
        Modifier
            .then(if (toEdges) Modifier.bleed() else Modifier)
            // a band at the bottom next to bottom tabs reaches down to the rail and takes its colour
            .fillMaxWidth()
            .padding(bottom = if (atBottom || strip != null) 0.dp else 10.dp, top = if (atBottom && strip == null) 10.dp else 0.dp)
            .then(
                if (strip != null) Modifier else when (style) {
                    dev.an_dr.theapps.data.DashStyle.CARD -> Modifier.clip(RoundedCornerShape(22.dp)).background(Color.Black.copy(alpha = 0.22f))
                    dev.an_dr.theapps.data.DashStyle.BAND -> if (joinRail) Modifier.drawBehind {
                        // paint over the pane's bottom padding so the band runs into the tab rail
                        drawRect(RailBg, size = androidx.compose.ui.geometry.Size(size.width, size.height + PaneBleed.toPx() + 2f))
                    } else Modifier.background(Color.Black.copy(alpha = 0.22f))
                    // the line sits on the edge that faces the apps
                    dev.an_dr.theapps.data.DashStyle.LINE -> Modifier.drawBehind {
                        val y = if (atBottom) 1f else size.height - 1f
                        drawLine(lineColour, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                    dev.an_dr.theapps.data.DashStyle.NONE -> Modifier
                }
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { selected = null }
            .padding(
                horizontal = if (toEdges) PaneBleed + 4.dp else 4.dp,
                vertical = if (strip == null && style == dev.an_dr.theapps.data.DashStyle.BAND) 8.dp else 4.dp
            )
    ) {
        val cellW = maxWidth / cols
        val selItem = items.firstOrNull { it.id == selected && !it.isApp }
        val cellWpx = with(density) { cellW.toPx() }
        val cellHpx = with(density) { cellH.toPx() }
        androidx.compose.foundation.layout.Column {
        Box(
            Modifier
                .fillMaxWidth()
                .height(cellH * allRows)
                .spot(area)
                .then(if (!editable) Modifier else Modifier.onGloballyPositioned { drag.dashTargets[slot] = DashTarget(it.boundsInRoot(), cellWpx, cellHpx, allRows, cols, it.positionInRoot()) })
        ) {
            // Drop hint for an app being dragged from the list
            drag.dashHover?.let { (hx, hy) ->
                Box(
                    Modifier
                        .offset(cellW * hx, cellH * hy)
                        .size(cellW, cellH)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Accent.copy(alpha = 0.25f))
                        .border(1.5.dp, Accent, RoundedCornerShape(16.dp))
                )
            }
            if (!editable && selected != null) { selected = null; widgetMenu = null }
            if (items.isEmpty()) {
                Text(
                    "Drag apps here, or tap the widget button below",
                    color = TextSecondary, fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.Center).padding(16.dp)
                )
            }

            widgetMenu?.let { (id, at) ->
                val item = items.firstOrNull { it.id == id }
                val placeHere = LocalWidgetPlace.current
                if (item != null) WidgetMenu(
                    item.widgetId, at, menuBorder, onSetup = { placeHere.onSetup(item.widgetId) },
                    onResize = {}, // the handles are already showing; closing the menu uncovers them
                    onRemove = { selected = null; onRemove(item) },
                    onDismiss = { widgetMenu = null }
                )
            }

            items.forEach { item ->
                key(item.id) {
                    var move by remember { mutableStateOf(Offset.Zero) }
                    /** Being dragged outside the area: the floating icon shows it instead. */
                    var away by remember { mutableStateOf(false) }
                    val place = remember { Spot() }
                    val icon = remember { Spot() }
                    var grow by remember { mutableStateOf(Offset.Zero) }
                    // snapped size shown while resizing; committed on release
                    var sizePreview by remember(item.w, item.h) { mutableStateOf(item.w to item.h) }
                    val isSel = selected == item.id
                    val lift by animateFloatAsState(if (isSel) 1.04f else 1f, label = "lift")
                    val shownW = sizePreview.first.toFloat()
                    val shownH = sizePreview.second.toFloat()
                    val pos = previewPos?.get(item.id) ?: (item.x to item.y)
                    val ax by androidx.compose.animation.core.animateDpAsState(if (move != Offset.Zero) cellW * item.x else cellW * pos.first, label = "dx")
                    val ay by androidx.compose.animation.core.animateDpAsState(if (move != Offset.Zero) cellH * item.y else cellH * pos.second, label = "dy")
                    Box(
                        Modifier
                            .offset(ax, ay)
                            .graphicsLayer {
                                translationX = move.x; translationY = move.y
                                scaleX = lift; scaleY = lift
                                alpha = if (away) 0f else 1f
                            }
                            .size(cellW * shownW, cellH * shownH)
                            .spot(place)
                            .padding(4.dp)
                            .pointerInput(item, editable, cellWpx, cellHpx, allRows, cols) {
                                // Runs before the widget: tap on apps launches, long-press selects + drags to move
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    // edit mode: widgets and apps here don't get touches, only our move / menu handling
                                    if (editable) down.consume()
                                    val start = place.toRoot(down.position)
                                    var moved = false
                                    val long = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                        while (true) {
                                            val ev0 = awaitPointerEvent(PointerEventPass.Initial)
                                            val ch = ev0.changes.firstOrNull { it.id == down.id }
                                            val cancelled = ch == null || ch.isConsumed // taken by the system or by another gesture
                                            if (editable) ev0.changes.forEach { it.consume() }
                                            if (ch == null) { moved = true; break }
                                            if (!ch.pressed) { moved = moved || cancelled; break }
                                            if ((ch.position - down.position).getDistance() > viewConfiguration.touchSlop) { moved = true; break }
                                        }
                                        false
                                    } ?: true
                                    if (!long) {
                                        if (moved && editable && scrollNow != null) while (true) {
                                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                                            val ch = ev.changes.firstOrNull { it.id == down.id }?.takeIf { it.pressed } ?: break
                                            scrollNow?.dispatchRawDelta(ch.previousPosition.y - ch.position.y)
                                            ev.changes.forEach { it.consume() }
                                        }
                                        if (!moved && item.isApp && !editable) appsNow[item.appKey]?.let { onLaunchNow(it, icon.inWindow) }
                                        if (!moved && item.isApp && editable) appsNow[item.appKey]?.let { onPickNow(AppItem(it)) }
                                        // edit mode: a tap on a widget is enough to get its menu
                                        if (!moved && !item.isApp && editable) { selected = item.id; widgetMenu = item.id to place.inWindow }
                                        return@awaitEachGesture
                                    }
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selected = item.id
                                    // apps get the normal app menu; it closes once the finger starts moving
                                    var menuOpen = false
                                    if (item.isApp) { appsNow[item.appKey]?.let { onMenuNow(it, icon.inWindow); menuOpen = true } }
                                    else if (editable) { widgetMenu = item.id to place.inWindow; menuOpen = true }
                                    if (!editable) {
                                        // Outside edit mode nothing moves in the drawer, but like any app icon
                                        // it can be dragged out to the home screen
                                        selected = null
                                        val home = dev.an_dr.theapps.HomeDrag
                                        var travelled = Offset.Zero
                                        var toHome = false
                                        var dropped = false
                                        try {
                                            while (true) {
                                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                val taken = ch.isConsumed
                                                ev.changes.forEach { it.consume() }
                                                if (!ch.pressed) { dropped = !taken; break }
                                                travelled += ch.position - ch.previousPosition
                                                if (toHome) home.move(start + travelled)
                                                else if (item.isApp && item.appKey in appsNow && onDragHomeNow != null && home.possible && travelled.getDistance() > 28.dp.toPx()) {
                                                    toHome = true
                                                    onMenuDismissNow()
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    home.state = dev.an_dr.theapps.HomeDrag.State(item.appKey, start + travelled)
                                                    onDragHomeNow?.invoke()
                                                }
                                            }
                                        } finally {
                                            if (toHome) {
                                                home.end(if (dropped) dev.an_dr.theapps.HomeDrag.Phase.DROPPED else dev.an_dr.theapps.HomeDrag.Phase.CANCELLED)
                                                onDragHomeEndNow()
                                            }
                                        }
                                        return@awaitEachGesture
                                    }
                                    val menuSlop = 12.dp.toPx()
                                    var total = Offset.Zero
                                    var dragging = false
                                    var lastCell = item.x to item.y
                                    val app = if (item.isApp) appsNow[item.appKey]?.let(::AppItem) else null
                                    var target: GridItem? = null
                                    var dropped = false
                                    try {
                                        while (true) {
                                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                            val taken = ch.isConsumed
                                            ev.changes.forEach { it.consume() }
                                            if (!ch.pressed) { dropped = !taken; break }
                                            val d = ch.position - ch.previousPosition
                                            total += d
                                            if (!dragging && total.getDistance() > menuSlop) {
                                                dragging = true
                                                if (menuOpen) { if (item.isApp) onMenuDismissNow() else widgetMenu = null; menuOpen = false }
                                            }
                                            if (!dragging) continue
                                            move += d
                                            val p = start + total
                                            // an app that leaves the area is dragged like one from the list; widgets stay
                                            if (app != null && drag.dashTargets[slot]?.bounds?.contains(p) == false) {
                                                if (!away) { away = true; preview = null; lastCell = -1 to -1; drag.holdScroll = scrolls }
                                                val before = drag.over
                                                target = drag.hover(p)
                                                if (drag.item == null) drag.item = app
                                                if (drag.over != null && drag.over != before) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                continue
                                            }
                                            if (away) { away = false; target = null; drag.reset() }
                                            val cell = (item.x + move.x / cellWpx).roundToInt().coerceIn(0, cols - item.w) to
                                                (item.y + move.y / cellHpx).roundToInt().coerceIn(0, allRows - 1)
                                            if (cell != lastCell) {
                                                lastCell = cell
                                                preview = if (cell == (item.x to item.y)) null
                                                    else toStored(item.copy(x = cell.first, y = cell.second)).let { to -> DashGrid.reflow(storedNow, item.id, to.x, to.y, stripNow?.rows ?: allRows) }
                                                        ?.map { stripNow?.shown(it) ?: it }
                                            }
                                        }
                                        val result = preview
                                        val tab = drag.hoverTabId
                                        if (away && app != null) {
                                            // anywhere else (title, buttons) it goes back where it was
                                            if (dropped && (tab != null || drag.overList)) { selected = null; onDropOutNow(app, tab, target) }
                                        } else if (dropped && dragging && result != null) onUpdateAllNow(result.map(::toStored))
                                    } finally {
                                        preview = null
                                        move = Offset.Zero
                                        if (away) { away = false; drag.reset() }
                                    }
                                    if (!dragging && !editable) selected = null
                                }
                            }
                            .then(
                                // touches are handled above; this is what screen readers see and press.
                                // Outside edit mode a widget speaks for itself
                                if (item.isApp || editable) Modifier.semantics(mergeDescendants = true) {
                                    contentDescription = if (item.isApp) appsNow[item.appKey]?.label ?: "App" else "Widget"
                                    role = Role.Button
                                    onClick {
                                        val app = appsNow[item.appKey]
                                        if (!item.isApp) { selected = item.id; widgetMenu = item.id to place.inWindow }
                                        else if (app != null) if (editable) onPickNow(AppItem(app)) else onLaunchNow(app, icon.inWindow)
                                        true
                                    }
                                    if (item.isApp) onLongClick("Menu") { appsNow[item.appKey]?.let { onMenuNow(it, icon.inWindow) }; true }
                                } else Modifier
                            )
                            .then(if (isSel) Modifier.border(2.dp, Accent, RoundedCornerShape(18.dp)) else Modifier)
                            .then(if (item.widgetId < 0) Modifier else Modifier.clip(RoundedCornerShape(18.dp)))
                    ) {
                        if (item.isApp) {
                            val app = apps[item.appKey]
                            if (app != null) Box(Modifier.align(Alignment.Center)) {
                                val on = item.appKey in picked
                                val shrink by animateFloatAsState(if (on) 0.86f else 1f, label = "picked")
                                Image(
                                    iconFor(app), null,
                                    Modifier
                                        .size(iconSize)
                                        .spot(icon)
                                        .graphicsLayer { scaleX = shrink; scaleY = shrink }
                                )
                                if (editable) SelectMark(on, Modifier.align(Alignment.TopEnd))
                            }
                        } else {
                            if (liveWidgets) WidgetView(item.widgetId, cellW * shownW, cellH * shownH)
                            else Box(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(TextSecondary.copy(alpha = 0.3f)))
                        }
                    }
                    if (isSel && !away) {
                        // remove
                        Box(
                            Modifier
                                .offset(cellW * (item.x + item.w) - 26.dp, cellH * item.y - 4.dp)
                                .graphicsLayer { translationX = move.x; translationY = move.y }
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF7768E))
                                .clickable { selected = null; onRemove(item) },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.Close, "Remove", tint = Color.Black, modifier = Modifier.size(16.dp)) }
                        // resize handles (widgets only): right edge = width, bottom edge = height, corner = both.
                        // The widget snaps cell by cell while dragging, so release always lands on the grid.
                        if (!item.isApp) {
                            val resize: Modifier.(Boolean, Boolean) -> Modifier = { horiz, vert ->
                                pointerInput(item, horiz, vert, cellWpx, cellHpx, allRows, cols) {
                                    detectDragGestures(
                                        onDrag = { ch, amount ->
                                            ch.consume()
                                            grow += Offset(if (horiz) amount.x else 0f, if (vert) amount.y else 0f)
                                            val nw = (item.w + grow.x / cellWpx).roundToInt().coerceIn(1, cols - item.x)
                                            val nh = (item.h + grow.y / cellHpx).roundToInt().coerceIn(1, if (stripNow != null) allRows - item.y else 6)
                                            if ((nw to nh) != sizePreview && fits(item.copy(w = nw, h = nh))) {
                                                sizePreview = nw to nh
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        },
                                        onDragEnd = {
                                            if (sizePreview != (item.w to item.h)) onUpdateNow(toStored(item.copy(w = sizePreview.first, h = sizePreview.second)))
                                            grow = Offset.Zero
                                        },
                                        onDragCancel = { grow = Offset.Zero; sizePreview = item.w to item.h }
                                    )
                                }
                            }
                            val right = cellW * (item.x + shownW)
                            val bottom = cellH * (item.y + shownH)
                            val midY = cellH * (item.y + shownH / 2f)
                            val midX = cellW * (item.x + shownW / 2f)
                            // right edge
                            Box(Modifier.offset(right - 22.dp, midY - 22.dp).size(44.dp).resize(true, false), contentAlignment = Alignment.Center) {
                                Box(Modifier.size(8.dp, 26.dp).clip(CircleShape).background(Accent))
                            }
                            // bottom edge
                            Box(Modifier.offset(midX - 22.dp, bottom - 22.dp).size(44.dp).resize(false, true), contentAlignment = Alignment.Center) {
                                Box(Modifier.size(26.dp, 8.dp).clip(CircleShape).background(Accent))
                            }
                            // corner
                            Box(Modifier.offset(right - 24.dp, bottom - 24.dp).size(48.dp).resize(true, true), contentAlignment = Alignment.Center) {
                                Box(Modifier.size(20.dp).clip(CircleShape).background(Accent).border(2.dp, Color.White, CircleShape))
                            }
                        }
                    }
                }
            }
        }
        // Precise size controls for the selected widget
        if (strip != null) Unit // too narrow for them
        else if (selItem != null) {
            val step: (Int, Int) -> Unit = { dw, dh ->
                val nw = (selItem.w + dw).coerceIn(1, DashGrid.COLS - selItem.x)
                val nh = (selItem.h + dh).coerceIn(1, 6)
                if ((nw != selItem.w || nh != selItem.h) && fits(selItem.copy(w = nw, h = nh))) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdate(selItem.copy(w = nw, h = nh))
                }
            }
            androidx.compose.foundation.layout.Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            ) {
                SizeStepper("Width", selItem.w, { step(-1, 0) }, { step(1, 0) })
                SizeStepper("Height", selItem.h, { step(0, -1) }, { step(0, 1) })
            }
        } else if (editable && onRowsChange != null) {
            AreaControls(null, atBottom, allRows, items.maxOfOrNull { it.y + it.h } ?: 0, onRowsChange, onPositionChange, Modifier.padding(top = 6.dp))
        }
        }
    }
}

/** Edit mode: how large a group's widget area is, [used] rows of it by the items in it, and where it is. */
@Composable
internal fun AreaControls(side: Side?, atBottom: Boolean, rows: Int, used: Int, onRowsChange: (Int) -> Unit, onPositionChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    androidx.compose.foundation.layout.Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
        modifier = modifier.fillMaxWidth()
    ) {
        if (onPositionChange != null) {
            // move this group's area above / below the apps
            androidx.compose.foundation.layout.Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(SearchBg)
                    .clickable { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onPositionChange(!atBottom) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(when (side) { null -> if (atBottom) "↑  Move to top" else "↓  Move to bottom"; Side.LEFT -> "→  Move to right"; Side.RIGHT -> "←  Move to left" }, color = TextPrimary, fontSize = 13.sp)
            }
        }
        SizeStepper(if (side == null) "Height" else "Width", rows, {
            if (rows - 1 >= maxOf(1, used)) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onRowsChange(rows - 1) }
        }, {
            if (rows < 8) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onRowsChange(rows + 1) }
        })
    }
}

@Composable
private fun key(k: Any, content: @Composable () -> Unit) = androidx.compose.runtime.key(k) { content() }

@Composable
internal fun WidgetView(id: Int, w: Dp, h: Dp, refresh: Any? = null, onView: (AppWidgetHostView) -> Unit = {}) {
    if (id < 0) return OwnWidgetHost(id)
    val ctx = LocalContext.current
    // looked up again on [refresh]: right after a reboot or during an update the widget can be briefly missing
    val info = remember(id, refresh) { Widgets.info(ctx, id) }
    if (info == null) {
        Box(Modifier.fillMaxSize().background(SearchBg), contentAlignment = Alignment.Center) {
            Text("Widget unavailable", color = TextSecondary, fontSize = 12.sp)
        }
        return
    }
    AndroidView(
        factory = { c -> Widgets.createView(c, id, info).apply { setPadding(0, 0, 0, 0); onView(this) } },
        update = { v -> v.reportSize(w.value, h.value) },
        modifier = Modifier.fillMaxSize()
    )
}

/** Whether there is a list in a widget at this point of the view that can be scrolled up or down. */
internal fun android.view.View.widgetScrollsAt(x: Float, y: Float, inWidget: Boolean = false): Boolean {
    val inside = inWidget || this is AppWidgetHostView
    if (inside && (canScrollVertically(1) || canScrollVertically(-1))) return true
    return this is android.view.ViewGroup && (0 until childCount).any { i ->
        val c = getChildAt(i); val cx = x + scrollX - c.left; val cy = y + scrollY - c.top
        c.visibility == android.view.View.VISIBLE && cx >= 0 && cy >= 0 && cx < c.width && cy < c.height && c.widgetScrollsAt(cx, cy, inside)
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

@Composable
private fun SizeStepper(label: String, value: Int, minus: () -> Unit, plus: () -> Unit) {
    androidx.compose.foundation.layout.Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(SearchBg).padding(horizontal = 4.dp)
    ) {
        androidx.compose.material3.IconButton(onClick = minus, modifier = Modifier.size(36.dp)) { Text("−", color = TextPrimary, fontSize = 18.sp) }
        Text("$label $value", color = TextPrimary, fontSize = 13.sp)
        androidx.compose.material3.IconButton(onClick = plus, modifier = Modifier.size(36.dp)) { Text("+", color = TextPrimary, fontSize = 18.sp) }
    }
}


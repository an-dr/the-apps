package com.quickdrawer.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.FolderDef
import com.quickdrawer.app.data.FolderStyle
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay
import androidx.compose.foundation.gestures.scrollBy
import kotlinx.coroutines.launch

fun AppEntry.key(): String = savedKey

sealed interface GridItem {
    val key: String
    val label: String
}

data class AppItem(val app: AppEntry) : GridItem {
    override val key get() = app.key()
    override val label get() = app.label
}

data class FolderItem(val folder: FolderDef, val apps: List<AppEntry>) : GridItem {
    override val key get() = "folder:${folder.id}"
    override val label get() = folder.name
}

/** Shared between grid, rail (drop targets) and the floating overlay. All coords are root coords. */
class DragState {
    var item by mutableStateOf<GridItem?>(null)
    var pointer by mutableStateOf(Offset.Zero)
    var hoverTabId by mutableStateOf<String?>(null)
    var mergeKey by mutableStateOf<String?>(null)
    var splitZone by mutableStateOf<Rect?>(null)
    var overSplit by mutableStateOf(false)
    /** Widget areas on screen by the order they appeared: two exist while the group-change animation runs. */
    val dashTargets = mutableStateMapOf<Int, DashTarget>()
    val dashTarget: DashTarget? get() = dashTargets.maxByOrNull { it.key }?.value
    var dashHover by mutableStateOf<Pair<Int, Int>?>(null)
    val tabBounds = mutableStateMapOf<String, Rect>()

    /** The app list, for icons dragged out of the widget area: where it is and what lies under a point of it. */
    var listBounds: Rect? = null
    var itemAt: ((Offset) -> GridItem?)? = null
    /** The area the icon came from scrolls with the list; scrolling it away would end the drag. */
    var holdScroll = false

    /** Moves the dragged app to [p] and marks what it would land on; returns the item of the list, if it's one. */
    fun hover(p: Offset): GridItem? {
        pointer = p
        val area = dashTarget?.takeIf { it.bounds.contains(p) }
        dashHover = area?.let {
            ((p.x - it.origin.x) / it.cellW).toInt().coerceIn(0, it.cols - 1) to
                ((p.y - it.origin.y) / it.cellH).toInt().coerceIn(0, it.rows - 1)
        }
        hoverTabId = if (area != null) null else tabBounds.entries.firstOrNull { it.value.contains(p) }?.key
        val item = if (area == null && hoverTabId == null && overList) itemAt?.invoke(p) else null
        mergeKey = item?.key
        return item
    }
    val overList: Boolean get() = listBounds?.contains(pointer) == true
    /** Changes whenever the target does; a reason to tick. */
    val over: Any? get() = dashHover ?: hoverTabId ?: mergeKey

    /** App that was just let go over another app or a folder, and where; whoever animates it takes it. */
    var dropped: Pair<String, Offset>? = null

    fun reset() {
        dropped = item?.key?.takeIf { mergeKey != null }?.let { it to pointer }
        holdScroll = false
        item = null
        hoverTabId = null
        mergeKey = null
        overSplit = false
        dashHover = null
    }
}

/** The middle of an icon: dropping here makes a folder, dropping beside it doesn't. */
private fun mergeArea(r: Rect) = Rect(
    r.left + r.width * 0.25f, r.top + r.height * 0.1f,
    r.right - r.width * 0.25f, r.bottom - r.height * 0.3f
)

/** Edit mode: whether an app is selected, on the corner of its icon. */
@Composable
internal fun SelectMark(on: Boolean, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .offset(x = 4.dp, y = (-4).dp)
            .size(20.dp)
            .clip(CircleShape)
            .background(if (on) Accent else Color.Black.copy(alpha = 0.45f))
            .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
    ) {
        if (on) androidx.compose.material3.Icon(
            androidx.compose.material.icons.Icons.Rounded.Check, null,
            tint = Color.Black, modifier = Modifier.size(14.dp)
        )
    }
}

data class FolderLook(
    val style: FolderStyle = FolderStyle.GRID4,
    val fill: Color = Color.Unspecified,          // Unspecified = theme default
    val outline: androidx.compose.foundation.BorderStroke? = null,
    val shape: Shape? = null,                     // null = rounded square
    val cornerFraction: Float = 0.28f,
    val showCount: Boolean = false,
    val miniShape: Shape = androidx.compose.ui.graphics.RectangleShape
) {
    val hasBadge: Boolean get() = showCount || style == FolderStyle.FIRST
}

/** The number of apps on the corner of a folder that fills the space, as [FolderIcon] shows it. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.folderBadge(count: Int) {
    val c = Offset(size.width - 5.dp.toPx(), 5.dp.toPx())
    drawCircle(Accent, 9.dp.toPx(), c)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.sp.toPx(); typeface = android.graphics.Typeface.DEFAULT_BOLD; textAlign = android.graphics.Paint.Align.CENTER }
    drawContext.canvas.nativeCanvas.drawText("$count", c.x, c.y - (p.ascent() + p.descent()) / 2, p)
}

/** Folder tile: preview of its apps in the configured style. */
@Composable
fun FolderIcon(
    apps: List<AppEntry>,
    size: Dp,
    iconFor: (AppEntry) -> ImageBitmap,
    iconFilter: ColorFilter?,
    look: FolderLook,
    modifier: Modifier = Modifier
) {
    val bgColor = if (look.fill == Color.Unspecified) SearchBg else look.fill
    val tileShape = look.shape ?: RoundedCornerShape(size * 0.28f)
    Box(modifier = modifier.size(size)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(size).clip(tileShape).background(bgColor)
                .then(if (look.outline != null) Modifier.border(look.outline, tileShape) else Modifier)
        ) {
            when (look.style) {
                FolderStyle.GRID4, FolderStyle.GRID9 -> {
                    val n = if (look.style == FolderStyle.GRID4) 2 else 3
                    val gap = size * (if (n == 2) 0.06f else 0.04f)
                    val mini = (size * (if (n == 2) 0.72f else 0.78f) - gap * (n - 1)) / n
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        apps.take(n * n).chunked(n).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                row.forEach { a ->
                                    Image(
                                        bitmap = iconFor(a), contentDescription = null, colorFilter = iconFilter,
                                        modifier = Modifier.size(mini).clip(look.miniShape)
                                    )
                                }
                                repeat(n - row.size) { Spacer(Modifier.size(mini)) }
                            }
                        }
                    }
                }
                FolderStyle.STACK -> {
                    val mini = size * 0.58f
                    val step = size * 0.12f
                    val shown = apps.take(3).reversed()
                    Box(Modifier.size(mini + step * 2)) {
                        shown.forEachIndexed { i, a ->
                            val pos = shown.size - 1 - i // front app is last drawn, offset 0
                            Image(
                                bitmap = iconFor(a), contentDescription = null, colorFilter = iconFilter,
                                modifier = Modifier
                                    .offset(x = step * (2 - pos), y = step * pos)
                                    .size(mini)
                                    .clip(look.miniShape)
                            )
                        }
                    }
                }
                FolderStyle.FIRST -> {
                    apps.firstOrNull()?.let { a ->
                        Image(
                            bitmap = iconFor(a), contentDescription = null, colorFilter = iconFilter,
                            modifier = Modifier.size(size * 0.68f).clip(look.miniShape)
                        )
                    }
                }
            }
        }
        if (look.hasBadge) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Accent)
            ) {
                Text("${apps.size}", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Tap: launch / open folder. Long-press and release: menu.
 * Long-press and drag:
 * - onto a tab: move into that group
 * - onto another icon's centre: make a folder / add to folder (apps only)
 * - onto an icon's edge: reorder (when [reorderEnabled])
 */
@Composable
fun AppGrid(
    items: List<GridItem>,
    showNames: Boolean,
    anim: Boolean,
    reorderEnabled: Boolean,
    drag: DragState,
    iconFor: (AppEntry) -> ImageBitmap,
    iconFilter: ColorFilter?,
    iconShape: Shape,
    folderLook: FolderLook,
    hiddenKey: String? = null,
    selectMode: Boolean = false,
    selected: Set<String> = emptySet(),
    onToggleSelect: (AppItem) -> Unit = {},
    iconSize: Dp = 46.dp,
    labelSize: Int = 11,
    labelLines: Int = 1,
    rowSpacing: Dp = 12.dp,
    columns: Int = 0,
    onLaunch: (AppEntry, Rect?) -> Unit,
    onOpenFolder: (FolderItem, Rect?) -> Unit,
    onMenu: (GridItem, Rect?) -> Unit,
    onMenuDismiss: () -> Unit = {},
    onReorder: (List<String>) -> Unit,
    onDropOnTab: (GridItem, String) -> Unit,
    onMerge: (AppItem, GridItem) -> Unit,
    onDropSplit: (AppItem) -> Unit = {},
    onDropToDash: (AppItem, Int, Int) -> Unit = { _, _, _ -> },
    /** Outside edit mode: an app or folder is being dragged out to the home screen (null = not possible). */
    onDragHome: (() -> Unit)? = null,
    onDragHomeEnd: () -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    /** Scrolls back to the top when it changes. */
    resetSignal: Int = 0
) {
    var order by remember(items) { mutableStateOf(items) }
    val itemBounds = remember { mutableStateMapOf<String, Rect>() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val reorder by rememberUpdatedState(reorderEnabled)
    val currentOnReorder by rememberUpdatedState(onReorder)
    val currentOnDrop by rememberUpdatedState(onDropOnTab)
    val currentOnMenu by rememberUpdatedState(onMenu)
    val currentOnMenuDismiss by rememberUpdatedState(onMenuDismiss)
    val selectModeState by rememberUpdatedState(selectMode)
    val currentOnMerge by rememberUpdatedState(onMerge)
    val currentOnSplit by rememberUpdatedState(onDropSplit)
    val currentOnDash by rememberUpdatedState(onDropToDash)
    val currentItems by rememberUpdatedState(items)
    androidx.compose.runtime.DisposableEffect(drag) {
        val find: (Offset) -> GridItem? = { p ->
            itemBounds.entries.firstOrNull { mergeArea(it.value).contains(p) }?.let { e -> currentItems.firstOrNull { it.key == e.key } }
        }
        drag.itemAt = find
        // while groups change there are two lists; the new one has already taken over
        onDispose { if (drag.itemAt === find) drag.itemAt = null }
    }
    val currentOnDragHome by rememberUpdatedState(onDragHome)
    val currentOnDragHomeEnd by rememberUpdatedState(onDragHomeEnd)

    // folders being made or coming apart
    val iconSpots = remember { mutableMapOf<String, Rect>() }
    var morphs by remember { mutableStateOf(emptyList<FolderMorph>()) }
    val before = remember { arrayOf(items) }
    if (before[0] !== items) {
        if (anim) {
            val px = with(androidx.compose.ui.platform.LocalDensity.current) { (iconSize + 10.dp).toPx() }
            val dropped = drag.dropped?.let { (k, p) -> k to Rect(p - Offset(px / 2, px / 2), androidx.compose.ui.geometry.Size(px, px)) }
            val changes = folderChanges(before[0], items, folderLook, dropped) { iconSpots[it] }
            if (changes.isNotEmpty()) morphs = morphs + changes
            drag.dropped = null
        }
        before[0] = items
    }

    // Auto-scroll while dragging near the top/bottom edge; faster the closer the finger is to the edge
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    androidx.compose.runtime.LaunchedEffect(resetSignal) { if (resetSignal > 0) gridState.scrollToItem(0) }
    KeepPlaceWhenTurned(gridState, header != null)
    var gridBounds by remember { mutableStateOf<Rect?>(null) }
    val dragging = drag.item != null
    val edgePx = with(androidx.compose.ui.platform.LocalDensity.current) { 72.dp.toPx() }
    androidx.compose.runtime.LaunchedEffect(dragging) {
        while (dragging) {
            val b = gridBounds
            if (b != null) {
                val y = drag.pointer.y
                // only scroll while the finger is inside the list itself, never over the widget area / drop zones
                val overDash = drag.dashTarget?.bounds?.contains(drag.pointer) == true
                val overSplit = drag.splitZone?.contains(drag.pointer) == true
                val speed = when {
                    drag.holdScroll || overDash || overSplit || y < b.top || y > b.bottom -> 0f
                    y < b.top + edgePx -> -((b.top + edgePx - y) / edgePx).coerceIn(0f, 1.5f)
                    y > b.bottom - edgePx -> ((y - (b.bottom - edgePx)) / edgePx).coerceIn(0f, 1.5f)
                    else -> 0f
                }
                if (speed != 0f) gridState.scrollBy(speed * 28f)
            }
            delay(16)
        }
    }

    Box(Modifier.fillMaxSize()) {
    LazyVerticalGrid(
        state = gridState,
        columns = if (columns > 0) GridCells.Fixed(columns) else GridCells.Adaptive(iconSize + 30.dp),
        contentPadding = PaddingValues(horizontal = PaneBleed, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(rowSpacing),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxSize().bleed().onGloballyPositioned { gridBounds = it.boundsInRoot(); drag.listBounds = gridBounds }
    ) {
        if (header != null) item(key = "header", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { header() }
        items(items = order, key = { it.key }) { item ->
            val k = item.key
            var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            var iconBounds by remember { mutableStateOf<Rect?>(null) }
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            var launching by remember { mutableStateOf(false) }
            var suppressClick by remember { mutableStateOf(false) }
            val isDragged = drag.item?.key == k
            // icons scrolled out of view must not stay behind as invisible drop targets
            androidx.compose.runtime.DisposableEffect(k) { onDispose { itemBounds.remove(k); iconSpots.remove(k) } }
            // the dragged icon holds the gesture: keep it alive when auto-scroll moves its place off screen
            val pinnable = androidx.compose.ui.layout.LocalPinnableContainer.current
            androidx.compose.runtime.DisposableEffect(isDragged, pinnable) {
                val pin = if (isDragged) pinnable?.pin() else null
                onDispose { pin?.release() }
            }
            val isMergeTarget = drag.mergeKey == k
            val scale by animateFloatAsState(
                targetValue = when {
                    isMergeTarget -> if (item is FolderItem) 1.2f else 1f
                    !anim -> 1f
                    launching -> 1.18f
                    pressed -> 0.86f
                    else -> 1f
                },
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 900f),
                label = "iconScale"
            )
            val forming by animateFloatAsState(if (isMergeTarget && item is AppItem) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "forming")
            val mergeBg by animateColorAsState(
                if (isMergeTarget && item is FolderItem) Accent.copy(alpha = 0.25f) else Color.Transparent, label = "mergeBg"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .then(if (anim) Modifier.animateItem() else Modifier)
                    .onGloballyPositioned { coords = it; itemBounds[k] = it.boundsInRoot() }
                    .graphicsLayer { alpha = if (k == hiddenKey) 0f else if (isDragged) 0.25f else 1f }
                    .clip(RoundedCornerShape(14.dp))
                    .background(mergeBg)
                    // keyed on the items too: the handler must not keep an old order or old folder contents
                    .pointerInput(k, items) {
                        var moved = false
                        var start = Offset.Zero
                        var travelled = Offset.Zero
                        var lastSwap: String? = null
                        var movable = false // icons can only be moved in edit mode
                        var toHome = false
                        val home = com.quickdrawer.app.HomeDrag
                        try {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { off ->
                                moved = false
                                movable = selectModeState
                                toHome = false
                                lastSwap = null
                                travelled = Offset.Zero
                                start = coords?.localToRoot(off) ?: Offset.Zero
                                if (movable) { drag.pointer = start; drag.item = item }
                                suppressClick = true // the release after a long-press must not launch
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                // Pixel-style: the app menu appears right away; moving the finger turns it into a drag
                                // the app menu appears right away (normal and edit mode); moving the finger turns it into a drag
                                if (item is AppItem) currentOnMenu(item, iconBounds)
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                if (!movable) {
                                    // nothing moves inside the drawer, but a clear drag takes the app out to the home screen
                                    if (!toHome && (currentOnDragHome == null || !home.possible)) return@detectDragGesturesAfterLongPress
                                    travelled += amount
                                    if (toHome) home.move(start + travelled)
                                    else if (travelled.getDistance() > 28.dp.toPx()) {
                                        toHome = true
                                        currentOnMenuDismiss()
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        home.state = when (item) {
                                            is AppItem -> com.quickdrawer.app.HomeDrag.State(item.key, start + travelled)
                                            is FolderItem -> com.quickdrawer.app.HomeDrag.State("", start + travelled, folderName = item.label, folderApps = item.apps.map { it.key() })
                                        }
                                        currentOnDragHome?.invoke()
                                    }
                                    return@detectDragGesturesAfterLongPress
                                }
                                drag.pointer += amount
                                val p = drag.pointer
                                if (!moved && (p - start).getDistance() > 12.dp.toPx()) {
                                    moved = true
                                    currentOnMenuDismiss()
                                }
                                if (!moved) return@detectDragGesturesAfterLongPress

                                val split = item is AppItem && drag.splitZone?.contains(p) == true
                                if (split != drag.overSplit) {
                                    drag.overSplit = split
                                    if (split) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (split) { drag.mergeKey = null; drag.hoverTabId = null; return@detectDragGesturesAfterLongPress }
                                // over the group's top area: show the target cell
                                val dt = drag.dashTarget
                                if (item is AppItem && dt != null && dt.bounds.contains(p)) {
                                    val cx = ((p.x - dt.origin.x) / dt.cellW).toInt().coerceIn(0, dt.cols - 1)
                                    val cy = ((p.y - dt.origin.y) / dt.cellH).toInt().coerceIn(0, dt.rows - 1)
                                    if (drag.dashHover != (cx to cy)) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    drag.dashHover = cx to cy
                                    drag.mergeKey = null; drag.hoverTabId = null
                                    return@detectDragGesturesAfterLongPress
                                } else drag.dashHover = null
                                val tab = drag.tabBounds.entries.firstOrNull { it.value.contains(p) }?.key
                                if (tab != drag.hoverTabId) {
                                    drag.hoverTabId = tab
                                    if (tab != null) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (tab != null) { drag.mergeKey = null; return@detectDragGesturesAfterLongPress }

                                val target = itemBounds.entries.firstOrNull { it.key != k && it.value.contains(p) }
                                if (target == null) {
                                    drag.mergeKey = null
                                    lastSwap = null
                                    return@detectDragGesturesAfterLongPress
                                }
                                if (item is AppItem && mergeArea(target.value).contains(p)) {
                                    if (drag.mergeKey != target.key) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    drag.mergeKey = target.key
                                } else {
                                    drag.mergeKey = null
                                    if (reorder && target.key != lastSwap) {
                                        val from = order.indexOfFirst { it.key == k }
                                        val to = order.indexOfFirst { it.key == target.key }
                                        if (from >= 0 && to >= 0) {
                                            order = order.toMutableList().apply { add(to, removeAt(from)) }
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        lastSwap = target.key
                                    }
                                }
                            },
                            onDragEnd = {
                                if (toHome) {
                                    toHome = false
                                    home.end(com.quickdrawer.app.HomeDrag.Phase.DROPPED)
                                    currentOnDragHomeEnd()
                                    return@detectDragGesturesAfterLongPress
                                }
                                if (!movable) {
                                    if (item is FolderItem) currentOnMenu(item, iconBounds)
                                    scope.launch { delay(80); suppressClick = false }
                                    return@detectDragGesturesAfterLongPress
                                }
                                val tab = drag.hoverTabId
                                val mergeTarget = drag.mergeKey?.let { mk -> order.firstOrNull { it.key == mk } }
                                when {
                                    // edit mode: a long-press released in place opens the (edit) menu
                                    !moved -> if (item is FolderItem) currentOnMenu(item, iconBounds)
                                    drag.overSplit && item is AppItem -> currentOnSplit(item)
                                    drag.dashHover != null && item is AppItem -> drag.dashHover?.let { (x, y) -> currentOnDash(item, x, y) }
                                    tab != null -> currentOnDrop(item, tab)
                                    mergeTarget != null && item is AppItem -> currentOnMerge(item, mergeTarget)
                                    reorder -> currentOnReorder(order.map { it.key })
                                }
                                drag.reset()
                                scope.launch { delay(80); suppressClick = false }
                            },
                            onDragCancel = {
                                if (toHome) {
                                    toHome = false
                                    home.end(com.quickdrawer.app.HomeDrag.Phase.CANCELLED)
                                    currentOnDragHomeEnd()
                                }
                                scope.launch { delay(80); suppressClick = false }
                                order = currentItems
                                drag.reset()
                            }
                        )
                        } finally {
                            // the list changed or went away in the middle of a drag
                            if (toHome) { home.end(com.quickdrawer.app.HomeDrag.Phase.CANCELLED); currentOnDragHomeEnd() }
                            if (drag.item?.key == k) drag.reset()
                            suppressClick = false
                        }
                    }
                    .clickable(interactionSource = interaction, indication = LocalIndication.current) {
                        if (suppressClick) {
                            // a long-press released without the slightest movement arrives here, not in onDragEnd
                            suppressClick = false
                            if (item is FolderItem) onMenu(item, iconBounds)
                            return@clickable
                        }
                        if (selectMode && item is AppItem) { onToggleSelect(item); return@clickable }
                        when (item) {
                            is FolderItem -> onOpenFolder(item, iconBounds)
                            is AppItem -> if (anim) {
                                launching = true // pops while the app unfolds from it; no waiting first
                                onLaunch(item.app, iconBounds)
                                scope.launch { delay(600); launching = false }
                            } else onLaunch(item.app, iconBounds)
                        }
                    }
                    .padding(vertical = 6.dp, horizontal = 2.dp)
            ) {
                val iconMod = Modifier
                    .onGloballyPositioned { iconBounds = it.boundsInWindow(); iconSpots[k] = it.boundsInRoot() }
                    .graphicsLayer { scaleX = scale; scaleY = scale; alpha = morphs.shows(k) }
                when (item) {
                    is AppItem -> Box {
                        val isSel = k in selected
                        val selScale by animateFloatAsState(if (isSel) 0.86f else 1f, spring(dampingRatio = 0.6f, stiffness = 800f), label = "sel")
                        Image(
                            bitmap = iconFor(item.app),
                            contentDescription = item.label,
                            colorFilter = iconFilter,
                            modifier = iconMod.size(iconSize).formingFolder(folderLook) { forming }
                                .graphicsLayer { val s = selScale * (1f - (1f - FORMING_ICON) * forming); scaleX = s; scaleY = s }.clip(iconShape)
                        )
                        if (selectMode) SelectMark(isSel, Modifier.align(Alignment.TopEnd))
                    }
                    is FolderItem -> FolderIcon(item.apps, iconSize, iconFor, iconFilter, folderLook, iconMod)
                }
                if (showNames) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = item.label,
                        color = TextPrimary,
                        fontSize = labelSize.sp,
                        lineHeight = (labelSize + 2).sp,
                        maxLines = labelLines,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        if (footer != null) item(key = "footer", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            Box(Modifier.padding(top = 10.dp)) { footer() }
        }
    }
    MorphLayer(morphs, iconFor, iconFilter) { done -> morphs = morphs - done }
    }
}

/** Horizontal padding of the app area; [bleed] lets something reach past it to the panel edges. */
val PaneBleed = 12.dp

private class PlaceWhenTurned(var wide: Boolean, var header: Boolean) { var before: Pair<Int, Int>? = null; var scrolled = false }

/**
 * When the phone is turned the first app in view stays the first one, though the number of columns changes and the
 * widget area above the apps ([header]) comes and goes. Turning back ends exactly where it started.
 */
@Composable
private fun KeepPlaceWhenTurned(grid: androidx.compose.foundation.lazy.grid.LazyGridState, header: Boolean) {
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val place = remember { PlaceWhenTurned(wide, header) }
    if (place.wide != wide) androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation {
        val now = grid.firstVisibleItemIndex to grid.firstVisibleItemScrollOffset
        val back = place.before?.takeIf { !place.scrolled }
        if (back != null) grid.requestScrollToItem(back.first, back.second) else grid.requestScrollToItem(if (now.first == 0) 0 else now.first - (if (place.header) 1 else 0) + (if (header) 1 else 0))
        place.wide = wide; place.before = now; place.scrolled = false
    }
    place.header = header
    androidx.compose.runtime.LaunchedEffect(grid) {
        androidx.compose.runtime.snapshotFlow { grid.isScrollInProgress }.collect { if (it) place.scrolled = true }
    }
}

fun Modifier.bleed(): Modifier = this.layout { m, c ->
    val extra = (PaneBleed * 2).roundToPx()
    val maxW = if (c.hasBoundedWidth) c.maxWidth + extra else c.maxWidth
    val p = m.measure(c.copy(minWidth = (c.minWidth + extra).coerceAtMost(maxW), maxWidth = maxW))
    layout((p.width - extra).coerceAtLeast(0), p.height) { p.place(-extra / 2, 0) }
}

/** Rounded, slightly darker card around the app list, matching the widget area's Card style. */
fun Modifier.appsCard(): Modifier =
    clip(RoundedCornerShape(22.dp)).background(Color.Black.copy(alpha = 0.22f)).padding(horizontal = 12.dp, vertical = 6.dp)

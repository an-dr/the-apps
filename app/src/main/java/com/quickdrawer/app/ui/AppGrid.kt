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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun AppEntry.key(): String = "$packageName/$activityName"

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
    val tabBounds = mutableStateMapOf<String, Rect>()

    fun reset() {
        item = null
        hoverTabId = null
        mergeKey = null
    }
}

/** 2x2 preview of a folder's first apps. */
@Composable
fun FolderIcon(
    apps: List<AppEntry>,
    size: Dp,
    iconFor: (AppEntry) -> ImageBitmap,
    iconFilter: ColorFilter?,
    modifier: Modifier = Modifier
) {
    val mini = size * 0.36f
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(SearchBg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(size * 0.06f)) {
            apps.take(4).chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(size * 0.06f)) {
                    row.forEach { a ->
                        Image(
                            bitmap = iconFor(a),
                            contentDescription = null,
                            colorFilter = iconFilter,
                            modifier = Modifier.size(mini).clip(RoundedCornerShape(mini * 0.25f))
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.size(mini))
                }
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
    onLaunch: (AppEntry, Rect?) -> Unit,
    onOpenFolder: (FolderItem) -> Unit,
    onMenu: (GridItem) -> Unit,
    onReorder: (List<String>) -> Unit,
    onDropOnTab: (GridItem, String) -> Unit,
    onMerge: (AppItem, GridItem) -> Unit
) {
    var order by remember(items) { mutableStateOf(items) }
    val itemBounds = remember { mutableStateMapOf<String, Rect>() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val reorder by rememberUpdatedState(reorderEnabled)
    val currentOnReorder by rememberUpdatedState(onReorder)
    val currentOnDrop by rememberUpdatedState(onDropOnTab)
    val currentOnMenu by rememberUpdatedState(onMenu)
    val currentOnMerge by rememberUpdatedState(onMerge)
    val currentItems by rememberUpdatedState(items)

    LazyVerticalGrid(
        columns = GridCells.Adaptive(76.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items = order, key = { it.key }) { item ->
            val k = item.key
            var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            var iconBounds by remember { mutableStateOf<Rect?>(null) }
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            var launching by remember { mutableStateOf(false) }
            val isDragged = drag.item?.key == k
            val isMergeTarget = drag.mergeKey == k
            val scale by animateFloatAsState(
                targetValue = when {
                    isMergeTarget -> 1.2f
                    !anim -> 1f
                    launching -> 1.18f
                    pressed -> 0.86f
                    else -> 1f
                },
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 900f),
                label = "iconScale"
            )
            val mergeBg by animateColorAsState(
                if (isMergeTarget) Accent.copy(alpha = 0.25f) else Color.Transparent, label = "mergeBg"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .then(if (anim) Modifier.animateItem() else Modifier)
                    .onGloballyPositioned { coords = it; itemBounds[k] = it.boundsInRoot() }
                    .graphicsLayer { alpha = if (isDragged) 0.25f else 1f }
                    .clip(RoundedCornerShape(14.dp))
                    .background(mergeBg)
                    .pointerInput(k) {
                        var moved = false
                        var start = Offset.Zero
                        var lastSwap: String? = null
                        detectDragGesturesAfterLongPress(
                            onDragStart = { off ->
                                moved = false
                                lastSwap = null
                                start = coords?.localToRoot(off) ?: Offset.Zero
                                drag.pointer = start
                                drag.item = item
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                drag.pointer += amount
                                val p = drag.pointer
                                if (!moved && (p - start).getDistance() > viewConfiguration.touchSlop * 2) moved = true
                                if (!moved) return@detectDragGesturesAfterLongPress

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
                                val r = target.value
                                val centre = Rect(
                                    r.left + r.width * 0.25f, r.top + r.height * 0.1f,
                                    r.right - r.width * 0.25f, r.bottom - r.height * 0.3f
                                )
                                if (item is AppItem && centre.contains(p)) {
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
                                val tab = drag.hoverTabId
                                val mergeTarget = drag.mergeKey?.let { mk -> order.firstOrNull { it.key == mk } }
                                when {
                                    !moved -> currentOnMenu(item)
                                    tab != null -> currentOnDrop(item, tab)
                                    mergeTarget != null && item is AppItem -> currentOnMerge(item, mergeTarget)
                                    reorder -> currentOnReorder(order.map { it.key })
                                }
                                drag.reset()
                            },
                            onDragCancel = {
                                order = currentItems
                                drag.reset()
                            }
                        )
                    }
                    .clickable(interactionSource = interaction, indication = LocalIndication.current) {
                        when (item) {
                            is FolderItem -> onOpenFolder(item)
                            is AppItem -> if (anim) {
                                launching = true
                                scope.launch { delay(110); onLaunch(item.app, iconBounds) }
                            } else onLaunch(item.app, iconBounds)
                        }
                    }
                    .padding(vertical = 6.dp, horizontal = 2.dp)
            ) {
                val iconMod = Modifier
                    .onGloballyPositioned { iconBounds = it.boundsInWindow() }
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                when (item) {
                    is AppItem -> Image(
                        bitmap = iconFor(item.app),
                        contentDescription = item.label,
                        colorFilter = iconFilter,
                        modifier = iconMod.size(46.dp).clip(iconShape)
                    )
                    is FolderItem -> FolderIcon(item.apps, 46.dp, iconFor, iconFilter, iconMod)
                }
                if (showNames) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = item.label,
                        color = TextPrimary,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

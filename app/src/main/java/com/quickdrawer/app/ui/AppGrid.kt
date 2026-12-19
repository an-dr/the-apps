package com.quickdrawer.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.AppEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun AppEntry.key(): String = "$packageName/$activityName"

/** Shared between grid, rail (drop targets) and the floating icon overlay. All coords are root coords. */
class DragState {
    var app by mutableStateOf<AppEntry?>(null)
    var pointer by mutableStateOf(Offset.Zero)
    var hoverTabId by mutableStateOf<String?>(null)
    val tabBounds = mutableStateMapOf<String, Rect>()

    fun reset() {
        app = null
        hoverTabId = null
    }
}

/**
 * Long-press opens the app menu. Long-press and move starts a drag:
 * - over another icon: reorders (when [reorderEnabled])
 * - released over a group tab: moves the app into that group
 */
@Composable
fun AppGrid(
    apps: List<AppEntry>,
    columns: Int,
    showNames: Boolean,
    anim: Boolean,
    reorderEnabled: Boolean,
    drag: DragState,
    iconFor: (AppEntry) -> ImageBitmap,
    iconFilter: ColorFilter?,
    iconShape: Shape,
    onLaunch: (AppEntry, Rect?) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onReorder: (List<String>) -> Unit,
    onDropOnTab: (AppEntry, String) -> Unit
) {
    var order by remember(apps) { mutableStateOf(apps) }
    val itemBounds = remember { mutableStateMapOf<String, Rect>() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val reorder by rememberUpdatedState(reorderEnabled)
    val currentOnReorder by rememberUpdatedState(onReorder)
    val currentOnDrop by rememberUpdatedState(onDropOnTab)
    val currentOnMenu by rememberUpdatedState(onMenu)
    val currentApps by rememberUpdatedState(apps)

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        contentPadding = PaddingValues(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items = order, key = { it.key() }) { app ->
            val k = app.key()
            var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            var iconBounds by remember { mutableStateOf<Rect?>(null) }
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            var launching by remember { mutableStateOf(false) }
            val isDragged = drag.app?.key() == k
            val scale by animateFloatAsState(
                targetValue = when {
                    !anim -> 1f
                    launching -> 1.18f
                    pressed -> 0.86f
                    else -> 1f
                },
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 900f),
                label = "iconScale"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .then(if (anim) Modifier.animateItem() else Modifier)
                    .onGloballyPositioned { coords = it; itemBounds[k] = it.boundsInRoot() }
                    .graphicsLayer { alpha = if (isDragged) 0.25f else 1f }
                    .clip(RoundedCornerShape(14.dp))
                    .pointerInput(k) {
                        var moved = false
                        var start = Offset.Zero
                        var lastTarget: String? = null
                        detectDragGesturesAfterLongPress(
                            onDragStart = { off ->
                                moved = false
                                lastTarget = null
                                start = coords?.localToRoot(off) ?: Offset.Zero
                                drag.pointer = start
                                drag.app = app
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                drag.pointer += amount
                                if (!moved && (drag.pointer - start).getDistance() > viewConfiguration.touchSlop * 2) moved = true
                                if (!moved) return@detectDragGesturesAfterLongPress
                                val tab = drag.tabBounds.entries.firstOrNull { it.value.contains(drag.pointer) }?.key
                                if (tab != drag.hoverTabId) {
                                    drag.hoverTabId = tab
                                    if (tab != null) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (reorder && tab == null) {
                                    val target = itemBounds.entries
                                        .firstOrNull { it.key != k && it.value.contains(drag.pointer) }?.key
                                    if (target != null && target != lastTarget) {
                                        val from = order.indexOfFirst { it.key() == k }
                                        val to = order.indexOfFirst { it.key() == target }
                                        if (from >= 0 && to >= 0) {
                                            order = order.toMutableList().apply { add(to, removeAt(from)) }
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                    lastTarget = target
                                }
                            },
                            onDragEnd = {
                                val tab = drag.hoverTabId
                                when {
                                    !moved -> currentOnMenu(app)
                                    tab != null -> currentOnDrop(app, tab)
                                    reorder -> currentOnReorder(order.map { it.key() })
                                }
                                drag.reset()
                            },
                            onDragCancel = {
                                order = currentApps
                                drag.reset()
                            }
                        )
                    }
                    .clickable(interactionSource = interaction, indication = LocalIndication.current) {
                        if (anim) {
                            launching = true
                            scope.launch { delay(110); onLaunch(app, iconBounds) }
                        } else onLaunch(app, iconBounds)
                    }
                    .padding(vertical = 6.dp, horizontal = 2.dp)
            ) {
                Image(
                    bitmap = iconFor(app),
                    contentDescription = app.label,
                    colorFilter = iconFilter,
                    modifier = Modifier
                        .onGloballyPositioned { iconBounds = it.boundsInWindow() }
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .size(46.dp)
                        .clip(iconShape)
                )
                if (showNames) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = app.label,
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

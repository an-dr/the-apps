package com.quickdrawer.app.ui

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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.quickdrawer.app.Widgets
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.DashGrid
import com.quickdrawer.app.data.DashItem
import kotlin.math.roundToInt

/** Where the area sits on screen, so app drags from the grid below can drop into a cell. */
data class DashTarget(val bounds: Rect, val cellW: Float, val cellH: Float, val rows: Int)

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
    tinted: Boolean,
    apps: Map<String, AppEntry>,
    iconFor: (AppEntry) -> ImageBitmap,
    iconSize: Dp,
    drag: DragState,
    gestureBounds: MutableMap<Int, Rect>,
    onLaunch: (AppEntry, Rect?) -> Unit,
    onUpdate: (DashItem) -> Unit,
    onRemove: (DashItem) -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var selected by remember { mutableStateOf<String?>(null) }
    val allRows = maxOf(rows, items.maxOfOrNull { it.y + it.h } ?: 0)
    val currentItems by rememberUpdatedState(items)

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(22.dp))
            .then(if (tinted) Modifier.background(Color.Black.copy(alpha = 0.22f)) else Modifier)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { selected = null }
            .padding(4.dp)
    ) {
        val cellW = maxWidth / DashGrid.COLS
        val cellWpx = with(density) { cellW.toPx() }
        val cellHpx = with(density) { cellH.toPx() }
        Box(
            Modifier
                .fillMaxWidth()
                .height(cellH * allRows)
                .onGloballyPositioned {
                    val b = it.boundsInRoot()
                    gestureBounds[-1] = b
                    drag.dashTarget = DashTarget(b, cellWpx, cellHpx, allRows)
                }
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
            if (items.isEmpty()) {
                Text(
                    "Drag apps here or add widgets from the group menu",
                    color = TextSecondary, fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.Center).padding(16.dp)
                )
            }

            items.forEach { item ->
                key(item.id) {
                    var move by remember { mutableStateOf(Offset.Zero) }
                    var grow by remember { mutableStateOf(Offset.Zero) }
                    var iconBounds by remember { mutableStateOf<Rect?>(null) }
                    val isSel = selected == item.id
                    val lift by animateFloatAsState(if (isSel) 1.04f else 1f, label = "lift")
                    val shownW = (item.w + (grow.x / cellWpx)).coerceAtLeast(1f)
                    val shownH = (item.h + (grow.y / cellHpx)).coerceAtLeast(1f)
                    Box(
                        Modifier
                            .offset(cellW * item.x, cellH * item.y)
                            .graphicsLayer {
                                translationX = move.x; translationY = move.y
                                scaleX = lift; scaleY = lift
                            }
                            .size(cellW * shownW, cellH * shownH)
                            .padding(4.dp)
                            .pointerInput(item.id) {
                                // Runs before the widget: tap on apps launches, long-press selects + drags to move
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    var moved = false
                                    val long = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                        while (true) {
                                            val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                                            if (!ch.pressed) break
                                            if ((ch.position - down.position).getDistance() > viewConfiguration.touchSlop) { moved = true; break }
                                        }
                                        false
                                    } ?: true
                                    if (!long) {
                                        if (!moved && item.isApp) apps[item.appKey]?.let { onLaunch(it, iconBounds) }
                                        return@awaitEachGesture
                                    }
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selected = item.id
                                    while (true) {
                                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        ev.changes.forEach { it.consume() }
                                        if (!ch.pressed) break
                                        move += ch.positionChange()
                                    }
                                    if (move != Offset.Zero) {
                                        val nx = (item.x + move.x / cellWpx).roundToInt()
                                        val ny = (item.y + move.y / cellHpx).roundToInt()
                                        if ((nx != item.x || ny != item.y) &&
                                            DashGrid.fits(currentItems, item.id, nx, ny, item.w, item.h, allRows + 1)
                                        ) onUpdate(item.copy(x = nx, y = ny))
                                        move = Offset.Zero
                                    }
                                }
                            }
                            .then(if (isSel) Modifier.border(2.dp, Accent, RoundedCornerShape(18.dp)) else Modifier)
                            .clip(RoundedCornerShape(18.dp))
                    ) {
                        if (item.isApp) {
                            val app = apps[item.appKey]
                            if (app != null) Image(
                                iconFor(app), app.label,
                                Modifier
                                    .align(Alignment.Center)
                                    .size(iconSize)
                                    .onGloballyPositioned { iconBounds = it.boundsInWindow() }
                            )
                        } else {
                            WidgetView(item.widgetId, cellW * shownW, cellH * shownH)
                        }
                    }
                    if (isSel) {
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
                        // resize handle (widgets only)
                        if (!item.isApp) Box(
                            Modifier
                                .offset(cellW * (item.x + item.w) - 22.dp, cellH * (item.y + item.h) - 22.dp)
                                .graphicsLayer { translationX = grow.x; translationY = grow.y }
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Accent)
                                .pointerInput(item.id) {
                                    detectDragGestures(
                                        onDrag = { ch, amount -> ch.consume(); grow += amount },
                                        onDragEnd = {
                                            val nw = (item.w + grow.x / cellWpx).roundToInt().coerceIn(1, DashGrid.COLS - item.x)
                                            val nh = (item.h + grow.y / cellHpx).roundToInt().coerceIn(1, 6)
                                            if ((nw != item.w || nh != item.h) &&
                                                DashGrid.fits(currentItems, item.id, item.x, item.y, nw, nh, allRows + 2)
                                            ) onUpdate(item.copy(w = nw, h = nh))
                                            grow = Offset.Zero
                                        },
                                        onDragCancel = { grow = Offset.Zero }
                                    )
                                }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun key(k: Any, content: @Composable () -> Unit) = androidx.compose.runtime.key(k) { content() }

@Composable
private fun WidgetView(id: Int, w: Dp, h: Dp) {
    val ctx = LocalContext.current
    val info = remember(id) { Widgets.info(ctx, id) }
    if (info == null) {
        Box(Modifier.fillMaxSize().background(SearchBg), contentAlignment = Alignment.Center) {
            Text("Widget unavailable", color = TextSecondary, fontSize = 12.sp)
        }
        return
    }
    AndroidView(
        factory = { c -> Widgets.host(c).createView(c, id, info).apply { setPadding(0, 0, 0, 0) } },
        update = { v -> v.reportSize(w.value, h.value) },
        modifier = Modifier.fillMaxSize()
    )
}

private fun AppWidgetHostView.reportSize(wDp: Float, hDp: Float) {
    if (android.os.Build.VERSION.SDK_INT >= 31) {
        updateAppWidgetSize(Bundle(), listOf(SizeF(wDp, hDp)))
    } else {
        @Suppress("DEPRECATION")
        updateAppWidgetSize(null, wDp.toInt(), hDp.toInt(), wDp.toInt(), hDp.toInt())
    }
}

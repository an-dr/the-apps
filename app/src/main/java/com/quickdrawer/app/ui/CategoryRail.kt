package com.quickdrawer.app.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.CategoryDef

private enum class PressResult { UP, MOVED, LONG, CANCEL }

/**
 * Group tabs with one gesture handler for the whole rail:
 * - touch: selects the tab under the finger immediately
 * - slide (slideToSelect): selection follows the finger, snapping to the nearest tab
 * - swipe up out of a horizontal rail: [onPullUp] with the distance above it, then [onPullEnd]
 * - long-press + release: group menu
 * - long-press + drag: reorder groups
 * [rows]: 1, 2, or 0 = auto (2 when tabs would be cramped). For a vertical rail these are columns.
 */
@Composable
fun CategoryRail(
    categories: List<CategoryDef>,
    selectedId: String,
    vertical: Boolean,
    slideToSelect: Boolean,
    showNames: Boolean,
    rows: Int,
    onSelect: (CategoryDef) -> Unit,
    onLongPress: (CategoryDef) -> Unit,
    onReorder: (List<String>) -> Unit,
    animate: Boolean = true,
    tabBounds: MutableMap<String, Rect> = remember { mutableStateMapOf() },
    hoverId: String? = null,
    edgeInset: Dp = 8.dp,
    onPullUp: ((Float) -> Unit)? = null,
    onPullEnd: () -> Unit = {}
) {
    var order by remember(categories) { mutableStateOf(categories) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var railOrigin by remember { mutableStateOf(Offset.Zero) }
    val haptic = LocalHapticFeedback.current
    val currentSelected by rememberUpdatedState(selectedId)
    val onSelectState by rememberUpdatedState(onSelect)
    val onLongPressState by rememberUpdatedState(onLongPress)
    val onReorderState by rememberUpdatedState(onReorder)
    val slideState by rememberUpdatedState(slideToSelect)
    val onPullUpState by rememberUpdatedState(if (vertical) null else onPullUp)
    val onPullEndState by rememberUpdatedState(onPullEnd)

    tabBounds.keys.retainAll(categories.map { it.id }.toSet())

    fun nearest(p: Offset): String? {
        tabBounds.entries.firstOrNull { it.value.contains(p) }?.let { return it.key }
        return tabBounds.entries.minByOrNull { (it.value.center - p).getDistanceSquared() }?.key
    }

    fun select(id: String?) {
        if (id == null || id == currentSelected) return
        order.firstOrNull { it.id == id }?.let {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSelectState(it)
        }
    }

    val gesture = Modifier.pointerInput(categories) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val selectedBefore = currentSelected
            val startId = nearest(down.position + railOrigin)
            select(startId) // instant response on touch
            val slop = viewConfiguration.touchSlop * 0.6f

            val result = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var r = PressResult.CANCEL
                while (true) {
                    val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    if (ch == null) { r = PressResult.CANCEL; break }
                    if (!ch.pressed) { r = PressResult.UP; break }
                    if ((ch.position - down.position).getDistance() > slop) { r = PressResult.MOVED; break }
                }
                r
            } ?: PressResult.LONG

            when (result) {
                PressResult.MOVED -> if (slideState) {
                    // The rail moves with the drawer during a pull, so follow the finger by its
                    // movement rather than by its position inside the rail
                    var y = currentEvent.changes.firstOrNull { it.id == down.id }?.position?.y ?: down.position.y
                    var pulling = false
                    try {
                        while (true) {
                            val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            y += ch.position.y - ch.previousPosition.y
                            ch.consume()
                            val pull = onPullUpState
                            if (!pulling && y < 0f && pull != null) {
                                pulling = true
                                select(selectedBefore) // the touch was a pull, not a tab choice
                            }
                            if (pulling) pull?.invoke(maxOf(0f, -y)) else select(nearest(ch.position + railOrigin))
                        }
                    } finally {
                        if (pulling) onPullEndState()
                    }
                }
                PressResult.LONG -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    draggingId = startId
                    var reordered = false
                    var moved = false
                    while (true) {
                        val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        ch.consume()
                        if (!moved && (ch.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                        if (!moved || startId == null) continue
                        val p = ch.position + railOrigin
                        val over = tabBounds.entries.firstOrNull { it.key != startId && it.value.contains(p) }?.key ?: continue
                        val from = order.indexOfFirst { it.id == startId }
                        val to = order.indexOfFirst { it.id == over }
                        if (from >= 0 && to >= 0) {
                            order = order.toMutableList().apply { add(to, removeAt(from)) }
                            reordered = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                    draggingId = null
                    if (reordered) onReorderState(order.map { it.id })
                    else if (!moved) order.firstOrNull { it.id == startId }?.let(onLongPressState)
                }
                else -> Unit
            }
        }
    }

    val tab: @Composable (CategoryDef, Dp, Dp) -> Unit = { cat, w, h ->
        val selected = cat.id == selectedId
        val hovered = cat.id == hoverId
        val dragging = cat.id == draggingId
        val own = cat.color?.let { Color(it) }
        val hi = own ?: Accent
        val bg by animateColorAsState(
            when {
                hovered || dragging -> hi.copy(alpha = 0.45f)
                selected -> hi.copy(alpha = 0.22f)
                else -> Color.Transparent
            },
            tween(if (animate) 140 else 0), label = "tabBg"
        )
        val tint by animateColorAsState(
            if (selected) hi else own?.copy(alpha = 0.75f) ?: TextSecondary,
            tween(if (animate) 140 else 0), label = "tabTint"
        )
        val tabScale by animateFloatAsState(
            when {
                hovered || dragging -> 1.25f
                selected && animate -> 1.08f
                else -> 1f
            },
            spring(dampingRatio = 0.5f, stiffness = 900f), label = "tabScale"
        )
        val showLabel = showNames && cat.name.isNotBlank() && w >= 50.dp && h >= 48.dp
        val iconSize = minOf(22.dp, minOf(w, h) * 0.5f)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .width(w)
                .height(h)
                .padding(2.dp)
                .onGloballyPositioned { tabBounds[cat.id] = it.boundsInRoot() }
                .clip(RoundedCornerShape(14.dp))
                .background(bg)
                // touches are handled by the whole rail; this is what screen readers see and press
                .semantics(mergeDescendants = true) {
                    contentDescription = cat.name.ifBlank { cat.iconKey }
                    role = Role.Tab
                    this.selected = selected
                    onClick { onSelectState(cat); true }
                    onLongClick("Group menu") { onLongPressState(cat); true }
                }
        ) {
            Icon(
                imageVector = iconForKey(cat.iconKey),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(iconSize).graphicsLayer { scaleX = tabScale; scaleY = tabScale }
            )
            if (showLabel) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = cat.name,
                    color = if (selected) TextPrimary else TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        }
    }

    val n = order.size.coerceAtLeast(1)
    if (vertical) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxHeight()
                .background(RailBg)
                .padding(vertical = edgeInset, horizontal = 4.dp)
                .onGloballyPositioned { railOrigin = it.positionInRoot() }
                .then(gesture),
            contentAlignment = Alignment.TopCenter
        ) {
            val r = when (rows) { 1, 2 -> rows; else -> if (maxHeight / n < 44.dp) 2 else 1 }
            val perCol = (n + r - 1) / r
            val colW = if (r == 1) 58.dp else 46.dp
            val slice = minOf(maxHeight / perCol, 68.dp)
            Row {
                order.chunked(perCol).forEach { col ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { col.forEach { tab(it, colW, slice) } }
                }
            }
        }
    } else {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .background(RailBg)
                .padding(horizontal = edgeInset, vertical = (edgeInset * 0.5f).coerceAtLeast(4.dp))
                .onGloballyPositioned { railOrigin = it.positionInRoot() }
                .then(gesture)
        ) {
            val r = when (rows) { 1, 2 -> rows; else -> if (maxWidth / n < 48.dp) 2 else 1 }
            val perRow = (n + r - 1) / r
            val rowH = if (r == 1) 56.dp else 42.dp
            val slice = minOf(maxWidth / perRow, 96.dp)
            Column {
                order.chunked(perRow).forEach { row ->
                    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        row.forEach { tab(it, slice, rowH) }
                    }
                }
            }
        }
    }
}

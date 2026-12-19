package com.quickdrawer.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.CategoryDef

/**
 * Category tabs. Vertical (left/right) or horizontal (top/bottom).
 * With [slideToSelect], touching and dragging along the rail selects whichever
 * tab is under the finger (with a haptic tick), like a scrubber. Plain taps and
 * long-presses still work; the slide only kicks in once the finger moves past touch slop.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CategoryRail(
    categories: List<CategoryDef>,
    selectedId: String,
    vertical: Boolean,
    slideToSelect: Boolean,
    showNames: Boolean,
    animate: Boolean = true,
    tabBounds: MutableMap<String, Rect> = remember { mutableStateMapOf() },
    hoverId: String? = null,
    onSelect: (CategoryDef) -> Unit,
    onLongPress: (CategoryDef) -> Unit
) {
    val itemBounds = tabBounds
    var railOrigin by remember { mutableStateOf(Offset.Zero) }
    val haptic = LocalHapticFeedback.current
    val currentCategories by rememberUpdatedState(categories)
    val currentSelected by rememberUpdatedState(selectedId)
    val currentOnSelect by rememberUpdatedState(onSelect)

    val slideModifier = if (slideToSelect) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var dragging = false
                var lastId: String? = null
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    if (!dragging && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        dragging = true
                    }
                    if (dragging) {
                        change.consume() // cancels child click / long-press
                        val p = change.position + railOrigin
                        val hitId = itemBounds.entries.firstOrNull { it.value.contains(p) }?.key
                        if (hitId != null && hitId != lastId) {
                            lastId = hitId
                            if (hitId != currentSelected) {
                                currentCategories.firstOrNull { it.id == hitId }?.let {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnSelect(it)
                                }
                            }
                        }
                    }
                }
            }
        }
    } else Modifier

    // Prune bounds of deleted categories
    itemBounds.keys.retainAll(categories.map { it.id }.toSet())

    // Every tab gets an equal slice of the rail (capped), so all groups always fit.
    val tab: @Composable (CategoryDef, Dp) -> Unit = { cat, slice ->
        val selected = cat.id == selectedId
        val hovered = cat.id == hoverId
        val bg by animateColorAsState(if (hovered) Accent.copy(alpha = 0.45f) else if (selected) Accent.copy(alpha = 0.22f) else Color.Transparent, tween(if (animate) 180 else 0), label = "tabBg")
        val tint by animateColorAsState(if (selected) Accent else TextSecondary, tween(if (animate) 180 else 0), label = "tabTint")
        val tabScale by animateFloatAsState(if (hovered) 1.3f else if (selected && animate) 1.08f else 1f, spring(dampingRatio = 0.5f, stiffness = 700f), label = "tabScale")
        val showLabel = showNames && cat.name.isNotBlank() && slice >= (if (vertical) 50.dp else 52.dp)
        val iconSize = minOf(22.dp, slice * 0.45f)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .then(if (vertical) Modifier.width(58.dp).height(slice) else Modifier.width(slice).fillMaxHeight())
                .padding(2.dp)
                .onGloballyPositioned { itemBounds[cat.id] = it.boundsInRoot() }
                .clip(RoundedCornerShape(14.dp))
                .background(bg)
                .combinedClickable(
                    onClick = { onSelect(cat) },
                    onLongClick = { onLongPress(cat) }
                )
        ) {
            Icon(
                imageVector = iconForKey(cat.iconKey),
                contentDescription = cat.name.ifBlank { cat.iconKey },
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

    val n = categories.size.coerceAtLeast(1)
    if (vertical) {
        BoxWithConstraints(
            modifier = Modifier
                .width(66.dp)
                .fillMaxHeight()
                .background(RailBg)
                .padding(vertical = 8.dp)
                .onGloballyPositioned { railOrigin = it.positionInRoot() }
                .then(slideModifier),
            contentAlignment = Alignment.TopCenter
        ) {
            val slice = minOf(maxHeight / n, 68.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) { categories.forEach { tab(it, slice) } }
        }
    } else {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(RailBg)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .onGloballyPositioned { railOrigin = it.positionInRoot() }
                .then(slideModifier)
        ) {
            val slice = minOf(maxWidth / n, 96.dp)
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth().fillMaxHeight()
            ) { categories.forEach { tab(it, slice) } }
        }
    }
}

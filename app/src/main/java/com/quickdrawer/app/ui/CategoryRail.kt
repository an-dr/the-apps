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
    onLongPress: (CategoryDef) -> Unit,
    onAddClick: () -> Unit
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

    val tab: @Composable (CategoryDef) -> Unit = { cat ->
        val selected = cat.id == selectedId
        val hovered = cat.id == hoverId
        val bg by animateColorAsState(if (hovered) Accent.copy(alpha = 0.45f) else if (selected) Accent.copy(alpha = 0.22f) else Color.Transparent, tween(if (animate) 180 else 0), label = "tabBg")
        val tint by animateColorAsState(if (selected) Accent else TextSecondary, tween(if (animate) 180 else 0), label = "tabTint")
        val tabScale by animateFloatAsState(if (hovered) 1.3f else if (selected && animate) 1.08f else 1f, spring(dampingRatio = 0.5f, stiffness = 700f), label = "tabScale")
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(if (vertical) 54.dp else 60.dp)
                .onGloballyPositioned { itemBounds[cat.id] = it.boundsInRoot() }
                .clip(RoundedCornerShape(14.dp))
                .background(bg)
                .combinedClickable(
                    onClick = { onSelect(cat) },
                    onLongClick = { onLongPress(cat) }
                )
                .padding(vertical = if (showNames) 8.dp else 12.dp, horizontal = 2.dp)
        ) {
            Icon(
                imageVector = iconForKey(cat.iconKey),
                contentDescription = cat.name.ifBlank { cat.iconKey },
                tint = tint,
                modifier = Modifier.size(22.dp).graphicsLayer { scaleX = tabScale; scaleY = tabScale }
            )
            if (showNames && cat.name.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = cat.name,
                color = if (selected) TextPrimary else TextSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            }
        }
    }

    val addButton: @Composable () -> Unit = {
        IconButton(
            onClick = onAddClick,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(SearchBg)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add group", tint = Accent)
        }
    }

    // Prune bounds of deleted categories
    itemBounds.keys.retainAll(categories.map { it.id }.toSet())

    if (vertical) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(66.dp)
                .fillMaxHeight()
                .background(RailBg)
                .padding(vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { railOrigin = it.positionInRoot() }
                    .then(slideModifier)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) { categories.forEach { tab(it) } }
            }
            Spacer(Modifier.height(6.dp))
            addButton()
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .background(RailBg)
                .padding(horizontal = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { railOrigin = it.positionInRoot() }
                    .then(slideModifier)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) { categories.forEach { tab(it) } }
            }
            Spacer(Modifier.width(6.dp))
            addButton()
        }
    }
}

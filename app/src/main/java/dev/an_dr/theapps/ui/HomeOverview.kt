package dev.an_dr.theapps.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import dev.an_dr.theapps.data.HomeLayout
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Where the pages are while the home screen turns into the overview: [over] goes from 0, the home screen, to 1. The pages
 * themselves are moved, so what is seen there is always what is on them. [area] is what of the [screen] a page fills.
 */
internal data class OverviewPlace(val area: Rect, val screen: Size, val pageWidth: Float, val gap: Float) {
    private val small = minOf(0.56f * screen.width / area.width, 0.62f * screen.height / area.height)
    fun scale(over: Float) = lerp(1f, small, over)
    /** From one page to the next. */
    fun step(over: Float) = lerp(pageWidth, area.width * small + gap, over)
    /** [offset]: how many pages it is after the one in the middle. */
    fun card(offset: Float, over: Float): Rect {
        val s = scale(over)
        val c = Offset(lerp(area.center.x, screen.width / 2, over) + offset * step(over), lerp(area.center.y, screen.height / 2, over))
        return Rect(c - Offset(area.width * s / 2, area.height * s / 2), Size(area.width * s, area.height * s))
    }
}

private fun PointerEvent.fingers() = changes.filter { it.pressed }
internal fun PointerEvent.twoFingers() = fingers().size > 1
private fun PointerEvent.spread() = fingers().let { (it[0].position - it[1].position).getDistance() }

/** Tells how far apart two fingers are, 1 being where they began, until one is lifted. Nobody else gets to see them. */
internal suspend fun AwaitPointerEventScope.pinch(first: PointerEvent, onChange: (Float) -> Unit) {
    val from = first.spread().coerceAtLeast(1f)
    var ev = first; var two = true
    while (true) {
        ev.changes.forEach { it.consume() }
        if (ev.fingers().isEmpty()) return
        if (!ev.twoFingers()) two = false
        if (two) onChange(ev.spread() / from)
        ev = awaitPointerEvent(PointerEventPass.Initial)
    }
}

/** Two fingers, on the home screen and before anything on it gets to know: see [pinch]. */
internal fun Modifier.pinchIn(may: () -> Boolean, onStart: () -> Unit, onChange: (Float) -> Unit, onEnd: () -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Initial)
            if (ev.changes.none { it.pressed }) return@awaitEachGesture
            if (ev.twoFingers() && may()) { onStart(); pinch(ev, onChange); onEnd(); return@awaitEachGesture }
        }
    }
}

/** What belongs to the pages in the overview: names, buttons, and a place at both ends for a new one. */
@Composable
internal fun HomeOverview(
    place: OverviewPlace, over: () -> Float, pager: HomePages, layout: HomeLayout, onDrag: (Float) -> Unit, onDragEnd: (Float) -> Unit, onPinch: (Float) -> Unit, onPinchEnd: () -> Unit,
    onOpen: (Int) -> Unit, onClose: () -> Unit, onName: (Int) -> Unit, onHome: (Int) -> Unit, onDelete: (Int) -> Unit, onAdd: (Int) -> Unit
) {
    val placeNow by rememberUpdatedState(place)
    /** Puts something next to the card of a page. */
    fun Modifier.by(page: Int, spot: (Rect, IntSize) -> Offset) = layout { m, c ->
        val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
        layout(c.maxWidth, c.maxHeight) {
            val at = spot(placeNow.card(page - pager.position, over()), IntSize(p.width, p.height))
            p.place(at.x.roundToInt(), at.y.roundToInt())
        }
    }
    val full = place.card(0f, 1f)
    val (w, h) = with(LocalDensity.current) { full.width.toDp() to full.height.toDp() }
    val below = with(LocalDensity.current) { 10.dp.toPx() }
    val quiet = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = (over() * 2f - 1f).coerceAtLeast(0f) }.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val speed = VelocityTracker(); var drags = false
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    if (!drags && ev.twoFingers()) { pinch(ev, onPinch); onPinchEnd(); return@awaitEachGesture }
                    val ch = ev.changes.firstOrNull { it.id == down.id }
                    if (ch == null || !ch.pressed) { if (drags) { ch?.consume(); onDragEnd(-speed.calculateVelocity().x / placeNow.step(1f)) }; return@awaitEachGesture }
                    speed.addPosition(ch.uptimeMillis, ch.position)
                    if (!drags && abs(ch.position.x - down.position.x) > viewConfiguration.touchSlop) drags = true
                    if (drags) { onDrag(-(ch.position.x - ch.previousPosition.x) / placeNow.step(1f)); ev.changes.forEach { it.consume() } }
                }
            }
        }.clickable(quiet, null, onClickLabel = "Close", onClick = onClose)
    ) {
        for (page in 0 until layout.pages) key(page) {
            val name = pageName(layout.pageNames, page)
            val home = page == layout.home
            Box(Modifier.by(page) { card, _ -> card.topLeft }.size(w, h).clickable(remember { MutableInteractionSource() }, null) { onOpen(page) }.semantics { contentDescription = "Open $name" })
            Row(
                Modifier.by(page) { card, s -> Offset(card.right - s.width, card.top - s.height) }.widthIn(max = w).heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp)).clickable { onName(page) }.padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                if (home) Icon(Icons.Rounded.Home, "Home page", tint = Color.White, modifier = Modifier.size(18.dp))
                if (layout.nameOf(page).isEmpty()) Icon(Icons.Rounded.Edit, "Give $name a name", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                else Text(name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.by(page) { card, s -> Offset(card.center.x - s.width / 2, card.bottom + below) }, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (!home) RoundButton(Icons.Rounded.Home, "Make $name the home page") { onHome(page) }
                if (layout.pages > 1 && !layout.locked) RoundButton(Icons.Rounded.Delete, "Delete $name") { onDelete(page) }
            }
        }
        // only the near end of these is seen next to the first and the last page
        if (!layout.locked) for (at in listOf(0, layout.pages)) {
            val before = at == 0
            Box(
                Modifier.by(if (before) -1 else at) { card, _ -> card.topLeft }.size(w, h).clip(RoundedCornerShape(CARD)).background(Color.White.copy(alpha = 0.08f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(CARD)).clickable { onAdd(at) }.semantics { contentDescription = if (before) "Add a page before" else "Add a page after" }
            ) {
                Column(Modifier.align(if (before) Alignment.CenterEnd else Alignment.CenterStart).width(68.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(30.dp))
                    Text("Add", color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }
}

/** Corners of a page in the overview. */
internal val CARD = 24.dp

@Composable
private fun RoundButton(icon: ImageVector, what: String, onClick: () -> Unit) = Box(
    Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).clickable(onClick = onClick), contentAlignment = Alignment.Center
) { Icon(icon, what, tint = Color.White, modifier = Modifier.size(22.dp)) }

private fun many(n: Int, what: String) = if (n == 1) "1 $what" else "$n ${what}s"

/** Says what goes with a page. Widgets are lost for good, so that has to be confirmed separately. */
@Composable
internal fun PageDeleteDialog(layout: HomeLayout, page: Int, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val items = layout.items.filter { it.page == page }
    val widgets = items.sumOf { it.widgetIds.size }
    val there = listOf(items.count { it.isApp } to "app", items.count { it.isFolder } to "folder", widgets to "widget").filter { it.first > 0 }.map { many(it.first, it.second) }
    var sure by remember { mutableStateOf(widgets == 0) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = DialogBg, titleContentColor = TextPrimary,
        title = { Text("Delete \"${pageName(layout.pageNames, page)}\"?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("On this page: ${there.joinToString(", ")}.${if (items.any { !it.isWidget }) " The apps stay installed and in the drawer." else ""}${if (page == layout.home) " It is your home page; the one next to it takes over." else ""}", color = TextPrimary, fontSize = 15.sp)
                if (widgets > 0) Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).toggleable(sure, role = Role.Checkbox) { sure = it }.padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(sure, null, colors = CheckboxDefaults.colors(checkedColor = Accent))
                    Text("I understand that ${if (widgets == 1) "the widget" else "the $widgets widgets"} and ${if (widgets == 1) "its" else "their"} settings will be deleted", color = TextPrimary, fontSize = 14.sp)
                }
            }
        },
        confirmButton = { TextButton({ if (sure) { onDelete(); onDismiss() } }, enabled = sure) { Text("Delete", color = if (sure) Color(0xFFE5484D) else TextSecondary.copy(alpha = 0.5f)) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = TextSecondary) } }
    )
}

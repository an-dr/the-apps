package com.quickdrawer.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import com.quickdrawer.app.data.AppEntry

/** One icon on its way. Where it goes is asked for on every frame: its new place may still be moving itself. */
internal class Flight(val app: AppEntry, val from: Rect, /** Shrinks into the folder. */ val vanish: Boolean = false, val to: () -> Rect?)

/**
 * A folder being made out of icons, or coming apart into them. It is drawn over the real items, which stay
 * hidden ([shows]) until it is done and then take over at exactly the same places.
 */
internal class FolderMorph(
    val creating: Boolean, private val hides: Set<String>, val look: FolderLook, val shape: Shape,
    /** The folder's background; null when the folder was there before and stays. */
    val plate: (() -> Rect?)?,
    val flights: List<Flight>,
    /** The item ends up looking different from the flying icon, so they fade into each other. */
    private val soft: Boolean = false
) {
    val progress = Animatable(0f)

    /** How visible the real item [key] is. */
    fun shows(key: String): Float = if (key !in hides) 1f else if (soft) ((progress.value - 0.6f) / 0.4f).coerceIn(0f, 1f) else 0f
    fun iconAlpha(): Float = if (soft) 1f - shows(hides.first()) else 1f
}

internal fun List<FolderMorph>.shows(key: String): Float = minOfOrNull { it.shows(key) } ?: 1f

internal fun Rect.scaled(by: Float) = Rect(center - Offset(width * by / 2, height * by / 2), Size(width * by, height * by))
internal fun Rect.square() = Rect(center - Offset(minDimension / 2, minDimension / 2), Size(minDimension, minDimension))

internal fun DrawScope.folderPlate(r: Rect, look: FolderLook, shape: Shape, alpha: Float) {
    if (alpha <= 0f || r.width <= 0f) return
    withTransform({ translate(r.left, r.top) }) {
        val outline = shape.createOutline(r.size, layoutDirection, this)
        drawOutline(outline, if (look.fill == Color.Unspecified) SearchBg else look.fill, alpha = alpha)
        look.outline?.let { drawOutline(outline, it.brush, alpha = alpha, style = Stroke(it.width.toPx())) }
    }
}

/** While an app is held over another one: the folder they would make, already showing behind it. */
internal fun Modifier.formingFolder(look: FolderLook, amount: () -> Float): Modifier = drawBehind {
    val t = amount()
    if (t > 0f) folderPlate(Rect(Offset.Zero, size).scaled(0.7f + FORMING_PLATE_EXTRA * t), look, look.shape ?: RoundedCornerShape(28), t.coerceIn(0f, 1f))
}

/** Size of an icon while the folder forms around it. */
internal const val FORMING_ICON = 0.55f
private const val FORMING_PLATE = 1.2f
private const val FORMING_PLATE_EXTRA = FORMING_PLATE - 0.7f

@Composable
internal fun MorphLayer(morphs: List<FolderMorph>, iconFor: (AppEntry) -> ImageBitmap, iconFilter: ColorFilter? = null, turn: () -> Float = { 0f }, onDone: (FolderMorph) -> Unit) {
    morphs.forEach { m -> key(m) {
        val icons = remember(m) { m.flights.map { iconFor(it.app) } }
        val origin = remember { floatArrayOf(0f, 0f) }
        LaunchedEffect(m) {
            m.progress.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 240f))
            onDone(m)
        }
        Canvas(Modifier.fillMaxSize().onGloballyPositioned { it.positionInRoot().let { p -> origin[0] = p.x; origin[1] = p.y } }) {
            val p = m.progress.value
            withTransform({ translate(-origin[0], -origin[1]) }) {
                m.plate?.invoke()?.let { r ->
                    if (m.creating) folderPlate(r.scaled(FORMING_PLATE + (1f - FORMING_PLATE) * p), m.look, m.shape, (p * 4f).coerceIn(0.6f, 1f))
                    else folderPlate(r.scaled(1f + 0.35f * p), m.look, m.shape, (1f - 1.7f * p).coerceIn(0f, 1f))
                }
                m.flights.forEachIndexed { i, f ->
                    val to = f.to()
                    val r = if (to == null) f.from else lerpRect(f.from, to, p)
                    val alpha = (if (f.vanish || to == null) 1f - p else 1f) * m.iconAlpha()
                    val icon = icons[i]
                    withTransform({ rotate(turn(), r.center); translate(r.left, r.top); scale(r.width / icon.width, r.height / icon.height, Offset.Zero) }) {
                        drawImage(icon, alpha = alpha.coerceIn(0f, 1f), colorFilter = iconFilter)
                    }
                }
            }
        }
    } }
}

/**
 * What to animate when a list of icons changes from [old] to [new]: new folders, folders that are gone, and the app
 * just [dropped] into a folder that was there. [at] is where an icon was before the change and is asked again
 * for where it is now.
 */
internal fun folderChanges(
    old: List<GridItem>, new: List<GridItem>, look: FolderLook, dropped: Pair<String, Rect>?, at: (String) -> Rect?
): List<FolderMorph> {
    val before = old.associateBy { it.key }
    val now = new.associateBy { it.key }
    val shape = look.shape ?: RoundedCornerShape(28)
    val made = new.filterIsInstance<FolderItem>().mapNotNull { f ->
        val was = before[f.key] as? FolderItem
        if (was != null) {
            val app = f.apps.firstOrNull { it.key() == dropped?.first && was.apps.none { a -> a.key() == it.key() } } ?: return@mapNotNull null
            return@mapNotNull FolderMorph(true, emptySet(), look, shape, null, listOf(Flight(app, dropped!!.second, vanish = true) { at(f.key)?.scaled(0.3f) }))
        }
        val flights = f.apps.mapIndexedNotNull { i, a ->
            val k = a.key()
            // the one it was dropped on had already shrunk into the forming folder
            val from = dropped?.second?.takeIf { k == dropped.first } ?: if (k in before) at(k)?.let { if (dropped != null) it.scaled(FORMING_ICON) else it } else null
            from?.let { Flight(a, it) { at(f.key)?.let { tile -> previewRect(tile, i, look.style, f.apps.size) } } }
        }
        if (flights.isEmpty()) null else FolderMorph(true, setOf(f.key), look, shape, { at(f.key) }, flights)
    }
    val gone = old.filterIsInstance<FolderItem>().filter { it.key !in now }.mapNotNull { f ->
        val tile = at(f.key) ?: return@mapNotNull null
        val left = f.apps.withIndex().filter { it.value.key() in now && it.value.key() != dropped?.first }
        if (left.isEmpty()) null else FolderMorph(
            false, left.map { it.value.key() }.toSet(), look, shape, { tile },
            left.map { (i, a) -> Flight(a, previewRect(tile, i, look.style, f.apps.size)) { at(a.key()) } }
        )
    }
    return made + gone
}

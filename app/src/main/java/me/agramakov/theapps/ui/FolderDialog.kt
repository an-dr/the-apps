package me.agramakov.theapps.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.agramakov.theapps.data.AppEntry
import me.agramakov.theapps.data.DrawerConfig
import me.agramakov.theapps.data.FolderStyle
import me.agramakov.theapps.data.FolderView
import me.agramakov.theapps.data.openFolder
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t
internal fun lerpRect(a: Rect, b: Rect, t: Float) =
    Rect(lerpF(a.left, b.left, t), lerpF(a.top, b.top, t), lerpF(a.right, b.right, t), lerpF(a.bottom, b.bottom, t))

/** Where app #i sits inside the closed folder tile, so it can fly from there to its place in the open folder. */
internal fun previewRect(tile: Rect, i: Int, style: FolderStyle, count: Int): Rect {
    val s = tile.width
    fun sq(l: Float, t: Float, size: Float) = Rect(Offset(tile.left + l, tile.top + t), Size(size, size))
    val hidden = Rect(tile.center - Offset(s * 0.05f, s * 0.05f), Size(s * 0.1f, s * 0.1f))
    return when (style) {
        // Mirrors FolderIcon: rows are full width (left-aligned), and the used rows are centred vertically
        FolderStyle.GRID4 -> if (i < 4) {
            val mini = 0.33f * s; val gap = 0.06f * s; val off = 0.14f * s
            val rows = (minOf(count, 4) + 1) / 2
            val top = (s - (rows * mini + (rows - 1) * gap)) / 2f
            sq(off + (i % 2) * (mini + gap), top + (i / 2) * (mini + gap), mini)
        } else hidden
        FolderStyle.GRID9 -> if (i < 9) {
            val gap = 0.04f * s; val mini = (0.78f * s - 2 * gap) / 3; val off = 0.11f * s
            val rows = (minOf(count, 9) + 2) / 3
            val top = (s - (rows * mini + (rows - 1) * gap)) / 2f
            sq(off + (i % 3) * (mini + gap), top + (i / 3) * (mini + gap), mini)
        } else hidden
        FolderStyle.STACK -> if (i < 3) {
            val step = 0.12f * s; val off = 0.09f * s
            sq(off + step * (2 - i), off + step * i, 0.58f * s)
        } else hidden
        FolderStyle.FIRST -> if (i == 0) sq(0.16f * s, 0.16f * s, 0.68f * s) else hidden
    }
}

internal fun previewCount(style: FolderStyle) = when (style) {
    FolderStyle.GRID4 -> 4
    FolderStyle.GRID9 -> 9
    FolderStyle.STACK -> 3
    FolderStyle.FIRST -> 1
}

/** Size of the icons and names in an open folder. */
data class FolderIconsStyle(
    val iconSize: Dp = 48.dp,
    val labelSize: Int = 11,
    val labelLines: Int = 1,
    val showNames: Boolean = true
)

fun folderIcons(c: DrawerConfig): FolderIconsStyle = c.openFolder.let { v ->
    FolderIconsStyle(if (v.iconSize > 0) v.iconSize.dp else c.iconSize.dp, c.labelSize, c.labelLines, v.names ?: c.showAppNames)
}

internal fun folderColumns(view: FolderView, count: Int): Int =
    if (view.columns > 0) view.columns else if (count <= 4) count.coerceAtLeast(2) else 4

internal fun Modifier.folderWidth(view: FolderView, icons: FolderIconsStyle, count: Int): Modifier {
    val cols = folderColumns(view, count)
    return if (view.wide) fillMaxWidth(0.86f).widthIn(max = 460.dp)
    else fillMaxWidth(0.94f).wrapContentWidth().widthIn(max = (icons.iconSize + 34.dp) * cols + 32.dp).fillMaxWidth()
}

internal fun folderColour(view: FolderView): Color = (view.colour?.let { colourOf(it) } ?: SearchBg).copy(alpha = view.opacity)

/** Dragging an app out of an open folder. The folder disappears, but stays until [end] because the finger is on it. */
class FolderDragOut(
    val possible: () -> Boolean,
    val start: (AppEntry, Offset) -> Unit,
    val move: (Offset) -> Unit,
    /** False if the system took the gesture away. */
    val end: (dropped: Boolean) -> Unit
)

/**
 * Open folder. The folder tile (same shape and colour) grows into the card while each app icon travels from its
 * spot in the tile to its place in the grid; reversed on close. Every per-frame value is read in the draw/layer
 * phase, so the animation doesn't recompose or relayout.
 */
@Composable
fun FolderDialog(
    folder: FolderItem,
    iconFor: (AppEntry) -> ImageBitmap,
    iconFilter: ColorFilter?,
    iconShape: Shape,
    look: FolderLook,
    onLaunch: (AppEntry) -> Unit,
    /** Long-press released in place, unless there is a menu. */
    onRemoveApp: (AppEntry) -> Unit,
    /** Shows the app's menu on a long-press; null = none here. */
    onMenu: ((AppEntry) -> Unit)? = null,
    onMenuDismiss: () -> Unit = {},
    dragOut: FolderDragOut? = null,
    onRename: (String) -> Unit,
    origin: Rect?,
    border: BorderStroke?,
    view: FolderView = FolderView(),
    tileCornerFraction: Float = 0.28f,
    icons: FolderIconsStyle = FolderIconsStyle(),
    /** Where the apps are inside the closed folder, if it shows them in its own way. */
    starts: Map<String, Rect> = emptyMap(),
    /** Blur of the wallpaper behind it, in pixels, and whether the closed folder has some too. */
    blur: Int = 0, blurredClosed: Boolean = false,
    onDismiss: () -> Unit
) {
    var name by remember(folder.folder.id) { mutableStateOf(folder.folder.name) }
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    var cardBounds by remember { mutableStateOf<Rect?>(null) }
    val finalIcon = remember { mutableStateMapOf<String, Rect>() }
    val density = LocalDensity.current
    val cardRadiusPx = with(density) { view.corners.dp.toPx() }
    val topInset = androidx.compose.foundation.layout.WindowInsets.systemBars.getTop(density)
    val bottomInset = androidx.compose.foundation.layout.WindowInsets.systemBars.getBottom(density)

    LaunchedEffect(cardBounds != null) {
        if (cardBounds != null) progress.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 320f, visibilityThreshold = 0.002f))
    }
    val saveName = { if (name.trim() != folder.folder.name) onRename(name.trim()) }
    fun close(then: () -> Unit) {
        if (!closing) {
            closing = true
            saveName()
            scope.launch {
                progress.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
                onDismiss()
                then()
            }
        }
    }
    BackHandler { close {} }

    var out by remember { mutableStateOf(false) }
    val presence by androidx.compose.animation.core.animateFloatAsState(if (out) 0f else 1f, tween(120), label = "folderOut")
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val menuNow by androidx.compose.runtime.rememberUpdatedState(onMenu)
    val menuDismissNow by androidx.compose.runtime.rememberUpdatedState(onMenuDismiss)
    val removeNow by androidx.compose.runtime.rememberUpdatedState(onRemoveApp)
    val dragNow by androidx.compose.runtime.rememberUpdatedState(dragOut)

    /** With only two apps the folder ends here: it closes first, and comes apart where it was. */
    fun takeOut(app: AppEntry) { if (folder.apps.size > 2) removeNow(app) else if (dragNow != null) close { removeNow(app) } }

    // Only flips twice per open/close, so this is the only per-animation recomposition
    val settled by remember { derivedStateOf { progress.value >= 0.999f } }
    val showReal = settled && !closing
    val showRealNow by androidx.compose.runtime.rememberUpdatedState(showReal)

    // the folder's and the apps' names come once every icon is in its place, and are gone before the icons leave
    val names = androidx.compose.animation.core.animateFloatAsState(if (showReal) 1f else 0f, tween(if (showReal) 180 else 80), label = "names")

    val card = cardBounds
    val tile = origin ?: card?.let { Rect(it.center - Offset(60f, 60f), Size(120f, 120f)) }
    val tileBg = if (look.fill == Color.Unspecified) SearchBg else look.fill
    val cardBg = folderColour(view)
    val cols = folderColumns(view, folder.apps.size)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = presence }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close {} }
    ) {
        // Scrim + growing tile/background, all drawn from the animation value at draw time
        fun cardNow() = if (card != null && tile != null) lerpRect(tile, card, progress.value.coerceIn(0f, 1.04f)) else Rect.Zero
        fun radiusNow() = if (tile == null) 0f else cardNow().let { lerpF(tile.width * tileCornerFraction, cardRadiusPx, progress.value.coerceIn(0f, 1f)).coerceAtMost(minOf(it.width, it.height) / 2f) }
        Canvas(Modifier.fillMaxSize()) { drawRect(Color.Black.copy(alpha = view.dim * progress.value.coerceIn(0f, 1f))) }
        if (view.opacity < 1f) Box(Modifier.fillMaxSize().frosted(blur, 0f, { cardNow() }, round = { radiusNow() }) { if (blurredClosed) 1f else progress.value.coerceIn(0f, 1f) })
        Canvas(Modifier.fillMaxSize()) {
            val p = progress.value
            if (card != null && tile != null) {
                val r = cardNow()
                val radius = radiusNow()
                drawRoundRect(
                    color = lerp(tileBg, cardBg, p.coerceIn(0f, 1f)),
                    topLeft = r.topLeft, size = r.size, cornerRadius = CornerRadius(radius)
                )
                if (border != null && view.outline) {
                    drawRoundRect(
                        brush = border.brush, topLeft = r.topLeft, size = r.size,
                        cornerRadius = CornerRadius(radius), style = Stroke(border.width.toPx()),
                        alpha = p.coerceIn(0f, 1f)
                    )
                }
            }
        }

        // The real card layout (transparent); visible content fades in at the end
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .then(
                    if (view.anchored && origin != null) Modifier.layout { measurable, c ->
                        val pl = measurable.measure(c.copy(minWidth = 0, minHeight = 0))
                        val margin = 8.dp.roundToPx()
                        val top = topInset + margin
                        val bottom = c.maxHeight - bottomInset - margin
                        val x = (origin.center.x - pl.width / 2f).roundToInt()
                            .coerceIn(margin, (c.maxWidth - pl.width - margin).coerceAtLeast(margin))
                        val y = (origin.center.y - pl.height / 2f).roundToInt()
                            .coerceIn(top, (bottom - pl.height).coerceAtLeast(top))
                        layout(c.maxWidth, c.maxHeight) { pl.place(x, y) }
                    } else Modifier.align(Alignment.Center)
                )
                .folderWidth(view, icons, folder.apps.size)
                // it can shrink while open, when an app is taken out
                .onGloballyPositioned { if (cardBounds == null || showRealNow) cardBounds = it.boundsInRoot() }
                .animateContentSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            if (view.title) BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(color = (view.text?.let { colourOf(it) } ?: TextPrimary), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(Accent),
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = names.value }
            )
            if (view.title) Spacer(Modifier.height(16.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                verticalArrangement = Arrangement.spacedBy(view.rowSpacing.dp),
                userScrollEnabled = showReal,
                modifier = Modifier.heightIn(max = 420.dp)
            ) {
                items(folder.apps.size, key = { folder.apps[it].key() }) { i ->
                    val app = folder.apps.getOrNull(i) ?: return@items
                    val k = app.key()
                    var coords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
                    var held by remember { mutableStateOf(false) }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .animateItem()
                            .clip(RoundedCornerShape(12.dp))
                            .onGloballyPositioned { coords = it }
                            .pointerInput(k) {
                                var at = Offset.Zero
                                var travelled = Offset.Zero
                                var carrying = false
                                fun finish(dropped: Boolean) {
                                    if (carrying) { carrying = false; dragNow?.end?.invoke(dropped); out = false }
                                    scope.launch { kotlinx.coroutines.delay(80); held = false }
                                }
                                try {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { p ->
                                            at = coords?.localToRoot(p) ?: p
                                            travelled = Offset.Zero
                                            held = true
                                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                            menuNow?.invoke(app)
                                        },
                                        onDrag = { change, by ->
                                            change.consume()
                                            travelled += by
                                            val d = dragNow
                                            if (carrying) d?.move?.invoke(at + travelled)
                                            else if (d != null && travelled.getDistance() > 28.dp.toPx() && d.possible()) {
                                                carrying = true; out = true
                                                menuDismissNow(); saveName()
                                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                                d.start(app, at + travelled)
                                            }
                                        },
                                        onDragEnd = {
                                            if (!carrying && menuNow == null && travelled.getDistance() < 12.dp.toPx()) takeOut(app)
                                            finish(true)
                                        },
                                        onDragCancel = { finish(false) }
                                    )
                                } finally { finish(false) }
                            }
                            .clickable {
                                // a long-press released without the slightest movement ends up here
                                if (held) { held = false; if (menuNow == null) takeOut(app) }
                                else { saveName(); onLaunch(app) }
                            }
                            .padding(6.dp)
                    ) {
                        Image(
                            bitmap = iconFor(app),
                            contentDescription = app.label,
                            colorFilter = iconFilter,
                            modifier = Modifier
                                .onGloballyPositioned { finalIcon[k] = it.boundsInRoot() }
                                .graphicsLayer { alpha = if (showReal) 1f else 0f }
                                .size(icons.iconSize)
                                .clip(iconShape)
                        )
                        if (icons.showNames) {
                            Spacer(Modifier.height(5.dp))
                            Text(
                                app.label, color = (view.text?.let { colourOf(it) } ?: TextPrimary), fontSize = icons.labelSize.sp,
                                lineHeight = (icons.labelSize + 2).sp, maxLines = icons.labelLines,
                                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                modifier = Modifier.graphicsLayer { alpha = names.value }
                            )
                        }
                    }
                }
            }
        }

        // Flying icons: laid out once at their final place; moved/scaled from the tile purely in the layer
        if (!showReal && tile != null) {
            folder.apps.forEachIndexed { i, app ->
                val f = finalIcon[app.key()] ?: return@forEachIndexed
                val own = starts[app.key()]
                val start = own ?: if (starts.isNotEmpty()) tile.scaled(0.08f) else previewRect(tile, i, look.style, folder.apps.size)
                val inPreview = own != null || (starts.isEmpty() && i < previewCount(look.style))
                Image(
                    bitmap = iconFor(app),
                    contentDescription = null,
                    colorFilter = iconFilter,
                    modifier = Modifier
                        .offset { IntOffset(f.left.roundToInt(), f.top.roundToInt()) }
                        .size(with(density) { f.width.toDp() })
                        .graphicsLayer {
                            val p = progress.value.coerceIn(0f, 1.05f)
                            val sc = lerpF(start.width / f.width, 1f, p)
                            transformOrigin = TransformOrigin.Center
                            scaleX = sc; scaleY = sc
                            translationX = (start.center.x - f.center.x) * (1f - p)
                            translationY = (start.center.y - f.center.y) * (1f - p)
                            alpha = if (inPreview) 1f else p.coerceIn(0f, 1f)
                        }
                        .clip(iconShape)
                )
            }
        }
    }
}

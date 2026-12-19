package com.quickdrawer.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.FolderBg
import com.quickdrawer.app.data.FolderStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun lerpRect(a: Rect, b: Rect, t: Float) =
    Rect(lerpF(a.left, b.left, t), lerpF(a.top, b.top, t), lerpF(a.right, b.right, t), lerpF(a.bottom, b.bottom, t))

/** Where app #i sits inside the closed folder tile, so it can fly from there to its place in the open folder. */
private fun previewRect(tile: Rect, i: Int, style: FolderStyle): Rect {
    val s = tile.width
    fun sq(l: Float, t: Float, size: Float) = Rect(Offset(tile.left + l, tile.top + t), Size(size, size))
    val hidden = Rect(tile.center - Offset(s * 0.05f, s * 0.05f), Size(s * 0.1f, s * 0.1f))
    return when (style) {
        FolderStyle.GRID4 -> if (i < 4) {
            val mini = 0.33f * s; val gap = 0.06f * s; val off = 0.14f * s
            sq(off + (i % 2) * (mini + gap), off + (i / 2) * (mini + gap), mini)
        } else hidden
        FolderStyle.GRID9 -> if (i < 9) {
            val gap = 0.04f * s; val mini = (0.78f * s - 2 * gap) / 3; val off = 0.11f * s
            sq(off + (i % 3) * (mini + gap), off + (i / 3) * (mini + gap), mini)
        } else hidden
        FolderStyle.STACK -> if (i < 3) {
            val step = 0.12f * s; val off = 0.09f * s
            sq(off + step * (2 - i), off + step * i, 0.58f * s)
        } else hidden
        FolderStyle.FIRST -> if (i == 0) sq(0.16f * s, 0.16f * s, 0.68f * s) else hidden
    }
}

/**
 * Open folder. The folder tile's background grows into the card and every app icon travels from its spot in
 * the tile to its place in the grid (reversed on close). Tap outside / Back to close; long-press an app to take
 * it out (the folder disappears when one app is left).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderDialog(
    folder: FolderItem,
    iconFor: (AppEntry) -> ImageBitmap,
    iconFilter: ColorFilter?,
    iconShape: Shape,
    look: FolderLook,
    onLaunch: (AppEntry) -> Unit,
    onRemoveApp: (AppEntry) -> Unit,
    onRename: (String) -> Unit,
    origin: Rect?,
    border: BorderStroke?,
    anchored: Boolean = true,
    onDismiss: () -> Unit
) {
    var name by remember(folder.folder.id) { mutableStateOf(folder.folder.name) }
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    var cardBounds by remember { mutableStateOf<Rect?>(null) }
    val finalIcon = remember { mutableStateMapOf<String, Rect>() }
    val density = LocalDensity.current
    val cardRadiusPx = with(density) { 28.dp.toPx() }
    val topInset = androidx.compose.foundation.layout.WindowInsets.systemBars.getTop(density)
    val bottomInset = androidx.compose.foundation.layout.WindowInsets.systemBars.getBottom(density)

    LaunchedEffect(cardBounds != null) {
        if (cardBounds != null) progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 380f))
    }
    val close: () -> Unit = {
        if (!closing) {
            closing = true
            if (name.trim() != folder.folder.name) onRename(name.trim())
            scope.launch {
                progress.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
                onDismiss()
            }
        }
    }
    BackHandler(onBack = close)

    val p = progress.value
    // While animating, icons are drawn in an overlay above everything (the grid would clip them)
    val settled = p >= 0.999f && !closing
    val card = cardBounds
    val tile = origin ?: card?.let { Rect(it.center - Offset(60f, 60f), Size(120f, 120f)) }
    val tileBg = when (look.bg) {
        FolderBg.SUBTLE -> SearchBg
        FolderBg.ACCENT -> Accent.copy(alpha = 0.35f)
        FolderBg.PANEL -> RailBg
        FolderBg.NONE -> SearchBg.copy(alpha = 0f)
    }
    val lateAlpha = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f * p.coerceIn(0f, 1f)))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = close)
    ) {
        // Growing background: from the folder tile to the card
        if (card != null && tile != null) {
            val r = lerpRect(tile, card, p.coerceIn(0f, 1.05f))
            val radius = lerpF(tile.width * 0.28f, cardRadiusPx, p.coerceIn(0f, 1f))
            val shape = RoundedCornerShape(with(density) { radius.toDp() })
            Box(
                Modifier
                    .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
                    .size(with(density) { r.width.coerceAtLeast(1f).toDp() }, with(density) { r.height.coerceAtLeast(1f).toDp() })
                    .then(if (border != null) Modifier.border(BorderStroke(border.width, border.brush), shape) else Modifier)
                    .clip(shape)
                    .background(lerp(tileBg, SearchBg, p.coerceIn(0f, 1f)))
            )
        }

        // The real card layout (transparent); its contents animate into place
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .then(
                    if (anchored && origin != null) Modifier.layout { measurable, c ->
                        // Native-style: centre the folder over its icon, kept inside the safe area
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
                .fillMaxWidth(0.86f)
                .widthIn(max = 460.dp)
                .onGloballyPositioned { if (cardBounds == null) cardBounds = it.boundsInRoot() }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(
                    color = TextPrimary, fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(Accent),
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = lateAlpha }
            )
            Spacer(Modifier.height(16.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (folder.apps.size <= 4) folder.apps.size.coerceAtLeast(2) else 4),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                userScrollEnabled = p > 0.95f,
                modifier = Modifier.heightIn(max = 380.dp)
            ) {
                items(folder.apps.size, key = { folder.apps[it].key() }) { i ->
                    val app = folder.apps[i]
                    val k = app.key()
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = { onLaunch(app) },
                                onLongClick = { onRemoveApp(app) }
                            )
                            .padding(6.dp)
                    ) {
                        Image(
                            bitmap = iconFor(app),
                            contentDescription = app.label,
                            colorFilter = iconFilter,
                            modifier = Modifier
                                .onGloballyPositioned { finalIcon[k] = it.boundsInRoot() }
                                .graphicsLayer { alpha = if (settled) 1f else 0f }
                                .size(48.dp)
                                .clip(iconShape)
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            app.label, color = TextPrimary, fontSize = 11.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            modifier = Modifier.graphicsLayer { alpha = lateAlpha }
                        )
                    }
                }
            }
        }

        // Flying icons: from their spot in the folder tile to their place in the open folder
        if (!settled && tile != null) {
            folder.apps.forEachIndexed { i, app ->
                val f = finalIcon[app.key()] ?: return@forEachIndexed
                val start = previewRect(tile, i, look.style)
                val r = lerpRect(start, f, p.coerceIn(0f, 1.1f))
                val inPreview = i < previewCount(look.style)
                Image(
                    bitmap = iconFor(app),
                    contentDescription = null,
                    colorFilter = iconFilter,
                    modifier = Modifier
                        .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
                        .size(with(density) { r.width.coerceAtLeast(1f).toDp() })
                        .graphicsLayer { alpha = if (inPreview) 1f else p.coerceIn(0f, 1f) }
                        .clip(iconShape)
                )
            }
        }
    }
}

private fun previewCount(style: FolderStyle) = when (style) {
    FolderStyle.GRID4 -> 4
    FolderStyle.GRID9 -> 9
    FolderStyle.STACK -> 3
    FolderStyle.FIRST -> 1
}

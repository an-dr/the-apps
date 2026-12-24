package com.quickdrawer.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.AppRepository
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.IconContent
import com.quickdrawer.app.data.IconShape
import com.quickdrawer.app.data.PlateType
import com.quickdrawer.app.data.TileShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Outline of an enlarged icon or folder. A circle becomes a pill when the tile isn't square. */
fun tileShape(shape: TileShape?, cfg: DrawerConfig, side: Dp): Shape = when (shape) {
    TileShape.CIRCLE -> CircleShape
    TileShape.ROUNDED -> RoundedCornerShape(side * 0.26f)
    TileShape.SQUARE -> RoundedCornerShape(side * 0.07f)
    null -> iconShape(if (cfg.folderSameAsIcons) cfg.iconShape else cfg.folderShape)
}

/** Cells are a little taller than wide; anything close to square is drawn square, so circles are round. */
private fun nearlySquare(w: Dp, h: Dp) = w / h in 0.72f..1.38f

/** Colour along the edges of an icon's artwork, to carry it on across a tile; null if it has no background. */
internal fun edgeColour(icon: ImageBitmap): Color? {
    val b = icon.asAndroidBitmap()
    val m = b.width / 2; val e = (b.width * 0.03f).toInt(); val z = b.width - 1 - e
    val px = listOf(b.getPixel(m, e), b.getPixel(m, z), b.getPixel(e, m), b.getPixel(z, m))
    if (px.any { android.graphics.Color.alpha(it) < 250 }) return null
    return Color(px.sumOf { android.graphics.Color.red(it) } / 4, px.sumOf { android.graphics.Color.green(it) } / 4, px.sumOf { android.graphics.Color.blue(it) } / 4)
}

/** [app] drawn from its original icon at [px] pixels: the ones kept in memory are too small to be enlarged. */
@Composable
private fun largeIcon(app: AppEntry, cfg: DrawerConfig, px: Int, small: ImageBitmap): ImageBitmap {
    val ctx = LocalContext.current
    val accent = Accent.toArgb()
    val icon by produceState(small, app, cfg, px, accent) {
        value = withContext(Dispatchers.IO) {
            withState(renderIcon(AppRepository.large(ctx, app, px) ?: app, cfg, accent, px), app)
        }
    }
    return icon
}

/**
 * An app across several cells. In the icon theme's own shape it is simply a big icon. With a shape of its own, or
 * when it isn't square, the shape is filled with the app's artwork or colour.
 */
@Composable
fun AppTile(app: AppEntry, shape: TileShape?, cfg: DrawerConfig, small: ImageBitmap, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = min(maxWidth, maxHeight)
        val px = with(LocalDensity.current) { side.roundToPx() }.coerceIn(96, 640)
        val square = nearlySquare(maxWidth, maxHeight)
        if (shape == null && square) {
            Image(largeIcon(app, cfg, px, small), null, Modifier.size(side))
            return@BoxWithConstraints
        }
        val plate = cfg.plateType == PlateType.FILL || cfg.plateType == PlateType.FILL_OUTLINE
        val artwork = !plate && cfg.iconContent == IconContent.FULL
        // the tile is the plate, so the icon comes without one; artwork comes unmasked and runs on into the tile
        val bare = cfg.copy(plateType = PlateType.NONE, iconScale = 1f, iconShape = if (artwork) IconShape.SQUARE else cfg.iconShape)
        val icon = largeIcon(app, bare, px, small)
        val edge = remember(icon) { edgeColour(icon) }
        Box(
            contentAlignment = Alignment.Center,
            modifier = (if (square) Modifier.size(side) else Modifier.fillMaxSize())
                .clip(tileShape(shape, cfg, side))
                .background(if (plate) colourOf(cfg.themedPlateColor) else if (artwork) edge ?: Color(app.mainColour) else Color.Black.copy(alpha = 0.35f))
        ) {
            // slightly larger than the tile is high: the artwork's own rounded corners stay outside
            Image(icon, null, Modifier.requiredSize(if (artwork) side * 1.06f else side * 0.62f))
        }
    }
}

/** How many apps fit in a folder tile and in what grid: the arrangement that gives the largest icons. */
internal fun folderGrid(count: Int, width: Float, height: Float, smallest: Float): Pair<Int, Int> {
    val most = ((width / smallest).toInt().coerceAtLeast(1)) * ((height / smallest).toInt().coerceAtLeast(1))
    val n = count.coerceIn(1, most)
    return (1..n).map { cols -> cols to (n + cols - 1) / cols }
        .filter { (cols, rows) -> cols == 1 || rows == 1 || (width / cols >= smallest && height / rows >= smallest) }
        .maxBy { (cols, rows) -> minOf(width / cols, height / rows) * 1000 - cols * rows }
}

/**
 * A folder across several cells: its apps are big enough to be opened directly. [spot] marks where each one is;
 * when not all fit, the last place says how many more there are and belongs to the folder itself.
 */
@Composable
fun FolderTile(
    apps: List<AppEntry>, shape: TileShape?, cfg: DrawerConfig, look: FolderLook, iconFor: (AppEntry) -> ImageBitmap,
    spot: @Composable (AppEntry) -> Modifier, modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = min(maxWidth, maxHeight)
        val outline = tileShape(shape, cfg, side)
        val square = nearlySquare(maxWidth, maxHeight)
        // content of a circle stays inside its curve; a pill only needs that at its ends
        val inset = side * if (outline == CircleShape) 0.16f else 0.09f
        val w = (if (square) side else maxWidth) - inset * 2
        val h = (if (square) side else maxHeight) - inset * 2
        val (cols, rows) = folderGrid(apps.size, w.value, h.value, 34f)
        val fits = cols * rows
        val more = apps.size - fits
        val cell = min(w / cols, h / rows)
        Box(
            contentAlignment = Alignment.Center,
            modifier = (if (square) Modifier.size(side) else Modifier.fillMaxSize()).clip(outline).background(if (look.fill == Color.Unspecified) SearchBg else look.fill)
                .then(if (look.outline != null) Modifier.border(look.outline, outline) else Modifier)
        ) {
            Column(verticalArrangement = Arrangement.Center) {
                val shown = if (more > 0) apps.take(fits - 1) else apps
                for (r in 0 until rows) Row {
                    for (c in 0 until cols) Box(Modifier.size(w / cols, h / rows), contentAlignment = Alignment.Center) {
                        val i = r * cols + c
                        val a = shown.getOrNull(i)
                        if (a != null) Image(iconFor(a), null, spot(a).size(min(cell * 0.84f, cfg.iconSize.dp * 1.25f)))
                        else if (more > 0 && i == fits - 1) Text("+${more + 1}", color = TextSecondary, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

/** Shapes to choose from in a menu; the first one follows the icon theme. */
@Composable
fun ShapeRow(chosen: TileShape?, onChoose: (TileShape?) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        (listOf<TileShape?>(null) + TileShape.entries).forEach { s ->
            val on = s == chosen
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .semantics { contentDescription = "Shape ${s?.name?.lowercase() ?: "from theme"}"; selected = on }
                    .clickable { onChoose(s) }
            ) {
                val outline = when (s) { TileShape.CIRCLE -> CircleShape; TileShape.SQUARE -> RoundedCornerShape(3.dp); else -> RoundedCornerShape(9.dp) }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(28.dp).clip(outline)
                        .background(if (on) Accent.copy(alpha = 0.45f) else TextSecondary.copy(alpha = 0.18f))
                        .border(if (on) 2.dp else 1.dp, if (on) Accent else TextSecondary.copy(alpha = 0.5f), outline)
                ) { if (s == null) Text("A", color = TextPrimary, fontSize = 12.sp) }
            }
        }
    }
}

/** Widgets sharing one place. The one in front moves with [offset] (in widths); its neighbour comes in behind it. */
@Composable
fun WidgetStack(ids: List<Int>, front: Int, offset: () -> Float, modifier: Modifier = Modifier, widget: @Composable (Int) -> Unit) {
    val n = ids.size
    val at = ids.indexOf(front).coerceAtLeast(0)
    Box(modifier.fillMaxSize()) {
        ids.forEachIndexed { i, id ->
            androidx.compose.runtime.key(id) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    val x = offset()
                    val behind = (i - at + n) % n
                    // with the finger going right, the previous one comes from the left
                    val place = if (x > 0f && behind == n - 1) -1 else behind
                    translationX = (place + x) * size.width
                }) { widget(id) }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp)
                .semantics { contentDescription = "Widget ${at + 1} of $n" }
        ) {
            repeat(n) { Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(alpha = if (it == at) 0.95f else 0.4f)).border(0.5.dp, Color.Black.copy(alpha = 0.3f), CircleShape)) }
        }
    }
}

package me.agramakov.theapps.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import me.agramakov.theapps.data.AppEntry
import me.agramakov.theapps.data.AppRepository
import me.agramakov.theapps.data.DrawerConfig
import me.agramakov.theapps.data.HomeItem
import me.agramakov.theapps.data.IconContent
import me.agramakov.theapps.data.IconShape
import me.agramakov.theapps.data.PlateType
import me.agramakov.theapps.data.TileShape
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Outline of an enlarged icon or folder. A circle becomes a pill when the tile isn't square. */
fun tileShape(shape: TileShape?, cfg: DrawerConfig, side: Dp): Shape = when (shape) {
    TileShape.CIRCLE -> CircleShape
    TileShape.ROUNDED -> RoundedCornerShape(side * 0.26f)
    TileShape.SQUARE -> RoundedCornerShape(side * 0.07f)
    null -> cornered(if (cfg.folderSameAsIcons) cfg.iconShape else cfg.folderShape, side)
}

/** The shape of all icons, with corners that grow with the tile; blur behind it uses the same [cornerOf]. */
private fun cornered(shape: IconShape, side: Dp): Shape = if (shape == IconShape.CIRCLE) CircleShape else RoundedCornerShape(side * cornerOf(shape))

/** The corners [tileShape] has, as a part of the shorter side. */
internal fun tileCorner(shape: TileShape?, cfg: DrawerConfig): Float = when (shape) {
    TileShape.CIRCLE -> 0.5f; TileShape.ROUNDED -> 0.26f; TileShape.SQUARE -> 0.07f
    null -> cornerOf(if (cfg.folderSameAsIcons) cfg.iconShape else cfg.folderShape)
}

/** Cells are a little taller than wide; anything close to square is drawn square, so circles are round. */
internal fun nearlySquare(ratio: Float) = ratio in 0.72f..1.38f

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
        value = withContext(Background.dispatcher) {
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
fun AppTile(app: AppEntry, shape: TileShape?, cfg: DrawerConfig, small: ImageBitmap, modifier: Modifier = Modifier, onIcon: (ImageBitmap) -> Unit = {}) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = min(maxWidth, maxHeight)
        val px = with(LocalDensity.current) { side.roundToPx() }.coerceIn(96, 640)
        val square = nearlySquare(maxWidth / maxHeight)
        val icon = largeIcon(app, tileIconLook(shape, square, cfg), px, small)
        androidx.compose.runtime.SideEffect { onIcon(icon) }
        Canvas(if (square) Modifier.size(side) else Modifier.fillMaxSize()) { appTile(app, shape, cfg, icon) }
    }
}

internal fun hasPlate(cfg: DrawerConfig) = cfg.plateType == PlateType.FILL || cfg.plateType == PlateType.FILL_OUTLINE
private fun hasArtwork(cfg: DrawerConfig) = !hasPlate(cfg) && cfg.iconContent == IconContent.FULL

/** The tile is the plate, so its icon comes without one; artwork comes unmasked and runs on into the tile. */
private fun tileIconLook(shape: TileShape?, square: Boolean, cfg: DrawerConfig) =
    if (shape == null && square) cfg
    else cfg.copy(plateType = PlateType.NONE, iconScale = 1f, iconShape = if (hasArtwork(cfg)) IconShape.SQUARE else cfg.iconShape)

/** An app's tile, filling the space; [icon] is what [AppTile] reported. */
internal fun DrawScope.appTile(app: AppEntry, shape: TileShape?, cfg: DrawerConfig, icon: ImageBitmap) {
    val all = Rect(Offset.Zero, size)
    if (shape == null && nearlySquare(size.width / size.height)) return picture(icon, all.square())
    // without one of its own it has the shape of all icons
    val side = size.minDimension.toDp()
    val outline = (if (shape == null) cornered(cfg.iconShape, side) else tileShape(shape, cfg, side)).createOutline(size, layoutDirection, this)
    val look = tileLook(app, cfg, icon)
    clipPath(Path().apply { addOutline(outline) }) {
        drawRect(look.fill)
        picture(icon, all.square().scaled(look.scale))
        // half of the line is cut off
        if (look.line > 0f) drawOutline(outline, look.lineColour, style = Stroke(look.line * density * 2))
    }
}

/** What [appTile] fills its shape with: [scale] is the size of the icon in it, [line] the width of the outline in dp. */
private class TileLook(val fill: Color, val scale: Float, val artwork: Boolean, val line: Float, val lineColour: Color)

private fun tileLook(app: AppEntry, cfg: DrawerConfig, icon: ImageBitmap): TileLook {
    val artwork = hasArtwork(cfg); val plate = hasPlate(cfg); val lined = cfg.plateType == PlateType.OUTLINE || cfg.plateType == PlateType.FILL_OUTLINE
    return TileLook(
        if (plate) plateColour(cfg) else if (artwork) edgeColour(icon) ?: Color(app.mainColour) else if (lined) Color.Transparent else Color.Black.copy(alpha = 0.35f),
        // slightly larger than the tile is high: the artwork's own rounded corners stay outside
        // the symbol is as large on its plate as on that of any other icon
        if (artwork) 1.06f else if (plate) cfg.iconScale.coerceAtMost(1f) else 0.62f, artwork,
        // the line of all icons, as wide as on those
        if (lined) cfg.iconSize * 0.022f * cfg.themedOutline.coerceAtLeast(0.3f) else 0f, colourOf(cfg.themedOutlineColor)
    )
}

/** The tile an app is opened from, for those that aren't simply a big icon. */
class StartTile internal constructor(internal val app: AppEntry, internal val shape: TileShape?, internal val cfg: DrawerConfig, internal val icon: ImageBitmap) {
    /** Of a symbol of one colour: that colour. */
    private val symbol: Color? by lazy {
        if (cfg.iconContent != IconContent.GLYPH) null else {
            val b = icon.asAndroidBitmap(); var n = 0; var r = 0; var g = 0; var u = 0; val step = (b.width / 40).coerceAtLeast(1)
            for (y in 0 until b.height step step) for (x in 0 until b.width step step) { val c = b.getPixel(x, y); if (c ushr 24 > 200) { n++; r += c shr 16 and 255; g += c shr 8 and 255; u += c and 255 } }
            if (n == 0) null else Color(r / n, g / n, u / n)
        }
    }

    /** What the symbol turns into on [sheet], where it could not be seen otherwise. */
    internal fun on(sheet: Color): Color? = symbol?.takeIf { (maxOf(it.luminance(), sheet.luminance()) + 0.05f) / (minOf(it.luminance(), sheet.luminance()) + 0.05f) < 2f }
        ?.let { lerp(it, if (sheet.luminance() > 0.18f) Color.Black else Color.White, 0.8f) }

    /** Where it is within its [place]. */
    internal fun at(place: Rect) = if (nearlySquare(place.width / place.height)) place.square() else place

    internal fun corner(at: Rect) = at.minDimension * if (shape == null) cornerOf(cfg.iconShape) else tileCorner(shape, cfg)

    companion object {
        internal fun of(app: AppEntry, shape: TileShape?, cfg: DrawerConfig, icon: ImageBitmap?, place: Rect?) =
            if (icon == null || place == null || shape == null && nearlySquare(place.width / place.height)) null else StartTile(app, shape, cfg, icon)
    }
}

/** [tile] on its way ([p] from 0 to 1) from [from] to [end], the sheet of its app in [colour]; at 0 it is [appTile]. */
internal fun DrawScope.growingTile(tile: StartTile, from: Rect, end: Rect, corner: Float, p: Float, colour: Color, iconEnd: Float) {
    val look = tileLook(tile.app, tile.cfg, tile.icon)
    val round = RoundRect(end, androidx.compose.ui.geometry.CornerRadius(corner.coerceAtMost(end.minDimension / 2)))
    val path = Path().apply { addRoundRect(round) }
    clipPath(path) {
        drawRect(lerp(look.fill, colour, (p * 4f).coerceIn(0f, 1f)), end.topLeft, end.size)
        val start = from.minDimension * look.scale; val side = start + (iconEnd * look.scale.coerceAtMost(1f) - start) * p
        // artwork ran on into the tile; now that this changes its colour, it becomes an icon again
        picture(tile.icon, Rect(end.center - Offset(side / 2, side / 2), Size(side, side)), if (look.artwork && p > 0f) RoundedCornerShape((side * 0.25f * (p * 4f).coerceAtMost(1f)).toDp()) else null,
            if (p > 0f) tile.on(colour)?.let { it.copy(alpha = (p * 4f).coerceAtMost(1f)) } else null)
        if (look.line > 0f && p < 0.5f) drawPath(path, look.lineColour, 1f - p * 2f, Stroke(look.line * density * 2))
    }
}

internal fun DrawScope.picture(icon: ImageBitmap, at: Rect, mask: Shape? = null, tint: Color? = null) = withTransform({
    translate(at.left, at.top)
    if (mask != null) clipPath(Path().apply { addOutline(mask.createOutline(at.size, this@picture.layoutDirection, this@picture)) })
    scale(at.width / icon.width, at.height / icon.height, Offset.Zero)
}) { drawImage(icon, colorFilter = tint?.let { ColorFilter.tint(it, BlendMode.SrcAtop) }) }

/** Draws something of the home screen into a picture of its own. */
internal fun pictureOf(size: Size, density: androidx.compose.ui.unit.Density, draw: DrawScope.() -> Unit): android.graphics.Bitmap {
    val out = ImageBitmap(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(density, androidx.compose.ui.unit.LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(out), size, draw)
    return out.asAndroidBitmap()
}

/** Where everything is in an enlarged folder, in pixels from its top left corner. */
internal class FolderPlan(
    val plate: Rect,
    /** The apps that open directly. */
    val large: List<Rect>,
    /** The next few, tiny and together in the last place; that place opens the folder. */
    val small: List<Rect>,
    /** That last place, drawn as a folder in the folder. */
    val rest: Rect?
) {
    /** Of app number [i], if it's shown at all. */
    fun spot(i: Int): Rect? = large.getOrNull(i) ?: small.getOrNull(i - large.size)
}

/**
 * Icons in an enlarged folder are always [icon] big, however many apps there are, and only smaller if the tile
 * couldn't hold one per cell ([minCols] × [minRows]) otherwise.
 */
internal fun folderPlan(width: Float, height: Float, count: Int, icon: Float, round: Boolean, minCols: Int, minRows: Int): FolderPlan {
    val side = minOf(width, height)
    val plate = if (nearlySquare(width / height)) Rect(Offset((width - side) / 2, (height - side) / 2), Size(side, side)) else Rect(0f, 0f, width, height)
    // a single row is as high as an icon outside: the icons in it need nearly all of that
    val slim = minOf(minCols, minRows) == 1
    // content of a circle stays inside its curve
    val inset = side * if (slim) 0.1f else if (round) 0.15f else 0.09f
    val w = plate.width - inset * 2
    val h = plate.height - inset * 2
    val gap = icon * 0.14f
    val cols = maxOf(((w + gap) / (icon + gap)).toInt(), minCols)
    val rows = maxOf(((h + gap) / (icon + gap)).toInt(), minRows)
    val size = minOf(icon, w / cols * if (cols == 1) 1f else 0.9f, h / rows * if (rows == 1) 1f else 0.9f)
    val places = cols * rows
    val used = minOf(count, places)
    val usedCols = minOf(used, cols).coerceAtLeast(1)
    val usedRows = (used + usedCols - 1) / usedCols
    val stepX = minOf(w / cols, size * 1.5f)
    val stepY = minOf(h / rows, size * 1.5f)
    fun place(i: Int) = Rect(
        plate.center + Offset((i % usedCols - (usedCols - 1) / 2f) * stepX, (i / usedCols - (usedRows - 1) / 2f) * stepY) - Offset(size / 2, size / 2), Size(size, size)
    )
    val large = if (count <= places) count else places - 1
    val last = place(large)
    val mini = size * 0.37f
    val edge = size * 0.1f
    val small = (0 until minOf(4, count - large)).map { Rect(last.topLeft + Offset(edge + (it % 2) * (size - mini - edge * 2), edge + (it / 2) * (size - mini - edge * 2)), Size(mini, mini)) }
    return FolderPlan(plate, (0 until large).map(::place), small, last.takeIf { small.isNotEmpty() })
}

/** The plan for [item] when it is [width] × [height] pixels big. */
internal fun folderPlan(item: HomeItem, count: Int, cfg: DrawerConfig, width: Float, height: Float, density: Float): FolderPlan {
    // with the phone on its side, what is wide in the layout is high on the screen
    val turned = (width >= height) != (item.w >= item.h) && item.w != item.h
    return folderPlan(width, height, count, cfg.iconSize * 0.8f * density, tileShape(item.shape, cfg, 1.dp) == CircleShape, if (turned) item.h else item.w, if (turned) item.w else item.h)
}

/** Behind the tiny icons in the last place. */
internal fun DrawScope.folderRest(r: Rect) =
    drawRoundRect(Color.White, r.topLeft, r.size, androidx.compose.ui.geometry.CornerRadius(r.minDimension * 0.32f), alpha = 0.1f)

/** A folder across several cells: its apps are big enough to be opened directly. */
@Composable
fun FolderTile(item: HomeItem, apps: List<AppEntry>, cfg: DrawerConfig, look: FolderLook, iconFor: (AppEntry) -> ImageBitmap, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val plan = folderPlan(item, apps.size, cfg, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), density.density)
        val at: (Rect) -> Modifier = { r ->
            Modifier.offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }.size(with(density) { r.width.toDp() }, with(density) { r.height.toDp() })
        }
        val outline = tileShape(item.shape, cfg, with(density) { plan.plate.minDimension.toDp() })
        Box(
            at(plan.plate).clip(outline).background(if (look.fill == Color.Unspecified) SearchBg else look.fill)
                .then(if (look.outline != null) Modifier.border(look.outline, outline) else Modifier)
        )
        plan.rest?.let { r -> Canvas(at(r)) { folderRest(Rect(Offset.Zero, size)) } }
        apps.forEachIndexed { i, a -> plan.spot(i)?.let { Image(iconFor(a), null, at(it)) } }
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

/** Between two widgets of a stack while it turns. */
internal val STACK_GAP = 10.dp

/** Where widget [i] of [n] is, in widths: 0 is in front, -1 left of it, 1 or more right of it. [x] is how far the stack was pulled. */
internal fun stackPlace(i: Int, front: Int, n: Int, x: Float): Float {
    val behind = (i - front + n) % n
    // round and round: with the finger going right, the last one comes in from the left
    return (if (x > 0f && behind == n - 1) -1 else behind) + x
}

/**
 * Widgets sharing one place, turned sideways like a carousel by [offset] (in widths). The place itself is a frame with
 * corners of [corners]: nothing of the widgets is ever outside of it.
 */
@Composable
fun WidgetStack(ids: List<Int>, front: Int, corners: Dp, offset: () -> Float, modifier: Modifier = Modifier, widget: @Composable (Int) -> Unit) {
    val n = ids.size
    val at = ids.indexOf(front).coerceAtLeast(0)
    Box(modifier.fillMaxSize().clip(RoundedCornerShape(corners))) {
        ids.forEachIndexed { i, id ->
            androidx.compose.runtime.key(id) {
                Box(Modifier.fillMaxSize().graphicsLayer { translationX = stackPlace(i, at, n, offset()) * (size.width + STACK_GAP.toPx()) }) { widget(id) }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp)
                .semantics { contentDescription = "Widget ${at + 1} of $n" }
        ) {
            // they go along with the finger
            repeat(n) { i ->
                Box(Modifier.size(5.dp).graphicsLayer { alpha = 0.4f + 0.55f * (1f - kotlin.math.abs(stackPlace(i, at, n, offset()))).coerceAtLeast(0f) }
                    .clip(CircleShape).background(Color.White).border(0.5.dp, Color.Black.copy(alpha = 0.3f), CircleShape))
            }
        }
    }
}

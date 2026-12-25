package com.quickdrawer.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.IconColour
import com.quickdrawer.app.data.IconContent
import com.quickdrawer.app.data.IconShape
import com.quickdrawer.app.data.PlateType

/** Pastel version of an app's colour: readable on dark plates, like Android's themed icons. */
fun pastel(c: Int): Int {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c, hsv)
    hsv[1] = (hsv[1] * 0.55f).coerceAtMost(0.55f)
    hsv[2] = 0.92f
    return android.graphics.Color.HSVToColor(hsv)
}

/** Corner radius as a part of the side. */
internal fun cornerOf(shape: IconShape) = when (shape) { IconShape.CIRCLE -> 0.5f; IconShape.SQUIRCLE -> 0.32f; IconShape.SQUARE -> 0.09f; IconShape.ORIGINAL -> 0.26f }

private fun shapeRadius(shape: IconShape, s: Float) = s * cornerOf(shape)

/** What is behind the symbol, as see-through as it was set. */
internal fun plateColour(cfg: DrawerConfig) = colourOf(cfg.themedPlateColor).let { it.copy(alpha = it.alpha * cfg.plateOpacity) }

/** Colour for a single-colour treatment, or null when the icon keeps its own colours. */
private fun solidColour(cfg: DrawerConfig, app: AppEntry, accent: Int): Int? = when (cfg.iconColour) {
    IconColour.WHITE -> android.graphics.Color.WHITE
    IconColour.APP -> pastel(app.mainColour)
    IconColour.ACCENT -> accent
    IconColour.CUSTOM -> WallpaperColours.argb(cfg.themedGlyphColor)
    else -> null
}

/**
 * Renders one app icon from two layers:
 *  - background: none / fill / outline / both, in the chosen shape
 *  - icon: the full app icon or its single-colour glyph, recoloured, scaled inside the shape
 */
fun renderIcon(app: AppEntry, cfg: DrawerConfig, accent: Int, size: Int = 144): ImageBitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val s = size.toFloat()
    val hasFill = cfg.plateType == PlateType.FILL || cfg.plateType == PlateType.FILL_OUTLINE
    val hasOutline = cfg.plateType == PlateType.OUTLINE || cfg.plateType == PlateType.FILL_OUTLINE
    val stroke = if (hasOutline) s * 0.022f * cfg.themedOutline.coerceAtLeast(0.3f) else 0f
    val rect = RectF(stroke / 2f, stroke / 2f, s - stroke / 2f, s - stroke / 2f)
    val r = shapeRadius(cfg.iconShape, s)
    val shapePath = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }

    if (hasFill) c.drawPath(shapePath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = plateColour(cfg).toArgb() })

    val g = s * cfg.iconScale
    val dst = RectF((s - g) / 2f, (s - g) / 2f, (s + g) / 2f, (s + g) / 2f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val solid = solidColour(cfg, app, accent)
    when (cfg.iconContent) {
        IconContent.GLYPH -> {
            val col = solid ?: when (cfg.iconColour) {
                IconColour.ORIGINAL -> app.mainColour
                IconColour.MUTED -> pastel(app.mainColour)
                else -> android.graphics.Color.rgb(205, 205, 210)
            }
            paint.colorFilter = PorterDuffColorFilter(col, PorterDuff.Mode.SRC_IN)
            c.save()
            if (hasFill || hasOutline) c.clipPath(shapePath) // never spill past the plate
            c.drawBitmap(app.glyph.asAndroidBitmap(), null, dst, paint)
            c.restore()
        }
        IconContent.FULL -> {
            // System shape keeps the launcher's own icon mask; any other shape clips the unmasked icon
            val src = if (cfg.iconShape == IconShape.ORIGINAL && !hasFill) app.icon else app.fullIcon
            paint.colorFilter = when (cfg.iconColour) {
                IconColour.ORIGINAL -> null
                IconColour.MUTED -> ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.35f) })
                IconColour.GRAYSCALE -> ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
                else -> tintFilter(solid ?: android.graphics.Color.WHITE)
            }
            c.save()
            if (!(cfg.iconShape == IconShape.ORIGINAL && !hasFill)) {
                val clipR = r * (g / s)
                c.clipPath(Path().apply { addRoundRect(dst, clipR, clipR, Path.Direction.CW) })
            }
            c.drawBitmap(src.asAndroidBitmap(), null, dst, paint)
            c.restore()
        }
    }
    if (hasOutline) c.drawPath(shapePath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = stroke; color = WallpaperColours.argb(cfg.themedOutlineColor)
    })
    return bmp.asImageBitmap()
}

/** Luminance mapped onto one colour (keeps the icon's detail, like a duotone). */
private fun tintFilter(col: Int): ColorMatrixColorFilter {
    val r = android.graphics.Color.red(col) / 255f
    val g = android.graphics.Color.green(col) / 255f
    val b = android.graphics.Color.blue(col) / 255f
    val k = 0.75f; val base = 0.25f * 255f
    fun row(ch: Float) = floatArrayOf(0.299f * ch * k, 0.587f * ch * k, 0.114f * ch * k, 0f, base * ch)
    return ColorMatrixColorFilter(ColorMatrix(row(r) + row(g) + row(b) + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
}

/** Bitmap per app for the current look, rendered once and cached until the look changes. */
@Composable
fun rememberIconProvider(cfg: DrawerConfig): (AppEntry) -> ImageBitmap {
    val accent = Accent.toArgb()
    val key = listOf(
        cfg.plateType, cfg.iconShape, plateColour(cfg).toArgb(), cfg.themedOutline, WallpaperColours.argb(cfg.themedOutlineColor),
        cfg.iconContent, cfg.iconColour, WallpaperColours.argb(cfg.themedGlyphColor), cfg.iconScale, accent
    )
    val cache = remember(key) { IconCache.forLook(key) }
    return remember(key) { { a ->
        // an update can bring a new icon under the same key
        cache[a.key()]?.takeIf { it.icon === a.icon && it.paused == a.paused }?.rendered
            ?: withState(renderIcon(a, cfg, accent), a).also {
                it.prepareToDraw() // uploaded to the GPU ahead of the first frame that shows it
                cache[a.key()] = CachedIcon(a.icon, a.paused, it) }
    } }
}

private class CachedIcon(val icon: ImageBitmap, val paused: Boolean, val rendered: ImageBitmap)

/** Greys out a paused app and puts the briefcase badge on a work app. Drawn on top of any icon theme. */
internal fun withState(icon: ImageBitmap, app: AppEntry): ImageBitmap {
    if (app.work == null && !app.paused && app.badge == null) return icon
    val src = icon.asAndroidBitmap()
    val s = src.width.toFloat()
    val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    c.drawBitmap(src, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply {
        if (app.paused) {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
            alpha = 110
        }
    })
    if (app.badge != null) {
        // a shortcut wears the icon of its app
        val r = s * 0.17f
        val at = RectF(s - r * 2, s - r * 2, s, s)
        c.drawCircle(at.centerX(), at.centerY(), r * 1.18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = android.graphics.PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        c.drawBitmap(app.badge.asAndroidBitmap(), null, at, Paint(Paint.FILTER_BITMAP_FLAG))
    } else if (app.work != null) {
        val r = s * 0.17f
        val x = s - r
        val y = s - r
        // a thin gap separates the badge from the icon whatever its colours are
        c.drawCircle(x, y, r * 1.18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = android.graphics.PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        c.drawCircle(x, y, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (app.paused) 0xFF6B7078.toInt() else 0xFF2F6FE4.toInt() })
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        val handle = Paint(white).apply { style = Paint.Style.STROKE; strokeWidth = r * 0.17f }
        c.drawRoundRect(RectF(x - r * 0.24f, y - r * 0.55f, x + r * 0.24f, y - r * 0.1f), r * 0.1f, r * 0.1f, handle)
        c.drawRoundRect(RectF(x - r * 0.58f, y - r * 0.32f, x + r * 0.58f, y + r * 0.5f), r * 0.14f, r * 0.14f, white)
    }
    return out.asImageBitmap()
}

/** Rendered icons of the last few looks, so reopening the drawer or the home screen doesn't draw them all again. */
private object IconCache {
    private val looks = object : LinkedHashMap<List<Any>, HashMap<String, CachedIcon>>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<List<Any>, HashMap<String, CachedIcon>>) = size > 3
    }
    fun forLook(key: List<Any>) = looks.getOrPut(key) { HashMap() }
}

data class IconPreset(val name: String, val apply: (DrawerConfig) -> DrawerConfig)

val IconPresets = listOf(
    IconPreset("Original") { it.copy(plateOpacity = 1f, iconShape = IconShape.ORIGINAL, plateType = PlateType.NONE, iconContent = IconContent.FULL, iconColour = IconColour.ORIGINAL, iconScale = 1f) },
    IconPreset("Monochrome") { it.copy(plateOpacity = 1f, plateType = PlateType.NONE, iconContent = IconContent.GLYPH, iconColour = IconColour.WHITE, iconScale = 0.85f) },
    IconPreset("Pastel") { it.copy(plateOpacity = 1f, iconShape = IconShape.CIRCLE, plateType = PlateType.FILL, themedPlateColor = 0xFF0C0D10, iconContent = IconContent.GLYPH, iconColour = IconColour.APP, iconScale = 0.72f) },
    IconPreset("Square line") { it.copy(plateOpacity = 1f, iconShape = IconShape.SQUIRCLE, plateType = PlateType.FILL_OUTLINE, themedPlateColor = 0xFF0C0D10, themedOutline = 1f, themedOutlineColor = 0xFF3A3D45, iconContent = IconContent.GLYPH, iconColour = IconColour.WHITE, iconScale = 0.72f) },
    IconPreset("Circle line") { it.copy(plateOpacity = 1f, iconShape = IconShape.CIRCLE, plateType = PlateType.FILL_OUTLINE, themedPlateColor = 0xFF0C0D10, themedOutline = 1.2f, themedOutlineColor = 0xFF55585F, iconContent = IconContent.GLYPH, iconColour = IconColour.APP, iconScale = 0.7f) },
    IconPreset("Wallpaper") { it.copy(plateOpacity = 1f, iconShape = IconShape.CIRCLE, plateType = PlateType.FILL, themedPlateColor = WallpaperColours.choices[0][4], iconContent = IconContent.GLYPH, iconColour = IconColour.CUSTOM, themedGlyphColor = WallpaperColours.accent, iconScale = 0.72f) },
    IconPreset("Framed") { it.copy(plateOpacity = 1f, iconShape = IconShape.SQUIRCLE, plateType = PlateType.FILL, themedPlateColor = 0xFF1C1C1E, iconContent = IconContent.FULL, iconColour = IconColour.ORIGINAL, iconScale = 0.7f) },
)

/** Folder tile look from settings: either the app icons' background or the folder's own. */
fun folderLookFor(cfg: DrawerConfig): FolderLook {
    val type = if (cfg.folderSameAsIcons) cfg.plateType else cfg.folderPlateType
    val shape = if (cfg.folderSameAsIcons) cfg.iconShape else cfg.folderShape
    val fillCol = if (cfg.folderSameAsIcons) plateColour(cfg) else colourOf(cfg.folderPlateColor).let { it.copy(alpha = it.alpha * cfg.folderPlateOpacity) }
    val outW = if (cfg.folderSameAsIcons) cfg.themedOutline else cfg.folderOutline
    val outCol = if (cfg.folderSameAsIcons) cfg.themedOutlineColor else cfg.folderOutlineColor
    val fill = when (type) {
        PlateType.FILL, PlateType.FILL_OUTLINE -> fillCol
        PlateType.OUTLINE -> androidx.compose.ui.graphics.Color.Transparent
        // icons without a plate still need a visible folder tile
        PlateType.NONE -> SearchBg
    }
    val outline = if (type == PlateType.OUTLINE || type == PlateType.FILL_OUTLINE)
        androidx.compose.foundation.BorderStroke((outW * 1.1f).dp, colourOf(outCol)) else null
    return FolderLook(
        style = cfg.folderStyle,
        fill = fill,
        outline = outline,
        shape = iconShape(shape),
        cornerFraction = cornerOf(shape),
        showCount = cfg.folderShowCount
    )
}

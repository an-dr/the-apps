package com.quickdrawer.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.GlyphColour
import com.quickdrawer.app.data.IconShape
import com.quickdrawer.app.data.IconStyle

/** Pastel version of an app's colour: readable on dark plates, like Android's themed icons. */
fun pastel(c: Int): Int {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c, hsv)
    hsv[1] = (hsv[1] * 0.55f).coerceAtMost(0.55f)
    hsv[2] = 0.92f
    return android.graphics.Color.HSVToColor(hsv)
}

/** Draws one themed icon: plate (shape + fill + outline) with the app's glyph in a single colour. */
fun renderThemed(app: AppEntry, cfg: DrawerConfig, accent: Int, size: Int = 144): ImageBitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val s = size.toFloat()
    val radius = when (cfg.iconShape) {
        IconShape.CIRCLE -> s / 2f
        IconShape.SQUIRCLE -> s * 0.32f
        IconShape.SQUARE -> s * 0.09f
        IconShape.ORIGINAL -> s * 0.26f
    }
    val stroke = s * 0.022f * cfg.themedOutline
    val rect = RectF(stroke / 2f, stroke / 2f, s - stroke / 2f, s - stroke / 2f)
    if (cfg.themedPlate) {
        c.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cfg.themedPlateColor.toInt() })
    }
    if (stroke > 0f) {
        c.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = cfg.themedOutlineColor.toInt()
        })
    }
    val glyphColour = when (cfg.themedGlyph) {
        GlyphColour.WHITE -> android.graphics.Color.WHITE
        GlyphColour.APP -> pastel(app.mainColour)
        GlyphColour.ACCENT -> accent
        GlyphColour.CUSTOM -> cfg.themedGlyphColor.toInt()
    }
    val g = s * cfg.themedGlyphScale
    val dst = RectF((s - g) / 2f, (s - g) / 2f, (s + g) / 2f, (s + g) / 2f)
    c.drawBitmap(app.glyph.asAndroidBitmap(), null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = PorterDuffColorFilter(glyphColour, PorterDuff.Mode.SRC_IN)
    })
    return bmp.asImageBitmap()
}

/** Picks the right bitmap per app for the current style; themed icons are rendered once and cached. */
@Composable
fun rememberIconProvider(cfg: DrawerConfig): (AppEntry) -> ImageBitmap {
    val accent = Accent.toArgb()
    val themedKey = listOf(
        cfg.iconStyle, cfg.iconShape, cfg.themedGlyph, cfg.themedGlyphColor, cfg.themedPlate, cfg.themedPlateColor,
        cfg.themedOutline, cfg.themedOutlineColor, cfg.themedGlyphScale, accent
    )
    val cache = remember(themedKey) { HashMap<String, ImageBitmap>() }
    return remember(themedKey) {
        when {
            cfg.iconStyle == IconStyle.THEMED -> { a -> cache.getOrPut(a.key()) { renderThemed(a, cfg, accent) } }
            cfg.iconShape == IconShape.ORIGINAL -> { a -> a.icon }
            else -> { a -> a.fullIcon }
        }
    }
}

/** Colour filters only apply to original-style icons; themed ones already have their colours. */
fun effectiveIconFilter(cfg: DrawerConfig): ColorFilter? =
    if (cfg.iconStyle == IconStyle.THEMED) null else iconColorFilter(cfg.iconFilter, cfg.iconTint)

data class ThemedPreset(val name: String, val apply: (DrawerConfig) -> DrawerConfig)

val ThemedPresets = listOf(
    ThemedPreset("Monochrome") { it.copy(iconStyle = IconStyle.THEMED, themedGlyph = GlyphColour.WHITE, themedPlate = false, themedOutline = 0f, themedGlyphScale = 0.85f) },
    ThemedPreset("Pastel") { it.copy(iconStyle = IconStyle.THEMED, iconShape = IconShape.CIRCLE, themedGlyph = GlyphColour.APP, themedPlate = true, themedPlateColor = 0xFF0C0D10, themedOutline = 0f, themedGlyphScale = 0.72f) },
    ThemedPreset("Square line") { it.copy(iconStyle = IconStyle.THEMED, iconShape = IconShape.SQUIRCLE, themedGlyph = GlyphColour.WHITE, themedPlate = true, themedPlateColor = 0xFF0C0D10, themedOutline = 1f, themedOutlineColor = 0xFF3A3D45, themedGlyphScale = 0.72f) },
    ThemedPreset("Circle line") { it.copy(iconStyle = IconStyle.THEMED, iconShape = IconShape.CIRCLE, themedGlyph = GlyphColour.APP, themedPlate = true, themedPlateColor = 0xFF0C0D10, themedOutline = 1.2f, themedOutlineColor = 0xFF55585F, themedGlyphScale = 0.7f) },
)

val PlateSwatches = listOf(0xFF0C0D10, 0xFF1C1C1E, 0xFF2A2D35, 0xFF3A3D45, 0xFFF2F2F5, 0xFF1E2A44, 0xFF2B1E3D)
val OutlineSwatches = listOf(0xFF3A3D45, 0xFF55585F, 0xFF8A8F99, 0xFFFFFFFF, 0xFF7AA2F7, 0xFFF7768E)

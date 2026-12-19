package com.quickdrawer.app.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.quickdrawer.app.data.IconFilter
import com.quickdrawer.app.data.IconShape

val TintSwatches: List<Long> = listOf(
    0xFF7AA2F7, 0xFFBB9AF7, 0xFFF7768E, 0xFFFF9E64,
    0xFFE0AF68, 0xFF9ECE6A, 0xFF73DACA, 0xFFE6EAF5
)

fun iconColorFilter(filter: IconFilter, tint: Long): ColorFilter? = when (filter) {
    IconFilter.ORIGINAL -> null
    IconFilter.MUTED -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.35f) })
    IconFilter.GRAYSCALE -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    IconFilter.TINTED -> {
        // Luminance -> tint color, keeping some floor so dark icons stay visible.
        val c = Color(tint)
        val k = 0.7f
        val base = 0.3f * 255f
        fun row(ch: Float) = floatArrayOf(0.299f * ch * k, 0.587f * ch * k, 0.114f * ch * k, 0f, base * ch)
        ColorFilter.colorMatrix(
            ColorMatrix(row(c.red) + row(c.green) + row(c.blue) + floatArrayOf(0f, 0f, 0f, 1f, 0f))
        )
    }
}

fun iconShape(shape: IconShape): Shape = when (shape) {
    IconShape.ORIGINAL -> RoundedCornerShape(12.dp)
    IconShape.CIRCLE -> CircleShape
    IconShape.SQUIRCLE -> RoundedCornerShape(32)
    IconShape.SQUARE -> RoundedCornerShape(4.dp)
}

/** Same shape as [iconShape] but proportional, so it also reads right at the tiny size inside a folder tile. */
fun miniIconShape(shape: IconShape): Shape = when (shape) {
    IconShape.ORIGINAL -> RoundedCornerShape(26)
    IconShape.CIRCLE -> CircleShape
    IconShape.SQUIRCLE -> RoundedCornerShape(32)
    IconShape.SQUARE -> RoundedCornerShape(9)
}

/** Colours for group tabs (null = theme default). */
val GroupColors: List<Long> = listOf(
    0xFF7AA2F7, 0xFF2AC3DE, 0xFF73DACA, 0xFF9ECE6A, 0xFFE0AF68, 0xFFFF9E64,
    0xFFF7768E, 0xFFFF5D8F, 0xFFBB9AF7, 0xFFC0CAF5, 0xFFFFFFFF, 0xFF565F89
)

fun prettyEnum(e: Enum<*>): String = e.name.lowercase().replaceFirstChar(Char::uppercase)

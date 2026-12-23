package com.quickdrawer.app.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.quickdrawer.app.data.IconShape

val TintSwatches: List<Long> = listOf(
    0xFF7AA2F7, 0xFFBB9AF7, 0xFFF7768E, 0xFFFF9E64,
    0xFFE0AF68, 0xFF9ECE6A, 0xFF73DACA, 0xFFE6EAF5
)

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

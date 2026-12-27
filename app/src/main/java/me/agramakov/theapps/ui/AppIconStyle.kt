package me.agramakov.theapps.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import me.agramakov.theapps.data.IconShape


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

fun prettyEnum(e: Enum<*>): String = e.name.lowercase().replaceFirstChar(Char::uppercase)

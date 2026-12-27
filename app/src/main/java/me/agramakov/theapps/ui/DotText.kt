package me.agramakov.theapps.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import java.text.Normalizer

/** Letters of 5×7 dots: five columns each, the lowest bit at the top. */
private val DotFont: Map<Char, IntArray> = buildMap {
    fun add(c: Char, vararg columns: Int) = put(c, columns)
    add(' ', 0, 0, 0); add(':', 0x36, 0x36); add('.', 0x60, 0x60); add('-', 8, 8, 8, 8); add('/', 0x20, 0x10, 8, 4, 2); add('%', 0x23, 0x13, 8, 0x64, 0x62); add('°', 7, 5, 7); add('+', 8, 8, 0x3E, 8, 8); add(',', 0x50, 0x30)
    add('0', 0x3E, 0x51, 0x49, 0x45, 0x3E); add('1', 0, 0x42, 0x7F, 0x40, 0); add('2', 0x42, 0x61, 0x51, 0x49, 0x46); add('3', 0x21, 0x41, 0x45, 0x4B, 0x31); add('4', 0x18, 0x14, 0x12, 0x7F, 0x10)
    add('5', 0x27, 0x45, 0x45, 0x45, 0x39); add('6', 0x3C, 0x4A, 0x49, 0x49, 0x30); add('7', 1, 0x71, 9, 5, 3); add('8', 0x36, 0x49, 0x49, 0x49, 0x36); add('9', 6, 0x49, 0x49, 0x29, 0x1E)
    add('A', 0x7E, 0x11, 0x11, 0x11, 0x7E); add('B', 0x7F, 0x49, 0x49, 0x49, 0x36); add('C', 0x3E, 0x41, 0x41, 0x41, 0x22); add('D', 0x7F, 0x41, 0x41, 0x22, 0x1C); add('E', 0x7F, 0x49, 0x49, 0x49, 0x41)
    add('F', 0x7F, 9, 9, 9, 1); add('G', 0x3E, 0x41, 0x49, 0x49, 0x7A); add('H', 0x7F, 8, 8, 8, 0x7F); add('I', 0x41, 0x7F, 0x41); add('J', 0x20, 0x40, 0x41, 0x3F, 1); add('K', 0x7F, 8, 0x14, 0x22, 0x41)
    add('L', 0x7F, 0x40, 0x40, 0x40, 0x40); add('M', 0x7F, 2, 0x0C, 2, 0x7F); add('N', 0x7F, 4, 8, 0x10, 0x7F); add('O', 0x3E, 0x41, 0x41, 0x41, 0x3E); add('P', 0x7F, 9, 9, 9, 6); add('Q', 0x3E, 0x41, 0x51, 0x21, 0x5E)
    add('R', 0x7F, 9, 0x19, 0x29, 0x46); add('S', 0x46, 0x49, 0x49, 0x49, 0x31); add('T', 1, 1, 0x7F, 1, 1); add('U', 0x3F, 0x40, 0x40, 0x40, 0x3F); add('V', 0x1F, 0x20, 0x40, 0x20, 0x1F); add('W', 0x3F, 0x40, 0x38, 0x40, 0x3F)
    add('X', 0x63, 0x14, 8, 0x14, 0x63); add('Y', 7, 8, 0x70, 8, 7); add('Z', 0x61, 0x51, 0x49, 0x45, 0x43)
}

/** [s] in letters there are dots for, or null. */
internal fun dottable(s: String): String? =
    Normalizer.normalize(s.uppercase(), Normalizer.Form.NFD).filterNot { it.category == CharCategory.NON_SPACING_MARK }.takeIf { t -> t.all { it in DotFont } }

/** [text], which must be [dottable], as large as fits; [align] 0 = left, 0.5 = middle. */
@Composable
internal fun DotText(text: String, colour: Color, modifier: Modifier = Modifier, align: Float = 0.5f) {
    val letters = text.map { DotFont.getValue(it) }
    val columns = letters.sumOf { it.size + 1 } - 1
    Canvas(modifier.semantics { this.text = AnnotatedString(text) }) {
        val step = minOf(size.width / columns.coerceAtLeast(1), size.height / 7f)
        var x = (size.width - step * columns) * align
        val y = (size.height - step * 7) / 2
        letters.forEach { l ->
            l.forEach { bits ->
                for (row in 0..6) if (bits shr row and 1 == 1) drawCircle(colour, step * 0.42f, Offset(x + step / 2, y + (row + 0.5f) * step))
                x += step
            }
            x += step
        }
    }
}

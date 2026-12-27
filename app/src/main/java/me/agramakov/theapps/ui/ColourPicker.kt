package me.agramakov.theapps.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One colour setting: name and current colour; tapping it opens the picker right below, so previews stay in view. */
@Composable
fun ColourRow(title: String, value: Long, onSelect: (Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = !open }.padding(vertical = 8.dp)
        ) {
            Text(title, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(colourName(value), color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(28.dp).clip(CircleShape).background(colourOf(value)).border(1.dp, TextSecondary.copy(alpha = 0.4f), CircleShape))
        }
        if (open) ColourPicker(value, onSelect)
    }
}

/** Wallpaper colours, a fixed palette, or any colour at all. Every touch applies at once. */
@Composable
fun ColourPicker(value: Long?, onSelect: (Long) -> Unit) {
    val sources = if (WallpaperColours.available) listOf("Wallpaper", "Fixed", "Custom") else listOf("Fixed", "Custom")
    var source by remember {
        mutableIntStateOf(when {
            value != null && WallpaperColours.isRef(value) -> sources.indexOf("Wallpaper").coerceAtLeast(0)
            value == null || FixedColours.any { value in it } -> sources.indexOf("Fixed")
            else -> sources.indexOf("Custom")
        })
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
        Segments(sources, source) { source = it }
        when (sources[source]) {
            "Wallpaper" -> {
                Palette(WallpaperColours.choices, value, onSelect)
                Text("These change with your wallpaper.", color = TextSecondary, fontSize = 12.sp)
            }
            "Fixed" -> Palette(FixedColours, value, onSelect)
            else -> CustomColour(value ?: 0xFF7AA2F7, onSelect)
        }
    }
}

/** A few options side by side, one of them chosen. */
@Composable
fun Segments(options: List<String>, chosen: Int, onChoose: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TextSecondary.copy(alpha = 0.12f)).padding(3.dp)) {
        options.forEachIndexed { i, name ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (i == chosen) Accent.copy(alpha = 0.3f) else Color.Transparent)
                    .semantics { selected = i == chosen }
                    .clickable { onChoose(i) }
                    .padding(vertical = 8.dp)
            ) { Text(name, color = if (i == chosen) TextPrimary else TextSecondary, fontSize = 13.sp, maxLines = 1) }
        }
    }
}

@Composable
private fun Palette(rows: List<List<Long>>, value: Long?, onSelect: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { c ->
                    val on = c == value
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colourOf(c))
                            .border(if (on) 3.dp else 1.dp, if (on) TextPrimary else TextSecondary.copy(alpha = 0.3f), CircleShape)
                            .semantics { contentDescription = "Colour ${"#%06X".format(WallpaperColours.argb(c) and 0xFFFFFF)}"; selected = on }
                            .clickable { onSelect(c) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomColour(value: Long, onSelect: (Long) -> Unit) {
    // the hue is kept here: grey and black have none, so it can't be read back from the colour
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(WallpaperColours.argb(value), it) } }
    var hue by remember { mutableStateOf(hsv[0]) }
    var sat by remember { mutableStateOf(hsv[1]) }
    var bright by remember { mutableStateOf(hsv[2]) }
    var hex by remember { mutableStateOf("#%06X".format(WallpaperColours.argb(value) and 0xFFFFFF)) }
    val select by rememberUpdatedState(onSelect)
    fun apply() {
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, bright))
        hex = "#%06X".format(argb and 0xFFFFFF)
        select(argb.toLong() and 0xFFFFFFFF)
    }
    val pure = Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f)
    // left to right: grey to colourful; bottom to top: dark to bright
    Canvas(
        Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(14.dp))
            .semantics { contentDescription = "Saturation and brightness" }
            .touch { x, y -> sat = x; bright = 1f - y; apply() }
    ) {
        drawRect(Brush.horizontalGradient(listOf(Color.White, pure)))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val at = Offset(sat * size.width, (1f - bright) * size.height)
        drawCircle(Color.Black.copy(alpha = 0.5f), 10.dp.toPx(), at, style = Stroke(4.dp.toPx()))
        drawCircle(Color.White, 10.dp.toPx(), at, style = Stroke(2.dp.toPx()))
    }
    Canvas(
        Modifier.fillMaxWidth().height(28.dp).clip(CircleShape)
            .semantics { contentDescription = "Hue" }
            .touch { x, _ -> hue = x * 360f; apply() }
    ) {
        drawRect(Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) }))
        val x = (hue / 360f * size.width).coerceIn(6.dp.toPx(), size.width - 6.dp.toPx())
        drawRoundRect(Color.White, Offset(x - 4.dp.toPx(), 2.dp.toPx()), Size(8.dp.toPx(), size.height - 4.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
    }
    OutlinedTextField(
        value = hex,
        onValueChange = { t ->
            hex = t.take(7)
            parseColour(hex)?.let { c ->
                val new = FloatArray(3).also { android.graphics.Color.colorToHSV(c.toInt(), it) }
                hue = new[0]; sat = new[1]; bright = new[2]
                select(c)
            }
        },
        label = { Text("Colour code") }, singleLine = true, modifier = Modifier.width(160.dp)
    )
}

/** Touching or dragging gives the finger's place as 0..1 in both directions; the page doesn't scroll meanwhile. */
private fun Modifier.touch(onTouch: (Float, Float) -> Unit): Modifier = pointerInput(Unit) {
    fun report(p: Offset) = onTouch((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume(); report(down.position)
        drag(down.id) { it.consume(); report(it.position) }
    }
}

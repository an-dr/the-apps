package com.quickdrawer.app.ui

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * A colour setting is a Long: either a fixed colour (0xFFrrggbb) or a reference to one of the phone's wallpaper
 * colours, which is looked up when drawing. A reference follows the wallpaper and works on another phone too.
 */
object WallpaperColours {
    private const val BASE = 1L shl 32

    /** Reference to tone [tone] (0 white .. 1000 black) of palette [palette] (1-3 accents, 4-5 greys). */
    private fun ref(palette: Int, tone: Int) = BASE + palette * 10_000 + tone

    private val names = mapOf(1 to "accent1", 2 to "accent2", 3 to "accent3", 4 to "neutral1", 5 to "neutral2")

    /** What the picker offers, a row per palette, light to dark. */
    val choices: List<List<Long>> = (1..5).map { p -> listOf(50, 200, 400, 600, 800, 900).map { ref(p, it) } }

    /** For the most useful starting points. */
    val accent = ref(1, 200)
    val panel = ref(4, 900)

    /** Current values; empty where Android has no wallpaper colours (before 12). */
    private var values by mutableStateOf<Map<Long, Int>>(emptyMap())
    val available: Boolean get() = values.isNotEmpty()

    fun isRef(value: Long) = value >= BASE

    /** Reads the phone's current colours; cheap, called whenever a screen of ours opens. */
    fun load(ctx: Context) {
        if (Build.VERSION.SDK_INT < 31) return
        val new = choices.flatten().associateWith { v ->
            val id = ctx.resources.getIdentifier("system_${names[((v - BASE) / 10_000).toInt()]}_${(v - BASE) % 10_000}", "color", "android")
            if (id != 0) ctx.getColor(id) else DrawerColors.accent.toArgb()
        }
        if (new != values) values = new
    }

    fun argb(value: Long): Int = if (isRef(value)) values[value] ?: 0xFF7AA2F7.toInt() else value.toInt()
}

/** The colour to draw for a colour setting. */
fun colourOf(value: Long): Color = Color(WallpaperColours.argb(value))

fun colourName(value: Long): String = if (WallpaperColours.isRef(value)) "Wallpaper" else "#%06X".format(value and 0xFFFFFF)

/** "#7AA2F7", "7aa2f7" or "abc" as a colour setting; null if it isn't one. */
fun parseColour(text: String): Long? {
    val hex = text.trim().removePrefix("#")
    val full = if (hex.length == 3) hex.map { "$it$it" }.joinToString("") else hex
    if (full.length != 6) return null
    return full.toLongOrNull(16)?.let { it or 0xFF000000 }
}

/** Fixed colours the picker offers: a row of greys, then vivid, soft and dark ones. */
val FixedColours: List<List<Long>> = listOf(
    listOf(0xFFFFFFFF, 0xFFE6EAF5, 0xFF8A8F99, 0xFF55585F, 0xFF1C1C1E, 0xFF000000),
    listOf(0xFFE5484D, 0xFFFF8A00, 0xFFFFC53D, 0xFF30A46C, 0xFF0091FF, 0xFF8E4EC6),
    listOf(0xFFF7768E, 0xFFFF9E64, 0xFFE0AF68, 0xFF9ECE6A, 0xFF7AA2F7, 0xFFBB9AF7),
    listOf(0xFF2A1A16, 0xFF3A2E12, 0xFF14201B, 0xFF12303A, 0xFF161922, 0xFF1E1628),
)

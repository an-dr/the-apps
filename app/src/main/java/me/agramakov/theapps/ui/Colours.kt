package me.agramakov.theapps.ui

import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import kotlin.math.abs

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

    /** Current values; empty where there is no way to tell. */
    private var values by mutableStateOf<Map<Long, Int>>(emptyMap())
    val available: Boolean get() = values.isNotEmpty()

    fun isRef(value: Long) = value >= BASE

    /**
     * Reads the phone's current colours; cheap, called whenever a screen of ours opens. Android's own palette comes
     * first. Some phones keep that one grey whatever the wallpaper is (Nothing OS), or have none (before
     * Android 12); then the palette is made from the wallpaper's main colours.
     */
    fun load(ctx: Context) {
        val system = if (Build.VERSION.SDK_INT >= 31) system(ctx) else emptyMap()
        val new = if (system.any { chroma(it.value) > 8f }) system else fromWallpaper(mainColours(ctx)) ?: system
        if (new != values) values = new
    }

    private fun chroma(argb: Int) = FloatArray(3).also { ColorUtils.colorToM3HCT(argb, it) }[1]

    private fun mainColours(ctx: Context): List<Int> {
        if (Build.VERSION.SDK_INT < 27) return emptyList()
        val c = runCatching { WallpaperManager.getInstance(ctx).getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull() ?: return emptyList()
        return listOfNotNull(c.primaryColor, c.secondaryColor, c.tertiaryColor).map { it.toArgb() }
    }

    /** The same rows and tones as Android's palette, from the hues of [colours]; null if they are all grey. */
    internal fun fromWallpaper(colours: List<Int>): Map<Long, Int>? {
        val found = colours.map { c -> FloatArray(3).also { ColorUtils.colorToM3HCT(c, it) } }.filter { it[1] >= 12f }.sortedByDescending { it[1] }
        val hues = found.fold(emptyList<FloatArray>()) { taken, c ->
            if (taken.any { val d = abs(it[0] - c[0]); minOf(d, 360f - d) < 25f }) taken else taken + c
        }
        val main = hues.firstOrNull() ?: return null
        val rows = listOf(
            main[0] to maxOf(main[1], 48f),
            hues.getOrNull(1)?.let { it[0] to maxOf(it[1], 36f) } ?: (main[0] to 20f),
            hues.getOrNull(2)?.let { it[0] to maxOf(it[1], 36f) } ?: ((main[0] + 60f) % 360f to 36f),
            main[0] to 5f, main[0] to 12f
        )
        return choices.flatMapIndexed { i, tones -> tones.map { v -> v to ColorUtils.M3HCTToColor(rows[i].first, rows[i].second, lightness((v - BASE) % 10_000)) } }.toMap()
    }

    /** How light Android draws a tone. */
    private fun lightness(tone: Long) = if (tone == 50L) 95f else 100f - tone / 10f

    @androidx.annotation.RequiresApi(31)
    private fun system(ctx: Context): Map<Long, Int> = choices.flatten().associateWith { v ->
            val id = ctx.resources.getIdentifier("system_${names[((v - BASE) / 10_000).toInt()]}_${(v - BASE) % 10_000}", "color", "android")
            if (id != 0) ctx.getColor(id) else DrawerColors.accent.toArgb()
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

package me.agramakov.theapps.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import me.agramakov.theapps.ui.WallpaperColours
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
enum class WidgetFont { SYSTEM, LIGHT, BOLD, SERIF, MONO, DOTS }

/**
 * How things look: one background for icons, folders and widgets, and what each of them has on it.
 * Sizes and positions aren't part of it; they belong to the place something is in.
 */
@Serializable
data class Style(
    val id: String,
    val name: String,
    // the background of everything
    val shape: IconShape = IconShape.SQUIRCLE,
    val fill: Long = 0xFF1E2129,
    val opacity: Float = 1f,
    /** Of the wallpaper behind it, in dp. Only shows through a fill that isn't opaque, and only on the home screen. */
    val blur: Int = 0,
    val outline: Float = 0f,         // 0 = none
    val outlineColour: Long = 0xFF55585F,
    // icons
    val iconBackground: Boolean = true,
    val iconContent: IconContent = IconContent.GLYPH,
    val iconColour: IconColour = IconColour.WHITE,
    val customColour: Long = 0xFFFFFFFF,
    val iconScale: Float = 0.72f,
    // folders
    val folderContents: FolderStyle = FolderStyle.GRID4,
    val folderCount: Boolean = false,
    val openOpacity: Float = 1f,
    val openCorners: Int = 28,
    val openDim: Float = 0.45f,
    val openBlur: Int = 24,
    // widgets
    val text: Long = 0xFFF2F4FA,
    val accent: Long = 0xFF7AA2F7,
    val font: WidgetFont = WidgetFont.SYSTEM,
    val corners: Int = 24
) {
    val builtIn: Boolean get() = BuiltInStyles.any { it.id == id }
    private val plate: PlateType get() = when {
        outline <= 0f -> PlateType.FILL
        opacity <= 0f -> PlateType.OUTLINE
        else -> PlateType.FILL_OUTLINE
    }

    /** [c] with its icons in this style. */
    fun icons(c: DrawerConfig): DrawerConfig = c.copy(
        plateType = if (iconBackground) plate else PlateType.NONE, iconShape = shape, themedPlateColor = fill, plateOpacity = opacity,
        themedOutline = outline, themedOutlineColor = outlineColour, iconContent = iconContent,
        // the accent is the style's own, not the drawer's
        iconColour = if (iconColour == IconColour.ACCENT) IconColour.CUSTOM else iconColour,
        themedGlyphColor = if (iconColour == IconColour.ACCENT) accent else customColour,
        iconScale = iconScale, iconBlur = blur
    )

    /** [c] with its folders in this style. */
    fun folders(c: DrawerConfig): DrawerConfig = c.copy(
        folderSameAsIcons = false, folderPlateType = plate, folderShape = shape, folderPlateColor = fill, folderPlateOpacity = opacity,
        folderOutline = outline, folderOutlineColor = outlineColour, folderStyle = folderContents, folderShowCount = folderCount, folderBlur = blur,
        folderView = c.openFolder.copy(colour = fill, opacity = openOpacity, corners = openCorners, dim = openDim, outline = outline > 0f, text = text, ownOutline = true, blur = openBlur)
    )
}

/** Come with the app and can't be changed, only copied: there is always something to go back to. */
val BuiltInStyles: List<Style> = listOf(
    Style("original", "Original", shape = IconShape.ORIGINAL, iconBackground = false, iconContent = IconContent.FULL, iconColour = IconColour.ORIGINAL, iconScale = 1f),
    Style("mono", "Monochrome", shape = IconShape.CIRCLE, fill = 0xFF000000, opacity = 0.35f, iconBackground = false, iconScale = 0.85f, accent = 0xFFFFFFFF, font = WidgetFont.LIGHT),
    Style("pastel", "Pastel", shape = IconShape.CIRCLE, fill = 0xFF0C0D10, iconColour = IconColour.APP, accent = 0xFFF2B8C6),
    Style("square-line", "Square line", fill = 0xFF0C0D10, outline = 1f, outlineColour = 0xFF3A3D45),
    Style("circle-line", "Circle line", shape = IconShape.CIRCLE, fill = 0xFF0C0D10, outline = 1.2f, iconColour = IconColour.APP, iconScale = 0.7f),
    Style("wallpaper", "Wallpaper", shape = IconShape.CIRCLE, fill = WallpaperColours.choices[0][4], iconColour = IconColour.CUSTOM, customColour = WallpaperColours.accent, text = WallpaperColours.choices[0][0], accent = WallpaperColours.accent),
    Style("framed", "Framed", fill = 0xFF1C1C1E, iconContent = IconContent.FULL, iconColour = IconColour.ORIGINAL, iconScale = 0.7f),
    Style("glass", "Glass", fill = 0xFFFFFFFF, opacity = 0.16f, blur = 24, outline = 0.6f, outlineColour = 0xFFB9BDC8, accent = 0xFFFFFFFF, corners = 28,
        openOpacity = 0.25f, openDim = 0.7f),
    Style("dark-glass", "Dark glass", shape = IconShape.CIRCLE, fill = 0xFF000000, opacity = 0.4f, blur = 20, iconColour = IconColour.WHITE, openOpacity = 0.9f),
    Style("dots", "Dots", shape = IconShape.CIRCLE, fill = 0xFF000000, accent = 0xFFE5303A, font = WidgetFont.DOTS, folderContents = FolderStyle.GRID9, corners = 30),
    Style("paper", "Paper", fill = 0xFFF4F1EA, iconColour = IconColour.CUSTOM, customColour = 0xFF23252B, text = 0xFF23252B, accent = 0xFFB4532A, outlineColour = 0xFFD8D2C4, outline = 0.8f, font = WidgetFont.SERIF),
    Style("terminal", "Terminal", shape = IconShape.SQUARE, fill = 0xFF050805, outline = 1f, outlineColour = 0xFF1F5B33, iconColour = IconColour.CUSTOM, customColour = 0xFF5CE08A, text = 0xFF5CE08A, accent = 0xFFB6F5CB, font = WidgetFont.MONO, corners = 6, openCorners = 6),
)

/** Where a style is used. */
@Serializable
enum class StyleUse(val title: String, val home: Boolean) {
    HOME_ICONS("Home icons", true), HOME_FOLDERS("Home folders", true), HOME_WIDGETS("Home widgets", true),
    DRAWER_ICONS("Drawer icons", false), DRAWER_FOLDERS("Drawer folders", false), DRAWER_WIDGETS("Drawer widgets", false)
}

/** Widgets about the same thing open the same app. [usual] is what a tap does as long as none was chosen. */
@Serializable
enum class TapGroup(val title: String, val word: String, val usual: String) {
    CLOCK("Clock and alarms", "clock", "The phone's clock"), CALENDAR("Calendar and dates", "calendar", "The phone's calendar"), WEATHER("Weather, sun and moon", "weather", "Nothing"),
    NOTE("Notes", "note", "Edit the note"), SEARCH("Search", "search", "Search in the drawer"), BATTERY("Battery", "battery", "Battery settings"), STORAGE("Storage and memory", "storage", "Storage settings")
}

/** Chosen in place of an app. */
const val OPENS_NOTHING = ""

/** The app's own widgets, and how many cells one takes when it's added. */
@Serializable
enum class OwnKind(val title: String, val about: String, val w: Int, val h: Int) {
    CLOCK("Clock", "Time and date", 4, 2),
    ANALOGUE("Analogue clock", "Two hands and a dial", 2, 2),
    WORLD("World clock", "The time somewhere else", 2, 1),
    DATE("Date", "Weekday, day and month", 2, 1),
    DAY("Day", "Today's number, large", 1, 1),
    MONTH("Month", "Calendar of this month", 4, 3),
    AGENDA("Next events", "From your calendars", 4, 2),
    WEATHER("Weather", "Now, and today's range", 2, 2),
    FORECAST("Forecast", "Hours or days ahead", 4, 2),
    SUN("Sunrise and sunset", "For your weather place", 2, 1),
    MOON("Moon", "Its phase tonight", 1, 1),
    CONTROLS("Controls", "Torch, sound, Wi-Fi and more", 4, 1),
    BUTTON("Single control", "One of them, as a button", 1, 1),
    VOLUME("Volume", "Slide to change it", 4, 1),
    MUSIC("Music buttons", "Back, play or pause, next", 4, 1),
    BATTERY("Battery", "Charge and what it's doing", 2, 1),
    STORAGE("Storage and memory", "How full they are", 2, 1),
    ALARM("Next alarm", "When it rings", 2, 1),
    COUNTDOWN("Countdown", "Days to or since a date", 2, 2),
    YEAR("Year in dots", "How much of it has passed", 4, 2),
    NOTE("Note", "A few words of your own", 2, 2),
    SEARCH("Search", "Opens the drawer's search", 4, 1);

    /** Null for those that are buttons themselves. */
    val opens: TapGroup? get() = when (this) {
        CLOCK, ANALOGUE, WORLD, ALARM -> TapGroup.CLOCK
        DATE, DAY, MONTH, AGENDA, COUNTDOWN, YEAR -> TapGroup.CALENDAR
        WEATHER, FORECAST, SUN, MOON -> TapGroup.WEATHER
        NOTE -> TapGroup.NOTE
        SEARCH -> TapGroup.SEARCH
        BATTERY -> TapGroup.BATTERY
        STORAGE -> TapGroup.STORAGE
        CONTROLS, BUTTON, VOLUME, MUSIC -> null
    }

    /** Shows nothing useful before it was told something. */
    val needsSetup: Boolean get() = this == WORLD || this == WEATHER || this == FORECAST || this == SUN || this == COUNTDOWN || this == NOTE || this == BUTTON
}

@Serializable
enum class Control(val title: String) {
    TORCH("Torch"), RINGER("Sound"), DND("Do not disturb"), ROTATE("Auto-rotate"),
    WIFI("Wi-Fi"), DATA("Internet"), BLUETOOTH("Bluetooth"), HOTSPOT("Hotspot"), AIRPLANE("Aeroplane mode"), LOCATION("Location"), NFC("NFC"), SAVER("Battery saver"),
    LOCK("Lock screen"), SCREENSHOT("Screenshot"), PANEL("Quick settings"), POWER("Power menu"),
    CAMERA("Camera"), TIMER("Timer"), SETTINGS("Settings")
}

/** One of the app's own widgets. Its [id] is negative, so it can stand wherever an Android widget's id can. */
@Serializable
data class OwnWidget(
    val id: Int,
    val kind: OwnKind,
    /** Null = as all widgets in the same place. */
    val style: String? = null,
    /** A note, a countdown's name or a city's. */
    val text: String = "",
    val zone: String = "",
    /** Countdown: days since 1970. */
    val day: Long = 0,
    val controls: List<Control> = emptyList(),
    /** Forecast by hour instead of by day. */
    val hourly: Boolean = false,
    /** App a tap opens, or [OPENS_NOTHING]; null = as all of its [TapGroup]. */
    val opens: String? = null
)

/** Where the weather is for. */
@Serializable
data class Place(val name: String, val lat: Double, val lon: Double)

@Serializable
data class StyleBook(
    /** The user's own ones. */
    val styles: List<Style> = emptyList(),
    val uses: Map<StyleUse, String> = emptyMap(),
    val widgets: List<OwnWidget> = emptyList(),
    val place: Place? = null,
    val fahrenheit: Boolean = false,
    /** App a tap on widgets opens, or [OPENS_NOTHING]; the usual thing where there is none. */
    val opens: Map<TapGroup, String> = emptyMap()
) {
    fun opening(g: TapGroup, app: String?) = copy(opens = if (app == null) opens - g else opens + (g to app))
    fun opensOf(w: OwnWidget): String? = w.opens ?: opens[w.kind.opens]

    val all: List<Style> get() = styles + BuiltInStyles
    fun find(id: String?): Style? = if (id == null) null else all.firstOrNull { it.id == id }
    /** Null only before the looks from earlier versions were turned into styles. */
    fun of(use: StyleUse): Style? = uses[use]?.let { find(it) ?: BuiltInStyles.first() }
    fun usesOf(id: String): List<StyleUse> = StyleUse.entries.filter { uses[it] == id }
    fun put(s: Style) = copy(styles = if (styles.any { it.id == s.id }) styles.map { if (it.id == s.id) s else it } else styles + s)

    /** Whatever used the deleted style goes back to the first built-in one. */
    fun delete(id: String) = copy(
        styles = styles.filterNot { it.id == id }, uses = uses.mapValues { if (it.value == id) BuiltInStyles.first().id else it.value },
        widgets = widgets.map { if (it.style == id) it.copy(style = null) else it }
    )

    companion object {
        /** Turns the settings from before there were styles into styles, so nothing looks different. */
        fun from(c: DrawerConfig, home: HomeLayout): StyleBook {
            val made = mutableListOf<Style>()
            fun keep(s: Style): String {
                val same = (BuiltInStyles + made).firstOrNull { it.copy(id = "", name = "", blur = if (it.opacity < 1f) it.blur else 0) == s.copy(id = "", name = "", blur = if (s.opacity < 1f) s.blur else 0) }
                return same?.id ?: s.also { made += it }.id
            }
            fun icons(c: DrawerConfig, id: String, name: String, blur: Int) = Style(
                id, name, c.iconShape, if (c.plateType == PlateType.NONE) 0xFF1E2129 else c.themedPlateColor,
                if (c.plateType == PlateType.OUTLINE) 0f else if (c.plateType == PlateType.NONE) 1f else c.plateOpacity, blur,
                if (c.plateType == PlateType.OUTLINE || c.plateType == PlateType.FILL_OUTLINE) c.themedOutline.coerceAtLeast(0.3f) else 0f, c.themedOutlineColor,
                c.plateType != PlateType.NONE, c.iconContent, c.iconColour, c.themedGlyphColor, c.iconScale, accent = c.accentColor
            )
            fun folders(c: DrawerConfig, base: Style): Style {
                val v = c.openFolder
                val own = if (c.folderSameAsIcons) base else base.copy(
                    shape = c.folderShape, fill = if (c.folderPlateType == PlateType.NONE) 0xFF1E2129 else c.folderPlateColor,
                    opacity = if (c.folderPlateType == PlateType.OUTLINE) 0f else if (c.folderPlateType == PlateType.NONE) 1f else c.folderPlateOpacity,
                    outline = if (c.folderPlateType == PlateType.OUTLINE || c.folderPlateType == PlateType.FILL_OUTLINE) c.folderOutline.coerceAtLeast(0.3f) else 0f,
                    outlineColour = c.folderOutlineColor
                )
                return own.copy(folderContents = c.folderStyle, folderCount = c.folderShowCount, openOpacity = v.opacity, openCorners = v.corners, openDim = v.dim)
            }
            /** Styles for the icons and the folders of a place; one for both if they have the same background. */
            fun place(c: DrawerConfig, id: String, name: String): Pair<String, String> {
                val i = icons(c, id, name, home.iconBlur)
                BuiltInStyles.firstOrNull { b -> b.icons(c).copy(iconBlur = 0) == c.copy(iconBlur = 0) && c.folderSameAsIcons && c.folderStyle == b.folderContents && !c.folderShowCount && c.folderView == null }
                    ?.let { return it.id to it.id }
                val f = folders(c, i)
                if (c.folderSameAsIcons) return keep(f).let { it to it }
                return keep(i) to keep(f.copy(id = "$id-folders", name = "$name folders"))
            }
            val drawer = place(c, "drawer", "My drawer")
            val h = if (home.icons == null) drawer else place(home.icons.applyTo(c), "home", "My home")
            return StyleBook(made, mapOf(
                StyleUse.HOME_ICONS to h.first, StyleUse.HOME_FOLDERS to h.second, StyleUse.HOME_WIDGETS to h.second,
                StyleUse.DRAWER_ICONS to drawer.first, StyleUse.DRAWER_FOLDERS to drawer.second, StyleUse.DRAWER_WIDGETS to drawer.second
            ))
        }
    }
}

/** The drawer's settings with its styles applied. */
fun DrawerConfig.forDrawer(): DrawerConfig = StyleStore.book.let { b ->
    val icons = b.of(StyleUse.DRAWER_ICONS)?.icons(this) ?: this
    b.of(StyleUse.DRAWER_FOLDERS)?.folders(icons) ?: icons
}

/** Styles and own widgets; both the drawer and the home screen draw from here. */
object StyleStore {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val writer: java.util.concurrent.ExecutorService = java.util.concurrent.Executors.newSingleThreadExecutor()
    private var loaded = false

    var book by mutableStateOf(StyleBook())
        private set

    private fun file(ctx: Context) = File(ctx.filesDir, "styles.json")

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val f = file(ctx)
        if (f.exists()) runCatching { book = json.decodeFromString(StyleBook.serializer(), f.readText()) }
            .onFailure { runCatching { f.copyTo(File(ctx.filesDir, "styles.broken.json"), overwrite = true) } }
        // the first start with styles: they begin as what was there
        if (book.uses.isEmpty()) {
            HomeStore.load(ctx)
            set(ctx, StyleBook.from(CategoryStore(ctx.applicationContext).load(), HomeStore.layout).copy(widgets = book.widgets, place = book.place, opens = book.opens))
        }
    }

    /** Sliders change it many times a second; only the newest is written. */
    fun set(ctx: Context, new: StyleBook) {
        book = new
        loaded = true
        val f = file(ctx.applicationContext)
        writer.execute {
            if (book !== new) return@execute
            runCatching {
                val tmp = File(f.path + ".tmp")
                tmp.writeText(json.encodeToString(StyleBook.serializer(), new))
                if (!tmp.renameTo(f)) f.writeText(tmp.readText())
            }
        }
    }

    fun widget(id: Int): OwnWidget? = book.widgets.firstOrNull { it.id == id }

    /** Makes a new widget and returns its id. */
    fun add(ctx: Context, kind: OwnKind): Int {
        val id = (book.widgets.minOfOrNull { it.id } ?: 0) - 1
        val controls = when (kind) { OwnKind.CONTROLS -> listOf(Control.WIFI, Control.BLUETOOTH, Control.TORCH, Control.RINGER); OwnKind.BUTTON -> listOf(Control.TORCH); else -> emptyList() }
        set(ctx, book.copy(widgets = book.widgets + OwnWidget(id, kind, controls = controls)))
        return id
    }

    fun change(ctx: Context, w: OwnWidget) = set(ctx, book.copy(widgets = book.widgets.map { if (it.id == w.id) w else it }))
    fun remove(ctx: Context, id: Int) = set(ctx, book.copy(widgets = book.widgets.filterNot { it.id == id }))
}

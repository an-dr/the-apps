package dev.an_dr.theapps.data

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.Serializable

data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val defaultCategoryId: String,
    val icon: ImageBitmap,      // system-shaped icon
    val fullIcon: ImageBitmap,  // unmasked square (adaptive layers / legacy on a plate), for custom shapes
    val glyph: ImageBitmap,     // white silhouette for themed icons
    val mainColour: Int,        // brand colour, for pastel themed glyphs
    /** Set for apps in the work profile. */
    val work: android.os.UserHandle? = null,
    /** Can't be used right now: the work profile is paused, or the app was suspended. */
    val paused: Boolean = false,
    /** For a shortcut: the icon of the app it belongs to. */
    val badge: ImageBitmap? = null,
    /** In the private space; [work] is its profile then. */
    val private: Boolean = false
) {
    /** Set for a shortcut an app put on the home screen ("#" and its id in place of the activity). */
    val shortcut: String? get() = if (activityName.startsWith("#")) activityName.drop(1) else null
    val savedKey: String get() = "$packageName/$activityName" + if (private) PRIVATE_SUFFIX else if (work != null) WORK_SUFFIX else ""
    /** What groups and hiding go by. The work copy of an app is separate from the personal one. */
    val owner: String get() = if (private) packageName + PRIVATE_SUFFIX else if (work != null) packageName + WORK_SUFFIX else packageName
}

/** Marks work apps in saved keys: "package/activity@work". Not the profile's number, which differs per phone. */
const val WORK_SUFFIX = "@work"

/** Only tells them apart while the app runs: nothing about private apps is ever saved. */
const val PRIVATE_SUFFIX = "@private"

/** Whether a saved key stands for a shortcut, not an app. */
fun isShortcut(key: String): Boolean = key.substringAfter('/').startsWith("#")

/** [AppEntry.owner] from a saved key. */
fun ownerOf(key: String): String = key.substringBefore('/') + if (key.endsWith(WORK_SUFFIX)) WORK_SUFFIX else ""

@Serializable
data class CategoryDef(
    val id: String,
    val name: String,
    val iconKey: String,
    val isBuiltIn: Boolean = false,
    val color: Long? = null   // tab icon colour; null = theme colours
)

@Serializable
data class DrawerConfig(
    val categories: List<CategoryDef> = defaultCategories(),
    val appOverrides: Map<String, String> = emptyMap(), // AppEntry.owner -> categoryId
    val hiddenPackages: Set<String> = emptySet(),
    val railOnRight: Boolean = false, // legacy, migrated to tabPosition
    val tabPosition: TabPosition = TabPosition.LEFT,
    val slideToSelect: Boolean = true,
    val background: BackgroundMode = BackgroundMode.DIM,
    val blurRadius: Int = 40,
    val dimAmount: Float = 0.55f,
    val panelOpacity: Float = 0.95f,
    val showGroupNames: Boolean = true,
    val showAppNames: Boolean = true,
    val iconFilter: IconFilter = IconFilter.ORIGINAL,
    val iconShape: IconShape = IconShape.ORIGINAL,
    val iconTint: Long = 0xFF7AA2F7,
    val animation: OpenAnimation = OpenAnimation.SCALE,
    val animationMs: Int = 220,
    val inAppAnimations: Boolean = true,
    val appOpening: AppOpening = AppOpening.GROW,
    val launchBackdrop: LaunchBackdrop = LaunchBackdrop.ZOOM,
    /** An app left by swiping home shrinks into its icon. */
    val closeIntoIcon: Boolean = true,
    val pageTransition: PageTransition = PageTransition.SHRINK,
    val pageLook: PageLook = PageLook.SEGMENTS,
    val pageNameLook: PageNameLook = PageNameLook.STRIP,
    /** How long names stay after a swipe, in milliseconds. */
    val pageNamesStay: Int = 800,
    /** Pages without a name show their number. */
    val pageNumbers: Boolean = false,
    /** The page indicator is only seen while pages move or it is touched, and for a moment after; it can be touched all the same. */
    val pageBarHides: Boolean = false,
    /** Work apps in the drawer and search. */
    val showWork: Boolean = true,
    /** Group for work apps that weren't moved by hand; null = the same rules as for personal apps. */
    val workGroup: String? = null,
    val autoGroup: Boolean = true,              // put apps into groups by their Play category
    val sortMode: SortMode = SortMode.NAME,
    val appOrder: Map<String, List<String>> = emptyMap(), // groupId -> app keys (manual sort)
    val accentColor: Long = 0xFF7AA2F7,
    val panelColor: Long = 0xFF161922,
    val folders: List<FolderDef> = emptyList(),
    val marginH: Int = 14,      // dp around the drawer; 0/0 = fullscreen
    val marginV: Int = 96,
    val cornerRadius: Int = 24,
    val showGroupTitle: Boolean = true,
    val folderStyle: FolderStyle = FolderStyle.GRID4,
    val folderShowCount: Boolean = false,
    val borderWidth: Float = 1f,
    val borderStyle: BorderStyle = BorderStyle.SUBTLE,
    val tabRows: Int = 0,                 // 0 = auto, 1 or 2
    val swipeGroups: Boolean = true,
    /** Swipe up past the end of the list to open search. */
    val pullToSearch: Boolean = true,
    /** The same, but much further, for the private space. */
    val pullToPrivate: Boolean = true,
    /** Buttons next to the title. */
    val searchButton: Boolean = true,
    val privateButton: Boolean = true,
    val storeButton: Boolean = true,
    /** Search types with the drawer's own keyboard; off = the system keyboard. */
    val inAppKeyboard: Boolean = true,
    /** Keys of apps last opened from search, newest first. */
    val recentSearches: List<String> = emptyList(),
    /** Put the scrolling app list in its own rounded card, like the widget area. */
    val appsCard: Boolean = false,
    val folderAnchored: Boolean = true,  // before [folderView]
    val customLabels: Map<String, String> = emptyMap(), // app key -> name
    val iconSize: Int = 46,       // dp
    val labelSize: Int = 11,      // sp
    val labelLines: Int = 1,
    val rowSpacing: Int = 12,     // dp between rows
    val columnsPortrait: Int = 0, // 0 = auto
    val columnsLandscape: Int = 0,
    val folderColumns: Int = 0,          // before [folderView]
    /** How an open folder looks; null = never changed. Read it through [openFolder]. */
    val folderView: FolderView? = null,
    val marginBottom: Int = -1,              // -1 = same as marginV (top)
    val marginsLandscape: Margins? = null,   // null = the same as in portrait
    val keepAlive: Boolean = true,           // foreground service keeps the drawer loaded
    // Themed icons
    val iconStyle: IconStyle = IconStyle.ORIGINAL,
    val themedGlyph: GlyphColour = GlyphColour.WHITE,
    val themedGlyphColor: Long = 0xFFFFFFFF,
    val themedPlate: Boolean = true,
    val themedPlateColor: Long = 0xFF0C0D10,
    val plateOpacity: Float = 1f,
    val themedOutline: Float = 0f,
    val themedOutlineColor: Long = 0xFF55585F,
    val themedGlyphScale: Float = 0.72f,
    // Unified icon look (v2): background layer + icon layer
    val iconModelV2: Boolean = false,
    val plateType: PlateType = PlateType.NONE,
    val iconContent: IconContent = IconContent.FULL,
    val iconColour: IconColour = IconColour.ORIGINAL,
    val iconScale: Float = 1f,
    // Folder tile background: same as app icons, or its own
    val folderSameAsIcons: Boolean = true,
    val folderPlateType: PlateType = PlateType.FILL,
    val folderShape: IconShape = IconShape.SQUIRCLE,
    val folderPlateColor: Long = 0xFF24262C,
    val folderPlateOpacity: Float = 1f,
    /** Filled in from the styles; null = as [HomeLayout.iconBlur] says. */
    val iconBlur: Int? = null,
    val folderBlur: Int? = null,
    val folderOutline: Float = 1f,
    val folderOutlineColor: Long = 0xFF55585F,
    val splitMethod: SplitMethod = SplitMethod.REOPEN_PREVIOUS,
    val splitDropZone: Boolean = true,  // drag an app to the top strip to open it in split screen
    val widgets: List<WidgetDef> = emptyList(),
    val widgetsPinned: Boolean = false, // true: stay above the apps; false: scroll with them
    val dash: List<DashItem> = emptyList(),
    val dashRows: Int = 2,
    /** Per-group widget-area height (rows), set from edit mode; groups not listed use [dashRows]. */
    val dashRowsByGroup: Map<String, Int> = emptyMap(),
    /** Per-group position of the widget area (true = below the apps); groups not listed use [dashAtBottom]. */
    val dashBottomByGroup: Map<String, Boolean> = emptyMap(),
    val dashTinted: Boolean = true,      // legacy on/off, superseded by dashStyle
    val dashStyle: DashStyle = DashStyle.CARD,
    val dashAtBottom: Boolean = false,
    /** Only filled in inside backup files; the live layout is in [HomeStore]. */
    val home: HomeLayout? = null,
    /** Likewise; the live ones are in [StyleStore]. */
    val styles: StyleBook? = null
)

@Serializable
enum class DashStyle { CARD, BAND, LINE, NONE }

/**
 * Item in a group's top area (4 columns). Either a widget (widgetId) or an app shortcut (appKey, 1×1, no label).
 * x, y, w, h are in cells.
 */
@Serializable
data class DashItem(
    val id: String,
    val groupId: String,
    val widgetId: Int = 0,
    val appKey: String = "",
    val x: Int = 0,
    val y: Int = 0,
    val w: Int = 1,
    val h: Int = 1
) {
    val isApp: Boolean get() = appKey.isNotEmpty()
}

object DashGrid {
    const val COLS = 4

    fun overlaps(a: DashItem, x: Int, y: Int, w: Int, h: Int) =
        x < a.x + a.w && a.x < x + w && y < a.y + a.h && a.y < y + h

    fun fits(items: List<DashItem>, self: String?, x: Int, y: Int, w: Int, h: Int, rows: Int) =
        x >= 0 && y >= 0 && x + w <= COLS && y + h <= rows &&
            items.none { it.id != self && overlaps(it, x, y, w, h) }

    /**
     * Puts [id] at (x, y) and pushes whatever it covers to the next free cells (reading order),
     * like a home-screen launcher. Returns the new layout, or null if the target is off-grid.
     */
    fun reflow(items: List<DashItem>, id: String, x: Int, y: Int, rows: Int): List<DashItem>? {
        val me = items.firstOrNull { it.id == id } ?: return null
        val nx = x.coerceIn(0, COLS - me.w); val ny = y.coerceAtLeast(0)
        val moved = me.copy(x = nx, y = ny)
        val placed = mutableListOf(moved)
        val pushed = mutableListOf<DashItem>()
        for (o in items.filter { it.id != id }.sortedWith(compareBy({ it.y }, { it.x }))) {
            if (placed.any { overlaps(it, o.x, o.y, o.w, o.h) }) pushed += o else placed += o
        }
        for (o in pushed) {
            val (px, py) = place(placed, o.w, o.h, maxOf(rows, ny + me.h))
            placed += o.copy(x = px, y = py)
        }
        return items.map { i -> placed.first { it.id == i.id } }
    }

    /** First free spot for a w×h item, scanning row by row; grows the area downwards if needed. */
    fun place(items: List<DashItem>, w: Int, h: Int, rows: Int): Pair<Int, Int> {
        val ww = w.coerceIn(1, COLS)
        var r = rows
        while (r < rows + 8) {
            for (y in 0..(r - h).coerceAtLeast(0)) for (x in 0..(COLS - ww)) {
                if (fits(items, null, x, y, ww, h, r)) return x to y
            }
            r++
        }
        return 0 to (items.maxOfOrNull { it.y + it.h } ?: 0)
    }
}

/** Room around the drawer in dp, on top of the system bars. */
@Serializable
data class Margins(val side: Int, val top: Int, val bottom: Int)

fun DrawerConfig.margins(landscape: Boolean): Margins =
    marginsLandscape?.takeIf { landscape } ?: Margins(marginH, marginV, if (marginBottom < 0) marginV else marginBottom)

/**
 * A widget area [rows] high as a strip at the side of a phone in landscape: 4 cells high and [rows] wide, with
 * everything where it is on the phone in portrait. [clockwise]: the top of the phone is on the right.
 */
class DashStrip(val clockwise: Boolean, val rows: Int) {
    fun shown(i: DashItem): DashItem =
        if (clockwise) i.copy(x = rows - i.y - i.h, y = i.x, w = i.h, h = i.w) else i.copy(x = i.y, y = DashGrid.COLS - i.x - i.w, w = i.h, h = i.w)

    fun stored(i: DashItem): DashItem =
        if (clockwise) i.copy(x = i.y, y = rows - i.x - i.w, w = i.h, h = i.w) else i.copy(x = DashGrid.COLS - i.y - i.h, y = i.x, w = i.h, h = i.w)
}

/** An Android widget hosted at the top of a group. span = quarters of the width (1..4), rows = icon rows. */
@Serializable
data class WidgetDef(val id: Int, val groupId: String, val span: Int = 4, val rows: Int = 2)

@Serializable
enum class SplitMethod { ADJACENT, REOPEN_PREVIOUS, ACCESSIBILITY }

@Serializable
enum class PlateType { NONE, FILL, OUTLINE, FILL_OUTLINE }

@Serializable
enum class IconContent { FULL, GLYPH }

@Serializable
enum class IconColour { ORIGINAL, MUTED, GRAYSCALE, WHITE, APP, ACCENT, CUSTOM }

@Serializable
enum class IconStyle { ORIGINAL, THEMED }

@Serializable
enum class GlyphColour { WHITE, APP, ACCENT, CUSTOM }


@Serializable
enum class BorderStyle { SUBTLE, ACCENT, LIGHT }

/** An open folder: where it opens, how big it is and how it looks. */
@Serializable
data class FolderView(
    /** Over its icon; off = in the middle of the screen. */
    val anchored: Boolean = true,
    val columns: Int = 0,            // 0 = auto (up to 4)
    /** As wide as the screen allows; off = only as wide as its apps need. */
    val wide: Boolean = true,
    val iconSize: Int = 0,           // dp, 0 = as outside
    /** App names; null = as outside. */
    val names: Boolean? = null,
    val title: Boolean = true,
    val colour: Long? = null,        // null = from the panel colour
    val opacity: Float = 1f,
    val corners: Int = 28,
    val rowSpacing: Int = 10,
    /** How dark the screen behind it gets. */
    val dim: Float = 0.45f,
    val outline: Boolean = true,
    /** Of the names; null = the drawer's. */
    val text: Long? = null,
    /** The outline is the closed folder's, not the panel's. */
    val ownOutline: Boolean = false,
    /** Of the wallpaper behind it, in dp; on the home screen only. */
    val blur: Int = 0
)

val DrawerConfig.openFolder: FolderView get() = folderView ?: FolderView(anchored = folderAnchored, columns = folderColumns)

@Serializable
enum class FolderStyle { GRID4, GRID9, STACK, FIRST }

/** A folder lives inside one group (groupId; "all" = Ungrouped) and holds app keys ("package/activity"). */
@Serializable
data class FolderDef(
    val id: String,
    val name: String,
    val groupId: String,
    val apps: List<String>
)

@Serializable
enum class SortMode { NAME, MANUAL }

/** How an app's window appears. */
@Serializable
enum class AppOpening {
    GROW, REVEAL, SLIDE, ZOOM, FADE, SYSTEM, NONE;

    /** Drawn by us, so it looks the same on every phone. */
    val drawn: Boolean get() = this != SYSTEM && this != NONE
}

/** What the home screen does behind an opening app. */
@Serializable
enum class LaunchBackdrop { ZOOM, SINK, STILL }

/** The indicator of the home screen's pages. */
@Serializable
enum class PageLook { SEGMENTS, LINE, DOTS }

/** Names of pages while swiping: passing at the top, on the page itself, above the indicator, or on all of it. */
@Serializable
enum class PageNameLook { STRIP, CORNER, PILL, INDICATOR, NONE }

/** Swiping between home screen pages. */
@Serializable
enum class PageTransition { SLIDE, SHRINK, FADE, STACK, CUBE, CAROUSEL }

@Serializable
enum class OpenAnimation { NONE, FADE, SCALE, SLIDE, POP, RISE, DROP, ZOOM, REVEAL, UNFOLD }

@Serializable
enum class IconFilter { ORIGINAL, MUTED, GRAYSCALE, TINTED }

@Serializable
enum class IconShape { ORIGINAL, CIRCLE, SQUIRCLE, SQUARE }

@Serializable
enum class TabPosition { LEFT, RIGHT, TOP, BOTTOM }

@Serializable
enum class BackgroundMode { NONE, DIM, BLUR }

object CategoryIds {
    const val ALL = "all" // shown as "Ungrouped": apps not in any group
    const val SOCIAL = "social"
    const val MEDIA = "media"
    const val GAMES = "games"
    const val TOOLS = "tools"
    const val OTHER = "other"
}

fun defaultCategories(): List<CategoryDef> = listOf(
    CategoryDef(CategoryIds.ALL, "Ungrouped", "inbox", isBuiltIn = true),
    CategoryDef(CategoryIds.SOCIAL, "Social", "forum", isBuiltIn = true),
    CategoryDef(CategoryIds.MEDIA, "Media", "play", isBuiltIn = true),
    CategoryDef(CategoryIds.GAMES, "Games", "games", isBuiltIn = true),
    CategoryDef(CategoryIds.TOOLS, "Tools", "build", isBuiltIn = true),
)

/** Widget-area height for a group. */
fun DrawerConfig.dashRowsFor(groupId: String): Int = dashRowsByGroup[groupId] ?: dashRows

/** Whether a group's widget area sits below the apps. */
fun DrawerConfig.dashAtBottomFor(groupId: String): Boolean = dashBottomByGroup[groupId] ?: dashAtBottom

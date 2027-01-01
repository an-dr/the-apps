package dev.an_dr.theapps.data

import kotlinx.serialization.Serializable

@Serializable
enum class TileShape { CIRCLE, ROUNDED, SQUARE }

/**
 * Something on the home screen: an app, a folder (two or more apps) or a widget.
 * x, y, w, h are in cells. On the dock ([HomeLayout.DOCK]) x is the slot and y is always 0.
 */
@Serializable
data class HomeItem(
    val id: String,
    val page: Int = 0,
    val x: Int = 0,
    val y: Int = 0,
    val w: Int = 1,
    val h: Int = 1,
    val appKey: String = "",
    val folderName: String = "",
    val folderApps: List<String> = emptyList(),
    /** The widget in front. */
    val widgetId: Int = 0,
    /** All widgets sharing this place, in order; empty for a single one. */
    val stack: List<Int> = emptyList(),
    /** Outline of an enlarged app or folder; null = as the icon theme has it. */
    val shape: TileShape? = null
) {
    val widgetIds: List<Int> get() = stack.ifEmpty { listOfNotNull(widgetId.takeIf { it != 0 }) }
    /** Drawn as a tile that fills its cells, not as an ordinary icon. */
    val isTile: Boolean get() = !isWidget && (w > 1 || h > 1)
    val isWidget: Boolean get() = widgetId != 0
    val isFolder: Boolean get() = folderApps.isNotEmpty()
    val isApp: Boolean get() = !isWidget && !isFolder
    val appKeys: List<String> get() = if (isFolder) folderApps else if (isApp) listOf(appKey) else emptyList()
}

/** What is blurred behind a widget of another app: the see-through background it has, or all of it. */
@Serializable
enum class BlurArea { BACKGROUND, ALL }

/**
 * What is behind the content of one widget of another app. Blur of the wallpaper: [radius] in dp, 0 = none; [corners]
 * are for [BlurArea.ALL]. [solid]: percent of the widget's own background that stays, 100 = as its app draws it.
 * [outline]: line along its background, in the same measure as in a style; 0 = none. [styled]: all of that is as in the
 * style of the home screen's widgets instead.
 */
@Serializable
data class WidgetBlur(val radius: Int = 0, val area: BlurArea = BlurArea.BACKGROUND, val corners: Int = 24, val solid: Int = 100, val outline: Float = 0f, val outlineColour: Long = 0xFF55585F, val styled: Boolean = false) {
    /** What counts, with [s] being that style. */
    fun with(s: Style) = if (!styled) this else copy(radius = if (s.opacity < 1f) s.blur else 0, area = BlurArea.BACKGROUND, solid = (s.opacity * 100).toInt(), outline = s.outline, outlineColour = s.outlineColour)
}

/** Corrections by hand to where the picture of the wallpaper is put: size, and shift as a part of the screen. */
@Serializable
data class PictureFit(val zoom: Float = 1f, val x: Float = 0f, val y: Float = 0f)

/** The whole home screen. Every change returns a new layout, or null when it can't be done. */
/** How the home screen is held: always the same way, as Android's auto-rotate says, or with the phone whatever that says. */
@Serializable
enum class HomeOrientation { PORTRAIT, LANDSCAPE, AUTO, ALWAYS }

@Serializable
data class HomeLayout(
    val cols: Int = 4,
    val rows: Int = 6,
    val dockSlots: Int = 5,
    val showLabels: Boolean = true,
    /** Nothing can be moved, resized or removed by accident. */
    val locked: Boolean = false,
    /** When it turns, everything on it keeps its place on the phone. */
    val orientation: HomeOrientation = HomeOrientation.PORTRAIT,
    /** Blur of the wallpaper behind icons and folders whose fill lets it through, in dp. */
    val iconBlur: Int = 0,
    val pictureFit: PictureFit = PictureFit(),
    /** Icon look of the home screen; null = the same as the drawer. */
    val icons: IconLook? = null,
    /** The dock has been filled with the phone's default apps once. */
    val seeded: Boolean = false,
    /** By widget, for those of other apps; the app's own have it in their style. */
    val widgetBlurs: Map<Int, WidgetBlur> = emptyMap(),
    /** By page, empty for those without one; may be shorter than there are pages. */
    val pageNames: List<String> = emptyList(),
    /** There are at least this many pages, with or without something on them. */
    val keptPages: Int = 1,
    /** The page that Home and Back go to; there can be others on both sides of it. */
    val homePage: Int = 0,
    val items: List<HomeItem> = emptyList()
) {
    val pages: Int get() = maxOf(1, keptPages, (items.maxOfOrNull { it.page } ?: 0) + 1)

    val home: Int get() = homePage.coerceIn(0, pages - 1)

    operator fun get(id: String): HomeItem? = items.firstOrNull { it.id == id }

    fun blurOf(widgetId: Int) = widgetBlurs[widgetId] ?: WidgetBlur()
    /** Forgets those of widgets that are gone. */
    fun withBlur(widgetId: Int, blur: WidgetBlur): HomeLayout {
        val here = items.flatMapTo(HashSet()) { it.widgetIds }
        return copy(widgetBlurs = (widgetBlurs + (widgetId to blur)).filterKeys { it in here })
    }

    fun itemAt(page: Int, x: Int, y: Int): HomeItem? =
        items.firstOrNull { it.page == page && x in it.x until it.x + it.w && y in it.y until it.y + it.h }

    private fun colsOf(page: Int) = if (page == DOCK) dockSlots else cols
    private fun rowsOf(page: Int) = if (page == DOCK) 1 else rows

    fun fits(page: Int, x: Int, y: Int, w: Int, h: Int, except: String? = null): Boolean =
        x >= 0 && y >= 0 && x + w <= colsOf(page) && y + h <= rowsOf(page) &&
            items.none { it.page == page && it.id != except && overlaps(it, x, y, w, h) }

    /** Free spot for w×h closest to (x, y) on [page]. */
    private fun nearestFree(page: Int, x: Int, y: Int, w: Int, h: Int): Pair<Int, Int>? =
        (0..rowsOf(page) - h).flatMap { cy -> (0..colsOf(page) - w).map { it to cy } }
            .filter { (cx, cy) -> fits(page, cx, cy, w, h) }
            .minByOrNull { (cx, cy) -> (cx - x) * (cx - x) + (cy - y) * (cy - y) }

    /** Adds [item] in the first free spot from [fromPage] on, on a new page if there is none. */
    fun add(item: HomeItem, fromPage: Int = home): HomeLayout {
        val w = item.w.coerceIn(1, cols)
        val h = item.h.coerceIn(1, rows)
        for (p in fromPage.coerceIn(0, pages) until pages) {
            nearestFree(p, 0, 0, w, h)?.let { (x, y) -> return copy(items = items + item.copy(page = p, x = x, y = y, w = w, h = h)) }
        }
        return copy(items = items + item.copy(page = if (items.any { it.page >= 0 }) pages else 0, x = 0, y = 0, w = w, h = h))
    }

    /** Moves an item to (x, y); anything in the way goes to the nearest free cells. Null if there is no room. */
    fun move(id: String, page: Int, x: Int, y: Int): HomeLayout? {
        val item = get(id)?.let { if (page == DOCK && !it.isWidget) it.copy(w = 1, h = 1) else it } ?: return null
        if (page == DOCK && item.isWidget) return null
        if (item.w > colsOf(page) || item.h > rowsOf(page)) return null
        val moved = item.copy(page = page, x = x.coerceIn(0, colsOf(page) - item.w), y = y.coerceIn(0, rowsOf(page) - item.h))
        return settle(moved)
    }

    /** Puts [item] where it says; whatever is there moves to the nearest free cells. Null if there is no room. */
    private fun settle(item: HomeItem): HomeLayout? {
        val (inTheWay, staying) = items.filter { it.id != item.id }
            .partition { it.page == item.page && overlaps(it, item.x, item.y, item.w, item.h) }
        var out = copy(items = staying + item)
        for (o in inTheWay.sortedByDescending { it.w * it.h }) {
            val (nx, ny) = out.nearestFree(item.page, o.x, o.y, o.w, o.h) ?: return null
            out = out.copy(items = out.items + o.copy(x = nx, y = ny))
        }
        return out
    }

    fun resize(id: String, w: Int, h: Int): HomeLayout? = get(id)?.let { resize(id, it.x, it.y, w, h) }

    /** Gives an item new edges; its top left corner can move too. */
    fun resize(id: String, x: Int, y: Int, w: Int, h: Int): HomeLayout? {
        val i = get(id) ?: return null
        if (x < 0 || y < 0 || w < 1 || h < 1 || x + w > colsOf(i.page) || y + h > rowsOf(i.page)) return null
        return settle(i.copy(x = x, y = y, w = w, h = h))
    }

    /** Drops an app onto another app (making a folder) or into a folder. Widgets are only stacked on request, see [stackOn]. */
    fun merge(dragged: String, onto: String): HomeLayout? {
        val a = get(dragged) ?: return null
        val b = get(onto) ?: return null
        if (a.id == b.id) return null
        if (!a.isApp || b.isWidget) return null
        return remove(dragged).replace(b.copy(appKey = "", folderApps = (b.appKeys + a.appKey).distinct())).unfoldSingles()
    }

    /** Adds a widget to the ones at [id] and brings it to the front. */
    fun stackOn(id: String, widgetId: Int): HomeLayout = get(id)?.let { replace(it.copy(stack = it.widgetIds + widgetId, widgetId = widgetId)) } ?: this

    /** Brings the next (1) or previous (-1) widget of a stack to the front. */
    fun turnStack(id: String, step: Int): HomeLayout {
        val i = get(id)?.takeIf { it.stack.size > 1 } ?: return this
        return replace(i.copy(widgetId = i.stack[(i.stack.indexOf(i.widgetId) + step + i.stack.size) % i.stack.size]))
    }

    /** Takes the front widget off a stack; with one left it is an ordinary widget again. */
    fun dropFront(id: String): HomeLayout {
        val i = get(id) ?: return this
        val rest = i.widgetIds - i.widgetId
        if (rest.isEmpty()) return remove(id)
        val next = rest[i.widgetIds.indexOf(i.widgetId).coerceAtMost(rest.size - 1)]
        return replace(i.copy(widgetId = next, stack = if (rest.size > 1) rest else emptyList()))
    }

    /** Gives the front widget of a stack a place of its own. */
    fun unstack(id: String, newId: String): HomeLayout {
        val i = get(id)?.takeIf { it.stack.size > 1 } ?: return this
        return dropFront(id).add(HomeItem(newId, w = i.w, h = i.h, widgetId = i.widgetId), fromPage = maxOf(0, i.page))
    }

    /** Takes an app out of a folder and puts it on the home screen next to it. */
    /** The layout without an app of a folder; a folder with one app left becomes that app. */
    fun without(folderId: String, appKey: String): HomeLayout =
        get(folderId)?.let { f -> replace(f.copy(folderApps = f.folderApps - appKey)).unfoldSingles() } ?: this

    fun takeOut(folderId: String, appKey: String, newId: String): HomeLayout {
        val f = get(folderId) ?: return this
        if (appKey !in f.folderApps) return this
        return without(folderId, appKey)
            .add(HomeItem(newId, appKey = appKey), fromPage = maxOf(0, f.page))
    }

    fun replace(item: HomeItem) = copy(items = items.map { if (it.id == item.id) item else it })
    fun remove(id: String) = copy(items = items.filterNot { it.id == id })

    /** Forgets an uninstalled app everywhere, including inside folders. */
    fun withoutApp(owner: String): HomeLayout = without { ownerOf(it) == owner }

    /** The work profile was removed from the phone. */
    fun withoutWork(): HomeLayout = without { it.endsWith(WORK_SUFFIX) }

    private fun without(gone: (String) -> Boolean): HomeLayout {
        return copy(items = items.mapNotNull { i ->
            when {
                i.isApp -> i.takeUnless { gone(it.appKey) }
                i.isFolder -> i.copy(folderApps = i.folderApps.filterNot(gone)).takeIf { it.folderApps.isNotEmpty() }
                else -> i
            }
        }).unfoldSingles()
    }

    /** A folder with one app left becomes that app. */
    private fun unfoldSingles() = copy(items = items.map {
        if (it.folderApps.size == 1) it.copy(appKey = it.folderApps.single(), folderApps = emptyList(), folderName = "") else it
    })

    /** Its pages stay from now on, also when they become empty. */
    fun kept(): HomeLayout = if (keptPages == pages) this else copy(keptPages = pages)

    fun isEmpty(page: Int) = items.none { it.page == page }

    /** Takes a page away with all that is on it; those after it move up. The last one stays. */
    fun withoutPage(page: Int): HomeLayout = if (pages < 2 || page !in 0 until pages) this else copy(
        items = items.filter { it.page != page }.map { if (it.page > page) it.copy(page = it.page - 1) else it }, keptPages = pages - 1,
        pageNames = trimmed(pageNames.filterIndexed { i, _ -> i != page }), homePage = (if (home > page) home - 1 else home).coerceAtMost(pages - 2)
    )

    /** A new empty page that is number [at]; the one that was there and those after it move on. */
    fun withPage(at: Int): HomeLayout = copy(
        items = items.map { if (it.page >= at) it.copy(page = it.page + 1) else it }, keptPages = pages + 1,
        pageNames = trimmed(List(pages + 1) { if (it == at) "" else nameOf(if (it > at) it - 1 else it) }), homePage = if (home >= at) home + 1 else home
    )

    fun nameOf(page: Int): String = pageNames.getOrElse(page) { "" }
    fun named(page: Int, name: String) = copy(pageNames = trimmed(List(maxOf(page + 1, pageNames.size)) { if (it == page) name else nameOf(it) }))
    private fun trimmed(names: List<String>) = names.dropLastWhile { it.isEmpty() }

    /** Changes the grid; whatever no longer fits is shrunk and moved to free cells. */
    fun regrid(cols: Int = this.cols, rows: Int = this.rows, dockSlots: Int = this.dockSlots): HomeLayout {
        val base = copy(cols = cols, rows = rows, dockSlots = dockSlots, items = emptyList())
        val (ok, over) = items.partition {
            if (it.page == DOCK) it.x < dockSlots else it.x + it.w <= cols && it.y + it.h <= rows
        }
        return over.fold(base.copy(items = ok)) { l, i -> l.add(i, fromPage = maxOf(0, i.page)) }
    }

    companion object {
        const val DOCK = -1

        private fun overlaps(a: HomeItem, x: Int, y: Int, w: Int, h: Int) =
            x < a.x + a.w && a.x < x + w && y < a.y + a.h && a.y < y + h
    }
}

package com.quickdrawer.app.data

import kotlinx.serialization.Serializable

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
    val widgetId: Int = 0
) {
    val isWidget: Boolean get() = widgetId != 0
    val isFolder: Boolean get() = folderApps.isNotEmpty()
    val isApp: Boolean get() = !isWidget && !isFolder
    val appKeys: List<String> get() = if (isFolder) folderApps else if (isApp) listOf(appKey) else emptyList()
}

/** The whole home screen. Every change returns a new layout, or null when it can't be done. */
@Serializable
data class HomeLayout(
    val cols: Int = 4,
    val rows: Int = 6,
    val dockSlots: Int = 5,
    val showLabels: Boolean = true,
    /** Nothing can be moved, resized or removed by accident. */
    val locked: Boolean = false,
    /** Icon look of the home screen; null = the same as the drawer. */
    val icons: IconLook? = null,
    /** The dock has been filled with the phone's default apps once. */
    val seeded: Boolean = false,
    val items: List<HomeItem> = emptyList()
) {
    val pages: Int get() = maxOf(1, (items.maxOfOrNull { it.page } ?: 0) + 1)

    operator fun get(id: String): HomeItem? = items.firstOrNull { it.id == id }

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
    fun add(item: HomeItem, fromPage: Int = 0): HomeLayout {
        val w = item.w.coerceIn(1, cols)
        val h = item.h.coerceIn(1, rows)
        for (p in fromPage.coerceIn(0, pages) until pages) {
            nearestFree(p, 0, 0, w, h)?.let { (x, y) -> return copy(items = items + item.copy(page = p, x = x, y = y, w = w, h = h)) }
        }
        return copy(items = items + item.copy(page = if (items.any { it.page >= 0 }) pages else 0, x = 0, y = 0, w = w, h = h))
    }

    /** Moves an item to (x, y); anything in the way goes to the nearest free cells. Null if there is no room. */
    fun move(id: String, page: Int, x: Int, y: Int): HomeLayout? {
        val item = get(id) ?: return null
        if (page == DOCK && (item.isWidget || item.w > 1 || item.h > 1)) return null
        if (item.w > colsOf(page) || item.h > rowsOf(page)) return null
        val moved = item.copy(page = page, x = x.coerceIn(0, colsOf(page) - item.w), y = y.coerceIn(0, rowsOf(page) - item.h))
        val (inTheWay, staying) = items.filter { it.id != id }
            .partition { it.page == page && overlaps(it, moved.x, moved.y, moved.w, moved.h) }
        var out = copy(items = staying + moved)
        for (o in inTheWay.sortedByDescending { it.w * it.h }) {
            val (nx, ny) = out.nearestFree(page, o.x, o.y, o.w, o.h) ?: return null
            out = out.copy(items = out.items + o.copy(x = nx, y = ny))
        }
        return out
    }

    fun resize(id: String, w: Int, h: Int): HomeLayout? {
        val i = get(id) ?: return null
        if (w < 1 || h < 1 || !fits(i.page, i.x, i.y, w, h, except = id)) return null
        return replace(i.copy(w = w, h = h))
    }

    /** Drops an app onto another app (making a folder) or into a folder. */
    fun merge(dragged: String, onto: String): HomeLayout? {
        val a = get(dragged) ?: return null
        val b = get(onto) ?: return null
        if (!a.isApp || b.isWidget || a.id == b.id) return null
        return remove(dragged).replace(b.copy(appKey = "", folderApps = (b.appKeys + a.appKey).distinct())).unfoldSingles()
    }

    /** Takes an app out of a folder and puts it on the home screen next to it. */
    fun takeOut(folderId: String, appKey: String, newId: String): HomeLayout {
        val f = get(folderId) ?: return this
        if (appKey !in f.folderApps) return this
        return replace(f.copy(folderApps = f.folderApps - appKey)).unfoldSingles()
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

    /** Removes empty pages. */
    fun compact(): HomeLayout {
        val used = items.map { it.page }.filter { it >= 0 }.distinct().sorted()
        return copy(items = items.map { if (it.page < 0) it else it.copy(page = used.indexOf(it.page)) })
    }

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

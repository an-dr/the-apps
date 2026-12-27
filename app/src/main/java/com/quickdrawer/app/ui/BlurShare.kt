package com.quickdrawer.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.quickdrawer.app.data.HomeItem
import com.quickdrawer.app.data.HomeLayout.Companion.DOCK

/**
 * What on the home screen gets blur behind it. Android counts the blurred things of all windows on the screen (since 15,
 * as a protection against spying on what is behind), and beyond [ANDROID] of them a window loses all of its blur at once.
 */
internal class BlurShare(val ids: Set<String>, /** Two pages may have theirs at the same time, while one makes way for the other. */ val twoPages: Boolean, /** What had to go without, in words. */ val without: String?) {
    companion object {
        const val ANDROID = 10
        /** One is for the drawer coming up, two for whatever else is on the screen: panels, the pill around the camera. */
        const val HOME = ANDROID - 3

        /** For settings: what goes without at the moment. */
        var lacking by mutableStateOf<String?>(null)

        /** Widgets first, then the icons of a page, then the dock. Icons get it all together or not at all: some with and some without looks broken. */
        fun of(items: List<HomeItem>, wants: (HomeItem) -> Boolean, most: Int = HOME): BlurShare {
            val all = items.filter(wants); val dock = all.filter { it.page == DOCK }; val without = mutableListOf<String>()
            val pages = all.filter { it.page >= 0 }.groupBy { it.page }.toSortedMap().mapValues { (page, those) ->
                val (widgets, icons) = those.sortedWith(compareBy({ it.y }, { it.x })).partition { it.isWidget }
                val first = widgets.take(most)
                if (first.size < widgets.size) without += "${widgets.size - first.size} of the widgets on page ${page + 1}"
                if (first.size + icons.size <= most) first + icons else first.also { without += "the icons on page ${page + 1}" }
            }
            val dockToo = dock.size + (pages.values.maxOfOrNull { it.size } ?: 0) <= most
            if (!dockToo) without += "the dock"
            val base = if (dockToo) dock.size else 0
            return BlurShare(
                (pages.values.flatten() + if (dockToo) dock else emptyList()).mapTo(HashSet()) { it.id },
                pages.all { (page, those) -> base + those.size + (pages[page + 1]?.size ?: 0) <= most },
                without.takeIf { it.isNotEmpty() }?.let { if (it.size == 1) it[0] else it.dropLast(1).joinToString() + " and " + it.last() }
            )
        }
    }
}

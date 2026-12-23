package com.quickdrawer.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {
    private fun app(id: String, x: Int = 0, y: Int = 0, page: Int = 0) = HomeItem(id, page, x, y, appKey = "pkg.$id/Main")
    private val empty = HomeLayout(cols = 4, rows = 6, dockSlots = 5)

    private fun assertValid(l: HomeLayout) = l.items.forEach {
        assertTrue("${it.id} overlaps or is off-grid", l.fits(it.page, it.x, it.y, it.w, it.h, except = it.id))
    }

    @Test fun addFillsPageThenOpensNewOne() {
        val l = (1..25).fold(empty) { l, i -> l.add(app("a$i")) }
        assertValid(l)
        assertEquals(2, l.pages)
        assertEquals(1, l["a25"]!!.page)
    }

    @Test fun addToFullDockOnlyHomeUsesFirstPage() {
        val l = empty.copy(items = listOf(app("d", page = HomeLayout.DOCK))).add(app("a"))
        assertEquals(0, l["a"]!!.page)
    }

    @Test fun movePushesOthersToNearestCell() {
        val l = empty.copy(items = listOf(app("a"), app("b", x = 1))).move("a", 0, 1, 0)!!
        assertValid(l)
        assertEquals(1 to 0, l["a"]!!.x to l["a"]!!.y)
        assertEquals(0 to 0, l["b"]!!.x to l["b"]!!.y)
    }

    @Test fun widgetPushesManyAndStaysOnGrid() {
        val w = HomeItem("w", y = 3, w = 4, h = 2, widgetId = 7)
        val l = empty.copy(items = listOf(w, app("a"), app("b", 1), app("c", 2, 1))).move("w", 0, 2, 0)!!
        assertValid(l)
        assertEquals(0 to 0, l["w"]!!.x to l["w"]!!.y)
    }

    @Test fun moveFailsWhenPageIsFull() {
        val full = (0 until 24).map { app("a$it", it % 4, it / 4) }
        assertNull(empty.copy(items = full + app("x", page = 1)).move("x", 0, 0, 0))
    }

    @Test fun dockTakesAppsButNotWidgets() {
        val l = empty.copy(items = listOf(app("a"), HomeItem("w", y = 1, w = 2, h = 2, widgetId = 1)))
        assertNotNull(l.move("a", HomeLayout.DOCK, 4, 0))
        assertNull(l.move("w", HomeLayout.DOCK, 0, 0))
    }

    @Test fun mergeMakesFolderAndTakingOutUndoesIt() {
        val merged = empty.copy(items = listOf(app("a"), app("b", 1))).merge("a", "b")!!
        assertEquals(listOf("pkg.b/Main", "pkg.a/Main"), merged["b"]!!.folderApps)
        val out = merged.takeOut("b", "pkg.a/Main", "n")
        assertValid(out)
        assertTrue(out["b"]!!.isApp && out["n"]!!.isApp)
    }

    @Test fun uninstallCleansFoldersAndApps() {
        val f = HomeItem("f", folderApps = listOf("pkg.a/Main", "pkg.b/Main"), folderName = "F")
        val l = empty.copy(items = listOf(f, app("a", 2))).withoutApp("pkg.a")
        assertEquals(1, l.items.size)
        assertEquals("pkg.b/Main", l["f"]!!.appKey)
    }

    @Test fun workAndPersonalCopiesAreSeparate() {
        val personal = HomeItem("p", appKey = "mail/Main")
        val work = HomeItem("w", x = 1, appKey = "mail/Main@work")
        val l = empty.copy(items = listOf(personal, work))
        assertEquals(listOf("w"), l.withoutApp("mail").items.map { it.id })
        assertEquals(listOf("p"), l.withoutApp("mail@work").items.map { it.id })
        assertEquals(listOf("p"), l.withoutWork().items.map { it.id })
    }

    @Test fun compactDropsEmptyPagesAndKeepsDock() {
        val l = empty.copy(items = listOf(app("a", page = 1), app("b", page = 3), app("d", page = HomeLayout.DOCK))).compact()
        assertEquals(listOf(0, 1, -1), l.items.map { it.page })
    }

    @Test fun regridKeepsEverythingValid() {
        val items = listOf(HomeItem("w", y = 4, w = 4, h = 2, widgetId = 1), app("a", 3, 3), app("d", 4, page = HomeLayout.DOCK))
        val l = empty.copy(items = items).regrid(cols = 3, rows = 5, dockSlots = 4)
        assertEquals(3, l.items.size)
        assertValid(l)
    }
}

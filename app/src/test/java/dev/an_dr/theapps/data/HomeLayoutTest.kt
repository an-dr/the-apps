package dev.an_dr.theapps.data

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

    @Test fun enlargingPushesNeighboursAsideAndStaysOnTheGrid() {
        val l = empty.copy(items = listOf(app("a"), app("b", 1), app("c", 0, 1)))
        val big = l.resize("a", 2, 2)!!
        assertValid(big); assertEquals(3, big.items.size); assertTrue(big["a"]!!.isTile)
        assertNull(l.resize("b", 4, 1)); assertNull(l.resize("a", 0, 1)); assertNull(l.resize("x", 1, 1))
        val docked = big.move("a", HomeLayout.DOCK, 1, 0)!!
        assertEquals(1 to 1, docked["a"]!!.let { it.w to it.h })
        val full = empty.copy(items = (0 until 24).map { app("a$it", it % 4, it / 4) }); assertNull(full.resize("a0", 2, 2))
    }

    @Test fun everyEdgeCanMove() {
        val l = empty.copy(items = listOf(HomeItem("w", x = 1, y = 1, w = 2, h = 2, widgetId = 1), app("a")))
        val up = l.resize("w", 0, 0, 3, 3)!!; assertValid(up); assertEquals(listOf(0, 0, 3, 3), up["w"]!!.let { listOf(it.x, it.y, it.w, it.h) })
        assertNull(l.resize("w", -1, 0, 3, 3)); assertNull(l.resize("w", 0, 5, 1, 2)); assertNull(l.resize("x", 0, 0, 1, 1))
    }

    @Test fun oldSettingsForOpenFoldersStillCount() {
        val c = DrawerConfig(folderColumns = 3, folderAnchored = false)
        assertEquals(FolderView(anchored = false, columns = 3), c.openFolder)
        assertEquals(c.openFolder, empty.copy(icons = IconLook.of(DrawerConfig()).copy(folderView = null)).styled(c).openFolder)
    }

    @Test fun widgetsStackTurnAndComeApart() {
        val l = empty.copy(items = listOf(HomeItem("w", w = 2, h = 2, widgetId = 5), HomeItem("v", x = 2, w = 2, widgetId = 6), app("a", 0, 4)))
        assertNull(l.merge("v", "w")) // only on request
        val s = l.remove("v").replace(l["w"]!!.copy(stack = l["w"]!!.widgetIds + l["v"]!!.widgetIds))
        assertEquals(listOf(5, 6), s["w"]!!.widgetIds); assertEquals(5, s["w"]!!.widgetId); assertNull(s["v"])
        assertNull(l.merge("a", "w")); assertNull(l.merge("w", "a")); assertNull(l.merge("w", "w"))
        val three = s.stackOn("w", 7); assertEquals(7, three["w"]!!.widgetId)
        assertEquals(listOf(5, 6, 7, 5), (1..4).runningFold(three) { x, _ -> x.turnStack("w", 1) }.drop(1).map { it["w"]!!.widgetId })
        assertEquals(6, three.turnStack("w", -1)["w"]!!.widgetId); assertEquals(l, l.turnStack("w", 1))
        val apart = s.unstack("w", "n"); assertValid(apart)
        assertEquals(6 to 5, apart["w"]!!.widgetId to apart["n"]!!.widgetId); assertTrue(apart["w"]!!.stack.isEmpty())
        assertNull(apart.dropFront("w")["w"]); assertEquals(l, l.unstack("a", "n"))
    }

    @Test fun pagesStayUntilTheyAreRemoved() {
        val l = empty.copy(items = listOf(app("a", page = 1), app("b", page = 3), app("d", page = HomeLayout.DOCK))).kept()
        val less = l.copy(items = l.items.filter { it.id != "b" }); assertEquals(4, less.pages); assertEquals(3, less.withoutPage(3).pages)
        assertEquals(listOf(0, 2, -1), l.withoutPage(0).items.map { it.page }); assertEquals(3, l.withoutPage(0).pages)
        assertEquals(listOf("b", "d"), l.withoutPage(1).items.map { it.id }); assertEquals(l, l.withoutPage(9)); assertEquals(1, empty.withoutPage(0).pages)
    }

    @Test fun regridKeepsEverythingValid() {
        val items = listOf(HomeItem("w", y = 4, w = 4, h = 2, widgetId = 1), app("a", 3, 3), app("d", 4, page = HomeLayout.DOCK))
        val l = empty.copy(items = items).regrid(cols = 3, rows = 5, dockSlots = 4)
        assertEquals(3, l.items.size)
        assertValid(l)
    }

    @Test fun theHomePageStaysTheSamePage() {
        val l = HomeLayout(items = listOf(HomeItem("a", page = 0), HomeItem("b", page = 1), HomeItem("c", page = HomeLayout.DOCK))).named(1, "Work").copy(homePage = 1)
        val more = l.withPage(0); assertEquals(3, more.pages); assertEquals(2, more.home); assertEquals(listOf("", "", "Work"), more.pageNames); assertEquals(listOf(1, 2, -1), more.items.map { it.page })
        assertEquals(1, l.withPage(2).home); assertEquals(3, l.withPage(2).pages); assertEquals(l.kept(), more.withoutPage(0))
        assertEquals(0, l.withoutPage(1).home); assertEquals(0, l.withoutPage(0).home); assertEquals(0, HomeLayout(homePage = 5).home)
        // something new goes to the home page
        assertEquals(1, l.add(HomeItem("n"))["n"]!!.page)
    }

    @Test fun pageNamesStayWithTheirPages() {
        val l = HomeLayout(items = listOf(HomeItem("a", page = 0), HomeItem("b", page = 1), HomeItem("c", page = 2))).named(2, "Work").named(0, "Home")
        assertEquals(listOf("Home", "", "Work"), l.pageNames); assertEquals("", l.nameOf(7))
        assertEquals(listOf("Home", "Work"), l.copy(items = l.items.filter { it.id != "b" }).withoutPage(1).pageNames)
        assertEquals(listOf("Home"), l.named(2, "").pageNames)
    }
}

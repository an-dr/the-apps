package me.agramakov.theapps.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import me.agramakov.theapps.Phone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class GridAndSearchTest {
    private fun item(id: String, x: Int, y: Int, w: Int = 1, h: Int = 1) = DashItem(id, "g", appKey = "k$id", x = x, y = y, w = w, h = h)

    @Test fun movingPushesOthersAside() {
        val l = DashGrid.reflow(listOf(item("a", 0, 0), item("b", 1, 0)), "a", 1, 0, 2)!!
        assertEquals(1 to 0, l[0].x to l[0].y)
        assertTrue(DashGrid.fits(l, "b", l[1].x, l[1].y, 1, 1, 2))
        assertNull(DashGrid.reflow(l, "missing", 0, 0, 2))
    }

    @Test fun placeFindsTheFirstGapAndGrows() {
        assertEquals(2 to 0, DashGrid.place(listOf(item("a", 0, 0, 2)), 2, 1, 1))
        assertEquals(0 to 1, DashGrid.place(listOf(item("a", 0, 0, 4)), 4, 1, 1))
        // taller than the area can ever get: goes below everything
        assertEquals(0 to 20, DashGrid.place(listOf(item("a", 0, 0, 4, 20)), 4, 1, 1))
    }

    @Test fun stripsKeepPlacesOnThePhone() {
        val wide = item("a", 0, 0, 3, 1)
        // the top of the phone on the left: its left edge is at the bottom
        assertEquals(item("a", 0, 1, 1, 3), DashStrip(false, 2).shown(wide)); assertEquals(item("a", 1, 0, 1, 3), DashStrip(true, 2).shown(wide))
        for (c in listOf(false, true)) assertEquals(wide, DashStrip(c, 2).let { it.stored(it.shown(wide)) })
    }

    @Test fun offGridNeverFits() = assertFalse(DashGrid.fits(emptyList(), null, 3, 0, 2, 1, 2))

    @Test fun groupsCanOverrideTheArea() {
        val c = DrawerConfig(dashRows = 2, dashRowsByGroup = mapOf("a" to 4), dashBottomByGroup = mapOf("a" to true))
        assertEquals(4 to 2, c.dashRowsFor("a") to c.dashRowsFor("b"))
        assertTrue(c.dashAtBottomFor("a") && !c.dashAtBottomFor("b"))
    }

    private val apps = listOf("Google Play", "Play Games", "Košík", "Яндекс Карты", "Maps", "Mail").map { Phone.entry(it, pkg = "p$it") }
    private fun find(q: String, recent: List<String> = emptyList()) = AppSearch(apps).find(q, recent) { it.packageName }.map { it.label }

    @Test fun searchRanksNameStartsFirst() {
        assertEquals(listOf("Play Games", "Google Play"), find("play"))
        assertEquals(listOf("Google Play"), find("gp"))
        assertEquals(listOf("Google Play"), find("goo pl"))
        assertEquals(listOf("Google Play"), find("oogl"))
        assertEquals(emptyList<String>(), find("zzz"))
        assertEquals(emptyList<String>(), find("  "))
    }

    @Test fun searchIgnoresAccentsAndAlphabet() {
        assertEquals(listOf("Košík"), find("kosik"))
        assertEquals(listOf("Яндекс Карты"), find("kart"))
    }

    @Test fun recentAppsWinTies() = assertEquals(listOf("Maps", "Mail"), find("ma", listOf("pMaps")))

    @Test @Config(sdk = [28]) fun searchWorksWithoutTransliteration() = assertEquals(listOf("Košík"), find("kosik"))
}

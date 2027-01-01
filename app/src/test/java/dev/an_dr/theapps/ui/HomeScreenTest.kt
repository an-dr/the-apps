package dev.an_dr.theapps.ui

import dev.an_dr.theapps.LAND
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import dev.an_dr.theapps.DrawerSlide
import dev.an_dr.theapps.HomeDrag
import dev.an_dr.theapps.Phone
import dev.an_dr.theapps.ScreenTest
import dev.an_dr.theapps.data.DrawerConfig
import dev.an_dr.theapps.data.HomeItem
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import dev.an_dr.theapps.data.HomeLayout
import dev.an_dr.theapps.data.TileShape
import kotlin.math.abs
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeScreenTest : ScreenTest() {
    private val names = listOf("Maps", "Notes", "Clock", "Radio", "Bank")
    private var apps by mutableStateOf(names.map { Phone.entry(it) })
    private fun item(n: String, x: Int, y: Int = 0, page: Int = 0) = HomeItem(n, page, x, y, appKey = "com.${n.lowercase()}/com.${n.lowercase()}.Main")
    private var layout by mutableStateOf(HomeLayout(items = listOf(item("Maps", 0), item("Notes", 1), item("Clock", 0, page = HomeLayout.DOCK))))
    private var config by mutableStateOf(DrawerConfig(iconModelV2 = true))
    private var homePresses by mutableIntStateOf(0)
    private var returns by mutableIntStateOf(1)
    private val slide = DrawerSlide()
    private val icons = HomeIcons()
    private val launched = mutableListOf<String>()
    private var notifications = 0
    private var settingsOpened = 0
    private var stackedOn: String? = null
    private var widget: Pair<AppWidgetProviderInfo, Int>? = null

    private fun open() {
        ui.setContent {
            val scope = rememberCoroutineScope()
            SideEffect { slide.scope = scope }
            HomeScreen(
                apps, config, layout, { layout = it.kept() }, homePresses, returns, slide,
                { a, _ -> launched += a.label }, { notifications++ }, { settingsOpened++ }, { i, p, s -> widget = i to p; stackedOn = s }, icons
            )
        }
        settle(800)
        byHand()
    }

    /** Changes something from outside, as the activity would. */
    private fun change(f: () -> Unit) { ui.runOnUiThread { f(); androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }; go() }
    private fun screen() = ui.onAllNodes(isRoot())[0]
    private val size get() = screen().fetchSemanticsNode().boundsInRoot
    private fun go(ms: Long = 700) = settle(ms)
    private fun touch(f: TouchInjectionScope.() -> Unit) { screen().performTouchInput(f); go() }
    private fun cellW(columns: Int) = (size.width - 2 * marginLikeDock(size.width, layout.cols, 24f, layout.dockSlots, 0f)) / layout.cols * columns
    private fun cellW() = cellW(1)
    private fun carry(from: Offset, to: Offset, rest: Long = 500) {
        screen().performTouchInput { down(from); advanceEventTime(700); move() }
        go(50)
        screen().performTouchInput { glide(from, to) }
        go(rest)
        screen().performTouchInput { moveTo(to + Offset(1f, 0f), 16); up() }
        go()
    }
    private fun hold(at: Offset) { screen().performTouchInput { down(at); advanceEventTime(700); move() }; go(50); screen().performTouchInput { up() }; go() }
    private fun drag(from: Offset, by: Offset, ms: Long = 16) { screen().performTouchInput { down(from); for (i in 1..12) moveTo(from + by * (i / 12f), ms); up() }; go(900) }

    @Test fun tapLaunches() { open(); touch { click(centre(icon("Maps"))) }; assertEquals(listOf("Maps"), launched); change { returns++ }; go(1200) }

    @Test fun swipeUpOpensTheDrawerAndCanBeTakenBack() {
        open(); val low = Offset(size.width / 2, size.height * 0.7f)
        drag(low, Offset(0f, -900f)); assertTrue(slide.open); assertEquals(1f, slide.shown)
        ui.runOnUiThread { slide.settle(false) }; go(900); assertFalse(slide.open)
        screen().performTouchInput { down(low); glide(low, low + Offset(0f, -500f)); glide(low + Offset(0f, -500f), low + Offset(0f, -20f)); up() }; go(900)
        assertFalse(slide.open); assertEquals(0f, slide.shown)
    }

    @Test fun swipeDownOpensNotifications() { open(); drag(Offset(size.width / 2, size.height * 0.4f), Offset(0f, 400f)); assertEquals(1, notifications) }

    @Test fun swipeSidewaysTurnsThePage() {
        layout = layout.copy(items = layout.items + item("Bank", 0, page = 1)); open()
        val mid = Offset(size.width / 2, size.height / 2)
        drag(mid, Offset(-500f, 0f)); assertTrue(centre(icon("Bank")).x > 0 && centre(icon("Bank")).x < size.width)
        drag(mid, Offset(500f, 0f)); assertTrue(centre(icon("Maps")).x > 0)
        drag(mid, Offset(-60f, 0f), 60); assertTrue(centre(icon("Maps")).x > 0)
        drag(mid, Offset(-500f, 0f)); change { homePresses++ }; assertTrue(centre(icon("Maps")).x > 0)
        drag(mid, Offset(-500f, 0f)); ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; go(900); assertTrue(centre(icon("Maps")).x > 0)
    }

    private fun three() { layout = layout.copy(items = layout.items + item("Radio", 0, page = 1) + item("Bank", 0, page = 2)) }
    private fun here(n: String) = centre(icon(n)).x in 0f..size.width
    /** In the middle of a page's part of the indicator. */
    private fun onBar(page: Int, of: Int = 3): Offset = icon("Pages").fetchSemanticsNode().boundsInRoot.let { b -> if (b.width > b.height) Offset(b.left + b.width * (page + 0.5f) / of, b.center.y) else Offset(b.center.x, b.bottom - b.height * (page + 0.5f) / of) }

    @Test fun thePageIndicatorTravels() {
        three(); open(); for (l in dev.an_dr.theapps.data.PageLook.entries) { change { config = config.copy(pageLook = l) }
            touch { click(onBar(2)) }; assertTrue(here("Bank")); touch { click(onBar(0)) }; assertTrue(here("Maps")) }
        // page by page, as far as the finger goes
        screen().performTouchInput { down(onBar(0)); glide(onBar(0), onBar(1)) }; go(); assertTrue(here("Radio")); assertGone("Page 2")
        screen().performTouchInput { glide(onBar(1), onBar(2)) }; go(); assertTrue(here("Bank")); screen().performTouchInput { up() }; go(2500); assertTrue(here("Bank")); assertGone("Page 3")
        // held on another page: goes there, and on with the finger, without asking for a name
        screen().performTouchInput { down(onBar(0)); advanceEventTime(700); move() }; go(); assertTrue(here("Maps"))
        screen().performTouchInput { glide(onBar(0), onBar(1)); up() }; go(1500); assertTrue(here("Radio")); assertGone("Name of page 2")
        // up from it still opens the drawer
        drag(onBar(1), Offset(0f, -900f)); assertTrue(slide.open); assertTrue(launched.isEmpty())
    }

    @Test fun thePageIndicatorHidesByItself() {
        three(); config = config.copy(pageBarHides = true); open()
        /** How many bright points there are where the indicator is. */
        fun seen(): Int {
            val b = icon("Pages").fetchSemanticsNode().boundsInRoot; var n = 0
            ui.runOnUiThread { val v = ui.activity.window.decorView; val p = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(p)); for (x in b.left.toInt() until b.right.toInt()) if (android.graphics.Color.alpha(p.getPixel(x, b.center.y.toInt())) > 60 && android.graphics.Color.red(p.getPixel(x, b.center.y.toInt())) > 60) n++ }
            return n
        }
        go(2500); assertEquals(0, seen())
        // it comes with a swipe, stays as long as the finger does something, and goes a moment later
        val mid = Offset(size.width / 2, size.height / 2); drag(mid, Offset(-500f, 0f)); assertTrue(here("Radio")); assertTrue(seen() > 100); go(2500); assertEquals(0, seen())
        screen().performTouchInput { down(onBar(1)) }; go(3000); assertTrue(seen() > 100); screen().performTouchInput { up() }; go(3000); assertEquals(0, seen()); assertGone("Name of page 3")
        if (shows("Name of page 2")) { pressInDialog("Cancel"); go(2500) }
        screen().performTouchInput { down(onBar(0)); glide(onBar(0), onBar(2)) }; go(); assertTrue(here("Bank")); assertTrue(seen() > 100)
        screen().performTouchInput { up() }; go(2500); assertEquals(0, seen()); touch { click(onBar(1)) }; assertTrue(here("Radio"))
        go(2000); hold(onBar(1)); assertShows("Name of page 2"); pressInDialog("Cancel"); change { config = config.copy(pageBarHides = false) }; go(); assertTrue(seen() > 100)
    }

    /** Swipes half a page and holds on. */
    private fun half(back: Boolean = false) { val c = Offset(size.width * (if (back) 0.2f else 0.8f), size.height / 2); screen().performTouchInput { down(c); glide(c, c + Offset(size.width * (if (back) 0.5f else -0.5f), 0f)) }; go() }
    private fun box(t: String) = text(t).fetchSemanticsNode().boundsInRoot

    @Test fun namesShowWhileSwiping() {
        three(); layout = layout.named(0, "Main").named(1, "Music"); open(); assertGone("Main"); go(3000)
        half(); assertTrue(box("Main").center.x < box("Music").center.x); assertTrue(box("Main").bottom < size.height * 0.2f); assertGone("Page 3"); go(4000); assertShows("Music") // as long as it is held
        screen().performTouchInput { up() }; go(600); assertTrue(here("Radio")); assertShows("Music"); go(2500); assertGone("Music")
        change { config = config.copy(pageNameLook = dev.an_dr.theapps.data.PageNameLook.CORNER); layout = layout.named(2, "Work") }; half(); assertTrue(box("Work").left > box("Music").right); screen().performTouchInput { up() }; go(3500)
        change { config = config.copy(pageNameLook = dev.an_dr.theapps.data.PageNameLook.INDICATOR) }; half(true)
        for ((i, n) in listOf("Main", "Music", "Work").withIndex()) { assertEquals(onBar(i).x, box(n).center.x, 3f); assertTrue(box(n).bottom < onBar(i).y) }; screen().performTouchInput { up() }; go(3500)
        // none: only for a finger on the indicator
        change { config = config.copy(pageNameLook = dev.an_dr.theapps.data.PageNameLook.NONE) }; half(); assertGone("Music"); screen().performTouchInput { up() }; go(3500)
        screen().performTouchInput { down(onBar(0)); glide(onBar(0), onBar(1)) }; go(); assertShows("Music"); screen().performTouchInput { up() }; go(3500); assertGone("Music")
    }

    private fun pinch(from: Float, to: Float) {
        val c = Offset(size.width / 2, size.height / 2)
        screen().performTouchInput { down(0, c - Offset(from, 0f)); down(1, c + Offset(from, 0f)); for (i in 1..12) { val d = from + (to - from) * i / 12; updatePointerTo(0, c - Offset(d, 0f)); updatePointerTo(1, c + Offset(d, 0f)); move() }; up(0); up(1) }; go(1500)
    }
    private val overviewOpen get() = showsIcon("Add a page after") || showsIcon("Open Page 1")

    @Test fun pinchingShowsAllPages() {
        three(); layout = layout.kept().named(0, "Main"); open(); pinch(330f, 300f); assertFalse(overviewOpen); pinch(330f, 120f); assertTrue(showsIcon("Open Main"))
        assertTrue(launched.isEmpty() && !slide.open && notifications == 0)
        // the name is above its page, at the right; the page itself is there, only smaller
        val card = icon("Open Main").fetchSemanticsNode().boundsInRoot; val name = text("Main").fetchSemanticsNode().boundsInRoot
        assertTrue("$card $name", name.bottom <= card.top && name.right in card.center.x..card.right); assertTrue(card.contains(centre(icon("Maps")))); assertTrue(card.width < size.width * 0.7f)
        // along the pages, into one of them
        drag(card.center, Offset(-card.width * 0.9f, 0f)); assertTrue(icon("Open Page 2").fetchSemanticsNode().boundsInRoot.contains(Offset(size.width / 2, size.height / 2)))
        touch { click(centre(icon("Open Page 2"))) }; go(1500); assertFalse(overviewOpen); assertTrue(here("Radio")); assertTrue(launched.isEmpty())
        // out again: by pinching, Back, a touch beside the pages, Home
        pinch(330f, 120f); pinch(120f, 330f); assertFalse(overviewOpen)
        pinch(330f, 120f); ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; go(1500); assertFalse(overviewOpen)
        pinch(330f, 120f); touch { click(Offset(size.width / 2, size.height * 0.06f)) }; go(1500); assertFalse(overviewOpen)
        pinch(330f, 120f); change { homePresses++ }; go(1500); assertFalse(overviewOpen); assertTrue(here("Maps"))
    }

    @Test fun pagesOnBothSidesOfTheHomePage() {
        open(); hold(Offset(size.width / 2, size.height * 0.5f)); topText("All pages").performTouchInput { click() }; go(1500); assertFalse(showsIcon("Delete Page 1")); assertTrue(showsIcon("Home page"))
        fun add(where: String) { val b = icon(where).fetchSemanticsNode().boundsInRoot; touch { click(Offset(b.center.x.coerceIn(20f, size.width - 20f), b.center.y)) }; go(1500) }
        add("Add a page before"); assertEquals(2, layout.pages); assertEquals(1, layout.home); assertEquals(1, layout["Maps"]!!.page)
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; go(1500); assertFalse(here("Maps"))
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; go(1500); assertTrue(here("Maps"))
        pinch(330f, 120f); add("Add a page after"); assertEquals(3, layout.pages); touch { click(centre(icon("Make Page 3 the home page"))) }; assertEquals(2, layout.home)
        touch { click(centre(icon("Give Page 3 a name"))) }; typeInDialog("Work"); pressInDialog("Save"); go(); assertEquals("Work", layout.nameOf(2))
        // an empty one goes at once
        touch { click(centre(icon("Delete Work"))) }; go(1500); assertEquals(2, layout.pages); assertEquals(1, layout.home); assertTrue(layout.pageNames.isEmpty())
    }

    @Test fun deletingAPageHasToBeConfirmed() {
        three(); layout = layout.kept().copy(items = layout.items + HomeItem("w", 1, 0, 2, 2, 2, widgetId = 5)); open(); pinch(330f, 120f)
        touch { click(centre(icon("Delete Page 1"))) }; assertShows("Delete \"Page 1\"?"); assertShows("2 apps", true); assertFalse(shows("I understand", true)); pressInDialog("Cancel"); go(); assertEquals(3, layout.pages)
        drag(Offset(size.width / 2, size.height / 2), Offset(-400f, 0f)); touch { click(centre(icon("Delete Page 2"))) }; assertShows("1 app, 1 widget", true)
        runCatching { pressInDialog("Delete") }; go(); assertEquals(3, layout.pages)
        pressInDialog("I understand that the widget and its settings will be deleted"); pressInDialog("Delete"); go(1500)
        assertEquals(2, layout.pages); assertNull(layout["w"]); assertNull(layout["Radio"]); assertEquals(1, layout["Bank"]!!.page)
        change { layout = layout.copy(locked = true) }; assertFalse(showsIcon("Delete Page 1")); assertFalse(showsIcon("Add a page after"))
    }

    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun overviewInLandscape() {
        Phone.turn(1); three(); open(); pinch(330f, 120f); val b = icon("Open Page 1").fetchSemanticsNode().boundsInRoot; assertTrue("$b", b.contains(centre(icon("Maps"))) && b.top > 80f && b.bottom < size.height - 100f)
        touch { click(b.center) }; go(1500); assertFalse(overviewOpen)
    }

    @Test fun anEmptyPageStays() {
        three(); layout = layout.kept(); open(); touch { click(onBar(2)) }; go(1500)
        carry(centre(icon("Bank")), Offset(size.width / 2, 50f)); assertNull(layout["Bank"]); assertEquals(3, layout.pages)
    }

    @Test fun pagesHaveNames() {
        three(); open(); touch { click(onBar(1)) }; go(1500); hold(onBar(1)); assertShows("Name of page 2"); typeInDialog(" Music "); pressInDialog("Save"); go()
        assertEquals(listOf("", "Music"), layout.pageNames); hold(onBar(1)); pressInDialog("Cancel"); go(); assertEquals(listOf("", "Music"), layout.pageNames)
        screen().performTouchInput { down(onBar(1)); advanceEventTime(700); move() }; go(); assertShows("Music"); screen().performTouchInput { glide(onBar(1), onBar(0)); up() }; go(1500); assertTrue(here("Maps"))
        hold(Offset(size.width / 2, size.height * 0.5f)); topText("Name this page").performTouchInput { click() }; go(); typeInDialog("Main"); pressInDialog("Save"); go(); assertEquals(listOf("Main", "Music"), layout.pageNames)
        icon("Pages").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(2f) }; go(1500); assertTrue(here("Bank"))
    }

    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun thePageIndicatorGoesUpInLandscape() {
        for (t in listOf(1, 3)) {
            Phone.turn(t); if (t == 1) { three(); open() } else { go(1500) }
            assertTrue(onBar(2).y < onBar(0).y); touch { click(onBar(2)) }; assertTrue(here("Bank"))
            screen().performTouchInput { down(onBar(2)); glide(onBar(2), onBar(0)) }; go(); assertTrue(here("Maps")); assertGone("Page 1"); screen().performTouchInput { up() }; go(1500); assertFalse(slide.open)
        }
    }

    @Test fun dragMovesAnIcon() {
        open(); val maps = centre(icon("Maps")); val dx = cellW()
        carry(maps, maps + Offset(dx * 2, dx * 2))
        val m = layout["Maps"]!!; assertTrue("$m", m.x == 2 && m.y > 0)
    }

    @Test fun dragPushesTheNeighbourAside() {
        open(); val maps = centre(icon("Maps")); val notes = centre(icon("Notes"))
        carry(maps, notes + Offset(cellW() * 0.42f, 0f))
        assertTrue(layout["Maps"]!!.let { it.x to it.y } != layout["Notes"]!!.let { it.x to it.y }); assertEquals(3, layout.items.size)
    }

    @Test fun dropOnAnAppMakesAFolder() {
        open(); carry(centre(icon("Maps")), centre(icon("Notes")))
        val f = layout.items.first { it.isFolder }; assertEquals(2, f.folderApps.size)
        touch { click(centre(icon("Folder "))) }; assertTrue(showsIcon("Maps"))
        ui.onAllNodes(hasSetTextAction())[0].performTextReplacement("Trip"); go(200)
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; go(900)
        assertEquals("Trip", layout.items.first { it.isFolder }.folderName)
        hold(centre(icon("Folder Trip"))); assertShows("Open folder"); topText("Open folder").performTouchInput { click() }; go(900)
        icon("Maps").performTouchInput { down(center); advanceEventTime(700); move(); up() }; go(900)
        assertTrue(layout.items.none { it.isFolder })
    }

    @Test fun appsAreDraggedOutOfAFolder() {
        fun k(n: String) = "com.${n.lowercase()}/com.${n.lowercase()}.Main"
        val trip = HomeItem("f", folderName = "Trip", folderApps = listOf(k("Maps"), k("Notes"), k("Bank")))
        layout = layout.copy(items = listOf(trip, item("Clock", 0, page = HomeLayout.DOCK))); open()
        val size = size // of the screen, not of the icon being touched
        fun out(n: String, to: Offset) {
            touch { click(centre(icon("Folder Trip"))) }
            val o = icon(n).fetchSemanticsNode().boundsInRoot
            icon(n).performTouchInput { down(center); advanceEventTime(700); move() }; go(50)
            icon(n).performTouchInput { val away = Offset(size.width / 2, size.height * 0.6f) - o.topLeft; glide(center, away); glide(away, to - o.topLeft) }; go(500)
            icon(n).performTouchInput { up() }; go(900)
        }
        val tile = centre(icon("Folder Trip")); val free = Offset(size.width / 2, size.height / 2)
        out("Maps", tile); assertEquals(trip, layout["f"]) // back on its own folder
        out("Maps", free); assertEquals(listOf(k("Notes"), k("Bank")), layout["f"]!!.folderApps); assertTrue(layout.items.any { it.appKey == k("Maps") && it.y > 0 })
        out("Bank", Offset(size.width / 2, 10f)); assertTrue(layout.items.none { it.isFolder || it.appKey == k("Bank") }); assertEquals(k("Notes"), layout["f"]!!.appKey)
        change { layout = HomeLayout(locked = true, items = listOf(trip)) }; out("Maps", free); assertEquals(listOf(trip), layout.items)
    }

    @Test fun folderLaunchesAndIsRemoved() {
        layout = layout.copy(items = listOf(HomeItem("f", folderName = "Trip", folderApps = listOf("com.maps/com.maps.Main", "com.notes/com.notes.Main")))); open()
        touch { click(centre(icon("Folder Trip"))) }; icon("Notes").performTouchInput { click() }; go(); assertEquals(listOf("Notes"), launched)
        hold(centre(icon("Folder Trip"))); topText("Remove from home screen").performTouchInput { click() }; go(); assertTrue(layout.items.isEmpty())
    }

    @Test fun dragToTheTopRemoves() { open(); carry(centre(icon("Maps")), Offset(size.width / 2, 10f)); assertNull(layout["Maps"]) }

    @Test fun dragToTheDock() { open(); val dock = centre(icon("Clock")); carry(centre(icon("Maps")), dock + Offset(size.width * 0.4f, 0f)); assertEquals(HomeLayout.DOCK, layout["Maps"]!!.page) }

    @Test fun restingAtTheEdgeGoesToTheNextPage() {
        three(); layout = layout.kept(); open(); val edge = Offset(size.width - 6f, size.height / 2)
        carry(centre(icon("Maps")), edge, rest = 1000); assertEquals(1, layout["Maps"]!!.page); go(1500)
        carry(centre(icon("Maps")), edge, rest = 3000); assertEquals(3, layout.pages) // new ones are made in the overview only
    }

    @Test fun menuOfAnIcon() {
        open(); hold(centre(icon("Maps"))); assertShows("App info")
        topText("Remove from home screen").performTouchInput { click() }; go(); assertNull(layout["Maps"])
    }

    @Test fun missingAppCanBeRemoved() {
        layout = layout.copy(items = layout.items + item("Gone", 2)); open()
        hold(centre(icon("App"))); topText("Remove from home screen").performTouchInput { click() }; go(); assertNull(layout["Gone"])
    }

    @Test fun lockedLayoutStaysPut() {
        layout = layout.copy(locked = true); open(); val before = layout
        carry(centre(icon("Maps")), centre(icon("Notes"))); assertEquals(before, layout)
        go(); assertGone("Remove from home screen")
    }

    @Test fun emptySpotMenu() {
        Phone.install("com.maps", "Maps"); Phone.offerWidget(Phone.widget("com.maps", "Traffic")); open()
        val free = Offset(size.width / 2, size.height / 2)
        hold(free); topText("Wallpaper").performTouchInput { click() }; go(); assertNotNull(Phone.nextActivity())
        hold(free); topText("Settings").performTouchInput { click() }; go(); assertEquals(1, settingsOpened)
        hold(free); topText("Add widget").performTouchInput { click() }; go()
        searchWidgets("Traffic"); topText("Traffic").performTouchInput { click() }; go()
        assertEquals(0, widget!!.second)
    }

    private fun withWidget() {
        Phone.install("com.maps", "Maps"); Phone.placeWidget(5, Phone.widget("com.maps", "Traffic", setup = true))
        layout = layout.copy(items = layout.items + HomeItem("w", y = 2, w = 2, h = 2, widgetId = 5))
    }
    /** Middle of cell (x, y). */
    private fun cell(x: Float, y: Float): Offset { val a = origin; val dx = cellW(); val dy = rowH; return Offset(a.x + x * dx, a.y + y * dy) }
    private val origin: Offset by lazy { centre(icon("Maps")) }
    private val rowH: Float by lazy { icon("Maps").fetchSemanticsNode().boundsInRoot.height }

    @Test fun widgetMenuResizeAndMove() {
        withWidget(); open(); val on = cell(0.5f, 2.5f)
        hold(on); assertShows("Widget settings"); topText("Resize").performTouchInput { click() }; go()
        // drag the bottom-right corner one cell out
        val corner = cell(1.5f, 3.5f)
        screen().performTouchInput { down(corner); glide(corner, corner + Offset(cellW(), rowH)); up() }; go()
        assertEquals(3 to 3, layout["w"]!!.let { it.w to it.h })
        carry(on, on + Offset(0f, rowH)); assertEquals(3, layout["w"]!!.y)
        hold(cell(0.5f, 3.5f)); topText("Remove widget").performTouchInput { click() }; go(); assertNull(layout["w"])
    }

    // ---- enlarged icons, folders, stacks

    private fun press(t: String) { topText(t).performTouchInput { click() }; go() }
    private fun pressIcon(d: String) { ui.onAllNodes(androidx.compose.ui.test.hasContentDescription(d))[0].performTouchInput { click() }; go() }

    @Test fun iconsCanBeEnlargedAndShaped() {
        Phone.install("com.maps", "Maps"); open(); rowH; origin
        hold(centre(icon("Maps"))); press("Resize")
        val corner = cell(0.5f, 0.5f)
        screen().performTouchInput { down(corner); glide(corner, corner + Offset(cellW(), rowH)); up() }; go()
        val m = layout["Maps"]!!; assertEquals(2 to 2, m.w to m.h)
        assertTrue("Notes had to move", layout["Notes"]!!.let { it.x > 1 || it.y > 1 })
        for (s in listOf("circle", "rounded", "square", "from theme")) { hold(centre(icon("Maps"))); pressIcon("Shape $s") }
        assertNull(layout["Maps"]!!.shape)
        hold(centre(icon("Maps"))); pressIcon("Shape circle"); assertEquals(TileShape.CIRCLE, layout["Maps"]!!.shape)
        for (p in dev.an_dr.theapps.data.PlateType.entries) change { config = config.copy(plateType = p) }
        change { layout = layout.replace(layout["Maps"]!!.copy(w = 3, h = 1)) }
        touch { click(centre(icon("Maps"))) }; assertEquals(listOf("Maps"), launched)
        carry(centre(icon("Maps")), centre(icon("Clock")) + Offset(size.width * 0.4f, 0f))
        assertEquals(HomeLayout.DOCK to 1, layout["Maps"]!!.let { it.page to it.w })
        hold(centre(icon("Maps"))); assertGone("Resize"); pressIcon("Shape square"); assertEquals(TileShape.SQUARE, layout["Maps"]!!.shape)
    }

    @Test fun enlargedFoldersOpenTheirAppsDirectly() {
        layout = layout.copy(items = listOf(HomeItem("f", w = 2, h = 2, folderName = "Trip", folderApps = names.map { "com.${it.lowercase()}/com.${it.lowercase()}.Main" }))); open()
        val r = icon("Folder Trip").fetchSemanticsNode().boundsInRoot
        // the first place is the first app
        touch { click(r.center - Offset(62f, 75f)) }; assertEquals(listOf("Maps"), launched)
        for (s in TileShape.entries) { hold(r.center); pressIcon("Shape ${s.name.lowercase()}"); assertEquals(s, layout["f"]!!.shape) }
        hold(r.center); press("Open folder"); assertTrue(hasField()); back(); assertFalse(hasField())
        hold(r.center); press("Resize"); val right = Offset(r.right, r.center.y)
        screen().performTouchInput { down(right); glide(right, right + Offset(r.width / 2, 0f)); up() }; go(); assertEquals(3, layout["f"]!!.w)
        change { layout = layout.replace(layout["f"]!!.copy(w = 2, h = 1, shape = TileShape.CIRCLE, folderApps = (1..30).map { "com.app$it/M" })); apps = (1..30).map { Phone.entry("App$it", pkg = "com.app$it").copy(activityName = "M") } }
        // more than fit: the tiny ones in the last place open the folder, the ones before them their app
        val t = icon("Folder Trip").fetchSemanticsNode().boundsInRoot.center - Offset(0f, 18f)
        touch { click(t - Offset(64f, 0f)) }; assertEquals("App1", launched.last()); go(1200)
        touch { click(t + Offset(64f, 0f)) }; assertTrue(hasField()); back(); assertEquals(2, launched.size)
        change { layout = layout.replace(layout["f"]!!.copy(w = 1, h = 1)) }
        carry(centre(icon("Folder Trip")), centre(icon("Folder Trip")) + Offset(cellW(1), 0f)); assertEquals(1, layout["f"]!!.x)
    }
    private fun hasField() = ui.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
    private fun back() { ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; go(900) }

    @Test fun widgetsStack() {
        Phone.install("com.maps", "Maps"); for (id in 5..6) Phone.placeWidget(id, Phone.widget("com.maps", "W$id", setup = true))
        Phone.offerWidget(Phone.widget("com.maps", "Traffic"))
        layout = layout.copy(items = layout.items + HomeItem("w", y = 2, w = 2, h = 2, widgetId = 5) + HomeItem("v", x = 2, y = 2, w = 2, h = 2, widgetId = 6)); open(); rowH; origin
        val on = cell(0.5f, 2.5f)
        // one dropped on another pushes it aside, it doesn't disappear in it
        carry(cell(2.5f, 2.5f), on); assertTrue(layout["w"]!!.stack.isEmpty() && layout["v"]!!.stack.isEmpty())
        change { layout = layout.remove("v").let { l -> l.replace(l["w"]!!.copy(x = 0, y = 2, page = 0, stack = listOf(5, 6), widgetId = 5)) } }
        assertTrue(showsIcon("Widget 1 of 2"))
        drag(on, Offset(-260f, 0f)); assertEquals(6, layout["w"]!!.widgetId); assertTrue(showsIcon("Widget 2 of 2"))
        drag(on, Offset(260f, 0f)); assertEquals(5, layout["w"]!!.widgetId)
        // the second swipe comes before the first one has come to rest
        change { layout = layout.replace(layout["w"]!!.copy(stack = listOf(5, 6, 7))) }
        screen().performTouchInput { down(on); glide(on, on - Offset(260f, 0f)); up(); advanceEventTime(40); down(on); glide(on, on - Offset(260f, 0f)); up() }; go(1200); assertEquals(7, layout["w"]!!.widgetId)
        change { layout = layout.replace(layout["w"]!!.copy(stack = listOf(5, 6), widgetId = 5)) }
        drag(on, Offset(-50f, 0f), 60); assertEquals(5, layout["w"]!!.widgetId) // too short
        hold(on); press("Stack another widget"); searchWidgets("Traffic"); press("Traffic"); assertEquals("w", stackedOn)
        hold(on); press("Take out of the stack"); assertEquals(6, layout["w"]!!.widgetId); assertEquals(3 + 2, layout.items.size)
        change { layout = layout.replace(layout["w"]!!.copy(stack = listOf(6, 7))) }
        hold(on); press("Remove widget"); assertEquals(listOf(7), layout["w"]!!.widgetIds)
    }

    @Test fun iconsInFolderTilesKeepTheirSize() {
        fun plan(w: Float, h: Float, n: Int, cols: Int = 2, rows: Int = 2) = folderPlan(w, h, n, 80f, true, cols, rows)
        for (n in 2..30) { val p = plan(260f, 260f, n); assertTrue(p.large.all { it.width == 80f }); assertEquals(minOf(n, if (n > 4) 3 else 4), p.large.size); assertEquals(if (n > 4) minOf(4, n - 3) else 0, p.small.size) }
        assertEquals(1 to 2, plan(260f, 130f, 3, 2, 1).let { it.large.size to it.small.size })
        val p = plan(260f, 260f, 9); assertTrue(p.small.all { p.plate.contains(it.center) && p.large.none { l -> l.overlaps(it) } }); assertNull(p.spot(7))
        assertTrue(plan(120f, 120f, 9).large.all { it.width < 80f }) // never fewer places than cells
    }

    @Test fun resizedIconsAreInLineWithTheOthers() {
        config = config.copy(iconShape = dev.an_dr.theapps.data.IconShape.CIRCLE)
        fun one(n: String, x: Int, y: Int, w: Int = 1, h: Int = 1) = HomeItem(n, x = x, y = y, w = w, h = h, appKey = "com.${n.lowercase()}/com.${n.lowercase()}.Main")
        layout = layout.copy(items = listOf(one("Maps", 0, 0), one("Clock", 1, 0, w = 2), one("Notes", 0, 1, h = 2), one("Radio", 2, 1), one("Bank", 1, 2)))
        open(); fun at(n: String) = ui.runOnUiThread<dev.an_dr.theapps.Landing?> { icons.closing(android.content.ComponentName("com.${n.lowercase()}", "com.${n.lowercase()}.Main"), android.os.Process.myUserHandle()) }!!.at.also { change { icons.landed() } }
        fun same(a: Float, b: Float) = assertEquals(a, b, 1.6f)
        val icon = at("Maps"); val wide = at("Clock"); val high = at("Notes")
        same(icon.top, wide.top); same(icon.bottom, wide.bottom); same(at("Radio").right, wide.right); same(at("Bank").left, wide.left)
        same(icon.left, high.left); same(icon.right, high.right); same(at("Radio").top, high.top); same(at("Bank").bottom, high.bottom)
    }

    @Test fun iconsAndWidgetsEndWhereTheDockDoes() {
        Phone.install("com.maps", "Maps"); Phone.placeWidget(5, Phone.widget("com.maps", "W"))
        fun one(n: String, x: Int, page: Int = 0) = HomeItem("$n$page", x = x, page = page, appKey = "com.${n.lowercase()}/com.${n.lowercase()}.Main")
        fun set(cols: Int, slots: Int) { layout = layout.copy(cols = cols, dockSlots = slots, items = listOf(one("Maps", 0), one("Clock", cols - 1), one("Notes", 0, HomeLayout.DOCK), one("Radio", slots - 1, HomeLayout.DOCK), HomeItem("w", y = 1, w = cols, h = 2, widgetId = 5))) }
        config = config.copy(iconSize = 48); set(4, 5); open()
        fun at(n: String, widget: Int? = null) = ui.runOnUiThread<dev.an_dr.theapps.Landing?> { icons.closing(android.content.ComponentName("com.${n.lowercase()}", "com.${n.lowercase()}.Main"), android.os.Process.myUserHandle(), widget) }!!.at.also { change { icons.landed() } }
        for ((cols, slots) in listOf(4 to 5, 4 to 4, 3 to 5, 5 to 4, 3 to 6)) {
            change { set(cols, slots) }; go(900); val w = at("Maps", 5); val left = at("Notes").left; val right = at("Radio").right
            for ((a, b) in listOf(at("Maps").left to left, at("Clock").right to right, w.left to left, w.right to right)) assertEquals("$cols over $slots", b, a, 2f)
            assertTrue(left > 0 && right < size.width)
        }
        assertEquals(40f, marginLikeDock(1000f, 6, 30f, 3, 153.33333f), 0.1f) // icons need their room
    }

    @Test fun closingAppsFindTheirIcon() {
        val self = android.os.Process.myUserHandle()
        fun at(n: String, user: android.os.UserHandle = self) = icons.closing(android.content.ComponentName("com.${n.lowercase()}", "com.${n.lowercase()}.Main"), user)?.also { assertTrue(it.picture.width > 0) }?.at?.center
        fun near(a: Offset?, b: Offset) = assertTrue("$a $b", a != null && (a - b).getDistance() < 30f)
        layout = layout.copy(items = layout.items + item("Bank", 1, page = 1) + HomeItem("f", x = 2, y = 2, w = 2, h = 2, folderName = "Trip", folderApps = listOf("com.radio/com.radio.Main", "com.notes/com.notes.Main")))
        open(); near(at("Maps"), centre(icon("Maps"))); near(at("Clock"), centre(icon("Clock")))
        assertNull(at("Bank")); assertNull(at("Maps", Phone.workUser)); assertNull(at("Nothing"))
        near(at("Notes"), centre(icon("Notes"))) // on its own, rather than the one in the folder
        assertTrue(icon("Folder Trip").fetchSemanticsNode().boundsInRoot.contains(at("Radio")!!))
        touch { click(centre(icon("Maps"))) }; assertEquals("Maps", launched.last()); at("Maps"); change { returns++ }; change { icons.landed() }; go(900); near(at("Maps"), centre(icon("Maps")))
        for (b in dev.an_dr.theapps.data.LaunchBackdrop.entries) { config = config.copy(launchBackdrop = b); touch { click(centre(icon("Maps"))) }; change { returns++ }; go(1500) }
        assertEquals(4, launched.size)
    }

    @Test fun closingAppsAimForTheIconAtRest() {
        fun at(n: String) = icons.closing(android.content.ComponentName("com.${n.lowercase()}", "com.${n.lowercase()}.Main"), android.os.Process.myUserHandle())!!.at
        layout = layout.copy(items = layout.items + HomeItem("f", y = 4, w = 2, h = 2, folderName = "Trip", folderApps = listOf("com.radio/com.radio.Main", "com.bank/com.bank.Main")))
        open(); val all = listOf("Maps", "Clock", "Radio"); val rest = all.associateWith(::at); change { icons.landed() }
        for (b in dev.an_dr.theapps.data.LaunchBackdrop.entries) {
            config = config.copy(launchBackdrop = b)
            touch { click(centre(icon("Maps"))) } // the screen is zoomed and stays like that while the app is open
            for (n in all) assertEquals("$n, $b", rest[n], at(n))
            change { icons.landed(); returns++ }; go(1500)
        }
    }

    @Test fun appsOpenedFromAWidgetCloseIntoIt() {
        Phone.placeWidget(5, Phone.widget("com.maps", "W")); layout = layout.copy(items = layout.items + HomeItem("w", y = 2, w = 2, h = 2, widgetId = 5)); open()
        fun from(widget: Int?, pkg: String = "com.maps") = icons.closing(android.content.ComponentName(pkg, "$pkg.Main"), android.os.Process.myUserHandle(), widget)
        assertTrue(from(5)!!.at.width > cellW() * 1.5f); change { icons.landed() }
        assertTrue(from(null)!!.at.width < cellW()); change { icons.landed() } // opened from its icon
        assertTrue(from(5, "com.notes")!!.at.width < cellW()) // the widget belongs to another app
    }

    @Test fun pagesTurnInEveryStyle() {
        layout = layout.copy(items = layout.items + item("Bank", 1, page = 1)); open(); val mid = Offset(size.width * 0.7f, size.height * 0.5f)
        for (s in dev.an_dr.theapps.data.PageTransition.entries) {
            change { config = config.copy(pageTransition = s) }; assertTrue(centre(icon("Maps")).x > 0)
            screen().performTouchInput { down(mid); glide(mid, mid - Offset(size.width * 0.5f, 0f)) }; go(100)
            screen().performTouchInput { up() }; go(900); assertTrue("$s", centre(icon("Bank")).x > 0)
            change { homePresses++ }; go(900)
        }
    }

    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun landscapeKeepsEveryPlaceOnThePhone() {
        Phone.turn(1) // the top of the phone is on the left, so its left edge is at the bottom
        layout = layout.copy(items = layout.items + item("Radio", 0, page = 1)); open()
        val maps = centre(icon("Maps")); val notes = centre(icon("Notes")); val clock = centre(icon("Clock"))
        val step = maps.y - notes.y; assertEquals((size.height - 2 * marginLikeDock(size.height, layout.cols, 24f, layout.dockSlots, 0f)) / layout.cols, step, 1f); assertEquals(maps.x, notes.x, 1f); assertTrue(clock.x > size.width * 0.8f)
        touch { click(maps) }; assertEquals(listOf("Maps"), launched); change { returns++ }; go(1500)
        // three places further along the same edge of the phone, then into the dock, then away over what is the top of the phone
        carry(maps, maps - Offset(0f, step * 3)); assertEquals(3 to 0, layout["Maps"]!!.let { it.x to it.y })
        carry(centre(icon("Maps")), clock - Offset(0f, (size.height - 48f) / layout.dockSlots * 2)); assertEquals(HomeLayout.DOCK to 2, layout["Maps"]!!.let { it.page to it.x })
        carry(notes, Offset(50f, size.height / 2)); assertNull(layout["Notes"])
        // it is used like any screen in landscape
        val mid = Offset(size.width * 0.6f, size.height * 0.5f); drag(mid, Offset(-600f, 0f)); assertTrue(centre(icon("Radio")).x in 0f..size.width)
        drag(Offset(size.width / 2, size.height * 0.8f), Offset(0f, -500f)); assertTrue(slide.open)
    }

    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun resizingInLandscape() {
        Phone.turn(3); layout = layout.copy(items = layout.items + item("Bank", 1, 3)); open()
        val b = { icon("Bank").fetchSemanticsNode().boundsInRoot }; val first = b(); Phone.install("com.bank", "Bank"); hold(first.center); press("Resize")
        fun pull(from: Offset, by: Offset) { screen().performTouchInput { down(from); glide(from, from + by); up() }; go() }
        // the top of the phone is on the right: down on the screen is right on the phone
        pull(b().bottomCenter, Offset(0f, first.height)); assertEquals(listOf(1, 3, 2, 1), layout["Bank"]!!.let { listOf(it.x, it.y, it.w, it.h) })
        pull(b().centerRight, Offset(first.width, 0f)); assertEquals(listOf(1, 2, 2, 2), layout["Bank"]!!.let { listOf(it.x, it.y, it.w, it.h) })
    }

    @Test @org.robolectric.annotation.Config(qualifiers = "w900dp-h900dp-xhdpi") fun turningThePhoneMovesNothing() {
        var wide by mutableStateOf(false)
        ui.setContent {
            val scope = rememberCoroutineScope(); SideEffect { slide.scope = scope }
            val c = android.content.res.Configuration(androidx.compose.ui.platform.LocalConfiguration.current).apply { orientation = if (wide) android.content.res.Configuration.ORIENTATION_LANDSCAPE else android.content.res.Configuration.ORIENTATION_PORTRAIT }
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalConfiguration provides c) {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(if (wide) 800.dp else 400.dp, if (wide) 400.dp else 800.dp)) {
                    HomeScreen(apps, config, layout, { layout = it.kept() }, homePresses, returns, slide, { a, _ -> launched += a.label }, {}, {}, { _, _, _ -> }, icons)
                }
            }
        }
        settle(800); byHand(); val all = listOf("Maps", "Notes", "Clock"); val before = all.associateWith { centre(icon(it)) }
        for ((rotation, turn) in listOf(1 to Turn.LEFT, 0 to Turn.NONE, 3 to Turn.RIGHT, 0 to Turn.NONE)) {
            Phone.turn(rotation); change { wide = rotation != 0 }; go(1500)
            val held = Held(turn, androidx.compose.ui.geometry.Size(400f, 800f) * ui.density.density)
            for (n in all) assertTrue("$turn $n: ${before[n]} ${centre(icon(n))}", (held.portrait(centre(icon(n))) - before.getValue(n)).getDistance() < 2f)
        }
    }

    @Test fun placesTranslateBothWays() {
        for (t in Turn.entries) { val h = Held(t, androidx.compose.ui.geometry.Size(400f, 900f)); val r = androidx.compose.ui.geometry.Rect(10f, 20f, 60f, 140f); assertEquals(r, h.portrait(h.now(r))) }
        assertEquals(listOf(Turn.NONE, Turn.LEFT, Turn.RIGHT, Turn.NONE), listOf(turnFor(false, 1), turnFor(true, 1), turnFor(true, 3), turnFor(true, 0)))
    }

    private fun windows() = PictureWindows.of(ui.activity.window.decorView).nodes.toList()
    /** Where blurred wallpaper is to be seen. The first drawing only asks for it. */
    private fun glass(): List<PictureWindowNode.Shown> { repeat(2) { drawOnGpu(); go(300) }; drawOnGpu(); return windows().mapNotNull { it.shown } }

    @Test fun wallpaperIsBlurredBehindSeeThroughIcons() {
        Phone.wallpaper(); config = config.copy(plateType = dev.an_dr.theapps.data.PlateType.FILL, plateOpacity = 0.4f)
        layout = layout.copy(iconBlur = 20, items = layout.items + HomeItem("f", y = 3, folderName = "Trip", folderApps = listOf("com.radio/com.radio.Main", "com.bank/com.bank.Main")) + HomeItem("t", x = 2, y = 3, w = 2, h = 1, appKey = "com.bank/com.bank.Main") + HomeItem("g", y = 4, w = 2, h = 2, folderName = "Large", folderApps = listOf("com.radio/com.radio.Main", "com.bank/com.bank.Main")))
        open(); val all = glass(); assertEquals(6, all.size); assertTrue(all.all { it.alpha == 255 && !it.at.isEmpty })
        ui.runOnUiThread { slide.settle(true) }; go(900); assertEquals(0, glass().size) // gone under the drawer
        ui.runOnUiThread { slide.settle(false) }; go(900); assertEquals(6, glass().size)
        change { config = config.copy(plateOpacity = 1f) }; assertEquals(0, glass().size) // nothing to see through any more
        change { config = config.copy(plateOpacity = 0.4f) }; assertEquals(6, glass().size)
        // without a picture of the wallpaper it is just see-through, and everything works
        ui.runOnUiThread { dev.an_dr.theapps.PictureBlur.forget() }; go(); assertEquals(0, glass().size); touch { click(centre(icon("Maps"))) }; assertEquals("Maps", launched.last())
    }

    @Test fun blurIsBackAfterAnAppClosed() {
        Phone.wallpaper(); config = config.copy(plateType = dev.an_dr.theapps.data.PlateType.FILL, plateOpacity = 0.4f); layout = layout.copy(iconBlur = 20)
        open(); val n = glass().size; assertTrue("$n", n > 1)
        // redrawn while the icon is on its way
        ui.runOnUiThread { icons.closing(android.content.ComponentName("com.maps", "com.maps.Main"), android.os.Process.myUserHandle()) }; go(100)
        change { config = config.copy(iconSize = config.iconSize + 4) }; go(300); assertEquals(n - 1, glass().size)
        // it lands without, then the blur fades in
        fun weakest(): Int { drawOnGpu(); return windows().mapNotNull { it.shown }.let { s -> if (s.size < n) 0 else s.minOf { it.alpha } } }
        ui.runOnUiThread { icons.landed() }; go(32); val soon = weakest(); assertTrue("$soon", soon < 80)
        go(110); val later = weakest(); assertTrue("$later", later in soon + 1..254); go(400); assertEquals(255, weakest())
    }

    /** What takes the place of a widget while an app closes into it has to look like it. */
    @Test fun anAppClosesIntoAWidgetAsItLooks() {
        Phone.offerWidget(Phone.widget("com.maps", "Traffic")); withWidget(); val code = Veil.code; oldEngine()
        try {
            layout = layout.withBlur(5, dev.an_dr.theapps.data.WidgetBlur(solid = 50)); open()
            fun host(v: android.view.View): android.view.View? = if (v is android.appwidget.AppWidgetHostView) v else (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { host(g.getChildAt(it)) } }
            val v = host(ui.activity.window.decorView)!!; ui.runOnUiThread { v.setBackgroundColor(android.graphics.Color.BLACK) }
            // its background is known: black, with corners rounder than those of its place
            val b = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(b).drawRoundRect(0f, 0f, v.width.toFloat(), v.height.toFloat(), 70f, 70f, android.graphics.Paint().apply { color = android.graphics.Color.BLACK })
            WidgetPlates.found[5] = shape(b)!!
            lateinit var l: dev.an_dr.theapps.Landing; ui.runOnUiThread { l = icons.closing(android.content.ComponentName("com.maps", "com.maps.Main"), android.os.Process.myUserHandle(), 5)!! }
            assertEquals(v.width, l.picture.width); assertNotNull(l.paint); assertEquals(0, android.graphics.Color.alpha(l.picture.getPixel(15, 15))); assertEquals(255, android.graphics.Color.alpha(l.picture.getPixel(l.picture.width / 2, 15)))
            // left as its app draws it: no other way of drawing
            layout = layout.withBlur(5, dev.an_dr.theapps.data.WidgetBlur()); go(); ui.runOnUiThread { icons.landed(); l = icons.closing(android.content.ComponentName("com.maps", "com.maps.Main"), android.os.Process.myUserHandle(), 5)!! }; assertNull(l.paint)
        } finally { WidgetPlates.found.clear(); Veil.code = code }
    }

    @Test fun picturesOfWidgetsHaveTheirCorners() {
        open(); val v = android.widget.FrameLayout(ui.activity); val inner = android.view.View(ui.activity).apply { setBackgroundColor(android.graphics.Color.RED); clipToOutline = true }
        inner.outlineProvider = object : android.view.ViewOutlineProvider() { override fun getOutline(view: android.view.View, o: android.graphics.Outline) = o.setRoundRect(0, 0, view.width, view.height, 40f) }
        v.addView(inner); v.measure(android.view.View.MeasureSpec.makeMeasureSpec(300, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(200, android.view.View.MeasureSpec.EXACTLY)); v.layout(0, 0, 300, 200)
        val p = pictureOfWidget(v, 77, 10f)!!; assertEquals(0, p.getPixel(8, 8)); assertEquals(android.graphics.Color.RED, p.getPixel(150, 3)); assertEquals(android.graphics.Color.RED, p.getPixel(20, 20))
        assertNull(pictureOfWidget(android.view.View(ui.activity), 77, 10f)) // not laid out
        // drawn as it is, or with a paint of its own, at any size
        val to = android.graphics.Bitmap.createBitmap(30, 20, android.graphics.Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(to)
        dev.an_dr.theapps.Landing(androidx.compose.ui.geometry.Rect(0f, 0f, 30f, 20f), p).draw(c, 30, 20); assertEquals(android.graphics.Color.RED, to.getPixel(15, 10))
        dev.an_dr.theapps.Landing(androidx.compose.ui.geometry.Rect(0f, 0f, 30f, 20f), p, android.graphics.Paint().apply { color = android.graphics.Color.BLUE }).draw(c, 30, 20); assertEquals(android.graphics.Color.BLUE, to.getPixel(28, 18))
    }

    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun pagesEndAtTheDock() = pagesEnd(1)
    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun pagesEndAtTheDockTurnedTheOtherWay() = pagesEnd(3)
    private fun pagesEnd(rotation: Int) {
        Phone.wallpaper(); Phone.turn(rotation); config = config.copy(plateType = dev.an_dr.theapps.data.PlateType.FILL, plateOpacity = 0.4f)
        layout = layout.copy(iconBlur = 20, items = (0..2).flatMap { y -> listOf(item("Maps", 1, y).copy(id = "a$y"), item("Bank", 1, y, page = 1).copy(id = "b$y")) })
        open(); assertEquals(3, glass().size); var cut = 0; val from = Offset(size.width * 0.9f, size.height / 2); val step = size.width * 0.8f / 40
        screen().performTouchInput { down(from) }
        for (i in 1..40) { screen().performTouchInput { moveTo(from - Offset(i * step, 0f)) }; settle(50); drawOnGpu(); cut += windows().count { it.shown?.cut == true } }
        val seen = windows().map { "${it.shown?.at} ${it.shown?.alpha}" }
        screen().performTouchInput { up() }; go(900); assertTrue("$seen", cut > 0)
    }

    @Test fun onlyTheFrontOfAStackIsInSight() {
        dev.an_dr.theapps.data.StyleStore.set(Phone.ctx, dev.an_dr.theapps.data.StyleBook(uses = dev.an_dr.theapps.data.StyleUse.entries.associateWith { "glass" }))
        val ids = listOf(dev.an_dr.theapps.data.OwnKind.DATE, dev.an_dr.theapps.data.OwnKind.BATTERY, dev.an_dr.theapps.data.OwnKind.CLOCK).map { dev.an_dr.theapps.data.StyleStore.add(Phone.ctx, it) }
        layout = layout.copy(items = listOf(HomeItem("w", y = 1, w = 4, h = 2, widgetId = ids[0], stack = ids))); Phone.wallpaper(); open()
        assertEquals(1, glass().size)
        val on = Offset(size.width / 2, size.height * 0.35f); screen().performTouchInput { down(on); glide(on, on - Offset(300f, 0f)) }; settle(50); drawOnGpu()
        val two = windows().mapNotNull { it.shown }; assertEquals(2, two.size); val w = two.maxOf { it.at.width } + two.minOf { it.at.width }
        assertTrue("$w", w < size.width); screen().performTouchInput { up() }; go(900); assertEquals(ids[1], layout["w"]!!.widgetId)
    }

    @Test fun blurStaysWithTheWallpaper() {
        Phone.wallpaper()
        config = config.copy(plateType = dev.an_dr.theapps.data.PlateType.FILL, plateOpacity = 0f, iconScale = 0.5f)
        layout = layout.copy(iconBlur = 20, items = (0..1).flatMap { p -> (0..11).map { HomeItem("$p$it", p, it % 4, it / 4, appKey = "com.maps/com.maps.Main") } } + List(5) { HomeItem("d$it", HomeLayout.DOCK, it, appKey = "com.maps/com.maps.Main") })
        open(); go(900)
        fun picture(): android.graphics.Bitmap { lateinit var b: android.graphics.Bitmap; ui.runOnUiThread { val v = ui.activity.window.decorView; b = android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b)) }; return b }
        /** The picture is half as wide as high and fills the height: its middle is a quarter of that from the left. At this height, how many pixels show the red half and how many the green one, and where they do. */
        fun halves(b: android.graphics.Bitmap, y: Int): Pair<List<Int>, List<Int>> {
            val at = (0 until b.width).filter { android.graphics.Color.alpha(b.getPixel(it, y)) > 200 }
            return at.filter { b.getPixel(it, y).let { p -> android.graphics.Color.red(p) > 180 && android.graphics.Color.green(p) < 80 } } to at.filter { b.getPixel(it, y).let { p -> android.graphics.Color.green(p) > 180 && android.graphics.Color.red(p) < 80 } }
        }
        val y = centre(icon("Maps")).y.toInt()
        fun check(b: android.graphics.Bitmap) = (y - 60..y + 60 step 4).map { halves(b, it) }.let { all -> all.flatMap { it.first }.sorted() to all.flatMap { it.second }.sorted() }.let { (red, green) -> assertTrue("$red $green", red.isNotEmpty() && green.isNotEmpty() && red.last() < b.height / 4 && green.first() > b.height / 4) }
        picture(); go(300) // the first drawing asks for the blurred wallpaper
        check(picture())
        // in mid swipe the icons are elsewhere, but red stays on the left
        val from = Offset(size.width * 0.8f, size.height * 0.7f); screen().performTouchInput { down(from) }
        repeat(5) { screen().performTouchInput { moveBy(Offset(-size.width / 16f, 0f)) }; go(32) }; check(picture())
        screen().performTouchInput { up() }; go(1500); check(picture())
    }

    /** A picture of a widget: a see-through panel 10 px in from each side, with corners of 40 px and something on it. */
    private fun shape(b: android.graphics.Bitmap) = shapeOf(b.width, b.height, IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) })
    private fun android.graphics.Bitmap.alphaAt(x: Int, y: Int) = getPixel(x, y) ushr 24
    private fun drawn(w: Int, h: Int, what: android.graphics.Canvas.(android.graphics.Paint) -> Unit) = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also { android.graphics.Canvas(it).what(android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)) }
    private fun widgetPicture(w: Int, h: Int, alpha: Int, back: Int = 20) = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
        val c = android.graphics.Canvas(b); val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.color = android.graphics.Color.argb(alpha, back, back, back); c.drawRoundRect(10f, 10f, w - 10f, h - 10f, 40f, 40f, p)
        p.color = android.graphics.Color.WHITE; c.drawRect(60f, 60f, w / 2f, 80f, p)
    }

    @Test fun otherAppsWidgetsGetBlurWhereTheyAreSeeThrough() {
        var alpha = 150; var photo = false; var looks = 0;  val real = WidgetPlates.copy; WidgetPlates.found.clear(); val code = Veil.code; val make = Veil.make; oldEngine(); var veils = 0; var back = 20
        Veil.make = { b, k -> Veil.shader(b, k); veils++; androidx.compose.ui.graphics.BlurEffect(1f, 1f) }; val bared = mutableListOf<Boolean>()
        fun now(w: Int, h: Int) = widgetPicture(w, h, alpha, back).also { b -> if (photo) for (x in 0 until b.width) for (y in 0 until b.height) b.setPixel(x, y, android.graphics.Color.rgb(x * 255 / b.width, y * 255 / b.height, (x * 7 + y * 13) % 256)) }
        WidgetPlates.copy = { _, at, done -> looks++; bared += WidgetPlates.bare.isNotEmpty(); done(now(at.width(), at.height())) }
        val alone = WidgetPlates.alone; WidgetPlates.alone = { v -> now(v.width, v.height) }
        try {
            Phone.offerWidget(Phone.widget("com.maps", "Traffic")); Phone.wallpaper(); withWidget(); open(); val on = cell(0.5f, 2.5f)
            assertEquals(0, looks); assertEquals(0, glass().size) // nothing happens unless asked for
            fun slide(i: Int, to: Float) { ui.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetProgress))[i].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(to) }; go(900); drawOnGpu() }
            // the picture is examined in the background
            fun until(what: () -> Boolean) { for (i in 1..40) { if (what()) return; Thread.sleep(20); go(400) }; assertTrue(what()) }
            hold(on); press("Background, blur, outline"); until { WidgetPlates.found[5] != null }; assertShows("Off")
            slide(1, 24f); assertEquals(24, layout.blurOf(5).radius)
            assertEquals(255, glass().single().alpha); val mask = windows().firstNotNullOf { it.set.mask }; assertEquals(0, mask.alphaAt(4, mask.height / 2)); assertEquals(255, mask.alphaAt(mask.width / 2, mask.height / 2))
            press("Behind all of it"); glass(); assertTrue(windows().all { it.set.mask == null }); slide(2, 40f); assertEquals(40, layout.blurOf(5).corners)
            press("Behind its background"); press("Done"); assertGone("Behind all of it")
            // with the wallpaper behind it, it is seen without that for a moment to be judged, but only if it has changed
            fun again() { ui.runOnUiThread { WidgetPlates.changed(5) }; go(2500); Thread.sleep(50); go(1500); until { WidgetPlates.bare.isEmpty() } }
            assertTrue(true in bared); bared.clear(); again(); assertTrue(bared.isEmpty()); assertEquals(1, glass().size)
            ui.runOnUiThread { dev.an_dr.theapps.PictureBlur.forget() }; go() // from here on without that
            // the app draws it solid now: no blur to be seen, until its background is made see-through
            alpha = 255; ui.runOnUiThread { WidgetPlates.changed(5) }; go(1500); until { WidgetPlates.found[5]?.through == false }; assertEquals(1, WidgetPlates.found[5]!!.colours.size)
            hold(on); press("Background, blur, outline"); assertShows("Its background is solid", true); press("Make it see-through and readable")
            assertEquals(40, layout.blurOf(5).solid); assertEquals(24, layout.blurOf(5).radius); drawOnGpu()
            // it is see-through now, and only looked at again when it has changed
            fun colour() = (WidgetPlates.found[5]!!.colours.firstOrNull() ?: 0) and 255
            assertTrue(veils > 0); press("Done"); go(1500); bared.clear(); again(); assertTrue(bared.isEmpty())
            back = 60; again(); until { colour() in 58..62 }; assertTrue(true in bared)
            // one that can't draw itself keeps what was found
            WidgetPlates.alone = { null }; bared.clear(); again(); assertTrue(bared.isEmpty()); WidgetPlates.alone = { v -> now(v.width, v.height) }
            assertTrue(colour() in 58..62); hold(on); press("Background, blur, outline")
            slide(0, 15f); assertShows("hard to read", true); slide(0, 100f); assertShows("As it is")
            // a photo has no background colour
            photo = true; ui.runOnUiThread { WidgetPlates.changed(5) }; go(1500); press("Done"); go(1500); until { WidgetPlates.found[5].let { it != null && it.colours.isEmpty() } }
            hold(on); press("Background, blur, outline"); assertShows("No plain background colour", true)
            slide(1, 0f); press("Done"); change { layout = layout.copy(widgetBlurs = layout.widgetBlurs + (99 to dev.an_dr.theapps.data.WidgetBlur(3))).withBlur(5, dev.an_dr.theapps.data.WidgetBlur(9)) }
            assertEquals(setOf(5), layout.widgetBlurs.keys)
        } finally { WidgetPlates.copy = real; WidgetPlates.alone = alone; WidgetPlates.found.clear(); Veil.code = code; Veil.make = make }
    }

    /** The drawing engine of the tests is older than Android 13 and has another name for one function. */
    private fun oldEngine() { Veil.code = Veil.code.replace("content.eval(", "sample(content, ").replace("ground.eval(", "sample(ground, ") }

    @Test fun backgroundsOfWidgetsAreFound() {
        val p = shape(widgetPicture(400, 300, 120))!!; assertTrue(p.through); assertEquals(1, p.colours.size); assertEquals(20f, (p.colours[0] and 255).toFloat(), 3f)
        // see-through as it is, it counts in full; its round corners don't
        assertEquals(255, p.behind.alphaAt(200, 150)); assertEquals(0, p.behind.alphaAt(5, 150)); assertEquals(0, p.behind.alphaAt(13, 13)); assertEquals(255, p.behind.alphaAt(200, 12))
        assertFalse(shape(widgetPicture(400, 300, 255))!!.through); assertNull(shape(widgetPicture(400, 300, 0))) // solid; only something drawn on the wallpaper
        assertNull(shape(widgetPicture(20, 20, 120))); assertNull(shapeOf(100, 100, IntArray(10_000)))
    }

    @Test fun outlinesFollowTheEdge() {
        val mask = shape(drawn(200, 100) { p -> p.color = 0xFF000000.toInt(); drawCircle(50f, 50f, 50f, p); drawRect(120f, 10f, 200f, 90f, p) })!!.behind; val e = edgeOf(mask, 4f)
        assertEquals(0, e.alphaAt(50, 50)); assertTrue(e.alphaAt(50, 2) > 200); assertEquals(0, e.alphaAt(50, 7)); assertEquals(0, e.alphaAt(110, 50))
        assertEquals(255, e.alphaAt(121, 50)); assertEquals(255, e.alphaAt(198, 50)); assertEquals(0, e.alphaAt(190, 50)) // along the edge of the widget too
        // on a slope it is as wide as on a straight side
        val on = (0..49).count { e.alphaAt(it, it) > 127 }; assertTrue("$on", on in 2..4)
    }

    @Test fun iconsWithAShapeOfTheirOwnKeepTheOutline() {
        open(); val a = apps.first()
        fun tile(type: dev.an_dr.theapps.data.PlateType, shape: TileShape?, w: Float) = pictureOf(androidx.compose.ui.geometry.Size(w, 120f), androidx.compose.ui.unit.Density(2f)) {
            appTile(a, shape, config.copy(plateType = type, iconContent = dev.an_dr.theapps.data.IconContent.GLYPH, themedPlateColor = 0xFF0000FF, plateOpacity = 1f, themedOutline = 2f, themedOutlineColor = 0xFFFF0000), a.icon)
        }
        fun red(b: android.graphics.Bitmap) = b.getPixel(b.width / 2, 1).let { android.graphics.Color.red(it) > 200 && android.graphics.Color.blue(it) < 60 }
        assertTrue(red(tile(dev.an_dr.theapps.data.PlateType.FILL_OUTLINE, TileShape.CIRCLE, 120f))); assertTrue(red(tile(dev.an_dr.theapps.data.PlateType.FILL_OUTLINE, null, 300f))) // a wide one has no shape of its own
        assertFalse(red(tile(dev.an_dr.theapps.data.PlateType.FILL, TileShape.CIRCLE, 120f)))
        val empty = tile(dev.an_dr.theapps.data.PlateType.OUTLINE, TileShape.SQUARE, 120f); assertTrue(red(empty)); assertEquals(0, empty.alphaAt(12, 60)) // nothing but the line
    }

    @Test fun appsOpenOutOfTheShapeTheirIconHas() {
        open(); val a = apps.first(); val d = androidx.compose.ui.unit.Density(2f); val red = androidx.compose.ui.graphics.Color.Red
        fun look(t: dev.an_dr.theapps.data.PlateType, i: dev.an_dr.theapps.data.IconContent) = config.copy(plateType = t, iconContent = i, themedOutline = 2f, themedPlateColor = 0xFF0000FF, plateOpacity = 1f)
        for (c in listOf(look(dev.an_dr.theapps.data.PlateType.FILL_OUTLINE, dev.an_dr.theapps.data.IconContent.GLYPH), look(dev.an_dr.theapps.data.PlateType.NONE, dev.an_dr.theapps.data.IconContent.FULL)))
            for ((shape, w) in listOf(null to 400f, TileShape.CIRCLE to 100f, TileShape.SQUARE to 400f)) {
                val from = androidx.compose.ui.geometry.Rect(50f, 300f, 50f + w, 400f); val tile = StartTile.of(a, shape, c, a.icon, from)!!
                fun at(p: Float) = pictureOf(androidx.compose.ui.geometry.Size(500f, 800f), d) { openingSheet(dev.an_dr.theapps.data.AppOpening.GROW, tile.at(from), tile.corner(from), p, red, a.icon, tile = tile) }
                val real = pictureOf(androidx.compose.ui.geometry.Size(500f, 800f), d) { inset(50f, 300f, 450f - w, 400f) { appTile(a, shape, c, a.icon) } }
                // starts as exactly what was there
                val s = at(0f); var off = 0; for (y in 290..410 step 3) for (x in 40..460 step 3) if (kotlin.math.abs(s.alphaAt(x, y) - real.alphaAt(x, y)) > 60 || real.alphaAt(x, y) > 250 && !alike(s.getPixel(x, y), real.getPixel(x, y), 40)) off++
                assertTrue("$shape $w $off", off < 12)
                assertEquals(red.toArgb(), at(1f).getPixel(20, 20)); assertEquals(red.toArgb(), at(0.3f).getPixel(100, 300))
            }
        // a white symbol can be seen on a white sheet too, and stays as it is on a dark one
        val white = pictureOf(androidx.compose.ui.geometry.Size(60f, 60f), d) { drawCircle(androidx.compose.ui.graphics.Color.White) }.asImageBitmap()
        val t = StartTile.of(a, TileShape.CIRCLE, look(dev.an_dr.theapps.data.PlateType.FILL, dev.an_dr.theapps.data.IconContent.GLYPH), white, androidx.compose.ui.geometry.Rect(0f, 0f, 100f, 100f))!!
        assertTrue(t.on(androidx.compose.ui.graphics.Color.White)!!.red < 0.5f); assertEquals(null, t.on(androidx.compose.ui.graphics.Color.Black))
        // one that is simply an icon opens like all others
        assertEquals(null, StartTile.of(a, null, config, a.icon, androidx.compose.ui.geometry.Rect(0f, 0f, 100f, 110f)))
        assertEquals(null, StartTile.of(a, TileShape.CIRCLE, config, null, null))
    }

    @Test fun openFoldersAreBlurredToo() {
        Phone.wallpaper(); val s = dev.an_dr.theapps.data.BuiltInStyles.first { it.id == "glass" }; config = s.folders(config)
        layout = layout.copy(items = layout.items + HomeItem("f", y = 3, folderName = "Trip", folderApps = listOf("com.radio/com.radio.Main", "com.bank/com.bank.Main")))
        open(); val closed = glass().size; touch { click(centre(icon("Folder Trip"))) }; go(1500); val g = glass()
        val card = g.maxByOrNull { it.at.width * it.at.height }!!; assertTrue("$closed ${g.size}", card.at.width > size.width / 2 && card.at.width < size.width && card.alpha == 255)
        change { config = config.copy(folderView = config.folderView!!.copy(blur = 0)) }; assertTrue(glass().none { it.at.width > size.width / 2 })
    }

    @Test fun aTouchIsNotTakenForABackground() {
        val copy = WidgetPlates.copy; val alone = WidgetPlates.alone; WidgetPlates.found.clear(); val seen = mutableListOf<Boolean>(); var back = 20
        // which of the next pictures have the circle of a touch in them, and how far it is
        val circles = ArrayDeque<Float>()
        WidgetPlates.copy = { _, at, done -> done(widgetPicture(at.width(), at.height(), 255, back).also { b ->
            val r = circles.removeFirstOrNull() ?: 0f; seen += r > 0f
            if (r > 0f) android.graphics.Canvas(b).drawCircle(b.width * 0.4f, b.height * 0.6f, b.width * r, android.graphics.Paint().apply { color = android.graphics.Color.rgb(back + 30, back + 30, back + 30) })
        }) }
        WidgetPlates.alone = { v -> widgetPicture(v.width, v.height, 255, back) }
        try {
            Phone.offerWidget(Phone.widget("com.maps", "Traffic")); withWidget(); layout = layout.withBlur(5, dev.an_dr.theapps.data.WidgetBlur(outline = 1f))
            fun look(c: Int) { for (i in 1..60) { if (WidgetPlates.found[5]?.colours?.firstOrNull()?.let { alike(it, android.graphics.Color.rgb(c, c, c), 3) } == true && WidgetPlates.bare.isEmpty()) break; Thread.sleep(20); go(400) }; assertEquals(1, WidgetPlates.found[5]!!.colours.size); assertTrue(alike(WidgetPlates.found[5]!!.colours[0], android.graphics.Color.rgb(c, c, c), 3)) }
            circles += listOf(0.2f, 0.35f); open(); look(20); assertEquals(listOf(true, true), seen.take(2)); assertTrue(seen.size > 3)
            for (i in 1..40) { if (5 in WidgetPlates.edges) break; Thread.sleep(20); go(400) }; assertTrue(5 in WidgetPlates.edges)
            // it starts just when the widget is shown as it is
            seen.clear(); back = 90; circles += listOf(0f, 0f, 0.3f, 0.45f); ui.runOnUiThread { WidgetPlates.changed(5) }; look(90); assertTrue(seen.size >= 8)
            // one that never rests is taken as it is in the end
            seen.clear(); back = 150; repeat(200) { circles += if (it % 2 == 0) 0f else 0.1f }; ui.runOnUiThread { WidgetPlates.changed(5) }; look(150)
        } finally { WidgetPlates.copy = copy; WidgetPlates.alone = alone; WidgetPlates.found.clear(); WidgetPlates.edges.clear() }
    }

    @Test fun anotherSizeKeepsTheCorners() {
        val copy = WidgetPlates.copy; val alone = WidgetPlates.alone; WidgetPlates.found.clear(); var looks = 0
        WidgetPlates.copy = { _, at, done -> looks++; done(widgetPicture(at.width(), at.height(), 255, 20)) }; WidgetPlates.alone = { v -> widgetPicture(v.width, v.height, 255, 20) }
        try {
            Phone.offerWidget(Phone.widget("com.maps", "Traffic")); withWidget(); layout = layout.withBlur(5, dev.an_dr.theapps.data.WidgetBlur(outline = 1f)); open()
            fun rest() { for (i in 1..60) { if (WidgetPlates.found[5] != null && 5 !in WidgetPlates.rough && WidgetPlates.bare.isEmpty()) break; Thread.sleep(20); go(400) }; assertFalse(5 in WidgetPlates.rough) }
            fun resize(w: Int) = ui.runOnUiThread { layout = layout.copy(items = layout.items.map { if (it.widgetId == 5) it.copy(w = w) else it }) }
            rest(); go(4000); val first = WidgetPlates.found[5]!!; val w0 = layout.items.first { it.widgetId == 5 }.w
            // at once: as wide as the widget is now, with the corners it had
            resize(w0 - 1); go(100); val small = WidgetPlates.found[5]!!; assertTrue(small.outline.width < first.outline.width); assertTrue(5 in WidgetPlates.rough)
            fun corner(s: WidgetShape) = (0 until 60).first { s.outline.alphaAt(it, it) > 127 }
            assertEquals(corner(first).toFloat(), corner(small).toFloat(), 1f)
            // looked at soon, without the app changing it; and back again without looking
            rest(); go(4000); looks = 0; resize(w0); go(100); assertTrue(first === WidgetPlates.found[5]); go(4000); assertEquals(0, looks)
        } finally { WidgetPlates.copy = copy; WidgetPlates.alone = alone; WidgetPlates.found.clear(); WidgetPlates.edges.clear() }
    }

    @Test fun theSheetOfAnOpeningAppIsNotTakenForABackground() {
        val copy = WidgetPlates.copy; val alone = WidgetPlates.alone; WidgetPlates.found.clear(); var looks = 0; var sheets = 0; var back = 20
        WidgetPlates.copy = { _, at, done -> looks++; done(widgetPicture(at.width(), at.height(), 255, back).also { if (sheets-- > 0) it.eraseColor(android.graphics.Color.rgb(back, back, back)) }) }
        WidgetPlates.alone = { v -> widgetPicture(v.width, v.height, 255, back) }
        try {
            Phone.offerWidget(Phone.widget("com.maps", "Traffic")); withWidget(); layout = layout.withBlur(5, dev.an_dr.theapps.data.WidgetBlur(outline = 1f))
            fun look(c: Int) {
                for (i in 1..60) { if (WidgetPlates.found[5]?.colours?.firstOrNull()?.let { alike(it, android.graphics.Color.rgb(c, c, c), 3) } == true && WidgetPlates.bare.isEmpty()) break; Thread.sleep(20); go(400) }
                val o = WidgetPlates.found[5]!!.outline; assertEquals(0, o.alphaAt(3, o.height / 2)); assertEquals(255, o.alphaAt(o.width / 2, o.height / 2))
            }
            sheets = 4; open(); look(20); assertTrue(looks >= 6)
            // nor is it looked at while another app is in front
            ui.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED); go(1500); looks = 0; back = 90; ui.runOnUiThread { WidgetPlates.changed(5) }; go(4000); assertEquals(0, looks)
            ui.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED); look(90); assertTrue(looks > 0)
        } finally { WidgetPlates.copy = copy; WidgetPlates.alone = alone; WidgetPlates.found.clear(); WidgetPlates.edges.clear() }
    }

    @Test fun otherAppsWidgetsCanFollowTheStyle() {
        val s = dev.an_dr.theapps.data.BuiltInStyles.first { it.id == "glass" }; val own = dev.an_dr.theapps.data.WidgetBlur(radius = 5, solid = 70)
        assertEquals(own, own.with(s)); own.copy(styled = true).with(s).run { assertEquals(24, radius); assertEquals(16, solid); assertEquals(0.6f, outline, 0f) }
        assertEquals(0, own.copy(styled = true).with(s.copy(opacity = 1f)).radius)
        val copy = WidgetPlates.copy; val alone = WidgetPlates.alone; WidgetPlates.copy = { _, at, done -> done(widgetPicture(at.width(), at.height(), 255)) }; WidgetPlates.alone = { v -> widgetPicture(v.width, v.height, 255) }
        try {
            Phone.offerWidget(Phone.widget("com.maps", "Traffic")); withWidget(); dev.an_dr.theapps.data.StyleStore.set(Phone.ctx, dev.an_dr.theapps.data.StyleStore.book.let { it.copy(uses = it.uses + (dev.an_dr.theapps.data.StyleUse.HOME_WIDGETS to "glass")) }); open()
            hold(cell(0.5f, 2.5f)); press("Background, blur, outline"); assertShows("“Glass”", true); press("As in my style"); assertTrue(layout.blurOf(5).styled)
            for (i in 1..40) { if (5 in WidgetPlates.edges) break; Thread.sleep(20); go(400) }; assertTrue(5 in WidgetPlates.edges); assertShows("Its colours and text stay its own", true)
            press("As in my style"); assertShows("Its background is solid", true); press("Done"); go(1500); assertFalse(5 in WidgetPlates.edges)
            // around all of it
            change { layout = layout.withBlur(5, dev.an_dr.theapps.data.WidgetBlur(area = dev.an_dr.theapps.data.BlurArea.ALL, outline = 1f)) }; go(); assertFalse(5 in WidgetPlates.edges)
        } finally { WidgetPlates.copy = copy; WidgetPlates.alone = alone; WidgetPlates.found.clear(); WidgetPlates.edges.clear() }
    }

    @Test fun backgroundsCanHaveAnyShapeAndSeveralColours() {
        val dark = 0xFF2F2F33.toInt(); val light = 0xFFBDBDBD.toInt()
        // a circle with a light card on it, and light text of the colour of that card
        val round = shape(drawn(520, 520) { p ->
            p.color = dark; drawCircle(260f, 260f, 250f, p); p.color = light; drawRoundRect(330f, 30f, 495f, 195f, 45f, 45f, p); p.textSize = 60f; drawText("Praha", 100f, 300f, p); p.color = dark; drawText("7", 400f, 130f, p)
        })!!
        assertEquals(0, round.behind.alphaAt(40, 40)); assertEquals(255, round.behind.alphaAt(260, 20)); assertEquals(255, round.behind.alphaAt(488, 80)) // the card sticks out of the circle
        assertEquals(2, round.colours.size); assertTrue(alike(round.colours[0], dark, 3) && alike(round.colours[1], light, 3))
        fun ground(x: Int, y: Int) = round.ground!!.getPixel(x / round.cell, y / round.cell)
        assertTrue(alike(ground(410, 180), light, 3)); assertTrue(alike(ground(410, 115), light, 3)) // under the 7 too
        for (x in 100..260 step 5) assertTrue("$x", alike(ground(x, 280), dark, 3)) // not mistaken for the card
        // separate parts, with text between them that stands right on the wallpaper
        val parts = shape(drawn(520, 540) { p ->
            p.color = 0x90202020.toInt(); drawRoundRect(0f, 0f, 520f, 250f, 125f, 125f, p); drawCircle(125f, 415f, 125f, p); p.color = 0xFFFFFFFF.toInt(); p.textSize = 40f; drawText("7", 380f, 420f, p)
        })!!
        assertTrue(parts.through); assertEquals(255, parts.behind.alphaAt(260, 100)); assertEquals(255, parts.behind.alphaAt(125, 415)); assertEquals(0, parts.behind.alphaAt(260, 300))
        assertEquals(0, (370..420).maxOf { x -> (380..430).maxOf { parts.behind.alphaAt(x, it) } }); assertEquals(255, (370..420).maxOf { x -> (380..430).maxOf { parts.outline.alphaAt(x, it) } })
        assertEquals(2, Veil.readable(round.colours, listOf(Color.White)).let { if (it == Veil.readable(dark, listOf(Color.White))) 2 else 0 }); assertNull(Veil.readable(emptyList<Int>(), emptyList()))
    }

    @Test fun howSeeThroughAWidgetCanBe() {
        val white = Color.White; val black = Color.Black; val dark = 0xFF1C1C1C.toInt(); val light = 0xFFF2F2F2.toInt()
        assertEquals(40, Veil.readable(dark, emptyList())); assertEquals(40, Veil.readable(dark, listOf(black, Color(0xFF0B4545))))
        val onWhite = Veil.readable(dark, listOf(black, white)); assertTrue("$onWhite", onWhite in 60..75) // the worst colour counts
        assertEquals(40, Veil.readable(light, listOf(white))); val onBlack = Veil.readable(light, listOf(black)); assertTrue("$onBlack", onBlack in 45..75)
        val s = shape(widgetPicture(400, 300, 255))!!; assertNull(Veil.of(s, 1f)); assertNull(Veil.of(null, 0.5f)); val code = Veil.code; oldEngine(); try { assertNotNull(Veil.shader(s, 0.5f)) } finally { Veil.code = code } // throws if the shader has a mistake
    }

    /** An animation that ends before it has arrived makes everything jump into place at the very end. */
    @Test fun movementsComeToRestWithoutAJump() {
        layout = layout.copy(items = (0..2).map { item("Maps", 0, page = it).copy(id = "p$it") }); open(); val low = Offset(size.width * 0.9f, size.height * 0.75f)
        val page = { ui.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.HorizontalScrollAxisRange))[0].fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.HorizontalScrollAxisRange].value() }
        fun steps(what: () -> Float): List<Float> {
            val all = mutableListOf(what()); repeat(120) { ui.mainClock.advanceTimeByFrame(); Phone.pass(16); ui.runOnUiThread { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }; all += what() }
            return all.zipWithNext { a, b -> b - a }.dropLastWhile { it == 0f }
        }
        for ((name, by) in listOf("slow" to 60L, "fast" to 8L, "nearly there" to 20L)) {
            val way = if (name == "nearly there") size.width * 0.85f else size.width * 0.5f
            screen().performTouchInput { down(low); for (i in 1..10) moveBy(Offset(-way / 10, 0f), by); up() }
            val s = steps(page).map { it * size.width }; System.err.println("PERF $name $s"); assertEquals("$name $s", 0f, page() % 1f)
            assertTrue("$name $s", s.isNotEmpty() && abs(s.last()) < 2f && s.none { it < -0.01f }) // never back again either
            ui.mainClock.autoAdvance = false; drag(Offset(size.width * 0.1f, low.y), Offset(size.width * 0.8f, 0f)); drag(Offset(size.width * 0.1f, low.y), Offset(size.width * 0.8f, 0f)); assertEquals(0f, page())
        }
        ui.runOnUiThread { slide.settle(true) }; val up = steps { slide.shown }.map { it * slide.travel }
        assertTrue("drawer $up", up.isNotEmpty() && abs(up.last()) < 2f && slide.shown == 1f)
    }

    @Test fun marginsUnderTheStatusBarInLandscape() {
        assertEquals(12f to 12f, marginsTurned(400f, 12f, 0f, 300f)); assertEquals(38f to 38f, marginsTurned(400f, 12f, 38f, 300f))
        assertEquals(38f to 12f, marginsTurned(400f, 12f, 38f, 350f)); assertEquals(38f to 4f, marginsTurned(400f, 12f, 38f, 390f)) // the dock comes first
    }

    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun nothingIsUnderTheStatusBarInLandscape() {
        for (rotation in listOf(1, 3)) {
            // the ones along the long edge of the phone that is up now
            Phone.turn(rotation); layout = layout.copy(items = listOf(item("Maps", if (rotation == 1) layout.cols - 1 else 0), item("Notes", if (rotation == 1) 0 else layout.cols - 1), item("Clock", if (rotation == 1) layout.dockSlots - 1 else 0, page = HomeLayout.DOCK)))
            if (rotation == 1) open() else change {}
            ui.runOnUiThread { ui.activity.findViewById<android.view.View>(android.R.id.content).dispatchApplyWindowInsets(android.view.WindowInsets.Builder().setInsets(android.view.WindowInsets.Type.statusBars(), android.graphics.Insets.of(0, 76, 0, 0)).build()) }; go(900)
            fun at(n: String) = ui.runOnUiThread<dev.an_dr.theapps.Landing?> { icons.closing(android.content.ComponentName("com.${n.lowercase()}", "com.${n.lowercase()}.Main"), android.os.Process.myUserHandle()) }!!.at.also { change { icons.landed() } }
            assertTrue("$rotation ${at("Maps")} ${at("Clock")}", at("Maps").top >= 74f && at("Clock").top >= 74f); assertEquals(at("Clock").top, at("Maps").top, 2f); assertTrue(at("Notes").bottom < size.height)
        }
    }

    /** Tests draw into pictures; this draws the way a phone does. */
    private fun drawOnGpu() = ui.runOnUiThread {
        val v = ui.activity.window.decorView; val node = android.graphics.RenderNode("test").apply { setPosition(0, 0, v.width, v.height) }
        v.draw(node.beginRecording()); node.endRecording()
    }

    @Test fun ownWidgetsAreAddedSetUpAndRemoved() {
        dev.an_dr.theapps.data.StyleStore.set(Phone.ctx, dev.an_dr.theapps.data.StyleBook(uses = dev.an_dr.theapps.data.StyleUse.entries.associateWith { "glass" }))
        open(); val free = Offset(size.width * 0.4f, size.height * 0.6f); hold(free); press("Add widget"); go(); pressInDialog("Clock"); go()
        val w = layout.items.last(); assertTrue(w.widgetId < 0); assertEquals(4 to 2, w.w to w.h); assertShows("Thursday, 14 May")
        val at = centre(text("Thursday, 14 May")); carry(at, at + Offset(0f, 300f)); assertTrue(layout[w.id]!!.y > w.y)
        hold(centre(text("Thursday, 14 May"))); press("Stack another widget"); go(); typeInDialog("note"); go(); pressInDialog("Note"); go(); assertEquals(2, layout[w.id]!!.stack.size); tapIcon("Back"); go()
        val note = layout[w.id]!!; hold(at + Offset(0f, 300f)); press("Set up and style"); go(); tapIcon("Back"); go(); hold(at + Offset(0f, 300f)); press("Remove widget"); assertTrue(layout[w.id]!!.stack.isEmpty() && note.widgetId != layout[w.id]!!.widgetId)
        slide.search(); go(900); assertTrue(slide.open); assertEquals(1, slide.searches)
    }

    @Test fun shortcutsBehaveLikeApps() {
        val site = Phone.entry("Maps").copy(activityName = "#site", label = "Site", badge = Phone.entry("Maps").icon)
        apps = apps + site; layout = layout.copy(items = layout.items + HomeItem("s", x = 2, y = 2, appKey = "com.maps/#site") + HomeItem("gone", x = 3, y = 3, appKey = "com.maps/#gone")); open()
        touch { click(centre(icon("Site"))) }; assertEquals("Site", launched.single()); assertTrue(showsIcon("App")) // not replaced by the app itself
        change { returns++ }; go(900); hold(centre(icon("Site"))); assertShows("Remove from home screen"); assertGone("Uninstall"); press("Remove from home screen"); assertNull(layout["s"])
    }

    @Test fun everySideResizes() {
        layout = layout.copy(items = layout.items + item("Bank", 1, 3)); open()
        val b = { icon("Bank").fetchSemanticsNode().boundsInRoot }; val first = b(); val dx = first.width; val dy = first.height
        Phone.install("com.bank", "Bank"); hold(first.center); press("Resize")
        fun pull(from: Offset, by: Offset) { screen().performTouchInput { down(from); glide(from, from + by); up() }; go() }
        fun now() = layout["Bank"]!!.let { listOf(it.x, it.y, it.w, it.h) }
        pull(b().centerLeft, Offset(-dx, 0f)); assertEquals(listOf(0, 3, 2, 1), now())
        pull(b().topCenter, Offset(0f, -dy)); assertEquals(listOf(0, 2, 2, 2), now())
        pull(b().centerRight, Offset(dx, 0f)); assertEquals(listOf(0, 2, 3, 2), now())
        pull(b().bottomCenter, Offset(0f, dy)); assertEquals(listOf(0, 2, 3, 3), now())
        pull(b().centerLeft + Offset(30f, 0f), Offset(dx * 9, 0f)); assertEquals(listOf(2, 2, 1, 3), now()) // at least one cell
        pull(b().topRight, Offset(dx, dy)); assertEquals(listOf(2, 3, 2, 2), now()) // a corner moves both
    }

    @Test fun menuAddsTheAppsWidgets() {
        Phone.install("com.maps", "Maps"); Phone.offerWidget(Phone.widget("com.maps", "Traffic")); open()
        hold(centre(icon("Maps"))); press("Add widget to home screen"); assertShows("Tap a widget to add it to the home screen"); press("Traffic")
        assertEquals("com.maps", widget!!.first.provider.packageName); assertNull(stackedOn); assertGone("Traffic")
        Phone.placeWidget(9, Phone.widget("com.maps", "W")); change { layout = layout.copy(items = layout.items + HomeItem("w9", page = 1, w = 2, h = 2, widgetId = 9)) }; go(900)
        assertTrue("${centre(icon("Maps"))}", centre(icon("Maps")).x <= 0) // turned to the page the new one is on
    }

    @Test fun foldersFormAndComeApart() {
        fun k(n: String) = "com.${n.lowercase()}/com.${n.lowercase()}.Main"
        open(); carry(centre(icon("Maps")), centre(icon("Notes"))); go(900)
        carry(centre(icon("Clock")), centre(icon("Folder "))); go(900); assertEquals(3, layout["Notes"]!!.folderApps.size)
        change { layout = layout.replace(layout["Notes"]!!.copy(w = 2, h = 2)) }
        change { layout = layout.takeOut("Notes", k("Clock"), "c") }; go(900)
        hold(centre(icon("Folder "))); press("Open folder")
        icon("Maps").performTouchInput { down(center); advanceEventTime(700); move(); up() }; go(1500)
        assertEquals(k("Notes"), layout["Notes"]!!.appKey); assertTrue(layout.items.any { it.appKey == k("Maps") }); assertFalse(hasField())
        config = config.copy(folderView = dev.an_dr.theapps.data.FolderView(opacity = 0.5f)); change { layout = layout.merge(layout.items.first { it.appKey == k("Maps") }.id, "Notes")!! }; go(900)
        hold(centre(icon("Folder "))); press("Open folder"); assertTrue(hasField()); back(); assertFalse(hasField())
    }

    @Test fun widgetOnTheHomeScreenKeepsSwipes() { withWidget(); open(); drag(cell(0.5f, 2.5f), Offset(0f, -900f)); assertTrue(slide.open) }

    @Test fun appsDraggedOutOfTheDrawerLand() {
        open()
        fun state(p: HomeDrag.Phase, at: Offset) { change { HomeDrag.state = HomeDrag.State("com.radio/com.radio.Main", at, p) } }
        val to = Offset(size.width / 2, size.height / 2)
        state(HomeDrag.Phase.MOVING, to - Offset(0f, 50f)); state(HomeDrag.Phase.MOVING, to); state(HomeDrag.Phase.DROPPED, to)
        assertTrue(layout.items.any { it.appKey.startsWith("com.radio") })
        state(HomeDrag.Phase.MOVING, to); assertShows("Cancel"); state(HomeDrag.Phase.CANCELLED, to); assertEquals(4, layout.items.size)
    }

    @Test fun emptyHomeExplainsItselfAndWorksWithoutAnimation() {
        layout = HomeLayout(); config = config.copy(inAppAnimations = false, showAppNames = false); open()
        assertShows("Swipe up for your apps", true)
        change { layout = HomeLayout(items = listOf(item("Maps", 0))) }; touch { click(centre(icon("Maps"))) }; change { returns++ }; assertEquals(1, launched.size)
    }
}

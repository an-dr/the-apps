package com.quickdrawer.app.ui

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
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import com.quickdrawer.app.DrawerSlide
import com.quickdrawer.app.HomeDrag
import com.quickdrawer.app.Phone
import com.quickdrawer.app.ScreenTest
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.HomeItem
import com.quickdrawer.app.data.HomeLayout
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
    private val launched = mutableListOf<String>()
    private var notifications = 0
    private var widget: Pair<AppWidgetProviderInfo, Int>? = null

    private fun open() {
        ui.setContent {
            val scope = rememberCoroutineScope()
            SideEffect { slide.scope = scope }
            HomeScreen(
                apps, config, layout, { layout = it }, homePresses, returns, slide, 40f,
                { a, _ -> launched += a.label }, { notifications++ }, { i, p -> widget = i to p }
            )
        }
        settle(800)
        // the drag loop runs on every frame, so "wait until nothing moves" would never end: step the clock by hand
        ui.mainClock.autoAdvance = false
    }

    /** Changes something from outside, as the activity would. */
    private fun change(f: () -> Unit) { ui.runOnUiThread { f(); androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }; go() }
    private fun screen() = ui.onAllNodes(isRoot())[0]
    private val size get() = screen().fetchSemanticsNode().boundsInRoot
    private fun go(ms: Long = 700) { var t = 0L; while (t < ms) { ui.mainClock.advanceTimeBy(50); Phone.pass(50); t += 50 } }
    private fun touch(f: TouchInjectionScope.() -> Unit) { screen().performTouchInput(f); go() }
    private fun cellW() = centre(icon("Notes")).x - centre(icon("Maps")).x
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
        hold(centre(icon("Folder Trip"))); println("DBG folder ${layout.items} roots ${ui.onAllNodes(isRoot()).fetchSemanticsNodes().map { it.boundsInRoot }} at ${centre(icon("Folder Trip"))}"); assertShows("Open folder"); topText("Open folder").performTouchInput { click() }; go(900)
        icon("Maps").performTouchInput { down(center); advanceEventTime(700); move(); up() }; go(900)
        assertTrue(layout.items.none { it.isFolder })
    }

    @Test fun folderLaunchesAndIsRemoved() {
        layout = layout.copy(items = listOf(HomeItem("f", folderName = "Trip", folderApps = listOf("com.maps/com.maps.Main", "com.notes/com.notes.Main")))); open()
        touch { click(centre(icon("Folder Trip"))) }; icon("Notes").performTouchInput { click() }; go(); assertEquals(listOf("Notes"), launched)
        hold(centre(icon("Folder Trip"))); topText("Remove from home screen").performTouchInput { click() }; go(); assertTrue(layout.items.isEmpty())
    }

    @Test fun dragToTheTopRemoves() { open(); carry(centre(icon("Maps")), Offset(size.width / 2, 10f)); assertNull(layout["Maps"]) }

    @Test fun dragToTheDock() { open(); val dock = centre(icon("Clock")); carry(centre(icon("Maps")), dock + Offset(size.width * 0.4f, 0f)); assertEquals(HomeLayout.DOCK, layout["Maps"]!!.page) }

    @Test fun restingAtTheEdgeOpensANewPage() { open(); carry(centre(icon("Maps")), Offset(size.width - 6f, size.height / 2), rest = 1600); assertEquals(1, layout["Maps"]!!.page) }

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
        hold(free); topText("Home settings").performTouchInput { click() }; go(); assertShows("Lock layout"); topText("Done").performTouchInput { click() }; go()
        hold(free); topText("Add widget").performTouchInput { click() }; go()
        waitFor("listed") { go(50); shows("1") }; topText("Maps").performTouchInput { click() }; go(); topText("Traffic").performTouchInput { click() }; go()
        assertEquals(0, widget!!.second)
    }

    private fun withWidget() {
        Phone.install("com.maps", "Maps"); Phone.placeWidget(5, Phone.widget("com.maps", "Traffic", setup = true))
        layout = layout.copy(items = layout.items + HomeItem("w", y = 2, w = 2, h = 2, widgetId = 5))
    }
    /** Middle of cell (x, y). */
    private fun cell(x: Float, y: Float): Offset { val a = centre(icon("Maps")); val dx = cellW(); val dy = rowH; return Offset(a.x + x * dx, a.y + y * dy) }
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

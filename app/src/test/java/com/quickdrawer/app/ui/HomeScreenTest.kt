package com.quickdrawer.app.ui

import com.quickdrawer.app.LAND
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
import com.quickdrawer.app.DrawerSlide
import com.quickdrawer.app.HomeDrag
import com.quickdrawer.app.Phone
import com.quickdrawer.app.ScreenTest
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.HomeItem
import com.quickdrawer.app.data.HomeLayout
import com.quickdrawer.app.data.TileShape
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
                apps, config, layout, { layout = it }, homePresses, returns, slide,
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
        for (p in com.quickdrawer.app.data.PlateType.entries) change { config = config.copy(plateType = p) }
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
        config = config.copy(iconShape = com.quickdrawer.app.data.IconShape.CIRCLE)
        fun one(n: String, x: Int, y: Int, w: Int = 1, h: Int = 1) = HomeItem(n, x = x, y = y, w = w, h = h, appKey = "com.${n.lowercase()}/com.${n.lowercase()}.Main")
        layout = layout.copy(items = listOf(one("Maps", 0, 0), one("Clock", 1, 0, w = 2), one("Notes", 0, 1, h = 2), one("Radio", 2, 1), one("Bank", 1, 2)))
        open(); fun at(n: String) = ui.runOnUiThread<com.quickdrawer.app.Landing?> { icons.closing(android.content.ComponentName("com.${n.lowercase()}", "com.${n.lowercase()}.Main"), android.os.Process.myUserHandle()) }!!.at.also { change { icons.landed() } }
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
        fun at(n: String, widget: Int? = null) = ui.runOnUiThread<com.quickdrawer.app.Landing?> { icons.closing(android.content.ComponentName("com.${n.lowercase()}", "com.${n.lowercase()}.Main"), android.os.Process.myUserHandle(), widget) }!!.at.also { change { icons.landed() } }
        for ((cols, slots) in listOf(4 to 5, 4 to 4, 3 to 5, 5 to 4, 3 to 6)) {
            change { set(cols, slots) }; go(900); val w = at("Maps", 5); val left = at("Notes").left; val right = at("Radio").right
            for ((a, b) in listOf(at("Maps").left to left, at("Clock").right to right, w.left to left, w.right to right)) assertEquals("$cols over $slots", b, a, 2f)
            assertTrue(left > 0 && right < size.width)
        }
        assertEquals(40f, marginLikeDock(1000f, 6, 30f, 3, 153.33333f), 0.1f) // icons need their room
    }

    @Test fun closingAppsFindTheirIcon() {
        val me = android.os.Process.myUserHandle()
        fun at(n: String, user: android.os.UserHandle = me) = icons.closing(android.content.ComponentName("com.${n.lowercase()}", "com.${n.lowercase()}.Main"), user)?.also { assertTrue(it.picture.width > 0) }?.at?.center
        fun near(a: Offset?, b: Offset) = assertTrue("$a $b", a != null && (a - b).getDistance() < 30f)
        layout = layout.copy(items = layout.items + item("Bank", 1, page = 1) + HomeItem("f", x = 2, y = 2, w = 2, h = 2, folderName = "Trip", folderApps = listOf("com.radio/com.radio.Main", "com.notes/com.notes.Main")))
        open(); near(at("Maps"), centre(icon("Maps"))); near(at("Clock"), centre(icon("Clock")))
        assertNull(at("Bank")); assertNull(at("Maps", Phone.workUser)); assertNull(at("Nothing"))
        near(at("Notes"), centre(icon("Notes"))) // on its own, rather than the one in the folder
        assertTrue(icon("Folder Trip").fetchSemanticsNode().boundsInRoot.contains(at("Radio")!!))
        touch { click(centre(icon("Maps"))) }; assertEquals("Maps", launched.last()); at("Maps"); change { returns++ }; change { icons.landed() }; go(900); near(at("Maps"), centre(icon("Maps")))
        for (b in com.quickdrawer.app.data.LaunchBackdrop.entries) { config = config.copy(launchBackdrop = b); touch { click(centre(icon("Maps"))) }; change { returns++ }; go(1500) }
        assertEquals(4, launched.size)
    }

    @Test fun closingAppsAimForTheIconAtRest() {
        fun at(n: String) = icons.closing(android.content.ComponentName("com.${n.lowercase()}", "com.${n.lowercase()}.Main"), android.os.Process.myUserHandle())!!.at
        layout = layout.copy(items = layout.items + HomeItem("f", y = 4, w = 2, h = 2, folderName = "Trip", folderApps = listOf("com.radio/com.radio.Main", "com.bank/com.bank.Main")))
        open(); val all = listOf("Maps", "Clock", "Radio"); val rest = all.associateWith(::at); change { icons.landed() }
        for (b in com.quickdrawer.app.data.LaunchBackdrop.entries) {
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
        for (s in com.quickdrawer.app.data.PageTransition.entries) {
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
                    HomeScreen(apps, config, layout, { layout = it }, homePresses, returns, slide, { a, _ -> launched += a.label }, {}, {}, { _, _, _ -> }, icons)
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

    @Test fun wallpaperIsBlurredBehindSeeThroughIcons() {
        config = config.copy(plateType = com.quickdrawer.app.data.PlateType.FILL, plateOpacity = 0.4f)
        layout = layout.copy(iconBlur = 20, items = layout.items + HomeItem("f", y = 3, folderName = "Trip", folderApps = listOf("com.radio/com.radio.Main", "com.bank/com.bank.Main")) + HomeItem("t", x = 2, y = 3, w = 2, h = 1, appKey = "com.bank/com.bank.Main") + HomeItem("g", y = 4, w = 2, h = 2, folderName = "Large", folderApps = listOf("com.radio/com.radio.Main", "com.bank/com.bank.Main")))
        val made = mutableListOf<android.graphics.drawable.Drawable>(); val real = Frost.call
        Frost.call = { on, name, args -> real(on, name, args).also { if (name == "createBackgroundBlurDrawable") made += it as android.graphics.drawable.Drawable } }
        open(); drawOnGpu(); assertEquals(6, made.size); assertTrue(made.all { it.isVisible && !it.bounds.isEmpty })
        fun strength(d: android.graphics.drawable.Drawable) = org.robolectric.util.ReflectionHelpers.getField<Float>(d, "mAlpha")
        assertTrue(made.all { strength(it) == 1f }); ui.runOnUiThread { slide.settle(true) }; go(900); assertTrue(made.all { strength(it) == 0f }) // gone under the drawer
        ui.runOnUiThread { slide.settle(false) }; go(900); assertTrue(made.all { strength(it) == 1f })
        change { config = config.copy(plateOpacity = 1f) }; assertTrue(made.none { it.isVisible }) // nothing to see through any more
        // where Android has no such thing, everything works without
        Frost.call = { _, _, _ -> throw NoSuchMethodException() }; val had = made.size; change { config = config.copy(plateOpacity = 0.4f) }; drawOnGpu(); assertEquals(had, made.size); touch { click(centre(icon("Maps"))) }; assertEquals("Maps", launched.last())
    }

    /** Like Android's: while it is fully faded, drawing it does nothing, and what was drawn stays until it is drawn anew. */
    class Region : android.graphics.drawable.Drawable() {
        var strength = 255; var inPicture = false; var sent = 0
        @JvmField val mRect = android.graphics.Rect(0, 0, 9, 9) // the name it has in Android
        override fun draw(canvas: android.graphics.Canvas) { inPicture = strength > 0 && isVisible }
        override fun setAlpha(alpha: Int) { if (alpha != strength) sent++; strength = alpha }
        // like the real one, it doesn't override getAlpha, which says 255 whatever was set
        override fun setColorFilter(f: android.graphics.ColorFilter?) = Unit
        @Deprecated("") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
        fun setCornerRadius(r: Float) = Unit
        fun setBlurRadius(r: Int) = Unit
        var cutOff = false
        @Suppress("UNUSED_PARAMETER") fun setCornerRadius(a: Float, b: Float, c: Float, d: Float) { cutOff = a != b }
        val seen get() = strength > 0 && inPicture
    }

    @Test fun blurIsBackAfterAnAppClosed() {
        config = config.copy(plateType = com.quickdrawer.app.data.PlateType.FILL, plateOpacity = 0.4f); layout = layout.copy(iconBlur = 20)
        val made = mutableListOf<Region>(); val real = Frost.call
        Frost.call = { on, name, args -> if (name == "createBackgroundBlurDrawable") Region().also { made += it } else real(on, name, args) }
        open(); drawOnGpu(); assertTrue(made.isNotEmpty() && made.all { it.seen })
        // redrawn while the icon is on its way, or while the drawer is over it
        ui.runOnUiThread { icons.closing(android.content.ComponentName("com.maps", "com.maps.Main"), android.os.Process.myUserHandle()) }; go(100)
        change { config = config.copy(iconSize = config.iconSize + 4) }; go(300); drawOnGpu(); assertEquals(1, made.count { !it.seen })
        // it lands without, then the blur fades in
        ui.runOnUiThread { icons.landed() }; go(32); val soon = made.minOf { it.strength }; assertTrue("$soon", soon < 80)
        go(110); val later = made.minOf { it.strength }; assertTrue("$later", later in soon + 1..254)
        go(400); drawOnGpu(); assertTrue("after closing", made.all { it.seen && it.strength == 255 })
        ui.runOnUiThread { slide.settle(true) }; go(900); change { config = config.copy(iconSize = config.iconSize - 4) }; go(300); drawOnGpu(); assertTrue(made.none { it.seen })
        ui.runOnUiThread { slide.settle(false) }; go(900); drawOnGpu(); assertTrue("after the drawer", made.all { it.seen })
    }

    private fun regions(): List<Region> {
        val made = mutableListOf<Region>(); val real = Frost.call
        Frost.call = { on, name, args -> if (name == "createBackgroundBlurDrawable") Region().also { made += it } else real(on, name, args) }
        return made
    }

    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun pagesEndAtTheDock() {
        for (rotation in listOf(1, 3)) {
            Phone.turn(rotation); config = config.copy(plateType = com.quickdrawer.app.data.PlateType.FILL, plateOpacity = 0.4f)
            layout = layout.copy(iconBlur = 20, items = (0..2).flatMap { y -> listOf(item("Maps", 1, y).copy(id = "a$y"), item("Bank", 1, y, page = 1).copy(id = "b$y")) })
            if (rotation == 1) { made = regions(); open() } else change {}
            var cut = 0; val from = Offset(size.width * 0.6f, size.height / 2)
            screen().performTouchInput { down(from) }
            for (i in 1..12) { screen().performTouchInput { moveTo(from - Offset(i * 60f, 0f)) }; settle(50); drawOnGpu(); cut += made.count { it.cutOff } }
            val seen = made.map { it.bounds.toShortString() + it.strength + it.inPicture }
            screen().performTouchInput { up() }; go(900); assertTrue("$rotation $seen", cut > 0); drag(from, Offset(700f, 0f))
        }
    }
    private var made: List<Region> = emptyList()

    @Test fun onlyTheFrontOfAStackIsInSight() {
        com.quickdrawer.app.data.StyleStore.set(Phone.ctx, com.quickdrawer.app.data.StyleBook(uses = com.quickdrawer.app.data.StyleUse.entries.associateWith { "glass" }))
        val ids = listOf(com.quickdrawer.app.data.OwnKind.DATE, com.quickdrawer.app.data.OwnKind.BATTERY, com.quickdrawer.app.data.OwnKind.CLOCK).map { com.quickdrawer.app.data.StyleStore.add(Phone.ctx, it) }
        layout = layout.copy(items = listOf(HomeItem("w", y = 1, w = 4, h = 2, widgetId = ids[0], stack = ids))); val all = regions(); open(); drawOnGpu()
        assertEquals(1, all.count { it.inPicture })
        val on = Offset(size.width / 2, size.height * 0.35f); screen().performTouchInput { down(on); glide(on, on - Offset(300f, 0f)) }; settle(50); drawOnGpu()
        val two = all.filter { it.inPicture }; assertEquals(2, two.size); val w = two.maxOf { it.bounds.width() } + two.minOf { it.bounds.width() }
        assertTrue("$w", w < size.width); screen().performTouchInput { up() }; go(900); assertEquals(ids[1], layout["w"]!!.widgetId)
    }

    /** More than ten blurred things on the screen, and Android drops all of them. */
    @Test fun neverMoreBlurThanAndroidAllows() {
        fun icons(page: Int, n: Int) = List(n) { HomeItem("$page-$it", page, it % 4, it / 4, appKey = "a") }
        fun widgets(page: Int, n: Int) = List(n) { HomeItem("w$page-$it", page, 0, it, widgetId = 5 + it) }
        fun share(vararg i: List<HomeItem>) = BlurShare.of(i.toList().flatten(), { true })
        share(icons(HomeLayout.DOCK, 5), icons(0, 2)).run { assertEquals(7, ids.size); assertNull(without); assertTrue(twoPages) }
        share(icons(HomeLayout.DOCK, 5), icons(0, 3), widgets(0, 3), icons(1, 2)).run { assertEquals("the dock", without); assertEquals(8, ids.size); assertFalse(twoPages) }
        share(icons(HomeLayout.DOCK, 5), icons(0, 20)).run { assertEquals("the icons on page 1", without); assertEquals(5, ids.size) }
        share(icons(HomeLayout.DOCK, 2), icons(1, 1), widgets(1, 9)).run { assertEquals("2 of the widgets on page 2, the icons on page 2 and the dock", without); assertEquals(7, ids.size) }
        // as drawn: neither at rest nor in mid swipe
        config = config.copy(plateType = com.quickdrawer.app.data.PlateType.FILL, plateOpacity = 0.4f)
        layout = layout.copy(iconBlur = 20, items = (0..1).flatMap { p -> (0..5).map { HomeItem("$p$it", p, it % 4, it / 4, appKey = "com.maps/com.maps.Main") } } + List(5) { HomeItem("d$it", HomeLayout.DOCK, it, appKey = "com.maps/com.maps.Main") })
        val all = regions(); open(); drawOnGpu(); fun now() = all.count { it.isVisible && it.strength > 0 }
        assertEquals(6, now()); assertEquals("the dock", BlurShare.lacking)
        val from = Offset(size.width * 0.8f, size.height * 0.7f); screen().performTouchInput { down(from) }; var most = 0
        repeat(12) { screen().performTouchInput { moveBy(Offset(-size.width / 16f, 0f)) }; go(32); most = maxOf(most, now()) }
        screen().performTouchInput { up() }; go(1500); assertTrue("$most", most in 1..6); assertEquals(6, now())
    }

    /** Left red, right blue, as the wallpaper that the app blurs itself. */
    private fun withPicture(what: () -> Unit) {
        val w = android.graphics.Bitmap.createBitmap(200, 400, android.graphics.Bitmap.Config.ARGB_8888); for (x in 0 until 200) for (y in 0 until 400) w.setPixel(x, y, if (x < 100) android.graphics.Color.RED else android.graphics.Color.GREEN)
        com.quickdrawer.app.PictureBlur.readers = listOf(object : com.quickdrawer.app.WallpaperReader {
            override val title = "Fake"; override fun allowed(ctx: android.content.Context) = true
            override fun read(ctx: android.content.Context, to: java.io.File, sizes: List<android.graphics.Point>): List<android.graphics.Rect?> { to.outputStream().use { w.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }; return listOf(null, null) }
        })
        layout = layout.copy(pictureBlur = true); com.quickdrawer.app.data.HomeStore.set(Phone.ctx, layout); com.quickdrawer.app.PictureBlur.refresh(Phone.ctx)
        for (i in 1..50) { if (com.quickdrawer.app.PictureBlur.on) break; org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle() }
        assertTrue(com.quickdrawer.app.PictureBlur.on)
        try { what() } finally { com.quickdrawer.app.data.HomeStore.set(Phone.ctx, HomeLayout()); com.quickdrawer.app.PictureBlur.refresh(Phone.ctx) }
    }

    @Test fun theAppsOwnBlurStaysWithTheWallpaper() = withPicture {
        config = config.copy(plateType = com.quickdrawer.app.data.PlateType.FILL, plateOpacity = 0f, iconScale = 0.5f)
        layout = layout.copy(iconBlur = 20, items = (0..1).flatMap { p -> (0..11).map { HomeItem("$p$it", p, it % 4, it / 4, appKey = "com.maps/com.maps.Main") } } + List(5) { HomeItem("d$it", HomeLayout.DOCK, it, appKey = "com.maps/com.maps.Main") })
        val made = regions(); open(); go(900)
        assertTrue(made.isEmpty()); assertNull(BlurShare.lacking) // Android has nothing to do with it, so nothing goes without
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

    /** Why regions start over with each surface: this is Android's own code. */
    @Test fun androidForgetsAPlaceLongAfterwards() {
        open(); val root = ui.activity.window.decorView.parent; val r = Frost.call(root, "createBackgroundBlurDrawable", emptyArray())!!
        fun <T> field(o: Any, n: String): T = org.robolectric.util.ReflectionHelpers.getField(o, n)
        val places = field<Any>(r, "mPositionUpdateListener"); val sender = field<Any>(r, "mAggregator")
        fun width(frame: Long): Float {
            val m = sender.javaClass.declaredMethods.first { it.name == "getBlurRegionsForFrameLocked" }.apply { isAccessible = true }
            val copy = sender.javaClass.declaredMethods.first { it.name == "getBlurRegionsCopyForRT" }.apply { isAccessible = true }.invoke(sender)
            @Suppress("UNCHECKED_CAST") return (m.invoke(sender, frame, copy, true) as Array<FloatArray>).last().let { it[4] - it[2] }
        }
        fun tell(name: String, vararg args: Any) = places.javaClass.declaredMethods.first { it.name == name && it.parameterTypes.size == args.size }.apply { isAccessible = true }.invoke(places, *args)
        tell("positionLost", 300L) // on the old surface
        tell("positionChanged", 1L, 0, 0, 50, 50); assertEquals(50f, width(1), 0f); assertEquals(50f, width(299), 0f); assertEquals(0f, width(300), 0f)
    }

    @Test fun blurIsSentAgainToANewSurface() {
        config = config.copy(plateType = com.quickdrawer.app.data.PlateType.FILL, plateOpacity = 0.4f); layout = layout.copy(iconBlur = 20)
        com.quickdrawer.app.BlurLog.turn(Phone.ctx, true)
        val all = regions(); val made = Frost.call; var surface = 1; var broken = true; var blind = false
        Frost.call = { on, name, args -> if (name == "getSurfaceSequenceId") surface else if (broken) throw IllegalStateException("not now") else made(on, name, args).also { if (blind) (it as? Region)?.mRect?.setEmpty() } }
        open(); drawOnGpu(); assertTrue(all.isEmpty() && "FAILED: make" in com.quickdrawer.app.BlurLog.text())
        // a failure isn't the end of it
        broken = false; change { layout = layout.copy(iconBlur = 21) }; go(1500); drawOnGpu(); assertTrue(all.isNotEmpty() && all.all { it.seen })
        fun frame() { ui.runOnUiThread { ui.activity.window.decorView.viewTreeObserver.dispatchOnPreDraw() }; go(900) }
        frame(); val before = all.map { it.sent }; frame(); assertEquals(before, all.map { it.sent })
        fun seenNow() = all.filter { it.isVisible && it.seen }
        val n = seenNow().size; surface = 2; frame(); drawOnGpu(); assertTrue(all.take(before.size).none { it.isVisible }); assertEquals(n, seenNow().size); assertTrue(seenNow().all { it.strength == 255 })
        // Android forgets a place: that is noticed at rest and put right, but not tried forever
        val then = seenNow(); then[0].mRect.setEmpty(); frame(); drawOnGpu(); assertTrue(then.none { it.isVisible }); assertEquals(n, seenNow().size)
        blind = true; seenNow()[0].mRect.setEmpty(); repeat(6) { frame(); drawOnGpu() }; val tries = all.size; frame(); assertEquals(tries, all.size)
        val log = com.quickdrawer.app.BlurLog.text(); assertTrue(log, "new surface 1 -> 2" in log && "LOST: 1 of" in log && "repair 3" in log && "repair 4" !in log)
        val d = BlurKeeper.of(ui.activity.window.decorView)!!.describe(); assertTrue(d, "strength 255" in d && "surface 2" in d)
        com.quickdrawer.app.BlurLog.turn(Phone.ctx, false)
    }

    @Test fun blurIsSentAgainAfterTheScreenWasOff() {
        config = config.copy(plateType = com.quickdrawer.app.data.PlateType.FILL, plateOpacity = 0.4f); layout = layout.copy(iconBlur = 20)
        val all = regions(); open(); go(1500); drawOnGpu(); val before = all.map { it.sent }; go(3000); assertEquals(before, all.map { it.sent }) // nothing for nothing
        ui.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED); ui.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED); go(1500)
        assertTrue(all.isNotEmpty() && all.indices.all { all[it].sent > before[it] && all[it].strength == 255 })
    }

    /** A picture of a widget: a see-through panel 10 px in from each side, with corners of 40 px and something on it. */
    private fun widgetPicture(w: Int, h: Int, alpha: Int, back: Int = 20) = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
        val c = android.graphics.Canvas(b); val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.color = android.graphics.Color.argb(alpha, back, back, back); c.drawRoundRect(10f, 10f, w - 10f, h - 10f, 40f, 40f, p)
        p.color = android.graphics.Color.WHITE; c.drawRect(60f, 60f, w / 2f, 80f, p)
    }

    @Test fun otherAppsWidgetsGetBlurWhereTheyAreSeeThrough() {
        var alpha = 150; var photo = false; var looks = 0;  val real = WidgetPlates.copy; WidgetPlates.found.clear(); val code = Veil.code; val make = Veil.make; oldEngine(); var veils = 0; var back = 20
        Veil.make = { b, k -> Veil.shader(b, k); veils++; androidx.compose.ui.graphics.BlurEffect(1f, 1f) }; val bared = mutableListOf<Boolean>()
        WidgetPlates.copy = { _, at, done -> looks++; bared += WidgetPlates.bare.isNotEmpty(); done(widgetPicture(at.width(), at.height(), alpha, if (WidgetPlates.bare.isEmpty() && back == 60) 90 else back).also { b -> if (photo) for (x in 0 until b.width) for (y in 0 until b.height) b.setPixel(x, y, android.graphics.Color.rgb(x * 255 / b.width, y * 255 / b.height, (x + y) % 256)) }) }
        try {
            Phone.offerWidget(Phone.widget("com.maps", "Traffic")); withWidget(); val all = regions(); open(); val on = cell(0.5f, 2.5f)
            assertEquals(0, looks); assertTrue(all.isEmpty()) // nothing happens unless asked for
            fun slide(i: Int, to: Float) { ui.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetProgress))[i].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(to) }; go(900); drawOnGpu() }
            // the picture is examined in the background
            fun until(what: () -> Boolean) { for (i in 1..40) { if (what()) return; Thread.sleep(20); go(400) }; assertTrue(what()) }
            hold(on); press("Background and blur"); until { WidgetPlates.found[5] != null }; assertShows("Off")
            slide(1, 24f); assertEquals(24, layout.blurOf(5).radius)
            val b = all.last { it.inPicture }.bounds; val w = Phone.ctx.resources.displayMetrics.density.let { (cellW() * 2 - 8 * it) }
            assertEquals(10, b.left); assertEquals(10, b.top); assertTrue("$b $w", b.width() < w); assertEquals(255, all.last().strength)
            press("Behind all of it"); drawOnGpu(); assertEquals(0, all.last { it.inPicture }.bounds.left); slide(2, 40f); assertEquals(40, layout.blurOf(5).corners)
            press("Behind its background"); press("Done"); assertGone("Behind all of it")
            // the app draws it solid now: no blur to be seen, until its background is made see-through
            alpha = 255; ui.runOnUiThread { WidgetPlates.changed(5) }; go(1500); until { WidgetPlates.found[5]?.through == false }; assertNotNull(WidgetPlates.found[5]!!.colour)
            hold(on); press("Background and blur"); assertShows("Its background is solid", true); press("Make it see-through and readable")
            assertEquals(40, layout.blurOf(5).solid); assertEquals(24, layout.blurOf(5).radius); drawOnGpu()
            // the picture of an altered widget is only trusted if nothing has changed
            fun again() { val n = looks; ui.runOnUiThread { WidgetPlates.changed(5) }; go(1500); until { looks > n && WidgetPlates.bare.isEmpty() }; go(1500) }
            fun colour() = WidgetPlates.found[5]!!.colour!! and 255
            assertTrue(veils > 0 && all.any { it.strength == 255 }); press("Done"); go(1500); bared.clear(); again(); assertTrue(true !in bared)
            back = 60; bared.clear(); again(); until { colour() in 58..62 }; assertTrue(true in bared)
            again(); again(); bared.clear(); again(); assertTrue(true !in bared) // it knows now what that looks like
            assertTrue(colour() in 58..62); hold(on); press("Background and blur")
            slide(0, 15f); assertShows("hard to read", true); slide(0, 100f); assertShows("As it is")
            // a photo has no background colour
            photo = true; ui.runOnUiThread { WidgetPlates.changed(5) }; go(1500); press("Done"); go(1500); until { WidgetPlates.found[5].let { it != null && it.colour == null } }
            hold(on); press("Background and blur"); assertShows("No single background colour", true)
            slide(1, 0f); press("Done"); change { layout = layout.copy(widgetBlurs = layout.widgetBlurs + (99 to com.quickdrawer.app.data.WidgetBlur(3))).withBlur(5, com.quickdrawer.app.data.WidgetBlur(9)) }
            assertEquals(setOf(5), layout.widgetBlurs.keys)
        } finally { WidgetPlates.copy = real; WidgetPlates.found.clear(); Veil.code = code; Veil.make = make }
    }

    /** The drawing engine of the tests is older than Android 13 and has another name for one function. */
    private fun oldEngine() { Veil.code = Veil.code.replace("content.eval(p)", "sample(content, p)") }

    @Test fun backgroundsOfWidgetsAreFound() {
        fun plate(b: android.graphics.Bitmap) = plateOf(b.width, b.height, b::getPixel)
        val p = plate(widgetPicture(400, 300, 120))!!; val size = androidx.compose.ui.geometry.Size(400f, 300f)
        p.within(size).run { assertEquals(10f, left, 1f); assertEquals(10f, top, 1f); assertEquals(390f, right, 1f); assertEquals(290f, bottom, 1f) }
        assertEquals(40f, p.corners * 280f, 5f); assertEquals(590f, p.within(androidx.compose.ui.geometry.Size(600f, 300f)).right, 1f)
        assertTrue(p.through); plate(widgetPicture(400, 300, 255))!!.run { assertFalse(through); assertEquals(20f, (colour!! and 255).toFloat(), 2f) }; assertNull(plate(widgetPicture(400, 300, 0))) // solid; only something drawn on the wallpaper
        assertNull(plate(widgetPicture(20, 20, 120))); assertNull(plateOf(100, 100) { _, _ -> 0 })
        assertNull(plateOf(400, 300) { x, _ -> if (x in 150..250) 0 else 120 shl 24 }) // two cards
    }

    @Test fun howSeeThroughAWidgetCanBe() {
        val white = Color.White; val black = Color.Black; val dark = 0xFF1C1C1C.toInt(); val light = 0xFFF2F2F2.toInt()
        assertEquals(40, Veil.readable(dark, emptyList())); assertEquals(40, Veil.readable(dark, listOf(black, Color(0xFF0B4545))))
        val onWhite = Veil.readable(dark, listOf(black, white)); assertTrue("$onWhite", onWhite in 60..75) // the worst colour counts
        assertEquals(40, Veil.readable(light, listOf(white))); val onBlack = Veil.readable(light, listOf(black)); assertTrue("$onBlack", onBlack in 45..75)
        assertNull(Veil.of(dark, 1f)); val code = Veil.code; oldEngine(); try { assertNotNull(Veil.shader(dark, 0.5f)) } finally { Veil.code = code } // throws if the shader has a mistake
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
            fun at(n: String) = ui.runOnUiThread<com.quickdrawer.app.Landing?> { icons.closing(android.content.ComponentName("com.${n.lowercase()}", "com.${n.lowercase()}.Main"), android.os.Process.myUserHandle()) }!!.at.also { change { icons.landed() } }
            assertTrue("$rotation ${at("Maps")} ${at("Clock")}", at("Maps").top >= 74f && at("Clock").top >= 74f); assertEquals(at("Clock").top, at("Maps").top, 2f); assertTrue(at("Notes").bottom < size.height)
        }
    }

    /** Tests draw into pictures; this draws the way a phone does. */
    private fun drawOnGpu() = ui.runOnUiThread {
        val v = ui.activity.window.decorView; val node = android.graphics.RenderNode("test").apply { setPosition(0, 0, v.width, v.height) }
        v.draw(node.beginRecording()); node.endRecording()
    }

    @Test fun ownWidgetsAreAddedSetUpAndRemoved() {
        com.quickdrawer.app.data.StyleStore.set(Phone.ctx, com.quickdrawer.app.data.StyleBook(uses = com.quickdrawer.app.data.StyleUse.entries.associateWith { "glass" }))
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
        config = config.copy(folderView = com.quickdrawer.app.data.FolderView(opacity = 0.5f)); change { layout = layout.merge(layout.items.first { it.appKey == k("Maps") }.id, "Notes")!! }; go(900)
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

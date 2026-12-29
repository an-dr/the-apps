package dev.an_dr.theapps.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performTouchInput
import dev.an_dr.theapps.HomeRole
import dev.an_dr.theapps.Phone
import dev.an_dr.theapps.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** The drawer in normal mode. */
class DrawerUseTest : DrawerTest() {
    private fun back() { ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; settle() }

    @Test fun showsTheFirstGroupAndLaunches() {
        open()
        assertShows("Maps"); assertGone("Chat")
        tapIcon("Maps")
        assertEquals(listOf("Maps"), launched)
    }

    @Test fun showsProgressWhileLoading() { loading = true; open(); assertGone("Maps"); loading = false; settle(); assertShows("Maps") }

    @Test fun tabsSwitchGroups() {
        open()
        tapIcon("Social"); assertShows("Chat"); assertGone("Maps")
        tapIcon("Media"); assertShows("Music")
        tapIcon("Ungrouped"); assertShows("Maps")
    }

    @Test fun slidingAlongTheTabsSwitchesThem() {
        open()
        swipe(icon("Ungrouped"), centre(icon("Games")) - centre(icon("Ungrouped")))
        assertShows("Chess")
    }

    @Test fun swipingTheListSwitchesGroups() {
        open()
        swipe(icon("Maps"), Offset(-300f, 0f)); assertShows("Chat")
        swipe(icon("Chat"), Offset(300f, 0f)); assertShows("Maps")
        swipe(icon("Maps"), Offset(300f, 0f)); assertShows("Maps") // nothing before the first
        config = config.copy(swipeGroups = false); settle()
        swipe(icon("Maps"), Offset(-300f, 0f)); assertShows("Maps")
    }

    @Test fun everyTabPositionWorks() {
        open()
        for (p in TabPosition.entries) for (rows in 0..2) {
            config = config.copy(tabPosition = p, tabRows = rows, inAppAnimations = rows != 1, showGroupNames = rows != 2); settle()
            tapIcon("Social"); assertShows("Chat")
            tapIcon("Ungrouped"); assertShows("Maps")
        }
    }

    @Test fun privateSpaceHasAButtonAndAPageOfItsOwn() {
        open(); assertFalse(showsIcon("Unlock private space")) // a phone without one
        val p = Phone.privateSpace("Diary", "Bank"); settle(); assertTrue(showsIcon("Unlock private space")); assertGone("Diary"); assertEquals(0, p.reads)
        // between search and the store
        fun x(n: String) = centre(icon(n)).x
        assertTrue(x("Search") < x("Unlock private space") && x("Unlock private space") < x("Play Store"))
        // Android asks first
        p.asks = true; tapIcon("Unlock private space"); assertEquals(false, p.wanted); assertGone("Private space")
        p.set(false); settle(); assertShows("Private space"); assertShows("Bank"); assertShows("Diary")
        // nothing of the drawer shines through: below its two apps the page is as empty as the panel
        val pic = ui.runOnUiThread<android.graphics.Bitmap> { val v = ui.activity.window.decorView; android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888).also { v.draw(android.graphics.Canvas(it)) } }
        val row = (pic.height * 0.6f).toInt(); assertEquals(1, (pic.width / 4..pic.width * 3 / 4 step 5).map { pic.getPixel(it, row) }.toSet().size)
        tapIcon("Install private apps"); assertEquals("private.store", Phone.nextActivity()?.action)
        val before = config; tap("Diary"); assertEquals(listOf("Diary"), launched); assertEquals(before, config) // leaves no trace
        press(icon("Bank")); assertShows("Uninstall"); assertGone("Add to home screen"); tap("App info"); assertGone("Uninstall")
        back(); assertGone("Diary"); assertShows("Maps"); tapIcon("Private space"); assertShows("Diary"); tapIcon("Close private space"); assertGone("Diary")
        // locked, by the button or by the phone: gone, and asked for again
        tapIcon("Private space"); tapIcon("Lock the private space"); assertGone("Diary"); assertEquals(emptyList<AppEntry>(), dev.an_dr.theapps.PrivateSpace.state!!.apps); assertTrue(showsIcon("Unlock private space"))
        p.set(false); settle(); assertGone("Diary") // unlocked elsewhere: the page doesn't open by itself
        p.exists = false; p.set(true); settle(); assertFalse(showsIcon("Unlock private space"))
    }

    @Test fun privatePageLooksLikeTheDrawer() {
        val p = Phone.privateSpace("Diary", "Bank"); p.set(false); config = config.copy(tabPosition = TabPosition.BOTTOM); open()
        val before = listOf("Private space", "Play Store", "More").map { centre(icon(it)) }; val first = apps.map { it.label }.filter { showsIcon(it) }.map { centre(icon(it)) }.minBy { it.x + it.y }
        tapIcon("Private space"); assertEquals(before, listOf("Lock the private space", "Install private apps", "Close private space").map { centre(icon(it)) })
        assertEquals(first, centre(icon("Bank")))
        // no briefcase: these aren't work apps
        val a = p.apps[0]; assertTrue(withState(a.icon, a) === a.icon); assertFalse(withState(a.icon, a.copy(private = false)) === a.icon)
        // nor are they mixed up with the same app elsewhere; their pictures go when it is locked
        assertEquals(3, setOf(a.key(), a.copy(private = false).key(), a.copy(private = false, work = null).key()).size); assertTrue(a.owner != a.packageName)
        val look = IconCache.forLook(listOf("x")); look[a.key()] = CachedIcon(a.icon, false, a.icon); look["b/c"] = CachedIcon(a.icon, false, a.icon); tapIcon("Lock the private space"); assertEquals(setOf("b/c"), look.keys.toSet())
    }

    @Test fun privateSpaceStaysHidden() {
        Phone.beHome(); val p = Phone.privateSpace("Diary"); p.hidden = true; dev.an_dr.theapps.PrivateSpace.refresh(Phone.ctx); Phone.pass(50)
        open(); assertFalse(showsIcon("Unlock private space")); tapIcon("Search")
        "diary".forEach { tapIcon("$it") }; waitFor("no match") { shows("No app matches", true) }; assertGone("Private space: set up or open"); repeat(5) { tapIcon("Backspace") }
        "private".forEach { tapIcon("$it") }; assertShows("Private space: set up or open"); tapIcon("Open"); assertShows("Diary"); assertGone("Private space: set up or open")
        tapIcon("Close private space"); assertTrue(showsIcon("Private space")) // unlocked there is nothing to hide
        // without one the search offers the same, and Android sets it up
        p.exists = false; dev.an_dr.theapps.PrivateSpace.refresh(Phone.ctx); settle(); tapIcon("Search"); "private".forEach { tapIcon("$it") }; tap("Private space: set up or open")
        assertEquals(android.provider.Settings.ACTION_SECURITY_SETTINGS, Phone.nextActivity()?.action)
    }

    @Test fun privateSpaceWithoutAppsOrAnswers() {
        val p = Phone.privateSpace(); p.set(false); open(); tapIcon("Private space"); assertShows("No private apps yet", true)
        val reads = p.reads; dev.an_dr.theapps.PrivateSpace.refresh(Phone.ctx); settle(); assertEquals(reads, p.reads) // nothing new, nothing read
        p.apps = listOf(Phone.entry("Diary")); dev.an_dr.theapps.PrivateSpace.refresh(Phone.ctx, again = true); settle(); assertShows("Diary")
        p.broken = true; tapIcon("Lock the private space"); assertShows("Diary"); tapIcon("Install private apps"); assertEquals("The private space has no app store", org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
    }

    @Test fun emptyGroupsSaySo() {
        apps = listOf(Phone.entry("Chat", "social")); open()
        assertShows("Every app is in a group")
        tapIcon("Media"); assertShows("No apps in this group")
    }

    @Test fun removedGroupFallsBackToTheFirst() {
        open(); tapIcon("Social")
        config = config.copy(categories = config.categories.filterNot { it.id == "social" }); settle()
        assertShows("Maps"); assertShows("Chat")
    }

    @Test fun groupingFollowsTheSettings() {
        apps = apps + Phone.entry("Desk", "social", work = true) + Phone.entry("Tickets", work = true, paused = true)
        config = config.copy(autoGroup = false, appOverrides = mapOf("com.maps" to "media", "com.notes" to "gone")); open()
        assertShows("Chat"); assertGone("Maps"); assertShows("Notes")
        config = config.copy(workGroup = "games"); settle()
        tapIcon("Games"); assertShows("Desk"); assertShows("Tickets")
        config = config.copy(workGroup = "all"); settle()
        tapIcon("Ungrouped"); assertShows("Desk")
    }

    @Test fun manualOrder() {
        config = config.copy(sortMode = SortMode.MANUAL, appOrder = mapOf("all" to listOf(key("Radio"), key("Bank")))); open()
        assertTrue(centre(icon("Radio")).let { it.y < centre(icon("Notes")).y || it.x < centre(icon("Notes")).x })
    }

    @Test fun longPressOpensTheAppMenu() {
        open()
        press(icon("Maps"))
        assertShows("App info"); assertShows("Uninstall"); assertGone("Hide"); assertGone("Edit name")
        tap("App info")
        assertEquals(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Phone.nextActivity()?.action)
        press(icon("Maps")); tap("Uninstall")
        assertEquals(android.content.Intent.ACTION_DELETE, Phone.nextActivity()?.action)
        press(icon("Maps")); tap("Open in split screen")
        assertEquals(listOf("Maps"), split)
        assertTrue(launched.isEmpty())
    }

    @Test fun menuMovesAppsBetweenGroups() {
        open()
        press(icon("Maps")); tap("Move to group"); tap("Media")
        assertGone("Maps"); assertEquals("media", config.appOverrides["com.maps"])
    }

    @Test fun menuAddsToTheHomeScreenWhenThatIsOn() {
        HomeRole.setEnabled(Phone.ctx, true); open()
        press(icon("Maps")); tap("Add to home screen")
        assertEquals(key("Maps"), HomeStore.layout.items.single().appKey)
    }

    @Test fun menuShowsTheAppsWidgetsForTheHomeScreen() {
        Phone.install("com.maps", "Maps"); for (n in listOf("Traffic", "Nearby")) Phone.offerWidget(Phone.widget("com.maps", n)); Phone.offerWidget(Phone.widget("com.maps", "Route", w = 300))
        open(); press(icon("Notes")); assertGone("Add widget to home screen"); tap("App info")
        press(icon("Maps")); tap("Add widget to home screen"); assertShows("Traffic"); assertShows("Route"); tap("Nearby"); assertEquals("Nearby", homeWidgets.single().loadLabel(Phone.ctx.packageManager)); assertGone("Traffic")
    }

    @Test fun folderNamesComeAfterTheIcons() {
        config = config.copy(folders = listOf(FolderDef("f", "Trip", "all", listOf(key("Maps"), key("Notes"))))); open(); tap("Trip")
        for (v in listOf(FolderView(wide = false, title = false, names = false, iconSize = 60, opacity = 0.5f, outline = false), FolderView(anchored = false, columns = 5, colour = 0xFF112233))) {
            back(); config = config.copy(folderView = v); settle(); tapIcon("Ungrouped"); tap("Trip"); assertTrue(showsIcon("Maps")); assertEquals(v.names == null, shows("Maps"))
        }
    }

    @Test fun workAppMenu() {
        apps = listOf(Phone.entry("Desk", work = true)); open()
        press(icon("Desk")); assertShows("App info"); assertGone("Open in split screen")
        tap("App info")
        press(icon("Desk")); tap("Uninstall")
        assertEquals(android.content.Intent.ACTION_DELETE, Phone.nextActivity()?.action)
    }

    @Test fun iconsDoNotMoveOutsideEditMode() {
        open(); val before = config
        carry(icon("Maps"), centre(icon("Social")))
        assertEquals(before, config)
    }

    @Test fun pullingDownClosesAndPullingUpSearches() {
        open()
        swipe(icon("Maps"), Offset(0f, 120f)); assertEquals(0, closed) // too short: springs back
        swipe(icon("Maps"), Offset(0f, 700f), 20); settle(800)
        assertEquals(1, closed); assertTrue(pulled > 0.5f)
    }

    @Test fun pullingUpOpensSearch() {
        open()
        swipe(icon("Maps"), Offset(0f, -60f)); assertFalse(showsIcon("Close search"))
        swipe(icon("Radio"), Offset(0f, -420f), 20)
        assertTrue(showsIcon("Close search"))
        back(); assertFalse(showsIcon("Close search"))
    }

    @Test fun pullingMuchFurtherOpensThePrivateSpace() {
        val p = Phone.privateSpace("Diary"); config = config.copy(tabPosition = TabPosition.BOTTOM); open()
        fun up(dp: Float, back: Float = 0f): String {
            var hint = ""; val at = centre(icon("Social")); val root = ui.onAllNodes(androidx.compose.ui.test.isRoot())[0]
            root.performTouchInput { down(at); glide(at, at - Offset(0f, dp * 2), 30); if (back > 0f) glide(at - Offset(0f, dp * 2), at - Offset(0f, (dp - back) * 2), 20) }
            ui.waitForIdle(); hint = screenText(); root.performTouchInput { up() }; settle(900); return hint
        }
        // as far as before it is the search, and nothing tells of the other one
        assertTrue(up(300f).let { "Release to search" in it && "for private" !in it }); assertTrue(showsIcon("Close search")); back(); assertEquals(null, p.wanted)
        assertTrue("Release for private space" in up(480f)); assertEquals(false, p.wanted); assertShows("Diary"); assertFalse(showsIcon("Close search")); back()
        // back down a bit: the search again
        assertTrue("Release to search" in up(480f, back = 180f)); assertTrue(showsIcon("Close search")); back()
        // each can be switched off
        config = config.copy(pullToSearch = false); settle(); assertTrue("Pull up for private space" in up(200f)); assertFalse(showsIcon("Close search")); assertGone("Diary")
        up(480f); assertShows("Diary"); back()
        config = config.copy(pullToSearch = true, pullToPrivate = false); settle(); assertTrue("Release to search" in up(480f)); assertTrue(showsIcon("Close search")); back()
        // hidden: no trace
        config = config.copy(pullToPrivate = true); p.hidden = true; p.set(true); settle(); assertTrue("Release to search" in up(480f)); assertTrue(showsIcon("Close search")); back(); assertGone("Diary")
    }

    @Test fun theButtonsCanBeSwitchedOff() {
        Phone.privateSpace("Diary"); open(); for (b in listOf("Search", "Unlock private space", "Play Store")) assertTrue(showsIcon(b))
        config = config.copy(searchButton = false, privateButton = false, storeButton = false); settle(); for (b in listOf("Search", "Unlock private space", "Play Store")) assertFalse(showsIcon(b))
        assertTrue(showsIcon("More"))
    }

    @Test fun theWidgetAreaPullsTheDrawerToo() {
        Phone.placeWidget(5, Phone.widget("com.maps", "W")); fun d(n: String, x: Int, w: Int, id: Int = 0) = dev.an_dr.theapps.data.DashItem(n, "all", appKey = if (id == 0) key("Maps") else "", widgetId = id, x = x, y = 0, w = w, h = 2)
        config = config.copy(widgetsPinned = true, dash = listOf(d("w", 0, 2, 5), d("m", 3, 1))); open()
        fun find(v: android.view.View): android.appwidget.AppWidgetHostView? = v as? android.appwidget.AppWidgetHostView ?: (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) } }
        val host = find(ui.activity.window.decorView)!!; val spot = IntArray(2).also { host.getLocationInWindow(it) }; val on = Offset(spot[0] + host.width / 2f, spot[1] + host.height / 2f)
        var pressed = 0; fun fill(v: android.view.View) = ui.runOnUiThread { host.removeAllViews(); host.addView(v, host.width, host.height); v.measure(android.view.View.MeasureSpec.makeMeasureSpec(host.width, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(host.height, android.view.View.MeasureSpec.EXACTLY)); v.layout(0, 0, host.width, host.height) }
        fun drag(from: Offset, y: Float) { ui.onAllNodes(androidx.compose.ui.test.isRoot())[0].performTouchInput { down(from); glide(from, from + Offset(0f, y), 20); up() }; settle(900) }
        // a button fills the widget: a tap presses it, a pull doesn't
        fill(android.widget.Button(ui.activity).apply { setOnClickListener { pressed++ } })
        ui.onAllNodes(androidx.compose.ui.test.isRoot())[0].performTouchInput { down(on); up() }; settle(); assertEquals(1, pressed)
        drag(on, -420f); assertTrue(showsIcon("Close search")); assertEquals(1, pressed); back()
        drag(on, 40f); assertEquals(0, closed); assertEquals(0f, pulled, 0.01f)
        // next to it, on an app of the area
        val free = Offset(spot[0] + host.width * 1.25f, on.y); drag(free, -420f); assertTrue(showsIcon("Close search")); back()
        // a list that can scroll keeps the finger; one that fits doesn't
        fun list(h: Int) = android.widget.ScrollView(ui.activity).apply { addView(android.view.View(context).apply { minimumHeight = h }, 100, h) }
        fill(list(5000)); drag(on, -420f); drag(on, 420f); assertFalse(showsIcon("Close search")); assertEquals(0, closed)
        fill(list(10)); drag(on, -420f); assertTrue(showsIcon("Close search")); back()
        // the same where the area scrolls with the apps
        ui.runOnUiThread { config = config.copy(widgetsPinned = false) }; settle(900)
        val loose = find(ui.activity.window.decorView)!!; loose.getLocationInWindow(spot); val there = Offset(spot[0] + loose.width / 2f, spot[1] + loose.height / 2f)
        drag(there, -420f); assertTrue(showsIcon("Close search")); back()
        assertTrue(launched.isEmpty()); drag(there, 700f); assertEquals(1, closed)
    }

    @Test fun pullCanBeSwitchedOff() {
        config = config.copy(pullToSearch = false); open()
        swipe(icon("Radio"), Offset(0f, -420f), 20)
        assertFalse(showsIcon("Close search"))
    }

    @Test fun pullingBackAndForthOnAPinnedList() {
        apps = (10..70).map { Phone.entry("App$it") }; open()
        icon("App10").performTouchInput {
            down(center); glide(center, center + Offset(0f, 300f)); glide(center + Offset(0f, 300f), center + Offset(0f, -40f)); advanceEventTime(300); move(); advanceEventTime(300); up()
        }
        settle(); assertEquals(0, closed)
        icon("App20").performTouchInput { down(center); glide(center, center + Offset(0f, 900f), 24); up() }
        settle(900); assertEquals(1, closed)
    }

    @Test fun pullingUpPastTheEndOfALongList() {
        apps = (10..60).map { Phone.entry("App$it") }; config = config.copy(widgetsPinned = true, appsCard = true); open()
        repeat(6) { swipe(icon("Social"), Offset(0f, 0f), 1); tapIcon("Ungrouped") }
        val grid = { ui.onAllNodes(androidx.compose.ui.test.hasScrollAction())[0] }
        repeat(8) { grid().performTouchInput { down(center); glide(center, center - Offset(0f, 700f), 20); up() }; settle(900) }
        assertTrue(showsIcon("Close search"))
    }

    @Test fun swipingUpFromBottomTabsSearches() {
        config = config.copy(tabPosition = TabPosition.BOTTOM); open()
        swipe(icon("Social"), Offset(0f, -500f), 20)
        assertTrue(showsIcon("Close search")); assertGone("Chat")
    }

    @Test @Config(qualifiers = "w891dp-h411dp-land-xhdpi") fun landscapeMarginsMoveThePanel() {
        config = config.copy(marginV = 20); open(); val before = centre(icon("Maps"))
        config = config.copy(marginsLandscape = dev.an_dr.theapps.data.Margins(100, 50, 0)); settle(900)
        assertEquals(before.y + 60f, centre(icon("Maps")).y, 2f); assertTrue(centre(icon("Maps")).x > before.x)
    }

    @Test fun turningThePhoneKeepsTheGroupAndTheScroll() {
        apps = (10..90).map { Phone.entry("App$it") } + Phone.entry("Chat", "social")
        config = config.copy(columnsPortrait = 4, columnsLandscape = 7, dash = listOf(DashItem("a", "all", appKey = "com.chat/com.chat.Main"))); wide = false; open()
        // at the top it stays at the top, widgets included
        wide = true; settle(); assertTrue(showsIcon("App10")); wide = false; settle(); assertTrue(showsIcon("App10") && showsIcon("Chat"))
        swipe(ui.onAllNodes(androidx.compose.ui.test.isRoot())[0], Offset(0f, -700f), 40); settle(1500)
        fun first() = (10..90).firstOrNull { showsIcon("App$it") } ?: throw AssertionError(screenText())
        fun y(n: Int) = icon("App$n").fetchSemanticsNode().positionInRoot.y
        val top = first() + 4 /* the row before is half gone */; val at = y(top); assertTrue("$top", top > 13)
        wide = true; settle(); assertTrue("${first()} for $top", first() in (top - 11)..top)
        wide = false; settle(); assertEquals(at, y(top), 1f)
        tap("Social"); wide = true; settle(); assertShows("Social"); assertGone("App10")
    }

    @Test fun closesWithBackTheToggleAndATapOutside() {
        config = config.copy(marginV = 120, marginH = 40); open()
        back(); settle(500); assertEquals(1, closed)
        closeSignal++; settle(800); assertEquals(2, closed)
    }

    @Test fun closesWithoutAnimation() {
        config = config.copy(animation = OpenAnimation.NONE, inAppAnimations = false); open()
        tapIcon("Maps"); closeSignal++; settle(500)
        assertEquals(1, closed)
    }

    @Test fun playStoreButton() {
        open(); tapIcon("Play Store")
        assertEquals("market", Phone.nextActivity()?.data?.scheme); assertEquals(1, closed)
    }

    @Test fun favouritesFollowRenamedAppsAndLeaveWithRemovedOnes() {
        Phone.install("com.kept", "Kept")
        config = config.copy(dash = listOf(
            DashItem("a", "all", appKey = "com.maps/old.Name"), DashItem("b", "all", appKey = "com.gone/X", x = 1),
            DashItem("c", "all", appKey = "com.kept/X", x = 2), DashItem("d", "all", appKey = "com.gone/X@work", x = 3)
        ))
        open()
        assertEquals(listOf(key("Maps"), "com.kept/X"), config.dash.map { it.appKey })
    }

    @Test fun favouritesLaunchAndHaveTheMenu() {
        config = config.copy(dash = listOf(DashItem("a", "all", appKey = key("Maps"))), dashStyle = DashStyle.LINE); open()
        tapIcon("Maps"); assertEquals(listOf("Maps"), launched)
        press(icon("Maps")); assertShows("App info")
    }

    @Test fun widgetAreaStyles() {
        config = config.copy(dash = listOf(DashItem("a", "all", appKey = key("Maps")), DashItem("w", "all", widgetId = 77, x = 1, w = 2)))
        open()
        for (s in DashStyle.entries) for (bottom in listOf(false, true)) for (pinned in listOf(false, true)) {
            config = config.copy(dashStyle = s, dashAtBottom = bottom, widgetsPinned = pinned, tabPosition = TabPosition.BOTTOM); settle(300)
            assertShows("Widget unavailable")
        }
        press(text("Widget unavailable")); assertGone("Remove widget") // editing needs edit mode
    }

    @Test fun lookVariants() {
        config = config.copy(folders = listOf(FolderDef("f", "Tools", "all", listOf(key("Maps"), key("Notes"), key("Clock"), key("Radio"), key("Bank")))))
        open()
        for (s in FolderStyle.entries) for (t in PlateType.entries) {
            config = config.copy(
                folderStyle = s, folderPlateType = t, folderSameAsIcons = t == PlateType.FILL, plateType = t, folderShowCount = true,
                borderWidth = t.ordinal.toFloat(), borderStyle = BorderStyle.entries[t.ordinal % 3], showAppNames = t != PlateType.FILL, panelOpacity = if (t == PlateType.FILL) 1f else 0.9f
            ); settle(300)
        }
        assertShows("Tools")
    }

    @Test @Config(qualifiers = "w891dp-h411dp-land-xhdpi") fun landscape() { config = config.copy(columnsLandscape = 6); open(); assertShows("Maps"); tapIcon("Search"); assertTrue(showsIcon("Close search")) }
}

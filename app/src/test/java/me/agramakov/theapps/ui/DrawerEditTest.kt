package me.agramakov.theapps.ui

import me.agramakov.theapps.LAND
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import me.agramakov.theapps.Phone
import me.agramakov.theapps.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The drawer in edit mode: selecting, moving, folders, groups, widgets. */
class DrawerEditTest : DrawerTest() {
    private fun type(t: String) { ui.onAllNodes(hasSetTextAction())[0].performTextReplacement(t); settle(200) }

    private fun typeThen(t: String, button: String) { typeInDialog(t); pressInDialog(button) }

    @Test fun nothingLaunchesInEditMode() {
        open(); editMode(); tapIcon("Maps")
        assertTrue(launched.isEmpty()); assertShows("1 selected"); assertFalse(showsIcon("Search"))
        tapIcon("Maps"); assertShows("Edit")
        tapIcon("Done"); assertTrue(showsIcon("Search"))
        editMode(); editMode(); assertTrue(showsIcon("Search"))
    }

    @Test fun moveSelectionWithTheBar() {
        open(); editMode(); tapIcon("Maps"); tapIcon("Notes")
        tapIcon("Move to group"); assertShows("Move 2 apps to"); tap("Cancel")
        tapIcon("Move to group"); tap("Media")
        assertEquals("media" to "media", config.appOverrides["com.maps"] to config.appOverrides["com.notes"])
    }

    @Test fun makeAFolderHideAndUninstallFromTheBar() {
        open(); editMode(); tapIcon("Maps"); tapIcon("Notes"); tapIcon("Make folder")
        assertEquals(setOf(key("Maps"), key("Notes")), config.folders.single().apps.toSet())
        editMode(); tapIcon("Clock"); tapIcon("Hide")
        assertEquals(setOf("com.clock"), config.hiddenPackages); assertGone("Clock")
        editMode(); tapIcon("Radio"); tapIcon("Uninstall")
        assertEquals("com.radio", Phone.nextActivity()?.data?.schemeSpecificPart)
    }

    @Test fun editMenuRenamesAndHides() {
        open(); byHand(); editMode(); press(icon("Maps"))
        assertShows("Edit name"); assertShows("Hide"); tap("Edit name"); typeThen("Atlas", "Save")
        assertEquals("Atlas", config.customLabels[key("Maps")])
        press(icon("Maps")); tap("Edit name"); typeThen(" ", "Save"); assertTrue(config.customLabels.isEmpty())
        press(icon("Maps")); tap("Edit name"); tap("Original name")
        press(icon("Maps")); tap("Hide"); assertEquals(setOf("com.maps"), config.hiddenPackages)
    }

    @Test fun dragOntoATabMovesTheApp() {
        open(); editMode()
        carry(icon("Maps"), centre(icon("Social")))
        assertEquals("social", config.appOverrides["com.maps"])
    }

    @Test fun dragASelectionOntoATab() {
        open(); editMode(); tapIcon("Maps"); tapIcon("Notes")
        carry(icon("Maps"), centre(icon("Games")))
        assertEquals("games" to "games", config.appOverrides["com.maps"] to config.appOverrides["com.notes"])
    }

    @Test fun dragOntoAnAppMakesAFolderThenJoinsIt() {
        open(); editMode()
        carry(icon("Maps"), centre(icon("Notes")))
        assertEquals(listOf(key("Notes"), key("Maps")), config.folders.single().apps)
        carry(icon("Clock"), centre(text("Folder")) - Offset(0f, 60f))
        assertEquals(3, config.folders.single().apps.size)
        carry(text("Folder"), centre(icon("Media")))
        assertEquals("media", config.folders.single().groupId)
    }

    @Test fun dragASelectionOntoAnApp() {
        open(); editMode(); tapIcon("Maps"); tapIcon("Clock")
        carry(icon("Maps"), centre(icon("Notes")))
        assertEquals(setOf(key("Notes"), key("Maps"), key("Clock")), config.folders.single().apps.toSet())
        editMode(); tapIcon("Radio")
        carry(icon("Radio"), centre(text("Folder")) - Offset(0f, 60f))
        assertEquals(4, config.folders.single().apps.size)
    }

    @Test fun manualOrderByDragging() {
        config = config.copy(sortMode = SortMode.MANUAL); open(); editMode()
        val notes = icon("Notes").fetchSemanticsNode().boundsInRoot
        carry(icon("Bank"), Offset(notes.left + 4f, notes.center.y))
        assertTrue(config.appOrder.getValue("all").indexOf(key("Bank")) > 0)
    }

    @Test fun draggingToTheEdgeScrolls() {
        apps = (10..99).map { Phone.entry("App$it") }; open(); editMode()
        assertFalse(showsIcon("App50")); val before = config
        val low = ui.activity.window.decorView.height - 220f; val from = centre(icon("App13")).y
        icon("App13").performTouchInput {
            val o = center; down(o); advanceEventTime(700); move()
            glide(o, o + Offset(0f, low - from), 20); repeat(60) { moveBy(Offset(0f, if (it % 2 == 0) 1f else -1f), 16) }; cancel()
        }
        settle(); assertEquals(before, config); assertTrue(screenText(), showsIcon("App50"))
    }

    // ---- folders

    private fun withFolder() { config = config.copy(folders = listOf(FolderDef("f", "Trip", "all", listOf(key("Maps"), key("Notes"), key("Clock"))))) }

    @Test fun folderOpensLaunchesAndRenames() {
        withFolder(); open(); tap("Trip"); assertShows("Maps")
        type("Travel"); tapIcon("Notes")
        assertEquals(listOf("Notes"), launched); assertEquals("Travel", config.folders.single().name)
        press(icon("Maps")); assertShows("App info") // not removed outside edit mode
        assertEquals(3, config.folders.single().apps.size)
    }

    @Test fun folderShrinksAndDissolvesInEditMode() {
        withFolder(); open(); editMode(); press(text("Trip"))
        press(icon("Maps")); assertEquals(2, config.folders.single().apps.size)
        press(icon("Notes")); assertTrue(config.folders.isEmpty())
    }

    @Test fun foldersFormAndComeApartInView() {
        open(); editMode(); val notes = centre(icon("Notes")); byHand()
        icon("Maps").performTouchInput { down(center); advanceEventTime(700); move() }; settle(100)
        val o = icon("Maps").fetchSemanticsNode().boundsInRoot.topLeft
        icon("Maps").performTouchInput { glide(center, notes - o) }; settle(400) // the folder shows around the other icon
        icon("Maps").performTouchInput { up() }; settle(150); assertEquals(1, config.folders.size); settle(1500)
        config = config.copy(folders = config.folders.map { it.copy(apps = it.apps + key("Clock")) }); settle(900)
        config = config.copy(folders = emptyList()); settle(150); settle(1500); assertTrue(showsIcon("Maps") && showsIcon("Notes") && showsIcon("Clock"))
    }

    @Test fun folderVariantsOpenAndClose() {
        withFolder(); open()
        for (s in FolderStyle.entries) {
            config = config.copy(folderStyle = s, folderAnchored = s != FolderStyle.STACK, folderColumns = if (s == FolderStyle.FIRST) 3 else 0); settle()
            tap("Trip"); assertTrue(showsIcon("Maps"))
            ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; settle(900)
            assertFalse(showsIcon("Maps"))
        }
    }

    @Test fun appsAreDraggedOutOfAFolder() {
        withDash(); val dash = config.dash.filter { !it.isApp }; open(); editMode()
        fun folder() { config = config.copy(folders = listOf(FolderDef("f", "Trip", "all", listOf(key("Maps"), key("Notes"), key("Clock")))), dash = dash, appOverrides = emptyMap()); settle(); press(text("Trip")); assertTrue(showsIcon("Maps")) }
        val radio = centre(icon("Radio")); val area = cell(3, 1); val list = Offset(radio.x, ui.activity.window.decorView.height - 500f)
        folder(); carry(icon("Maps"), centre(icon("Media")))
        assertEquals("media", config.appOverrides["com.maps"]); assertEquals(2, config.folders.single().apps.size)
        folder(); carry(icon("Maps"), area); assertEquals(3 to 1, config.dash.single { it.isApp }.let { it.x to it.y }); assertEquals(2, config.folders.single().apps.size)
        folder(); carry(icon("Maps"), list); assertEquals(2, config.folders.single().apps.size); assertTrue(showsIcon("Maps")); assertFalse(showsIcon("Notes"))
        folder(); val before = config; carry(icon("Maps"), centre(icon("Done"))); assertEquals(before, config); assertFalse(showsIcon("Maps"))
        val tile = centre(text("Trip")) - Offset(0f, 40f); folder(); carry(icon("Maps"), tile); assertEquals(before, config)
        val bank = centre(icon("Bank")); folder(); carry(icon("Maps"), bank); assertEquals(listOf(key("Bank"), key("Maps")), config.folders.first { it.id != "f" }.apps)
    }

    // ---- groups

    @Test fun groupMenuEditsAndCreatesGroups() {
        open(); byHand(); press(icon("Social")); tap("Edit group"); assertShows("Delete group")
        pressInDialog("music"); pressInDialog("Own colour"); pressInDialog("Colour #30A46C"); typeThen("People", "Save")
        assertEquals(0xFF30A46C, config.categories.first { it.id == "social" }.color)
        assertEquals("People", config.categories.first { it.id == "social" }.name)
        press(icon("Media")); tap("New group"); pressInDialog("Create")
        val made = config.categories.last()
        press(icon(made.name.ifBlank { made.iconKey })); tap("Edit group"); pressInDialog("Cancel")
        press(icon(made.name.ifBlank { made.iconKey })); tap("Edit group")
        pressInDialog("Delete group"); pressInDialog("Tap again to delete (its apps become ungrouped)")
        assertTrue(config.categories.none { it.id == made.id })
        press(icon("Media")); tap("Close"); assertGone("New group")
    }

    @Test fun groupsReorderByDragging() {
        open(); carry(icon("Social"), centre(icon("Games")))
        assertTrue(config.categories.indexOfFirst { it.id == "social" } > config.categories.indexOfFirst { it.id == "media" })
    }

    // ---- widget area

    private fun withDash() {
        val w = Phone.widget("com.maps", "Traffic", setup = true)
        Phone.install("com.maps", "Maps"); Phone.placeWidget(5, w)
        config = config.copy(dash = listOf(DashItem("w", "all", widgetId = 5, w = 2), DashItem("a", "all", appKey = key("Notes"), x = 2)), dashRows = 3)
    }

    /** Centre of a cell of the widget area, measured from "Notes" at (2, 0). */
    private fun cell(x: Int, y: Int): Offset = with(ui.density) {
        // the area spans the panel minus the tabs (58 + 8 dp), the pane's padding (12 + 12) and its own (4 + 4)
        val w = ui.activity.window.decorView.width - (58 + 8 + 24 + 8).dp.toPx()
        centre(icon("Notes")) + Offset((x - 2) * w / 4, y * dashRowHeight(config).toPx())
    }

    @Test fun dropAnAppIntoTheArea() {
        withDash(); open(); editMode()
        carry(icon("Maps"), cell(2, 1))
        assertTrue(config.dash.any { it.appKey == key("Maps") && it.y == 1 })
    }

    @Test fun moveAndRemoveFavourites() {
        withDash(); open(); editMode()
        carry(icon("Notes"), cell(2, 2))
        assertEquals(2, config.dash.first { it.id == "a" }.y)
        press(icon("Notes")); assertShows("Edit name")
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; settle()
    }

    @Test fun favouritesGoAnywhereOtherIconsGo() {
        withDash(); open(); editMode()
        fun again() { config = config.copy(dash = listOf(DashItem("a", "all", appKey = key("Notes"), x = 2)), folders = emptyList(), appOverrides = emptyMap()); settle() }
        again(); carry(icon("Notes"), centre(icon("Social")))
        assertEquals("social", config.appOverrides["com.notes"]); assertTrue(config.dash.isEmpty())
        again(); carry(icon("Notes"), centre(icon("Radio")))
        assertEquals(listOf(key("Radio"), key("Notes")), config.folders.single().apps); assertTrue(config.dash.isEmpty())
        again(); val low = Offset(centre(icon("Radio")).x, ui.activity.window.decorView.height - 500f)
        carry(icon("Notes"), low); assertTrue(config.dash.isEmpty() && config.folders.isEmpty()); assertTrue(showsIcon("Notes"))
        again(); val before = config; carry(icon("Notes"), centre(icon("Done"))); assertEquals(before, config)
        // out and back in: an ordinary move inside the area
        val at = icon("Notes").fetchSemanticsNode().boundsInRoot; val back = cell(1, 1); val out = centre(icon("Radio"))
        icon("Notes").performTouchInput { down(center); advanceEventTime(700); move(); glide(center, out - at.topLeft); glide(out - at.topLeft, back - at.topLeft); up() }; settle()
        assertEquals(1 to 1, config.dash.single().let { it.x to it.y })
    }

    @Test fun favouritesCanBeSelected() {
        withDash(); open(); editMode(); tapIcon("Notes"); tapIcon("Maps"); assertShows("2 selected"); assertTrue(launched.isEmpty())
        tapIcon("Move to group"); tap("Media")
        assertEquals("media" to "media", config.appOverrides["com.notes"] to config.appOverrides["com.maps"]); assertEquals(listOf("w"), config.dash.map { it.id })
        config = config.copy(dash = listOf(DashItem("a", "all", appKey = key("Clock"), x = 2))); settle(); editMode(); tapIcon("Clock"); tapIcon("Bank")
        carry(icon("Clock"), centre(icon("Radio"))); assertEquals(setOf(key("Radio"), key("Clock"), key("Bank")), config.folders.single().apps.toSet()); assertTrue(config.dash.isEmpty())
    }

    @Test fun menuMovesAFavouriteWithoutLeavingACopy() {
        withDash(); open(); press(icon("Notes")); tap("Move to group"); tap("Media")
        assertEquals("media", config.appOverrides["com.notes"]); assertEquals(listOf("w"), config.dash.map { it.id })
    }

    @Test fun widgetMenuInEditMode() {
        withDash(); open(); editMode()
        fun tapWidget() = tapIcon("Widget")
        tapWidget(); assertShows("Widget settings"); assertShows("Remove widget")
        tap("Widget settings")
        tapWidget(); tap("Resize"); assertShows("Width 2"); assertTrue(showsIcon("Remove"))
        ui.onAllNodes(androidx.compose.ui.test.hasText("+"))[0].let { it.performTouchInput { click() } }; settle()
        tapWidget(); tap("App info")
        tapWidget(); tap("Remove widget")
        assertEquals(listOf("a"), config.dash.map { it.id })
    }

    @Test fun resizeWithStepsAndHandles() {
        config = config.copy(dash = listOf(DashItem("w", "all", widgetId = 9, w = 2)), dashRows = 3); open(); editMode()
        press(icon("Widget")); assertGone("Widget settings"); tap("Resize")
        ui.onAllNodes(androidx.compose.ui.test.hasText("+"))[0].performTouchInput { click() }; settle(); assertEquals(3, config.dash.single().w)
        ui.onAllNodes(androidx.compose.ui.test.hasText("+"))[1].performTouchInput { click() }; settle(); assertEquals(2, config.dash.single().h)
        ui.onAllNodes(androidx.compose.ui.test.hasText("−"))[1].performTouchInput { click() }; settle(); assertEquals(1, config.dash.single().h)
        val b = icon("Widget").fetchSemanticsNode().boundsInRoot
        val mid = b.center
        val rowH = with(ui.density) { dashRowHeight(config).toPx() }
        ui.onAllNodes(androidx.compose.ui.test.isRoot())[0].performTouchInput { val s = Offset(mid.x, mid.y + rowH / 2); down(s); glide(s, s + Offset(0f, rowH)); up() }
        settle(); assertEquals(2, config.dash.single().h)
        tapIcon("Remove"); assertTrue(config.dash.isEmpty())
    }

    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun widgetsStandBesideTheAppsWhenTurned() {
        // what was at the top of the phone is on the right when it was turned clockwise
        assertEquals(listOf(Side.RIGHT, Side.LEFT, Side.LEFT, Side.RIGHT), listOf(sideFor(false, true), sideFor(true, true), sideFor(false, false), sideFor(true, false)))
        config = config.copy(dash = listOf(DashItem("a", "all", appKey = key("Notes"), x = 2), DashItem("s", "social", appKey = key("Chat"))), dashRows = 3); Phone.turn(3); open()
        fun x(n: String) = centre(icon(n)).x
        for (pinned in listOf(true, false)) for (s in me.agramakov.theapps.data.DashStyle.entries) {
            config = config.copy(widgetsPinned = pinned, dashStyle = s, dashAtBottom = false); settle(); assertTrue(x("Notes") > x("Clock"))
            config = config.copy(dashAtBottom = true); settle(); assertTrue(x("Notes") < x("Bank"))
        }
        tapIcon("Notes"); assertEquals(listOf("Notes"), launched)
        tap("Social"); assertTrue(x("Chat") < x("Forum")); tap("Ungrouped"); settle(900)
        editMode(); tap("→  Move to right"); assertEquals(false, config.dashBottomByGroup["all"]); assertTrue(x("Notes") > x("Clock"))
        assertShows("Width 3"); tap("+"); assertEquals(4, config.dashRowsByGroup["all"]); tap("−")
        // the top of the phone is on the right: a column further is below, a row further to the left
        config = config.copy(dash = config.dash + DashItem("r", "all", appKey = key("Radio"), x = 3), columnsLandscape = 8); settle()
        val notes = centre(icon("Notes")); val step = centre(icon("Radio")).y - notes.y; assertEquals(notes.x, centre(icon("Radio")).x, 1f); assertTrue(step > 0)
        val across = with(ui.density) { dashRowHeight(config).toPx() }
        fun at(x: Int, y: Int) = Offset(notes.x - y * across, notes.y + (x - 2) * step)
        carry(icon("Clock"), at(0, 1)); assertEquals(0 to 1, config.dash.first { it.appKey == key("Clock") }.let { it.x to it.y })
        carry(icon("Notes"), at(1, 1)); assertEquals(1 to 1, config.dash.first { it.id == "a" }.let { it.x to it.y })
        carry(icon("Notes"), at(0, 1)); assertEquals(0 to 1, config.dash.first { it.id == "a" }.let { it.x to it.y }); config.dash.filter { it.groupId == "all" }.let { l -> assertEquals(l.size, l.map { it.x to it.y }.toSet().size) }
    }

    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun widgetsResizeAtTheSide() {
        config = config.copy(dash = listOf(DashItem("w", "all", widgetId = 9, w = 2)), dashRows = 3); Phone.turn(1); open(); editMode()
        press(icon("Widget")); tap("Resize"); assertGone("Height 1")
        val b = icon("Widget").fetchSemanticsNode().boundsInRoot; val across = with(ui.density) { dashRowHeight(config).toPx() }
        assertTrue(b.height > b.width); val edge = Offset(b.right, b.center.y)
        ui.onAllNodes(androidx.compose.ui.test.isRoot())[0].performTouchInput { down(edge); glide(edge, edge + Offset(across, 0f)); up() }
        settle(); assertEquals(listOf(0, 0, 2, 2), config.dash.single().let { listOf(it.x, it.y, it.w, it.h) })
    }

    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun aSideAreaTooHighForTheScreenScrolls() {
        config = config.copy(dash = listOf(DashItem("a", "all", appKey = key("Notes"), x = 2)), iconSize = 90); Phone.turn(1); open()
        fun y() = icon("Notes").fetchSemanticsNode().positionInRoot.y
        for (edit in listOf(false, true)) {
            if (edit) editMode()
            val before = y(); swipe(icon("Notes"), Offset(0f, -90f)); val after = y(); assertTrue("edit $edit: $before to $after", after < before)
            swipe(icon("Notes"), Offset(0f, 90f)); assertEquals(2, config.dash.first().x); assertEquals(0, closed)
        }
    }

    @Test fun areaHeightAndPosition() {
        open(); editMode(); assertShows("Drag apps here", substring = true); assertShows("Height 2")
        tap("+"); assertEquals(3, config.dashRowsByGroup["all"]); tap("−"); tap("−"); assertEquals(1, config.dashRowsByGroup["all"])
        tap("↓  Move to bottom"); assertEquals(true, config.dashBottomByGroup["all"]); tap("↑  Move to top")
        config = config.copy(widgetsPinned = true); settle(); assertShows("Height 1")
    }

    @Test fun ownWidgetsInTheDrawer() {
        me.agramakov.theapps.data.StyleStore.set(Phone.ctx, me.agramakov.theapps.data.StyleBook(uses = me.agramakov.theapps.data.StyleUse.entries.associateWith { "pastel" }))
        open(); byHand(); editMode(); tapIcon("Add widget"); pressInDialog("Clock"); val clock = config.dash.single(); assertTrue(clock.widgetId < 0); assertEquals(4 to 2, clock.w to clock.h); assertShows("Thursday, 14 May")
        tapIcon("Add widget"); typeInDialog("note"); pressInDialog("Note"); typeInDialog("Milk"); tapIcon("Back"); assertShows("Milk"); tapIcon("Widget"); tap("Set up and style"); tapIcon("Back")
        tapIcon("Widget"); tap("Remove widget"); assertEquals(config.dash.size, me.agramakov.theapps.data.StyleStore.book.widgets.size)
    }

    @Test fun widgetPickerSearchesAndPicks() {
        Phone.install("com.maps", "Maps"); Phone.install("com.clock", "Clock")
        Phone.offerWidget(Phone.widget("com.maps", "Traffic")); Phone.offerWidget(Phone.widget("com.clock", "Alarm", 250, 110, cells = 3 to 2))
        open(); byHand(); editMode(); tapIcon("Add widget")
        searchWidgets("Alarm"); assertGone("Traffic"); tap("Alarm")
        assertEquals("all" to "Alarm", widgets.single().let { it.first to it.second.loadLabel(Phone.ctx.packageManager) })
        press(icon("Media")); tap("Add widget"); searchWidgets("Traffic"); typeInDialog(""); assertGone("Traffic"); pressInDialog("Other apps"); pressInDialog("Maps"); assertShows("Traffic"); pressInDialog("Maps"); assertGone("Traffic"); tapIcon("Back")
        tapIcon("Ungrouped"); press(icon("Maps")); assertShows("Drawer widgets (1)"); tap("Drawer widgets (1)"); tap("Add to this group"); assertEquals(2, widgets.size)
    }
}

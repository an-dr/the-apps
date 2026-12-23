package com.quickdrawer.app.ui

import android.app.AppOpsManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.quickdrawer.app.HomeRole
import com.quickdrawer.app.Phone
import com.quickdrawer.app.WorkProfile
import com.quickdrawer.app.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest : DrawerTest() {
    private fun settings(tab: String = "Layout") { open(); tapIcon("More"); tap("Settings"); page(tab) }
    private fun page(t: String) { ui.onAllNodes(hasText(t) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))[0].performClick(); settle() }
    private fun row(t: String) = ui.onAllNodes(hasText(t))[ui.onAllNodes(hasText(t)).fetchSemanticsNodes().size - 1]
    private fun toggle(t: String) {
        val n = ui.onAllNodes(hasText(t) and SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState))[0]
        n.performScrollTo(); n.performClick(); settle(200)
    }
    /** Opens the [nth] menu called [title] and picks [option]. */
    private fun choose(title: String, option: String, nth: Int = 0) {
        val n = ui.onAllNodes(hasText(title) and SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab).not())[nth]
        n.performScrollTo(); n.performClick(); settle(300)
        topText(option).performClick(); settle(300)
    }
    /** Sliders in the order they appear on the tab. */
    private fun slide(index: Int, to: Float) {
        ui.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))[index].performSemanticsAction(SemanticsActions.SetProgress) { it(to) }; settle(200)
    }
    private fun swatch(title: String, nth: Int) {
        // swatches have no text: they follow their title, in a sideways-scrolling row
        val y = row(title).performScrollTo().fetchSemanticsNode().let { it.positionInRoot.y + it.size.height }
        val all = ui.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick) and SemanticsMatcher.keyNotDefined(SemanticsProperties.Text) and SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        val i = all.fetchSemanticsNodes().withIndex().filter { it.value.positionInRoot.y >= y - 1 && it.value.positionInRoot.y < y + 60 }[nth].index
        all[i].performSemanticsAction(SemanticsActions.OnClick); settle(200)
    }

    @Test fun layoutTab() {
        settings()
        choose("Position", "Bottom"); assertEquals(TabPosition.BOTTOM, config.tabPosition)
        choose("Rows", "2"); assertEquals(2, config.tabRows)
        toggle("Group names"); toggle("Group title"); toggle("Apps in a card"); toggle("Swipe to switch groups")
        assertEquals(listOf(false, false, true, false), listOf(config.showGroupNames, config.showGroupTitle, config.appsCard, config.swipeGroups))
        choose("Columns · portrait", "5"); choose("Columns · landscape", "8"); assertEquals(5 to 8, config.columnsPortrait to config.columnsLandscape)
        slide(0, 20f); assertEquals(20, config.rowSpacing)
        toggle("Drawer keyboard"); toggle("Pull up to search"); assertFalse(config.inAppKeyboard || config.pullToSearch)
        choose("Style", "Band"); toggle("Pinned"); choose("Default position", "Below the apps"); choose("Default height", "4 rows")
        assertEquals(DashStyle.BAND, config.dashStyle); assertTrue(config.widgetsPinned && config.dashAtBottom); assertEquals(4, config.dashRows)
        toggle("Open over the folder"); choose("Columns", "4"); assertEquals(4, config.folderColumns)
        toggle("Auto-group apps"); choose("Sort", "Manual"); assertEquals(SortMode.MANUAL, config.sortMode)
        tapIcon("Back"); assertGone("Layout")
    }

    @Test fun groupsWithTheirOwnAreaCanGoBackToDefaults() {
        config = config.copy(dashRowsByGroup = mapOf("all" to 3), dashBottomByGroup = mapOf("social" to true), dash = listOf(DashItem("a", "social", appKey = "com.chat/com.chat.Main"), DashItem("w", "social", widgetId = 4, x = 1)))
        settings(); row("Use defaults").performScrollTo(); tap("Use defaults")
        assertTrue(config.dashRowsByGroup.isEmpty() && config.dashBottomByGroup.isEmpty())
    }

    @Test fun iconsTab() {
        config = config.copy(folders = listOf(FolderDef("f", "Trip", "all", listOf("com.maps/com.maps.Main", "com.notes/com.notes.Main"))))
        settings("Icons")
        for (p in IconPresets) { choose("Preset", p.name); assertEquals(p.apply(config), config) }
        choose("Type", "Fill and outline"); choose("Shape", "Circle"); assertEquals(PlateType.FILL_OUTLINE to IconShape.CIRCLE, config.plateType to config.iconShape)
        swatch("Fill colour", 2); swatch("Outline colour", 3); assertNotEquals(DrawerConfig().themedOutlineColor, config.themedOutlineColor)
        slide(0, 2f); assertEquals(2f, config.themedOutline)
        assertShows("Custom")
        choose("Style", "Glyph")
        for (c in listOf("Original", "Muted", "Grey", "White", "App pastel", "Accent", "Custom")) choose("Colour", c)
        assertEquals(IconColour.CUSTOM, config.iconColour); swatch("Custom colour", 1)
        slide(1, 1f); assertEquals(1f, config.iconScale)
        for (s in listOf("3×3", "Stack", "First app", "2×2")) choose("Contents", s)
        toggle("App count badge"); toggle("Same background as app icons"); assertFalse(config.folderSameAsIcons)
        choose("Type", "Outline", 1); choose("Shape", "Square", 1); swatch("Outline colour", 0)
        assertEquals(PlateType.OUTLINE to IconShape.SQUARE, config.folderPlateType to config.folderShape)
        slide(2, 1.5f); choose("Type", "Fill", 1); choose("Label lines", "2"); assertEquals(2, config.labelLines)
        slide(2, 60f); assertEquals(60, config.iconSize); slide(3, 14f); assertEquals(14, config.labelSize)
        toggle("App names"); assertFalse(config.showAppNames)
    }

    @Test fun homeScreenIconsCanDiffer() {
        HomeRole.setEnabled(Phone.ctx, true); settings("Icons")
        choose("Place", "Home screen"); toggle("Same as the drawer"); assertNotNull(HomeStore.layout.icons)
        val before = config; choose("Preset", "Pastel")
        assertEquals(IconColour.APP, HomeStore.layout.icons!!.colour); assertEquals(before, config)
        toggle("Same as the drawer"); assertNull(HomeStore.layout.icons)
    }

    @Test fun styleTab() {
        settings("Style")
        swatch("Accent", 3); swatch("Panel", 2); assertNotEquals(DrawerConfig().accentColor, config.accentColor)
        slide(0, 0.5f); slide(1, 30f); slide(2, 100f); slide(3, 50f); slide(4, 10f); slide(5, 2f)
        assertEquals(listOf(30, 100, 50, 10), listOf(config.marginH, config.marginV, config.marginBottom, config.cornerRadius)); assertEquals(2f, config.borderWidth)
        choose("Border colour", "Accent"); choose("Effect", "Blur and dim"); slide(6, 80f); slide(7, 0.3f)
        assertEquals(BackgroundMode.BLUR, config.background); assertEquals(80, config.blurRadius); assertEquals(0.3f, config.dimAmount)
        toggle("Opening and closing"); assertEquals(OpenAnimation.NONE, config.animation); toggle("Opening and closing"); toggle("Everything else"); assertFalse(config.inAppAnimations)
        choose("Effect", "None"); assertEquals(BackgroundMode.NONE, config.background)
    }

    @Test fun blurNeedsSupport() {
        open(blur = false); tapIcon("More"); tap("Settings"); page("Style")
        assertShows("Blur needs Android 12+", true); config = config.copy(background = BackgroundMode.BLUR); settle()
    }

    @Test fun systemTab() {
        config = config.copy(hiddenPackages = setOf("com.maps")); settings("System")
        choose("Method", "Launch adjacent"); assertEquals(SplitMethod.ADJACENT, config.splitMethod)
        choose("Method", "System split"); row("Open settings").performScrollTo(); tap("Open settings")
        assertEquals(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS, Phone.nextActivity()?.action)
        choose("Method", "Reopen previous"); toggle("Keep loaded in memory"); assertFalse(config.keepAlive)
        row("Unhide").performScrollTo(); tap("Unhide"); assertTrue(config.hiddenPackages.isEmpty())
        row("Export").performScrollTo(); tap("Export"); assertShows("Import")
        tap("Import")
    }

    @Test fun homeScreenCard() {
        val other = android.content.pm.ActivityInfo().apply { packageName = "com.launcher"; name = "com.launcher.Home"; applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = "com.launcher" } }
        Phone.handles(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), other)
        settings("System"); toggle("The Apps home screen"); assertTrue(HomeRole.isEnabled(Phone.ctx)); settle(1500)
        tap("Try it"); assertEquals("com.quickdrawer.app.HomeActivity", Phone.nextActivity()?.component?.className)
        tap("Use as home")
        choose("Columns", "5"); choose("Rows", "7"); choose("Dock icons", "4"); toggle("App names"); toggle("Lock layout")
        assertEquals(HomeLayout(5, 7, 4, showLabels = false, locked = true), HomeStore.layout)
    }

    @Test fun workProfileCard() {
        Phone.addWorkProfile(); settings("System")
        choose("Work apps go to", "Media"); assertEquals("media", config.workGroup); choose("Work apps go to", "Same as personal"); assertNull(config.workGroup)
        assertShows("Work apps are on."); WorkProfile.setPaused(Phone.ctx, Phone.workUser, true); settle(1200); assertShows("Work apps are paused", true)
        toggle("Show work apps"); assertFalse(config.showWork)
    }

    @Test fun grantedPermissionShows() {
        org.robolectric.Shadows.shadowOf(Phone.ctx.getSystemService(AppOpsManager::class.java))
            .setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), Phone.ctx.packageName, AppOpsManager.MODE_ALLOWED)
        settings("System"); assertShows("✓ Usage access allowed")
    }
}

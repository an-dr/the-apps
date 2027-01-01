package dev.an_dr.theapps.ui

import android.app.AppOpsManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import dev.an_dr.theapps.HomeRole
import dev.an_dr.theapps.Phone
import dev.an_dr.theapps.WorkProfile
import dev.an_dr.theapps.data.IconShape
import dev.an_dr.theapps.data.FolderStyle
import dev.an_dr.theapps.data.WidgetFont
import dev.an_dr.theapps.data.StyleUse
import dev.an_dr.theapps.data.StyleStore
import dev.an_dr.theapps.data.Margins
import dev.an_dr.theapps.data.margins
import dev.an_dr.theapps.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest : DrawerTest() {
    private fun settings(page: String) { open(); tapIcon("More"); tap("Settings"); page(page) }
    private fun page(t: String) { val n = ui.onAllNodes(hasText(t) and SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))[0]; n.performScrollTo(); n.performClick(); settle() }
    private fun goTo(page: String) { tapIcon("Back"); page(page) }
    private fun row(t: String) = ui.onAllNodes(hasText(t))[ui.onAllNodes(hasText(t)).fetchSemanticsNodes().size - 1]
    private fun toggle(t: String) {
        val n = ui.onAllNodes(hasText(t) and SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState))[0]
        n.performScrollTo(); n.performClick(); settle(200)
    }
    /** Opens the [nth] menu called [title] and picks [option]. */
    private fun choose(title: String, option: String, nth: Int = 0) {
        val n = ui.onAllNodes(hasText(title) and SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))[nth]
        n.performScrollTo(); n.performClick(); settle(300)
        topText(option).performClick(); settle(300)
    }
    /** Picks one from the pictures of styles. */
    private fun style(name: String) {
        val strip = ui.onNode(androidx.compose.ui.test.hasTestTag("styles")); strip.performScrollTo(); strip.performScrollToNode(hasText(name))
        ui.onNode(hasText(name) and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("styles"))).performClick(); settle(300)
    }
    /** Sliders in the order they appear on the tab. */
    private fun slide(index: Int, to: Float) {
        ui.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))[index].performSemanticsAction(SemanticsActions.SetProgress) { it(to) }; settle(200)
    }
    /** Opens a colour's picker, takes a fixed colour and closes it again. */
    private fun colour(title: String, hex: String, nth: Int = 0) {
        fun row() = ui.onAllNodes(hasText(title) and SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))[nth]
        row().performScrollTo(); row().performClick(); settle(300)
        topText("Fixed").performScrollTo(); topText("Fixed").performClick(); settle(200)
        icon("Colour $hex").performScrollTo(); icon("Colour $hex").performClick(); settle(200)
        row().performScrollTo(); row().performClick(); settle(200)
    }

    @Test fun mainListLeadsEverywhereAndBack() {
        open(); tapIcon("More"); tap("Settings"); assertShows("Version 9.9"); assertGone("Grid & dock")
        for (p in SettingsPage.entries.filter { !it.needsHome }) { page(p.title); assertGone("Version 9.9"); tapIcon("Back"); assertShows("Version 9.9") }
        tapIcon("Back"); assertGone("Version 9.9")
    }

    @Test fun mainListTellsTheCurrentState() {
        config = config.copy(tabPosition = TabPosition.BOTTOM, columnsPortrait = 5, dashAtBottom = true, widgetsPinned = true, inAppKeyboard = false, autoGroup = false, hiddenPackages = setOf("com.maps"), background = BackgroundMode.NONE, inAppAnimations = false, keepAlive = false, accentColor = 0xFF112233)
        HomeRole.setEnabled(Phone.ctx, true); HomeStore.set(Phone.ctx, HomeLayout(locked = true, icons = IconLook.of(config)))
        open(); tapIcon("More"); tap("Settings")
        for (t in listOf("Tabs bottom, 5 columns", "Original style, 46 dp", "Below the apps, pinned", "System keyboard", "Grouped by hand, 1 hidden", "4 × 6, 5 in the dock, locked", "Original style, own sizes", "Nothing behind it", "Partly on", "Loaded when needed")) assertShows(t)
        assertShows("Accent #112233", true)
        config = config.copy(background = BackgroundMode.BLUR, animation = OpenAnimation.NONE); settle(); assertShows("Blurred and dimmed behind"); assertShows("Off")
    }

    @Test fun layoutPage() {
        settings("Layout")
        choose("Position", "Bottom"); assertEquals(TabPosition.BOTTOM, config.tabPosition)
        choose("Rows", "2"); assertEquals(2, config.tabRows)
        toggle("Group names"); toggle("Group title"); toggle("Apps in a card"); toggle("Swipe to switch groups")
        assertEquals(listOf(false, false, true, false), listOf(config.showGroupNames, config.showGroupTitle, config.appsCard, config.swipeGroups))
        choose("Columns", "5"); choose("Columns when sideways", "8"); assertEquals(5 to 8, config.columnsPortrait to config.columnsLandscape)
        slide(0, 20f); assertEquals(20, config.rowSpacing)
    }

    @Test fun searchWidgetsAndAppsPages() {
        settings("Search & buttons"); assertGone("Lock button"); toggle("Drawer keyboard"); toggle("Pull up to search"); assertFalse(config.inAppKeyboard || config.pullToSearch)
        assertGone("The search now only opens from a search widget."); toggle("Search button"); toggle("Play Store button"); assertFalse(config.searchButton || config.storeButton); assertShows("The search now only opens from a search widget.")
        Phone.privateSpace(); goTo("Search & buttons"); toggle("Lock button"); toggle("Pull up much further"); assertFalse(config.privateButton || config.pullToPrivate); assertShows("Only works while The Apps is your default home app.")
        goTo("Widgets & favourites"); choose("Area", "Band"); toggle("Pinned"); choose("Default position", "Below the apps"); choose("Default height", "4 rows")
        assertEquals(DashStyle.BAND, config.dashStyle); assertTrue(config.widgetsPinned && config.dashAtBottom); assertEquals(4, config.dashRows)
        goTo("Apps & groups"); toggle("Auto-group apps"); choose("Sort", "Manual"); assertEquals(SortMode.MANUAL, config.sortMode)
    }

    @Test fun groupsWithTheirOwnAreaCanGoBackToDefaults() {
        config = config.copy(dashRowsByGroup = mapOf("all" to 3), dashBottomByGroup = mapOf("social" to true), dash = listOf(DashItem("a", "social", appKey = "com.chat/com.chat.Main"), DashItem("w", "social", widgetId = 4, x = 1)))
        settings("Widgets & favourites"); row("Use defaults").performScrollTo(); tap("Use defaults")
        assertTrue(config.dashRowsByGroup.isEmpty() && config.dashBottomByGroup.isEmpty())
    }

    private val book get() = StyleStore.book
    private fun styleOf(use: StyleUse) = book.of(use)!!

    @Test fun iconAndFolderPages() {
        settings("Icons"); assertEquals("original", styleOf(StyleUse.DRAWER_ICONS).id)
        slide(0, 60f); slide(1, 14f); assertEquals(60 to 14, config.iconSize to config.labelSize); choose("Label lines", "2"); assertEquals(2, config.labelLines); toggle("App names"); assertFalse(config.showAppNames)
        style("Glass"); assertEquals("glass", book.uses[StyleUse.DRAWER_ICONS]); assertEquals("original", book.uses[StyleUse.DRAWER_FOLDERS])
        tap("Look at Glass"); assertShows("Copy and change"); assertGone("Fill opacity"); tapIcon("Back"); assertShows("Icon size")
        goTo("Folders"); toggle("Open over the folder"); choose("Columns", "4"); assertEquals(4, config.openFolder.columns); assertFalse(config.openFolder.anchored)
        toggle("Full width"); toggle("Folder name"); choose("App names in folders", "Hide"); toggle("Same icon size as outside"); slide(0, 60f); slide(1, 20f)
        config.openFolder.run { assertEquals(listOf(false, false, false, 60, 20), listOf(wide, title, names, iconSize, rowSpacing)) }
        toggle("Same icon size as outside"); assertEquals(0, config.openFolder.iconSize)
    }

    @Test fun stylesAreCopiedChangedAndUsed() {
        HomeRole.setEnabled(Phone.ctx, true); settings("Styles"); page("Home widgets"); style("Dots"); page("Home folders"); style("Paper"); assertEquals("paper", styleOf(StyleUse.HOME_FOLDERS).id); page("Home folders"); assertEquals("dots", styleOf(StyleUse.HOME_WIDGETS).id)
        row("Paper").performScrollTo(); tap("Paper"); for (what in listOf("Folders", "Widgets", "Icons")) tap(what)
        tap("Copy and change"); val mine = book.styles.single(); assertEquals("My Paper", mine.name); fun now() = book.find(mine.id)!!
        typeInDialog("Mine"); settle(); assertEquals("Mine", now().name)
        toggle("Drawer icons"); assertEquals(mine.id, book.uses[StyleUse.DRAWER_ICONS]); toggle("Drawer icons"); assertEquals(mine.id, book.uses[StyleUse.DRAWER_ICONS])
        choose("Shape", "Circle"); colour("Fill colour", "#E5484D"); assertEquals(IconShape.CIRCLE to 0xFFE5484D, now().shape to now().fill); assertGone("Blur behind it")
        slide(0, 0.4f); slide(1, 25f); assertEquals(0.4f to 25, now().opacity to now().blur); slide(2, 2f); assertEquals(2f, now().outline); colour("Outline colour", "#000000")
        toggle("Background"); assertFalse(now().iconBackground); choose("Symbol", "App icon"); for (c in listOf("Original", "Muted", "Grey", "White", "App pastel", "Style's accent", "Custom")) choose("Symbol colour", c); colour("Custom colour", "#0091FF")
        slide(3, 1f); choose("Contents", "3×3"); toggle("App count badge"); slide(4, 0.5f); slide(5, 30f); assertEquals(30, now().openBlur); slide(6, 10f); slide(7, 0.2f); colour("Text", "#FFFFFF"); colour("Accent", "#0091FF"); choose("Letters", "Mono"); slide(8, 5f)
        now().run { assertEquals(listOf(1f, FolderStyle.GRID9, true, 0.5f, 10, 0.2f, 0xFFFFFFFF, 0xFF0091FF, WidgetFont.MONO, 5), listOf(iconScale, folderContents, folderCount, openOpacity, openCorners, openDim, text, accent, font, corners)) }
        row("Copy").performScrollTo(); tap("Copy"); assertEquals(listOf("Mine", "My Mine"), book.styles.map { it.name }); row("Delete").performScrollTo(); tap("Delete"); assertEquals(listOf("Mine"), book.styles.map { it.name }); assertShows("Where they are used")
        row("New style").performScrollTo(); tap("New style"); assertEquals(2, book.styles.size); tapIcon("Back"); assertShows("Where they are used")
    }

    @Test fun homeScreenSizesCanDiffer() {
        HomeRole.setEnabled(Phone.ctx, true); settings("Home icons")
        assertGone("Icon size"); tap("Own"); assertNotNull(HomeStore.layout.icons)
        val before = config; slide(0, 70f); assertEquals(70, HomeStore.layout.icons!!.iconSize); assertEquals(before, config)
        goTo("Home folders"); toggle("Full width"); assertFalse(HomeStore.layout.styled(config).openFolder.wide); assertTrue(config.openFolder.wide)
        row("As in the drawer").performScrollTo(); tap("As in the drawer"); assertNull(HomeStore.layout.icons)
    }

    @Test fun anyColourAtAll() {
        settings("Colours"); tap("Accent"); tap("Custom")
        icon("Hue").performScrollTo().performTouchInput { down(centerLeft); moveTo(Offset(width / 3f, centerY)); up() }; settle(200)
        icon("Saturation and brightness").performScrollTo().performTouchInput { click(centerRight - Offset(2f, 0f)) }; settle(200)
        assertTrue("%x".format(config.accentColor), config.accentColor and 0x00FF00 > 0x007000 && config.accentColor and 0xFF0000 < 0x100000)
        assertEquals(0xFFAABBCC, parseColour("abc")); assertEquals(0xFF7AA2F7, parseColour("#7aa2F7")); assertNull(parseColour("12")); assertNull(parseColour("zzzzzz"))
    }

    @Test fun wallpaperColoursFollowThePhone() {
        WallpaperColours.load(Phone.ctx); assertTrue(WallpaperColours.available)
        settings("Colours"); tap("Accent"); tap("Wallpaper"); assertShows("These change with your wallpaper.")
        val swatch = "Colour #%06X".format(WallpaperColours.argb(WallpaperColours.accent) and 0xFFFFFF)
        icon(swatch).performScrollTo(); icon(swatch).performClick(); settle(200)
        assertTrue(WallpaperColours.isRef(config.accentColor)); assertShows("Wallpaper")
        assertEquals(Phone.ctx.getColor(android.R.color.system_accent1_200), WallpaperColours.argb(WallpaperColours.accent))
        goTo("Icons"); style("Wallpaper"); assertTrue(WallpaperColours.isRef(styleOf(StyleUse.DRAWER_ICONS).fill))
        renderIcon(apps.first(), styleOf(StyleUse.DRAWER_ICONS).icons(config), 0)
    }

    @Test fun openingAndSwipePages() {
        dev.an_dr.theapps.HomeRole.setEnabled(Phone.ctx, true); settings("Opening apps")
        choose("App", "Slide up"); assertEquals(AppOpening.SLIDE, config.appOpening); choose("Home screen behind it", "Sinks back"); assertEquals(LaunchBackdrop.SINK, config.launchBackdrop)
        toggle("Shrink into the icon"); assertFalse(config.closeIntoIcon)
        goTo("Pages"); for (l in dev.an_dr.theapps.data.PageLook.entries) { tap(prettyEnum(l)); assertEquals(l, config.pageLook) }; toggle("Auto-hide"); assertTrue(config.pageBarHides)
        for (l in dev.an_dr.theapps.data.PageNameLook.entries) { tap(prettyEnum(l)); assertEquals(l, config.pageNameLook); settle(900) }; assertFalse(shows("Stay after a swipe"))
        tap("Strip"); choose("Stay after a swipe", "1.5 s"); assertEquals(1500, config.pageNamesStay)
        for (t in PageTransition.entries) { choose("Style", prettyEnum(t)); assertEquals(t, config.pageTransition) }
        config = config.copy(inAppAnimations = false); settle(); toggle("Turn animations on"); assertTrue(config.inAppAnimations)
        config = config.copy(inAppAnimations = false); goTo("Opening apps"); toggle("Turn animations on"); assertTrue(config.inAppAnimations)
        // what the preview draws: starts at the icon or off screen, always ends as the whole screen
        val icon = androidx.compose.ui.geometry.Rect(40f, 40f, 60f, 60f)
        for (s in AppOpening.entries) assertEquals(androidx.compose.ui.geometry.Rect(0f, 0f, 100f, 200f) to 1f, openingWindow(s, icon, 100f, 200f, 1f))
        assertEquals(icon, openingWindow(AppOpening.GROW, icon, 100f, 200f, 0f).first)
    }

    @Test fun wallpaperPaletteWhereAndroidsIsGrey() {
        fun hct(c: Int) = FloatArray(3).also { androidx.core.graphics.ColorUtils.colorToM3HCT(c, it) }
        assertNull(WallpaperColours.fromWallpaper(emptyList())); assertNull(WallpaperColours.fromWallpaper(listOf(0xFF111111.toInt(), 0xFFEEEEEE.toInt())))
        val stripes = WallpaperColours.fromWallpaper(listOf(0xFF05050A.toInt(), 0xFF4B0AA8.toInt(), 0xFFE0218A.toInt()))!!
        val rows = WallpaperColours.choices.map { r -> r.map { hct(stripes[it]!!) } }
        assertTrue(rows.take(3).all { it[2][1] > 15f }); assertTrue(rows[3][2][1] < 10f)
        assertTrue(kotlin.math.abs(rows[0][2][0] - rows[1][2][0]) > 25f) // pink and purple both have a row
        assertTrue(rows.all { r -> r.zipWithNext().all { (a, b) -> a[2] > b[2] } }) // light to dark
        assertEquals(30, WallpaperColours.fromWallpaper(listOf(0xFF2060C0.toInt()))!!.size)
    }

    @Test fun landscapeHasItsOwnMargins() {
        config = config.copy(marginV = 96, marginH = 14, marginBottom = 10)
        settings("Panel & background"); assertEquals(config.margins(false), config.margins(true))
        toggle("Own margins in landscape"); assertEquals(Margins(14, 24, 10), config.marginsLandscape)
        slide(3, 60f); slide(4, 12f); slide(5, 8f); assertEquals(Margins(60, 12, 8), config.margins(true)); assertEquals(Margins(14, 96, 10), config.margins(false))
        toggle("Own margins in landscape"); assertNull(config.marginsLandscape)
    }

    @Test fun panelAndAnimationPages() {
        settings("Colours"); colour("Panel", "#1E1628"); assertEquals(0xFF1E1628, config.panelColor); slide(0, 0.5f); assertEquals(0.5f, config.panelOpacity)
        goTo("Panel & background"); slide(0, 30f); slide(1, 100f); slide(2, 50f); slide(3, 10f); slide(4, 2f)
        assertEquals(listOf(30, 100, 50, 10), listOf(config.marginH, config.marginV, config.marginBottom, config.cornerRadius)); assertEquals(2f, config.borderWidth)
        choose("Border colour", "Accent"); choose("Effect", "Blur and dim"); slide(5, 80f); slide(6, 0.3f)
        assertEquals(BackgroundMode.BLUR, config.background); assertEquals(80, config.blurRadius); assertEquals(0.3f, config.dimAmount)
        choose("Effect", "None"); assertEquals(BackgroundMode.NONE, config.background)
        goTo("Animations"); toggle("Opening and closing"); assertEquals(OpenAnimation.NONE, config.animation); toggle("Opening and closing"); toggle("Everything else"); assertFalse(config.inAppAnimations)
    }

    @Test fun blurNeedsSupport() {
        open(blur = false); tapIcon("More"); tap("Settings"); page("Panel & background")
        assertShows("Blur needs Android 12+", true); config = config.copy(background = BackgroundMode.BLUR); settle()
    }

    @Test fun wallpaperBlurPage() {
        dev.an_dr.theapps.HomeRole.setEnabled(Phone.ctx, true); settings("Wallpaper blur"); assertShows("things are just see-through", true); dev.an_dr.theapps.PictureBlur.refresh(Phone.ctx); settle(300)
        assertShows("The Apps may not read it yet"); assertShows("Shizuku not installed"); row("Open settings").performScrollTo(); tap("Open settings")
        assertEquals(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Phone.nextActivity()?.action)
    }

    @Test fun systemPages() {
        config = config.copy(hiddenPackages = setOf("com.maps")); settings("Split screen")
        choose("Method", "Launch adjacent"); assertEquals(SplitMethod.ADJACENT, config.splitMethod)
        choose("Method", "System split"); row("Open settings").performScrollTo(); tap("Open settings")
        assertEquals(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS, Phone.nextActivity()?.action)
        choose("Method", "Reopen previous"); goTo("Speed"); toggle("Keep loaded in memory"); assertFalse(config.keepAlive)
        goTo("Apps & groups"); row("Unhide").performScrollTo(); tap("Unhide"); assertTrue(config.hiddenPackages.isEmpty())
        goTo("Backup"); tap("Export"); assertShows("Import"); tap("Import")
    }

    @Test fun homeScreenPages() {
        val other = android.content.pm.ActivityInfo().apply { packageName = "com.launcher"; name = "com.launcher.Home"; applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = "com.launcher" } }
        Phone.handles(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), other)
        settings("Use as home screen"); toggle("The Apps home screen"); assertTrue(HomeRole.isEnabled(Phone.ctx)); settle(1500)
        tap("Try it"); assertEquals("dev.an_dr.theapps.HomeActivity", Phone.nextActivity()?.component?.className)
        tap("Use as home")
        goTo("Orientation"); for (o in dev.an_dr.theapps.data.HomeOrientation.entries.reversed()) { tap(prettyEnum(o)); assertEquals(o, HomeStore.layout.orientation) }; assertShows("It stays upright", true)
        goTo("Grid & dock"); choose("Columns", "5"); choose("Rows", "7"); choose("Dock icons", "4"); toggle("App names"); toggle("Lock layout")
        assertEquals(HomeLayout(5, 7, 4, showLabels = false, locked = true), HomeStore.layout)
    }

    @Test fun workProfileCard() {
        Phone.addWorkProfile(); settings("Apps & groups")
        choose("Work apps go to", "Media"); assertEquals("media", config.workGroup); choose("Work apps go to", "Same as personal"); assertNull(config.workGroup)
        assertShows("Work apps are on."); WorkProfile.setPaused(Phone.ctx, Phone.workUser, true); settle(1200); assertShows("Work apps are paused", true)
        toggle("Show work apps"); assertFalse(config.showWork)
    }

    @Test fun grantedPermissionShows() {
        org.robolectric.Shadows.shadowOf(Phone.ctx.getSystemService(AppOpsManager::class.java))
            .setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), Phone.ctx.packageName, AppOpsManager.MODE_ALLOWED)
        settings("Split screen"); assertShows("✓ Usage access allowed")
    }
}

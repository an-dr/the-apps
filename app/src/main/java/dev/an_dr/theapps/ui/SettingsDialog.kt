package dev.an_dr.theapps.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.an_dr.theapps.data.HomeOrientation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.an_dr.theapps.data.margins
import dev.an_dr.theapps.data.AppEntry
import dev.an_dr.theapps.data.BackgroundMode
import dev.an_dr.theapps.data.BorderStyle
import dev.an_dr.theapps.HomeRole
import dev.an_dr.theapps.WorkProfile
import dev.an_dr.theapps.data.DashStyle
import dev.an_dr.theapps.data.HomeLayout
import dev.an_dr.theapps.data.HomeStore
import dev.an_dr.theapps.data.IconLook
import dev.an_dr.theapps.data.styled
import kotlinx.coroutines.launch
import dev.an_dr.theapps.data.DrawerConfig
import dev.an_dr.theapps.data.SplitMethod
import dev.an_dr.theapps.data.FolderStyle
import dev.an_dr.theapps.data.FolderView
import dev.an_dr.theapps.data.openFolder
import dev.an_dr.theapps.data.IconColour
import dev.an_dr.theapps.data.IconContent
import dev.an_dr.theapps.data.IconShape
import dev.an_dr.theapps.data.AppOpening
import dev.an_dr.theapps.data.LaunchBackdrop
import dev.an_dr.theapps.data.OpenAnimation
import dev.an_dr.theapps.data.PageNameLook
import dev.an_dr.theapps.data.PageTransition
import dev.an_dr.theapps.data.PlateType
import dev.an_dr.theapps.data.SortMode
import dev.an_dr.theapps.data.TabPosition
import dev.an_dr.theapps.data.StyleStore
import dev.an_dr.theapps.data.StyleUse
import kotlin.math.roundToInt

/** Every settings page, in the order of the main list. Drawer and home screen are kept apart. */
enum class SettingsPage(val section: String, val title: String, val icon: ImageVector) {
    LAYOUT("Drawer", "Layout", Icons.Rounded.GridView),
    ICONS("Drawer", "Icons", Icons.Rounded.Category),
    FOLDERS("Drawer", "Folders", Icons.Rounded.Folder),
    WIDGETS("Drawer", "Widgets & favourites", Icons.Rounded.Widgets),
    SEARCH("Drawer", "Search & buttons", Icons.Rounded.Search),
    APPS("Drawer", "Apps & groups", Icons.Rounded.Apps),
    HOME("Home screen", "Use as home screen", Icons.Rounded.Home),
    HOME_LAYOUT("Home screen", "Grid & dock", Icons.Rounded.GridOn),
    HOME_TURN("Home screen", "Orientation", Icons.Rounded.ScreenRotation),
    HOME_SWIPE("Home screen", "Pages", Icons.Rounded.Swipe),
    HOME_ICONS("Home screen", "Home icons", Icons.Rounded.Category),
    HOME_FOLDERS("Home screen", "Home folders", Icons.Rounded.Folder),
    STYLES("Look", "Styles", Icons.Rounded.Style),
    COLOURS("Look", "Colours", Icons.Rounded.Palette),
    PANEL("Look", "Panel & background", Icons.Rounded.CropSquare),
    MOTION("Look", "Animations", Icons.Rounded.Animation),
    OPENING("Look", "Opening apps", Icons.Rounded.OpenInFull),
    TAPS("System", "What widgets open", Icons.Rounded.TouchApp),
    WALLPAPER("System", "Wallpaper blur", Icons.Rounded.BlurOn),
    SPLIT("System", "Split screen", Icons.Rounded.VerticalSplit),
    SPEED("System", "Speed", Icons.Rounded.Bolt),
    BACKUP("System", "Backup", Icons.Rounded.SaveAlt);

    /** Useless until the home screen is switched on. */
    val needsHome: Boolean get() = this == HOME_LAYOUT || this == HOME_TURN || this == HOME_ICONS || this == HOME_FOLDERS || this == HOME_SWIPE || this == WALLPAPER
}

/** What the main list says under a page's name: its current state, not a description. */
private fun summary(p: SettingsPage, c: DrawerConfig, home: HomeLayout, homeOn: Boolean, hidden: Int): String = when (p) {
    SettingsPage.LAYOUT -> "Tabs ${prettyEnum(c.tabPosition).lowercase()}, ${if (c.columnsPortrait == 0) "automatic columns" else "${c.columnsPortrait} columns"}"
    SettingsPage.ICONS -> "${StyleStore.book.of(StyleUse.DRAWER_ICONS)?.name ?: "Own"} style, ${c.iconSize} dp"
    SettingsPage.FOLDERS -> "${StyleStore.book.of(StyleUse.DRAWER_FOLDERS)?.name ?: "Own"} style, opens ${if (c.openFolder.anchored) "in place" else "in the middle"}"
    SettingsPage.WIDGETS -> "${if (c.dashAtBottom) "Below" else "Above"} the apps, ${if (c.widgetsPinned) "pinned" else "scrolls along"}"
    SettingsPage.SEARCH -> if (c.inAppKeyboard) "Drawer keyboard" else "System keyboard"
    SettingsPage.APPS -> listOfNotNull(if (c.autoGroup) "Grouped by type" else "Grouped by hand", if (hidden > 0) "$hidden hidden" else null).joinToString(", ")
    SettingsPage.HOME -> if (homeOn) "On" else "Off"
    SettingsPage.HOME_LAYOUT -> "${home.cols} × ${home.rows}, ${home.dockSlots} in the dock${if (home.locked) ", locked" else ""}"
    SettingsPage.HOME_TURN -> orientationName(home.orientation)
    SettingsPage.HOME_ICONS -> "${StyleStore.book.of(StyleUse.HOME_ICONS)?.name ?: "Own"} style, ${if (home.icons == null) "sizes as in the drawer" else "own sizes"}"
    SettingsPage.HOME_FOLDERS -> "${StyleStore.book.of(StyleUse.HOME_FOLDERS)?.name ?: "Own"} style, ${if (home.icons == null) "layout as in the drawer" else "own layout"}"
    SettingsPage.STYLES -> StyleStore.book.uses.values.distinct().mapNotNull { StyleStore.book.find(it)?.name }.joinToString()
    SettingsPage.COLOURS -> "Accent ${colourName(c.accentColor)}, panel ${colourName(c.panelColor)}"
    SettingsPage.PANEL -> when (c.background) { BackgroundMode.NONE -> "Nothing behind it"; BackgroundMode.DIM -> "Dimmed behind"; BackgroundMode.BLUR -> "Blurred and dimmed behind" }
    SettingsPage.MOTION -> if (c.animation != OpenAnimation.NONE && c.inAppAnimations) "On" else if (c.animation == OpenAnimation.NONE && !c.inAppAnimations) "Off" else "Partly on"
    SettingsPage.OPENING -> if (c.inAppAnimations) openingName(c.appOpening) else "Animations are off"
    SettingsPage.HOME_SWIPE -> "${prettyEnum(c.pageLook)}${if (c.pageBarHides) " (auto-hide)" else ""}, ${if (c.inAppAnimations) "swipes: ${swipeName(c.pageTransition).lowercase()}" else "animations are off"}"
    SettingsPage.TAPS -> StyleStore.book.opens.size.let { if (it == 0) "The usual apps" else if (it == 1) "1 choice of your own" else "$it choices of your own" }
    SettingsPage.SPLIT -> splitName(c.splitMethod)
    SettingsPage.WALLPAPER -> when (dev.an_dr.theapps.PictureBlur.state) {
        dev.an_dr.theapps.PictureBlur.State.READY -> "On"
        dev.an_dr.theapps.PictureBlur.State.LIVE -> "Off: live wallpaper"
        dev.an_dr.theapps.PictureBlur.State.FAILED -> "Off: couldn't read it"
        else -> "Off: needs access"
    }
    SettingsPage.SPEED -> if (c.keepAlive) "Kept ready in memory" else "Loaded when needed"
    SettingsPage.BACKUP -> "Export or import everything"
}

@Composable
fun SettingsDialog(
    config: DrawerConfig,
    blurSupported: Boolean,
    appVersion: String,
    onExport: () -> String,
    onImport: (String) -> Boolean,
    onConfigChange: (DrawerConfig) -> Unit,
    onDismiss: () -> Unit,
    previewGroup: PreviewGroup,
    allApps: List<AppEntry> = emptyList()
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    /** The style being looked at, over the list of them or over the page it was opened from. */
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val style = StyleStore.book.find(editing)
    remember { StyleStore.load(context.applicationContext); HomeStore.also { it.load(context.applicationContext) } } // before the first frame reads the layout
    val home = HomeStore.layout
    var homeOn by remember { mutableStateOf(HomeRole.isEnabled(context)) }
    val back: () -> Unit = { if (editing != null) editing = null else if (page == null) onDismiss() else page = null }

    val openStyle: (String?) -> Unit = { editing = it }

    FullscreenPanel(title = style?.name ?: page?.title ?: "Settings", onBack = back) {
        AnimatedContent(
            targetState = page to style?.id,
            transitionSpec = {
                val dir = if (targetState.second != null || (targetState.first != null && initialState.second == null)) 1 else -1
                (slideInHorizontally(tween(220)) { dir * it / 5 } + fadeIn(tween(180))) togetherWith (slideOutHorizontally(tween(220)) { -dir * it / 5 } + fadeOut(tween(120)))
            },
            label = "settingsPage"
        ) { (shown, styleId) ->
            val looked = StyleStore.book.find(styleId)
            if (looked != null) Column(Modifier.fillMaxSize()) {
                StylePreview(looked, config, previewGroup, allApps)
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { StyleEditor(looked, homeOn, openStyle); Spacer(Modifier.height(24.dp)) }
            } else if (shown == null) MainList(config, home, homeOn, allApps.count { it.owner in config.hiddenPackages }, appVersion) { page = it }
            else Column(Modifier.fillMaxSize()) {
                // stays put while the settings scroll, so the effect of every change is in view
                when (shown) {
                    SettingsPage.LAYOUT, SettingsPage.WIDGETS, SettingsPage.COLOURS, SettingsPage.PANEL -> DrawerPreview(config, previewGroup, allApps, blurSupported)
                    SettingsPage.ICONS -> IconPreview(config, previewGroup, allApps)
                    SettingsPage.FOLDERS -> FolderPreview(config, previewGroup, allApps)
                    SettingsPage.HOME_FOLDERS -> home.styled(config).let { FolderPreview(it, previewGroup, allApps, if (dev.an_dr.theapps.PictureBlur.on) it.openFolder.blur else 0) }
                    SettingsPage.HOME_ICONS -> IconPreview(home.styled(config), previewGroup, allApps, wallpaperBlur = if (dev.an_dr.theapps.PictureBlur.on) StyleStore.book.of(StyleUse.HOME_ICONS)?.blur ?: home.iconBlur else 0)
                    SettingsPage.OPENING -> OpeningPreview(config, allApps, homeOn)
                    SettingsPage.HOME_SWIPE -> SwipePreview(home.styled(config), allApps)
                    else -> Unit
                }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    when (shown) {
                        SettingsPage.LAYOUT -> LayoutPage(config, onConfigChange)
                        SettingsPage.ICONS -> { StyleChoice(StyleUse.DRAWER_ICONS, config, allApps, openStyle); IconSizes(config, onConfigChange) }
                        SettingsPage.FOLDERS -> { StyleChoice(StyleUse.DRAWER_FOLDERS, config, allApps, openStyle); FoldersPage(config, onConfigChange) }
                        SettingsPage.WIDGETS -> { WidgetsPage(config, onConfigChange); StyleChoice(StyleUse.DRAWER_WIDGETS, config, allApps, openStyle) }
                        SettingsPage.SEARCH -> SearchPage(config, onConfigChange)
                        SettingsPage.APPS -> AppsPage(config, onConfigChange, allApps)
                        SettingsPage.HOME -> HomeCard { homeOn = it }
                        SettingsPage.HOME_LAYOUT -> Card("Grid and dock") { HomeLayoutControls(home) { HomeStore.set(context, it) } }
                        SettingsPage.HOME_TURN -> OrientationPage(home) { HomeStore.set(context, it) }
                        SettingsPage.HOME_ICONS -> { StyleChoice(StyleUse.HOME_ICONS, config, allApps, openStyle); HomeLook(config, home, { HomeStore.set(context, it) }) { c, set -> IconSizes(c, set) } }
                        SettingsPage.HOME_FOLDERS -> { StyleChoice(StyleUse.HOME_FOLDERS, config, allApps, openStyle); HomeLook(config, home, { HomeStore.set(context, it) }) { c, set -> FoldersPage(c, set) } }
                        SettingsPage.STYLES -> StylesPage(config, allApps, homeOn, openStyle)
                        SettingsPage.COLOURS -> ColoursPage(config, onConfigChange)
                        SettingsPage.PANEL -> PanelPage(config, onConfigChange, blurSupported)
                        SettingsPage.MOTION -> MotionPage(config, onConfigChange)
                        SettingsPage.OPENING -> OpeningPage(config, homeOn, onConfigChange)
                        SettingsPage.HOME_SWIPE -> SwipePage(config, onConfigChange)
                        SettingsPage.TAPS -> WidgetTapsPage(allApps)
                        SettingsPage.SPLIT -> SplitPage(config, onConfigChange)
                        SettingsPage.SPEED -> SpeedPage(config, onConfigChange)
                        SettingsPage.WALLPAPER -> PictureBlurPage(onAlign = onDismiss)
                        SettingsPage.BACKUP -> BackupPage(onExport, onImport)
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun MainList(c: DrawerConfig, home: HomeLayout, homeOn: Boolean, hidden: Int, version: String, onOpen: (SettingsPage) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SettingsPage.entries.filter { homeOn || !it.needsHome }.groupBy { it.section }.forEach { (section, pages) ->
            Text(section, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 6.dp))
            Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(18.dp)).background(SearchBg)) {
                pages.forEach { p ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { onOpen(p) }.padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Icon(p.icon, null, tint = Accent, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.title, color = TextPrimary, fontSize = 15.sp)
                            Text(summary(p, c, home, homeOn, hidden), color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        Text("Version $version", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp, bottom = 24.dp))
    }
}

// ---------------------------------------------------------------- drawer

@Composable
private fun LayoutPage(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Tabs") {
        MenuSelect("Position", TabPosition.entries, c.tabPosition, { prettyEnum(it) }) { set(c.copy(tabPosition = it)) }
        MenuSelect("Rows", listOf(0, 1, 2), c.tabRows, { if (it == 0) "Auto" else "$it" }) { set(c.copy(tabRows = it)) }
        ToggleRow("Group names", null, c.showGroupNames) { set(c.copy(showGroupNames = it)) }
        Hint("Touch and slide across tabs to switch. Long-press a tab for its menu, or long-press and drag to reorder. Tabs at the top or bottom can be swiped up to open search.")
    }
    Card("App list") {
        ToggleRow("Group title", null, c.showGroupTitle) { set(c.copy(showGroupTitle = it)) }
        ToggleRow("Apps in a card", "The scrolling app list gets its own rounded card", c.appsCard) { set(c.copy(appsCard = it)) }
        ToggleRow("Swipe to switch groups", null, c.swipeGroups) { set(c.copy(swipeGroups = it)) }
        MenuSelect("Columns", listOf(0, 3, 4, 5, 6, 7), c.columnsPortrait, { if (it == 0) "Auto" else "$it" }) { set(c.copy(columnsPortrait = it)) }
        MenuSelect("Columns when sideways", listOf(0, 5, 6, 7, 8, 9, 10), c.columnsLandscape, { if (it == 0) "Auto" else "$it" }) { set(c.copy(columnsLandscape = it)) }
        LabeledSlider("Row spacing", "${c.rowSpacing} dp", c.rowSpacing.toFloat(), 0f..40f) { set(c.copy(rowSpacing = it.roundToInt())) }
    }
}

/** Used for the drawer and for the home screen. */
@Composable
private fun IconSizes(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Size and names") {
        LabeledSlider("Icon size", "${c.iconSize} dp", c.iconSize.toFloat(), 32f..80f) { set(c.copy(iconSize = it.roundToInt())) }
        ToggleRow("App names", null, c.showAppNames) { set(c.copy(showAppNames = it)) }
        if (c.showAppNames) {
            LabeledSlider("Label size", "${c.labelSize} sp", c.labelSize.toFloat(), 8f..18f) { set(c.copy(labelSize = it.roundToInt())) }
            MenuSelect("Label lines", listOf(1, 2), c.labelLines, { "$it" }) { set(c.copy(labelLines = it)) }
        }
    }
}

@Composable
private fun FoldersPage(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    val v = c.openFolder
    val view: (FolderView) -> Unit = { set(c.copy(folderView = it)) }
    Card("Open folder") {
        ToggleRow("Open over the folder", "Off: open in the middle of the screen", v.anchored) { view(v.copy(anchored = it)) }
        ToggleRow("Full width", "Off: only as wide as its apps need", v.wide) { view(v.copy(wide = it)) }
        MenuSelect("Columns", listOf(0, 2, 3, 4, 5), v.columns, { if (it == 0) "Auto" else "$it" }) { view(v.copy(columns = it)) }
        ToggleRow("Folder name", if (v.title) "Tap it in an open folder to change it" else "Show it to be able to rename folders", v.title) { view(v.copy(title = it)) }
        MenuSelect("App names in folders", listOf(null, true, false), v.names, { if (it == null) "As outside" else if (it) "Show" else "Hide" }) { view(v.copy(names = it)) }
        ToggleRow("Same icon size as outside", null, v.iconSize == 0) { view(v.copy(iconSize = if (it) 0 else c.iconSize)) }
        if (v.iconSize > 0) LabeledSlider("Icon size in folders", "${v.iconSize} dp", v.iconSize.toFloat(), 32f..80f) { view(v.copy(iconSize = it.roundToInt())) }
        LabeledSlider("Space between rows", "${v.rowSpacing} dp", v.rowSpacing.toFloat(), 0f..32f) { view(v.copy(rowSpacing = it.roundToInt())) }
    }
}

@Composable
private fun WidgetsPage(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Widget area") {
        MenuSelect("Area", DashStyle.entries, if (c.dashTinted) c.dashStyle else DashStyle.NONE, { prettyEnum(it) }) {
            set(c.copy(dashStyle = it, dashTinted = true))
        }
        ToggleRow("Pinned", "Off: the area scrolls with the apps. With the phone on its side it is always beside them", c.widgetsPinned) { set(c.copy(widgetsPinned = it)) }
        MenuSelect("Default position", listOf(false, true), c.dashAtBottom, { if (it) "Below the apps" else "Above the apps" }) { set(c.copy(dashAtBottom = it)) }
        MenuSelect("Default height", (1..8).toList(), c.dashRows, { if (it == 1) "1 row" else "$it rows" }) { set(c.copy(dashRows = it)) }
        val own = c.categories.count { it.id in c.dashRowsByGroup || it.id in c.dashBottomByGroup }
        if (own > 0) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (own == 1) "1 group has its own height or position" else "$own groups have their own height or position",
                color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { set(c.copy(dashRowsByGroup = emptyMap(), dashBottomByGroup = emptyMap())) }) { Text("Use defaults", color = Accent) }
        }
        Hint("To fill the area, turn on Edit mode in the ⋮ menu: add widgets, drag apps in, move, resize or remove items, and set the height and position for each group.")
    }
}

@Composable
private fun SearchPage(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Search") {
        ToggleRow("Search button", "Next to the title", c.searchButton) { set(c.copy(searchButton = it)) }
        ToggleRow("Drawer keyboard", "Off: search opens with the system keyboard", c.inAppKeyboard) { set(c.copy(inAppKeyboard = it)) }
        ToggleRow("Pull up to search", "From the tabs (top or bottom), the title or the end of the list", c.pullToSearch) { set(c.copy(pullToSearch = it)) }
        if (!c.searchButton && !c.pullToSearch) Hint("The search now only opens from a search widget.")
    }
    // the same with and without one, so that nobody can tell from it
    if (dev.an_dr.theapps.PrivateSpace.phone != null) Card("Private space") {
        ToggleRow("Lock button", "Next to the title", c.privateButton) { set(c.copy(privateButton = it)) }
        ToggleRow("Pull up much further", "About half the screen, until the hint shows a lock", c.pullToPrivate) { set(c.copy(pullToPrivate = it)) }
        Hint(
            if (!dev.an_dr.theapps.PrivateSpace.possible(androidx.compose.ui.platform.LocalContext.current)) "Only works while The Apps is your default home app."
            else "Searching for “private space” always works. It's also the only way in while Android hides the locked space."
        )
    }
    Card("Store") { ToggleRow("Play Store button", "Next to the title", c.storeButton) { set(c.copy(storeButton = it)) } }
}

@Composable
private fun AppsPage(c: DrawerConfig, set: (DrawerConfig) -> Unit, allApps: List<AppEntry>) {
    Card("Groups and order") {
        ToggleRow("Auto-group apps", "By their type, unless you've moved them. Off: they stay in Ungrouped", c.autoGroup) { set(c.copy(autoGroup = it)) }
        MenuSelect("Sort", SortMode.entries, c.sortMode, { if (it == SortMode.NAME) "A–Z" else "Manual" }) { set(c.copy(sortMode = it)) }
        if (c.sortMode == SortMode.MANUAL) Hint("Drag apps into order in Edit mode.")
    }
    WorkCard(c, set)
    val hidden = allApps.filter { it.owner in c.hiddenPackages }.distinctBy { it.owner }
    Card("Hidden apps (${hidden.size})") {
        if (hidden.isEmpty()) Hint("In Edit mode, long-press an app and choose Hide. Hidden apps can still be found in search.")
        hidden.forEach { a ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Image(a.icon, null, Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
                Spacer(Modifier.width(10.dp))
                Text(if (a.work != null) "${a.label} (work)" else a.label, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { set(c.copy(hiddenPackages = c.hiddenPackages - a.owner)) }) { Text("Unhide", color = Accent) }
            }
        }
    }
}

/** Only on phones with a work profile. */
@Composable
private fun WorkCard(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val user = remember { WorkProfile.user(ctx) } ?: return
    var paused by remember { mutableStateOf(WorkProfile.isPaused(ctx, user)) }
    LaunchedEffect(Unit) { while (true) { paused = WorkProfile.isPaused(ctx, user); kotlinx.coroutines.delay(1000) } }
    Card("Work profile") {
        ToggleRow("Show work apps", "With a briefcase badge; greyed out while paused", c.showWork) { set(c.copy(showWork = it)) }
        if (c.showWork) MenuSelect(
            "Work apps go to", listOf<String?>(null) + c.categories.map { it.id }, c.workGroup.takeIf { g -> c.categories.any { it.id == g } },
            { id -> if (id == null) "Same as personal" else c.categories.firstOrNull { it.id == id }?.name.orEmpty().ifBlank { "(unnamed)" } }
        ) { set(c.copy(workGroup = it)) }
        if (WorkProfile.canPause(ctx)) ToggleRow("Work apps on", "Off pauses them: no notifications, can't be opened", !paused) { WorkProfile.setPaused(ctx, user, !it) }
        else Hint(if (paused) "Work apps are paused. Open one to turn them on." else "Work apps are on.")
    }
}

// ---------------------------------------------------------------- home screen

/** Turning The Apps into the phone's home app, trying it first, and going back. */
@Composable
private fun HomeCard(onEnabled: (Boolean) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var enabled by remember { mutableStateOf(HomeRole.isEnabled(ctx)) }
    var default by remember { mutableStateOf(HomeRole.isDefault(ctx)) }
    LaunchedEffect(Unit) {
        HomeStore.load(ctx)
        while (true) { enabled = HomeRole.isEnabled(ctx); default = HomeRole.isDefault(ctx); kotlinx.coroutines.delay(1000) }
    }
    val request = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { default = HomeRole.isDefault(ctx) }
    Card("Home screen") {
        ToggleRow("The Apps home screen", "Pages, dock, folders and widgets. Swipe up on it for this drawer.", enabled) { on ->
            enabled = on
            HomeRole.setEnabled(ctx, on)
            onEnabled(on)
        }
        if (!enabled) return@Card
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(
                if (default) "✓ This is your home app" else "Not your home app yet", color = if (default) Accent else TextPrimary,
                fontSize = 14.sp, modifier = Modifier.weight(1f)
            )
            if (!default) TextButton(onClick = {
                runCatching { ctx.startActivity(android.content.Intent(ctx, dev.an_dr.theapps.HomeActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }) { Text("Try it", color = Accent) }
            TextButton(onClick = {
                val ask = if (default) null else HomeRole.requestIntent(ctx)
                scope.launch {
                    if (ask == null || runCatching { request.launch(ask) }.isFailure) HomeRole.openSystemChoice(ctx)
                }
            }) { Text(if (default) "Change" else "Use as home", color = Accent) }
        }
        Hint("To add an app, swipe up on the home screen, then hold the app and drag it out. Swipe down for notifications. The recent apps screen stays with the phone's own launcher. To go back, turn the first switch off.")
    }
}

private fun orientationName(o: HomeOrientation) = when (o) {
    HomeOrientation.PORTRAIT -> "Always portrait"
    HomeOrientation.LANDSCAPE -> "Always landscape"
    HomeOrientation.AUTO -> "Follows Android's auto-rotate"
    HomeOrientation.ALWAYS -> "Always turns with the phone"
}

@Composable
private fun OrientationPage(home: HomeLayout, set: (HomeLayout) -> Unit) = Card("Orientation of the home screen") {
    PictureRow(HomeOrientation.entries, home.orientation, { set(home.copy(orientation = it)) }, 44.dp, columns = 2) { o ->
        fun phone(wide: Boolean, x: Float, alpha: Float) {
            val (w, h) = (if (wide) 42.dp to 22.dp else 22.dp to 42.dp).let { it.first.toPx() to it.second.toPx() }
            val at = Offset(x - w / 2, size.height / 2 - h / 2)
            drawRoundRect(Color.White, at, Size(w, h), CornerRadius(5.dp.toPx()), style = Stroke(1.8.dp.toPx()), alpha = alpha)
            // the dock: along the lower edge, or the one on the side
            if (wide) drawRoundRect(Color.White, at + Offset(w - 7.dp.toPx(), h * 0.2f), Size(3.dp.toPx(), h * 0.6f), CornerRadius(1.5.dp.toPx()), alpha = alpha)
            else drawRoundRect(Color.White, at + Offset(w * 0.2f, h - 7.dp.toPx()), Size(w * 0.6f, 3.dp.toPx()), CornerRadius(1.5.dp.toPx()), alpha = alpha)
        }
        val mid = size.width / 2
        when (o) {
            HomeOrientation.PORTRAIT -> phone(false, mid, 0.9f)
            HomeOrientation.LANDSCAPE -> phone(true, mid, 0.9f)
            // it may not turn, or does
            HomeOrientation.AUTO -> { phone(false, mid - 24.dp.toPx(), 0.9f); phone(true, mid + 16.dp.toPx(), 0.4f) }
            HomeOrientation.ALWAYS -> { phone(false, mid - 24.dp.toPx(), 0.9f); phone(true, mid + 16.dp.toPx(), 0.9f) }
        }
    }
    Hint(when (home.orientation) {
        HomeOrientation.PORTRAIT -> "It stays upright however you hold the phone."
        HomeOrientation.LANDSCAPE -> "It is always sideways, to either side."
        HomeOrientation.AUTO -> "It turns with the phone while auto-rotate is on in Android's quick settings."
        HomeOrientation.ALWAYS -> "It turns with the phone even when auto-rotate is off in Android."
    } + " The drawer on top of it does the same. Icons and widgets keep their place on the phone.")
}

/** Grid and labels of the home screen; also shown on the home screen itself. */
@Composable
internal fun HomeLayoutControls(l: HomeLayout, set: (HomeLayout) -> Unit) {
    MenuSelect("Columns", (3..6).toList(), l.cols, { "$it" }) { set(l.regrid(cols = it)) }
    MenuSelect("Rows", (4..8).toList(), l.rows, { "$it" }) { set(l.regrid(rows = it)) }
    MenuSelect("Dock icons", (3..6).toList(), l.dockSlots, { "$it" }) { set(l.regrid(dockSlots = it)) }
    ToggleRow("App names", null, l.showLabels) { set(l.copy(showLabels = it)) }
    ToggleRow("Lock layout", "Nothing moves or gets removed by accident", l.locked) { set(l.copy(locked = it)) }
}

/** The home screen looks like the drawer until it gets its own look, which covers icons and folders. */
@Composable
private fun HomeLook(c: DrawerConfig, home: HomeLayout, set: (HomeLayout) -> Unit, controls: @Composable (DrawerConfig, (DrawerConfig) -> Unit) -> Unit) {
    Card("Sizes and layout") {
        val own = home.icons != null
        Segments(listOf("As in the drawer", "Own"), if (own) 1 else 0) { i ->
            if ((i == 1) != own) set(home.copy(icons = if (i == 1) IconLook.of(c) else null))
        }
        Hint(if (own) "Sizes and names of icons, and how folders open. Changes here leave the drawer alone." else "Follows Drawer → Icons and Folders.")
    }
    if (home.icons != null) controls(home.styled(c)) { set(home.copy(icons = IconLook.of(it), showLabels = it.showAppNames)) }
}

// ---------------------------------------------------------------- look

@Composable
private fun ColoursPage(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Main colours") {
        ColourRow("Accent", c.accentColor) { set(c.copy(accentColor = it)) }
        ColourRow("Panel", c.panelColor) { set(c.copy(panelColor = it)) }
        LabeledSlider("Panel opacity", "${(c.panelOpacity * 100).roundToInt()}%", c.panelOpacity, 0.3f..1f) { set(c.copy(panelOpacity = it)) }
    }
}

@Composable
private fun PanelPage(c: DrawerConfig, set: (DrawerConfig) -> Unit, blurSupported: Boolean) {
    Card("Panel") {
        val bottom = if (c.marginBottom < 0) c.marginV else c.marginBottom
        LabeledSlider("Side margin", "${c.marginH} dp", c.marginH.toFloat(), 0f..48f) { set(c.copy(marginH = it.roundToInt())) }
        LabeledSlider("Top margin", "${c.marginV} dp", c.marginV.toFloat(), 0f..400f) { set(c.copy(marginV = it.roundToInt(), marginBottom = bottom)) }
        LabeledSlider("Bottom margin", "$bottom dp", bottom.toFloat(), 0f..400f) { set(c.copy(marginBottom = it.roundToInt())) }
        ToggleRow("Own margins in landscape", if (c.marginsLandscape == null) "Now the same as in portrait" else null, c.marginsLandscape != null) { on ->
            // a landscape screen is less than half as high
            set(c.copy(marginsLandscape = if (on) c.margins(false).let { it.copy(top = it.top.coerceAtMost(24), bottom = it.bottom.coerceAtMost(24)) } else null))
        }
        c.marginsLandscape?.let { m ->
            LabeledSlider("Side margin in landscape", "${m.side} dp", m.side.toFloat(), 0f..250f) { set(c.copy(marginsLandscape = m.copy(side = it.roundToInt()))) }
            LabeledSlider("Top margin in landscape", "${m.top} dp", m.top.toFloat(), 0f..120f) { set(c.copy(marginsLandscape = m.copy(top = it.roundToInt()))) }
            LabeledSlider("Bottom margin in landscape", "${m.bottom} dp", m.bottom.toFloat(), 0f..120f) { set(c.copy(marginsLandscape = m.copy(bottom = it.roundToInt()))) }
        }
        LabeledSlider("Corners", "${c.cornerRadius} dp", c.cornerRadius.toFloat(), 0f..40f) { set(c.copy(cornerRadius = it.roundToInt())) }
        LabeledSlider("Border", if (c.borderWidth <= 0f) "Off" else "%.1f dp".format(c.borderWidth), c.borderWidth, 0f..4f) {
            set(c.copy(borderWidth = (it * 2).roundToInt() / 2f))
        }
        if (c.borderWidth > 0f) MenuSelect("Border colour", BorderStyle.entries, c.borderStyle, { prettyEnum(it) }) { set(c.copy(borderStyle = it)) }
    }
    Card("Behind the drawer") {
        MenuSelect("Effect", BackgroundMode.entries, c.background, { if (it == BackgroundMode.BLUR) "Blur and dim" else prettyEnum(it) }, enabled = { it != BackgroundMode.BLUR || blurSupported }) { set(c.copy(background = it)) }
        if (!blurSupported) Hint(if (dev.an_dr.theapps.HomeActivity.visible) "Blur needs access to your wallpaper: System, Wallpaper blur." else "Blur needs Android 12+ with blur enabled (off in battery saver).")
        if (c.background == BackgroundMode.BLUR) LabeledSlider("Blur", "${c.blurRadius}", c.blurRadius.toFloat(), 5f..150f) { set(c.copy(blurRadius = it.roundToInt())) }
        if (c.background != BackgroundMode.NONE) LabeledSlider("Dim", "${(c.dimAmount * 100).roundToInt()}%", c.dimAmount, 0f..0.9f) { set(c.copy(dimAmount = it)) }
    }
}

@Composable
private fun MotionPage(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Animations") {
        ToggleRow("Opening and closing", "The drawer fades in and slides away", c.animation != OpenAnimation.NONE) {
            set(c.copy(animation = if (it) OpenAnimation.FADE else OpenAnimation.NONE))
        }
        ToggleRow("Everything else", "Groups, search, home screen, opening apps", c.inAppAnimations) { set(c.copy(inAppAnimations = it)) }
    }
}

private fun openingName(o: AppOpening) = when (o) {
    AppOpening.GROW -> "Grow out of the icon"; AppOpening.REVEAL -> "Uncover from the icon"; AppOpening.SLIDE -> "Slide up"
    AppOpening.ZOOM -> "Zoom in"; AppOpening.FADE -> "Fade in"; AppOpening.SYSTEM -> "Android's own"; AppOpening.NONE -> "At once"
}

private fun swipeName(t: PageTransition) = prettyEnum(t)

/** These do nothing while all animations are off. */
@Composable
private fun AnimationsOff(c: DrawerConfig, set: (DrawerConfig) -> Unit) = Card("Animations are off") {
    ToggleRow("Turn animations on", "Everything on this page needs them", false) { set(c.copy(inAppAnimations = true)) }
}

@Composable
private fun OpeningPage(c: DrawerConfig, homeOn: Boolean, set: (DrawerConfig) -> Unit) {
    if (!c.inAppAnimations) return AnimationsOff(c, set)
    Card("Opening") {
        MenuSelect("App", AppOpening.entries, c.appOpening, ::openingName) { set(c.copy(appOpening = it)) }
        if (c.appOpening == AppOpening.SYSTEM) Hint("Your phone decides how this looks, so the preview can only guess.")
        if (homeOn) MenuSelect("Home screen behind it", LaunchBackdrop.entries, c.launchBackdrop, {
            when (it) { LaunchBackdrop.ZOOM -> "Zooms in"; LaunchBackdrop.SINK -> "Sinks back"; LaunchBackdrop.STILL -> "Stays still" }
        }) { set(c.copy(launchBackdrop = it)) }
    }
    if (homeOn) Card("Closing") {
        ToggleRow("Shrink into the icon", "When you swipe home from an app whose icon or widget is on the page or in the dock", c.closeIntoIcon) { set(c.copy(closeIntoIcon = it)) }
        Hint("Android runs this one and only asks where the icon is. Leaving an app with Back always looks the way Android does it.")
    }
}

@Composable
private fun SwipePage(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Page indicator") {
        PageLookRow(c.pageLook) { set(c.copy(pageLook = it)) }
        ToggleRow("Auto-hide", "Shown while you swipe or touch it, then fades out. Its place still works", c.pageBarHides) { set(c.copy(pageBarHides = it)) }
        Hint("Tap it to go to a page or slide along it. Hold it on the current page to give that a name. Pinch the home screen to see all pages: add, delete and name them there, and choose the home page.")
    }
    Card("Page names while swiping") {
        PageNameLookRow(c.pageNameLook) { set(c.copy(pageNameLook = it)) }
        if (c.pageNameLook != PageNameLook.NONE) {
            MenuSelect("Stay after a swipe", listOf(300, 800, 1500), c.pageNamesStay, { "${it / 1000f} s" }) { set(c.copy(pageNamesStay = it)) }
        }
    }
    if (!c.inAppAnimations) AnimationsOff(c, set) else Card("Swiping between pages") {
        MenuSelect("Style", PageTransition.entries, c.pageTransition, ::swipeName) { set(c.copy(pageTransition = it)) }
    }
}

// ---------------------------------------------------------------- system

private fun splitName(m: SplitMethod) = when (m) {
    SplitMethod.ACCESSIBILITY -> "System split"
    SplitMethod.REOPEN_PREVIOUS -> "Reopen previous"
    SplitMethod.ADJACENT -> "Launch adjacent"
}

@Composable
private fun SplitPage(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Split screen") {
        Hint("How \"Open in split screen\" works. Try them; phones differ.")
        MenuSelect("Method", SplitMethod.entries, c.splitMethod, ::splitName) { set(c.copy(splitMethod = it)) }
        val ctx = androidx.compose.ui.platform.LocalContext.current
        var usage by remember { mutableStateOf(dev.an_dr.theapps.SplitScreen.hasUsageAccess(ctx)) }
        var a11y by remember { mutableStateOf(dev.an_dr.theapps.SplitScreen.accessibilityOn()) }
        LaunchedEffect(Unit) {
            while (true) {
                usage = dev.an_dr.theapps.SplitScreen.hasUsageAccess(ctx)
                a11y = dev.an_dr.theapps.SplitScreen.accessibilityOn()
                kotlinx.coroutines.delay(1000)
            }
        }
        when (c.splitMethod) {
            SplitMethod.ACCESSIBILITY -> {
                Hint("Splits the app you were in (like the recents menu), then opens the new app in the other half. Needs The Apps turned on in Accessibility; it's used for nothing else.")
                PermissionRow(a11y, "Accessibility", android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
            }
            SplitMethod.REOPEN_PREVIOUS -> {
                Hint("Brings back the app you were in, then opens the new app next to it. Needs Usage access to know which app that was.")
                PermissionRow(usage, "Usage access", android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)
            }
            SplitMethod.ADJACENT -> Hint("Asks Android to open the app next to the current one. Simple, but often just opens fullscreen.")
        }
    }
}

@Composable
private fun SpeedPage(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Speed") {
        ToggleRow("Keep loaded in memory", "Opens instantly. Shows a quiet notification you can hide.", c.keepAlive) { set(c.copy(keepAlive = it)) }
    }
    if (HomeRole.isEnabled(androidx.compose.ui.platform.LocalContext.current)) Card("Smoothness of the home screen") {
        ToggleRow("Measure", "Until you switch it off or the app restarts", dev.an_dr.theapps.Smoothness.on, dev.an_dr.theapps.Smoothness::turn)
        if (dev.an_dr.theapps.Smoothness.on) dev.an_dr.theapps.Smoothness.What.entries.forEach { w ->
            Text(w.title, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            Text((dev.an_dr.theapps.Smoothness.results[w] ?: dev.an_dr.theapps.Smoothness.Result()).toString(), color = TextSecondary, fontSize = 12.sp)
        }
        Hint("Switch it on, swipe between pages and pull the drawer up a few times, then come back here. Nothing leaves the phone.")
    }
}

@Composable
private fun BackupPage(onExport: () -> String, onImport: (String) -> Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var backupMsg by remember { mutableStateOf<String?>(null) }
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) backupMsg = try {
            context.contentResolver.openOutputStream(uri)?.use { it.write(onExport().toByteArray()) }
            "Exported."
        } catch (e: Exception) { "Export failed: ${e.message}" }
    }
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) backupMsg = try {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (text != null && onImport(text)) "Imported." else "That file isn't a valid backup."
        } catch (e: Exception) { "Import failed: ${e.message}" }
    }
    Card("Backup") {
        Hint("Settings, groups, folders, names, order and the home screen. It also works on another phone, but widgets have to be added again there.")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.material3.Button(onClick = { exportLauncher.launch("the-apps-backup.json") }, colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Accent)) {
                Text("Export", color = Color.Black)
            }
            androidx.compose.material3.OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("Import", color = Accent) }
        }
        backupMsg?.let { Spacer(Modifier.height(8.dp)); Text(it, color = TextPrimary, fontSize = 13.sp) }
        Hint("Importing replaces your current setup.")
    }
}


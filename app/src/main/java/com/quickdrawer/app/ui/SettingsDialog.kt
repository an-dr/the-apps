package com.quickdrawer.app.ui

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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.margins
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.BackgroundMode
import com.quickdrawer.app.data.BorderStyle
import com.quickdrawer.app.HomeRole
import com.quickdrawer.app.WorkProfile
import com.quickdrawer.app.data.DashStyle
import com.quickdrawer.app.data.HomeLayout
import com.quickdrawer.app.data.HomeStore
import com.quickdrawer.app.data.IconLook
import com.quickdrawer.app.data.styled
import kotlinx.coroutines.launch
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.SplitMethod
import com.quickdrawer.app.data.FolderStyle
import com.quickdrawer.app.data.FolderView
import com.quickdrawer.app.data.openFolder
import com.quickdrawer.app.data.IconColour
import com.quickdrawer.app.data.IconContent
import com.quickdrawer.app.data.IconShape
import com.quickdrawer.app.data.AppOpening
import com.quickdrawer.app.data.LaunchBackdrop
import com.quickdrawer.app.data.OpenAnimation
import com.quickdrawer.app.data.PageTransition
import com.quickdrawer.app.data.PlateType
import com.quickdrawer.app.data.SortMode
import com.quickdrawer.app.data.TabPosition
import kotlin.math.roundToInt

/** Every settings page, in the order of the main list. Drawer and home screen are kept apart. */
enum class SettingsPage(val section: String, val title: String, val icon: ImageVector) {
    LAYOUT("Drawer", "Layout", Icons.Rounded.GridView),
    ICONS("Drawer", "Icons", Icons.Rounded.Category),
    FOLDERS("Drawer", "Folders", Icons.Rounded.Folder),
    WIDGETS("Drawer", "Widgets & favourites", Icons.Rounded.Widgets),
    SEARCH("Drawer", "Search", Icons.Rounded.Search),
    APPS("Drawer", "Apps & groups", Icons.Rounded.Apps),
    HOME("Home screen", "Use as home screen", Icons.Rounded.Home),
    HOME_LAYOUT("Home screen", "Grid & dock", Icons.Rounded.GridOn),
    HOME_SWIPE("Home screen", "Page swipes", Icons.Rounded.Swipe),
    HOME_ICONS("Home screen", "Home icons", Icons.Rounded.Category),
    HOME_FOLDERS("Home screen", "Home folders", Icons.Rounded.Folder),
    COLOURS("Look", "Colours", Icons.Rounded.Palette),
    PANEL("Look", "Panel & background", Icons.Rounded.CropSquare),
    MOTION("Look", "Animations", Icons.Rounded.Animation),
    OPENING("Look", "Opening apps", Icons.Rounded.OpenInFull),
    SPLIT("System", "Split screen", Icons.Rounded.VerticalSplit),
    SPEED("System", "Speed", Icons.Rounded.Bolt),
    BACKUP("System", "Backup", Icons.Rounded.SaveAlt);

    /** Useless until the home screen is switched on. */
    val needsHome: Boolean get() = this == HOME_LAYOUT || this == HOME_ICONS || this == HOME_FOLDERS || this == HOME_SWIPE
}

/** What the main list says under a page's name: its current state, not a description. */
private fun summary(p: SettingsPage, c: DrawerConfig, home: HomeLayout, homeOn: Boolean, hidden: Int): String = when (p) {
    SettingsPage.LAYOUT -> "Tabs ${prettyEnum(c.tabPosition).lowercase()}, ${if (c.columnsPortrait == 0) "automatic columns" else "${c.columnsPortrait} columns"}"
    SettingsPage.ICONS -> "${IconPresets.firstOrNull { it.apply(c) == c }?.name ?: "Custom"} theme, ${c.iconSize} dp"
    SettingsPage.FOLDERS -> "${folderStyleName(c.folderStyle)}, opens ${if (c.openFolder.anchored) "in place" else "in the middle"}"
    SettingsPage.WIDGETS -> "${if (c.dashAtBottom) "Below" else "Above"} the apps, ${if (c.widgetsPinned) "pinned" else "scrolls along"}"
    SettingsPage.SEARCH -> if (c.inAppKeyboard) "Drawer keyboard" else "System keyboard"
    SettingsPage.APPS -> listOfNotNull(if (c.autoGroup) "Grouped by type" else "Grouped by hand", if (hidden > 0) "$hidden hidden" else null).joinToString(", ")
    SettingsPage.HOME -> if (homeOn) "On" else "Off"
    SettingsPage.HOME_LAYOUT -> "${home.cols} × ${home.rows}, ${home.dockSlots} in the dock${if (home.locked) ", locked" else ""}"
    SettingsPage.HOME_ICONS, SettingsPage.HOME_FOLDERS -> if (home.icons == null) "Same as the drawer" else "Own look"
    SettingsPage.COLOURS -> "Accent ${colourName(c.accentColor)}, panel ${colourName(c.panelColor)}"
    SettingsPage.PANEL -> when (c.background) { BackgroundMode.NONE -> "Nothing behind it"; BackgroundMode.DIM -> "Dimmed behind"; BackgroundMode.BLUR -> "Blurred and dimmed behind" }
    SettingsPage.MOTION -> if (c.animation != OpenAnimation.NONE && c.inAppAnimations) "On" else if (c.animation == OpenAnimation.NONE && !c.inAppAnimations) "Off" else "Partly on"
    SettingsPage.OPENING -> if (c.inAppAnimations) openingName(c.appOpening) else "Animations are off"
    SettingsPage.HOME_SWIPE -> if (c.inAppAnimations) swipeName(c.pageTransition) else "Animations are off"
    SettingsPage.SPLIT -> splitName(c.splitMethod)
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
    remember { HomeStore.also { it.load(context.applicationContext) } } // before the first frame reads the layout
    val home = HomeStore.layout
    var homeOn by remember { mutableStateOf(HomeRole.isEnabled(context)) }
    val back: () -> Unit = { if (page == null) onDismiss() else page = null }

    // blur is the home screen's, but belongs next to the opacity that lets it through, wherever that is set
    val blur: @Composable (String) -> Unit = { name ->
        LabeledSlider(name, if (home.iconBlur == 0) "Off" else "${home.iconBlur} dp", home.iconBlur.toFloat(), 0f..60f) { HomeStore.set(context, home.copy(iconBlur = it.roundToInt())) }
        if (!blurSupported) Hint("Needs Android 12+ with blur enabled (off in battery saver).")
    }
    val homeBlur: @Composable () -> Unit = { blur("Blur behind it") }
    val drawerBlur: @Composable () -> Unit = { if (homeOn && home.icons == null) blur("Blur behind it on the home screen") }

    FullscreenPanel(title = page?.title ?: "Settings", onBack = back) {
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val dir = if (targetState != null) 1 else -1
                (slideInHorizontally(tween(220)) { dir * it / 5 } + fadeIn(tween(180))) togetherWith (slideOutHorizontally(tween(220)) { -dir * it / 5 } + fadeOut(tween(120)))
            },
            label = "settingsPage"
        ) { shown ->
            if (shown == null) MainList(config, home, homeOn, allApps.count { it.owner in config.hiddenPackages }, appVersion) { page = it }
            else Column(Modifier.fillMaxSize()) {
                // stays put while the settings scroll, so the effect of every change is in view
                when (shown) {
                    SettingsPage.LAYOUT, SettingsPage.WIDGETS, SettingsPage.COLOURS, SettingsPage.PANEL -> DrawerPreview(config, previewGroup, allApps, blurSupported)
                    // see-through icons are shown as on the home screen, if it shares them: there is more behind them
                    SettingsPage.ICONS -> IconPreview(config, previewGroup, allApps, wallpaperBlur = if (homeOn && home.icons == null && hasPlate(config) && config.plateOpacity < 1f) (if (blurSupported) home.iconBlur else 0) else null)
                    SettingsPage.FOLDERS -> FolderPreview(config, previewGroup, allApps)
                    SettingsPage.HOME_FOLDERS -> FolderPreview(home.styled(config), previewGroup, allApps)
                    SettingsPage.HOME_ICONS -> IconPreview(home.styled(config), previewGroup, allApps, wallpaperBlur = if (blurSupported) home.iconBlur else 0)
                    SettingsPage.OPENING -> OpeningPreview(config, allApps, homeOn)
                    SettingsPage.HOME_SWIPE -> SwipePreview(home.styled(config), allApps)
                    else -> Unit
                }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    when (shown) {
                        SettingsPage.LAYOUT -> LayoutPage(config, onConfigChange)
                        SettingsPage.ICONS -> IconsPage(config, allApps, drawerBlur, onConfigChange)
                        SettingsPage.FOLDERS -> FoldersPage(config, drawerBlur, onConfigChange)
                        SettingsPage.WIDGETS -> WidgetsPage(config, onConfigChange)
                        SettingsPage.SEARCH -> SearchPage(config, onConfigChange)
                        SettingsPage.APPS -> AppsPage(config, onConfigChange, allApps)
                        SettingsPage.HOME -> HomeCard { homeOn = it }
                        SettingsPage.HOME_LAYOUT -> Card("Grid and dock") { HomeLayoutControls(home) { HomeStore.set(context, it) } }
                        SettingsPage.HOME_ICONS -> HomeLook(config, home, { HomeStore.set(context, it) }) { c, set -> IconControls(c, allApps, homeBlur, set) }
                        SettingsPage.HOME_FOLDERS -> HomeLook(config, home, { HomeStore.set(context, it) }) { c, set -> FoldersPage(c, homeBlur, set) }
                        SettingsPage.COLOURS -> ColoursPage(config, onConfigChange)
                        SettingsPage.PANEL -> PanelPage(config, onConfigChange, blurSupported)
                        SettingsPage.MOTION -> MotionPage(config, onConfigChange)
                        SettingsPage.OPENING -> OpeningPage(config, homeOn, onConfigChange)
                        SettingsPage.HOME_SWIPE -> SwipePage(config, onConfigChange)
                        SettingsPage.SPLIT -> SplitPage(config, onConfigChange)
                        SettingsPage.SPEED -> SpeedPage(config, onConfigChange)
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

@Composable
private fun IconsPage(c: DrawerConfig, apps: List<AppEntry>, blur: @Composable () -> Unit, set: (DrawerConfig) -> Unit) {
    IconControls(c, apps, blur, set)
}

/** Theme first, as pictures; the single settings behind it only when asked for. Used for the drawer and for the home screen. */
@Composable
private fun IconControls(c: DrawerConfig, apps: List<AppEntry>, blur: @Composable () -> Unit, set: (DrawerConfig) -> Unit) {
    var custom by rememberSaveable { mutableStateOf(!isPreset(c)) }
    Card("Theme") {
        PresetRow(c, apps, set) { custom = true }
        ExpandRow("Customise", "Shape, background and symbol", custom) { custom = it }
    }
    if (custom) {
        Card("Background") {
            PlateControls(
                type = c.plateType, shape = c.iconShape, fill = c.themedPlateColor, opacity = c.plateOpacity, outline = c.themedOutline, outlineColour = c.themedOutlineColor,
                onType = { set(c.copy(plateType = it)) }, onShape = { set(c.copy(iconShape = it)) }, onFill = { set(c.copy(themedPlateColor = it)) }, onOpacity = { set(c.copy(plateOpacity = it)) },
                onOutline = { set(c.copy(themedOutline = it)) }, onOutlineColour = { set(c.copy(themedOutlineColor = it)) }, blur = blur
            )
        }
        Card("Symbol") {
            MenuSelect("Style", IconContent.entries, c.iconContent, { if (it == IconContent.FULL) "App icon" else "Glyph" }) { set(c.copy(iconContent = it)) }
            MenuSelect("Colour", IconColour.entries, c.iconColour, {
                when (it) {
                    IconColour.ORIGINAL -> "Original"; IconColour.MUTED -> "Muted"; IconColour.GRAYSCALE -> "Grey"
                    IconColour.WHITE -> "White"; IconColour.APP -> "App pastel"; IconColour.ACCENT -> "Accent"; IconColour.CUSTOM -> "Custom"
                }
            }) { set(c.copy(iconColour = it)) }
            if (c.iconColour == IconColour.CUSTOM) ColourRow("Custom colour", c.themedGlyphColor) { set(c.copy(themedGlyphColor = it)) }
            LabeledSlider("Size inside the shape", "${(c.iconScale * 100).roundToInt()}%", c.iconScale, 0.4f..1.2f) { set(c.copy(iconScale = it)) }
        }
    }
    Card("Size and names") {
        LabeledSlider("Icon size", "${c.iconSize} dp", c.iconSize.toFloat(), 32f..80f) { set(c.copy(iconSize = it.roundToInt())) }
        ToggleRow("App names", null, c.showAppNames) { set(c.copy(showAppNames = it)) }
        if (c.showAppNames) {
            LabeledSlider("Label size", "${c.labelSize} sp", c.labelSize.toFloat(), 8f..18f) { set(c.copy(labelSize = it.roundToInt())) }
            MenuSelect("Label lines", listOf(1, 2), c.labelLines, { "$it" }) { set(c.copy(labelLines = it)) }
        }
    }
}

private fun isPreset(c: DrawerConfig) = IconPresets.any { it.apply(c) == c }

/** Opens and closes the settings under it. It has no state of its own to be on or off. */
@Composable
private fun ExpandRow(title: String, subtitle: String, open: Boolean, onChange: (Boolean) -> Unit) {
    val turn by androidx.compose.animation.core.animateFloatAsState(if (open) 180f else 0f, label = "expand")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = if (open) "Close" else "Open") { onChange(!open) }.padding(vertical = 10.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp)
            Text(subtitle, color = TextSecondary, fontSize = 12.sp)
        }
        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = TextSecondary, modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = turn })
    }
}

/** A real app drawn as it is now, and in each theme. */
@Composable
private fun PresetRow(c: DrawerConfig, apps: List<AppEntry>, set: (DrawerConfig) -> Unit, onCustom: () -> Unit) {
    val app = apps.firstOrNull() ?: return
    val tile: @Composable (String, DrawerConfig, Boolean, () -> Unit) -> Unit = { name, look, on, choose ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(82.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (on) Accent.copy(alpha = 0.18f) else Color.Transparent)
                .border(1.dp, if (on) Accent else Color.Transparent, RoundedCornerShape(14.dp))
                .clickable(onClick = choose)
                .padding(vertical = 10.dp)
        ) {
            Image(remember(look, app) { renderIcon(app, look, Accent.toArgb()) }, null, Modifier.size(44.dp))
            Spacer(Modifier.height(6.dp))
            Text(name, color = if (on) TextPrimary else TextSecondary, fontSize = 11.sp, maxLines = 1)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp)) {
        tile("Custom", c, !isPreset(c), onCustom)
        IconPresets.filter { it.name != "Wallpaper" || WallpaperColours.available }.forEach { p ->
            val look = p.apply(c)
            tile(p.name, look, look == c) { set(look) }
        }
    }
}

private fun folderStyleName(s: FolderStyle) = when (s) { FolderStyle.GRID4 -> "2×2"; FolderStyle.GRID9 -> "3×3"; FolderStyle.STACK -> "Stack"; FolderStyle.FIRST -> "First app" }

@Composable
private fun FolderIconCard(c: DrawerConfig, blur: @Composable () -> Unit, set: (DrawerConfig) -> Unit) {
    Card("Folder icon") {
        MenuSelect("Contents", FolderStyle.entries, c.folderStyle, ::folderStyleName) { set(c.copy(folderStyle = it)) }
        ToggleRow("App count badge", null, c.folderShowCount) { set(c.copy(folderShowCount = it)) }
        ToggleRow("Same background as app icons", null, c.folderSameAsIcons) { set(c.copy(folderSameAsIcons = it)) }
        if (!c.folderSameAsIcons) PlateControls(
            type = c.folderPlateType, shape = c.folderShape, fill = c.folderPlateColor, opacity = c.folderPlateOpacity, outline = c.folderOutline, outlineColour = c.folderOutlineColor,
            onType = { set(c.copy(folderPlateType = it)) }, onShape = { set(c.copy(folderShape = it)) }, onFill = { set(c.copy(folderPlateColor = it)) }, onOpacity = { set(c.copy(folderPlateOpacity = it)) },
            onOutline = { set(c.copy(folderOutline = it)) }, onOutlineColour = { set(c.copy(folderOutlineColor = it)) }, blur = blur
        )
    }
}

@Composable
private fun FoldersPage(c: DrawerConfig, blur: @Composable () -> Unit, set: (DrawerConfig) -> Unit) {
    FolderIconCard(c, blur, set)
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
    Card("Open folder background") {
        ToggleRow("Colour from the panel", null, v.colour == null) { view(v.copy(colour = if (it) null else c.panelColor)) }
        v.colour?.let { colour -> ColourRow("Folder colour", colour) { view(v.copy(colour = it)) } }
        LabeledSlider("Opacity", "${(v.opacity * 100).roundToInt()}%", v.opacity, 0.2f..1f) { view(v.copy(opacity = it)) }
        LabeledSlider("Corners", "${v.corners} dp", v.corners.toFloat(), 0f..48f) { view(v.copy(corners = it.roundToInt())) }
        LabeledSlider("Darken behind", "${(v.dim * 100).roundToInt()}%", v.dim, 0f..0.9f) { view(v.copy(dim = it)) }
        if (c.borderWidth > 0f) ToggleRow("Border", "The same as the panel's", v.outline) { view(v.copy(outline = it)) }
    }
}

@Composable
private fun WidgetsPage(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Widget area") {
        MenuSelect("Style", DashStyle.entries, if (c.dashTinted) c.dashStyle else DashStyle.NONE, { prettyEnum(it) }) {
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
        ToggleRow("Drawer keyboard", "Off: search opens with the system keyboard", c.inAppKeyboard) { set(c.copy(inAppKeyboard = it)) }
        ToggleRow("Pull up to search", "From the tabs (top or bottom), the title or the end of the list", c.pullToSearch) { set(c.copy(pullToSearch = it)) }
    }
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
                runCatching { ctx.startActivity(android.content.Intent(ctx, com.quickdrawer.app.HomeActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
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

/** Grid and labels of the home screen; also shown on the home screen itself. */
@Composable
internal fun HomeLayoutControls(l: HomeLayout, set: (HomeLayout) -> Unit) {
    MenuSelect("Columns", (3..6).toList(), l.cols, { "$it" }) { set(l.regrid(cols = it)) }
    MenuSelect("Rows", (4..8).toList(), l.rows, { "$it" }) { set(l.regrid(rows = it)) }
    MenuSelect("Dock icons", (3..6).toList(), l.dockSlots, { "$it" }) { set(l.regrid(dockSlots = it)) }
    ToggleRow("App names", null, l.showLabels) { set(l.copy(showLabels = it)) }
    ToggleRow("Turn with the phone", "Icons and widgets keep their place on the phone. Needs Android's auto-rotate", l.turns) { set(l.copy(turns = it)) }
    ToggleRow("Lock layout", "Nothing moves or gets removed by accident", l.locked) { set(l.copy(locked = it)) }
}

/** The home screen looks like the drawer until it gets its own look, which covers icons and folders. */
@Composable
private fun HomeLook(c: DrawerConfig, home: HomeLayout, set: (HomeLayout) -> Unit, controls: @Composable (DrawerConfig, (DrawerConfig) -> Unit) -> Unit) {
    Card("Home screen look") {
        val own = home.icons != null
        Segments(listOf("Same as drawer", "Own look"), if (own) 1 else 0) { i ->
            if ((i == 1) != own) set(home.copy(icons = if (i == 1) IconLook.of(c) else null))
        }
        Hint(if (own) "For icons and folders. Changes here leave the drawer alone." else "Follows Drawer → Icons and Folders.")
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
        if (!blurSupported) Hint("Blur needs Android 12+ with blur enabled (off in battery saver).")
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
    if (!c.inAppAnimations) return AnimationsOff(c, set)
    Card("Swiping between pages") {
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
        var usage by remember { mutableStateOf(com.quickdrawer.app.SplitScreen.hasUsageAccess(ctx)) }
        var a11y by remember { mutableStateOf(com.quickdrawer.app.SplitScreen.accessibilityOn()) }
        LaunchedEffect(Unit) {
            while (true) {
                usage = com.quickdrawer.app.SplitScreen.hasUsageAccess(ctx)
                a11y = com.quickdrawer.app.SplitScreen.accessibilityOn()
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

/** Background controls shared by app icons and folder icons. */
@Composable
private fun PlateControls(
    type: PlateType, shape: IconShape, fill: Long, opacity: Float, outline: Float, outlineColour: Long,
    onType: (PlateType) -> Unit, onShape: (IconShape) -> Unit, onFill: (Long) -> Unit, onOpacity: (Float) -> Unit,
    onOutline: (Float) -> Unit, onOutlineColour: (Long) -> Unit, blur: @Composable () -> Unit
) {
    MenuSelect("Type", PlateType.entries, type, {
        when (it) { PlateType.NONE -> "None"; PlateType.FILL -> "Fill"; PlateType.OUTLINE -> "Outline"; PlateType.FILL_OUTLINE -> "Fill and outline" }
    }, onSelect = onType)
    MenuSelect("Shape", IconShape.entries, shape, { if (it == IconShape.ORIGINAL) "System" else prettyEnum(it) }, onSelect = onShape)
    if (type == PlateType.FILL || type == PlateType.FILL_OUTLINE) {
        ColourRow("Fill colour", fill, onFill)
        LabeledSlider("Fill opacity", "${(opacity * 100).roundToInt()}%", opacity, 0f..1f, onOpacity)
        if (opacity < 1f) blur()
    }
    if (type == PlateType.OUTLINE || type == PlateType.FILL_OUTLINE) {
        LabeledSlider("Outline width", "%.1f dp".format(outline), outline, 0.3f..3f) { onOutline((it * 10).roundToInt() / 10f) }
        ColourRow("Outline colour", outlineColour, onOutlineColour)
    }
}

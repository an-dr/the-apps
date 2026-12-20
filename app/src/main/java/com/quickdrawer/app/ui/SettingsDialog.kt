package com.quickdrawer.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.BackgroundMode
import com.quickdrawer.app.data.BorderStyle
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.DrawerStyle
import com.quickdrawer.app.data.FolderBg
import com.quickdrawer.app.data.FolderStyle
import com.quickdrawer.app.data.IconColour
import com.quickdrawer.app.data.IconContent
import com.quickdrawer.app.data.IconShape
import com.quickdrawer.app.data.OpenAnimation
import com.quickdrawer.app.data.PlateType
import com.quickdrawer.app.data.SearchMode
import com.quickdrawer.app.data.SortMode
import com.quickdrawer.app.data.TabPosition
import kotlin.math.roundToInt

private val Tabs = listOf("Layout", "Icons", "Folders", "Look", "Motion", "System")

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SettingsDialog(
    config: DrawerConfig,
    blurSupported: Boolean,
    appVersion: String,
    onExport: () -> String,
    onImport: (String) -> Boolean,
    onConfigChange: (DrawerConfig) -> Unit,
    onDismiss: () -> Unit,
    previewApps: List<AppEntry> = emptyList(),
    allApps: List<AppEntry> = emptyList()
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var replay by remember { mutableIntStateOf(0) }
    LaunchedEffect(config.animation, config.animationMs) { replay++ }
    val set: (DrawerConfig) -> Unit = onConfigChange

    // Backup file pickers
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

    FullscreenPanel(
        onDismissRequest = onDismiss,
        containerColor = CardBg.copy(alpha = 1f),
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("Settings") },
        dismissButton = { Text("v$appVersion", fontSize = 11.sp, color = TextSecondary) },
        confirmButton = {},
        text = {
            Column {
                // Preview that fits the tab
                when (tab) {
                    1 -> IconStrip(config, previewApps)
                    5 -> Unit
                    else -> Box {
                        SettingsPreview(config, previewApps, replay, showOpenFolder = tab == 2)
                        if (tab == 4) TextButton(onClick = { replay++ }, modifier = Modifier.align(Alignment.TopEnd)) {
                            Text("▶ Replay", color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                androidx.compose.material3.PrimaryScrollableTabRow(
                    selectedTabIndex = tab,
                    edgePadding = 0.dp,
                    containerColor = Color.Transparent,
                    contentColor = Accent
                ) {
                    Tabs.forEachIndexed { i, name ->
                        androidx.compose.material3.Tab(
                            selected = tab == i,
                            onClick = { tab = i },
                            text = { Text(name, fontSize = 13.sp, maxLines = 1) },
                            selectedContentColor = Accent,
                            unselectedContentColor = TextSecondary
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    when (tab) {
                        0 -> LayoutTab(config, set)
                        1 -> IconsTab(config, set)
                        2 -> FoldersTab(config, set)
                        3 -> LookTab(config, set, blurSupported)
                        4 -> MotionTab(config, set)
                        else -> SystemTab(
                            config, set, allApps, backupMsg,
                            onExport = { exportLauncher.launch("the-apps-backup.json") },
                            onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    )
}

// ---------------------------------------------------------------- tabs

@Composable
private fun LayoutTab(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Group tabs") {
        Label("Position")
        ChipRow(TabPosition.entries, c.tabPosition, { prettyEnum(it) }) { set(c.copy(tabPosition = it)) }
        Label("Rows")
        ChipRow(listOf(0, 1, 2), c.tabRows, { if (it == 0) "Auto" else "$it" }) { set(c.copy(tabRows = it)) }
        ToggleRow("Show group names", null, c.showGroupNames) { set(c.copy(showGroupNames = it)) }
        ToggleRow("Slide to select", "Touch the tabs and slide your finger", c.slideToSelect) { set(c.copy(slideToSelect = it)) }
        Hint("Long-press a tab for its menu; long-press and drag to reorder.")
    }
    Card("App list") {
        ToggleRow("Group title", null, c.showGroupTitle) { set(c.copy(showGroupTitle = it)) }
        Label("Search bar")
        ChipRow(SearchMode.entries, c.searchMode, { if (it == SearchMode.ALWAYS) "Always" else "Swipe up to show" }) { set(c.copy(searchMode = it)) }
        ToggleRow("Swipe to switch groups", "Left/right over the apps. Pull down at the top closes the drawer.", c.swipeGroups) { set(c.copy(swipeGroups = it)) }
        Label("Columns · portrait")
        ChipRow(listOf(0, 3, 4, 5, 6, 7, 8), c.columnsPortrait, { if (it == 0) "Auto" else "$it" }) { set(c.copy(columnsPortrait = it)) }
        Label("Columns · landscape")
        ChipRow(listOf(0, 4, 5, 6, 7, 8, 9, 10), c.columnsLandscape, { if (it == 0) "Auto" else "$it" }) { set(c.copy(columnsLandscape = it)) }
        LabeledSlider("Row spacing", "${c.rowSpacing} dp", c.rowSpacing.toFloat(), 0f..40f) { set(c.copy(rowSpacing = it.roundToInt())) }
    }
    Card("Grouping & order") {
        ToggleRow("Auto-group by app type", "Off: new apps stay in Ungrouped", c.autoGroup) { set(c.copy(autoGroup = it)) }
        Label("Sort")
        ChipRow(SortMode.entries, c.sortMode, { if (it == SortMode.NAME) "A–Z" else "Manual (drag)" }) { set(c.copy(sortMode = it)) }
    }
}

@Composable
private fun IconsTab(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Presets") {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            IconPresets.forEach { p ->
                androidx.compose.material3.AssistChip(onClick = { set(p.apply(c)) }, label = { Text(p.name, fontSize = 12.sp, color = TextPrimary) })
            }
        }
    }
    Card("Background") {
        Label("Type")
        ChipRow(PlateType.entries, c.plateType, {
            when (it) { PlateType.NONE -> "None"; PlateType.FILL -> "Filled"; PlateType.OUTLINE -> "Outline"; PlateType.FILL_OUTLINE -> "Filled + outline" }
        }) { set(c.copy(plateType = it)) }
        Label("Shape")
        ChipRow(IconShape.entries, c.iconShape, { if (it == IconShape.ORIGINAL) "System" else prettyEnum(it) }) { set(c.copy(iconShape = it)) }
        if (c.plateType == PlateType.FILL || c.plateType == PlateType.FILL_OUTLINE) {
            Label("Fill colour")
            SwatchRow(PlateSwatches, c.themedPlateColor) { set(c.copy(themedPlateColor = it)) }
        }
        if (c.plateType == PlateType.OUTLINE || c.plateType == PlateType.FILL_OUTLINE) {
            LabeledSlider("Outline width", "%.1f".format(c.themedOutline), c.themedOutline, 0.3f..3f) { set(c.copy(themedOutline = (it * 10).roundToInt() / 10f)) }
            SwatchRow(OutlineSwatches, c.themedOutlineColor) { set(c.copy(themedOutlineColor = it)) }
        }
    }
    Card("Icon") {
        Label("Style")
        ChipRow(IconContent.entries, c.iconContent, { if (it == IconContent.FULL) "App icon" else "Glyph" }) { set(c.copy(iconContent = it)) }
        if (c.iconContent == IconContent.GLYPH) Hint("Single-colour logo: the app's own themed icon when it has one, otherwise cut out of its icon.")
        Label("Colour")
        ChipRow(IconColour.entries, c.iconColour, {
            when (it) {
                IconColour.ORIGINAL -> "Original"; IconColour.MUTED -> "Muted"; IconColour.GRAYSCALE -> "Grey"
                IconColour.WHITE -> "White"; IconColour.APP -> "App pastel"; IconColour.ACCENT -> "Accent"; IconColour.CUSTOM -> "Custom"
            }
        }) { set(c.copy(iconColour = it)) }
        if (c.iconColour == IconColour.CUSTOM) SwatchRow(TintSwatches, c.themedGlyphColor) { set(c.copy(themedGlyphColor = it)) }
        LabeledSlider("Size inside the shape", "${(c.iconScale * 100).roundToInt()}%", c.iconScale, 0.4f..1.2f) { set(c.copy(iconScale = it)) }
    }
    Card("Size & labels") {
        LabeledSlider("Icon size", "${c.iconSize} dp", c.iconSize.toFloat(), 32f..80f) { set(c.copy(iconSize = it.roundToInt())) }
        ToggleRow("Show app names", null, c.showAppNames) { set(c.copy(showAppNames = it)) }
        if (c.showAppNames) {
            LabeledSlider("Label size", "${c.labelSize} sp", c.labelSize.toFloat(), 8f..18f) { set(c.copy(labelSize = it.roundToInt())) }
            Label("Label lines")
            ChipRow(listOf(1, 2), c.labelLines, { "$it" }) { set(c.copy(labelLines = it)) }
        }
    }
}

@Composable
private fun FoldersTab(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Folder icon") {
        Label("Preview")
        ChipRow(FolderStyle.entries, c.folderStyle, {
            when (it) { FolderStyle.GRID4 -> "2×2"; FolderStyle.GRID9 -> "3×3"; FolderStyle.STACK -> "Stack"; FolderStyle.FIRST -> "First app" }
        }) { set(c.copy(folderStyle = it)) }
        Label("Background")
        ChipRow(FolderBg.entries, c.folderBg, { prettyEnum(it) }) { set(c.copy(folderBg = it)) }
        ToggleRow("Same shape as app icons", null, c.folderMatchIconShape) { set(c.copy(folderMatchIconShape = it)) }
        ToggleRow("App count badge", null, c.folderShowCount) { set(c.copy(folderShowCount = it)) }
        ToggleRow("Folders first", "Keep folders at the top of each group", c.foldersFirst) { set(c.copy(foldersFirst = it)) }
    }
    Card("Open folder") {
        ToggleRow("Open over the folder icon", "Off: open in the middle of the screen", c.folderAnchored) { set(c.copy(folderAnchored = it)) }
        Label("Columns")
        ChipRow(listOf(0, 2, 3, 4, 5, 6), c.folderColumns, { if (it == 0) "Auto" else "$it" }) { set(c.copy(folderColumns = it)) }
        ToggleRow("Same icon size & labels as the drawer", null, c.folderSameAsDrawer) { set(c.copy(folderSameAsDrawer = it)) }
        if (!c.folderSameAsDrawer) {
            LabeledSlider("Icon size", "${c.folderIconSize} dp", c.folderIconSize.toFloat(), 32f..80f) { set(c.copy(folderIconSize = it.roundToInt())) }
            ToggleRow("Show app names", null, c.folderShowNames) { set(c.copy(folderShowNames = it)) }
            if (c.folderShowNames) {
                LabeledSlider("Label size", "${c.folderLabelSize} sp", c.folderLabelSize.toFloat(), 8f..18f) { set(c.copy(folderLabelSize = it.roundToInt())) }
                Label("Label lines")
                ChipRow(listOf(1, 2), c.folderLabelLines, { "$it" }) { set(c.copy(folderLabelLines = it)) }
            }
        }
    }
}

@Composable
private fun LookTab(c: DrawerConfig, set: (DrawerConfig) -> Unit, blurSupported: Boolean) {
    Card("Colours") {
        Label("Accent")
        SwatchRow(TintSwatches, c.accentColor) { set(c.copy(accentColor = it)) }
        Label("Panel")
        SwatchRow(PanelSwatches, c.panelColor) { set(c.copy(panelColor = it)) }
        LabeledSlider("Panel opacity", "${(c.panelOpacity * 100).roundToInt()}%", c.panelOpacity, 0.3f..1f) { set(c.copy(panelOpacity = it)) }
    }
    Card("Drawer") {
        Label("Style")
        ChipRow(DrawerStyle.entries, c.drawerStyle, { if (it == DrawerStyle.CARD) "Floating card" else "Bottom sheet" }) { set(c.copy(drawerStyle = it)) }
        val sheet = c.drawerStyle == DrawerStyle.SHEET
        val bottom = if (c.marginBottom < 0) c.marginV else c.marginBottom
        if (!sheet) LabeledSlider("Side margin", "${c.marginH} dp", c.marginH.toFloat(), 0f..48f) { set(c.copy(marginH = it.roundToInt())) }
        LabeledSlider("Top margin", "${c.marginV} dp", c.marginV.toFloat(), 0f..400f) { set(c.copy(marginV = it.roundToInt(), marginBottom = bottom)) }
        if (!sheet) LabeledSlider("Bottom margin", "$bottom dp", bottom.toFloat(), 0f..400f) { set(c.copy(marginBottom = it.roundToInt())) }
        else Hint("A bottom sheet sits on the bottom edge across the full width.")
        LabeledSlider("Corner radius", "${c.cornerRadius} dp", c.cornerRadius.toFloat(), 0f..40f) { set(c.copy(cornerRadius = it.roundToInt())) }
        TextButton(onClick = { set(c.copy(marginH = 0, marginV = 0, marginBottom = 0, cornerRadius = 0)) }) { Text("Make fullscreen", color = Accent) }
    }
    Card("Border") {
        ChipRow(BorderStyle.entries, c.borderStyle, { prettyEnum(it) }) { set(c.copy(borderStyle = it)) }
        LabeledSlider("Width", if (c.borderWidth <= 0f) "Off" else "%.1f dp".format(c.borderWidth), c.borderWidth, 0f..4f) {
            set(c.copy(borderWidth = (it * 2).roundToInt() / 2f))
        }
    }
    Card("Behind the drawer") {
        ChipRow(BackgroundMode.entries, c.background, { prettyEnum(it) }, enabled = { it != BackgroundMode.BLUR || blurSupported }) { set(c.copy(background = it)) }
        if (!blurSupported) Hint("Blur needs Android 12+ with blur enabled (off in battery saver).")
        if (c.background == BackgroundMode.BLUR) LabeledSlider("Blur", "${c.blurRadius}", c.blurRadius.toFloat(), 5f..150f) { set(c.copy(blurRadius = it.roundToInt())) }
        if (c.background != BackgroundMode.NONE) LabeledSlider("Dim", "${(c.dimAmount * 100).roundToInt()}%", c.dimAmount, 0f..0.9f) { set(c.copy(dimAmount = it)) }
    }
}

@Composable
private fun MotionTab(c: DrawerConfig, set: (DrawerConfig) -> Unit) {
    Card("Opening") {
        ChipRow(listOf(OpenAnimation.NONE, OpenAnimation.FADE), effectiveAnimation(c.animation), { prettyEnum(it) }) { set(c.copy(animation = it)) }
        if (c.animation != OpenAnimation.NONE) {
            LabeledSlider("Duration", "${c.animationMs} ms", c.animationMs.toFloat(), 80f..600f) { set(c.copy(animationMs = (it / 10).roundToInt() * 10)) }
        }
        Hint("The drawer appears first, then the background blur/dim eases in.")
    }
    Card("Inside the drawer") {
        ToggleRow("Animations", "Group switching, icon press, app launch, folders", c.inAppAnimations) { set(c.copy(inAppAnimations = it)) }
    }
}

@Composable
private fun SystemTab(
    c: DrawerConfig, set: (DrawerConfig) -> Unit, allApps: List<AppEntry>, backupMsg: String?,
    onExport: () -> Unit, onImport: () -> Unit
) {
    Card("Speed") {
        ToggleRow("Keep loaded in memory", "Opens instantly. Shows a quiet notification you can hide.", c.keepAlive) { set(c.copy(keepAlive = it)) }
    }
    val hidden = allApps.filter { it.packageName in c.hiddenPackages }.distinctBy { it.packageName }
    Card("Hidden apps (${hidden.size})") {
        if (hidden.isEmpty()) Hint("Long-press an app → Hide. Hidden apps still show up in search.")
        hidden.forEach { a ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Image(a.icon, null, Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
                Spacer(Modifier.width(10.dp))
                Text(a.label, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { set(c.copy(hiddenPackages = c.hiddenPackages - a.packageName)) }) { Text("Unhide", color = Accent) }
            }
        }
    }
    Card("Backup") {
        Hint("Settings, groups, folders, names and order. Apps are matched by package name, so it also works on another phone.")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.material3.Button(onClick = onExport, colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Accent)) {
                Text("Export", color = Color.Black)
            }
            androidx.compose.material3.OutlinedButton(onClick = onImport) { Text("Import", color = Accent) }
        }
        backupMsg?.let { Spacer(Modifier.height(8.dp)); Text(it, color = TextPrimary, fontSize = 13.sp) }
        Hint("Importing replaces your current setup.")
    }
}

// ---------------------------------------------------------------- previews & building blocks

/** Close-up of real icons with the current look, on panel and on a wallpaper-like strip. */
@Composable
private fun IconStrip(c: DrawerConfig, apps: List<AppEntry>) {
    val iconFor = rememberIconProvider(c)
    val sample = apps.take(6)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CardBg)
            .border(1.dp, TextSecondary.copy(alpha = 0.15f), RoundedCornerShape(18.dp))
            .padding(vertical = 16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            sample.take(4).forEach { a ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(iconFor(a), null, Modifier.size(c.iconSize.dp.coerceAtMost(64.dp)))
                    if (c.showAppNames) Text(a.label, color = TextPrimary, fontSize = c.labelSize.sp, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(14.dp))
                .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF9C6ADE), Color(0xFF5E7FD6), Color(0xFFB9BCC9))))
                .padding(vertical = 10.dp)
        ) {
            sample.forEach { a -> Image(iconFor(a), null, Modifier.size(36.dp)) }
        }
    }
}

@Composable
private fun Card(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(SearchBg)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun Label(text: String) {
    Spacer(Modifier.height(10.dp))
    Text(text, color = TextSecondary, fontSize = 12.sp)
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun Hint(text: String) {
    Spacer(Modifier.height(6.dp))
    Text(text, color = TextSecondary.copy(alpha = 0.8f), fontSize = 11.sp, lineHeight = 14.sp)
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp)
            if (subtitle != null) Text(subtitle, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Accent)
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun <T> ChipRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    enabled: (T) -> Boolean = { true },
    onSelect: (T) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        options.forEach { opt ->
            FilterChip(
                selected = opt == selected,
                enabled = enabled(opt),
                onClick = { onSelect(opt) },
                label = { Text(label(opt), fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Accent.copy(alpha = 0.25f),
                    selectedLabelColor = TextPrimary,
                    labelColor = TextSecondary
                )
            )
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(valueText, fontSize = 12.sp)
    }
    Slider(
        value = value,
        onValueChange = onChange,
        valueRange = range,
        colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent)
    )
}

@Composable
private fun SwatchRow(swatches: List<Long>, selected: Long, onSelect: (Long) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        swatches.forEach { c ->
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(c))
                    .border(
                        width = if (c == selected) 2.dp else 1.dp,
                        color = if (c == selected) TextPrimary else TextSecondary.copy(alpha = 0.3f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(c) }
            )
        }
    }
}

/** Fullscreen settings page with a top bar; same slots as AlertDialog so the body stays unchanged. */
@Composable
private fun FullscreenPanel(
    onDismissRequest: () -> Unit,
    containerColor: Color,
    titleContentColor: Color,
    textContentColor: Color,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        androidx.compose.material3.Surface(
            color = containerColor,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    androidx.compose.material3.IconButton(onClick = onDismissRequest) {
                        androidx.compose.material3.Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = titleContentColor
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.material3.LocalContentColor provides titleContentColor,
                        androidx.compose.material3.LocalTextStyle provides androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    ) { Box(Modifier.weight(1f)) { title() } }
                    dismissButton()
                    confirmButton()
                }
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides textContentColor
                ) { Box(Modifier.weight(1f)) { text() } }
            }
        }
    }
}

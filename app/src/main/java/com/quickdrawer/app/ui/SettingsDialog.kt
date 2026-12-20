package com.quickdrawer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.BackgroundMode
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.IconFilter
import com.quickdrawer.app.data.IconShape
import com.quickdrawer.app.data.OpenAnimation
import com.quickdrawer.app.data.SortMode
import com.quickdrawer.app.data.IconStyle
import com.quickdrawer.app.data.GlyphColour
import com.quickdrawer.app.data.SearchMode
import com.quickdrawer.app.data.DrawerStyle
import com.quickdrawer.app.data.BorderStyle
import androidx.compose.runtime.remember
import com.quickdrawer.app.data.FolderStyle
import com.quickdrawer.app.data.FolderBg
import com.quickdrawer.app.data.TabPosition
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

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
    previewApps: List<com.quickdrawer.app.data.AppEntry> = emptyList(),
    allApps: List<com.quickdrawer.app.data.AppEntry> = emptyList()
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var replay by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(config.animation, config.animationMs) { replay++ }
    val context = androidx.compose.ui.platform.LocalContext.current
    var backupMsg by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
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
        containerColor = DialogBg,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("Settings") },
        text = {
            Column {
                if (tab != 5 && previewApps.isNotEmpty()) {
                    Box {
                        SettingsPreview(config, previewApps, replay, showOpenFolder = tab == 2)
                        androidx.compose.material3.TextButton(
                            onClick = { replay++ },
                            modifier = Modifier.align(Alignment.TopEnd)
                        ) { Text("▶ Replay", color = Color.White, fontSize = 11.sp) }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                androidx.compose.material3.PrimaryScrollableTabRow(
                    selectedTabIndex = tab,
                    edgePadding = 0.dp,
                    containerColor = Color.Transparent,
                    contentColor = Accent
                ) {
                    listOf("Layout", "Icons", "Folders", "Look", "Motion", "System").forEachIndexed { i, name ->
                        Tab(
                            selected = tab == i,
                            onClick = { tab = i },
                            text = { Text(name, fontSize = 12.sp, maxLines = 1) },
                            selectedContentColor = Accent,
                            unselectedContentColor = TextSecondary
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    when (tab) {
                        0 -> {
                        SectionTitle("Tabs position")
                        ChipRow(
                            options = TabPosition.entries,
                            selected = config.tabPosition,
                            label = { prettyEnum(it) },
                            onSelect = { onConfigChange(config.copy(tabPosition = it)) }
                        )

                        ToggleRow("Slide to select", "Touch the tabs and slide your finger to switch", config.slideToSelect) {
                            onConfigChange(config.copy(slideToSelect = it))
                        }

                        Spacer(Modifier.height(10.dp))
                Text("Tab rows", color = TextPrimary, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                ChipRow(
                    options = listOf(0, 1, 2),
                    selected = config.tabRows,
                    label = { if (it == 0) "Auto" else "$it" },
                    onSelect = { onConfigChange(config.copy(tabRows = it)) }
                )
                Text("Auto uses two rows only when the tabs get cramped. Long-press a tab and drag to reorder groups.", fontSize = 11.sp)
                ToggleRow("Swipe to switch groups", "Swipe left/right over the apps. Pull down at the top of the list to close the drawer.", config.swipeGroups) {
                    onConfigChange(config.copy(swipeGroups = it))
                }
                Spacer(Modifier.height(10.dp))
                Text("Search bar", color = TextPrimary, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                ChipRow(
                    options = SearchMode.entries,
                    selected = config.searchMode,
                    label = { if (it == SearchMode.ALWAYS) "Always shown" else "Swipe up to show" },
                    onSelect = { onConfigChange(config.copy(searchMode = it)) }
                )
                val hidden = allApps.filter { it.packageName in config.hiddenPackages }.distinctBy { it.packageName }
                SectionTitle("Hidden apps (${hidden.size})")
                if (hidden.isEmpty()) Text("Long-press an app and choose Hide. Hidden apps still show up in search.", fontSize = 11.sp)
                hidden.forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        androidx.compose.foundation.Image(a.icon, null, Modifier.size(32.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)))
                        Spacer(Modifier.size(10.dp))
                        Text(a.label, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        androidx.compose.material3.TextButton(onClick = {
                            onConfigChange(config.copy(hiddenPackages = config.hiddenPackages - a.packageName))
                        }) { Text("Unhide", color = Accent) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                ToggleRow("Group title above apps", null, config.showGroupTitle) {
                    onConfigChange(config.copy(showGroupTitle = it))
                }
                ToggleRow("Show group names", "Off: tabs show icons only", config.showGroupNames) {
                            onConfigChange(config.copy(showGroupNames = it))
                        }

                        Spacer(Modifier.height(14.dp))
                        SectionTitle("Grouping & order")
                        ToggleRow("Auto-group by app type", "Off: apps stay in Ungrouped until you move them", config.autoGroup) {
                            onConfigChange(config.copy(autoGroup = it))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Sort apps", color = TextPrimary, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        ChipRow(
                            options = SortMode.entries,
                            selected = config.sortMode,
                            label = { if (it == SortMode.NAME) "A–Z" else "Manual (drag)" },
                            onSelect = { onConfigChange(config.copy(sortMode = it)) }
                        )
                        Text("Long-press an icon and drag: onto a tab to move it there, between icons to reorder (Manual).", fontSize = 11.sp)


                        }
                        1 -> {
                        SectionTitle("App icons")
                        ChipRow(
                            options = IconStyle.entries,
                            selected = config.iconStyle,
                            label = { if (it == IconStyle.ORIGINAL) "Original" else "Themed" },
                            onSelect = { onConfigChange(config.copy(iconStyle = it)) }
                        )
                        Spacer(Modifier.height(6.dp))
                        if (config.iconStyle == IconStyle.ORIGINAL) {
                            Text("Filter", color = TextPrimary, fontSize = 13.sp)
                            Spacer(Modifier.height(4.dp))
                            ChipRow(
                                options = IconFilter.entries,
                                selected = config.iconFilter,
                                label = { prettyEnum(it) },
                                onSelect = { onConfigChange(config.copy(iconFilter = it)) }
                            )
                            if (config.iconFilter == IconFilter.TINTED) {
                                Spacer(Modifier.height(6.dp))
                                SwatchRow(TintSwatches, config.iconTint) { onConfigChange(config.copy(iconTint = it)) }
                            }
                        } else {
                            Text("Single-colour glyphs from each app (its own themed icon when it has one).", fontSize = 11.sp)
                            Spacer(Modifier.height(8.dp))
                            Text("Presets", color = TextPrimary, fontSize = 13.sp)
                            Spacer(Modifier.height(4.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                ThemedPresets.forEach { pr ->
                                    androidx.compose.material3.AssistChip(
                                        onClick = { onConfigChange(pr.apply(config)) },
                                        label = { Text(pr.name, fontSize = 12.sp, color = TextPrimary) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Glyph colour", color = TextPrimary, fontSize = 13.sp)
                            Spacer(Modifier.height(4.dp))
                            ChipRow(
                                options = GlyphColour.entries,
                                selected = config.themedGlyph,
                                label = { when (it) { GlyphColour.WHITE -> "White"; GlyphColour.APP -> "App colour"; GlyphColour.ACCENT -> "Accent"; GlyphColour.CUSTOM -> "Custom" } },
                                onSelect = { onConfigChange(config.copy(themedGlyph = it)) }
                            )
                            if (config.themedGlyph == GlyphColour.CUSTOM) {
                                Spacer(Modifier.height(6.dp))
                                SwatchRow(TintSwatches, config.themedGlyphColor) { onConfigChange(config.copy(themedGlyphColor = it)) }
                            }
                            LabeledSlider(
                                label = "Glyph size",
                                valueText = "${(config.themedGlyphScale * 100).roundToInt()}%",
                                value = config.themedGlyphScale,
                                range = 0.4f..1.2f,
                                onChange = { onConfigChange(config.copy(themedGlyphScale = it)) }
                            )
                            ToggleRow("Background plate", null, config.themedPlate) {
                                onConfigChange(config.copy(themedPlate = it))
                            }
                            if (config.themedPlate) {
                                Spacer(Modifier.height(6.dp))
                                SwatchRow(PlateSwatches, config.themedPlateColor) { onConfigChange(config.copy(themedPlateColor = it)) }
                            }
                            LabeledSlider(
                                label = "Outline",
                                valueText = if (config.themedOutline <= 0f) "Off" else "%.1f".format(config.themedOutline),
                                value = config.themedOutline,
                                range = 0f..3f,
                                onChange = { onConfigChange(config.copy(themedOutline = (it * 10).roundToInt() / 10f)) }
                            )
                            if (config.themedOutline > 0f) {
                                SwatchRow(OutlineSwatches, config.themedOutlineColor) { onConfigChange(config.copy(themedOutlineColor = it)) }
                            }
                            Text("The icon Shape below sets the plate's shape.", fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Shape", color = TextPrimary, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        ChipRow(
                            options = IconShape.entries,
                            selected = config.iconShape,
                            label = { prettyEnum(it) },
                            onSelect = { onConfigChange(config.copy(iconShape = it)) }
                        )
                        Spacer(Modifier.height(14.dp))
                        SectionTitle("Size & spacing")
                        LabeledSlider(
                            label = "Icon size",
                            valueText = "${config.iconSize} dp",
                            value = config.iconSize.toFloat(),
                            range = 32f..80f,
                            onChange = { onConfigChange(config.copy(iconSize = it.roundToInt())) }
                        )
                        LabeledSlider(
                            label = "Label size",
                            valueText = "${config.labelSize} sp",
                            value = config.labelSize.toFloat(),
                            range = 8f..18f,
                            onChange = { onConfigChange(config.copy(labelSize = it.roundToInt())) }
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("Label lines", color = TextPrimary, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        ChipRow(
                            options = listOf(1, 2),
                            selected = config.labelLines,
                            label = { "$it" },
                            onSelect = { onConfigChange(config.copy(labelLines = it)) }
                        )
                        LabeledSlider(
                            label = "Row spacing",
                            valueText = "${config.rowSpacing} dp",
                            value = config.rowSpacing.toFloat(),
                            range = 0f..40f,
                            onChange = { onConfigChange(config.copy(rowSpacing = it.roundToInt())) }
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Columns, portrait", color = TextPrimary, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        ChipRow(
                            options = listOf(0, 3, 4, 5, 6, 7, 8),
                            selected = config.columnsPortrait,
                            label = { if (it == 0) "Auto" else "$it" },
                            onSelect = { onConfigChange(config.copy(columnsPortrait = it)) }
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Columns, landscape", color = TextPrimary, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        ChipRow(
                            options = listOf(0, 4, 5, 6, 7, 8, 9, 10),
                            selected = config.columnsLandscape,
                            label = { if (it == 0) "Auto" else "$it" },
                            onSelect = { onConfigChange(config.copy(columnsLandscape = it)) }
                        )
                        Text("Auto fits as many as the icon size allows.", fontSize = 11.sp)

                        Spacer(Modifier.height(6.dp))
                        ToggleRow("Show app names", null, config.showAppNames) {
                            onConfigChange(config.copy(showAppNames = it))
                        }


                        }
                        2 -> {
                        SectionTitle("Folder icon")
                        Text("Preview", color = TextPrimary, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        ChipRow(
                            options = FolderStyle.entries,
                            selected = config.folderStyle,
                            label = { when (it) { FolderStyle.GRID4 -> "2×2"; FolderStyle.GRID9 -> "3×3"; FolderStyle.STACK -> "Stack"; FolderStyle.FIRST -> "First app" } },
                            onSelect = { onConfigChange(config.copy(folderStyle = it)) }
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Background", color = TextPrimary, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        ChipRow(
                            options = FolderBg.entries,
                            selected = config.folderBg,
                            label = { prettyEnum(it) },
                            onSelect = { onConfigChange(config.copy(folderBg = it)) }
                        )
                        ToggleRow("Same shape as app icons", null, config.folderMatchIconShape) {
                            onConfigChange(config.copy(folderMatchIconShape = it))
                        }
                        ToggleRow("Show app count badge", null, config.folderShowCount) {
                            onConfigChange(config.copy(folderShowCount = it))
                        }
                        ToggleRow("Open over the folder icon", "Off: open in the middle of the screen", config.folderAnchored) {
                            onConfigChange(config.copy(folderAnchored = it))
                        }
                        ToggleRow("Folders first", "Keep folders at the top of each group", config.foldersFirst) {
                            onConfigChange(config.copy(foldersFirst = it))
                        }

                        Spacer(Modifier.height(14.dp))
                        SectionTitle("Open folder")
                        ToggleRow("Same icons as the drawer", "Use the icon size and labels from the Icons tab", config.folderSameAsDrawer) {
                            onConfigChange(config.copy(folderSameAsDrawer = it))
                        }
                        if (!config.folderSameAsDrawer) {
                            LabeledSlider(
                                label = "Icon size",
                                valueText = "${config.folderIconSize} dp",
                                value = config.folderIconSize.toFloat(),
                                range = 32f..80f,
                                onChange = { onConfigChange(config.copy(folderIconSize = it.roundToInt())) }
                            )
                            LabeledSlider(
                                label = "Label size",
                                valueText = "${config.folderLabelSize} sp",
                                value = config.folderLabelSize.toFloat(),
                                range = 8f..18f,
                                onChange = { onConfigChange(config.copy(folderLabelSize = it.roundToInt())) }
                            )
                            Spacer(Modifier.height(6.dp))
                            Text("Label lines", color = TextPrimary, fontSize = 13.sp)
                            Spacer(Modifier.height(4.dp))
                            ChipRow(
                                options = listOf(1, 2),
                                selected = config.folderLabelLines,
                                label = { "$it" },
                                onSelect = { onConfigChange(config.copy(folderLabelLines = it)) }
                            )
                            ToggleRow("Show app names", null, config.folderShowNames) {
                                onConfigChange(config.copy(folderShowNames = it))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Columns", color = TextPrimary, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        ChipRow(
                            options = listOf(0, 2, 3, 4, 5, 6),
                            selected = config.folderColumns,
                            label = { if (it == 0) "Auto" else "$it" },
                            onSelect = { onConfigChange(config.copy(folderColumns = it)) }
                        )
                        }
                        3 -> {
                        SectionTitle("Border")
                ChipRow(
                    options = BorderStyle.entries,
                    selected = config.borderStyle,
                    label = { prettyEnum(it) },
                    onSelect = { onConfigChange(config.copy(borderStyle = it)) }
                )
                LabeledSlider(
                    label = "Width",
                    valueText = if (config.borderWidth <= 0f) "Off" else "${"%.1f".format(config.borderWidth)} dp",
                    value = config.borderWidth,
                    range = 0f..4f,
                    onChange = { onConfigChange(config.copy(borderWidth = (it * 2).roundToInt() / 2f)) }
                )
                Spacer(Modifier.height(14.dp))
                SectionTitle("Drawer style")
                ChipRow(
                    options = DrawerStyle.entries,
                    selected = config.drawerStyle,
                    label = { if (it == DrawerStyle.CARD) "Floating card" else "Bottom sheet" },
                    onSelect = { onConfigChange(config.copy(drawerStyle = it)) }
                )
                Spacer(Modifier.height(14.dp))
                SectionTitle("Drawer size")
                val sheet = config.drawerStyle == DrawerStyle.SHEET
                val bottomMargin = if (config.marginBottom < 0) config.marginV else config.marginBottom
                if (sheet) Text("Bottom sheet sits on the bottom edge across the full width, so only the top margin applies.", fontSize = 11.sp)
                if (!sheet) LabeledSlider(
                    label = "Side margin",
                    valueText = "${config.marginH} dp",
                    value = config.marginH.toFloat(),
                    range = 0f..48f,
                    onChange = { onConfigChange(config.copy(marginH = it.roundToInt())) }
                )
                LabeledSlider(
                    label = "Top margin",
                    valueText = "${config.marginV} dp",
                    value = config.marginV.toFloat(),
                    range = 0f..400f,
                    onChange = { onConfigChange(config.copy(marginV = it.roundToInt(), marginBottom = bottomMargin)) }
                )
                if (!sheet) LabeledSlider(
                    label = "Bottom margin",
                    valueText = "$bottomMargin dp",
                    value = bottomMargin.toFloat(),
                    range = 0f..400f,
                    onChange = { onConfigChange(config.copy(marginBottom = it.roundToInt())) }
                )
                LabeledSlider(
                    label = "Corner radius",
                    valueText = "${config.cornerRadius} dp",
                    value = config.cornerRadius.toFloat(),
                    range = 0f..40f,
                    onChange = { onConfigChange(config.copy(cornerRadius = it.roundToInt())) }
                )
                TextButton(onClick = { onConfigChange(config.copy(marginH = 0, marginV = 0, marginBottom = 0, cornerRadius = 0)) }) {
                    Text("Fullscreen", color = Accent)
                }
                Spacer(Modifier.height(14.dp))
                SectionTitle("Accent color")
                        SwatchRow(TintSwatches, config.accentColor) { onConfigChange(config.copy(accentColor = it)) }
                        Spacer(Modifier.height(14.dp))
                        SectionTitle("Panel color")
                        SwatchRow(PanelSwatches, config.panelColor) { onConfigChange(config.copy(panelColor = it)) }
                        Spacer(Modifier.height(14.dp))
                        SectionTitle("Background")
                        ChipRow(
                            options = BackgroundMode.entries,
                            selected = config.background,
                            label = { prettyEnum(it) },
                            enabled = { it != BackgroundMode.BLUR || blurSupported },
                            onSelect = { onConfigChange(config.copy(background = it)) }
                        )
                        if (!blurSupported) {
                            Text(
                                "Blur needs Android 12+ with blur enabled (off in battery saver or if disabled in developer options).",
                                fontSize = 11.sp
                            )
                        }

                        if (config.background == BackgroundMode.BLUR) {
                            LabeledSlider(
                                label = "Blur strength",
                                valueText = "${config.blurRadius}",
                                value = config.blurRadius.toFloat(),
                                range = 5f..150f,
                                onChange = { onConfigChange(config.copy(blurRadius = it.roundToInt())) }
                            )
                        }
                        if (config.background != BackgroundMode.NONE) {
                            LabeledSlider(
                                label = "Dim",
                                valueText = "${(config.dimAmount * 100).roundToInt()}%",
                                value = config.dimAmount,
                                range = 0f..0.9f,
                                onChange = { onConfigChange(config.copy(dimAmount = it)) }
                            )
                        }
                        LabeledSlider(
                            label = "Panel opacity",
                            valueText = "${(config.panelOpacity * 100).roundToInt()}%",
                            value = config.panelOpacity,
                            range = 0.3f..1f,
                            onChange = { onConfigChange(config.copy(panelOpacity = it)) }
                        )

                        }
                        4 -> {
                        SectionTitle("Open animation")
                        ChipRow(
                            options = listOf(OpenAnimation.NONE, OpenAnimation.FADE),
                            selected = effectiveAnimation(config.animation),
                            label = { prettyEnum(it) },
                            onSelect = { onConfigChange(config.copy(animation = it)) }
                        )
                        if (config.animation != OpenAnimation.NONE) {
                            LabeledSlider(
                                label = "Duration",
                                valueText = "${config.animationMs} ms",
                                value = config.animationMs.toFloat(),
                                range = 80f..600f,
                                onChange = { onConfigChange(config.copy(animationMs = (it / 10).roundToInt() * 10)) }
                            )
                        }

                        ToggleRow("In-app animations", "Group switching, icon press and app launch", config.inAppAnimations) {
                            onConfigChange(config.copy(inAppAnimations = it))
                        }


                        }
                        else -> {
                            SectionTitle("Speed")
                            ToggleRow("Keep loaded in memory", "Opens instantly. Shows a quiet notification you can hide in its notification settings.", config.keepAlive) {
                                onConfigChange(config.copy(keepAlive = it))
                            }
                            Spacer(Modifier.height(14.dp))
                            SectionTitle("Backup")
                            Text("Everything: settings, groups, icons, folders and app order. Apps are matched by package name, so a backup also works on another phone.", fontSize = 12.sp)
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                androidx.compose.material3.Button(
                                    onClick = { exportLauncher.launch("the-apps-backup.json") },
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Accent)
                                ) { Text("Export", color = Color.Black) }
                                androidx.compose.material3.OutlinedButton(
                                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                                ) { Text("Import", color = Accent) }
                            }
                            backupMsg?.let {
                                Spacer(Modifier.height(10.dp))
                                Text(it, color = TextPrimary, fontSize = 13.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Importing replaces your current setup.", fontSize = 11.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = Accent) }
        },
        dismissButton = {
            Text("v$appVersion", fontSize = 11.sp, color = TextSecondary)
        }
    )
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

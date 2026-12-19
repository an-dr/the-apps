package com.quickdrawer.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.CategoryDef
import com.quickdrawer.app.data.CategoryIds
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.TabPosition
import java.util.UUID

internal val CardBg = Color(0xF2161922)
internal val RailBg = Color(0xFF10131B)
internal val SearchBg = Color(0xFF222736)
internal val Accent = Color(0xFF7AA2F7)
internal val TextPrimary = Color(0xFFE6EAF5)
internal val TextSecondary = Color(0xFF9AA3B8)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerScreen(
    apps: List<AppEntry>,
    isLoading: Boolean,
    config: DrawerConfig,
    onConfigChange: (DrawerConfig) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenAppInfo: (AppEntry) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    blurSupported: Boolean = false
) {
    var showSettings by remember { mutableStateOf(false) }
    var selectedCategoryId by remember { mutableStateOf(CategoryIds.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var appForMenu by remember { mutableStateOf<AppEntry?>(null) }
    var showAddCategory by remember { mutableStateOf(false) }
    var categoryToManage by remember { mutableStateOf<CategoryDef?>(null) }

    val validCategoryIds = remember(config.categories) { config.categories.map { it.id }.toSet() }

    val filteredApps = remember(apps, selectedCategoryId, searchQuery, config) {
        val visible = apps.filterNot { it.packageName in config.hiddenPackages }
        val byQuery = if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            visible.filter { it.label.lowercase().contains(q) }
        } else if (selectedCategoryId == CategoryIds.ALL) {
            visible
        } else {
            visible.filter { app ->
                val assigned = config.appOverrides[app.packageName]
                    ?.takeIf { it in validCategoryIds }
                    ?: app.defaultCategoryId
                assigned == selectedCategoryId
            }
        }
        byQuery
    }

    // Full-screen scrim: tap outside card to dismiss
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .fillMaxHeight(0.78f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {} // absorb clicks inside card
                ),
            shape = RoundedCornerShape(24.dp),
            color = CardBg.copy(alpha = config.panelOpacity),
            tonalElevation = 8.dp,
            shadowElevation = 16.dp
        ) {
            val vertical = config.tabPosition == TabPosition.LEFT || config.tabPosition == TabPosition.RIGHT
            run {
                val rail: @Composable () -> Unit = {
                    CategoryRail(
                        vertical = vertical,
                        slideToSelect = config.slideToSelect,
                        categories = config.categories,
                        selectedId = if (searchQuery.isNotBlank()) "" else selectedCategoryId,
                        onSelect = {
                            searchQuery = ""
                            selectedCategoryId = it.id
                        },
                        onLongPress = { cat ->
                            if (!cat.isBuiltIn) categoryToManage = cat
                        },
                        onAddClick = { showAddCategory = true }
                    )
                }

                val gridPane: @Composable (Modifier) -> Unit = { paneModifier ->
                    Column(
                        modifier = paneModifier
                            .padding(12.dp)
                    ) {
                        // Top bar: Search + rail swap + refresh
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SearchField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(4.dp))
                            IconButton(
                                onClick = { showSettings = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = "Refresh app list",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        if (isLoading) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Accent)
                            }
                        } else if (filteredApps.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (searchQuery.isNotBlank()) "No matching apps" else "No apps in this group",
                                    color = TextSecondary,
                                    fontSize = 14.sp
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(if (vertical) 4 else 5),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = filteredApps,
                                    key = { "${it.packageName}/${it.activityName}" }
                                ) { app ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .combinedClickable(
                                                onClick = { onLaunchApp(app) },
                                                onLongClick = { appForMenu = app }
                                            )
                                            .padding(vertical = 6.dp, horizontal = 2.dp)
                                    ) {
                                        Image(
                                            bitmap = app.icon,
                                            contentDescription = app.label,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            text = app.label,
                                            color = TextPrimary,
                                            fontSize = 11.sp,
                                            lineHeight = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                when (config.tabPosition) {
                    TabPosition.LEFT -> Row(Modifier.fillMaxSize()) { rail(); gridPane(Modifier.weight(1f).fillMaxHeight()) }
                    TabPosition.RIGHT -> Row(Modifier.fillMaxSize()) { gridPane(Modifier.weight(1f).fillMaxHeight()); rail() }
                    TabPosition.TOP -> Column(Modifier.fillMaxSize()) { rail(); gridPane(Modifier.weight(1f).fillMaxWidth()) }
                    TabPosition.BOTTOM -> Column(Modifier.fillMaxSize()) { gridPane(Modifier.weight(1f).fillMaxWidth()); rail() }
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            config = config,
            blurSupported = blurSupported,
            onConfigChange = onConfigChange,
            onDismiss = { showSettings = false }
        )
    }

    // Long-press app dialog: reassign category or open App Info
    appForMenu?.let { app ->
        val assignableCategories = config.categories.filter { it.id != CategoryIds.ALL }
        val currentCatId = config.appOverrides[app.packageName]
            ?.takeIf { it in validCategoryIds }
            ?: app.defaultCategoryId

        AlertDialog(
            onDismissRequest = { appForMenu = null },
            containerColor = Color(0xFF1D2230),
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        bitmap = app.icon,
                        contentDescription = null,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 17.sp)
                }
            },
            text = {
                Column {
                    Text("Move to group:", fontSize = 12.sp, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.height(210.dp)) {
                        items(assignableCategories) { cat ->
                            val isSelected = cat.id == currentCatId
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) Accent.copy(alpha = 0.2f) else Color.Transparent)
                                    .clickable {
                                        val updated = config.appOverrides.toMutableMap()
                                        updated[app.packageName] = cat.id
                                        onConfigChange(config.copy(appOverrides = updated))
                                        appForMenu = null
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    iconForKey(cat.iconKey),
                                    contentDescription = null,
                                    tint = if (isSelected) Accent else TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    cat.name,
                                    color = if (isSelected) TextPrimary else TextSecondary,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = Color(0xFF2E3548), modifier = Modifier.padding(vertical = 6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                appForMenu = null
                                onOpenAppInfo(app)
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("App Info", color = TextPrimary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { appForMenu = null }) {
                    Text("Close", color = Accent)
                }
            }
        )
    }

    // Add custom category dialog
    if (showAddCategory) {
        AddCategoryDialog(
            onDismiss = { showAddCategory = false },
            onCreate = { name, iconKey ->
                val newCat = CategoryDef(
                    id = "custom_${UUID.randomUUID().toString().take(8)}",
                    name = name.trim(),
                    iconKey = iconKey,
                    isBuiltIn = false
                )
                onConfigChange(config.copy(categories = config.categories + newCat))
                selectedCategoryId = newCat.id
                showAddCategory = false
            }
        )
    }

    // Delete custom category dialog
    categoryToManage?.let { cat ->
        AlertDialog(
            onDismissRequest = { categoryToManage = null },
            containerColor = Color(0xFF1D2230),
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Delete \"${cat.name}\"?") },
            text = { Text("Apps in this group will return to their default categories.") },
            confirmButton = {
                TextButton(onClick = {
                    val remaining = config.categories.filterNot { it.id == cat.id }
                    val cleanedOverrides = config.appOverrides.filterValues { it != cat.id }
                    onConfigChange(config.copy(categories = remaining, appOverrides = cleanedOverrides))
                    if (selectedCategoryId == cat.id) selectedCategoryId = CategoryIds.ALL
                    categoryToManage = null
                }) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color(0xFFF7768E), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete", color = Color(0xFFF7768E))
                }
            },
            dismissButton = {
                TextButton(onClick = { categoryToManage = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(SearchBg)
            .padding(horizontal = 12.dp)
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text("Search apps...", color = TextSecondary, fontSize = 14.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = TextPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(Accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Clear",
                tint = TextSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onValueChange("") }
            )
        }
    }
}

@Composable
private fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf("folder") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1D2230),
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("New Group") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Group name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("Icon:", fontSize = 12.sp, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(86.dp)
                ) {
                    items(SelectableIconKeys) { key ->
                        val isSelected = key == selectedIcon
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) Accent.copy(alpha = 0.25f) else SearchBg)
                                .clickable { selectedIcon = key }
                        ) {
                            Icon(
                                iconForKey(key),
                                contentDescription = key,
                                tint = if (isSelected) Accent else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onCreate(name, selectedIcon) }
            ) {
                Text("Create", color = if (name.isNotBlank()) Accent else TextSecondary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

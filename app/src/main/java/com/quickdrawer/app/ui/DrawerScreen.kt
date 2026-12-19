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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import com.quickdrawer.app.data.OpenAnimation
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    onLaunchApp: (AppEntry, Rect?) -> Unit,
    onOpenAppInfo: (AppEntry) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    blurSupported: Boolean = false,
    appVersion: String = ""
) {
    var showSettings by remember { mutableStateOf(false) }
    var selectedCategoryId by remember { mutableStateOf(CategoryIds.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var appForMenu by remember { mutableStateOf<AppEntry?>(null) }
    var showAddCategory by remember { mutableStateOf(false) }
    var categoryToManage by remember { mutableStateOf<CategoryDef?>(null) }

    val validCategoryIds = remember(config.categories) { config.categories.map { it.id }.toSet() }

    fun appsFor(catId: String, query: String): List<AppEntry> {
        val visible = apps.filterNot { it.packageName in config.hiddenPackages }
        return if (query.isNotBlank()) {
            val q = query.trim().lowercase()
            visible.filter { it.label.lowercase().contains(q) }
        } else if (catId == CategoryIds.ALL) {
            visible
        } else {
            visible.filter { app ->
                val assigned = config.appOverrides[app.packageName]
                    ?.takeIf { it in validCategoryIds }
                    ?: app.defaultCategoryId
                assigned == catId
            }
        }
    }

    val iconFilter = remember(config.iconFilter, config.iconTint) { iconColorFilter(config.iconFilter, config.iconTint) }
    val appIconShape = remember(config.iconShape) { iconShape(config.iconShape) }

    // Appearance animation: enter on first frame, play exit before dismissing
    var shown by remember { mutableStateOf(false) }
    val animScope = rememberCoroutineScope()
    LaunchedEffect(Unit) { shown = true }
    val animatedDismiss: () -> Unit = {
        if (config.animation == OpenAnimation.NONE) onDismiss() else {
            shown = false
            animScope.launch { delay(config.animationMs.toLong()); onDismiss() }
        }
    }

    // Full-screen scrim: tap outside card to dismiss
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = animatedDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = shown || config.animation == OpenAnimation.NONE,
            enter = drawerEnter(config.animation, config.animationMs, config.tabPosition),
            exit = drawerExit(config.animation, config.animationMs, config.tabPosition)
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
                        showNames = config.showGroupNames,
                        animate = config.inAppAnimations,
                        onLongPress = { cat -> categoryToManage = cat },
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

                        val anim = config.inAppAnimations
                        AnimatedContent(
                            targetState = Triple(isLoading, selectedCategoryId, searchQuery.isNotBlank()),
                            transitionSpec = {
                                if (!anim) {
                                    EnterTransition.None togetherWith ExitTransition.None
                                } else {
                                    val from = config.categories.indexOfFirst { it.id == initialState.second }
                                    val to = config.categories.indexOfFirst { it.id == targetState.second }
                                    val dir = if (to >= from) 1 else -1
                                    val spec = tween<IntOffset>(240, easing = FastOutSlowInEasing)
                                    if (vertical) {
                                        (slideInVertically(spec) { dir * it / 6 } + fadeIn(tween(200, 40))) togetherWith
                                            (slideOutVertically(spec) { -dir * it / 6 } + fadeOut(tween(120)))
                                    } else {
                                        (slideInHorizontally(spec) { dir * it / 6 } + fadeIn(tween(200, 40))) togetherWith
                                            (slideOutHorizontally(spec) { -dir * it / 6 } + fadeOut(tween(120)))
                                    }
                                }
                            },
                            label = "groupChange",
                            modifier = Modifier.fillMaxSize()
                        ) { (loading, catId, searching) ->
                        val list = remember(apps, catId, searching, searchQuery, config) {
                            appsFor(catId, if (searching) searchQuery else "")
                        }
                        if (loading) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Accent)
                            }
                        } else if (list.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (searching) "No matching apps" else "No apps in this group",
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
                                    items = list,
                                    key = { "${it.packageName}/${it.activityName}" }
                                ) { app ->
                                    var iconBounds by remember { mutableStateOf<Rect?>(null) }
                                    val interaction = remember { MutableInteractionSource() }
                                    val pressed by interaction.collectIsPressedAsState()
                                    var launching by remember { mutableStateOf(false) }
                                    val scale by animateFloatAsState(
                                        targetValue = when {
                                            !anim -> 1f
                                            launching -> 1.18f
                                            pressed -> 0.86f
                                            else -> 1f
                                        },
                                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 900f),
                                        label = "iconScale"
                                    )
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .then(if (anim) Modifier.animateItem() else Modifier)
                                            .clip(RoundedCornerShape(14.dp))
                                            .combinedClickable(
                                                interactionSource = interaction,
                                                indication = LocalIndication.current,
                                                onClick = {
                                                    if (anim) {
                                                        launching = true
                                                        animScope.launch {
                                                            delay(110)
                                                            onLaunchApp(app, iconBounds)
                                                        }
                                                    } else onLaunchApp(app, iconBounds)
                                                },
                                                onLongClick = { appForMenu = app }
                                            )
                                            .padding(vertical = 6.dp, horizontal = 2.dp)
                                    ) {
                                        Image(
                                            bitmap = app.icon,
                                            contentDescription = app.label,
                                            colorFilter = iconFilter,
                                            modifier = Modifier
                                                .onGloballyPositioned { iconBounds = it.boundsInWindow() }
                                                .graphicsLayer { scaleX = scale; scaleY = scale }
                                                .size(46.dp)
                                                .clip(appIconShape)
                                        )
                                        if (config.showAppNames) {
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
    }

    BackHandler(onBack = animatedDismiss)

    if (showSettings) {
        SettingsDialog(
            config = config,
            blurSupported = blurSupported,
            appVersion = appVersion,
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
                                    cat.name.ifBlank { "(unnamed)" },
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

    // Create / edit group dialog
    if (showAddCategory || categoryToManage != null) {
        val editing = categoryToManage
        GroupEditDialog(
            existing = editing,
            onDismiss = { showAddCategory = false; categoryToManage = null },
            onSave = { name, iconKey ->
                if (editing == null) {
                    val newCat = CategoryDef(
                        id = "custom_${UUID.randomUUID().toString().take(8)}",
                        name = name,
                        iconKey = iconKey,
                        isBuiltIn = false
                    )
                    onConfigChange(config.copy(categories = config.categories + newCat))
                    selectedCategoryId = newCat.id
                } else {
                    onConfigChange(config.copy(categories = config.categories.map {
                        if (it.id == editing.id) it.copy(name = name, iconKey = iconKey) else it
                    }))
                }
                showAddCategory = false; categoryToManage = null
            },
            onDelete = if (editing != null && !editing.isBuiltIn) {
                {
                    val remaining = config.categories.filterNot { it.id == editing.id }
                    val cleanedOverrides = config.appOverrides.filterValues { it != editing.id }
                    onConfigChange(config.copy(categories = remaining, appOverrides = cleanedOverrides))
                    if (selectedCategoryId == editing.id) selectedCategoryId = CategoryIds.ALL
                    categoryToManage = null
                }
            } else null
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

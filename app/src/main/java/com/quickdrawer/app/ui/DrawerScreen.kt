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
import androidx.compose.material.icons.rounded.MoreVert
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
import com.quickdrawer.app.data.dashRowsFor
import com.quickdrawer.app.data.dashAtBottomFor
import com.quickdrawer.app.data.CategoryDef
import com.quickdrawer.app.data.CategoryIds
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.TabPosition
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.foundation.shape.CircleShape
import com.quickdrawer.app.data.DrawerStyle
import com.quickdrawer.app.data.SearchMode
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.Velocity
import com.quickdrawer.app.data.BorderStyle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.ui.platform.LocalLayoutDirection
import com.quickdrawer.app.data.FolderDef
import androidx.compose.material.icons.rounded.Edit
import com.quickdrawer.app.data.SortMode
import com.quickdrawer.app.data.IconShape
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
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


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerScreen(
    apps: List<AppEntry>,
    isLoading: Boolean,
    config: DrawerConfig,
    onConfigChange: (DrawerConfig) -> Unit,
    onLaunchApp: (AppEntry, Rect?) -> Unit,
    onLaunchSplit: (AppEntry) -> Unit = {},
    onAddWidget: (groupId: String, info: android.appwidget.AppWidgetProviderInfo) -> Unit = { _, _ -> },
    onOpenAppInfo: (AppEntry) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    blurSupported: Boolean = false,
    appVersion: String = "",
    onExport: () -> String = { "" },
    onImport: (String) -> Boolean = { false },
    onClosing: () -> Unit = {},
    onDismissProgress: (Float) -> Unit = {},
    closeSignal: Int = 0
) {
    var showSettings by remember { mutableStateOf(false) }
    var groupMenuFor by remember { mutableStateOf<CategoryDef?>(null) }
    var widgetPickerFor by remember { mutableStateOf<String?>(null) }
    var widgetMenuFor by remember { mutableStateOf<com.quickdrawer.app.data.WidgetDef?>(null) }
    val widgetBounds = remember { androidx.compose.runtime.mutableStateMapOf<Int, Rect>() }
    var paneOrigin by remember { mutableStateOf(Offset.Zero) }
    var openFolderId by remember { mutableStateOf<String?>(null) }
    var folderOrigin by remember { mutableStateOf<Rect?>(null) }
    var selectedCategoryId by remember { mutableStateOf(config.categories.firstOrNull()?.id ?: CategoryIds.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var appForMenu by remember { mutableStateOf<AppEntry?>(null) }
    var appMenuAnchor by remember { mutableStateOf<Rect?>(null) }
    var appToRename by remember { mutableStateOf<AppEntry?>(null) }
    // Multi-select (Nothing OS style)
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectMode by remember { mutableStateOf(false) }
    // edit mode never launches anything
    val launchIfNormal: (AppEntry, Rect?) -> Unit = { a, r -> if (!selectMode) onLaunchApp(a, r) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var showMovePicker by remember { mutableStateOf(false) }
    val exitSelect = { selectMode = false; selected = emptySet() }
    var showAddCategory by remember { mutableStateOf(false) }
    var categoryToManage by remember { mutableStateOf<CategoryDef?>(null) }

    val validCategoryIds = remember(config.categories) { config.categories.map { it.id }.toSet() }

    /** Effective group of an app, or null = ungrouped. Override "all" means explicitly ungrouped. */
    fun groupOf(app: AppEntry): String? {
        config.appOverrides[app.packageName]?.let { o ->
            return o.takeIf { it in validCategoryIds && it != CategoryIds.ALL }
        }
        if (!config.autoGroup) return null
        return app.defaultCategoryId.takeIf { it in validCategoryIds && it != CategoryIds.ALL }
    }

    fun itemsFor(catId: String, query: String): List<GridItem> {
        val visible = apps.filterNot { it.packageName in config.hiddenPackages }
        if (query.isNotBlank()) {
            val q = query.trim().lowercase()
            return apps.filter { it.label.lowercase().contains(q) }.map(::AppItem) // hidden apps stay searchable
        }
        val byKey = visible.associateBy { it.key() }
        val folders = config.folders.filter { it.groupId == catId }
        val inFolders = folders.flatMap { it.apps }.toSet()
        val folderItems = folders.mapNotNull { f ->
            val fa = f.apps.mapNotNull { byKey[it] }
            if (fa.isEmpty()) null else FolderItem(f, fa)
        }
        val groupApps = if (catId == CategoryIds.ALL) visible.filter { groupOf(it) == null }
                        else visible.filter { groupOf(it) == catId }
        val onDash = config.dash.filter { it.groupId == catId && it.isApp }.map { it.appKey }.toSet()
        val all: List<GridItem> = folderItems + groupApps.filter { it.key() !in inFolders && it.key() !in onDash }.map(::AppItem)
        val folderRank: (GridItem) -> Int = { if (it is FolderItem) 0 else 1 }
        if (config.sortMode != SortMode.MANUAL) return all.sortedWith(compareBy(folderRank, { it.label.lowercase() }))
        val order = config.appOrder[catId].orEmpty().withIndex().associate { it.value to it.index }
        return all.sortedWith(compareBy(folderRank, { order[it.key] ?: Int.MAX_VALUE }, { it.label.lowercase() }))
    }

    /** Remove app keys from folders; folders left with fewer than 2 apps dissolve. */
    fun foldersWithout(keys: Set<String>, folders: List<FolderDef> = config.folders): List<FolderDef> =
        folders.map { it.copy(apps = it.apps - keys) }.filter { it.apps.size >= 2 }

    fun moveAppTo(app: AppEntry, groupId: String) {
        onConfigChange(config.copy(
            appOverrides = config.appOverrides + (app.packageName to groupId),
            folders = foldersWithout(setOf(app.key()))
        ))
    }

    fun selectedApps(): List<AppEntry> = apps.filter { it.key() in selected }

    fun moveSelectionTo(groupId: String) {
        val sel = selectedApps()
        onConfigChange(config.copy(
            appOverrides = config.appOverrides + sel.associate { it.packageName to groupId },
            folders = foldersWithout(sel.map { it.key() }.toSet())
        ))
        selectMode = false; selected = emptySet()
    }

    /** Selected apps dropped on [target]: join its folder, or make a new folder with it. */
    fun mergeSelection(target: GridItem, groupId: String) {
        val sel = selectedApps().filter { it.key() != target.key }
        val keys = sel.map { it.key() }
        val base = foldersWithout(keys.toSet())
        val overrides = config.appOverrides + sel.associate { it.packageName to groupId }
        when (target) {
            is FolderItem -> onConfigChange(config.copy(
                appOverrides = overrides,
                folders = base.map { if (it.id == target.folder.id) it.copy(apps = (it.apps + keys).distinct()) else it }
            ))
            is AppItem -> {
                val f = FolderDef(UUID.randomUUID().toString().take(8), "Folder", groupId, listOf(target.key) + keys)
                onConfigChange(config.copy(
                    appOverrides = overrides + (target.app.packageName to groupId),
                    folders = foldersWithout(setOf(target.key), base) + f
                ))
            }
        }
        selectMode = false; selected = emptySet()
    }

    fun folderFromSelection(groupId: String) {
        val keys = selectedApps().map { it.key() }
        if (keys.size < 2) return
        val f = FolderDef(UUID.randomUUID().toString().take(8), "Folder", groupId, keys)
        onConfigChange(config.copy(
            appOverrides = config.appOverrides + selectedApps().associate { it.packageName to groupId },
            folders = foldersWithout(keys.toSet()) + f
        ))
        selectMode = false; selected = emptySet()
    }

    fun moveFolderTo(f: FolderItem, groupId: String) {
        onConfigChange(config.copy(
            appOverrides = config.appOverrides + f.apps.associate { it.packageName to groupId },
            folders = config.folders.map { if (it.id == f.folder.id) it.copy(groupId = groupId) else it }
        ))
    }

    fun merge(dragged: AppItem, target: GridItem, groupId: String) {
        val dk = dragged.key
        val base = foldersWithout(setOf(dk))
        when (target) {
            is FolderItem -> onConfigChange(config.copy(
                appOverrides = config.appOverrides + (dragged.app.packageName to groupId),
                folders = base.map { if (it.id == target.folder.id) it.copy(apps = it.apps + dk) else it }
            ))
            is AppItem -> {
                val f = FolderDef(
                    id = UUID.randomUUID().toString().take(8),
                    name = "Folder",
                    groupId = groupId,
                    apps = listOf(target.key, dk)
                )
                val order = config.appOrder[groupId]?.map { if (it == target.key) "folder:${f.id}" else it }
                onConfigChange(config.copy(
                    appOverrides = config.appOverrides +
                        (dragged.app.packageName to groupId) + (target.app.packageName to groupId),
                    folders = base + f,
                    appOrder = if (order != null) config.appOrder + (groupId to order) else config.appOrder
                ))
            }
        }
    }

    val drag = remember { DragState() }
    val appsByKey = remember(apps) { apps.associateBy { it.key() } }

    // Search bar can be hidden and pulled down
    var searchRevealed by remember { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val searchScope = rememberCoroutineScope()
    val revealSearch: () -> Unit = {
        if (config.searchMode == SearchMode.PULL_DOWN && !searchRevealed) {
            searchRevealed = true
            searchScope.launch { delay(120); runCatching { searchFocus.requestFocus() } }
        }
    }
    // Over-scroll gestures on the app list:
    //  - pull DOWN at the top: the drawer follows the finger and closes on release (past the threshold)
    //  - push UP past the end: "Pull up to search" pill grows; release past the threshold shows search
    var pullPx by remember { mutableFloatStateOf(0f) }      // upward, for search
    var dismissPx by remember { mutableFloatStateOf(0f) }   // downward, for closing
    val density = LocalDensity.current
    val pullThreshold = with(density) { 72.dp.toPx() }
    val dismissThreshold = with(density) { 110.dp.toPx() }
    val pullEnabled = config.searchMode == SearchMode.PULL_DOWN && !searchRevealed && searchQuery.isBlank() && !selectMode && config.pullToSearch
    val pullEnabledState = rememberUpdatedState(pullEnabled)
    val dismissRef = remember { arrayOfNulls<() -> Unit>(1) }
    val releasePull: () -> Unit = {
        if (pullPx >= pullThreshold) revealSearch()
        val from = pullPx
        searchScope.launch { animate(from, 0f, animationSpec = spring(stiffness = 600f)) { v, _ -> pullPx = v } }
    }
    val screenH = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    // Background blur/dim follows the drag: fully cleared by the time the drawer is a third of the way down
    LaunchedEffect(Unit) {
        snapshotFlow { dismissPx }.collect { px -> onDismissProgress((px / (screenH / 3f)).coerceIn(0f, 1f)) }
    }
    val releaseDismiss: () -> Unit = {
        if (dismissPx >= dismissThreshold) {
            // keep going: slide the whole drawer off the bottom, then close
            val from = dismissPx
            searchScope.launch {
                animate(from, screenH, animationSpec = tween(220, easing = FastOutSlowInEasing)) { v, _ -> dismissPx = v }
                onDismiss()
            }
        } else {
            val from = dismissPx
            searchScope.launch { animate(from, 0f, animationSpec = spring(stiffness = 600f)) { v, _ -> dismissPx = v } }
        }
    }
    val releaseState = rememberUpdatedState(releasePull)
    val releaseDismissState = rememberUpdatedState(releaseDismiss)
    val deadZone = with(density) { 24.dp.toPx() }
    // icon drags never turn into pulls; also ignore pulls right after a drag ends
    var lastDragEnd by remember { mutableStateOf(0L) }
    LaunchedEffect(drag.item != null) {
        if (drag.item != null) { pullPx = 0f; dismissPx = 0f } else lastDragEnd = android.os.SystemClock.uptimeMillis()
    }
    // no pull-to-search / pull-to-close at all in edit mode
    val pullsBlocked: () -> Boolean = { selectMode || drag.item != null || android.os.SystemClock.uptimeMillis() - lastDragEnd < 400 }
    val pullConn = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (dismissPx > 0f && available.y < 0f) {
                    val c = maxOf(available.y, -dismissPx)
                    dismissPx += c
                    return Offset(0f, c)
                }
                if (pullPx > 0f && available.y > 0f) {
                    val c = minOf(available.y, pullPx)
                    pullPx -= c
                    return Offset(0f, c)
                }
                return Offset.Zero
            }
            // raw over-scroll before the dead zone is passed
            var rawDown = 0f
            var rawUp = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || pullsBlocked()) return Offset.Zero
                if (available.y > 0f) {
                    rawDown += available.y
                    if (rawDown > deadZone) dismissPx = (rawDown - deadZone) * 0.6f
                    return Offset(0f, available.y)
                }
                if (available.y < 0f && pullEnabledState.value) {
                    rawUp += -available.y
                    if (rawUp > deadZone) pullPx = (rawUp - deadZone) * 0.45f
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                rawDown = 0f; rawUp = 0f
                if (dismissPx > 0f) { releaseDismissState.value(); return available }
                if (pullPx > 0f) { releaseState.value(); return available }
                return Velocity.Zero
            }
        }
    }

    // Hide the pulled-down search again once the keyboard closes with nothing typed
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    var imeWasVisible by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(imeVisible) {
        if (imeVisible) imeWasVisible = true
        else if (imeWasVisible) {
            imeWasVisible = false
            if (config.searchMode == SearchMode.PULL_DOWN && searchQuery.isBlank()) {
                searchRevealed = false
                focusManager.clearFocus()
            }
        }
    }

    // Swipe left/right in the app area switches groups
    val swipeFlag = remember { booleanArrayOf(false) }
    val switchGroupBy: (Int) -> Unit = { step ->
        val idx = config.categories.indexOfFirst { it.id == selectedCategoryId }
        val next = config.categories.getOrNull(idx + step)
        if (next != null) {
            swipeFlag[0] = true
            searchQuery = ""
            selectedCategoryId = next.id
        }
    }
    val iconFor: (AppEntry) -> ImageBitmap = rememberIconProvider(config)


    // Icons are fully rendered (shape, colours, plate) by rememberIconProvider: no extra filter or clip
    val iconFilter: androidx.compose.ui.graphics.ColorFilter? = null
    val appIconShape: androidx.compose.ui.graphics.Shape = androidx.compose.ui.graphics.RectangleShape
    val drawerBorder: BorderStroke? = if (config.borderWidth <= 0f) null else BorderStroke(
        config.borderWidth.dp,
        when (config.borderStyle) {
            BorderStyle.SUBTLE -> TextSecondary.copy(alpha = 0.25f)
            BorderStyle.ACCENT -> Accent.copy(alpha = 0.7f)
            BorderStyle.LIGHT -> Color.White.copy(alpha = 0.6f)
        }
    )
    val folderLook = folderLookFor(config)

    // Appearance animation: enter on first frame, play exit before dismissing
    var shown by remember { mutableStateOf(false) }
    val animScope = rememberCoroutineScope()
    // Start the open animation only once the system-bar insets are known; otherwise the drawer is laid out
    // without them for a frame or two and jumps when they arrive (visible flicker)
    val insetsTop = WindowInsets.systemBars.getTop(LocalDensity.current)
    val insetsReady = rememberUpdatedState(insetsTop > 0)
    LaunchedEffect(Unit) {
        withTimeoutOrNull(250) { snapshotFlow { insetsReady.value }.first { it } }
        shown = true
    }
    val animatedDismiss: () -> Unit = {
        onClosing() // background clears first, then the drawer leaves
        if (config.animation == OpenAnimation.NONE) animScope.launch { delay(160); onDismiss() } else {
            animScope.launch {
                delay(60)
                shown = false
                delay(maxOf(config.animationMs, 220).toLong() + 20)
                onDismiss()
            }
        }
    }
    SideEffect { dismissRef[0] = animatedDismiss }
    // close requested from outside (toggle shortcut / intent)
    LaunchedEffect(closeSignal) { if (closeSignal > 0) animatedDismiss() }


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
            visible = shown,
            enter = drawerEnter(config.animation, config.animationMs, config.tabPosition),
            exit = drawerExit(config.animation, config.animationMs, config.tabPosition)
        ) {
        val bars = WindowInsets.systemBars.asPaddingValues()
        val dir = LocalLayoutDirection.current
        val sheet = false // bottom sheet style removed
        // Bottom sheet follows the physical screen corners so its outline doesn't cut across them
        val view = androidx.compose.ui.platform.LocalView.current
        val screenCorner = remember(view) {
            val px = if (android.os.Build.VERSION.SDK_INT >= 31)
                view.rootWindowInsets?.getRoundedCorner(android.view.RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0 else 0
            if (px > 0) with(density) { px.toDp() } else config.cornerRadius.dp
        }
        val mH = if (sheet) 0.dp else config.marginH.dp
        val mTop = config.marginV.dp
        val mBottom = if (sheet) 0.dp else (if (config.marginBottom < 0) config.marginV else config.marginBottom).dp
        // The drawer always sits inside the status/navigation bars; margins are added on top.
        val padStart = bars.calculateStartPadding(dir) + mH
        val padEnd = bars.calculateEndPadding(dir) + mH
        val padTop = bars.calculateTopPadding() + mTop
        val padBottom = if (sheet) 0.dp else bars.calculateBottomPadding() + mBottom
        val panelShape = if (sheet) RoundedCornerShape(
            topStart = config.cornerRadius.dp, topEnd = config.cornerRadius.dp,
            bottomStart = screenCorner, bottomEnd = screenCorner
        ) else RoundedCornerShape(config.cornerRadius.dp)
        val innerPad = PaddingValues(bottom = if (sheet) bars.calculateBottomPadding() else 0.dp)
        val revealP by transition.animateFloat(
            transitionSpec = { tween(config.animationMs, easing = FastOutSlowInEasing) },
            label = "reveal"
        ) { if (it == EnterExitState.Visible) 1f else 0f }
        val revealMod = if (false) Modifier.graphicsLayer {
            clip = true
            shape = GenericShape { size, _ ->
                val c = Offset(size.width / 2f, if (config.tabPosition == TabPosition.TOP) 0f else size.height)
                val r = kotlin.math.hypot(size.width, size.height) * revealP
                addOval(Rect(c.x - r, c.y - r, c.x + r, c.y + r))
            }
        } else Modifier
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = padStart, end = padEnd, top = padTop, bottom = padBottom)
                .then(revealMod)
                .graphicsLayer { translationY = dismissPx }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {} // absorb clicks inside card
                ),
            shape = panelShape,
            color = CardBg.copy(alpha = config.panelOpacity),
            border = drawerBorder,
            // A shadow is drawn under the panel; through a see-through panel it shows as dark patches
            tonalElevation = if (config.panelOpacity < 0.99f) 0.dp else 8.dp,
            shadowElevation = if (config.panelOpacity < 0.99f) 0.dp else 16.dp
        ) {
            val vertical = config.tabPosition == TabPosition.LEFT || config.tabPosition == TabPosition.RIGHT
            Box(Modifier.fillMaxSize().clip(panelShape).padding(innerPad)) {
                // Drop zone: drag an app here to open it in split screen
                AnimatedVisibility(
                    visible = config.splitDropZone && drag.item is AppItem && !selectMode, // drags only happen in edit mode, where split is not offered
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                    modifier = Modifier.align(Alignment.TopCenter).zIndex(2f).padding(12.dp)
                ) {
                    DisposableEffect(Unit) { onDispose { drag.splitZone = null } }
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .onGloballyPositioned { drag.splitZone = it.boundsInRoot() }
                            .clip(RoundedCornerShape(20.dp))
                            .background(Accent.copy(alpha = if (drag.overSplit) 0.5f else 0.18f))
                            .border(1.5.dp, Accent.copy(alpha = if (drag.overSplit) 1f else 0.5f), RoundedCornerShape(20.dp))
                    ) {
                        Icon(Icons.Rounded.VerticalSplit, null, tint = TextPrimary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(if (drag.overSplit) "Release to open in split screen" else "Drop here for split screen", color = TextPrimary, fontSize = 14.sp)
                    }
                }
                val rail: @Composable () -> Unit = {
                    CategoryRail(
                        vertical = vertical,
                        slideToSelect = true,
                        categories = config.categories,
                        selectedId = if (searchQuery.isNotBlank()) "" else selectedCategoryId,
                        onSelect = {
                            searchQuery = ""
                            swipeFlag[0] = false
                            selectedCategoryId = it.id
                        },
                        rows = config.tabRows,
                        // keep tabs clear of the panel's rounded corners
                        edgeInset = (maxOf(config.cornerRadius.dp, if (sheet) screenCorner else 0.dp) * 0.35f).coerceAtLeast(8.dp),
                        onReorder = { ids ->
                            onConfigChange(config.copy(categories = ids.mapNotNull { id -> config.categories.firstOrNull { it.id == id } }))
                        },
                        showNames = config.showGroupNames,
                        animate = config.inAppAnimations,
                        tabBounds = drag.tabBounds,
                        hoverId = drag.hoverTabId,
                        onLongPress = { cat -> groupMenuFor = cat }
                    )
                }

                val gridPane: @Composable (Modifier) -> Unit = { paneModifier ->
                    Column(
                        modifier = paneModifier
                            .onGloballyPositioned { paneOrigin = it.positionInRoot() }
                            .nestedScroll(pullConn)
                            .pointerInput(config.swipeGroups, config.searchMode) {
                                // Runs in the Initial pass (before the scrolling grid) so a horizontal swipe is
                                // claimed even over scrollable content. Long-press drags are left alone.
                                val slop = viewConfiguration.touchSlop
                                val longPress = viewConfiguration.longPressTimeoutMillis
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    // touches that start on a widget belong to the widget
                                    if (widgetBounds.values.any { it.contains(down.position + paneOrigin) }) return@awaitEachGesture
                                    var total = Offset.Zero
                                    var mode = 0 // 0 undecided, 1 horizontal swipe, 2 vertical/other
                                    var othersConsumed = false
                                    while (true) {
                                        val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) break
                                        total += ch.positionChange()
                                        if (mode == 0) {
                                            if (ch.uptimeMillis - down.uptimeMillis > longPress) mode = 2
                                            else if (config.swipeGroups && kotlin.math.abs(total.x) > slop && kotlin.math.abs(total.x) > kotlin.math.abs(total.y) * 1.5f) mode = 1
                                            else if (kotlin.math.abs(total.y) > slop) mode = 2
                                        }
                                        if (mode == 1) ch.consume()
                                        if (mode == 2) {
                                            // see whether the grid / an icon drag used it (Final pass)
                                            val fin = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id }
                                            if (fin == null || !fin.pressed) break
                                            if (fin.isConsumed || drag.item != null) {
                                                // an icon drag (or the grid) owns this touch: no pull gestures
                                                if (!othersConsumed) { othersConsumed = true; pullPx = 0f; dismissPx = 0f }
                                            }
                                            else if (pullsBlocked()) Unit
                                            else if (total.y > deadZone) { dismissPx = (total.y - deadZone) * 0.6f; pullPx = 0f }
                                            else if (pullEnabled && -total.y > deadZone) { pullPx = (-total.y - deadZone) * 0.45f; dismissPx = 0f }
                                        }
                                    }
                                    val threshold = 56.dp.toPx()
                                    if (mode == 1 && kotlin.math.abs(total.x) > threshold) {
                                        switchGroupBy(if (total.x < 0) 1 else -1)
                                    } else if (mode == 2 && !othersConsumed) {
                                        if (dismissPx > 0f) releaseDismiss() else if (pullPx > 0f) releasePull()
                                    }
                                }
                            }
                            .padding(12.dp)
                    ) {
                        val searchVisible = config.searchMode == SearchMode.ALWAYS || searchRevealed || searchQuery.isNotBlank()
                        val pullMode = config.searchMode == SearchMode.PULL_DOWN
                        val groupName = config.categories.firstOrNull { it.id == selectedCategoryId }?.name.orEmpty()
                        val openPlayStore: () -> Unit = {
                            val q = searchQuery.trim()
                            // With a query: search the store for it; otherwise just open the store
                            val intent = if (q.isNotEmpty())
                                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("market://search?q=${android.net.Uri.encode(q)}&c=apps"))
                            else context.packageManager.getLaunchIntentForPackage("com.android.vending")
                                ?: android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("market://search?q=&c=apps"))
                            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            if (runCatching { context.startActivity(intent) }.isSuccess) onDismiss()
                        }
                        val barIcon: @Composable (androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit) -> Unit = { icon, desc, action ->
                            IconButton(onClick = action, modifier = Modifier.size(40.dp)) {
                                Icon(icon, contentDescription = desc, tint = TextSecondary, modifier = Modifier.size(21.dp))
                            }
                        }
                        // Top bar: in "swipe up to show" mode the group title lives here and the search field replaces it
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        ) {
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                val slot = if (searchVisible) "\u0000search" else if (config.showGroupTitle) groupName else ""
                                AnimatedContent(
                                    targetState = slot,
                                    transitionSpec = {
                                        (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 3 }) togetherWith
                                            (fadeOut(tween(120)) + slideOutVertically(tween(160)) { -it / 3 })
                                    },
                                    label = "topBarSlot"
                                ) { t ->
                                    if (t == "\u0000search") SearchField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        focusRequester = searchFocus,
                                        modifier = Modifier.fillMaxWidth()
                                    ) else Text(
                                        t,
                                        color = TextPrimary,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                            if (!searchVisible && !selectMode) barIcon(Icons.Rounded.Search, "Search") { revealSearch() }
                            barIcon(Icons.Rounded.Shop, "Play Store", openPlayStore)
                            Box {
                                var barMenu by remember { mutableStateOf(false) }
                                barIcon(Icons.Rounded.MoreVert, "More") { barMenu = true }
                                androidx.compose.material3.DropdownMenu(
                                    expanded = barMenu,
                                    onDismissRequest = { barMenu = false },
                                    containerColor = DialogBg
                                ) {
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(if (selectMode) "Edit mode: On" else "Edit mode: Off", color = TextPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.Checklist, null, tint = if (selectMode) Accent else TextSecondary) },
                                        trailingIcon = {
                                            androidx.compose.material3.Switch(
                                                checked = selectMode, onCheckedChange = null,
                                                colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = Accent)
                                            )
                                        },
                                        onClick = {
                                            barMenu = false
                                            selected = emptySet()
                                            selectMode = !selectMode
                                        }
                                    )
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text("Settings", color = TextPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.Settings, null, tint = TextSecondary) },
                                        onClick = { barMenu = false; showSettings = true }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))

                        // Always-visible search: the title keeps its own line under the bar
                        if (!pullMode && config.showGroupTitle) {
                            val title = if (searchQuery.isNotBlank()) "Search" else groupName
                            AnimatedContent(
                                targetState = title,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                                label = "groupTitle"
                            ) { t ->
                                if (t.isNotBlank()) {
                                    Text(
                                        t,
                                        color = TextPrimary,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)
                                    )
                                }
                            }
                        }

                        val anim = config.inAppAnimations
                        AnimatedContent(
                            targetState = Triple(isLoading, selectedCategoryId, searchQuery.isNotBlank()),
                            transitionSpec = {
                                // no clipping: bled content (band joined to the tab rail) keeps its edges while animating
                                (if (!anim) {
                                    EnterTransition.None togetherWith ExitTransition.None
                                } else {
                                    val from = config.categories.indexOfFirst { it.id == initialState.second }
                                    val to = config.categories.indexOfFirst { it.id == targetState.second }
                                    val dir = if (to >= from) 1 else -1
                                    val spec = tween<IntOffset>(240, easing = FastOutSlowInEasing)
                                    if (vertical && !swipeFlag[0]) {
                                        (slideInVertically(spec) { dir * it / 6 } + fadeIn(tween(200, 40))) togetherWith
                                            (slideOutVertically(spec) { -dir * it / 6 } + fadeOut(tween(120)))
                                    } else {
                                        (slideInHorizontally(spec) { dir * it / 6 } + fadeIn(tween(200, 40))) togetherWith
                                            (slideOutHorizontally(spec) { -dir * it / 6 } + fadeOut(tween(120)))
                                    }
                                }).using(androidx.compose.animation.SizeTransform(clip = false))
                            },
                            label = "groupChange",
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) { (loading, catId, searching) ->
                        val list = remember(apps, catId, searching, searchQuery, config) {
                            itemsFor(catId, if (searching) searchQuery else "")
                        }
                        if (loading) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Accent)
                            }
                        } else if (list.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (searching) "No matching apps" else if (catId == CategoryIds.ALL) "Every app is in a group" else "No apps in this group",
                                    color = TextSecondary,
                                    fontSize = 14.sp
                                )
                            }
                        } else {
                            val groupDash = if (searching) emptyList() else config.dash.filter { it.groupId == catId }
                            // Area shows when it has items, or while an app is being dragged (to drop into it)
                            val showDash = !searching && (groupDash.isNotEmpty() || selectMode)
                            val rowH = (config.iconSize + config.rowSpacing + (if (config.showAppNames) (config.labelSize * 1.4f + 17).toInt() else 12)).dp
                            val dashBlock: @Composable () -> Unit = {
                                Dashboard(
                                    items = groupDash,
                                    rows = config.dashRowsFor(catId),
                                    onRowsChange = { r -> onConfigChange(config.copy(dashRowsByGroup = config.dashRowsByGroup + (catId to r))) },
                                    cellH = rowH,
                                    style = if (!config.dashTinted) com.quickdrawer.app.data.DashStyle.NONE else config.dashStyle,
                                    apps = appsByKey,
                                    iconFor = iconFor,
                                    iconSize = config.iconSize.dp,
                                    drag = drag,
                                    editable = selectMode,
                                    atBottom = config.dashAtBottomFor(catId),
                                    joinRail = config.widgetsPinned && config.dashAtBottomFor(catId) && config.tabPosition == TabPosition.BOTTOM,
                                    onPositionChange = { b -> onConfigChange(config.copy(dashBottomByGroup = config.dashBottomByGroup + (catId to b))) },
                                    gestureBounds = widgetBounds,
                                    onLaunch = launchIfNormal,
                                    onUpdate = { u -> onConfigChange(config.copy(dash = config.dash.map { if (it.id == u.id) u else it })) },
                                    onUpdateAll = { l ->
                                        val byId = l.associateBy { it.id }
                                        onConfigChange(config.copy(dash = config.dash.map { byId[it.id] ?: it }))
                                    },
                                    onMenu = { app, r -> appMenuAnchor = r; appForMenu = app },
                                    onMenuDismiss = { appForMenu = null },
                                    onRemove = { r ->
                                        if (!r.isApp) com.quickdrawer.app.Widgets.delete(context, r.widgetId)
                                        onConfigChange(config.copy(dash = config.dash.filterNot { it.id == r.id }))
                                    }
                                )
                            }
                            if (!showDash) { widgetBounds.remove(-1); drag.dashTarget = null }
                            Column(Modifier.fillMaxSize()) {
                            val dashBottom = config.dashAtBottomFor(catId)
                            if (config.widgetsPinned && showDash && !dashBottom) dashBlock()
                            Box(
                                Modifier
                                    .weight(1f)
                                    .then(
                                        if (config.appsCard) Modifier
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(Color.Black.copy(alpha = 0.22f))
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                        else Modifier
                                    )
                            ) {
                            AppGrid(
                                header = if (!config.widgetsPinned && showDash && !dashBottom) dashBlock else null,
                                footer = if (!config.widgetsPinned && showDash && dashBottom) dashBlock else null,
                                onDropToDash = { a, x, y ->
                                    val inGroup = config.dash.filter { it.groupId == catId }
                                    val (px, py) = if (com.quickdrawer.app.data.DashGrid.fits(inGroup, null, x, y, 1, 1, maxOf(config.dashRowsFor(catId), (inGroup.maxOfOrNull { it.y + it.h } ?: 0))))
                                        x to y else com.quickdrawer.app.data.DashGrid.place(inGroup, 1, 1, config.dashRowsFor(catId))
                                    onConfigChange(config.copy(
                                        dash = config.dash + com.quickdrawer.app.data.DashItem("a${UUID.randomUUID().toString().take(6)}", catId, appKey = a.key, x = px, y = py),
                                        folders = foldersWithout(setOf(a.key))
                                    ))
                                },
                                items = list,
                                showNames = config.showAppNames,
                                anim = anim,
                                reorderEnabled = config.sortMode == SortMode.MANUAL && !searching,
                                drag = drag,
                                iconFor = iconFor,
                                iconFilter = iconFilter,
                                iconShape = appIconShape,
                                folderLook = folderLook,
                                iconSize = config.iconSize.dp,
                                labelSize = config.labelSize,
                                labelLines = config.labelLines,
                                rowSpacing = config.rowSpacing.dp,
                                columns = if (LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
                                    config.columnsLandscape else config.columnsPortrait,
                                hiddenKey = openFolderId?.let { "folder:$it" },
                                selectMode = selectMode,
                                selected = selected,
                                onToggleSelect = { a -> selected = if (a.key in selected) selected - a.key else selected + a.key },
                                onLaunch = launchIfNormal,
                                onOpenFolder = { f, r -> folderOrigin = r; openFolderId = f.folder.id },
                                onMenuDismiss = { appForMenu = null },
                                onMenu = { it, r -> when (it) { is AppItem -> { appMenuAnchor = r; appForMenu = it.app }; is FolderItem -> { folderOrigin = r; openFolderId = it.folder.id } } },
                                onDropSplit = { onLaunchSplit(it.app) },
                                onMerge = { dragged, target ->
                                    if (selectMode && dragged.key in selected) mergeSelection(target, catId)
                                    else merge(dragged, target, catId)
                                },
                                onReorder = { keys ->
                                    onConfigChange(config.copy(appOrder = config.appOrder + (catId to keys)))
                                },
                                onDropOnTab = { item, tabId ->
                                    when (item) {
                                        is AppItem -> if (selectMode && item.key in selected) moveSelectionTo(tabId) else moveAppTo(item.app, tabId)
                                        is FolderItem -> moveFolderTo(item, tabId)
                                    }
                                }
                            )
                                // pull-up-to-search pill lives inside the scrolling list
                                        if (pullPx > 0.5f) {
                                    val prog = (pullPx / pullThreshold).coerceIn(0f, 1f)
                                    Box(
                                        contentAlignment = Alignment.TopCenter,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .height(with(density) { pullPx.toDp() })
                                            .clipToBounds()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .padding(top = 8.dp)
                                                .graphicsLayer { alpha = prog; scaleX = 0.8f + 0.2f * prog; scaleY = scaleX }
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(if (prog >= 1f) Accent.copy(alpha = 0.25f) else SearchBg)
                                                .padding(horizontal = 16.dp, vertical = 9.dp)
                                        ) {
                                            Icon(Icons.Rounded.Search, null, tint = if (prog >= 1f) Accent else TextSecondary, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(if (prog >= 1f) "Release to search" else "Pull up to search", color = TextPrimary, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }
                            if (config.widgetsPinned && showDash && dashBottom) dashBlock()
                            }
                        }
                        }
                        AnimatedVisibility(
                            visible = selectMode,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            SelectionBar(
                                count = selected.size,
                                onAddWidget = { widgetPickerFor = selectedCategoryId },
                                onMove = { showMovePicker = true },
                                onFolder = { folderFromSelection(selectedCategoryId) },
                                onHide = {
                                    onConfigChange(config.copy(hiddenPackages = config.hiddenPackages + selectedApps().map { it.packageName }))
                                    exitSelect()
                                },
                                onUninstall = {
                                    selectedApps().map { it.packageName }.distinct().forEach { pkg ->
                                        runCatching {
                                            context.startActivity(
                                                android.content.Intent(android.content.Intent.ACTION_DELETE, android.net.Uri.fromParts("package", pkg, null))
                                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                    exitSelect()
                                },
                                onDone = exitSelect
                            )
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

        // Floating icon while dragging
        drag.item?.let { dragged ->
            val half = with(LocalDensity.current) { ((config.iconSize + 10) / 2).dp.toPx() }
            val overlay = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset((drag.pointer.x - half).roundToInt(), (drag.pointer.y - half).roundToInt()) }
                .graphicsLayer { alpha = 0.92f; shadowElevation = 12f }
            when (dragged) {
                is AppItem -> Box(overlay) {
                    val count = if (selectMode && dragged.key in selected) selected.size else 1
                    if (count > 1) Image(
                        bitmap = iconFor(dragged.app), contentDescription = null, colorFilter = iconFilter,
                        modifier = Modifier.offset(6.dp, 6.dp).size((config.iconSize + 10).dp).graphicsLayer { alpha = 0.5f }.clip(appIconShape)
                    )
                    Image(
                        bitmap = iconFor(dragged.app),
                        contentDescription = null,
                        colorFilter = iconFilter,
                        modifier = Modifier.size((config.iconSize + 10).dp).clip(appIconShape)
                    )
                    if (count > 1) Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.align(Alignment.TopEnd).size(22.dp).clip(CircleShape).background(Accent)
                    ) { Text("$count", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
                is FolderItem -> FolderIcon(dragged.apps, (config.iconSize + 10).dp, iconFor, iconFilter, folderLook, overlay)
            }
        }
    }

    BackHandler(onBack = animatedDismiss)
    BackHandler(enabled = selectMode, onBack = exitSelect)

    if (showMovePicker) {
        AlertDialog(
            onDismissRequest = { showMovePicker = false },
            containerColor = DialogBg,
            titleContentColor = TextPrimary,
            title = { Text("Move ${selected.size} apps to") },
            text = {
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                    config.categories.forEach { cat ->
                        MenuRow(iconForKey(cat.iconKey), cat.name.ifBlank { "(unnamed)" }) {
                            showMovePicker = false
                            moveSelectionTo(cat.id)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMovePicker = false }) { Text("Cancel", color = Accent) } }
        )
    }

    if (showSettings) {
        SettingsDialog(
            config = config,
            blurSupported = blurSupported,
            appVersion = appVersion,
            onExport = onExport,
            onImport = onImport,
            onConfigChange = onConfigChange,
            onDismiss = { showSettings = false },
            previewApps = apps.filterNot { it.packageName in config.hiddenPackages }.take(18),
            allApps = apps
        )
    }

    // Long-press app menu (Pixel-style popup at the icon)
    appForMenu?.let { app ->
        AppMenu(
            app = app,
            icon = iconFor(app),
            anchor = appMenuAnchor,
            categories = config.categories,
            currentGroupId = groupOf(app) ?: CategoryIds.ALL,
            border = drawerBorder,
            onMoveTo = { moveAppTo(app, it) },
            onEdit = { appToRename = app },
            onHide = { onConfigChange(config.copy(hiddenPackages = config.hiddenPackages + app.packageName)) },
            onSelect = { selectMode = true; selected = setOf(app.key()) },
            onSplit = { onLaunchSplit(app) },
            // widgets go into the widget area of the group being shown
            onAddWidget = { info -> onAddWidget(selectedCategoryId, info) },
            editMode = selectMode,
            onDismiss = { appForMenu = null }
        )
    }

    appToRename?.let { app ->
        var newName by remember(app.key()) { mutableStateOf(app.label) }
        AlertDialog(
            onDismissRequest = { appToRename = null },
            containerColor = DialogBg,
            titleContentColor = TextPrimary,
            title = { Text("Edit name") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val n = newName.trim()
                    onConfigChange(config.copy(customLabels =
                        if (n.isEmpty()) config.customLabels - app.key() else config.customLabels + (app.key() to n)))
                    appToRename = null
                }) { Text("Save", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = {
                    onConfigChange(config.copy(customLabels = config.customLabels - app.key()))
                    appToRename = null
                }) { Text("Original name", color = TextSecondary) }
            }
        )
    }

    // Long-press on a group tab
    groupMenuFor?.let { cat ->
        AlertDialog(
            onDismissRequest = { groupMenuFor = null },
            containerColor = DialogBg,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(iconForKey(cat.iconKey), null, tint = Accent, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(cat.name.ifBlank { "Group" }, fontSize = 18.sp)
                }
            },
            text = {
                Column {
                    MenuRow(Icons.Rounded.Edit, "Edit group") { groupMenuFor = null; categoryToManage = cat }
                    MenuRow(Icons.Rounded.Add, "New group") { groupMenuFor = null; showAddCategory = true }
                    MenuRow(Icons.Rounded.Widgets, "Add widget") { groupMenuFor = null; widgetPickerFor = cat.id }
                }
            },
            confirmButton = { TextButton(onClick = { groupMenuFor = null }) { Text("Close", color = Accent) } }
        )
    }

    widgetPickerFor?.let { gid ->
        WidgetPicker(
            onPick = { info -> widgetPickerFor = null; onAddWidget(gid, info) },
            onDismiss = { widgetPickerFor = null }
        )
    }
    widgetMenuFor?.let { w ->
        WidgetMenu(
            w = w,
            onChange = { nw ->
                widgetMenuFor = nw
                onConfigChange(config.copy(widgets = config.widgets.map { if (it.id == nw.id) nw else it }))
            },
            onRemove = {
                com.quickdrawer.app.Widgets.delete(context, w.id)
                widgetBounds.remove(w.id)
                onConfigChange(config.copy(widgets = config.widgets.filterNot { it.id == w.id }))
                widgetMenuFor = null
            },
            onDismiss = { widgetMenuFor = null }
        )
    }

    // Open folder
    openFolderId?.let { fid ->
        val f = itemsFor(selectedCategoryId, "").filterIsInstance<FolderItem>().firstOrNull { it.folder.id == fid }
            ?: config.folders.firstOrNull { it.id == fid }?.let { def ->
                FolderItem(def, def.apps.mapNotNull { k -> apps.firstOrNull { it.key() == k } })
            }
        if (f == null) { openFolderId = null } else {
            FolderDialog(
                folder = f,
                iconFor = iconFor,
                iconFilter = iconFilter,
                iconShape = appIconShape,
                onLaunch = { launchIfNormal(it, null) },
                onRemoveApp = { app ->
                    val remaining = foldersWithout(setOf(app.key()))
                    onConfigChange(config.copy(folders = remaining))
                    if (remaining.none { it.id == fid }) openFolderId = null
                },
                onRename = { n -> onConfigChange(config.copy(folders = config.folders.map { if (it.id == fid) it.copy(name = n) else it })) },
                look = folderLook,
                anchored = config.folderAnchored,
                origin = folderOrigin,
                border = drawerBorder,
                tileCornerFraction = folderLook.cornerFraction,

                icons = FolderIconsStyle(
                    iconSize = config.iconSize.dp, labelSize = config.labelSize,
                    labelLines = config.labelLines, columns = config.folderColumns, showNames = config.showAppNames
                ),

                onDismiss = { openFolderId = null }
            )
        }
    }

    // Create / edit group dialog
    if (showAddCategory || categoryToManage != null) {
        val editing = categoryToManage
        GroupEditDialog(
            existing = editing,
            onDismiss = { showAddCategory = false; categoryToManage = null },
            onSave = { name, iconKey, color ->
                if (editing == null) {
                    val newCat = CategoryDef(
                        id = "custom_${UUID.randomUUID().toString().take(8)}",
                        name = name,
                        iconKey = iconKey,
                        isBuiltIn = false,
                        color = color
                    )
                    onConfigChange(config.copy(categories = config.categories + newCat))
                    selectedCategoryId = newCat.id
                } else {
                    onConfigChange(config.copy(categories = config.categories.map {
                        if (it.id == editing.id) it.copy(name = name, iconKey = iconKey, color = color) else it
                    }))
                }
                showAddCategory = false; categoryToManage = null
            },
            onDelete = if (editing != null && editing.id != CategoryIds.ALL) {
                {
                    val remaining = config.categories.filterNot { it.id == editing.id }
                    // Apps in it become ungrouped (explicit, so auto-group doesn't pull them back)
                    val cleanedOverrides = config.appOverrides.mapValues { (_, v) -> if (v == editing.id) CategoryIds.ALL else v } +
                        apps.filter { groupOf(it) == editing.id }.associate { it.packageName to CategoryIds.ALL }
                    onConfigChange(config.copy(
                        categories = remaining,
                        appOverrides = cleanedOverrides,
                        folders = config.folders.map { if (it.groupId == editing.id) it.copy(groupId = CategoryIds.ALL) else it }
                    ))
                    if (selectedCategoryId == editing.id) selectedCategoryId = CategoryIds.ALL
                    // Its folders move to Ungrouped too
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
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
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
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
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
private fun MenuRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, color = TextPrimary)
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    onMove: () -> Unit,
    onFolder: () -> Unit,
    onHide: () -> Unit,
    onUninstall: () -> Unit,
    onAddWidget: () -> Unit,
    onDone: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(SearchBg)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        IconButton(onClick = onDone) { Icon(Icons.Rounded.Check, "Done", tint = Accent) }
        Text(if (count == 0) "Edit" else "$count selected", color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onAddWidget) { Icon(Icons.Rounded.Widgets, "Add widget", tint = TextPrimary) }
        val enabled = count > 0
        IconButton(onClick = onMove, enabled = enabled) { Icon(Icons.Rounded.DriveFileMove, "Move to group", tint = if (enabled) TextPrimary else TextSecondary) }
        IconButton(onClick = onFolder, enabled = count >= 2) { Icon(Icons.Rounded.CreateNewFolder, "Make folder", tint = if (count >= 2) TextPrimary else TextSecondary) }
        IconButton(onClick = onHide, enabled = enabled) { Icon(Icons.Rounded.VisibilityOff, "Hide", tint = if (enabled) TextPrimary else TextSecondary) }
        IconButton(onClick = onUninstall, enabled = enabled) { Icon(Icons.Rounded.Delete, "Uninstall", tint = if (enabled) TextPrimary else TextSecondary) }
    }
}

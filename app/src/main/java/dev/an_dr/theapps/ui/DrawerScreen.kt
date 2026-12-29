package dev.an_dr.theapps.ui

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.an_dr.theapps.data.AppEntry
import dev.an_dr.theapps.data.dashRowsFor
import dev.an_dr.theapps.data.dashAtBottomFor
import dev.an_dr.theapps.data.CategoryDef
import dev.an_dr.theapps.data.CategoryIds
import dev.an_dr.theapps.data.DrawerConfig
import dev.an_dr.theapps.data.TabPosition
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.core.animate
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.Velocity
import dev.an_dr.theapps.data.BorderStyle
import dev.an_dr.theapps.data.margins
import dev.an_dr.theapps.data.StyleStore
import dev.an_dr.theapps.data.StyleUse
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.ui.platform.LocalLayoutDirection
import dev.an_dr.theapps.data.FolderDef
import dev.an_dr.theapps.data.openFolder
import androidx.compose.material.icons.rounded.Edit
import dev.an_dr.theapps.data.SortMode
import dev.an_dr.theapps.data.IconShape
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
import dev.an_dr.theapps.data.OpenAnimation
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
    /** Null when The Apps isn't used as the home screen. */
    onAddHomeWidget: ((android.appwidget.AppWidgetProviderInfo) -> Unit)? = null,
    onDismiss: () -> Unit,
    blurSupported: Boolean = false,
    appVersion: String = "",
    onExport: () -> String = { "" },
    onImport: (String) -> Boolean = { false },
    onClosing: () -> Unit = {},
    onDismissProgress: (Float) -> Unit = {},
    closeSignal: Int = 0,
    /** Inside the home screen, which slides it in and out itself. */
    hosted: Boolean = false,
    /** Hosted and waiting off screen: must not react to Back. */
    active: () -> Boolean = { true },
    /** Counts up when a hosted drawer has closed: back to the first group, without search or edit mode. */
    resetSignal: Int = 0,
    /** Opens the search when it changes. */
    searchSignal: Int = 0
) {
    var showSettings by remember { mutableStateOf(false) }
    var groupMenuFor by remember { mutableStateOf<CategoryDef?>(null) }
    var widgetPickerFor by remember { mutableStateOf<String?>(null) }
    val widgetBounds = remember { mutableMapOf<Int, Spot>() }
    val paneSpot = remember { Spot() }
    var openFolderId by remember { mutableStateOf<String?>(null) }
    var folderOrigin by remember { mutableStateOf<Rect?>(null) }
    var selectedCategoryId by remember { mutableStateOf(config.categories.firstOrNull()?.id ?: CategoryIds.ALL) }
    var appForMenu by remember { mutableStateOf<AppEntry?>(null) }
    var appMenuAnchor by remember { mutableStateOf<Rect?>(null) }
    var appToRename by remember { mutableStateOf<AppEntry?>(null) }
    var homeWidgetsOf by remember { mutableStateOf<AppEntry?>(null) }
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
        config.appOverrides[app.owner]?.let { o ->
            return o.takeIf { it in validCategoryIds && it != CategoryIds.ALL }
        }
        if (app.work != null) config.workGroup?.takeIf { it in validCategoryIds }?.let { g -> return g.takeIf { it != CategoryIds.ALL } }
        if (!config.autoGroup) return null
        return app.defaultCategoryId.takeIf { it in validCategoryIds && it != CategoryIds.ALL }
    }

    fun itemsFor(catId: String): List<GridItem> {
        val visible = apps.filterNot { it.owner in config.hiddenPackages }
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

    /** Wherever apps are moved to, they leave the widget area they were in. */
    fun dashWithout(keys: Set<String>) = config.dash.filterNot { it.isApp && it.appKey in keys }

    fun moveAppTo(app: AppEntry, groupId: String) {
        onConfigChange(config.copy(
            appOverrides = config.appOverrides + (app.owner to groupId),
            folders = foldersWithout(setOf(app.key())),
            dash = dashWithout(setOf(app.key()))
        ))
    }

    fun selectedApps(): List<AppEntry> = apps.filter { it.key() in selected }

    fun moveSelectionTo(groupId: String) {
        val sel = selectedApps()
        onConfigChange(config.copy(
            appOverrides = config.appOverrides + sel.associate { it.owner to groupId },
            folders = foldersWithout(sel.map { it.key() }.toSet()),
            dash = dashWithout(selected)
        ))
        selectMode = false; selected = emptySet()
    }

    /** Selected apps dropped on [target]: join its folder, or make a new folder with it. */
    fun mergeSelection(target: GridItem, groupId: String) {
        val sel = selectedApps().filter { it.key() != target.key }
        val keys = sel.map { it.key() }
        val base = foldersWithout(keys.toSet())
        val overrides = config.appOverrides + sel.associate { it.owner to groupId }
        when (target) {
            is FolderItem -> onConfigChange(config.copy(
                appOverrides = overrides,
                dash = dashWithout(selected),
                folders = base.map { if (it.id == target.folder.id) it.copy(apps = (it.apps + keys).distinct()) else it }
            ))
            is AppItem -> {
                val f = FolderDef(UUID.randomUUID().toString().take(8), "Folder", groupId, listOf(target.key) + keys)
                onConfigChange(config.copy(
                    appOverrides = overrides + (target.app.owner to groupId),
                    dash = dashWithout(selected),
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
            appOverrides = config.appOverrides + selectedApps().associate { it.owner to groupId },
            folders = foldersWithout(keys.toSet()) + f,
            dash = dashWithout(keys.toSet())
        ))
        selectMode = false; selected = emptySet()
    }

    fun moveFolderTo(f: FolderItem, groupId: String) {
        onConfigChange(config.copy(
            appOverrides = config.appOverrides + f.apps.associate { it.owner to groupId },
            folders = config.folders.map { if (it.id == f.folder.id) it.copy(groupId = groupId) else it }
        ))
    }

    fun merge(dragged: AppItem, target: GridItem, groupId: String) {
        val dk = dragged.key
        val base = foldersWithout(setOf(dk))
        when (target) {
            is FolderItem -> onConfigChange(config.copy(
                appOverrides = config.appOverrides + (dragged.app.owner to groupId),
                dash = dashWithout(setOf(dk)),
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
                        (dragged.app.owner to groupId) + (target.app.owner to groupId),
                    folders = base + f,
                    dash = dashWithout(setOf(dk)),
                    appOrder = if (order != null) config.appOrder + (groupId to order) else config.appOrder
                ))
            }
        }
    }

    /** Puts an app in the widget area of a group, at a cell or the nearest free one. */
    fun dropToArea(a: AppItem, catId: String, x: Int, y: Int) {
        val inGroup = config.dash.filter { it.groupId == catId }
        val (px, py) = if (dev.an_dr.theapps.data.DashGrid.fits(inGroup, null, x, y, 1, 1, maxOf(config.dashRowsFor(catId), (inGroup.maxOfOrNull { it.y + it.h } ?: 0))))
            x to y else dev.an_dr.theapps.data.DashGrid.place(inGroup, 1, 1, config.dashRowsFor(catId))
        onConfigChange(config.copy(
            dash = dashWithout(setOf(a.key)) + dev.an_dr.theapps.data.DashItem("a${UUID.randomUUID().toString().take(6)}", catId, appKey = a.key, x = px, y = py),
            folders = foldersWithout(setOf(a.key))
        ))
    }

    /** Search the store for [query]; blank just opens the store. */
    val openPlayStore: (String) -> Unit = { query ->
        val intent = (if (query.isBlank()) context.packageManager.getLaunchIntentForPackage("com.android.vending") else null)
            ?: android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("market://search?q=${android.net.Uri.encode(query)}&c=apps"))
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isSuccess) onDismiss()
    }

    val drag = remember { DragState() }
    // an app is on its way to the home screen: the drawer is invisible but still holds the finger
    var draggingHome by remember { mutableStateOf(false) }
    val appsByKey = remember(apps) { apps.associateBy { it.key() } }

    var searchOpen by remember { mutableStateOf(false) }
    val searchScope = rememberCoroutineScope()
    val revealSearch: () -> Unit = { searchOpen = true }
    // the private space: its page is open, or will be as soon as Android has unlocked it
    val space = dev.an_dr.theapps.PrivateSpace.state
    var privateOpen by remember { mutableStateOf(false) }
    var privateAsked by remember { mutableStateOf(false) }
    var privateMenu by remember { mutableStateOf<Pair<AppEntry, Rect?>?>(null) }
    val openPrivate: () -> Unit = {
        when {
            space == null -> dev.an_dr.theapps.PrivateSpace.openSettings(context)
            space.locked -> { privateAsked = true; dev.an_dr.theapps.PrivateSpace.lock(context, false) }
            else -> privateOpen = true
        }
    }
    LaunchedEffect(space?.locked) {
        if (space == null || space.locked) { privateOpen = false; privateMenu = null }
        else if (privateAsked) { privateOpen = true; searchOpen = false }
        privateAsked = false
    }
    LaunchedEffect(searchSignal) { if (searchSignal > 0) { privateOpen = false; searchOpen = true } }
    /** One of our own widgets being set up. */
    var settingUp by remember { mutableStateOf<Int?>(null) }
    // Over-scroll gestures on the app list:
    //  - pull DOWN at the top: the drawer follows the finger and closes on release (past the threshold)
    //  - push UP past the end, or swipe up out of the tab bar: the drawer lifts and release past the threshold opens search
    var pullPx by remember { mutableFloatStateOf(0f) }      // upward, for search
    var dismissPx by remember { mutableFloatStateOf(0f) }   // downward, for closing
    val density = LocalDensity.current
    val pullThreshold = with(density) { 72.dp.toPx() }
    // finger travel -> how far the drawer lifts; it stops a little past the point where release opens search
    // (or, much further up, the private space: nearly half the screen, so that it never happens by accident)
    val privateThreshold = with(density) { maxOf(pullThreshold * 1.4f, (LocalConfiguration.current.screenHeightDp.dp.toPx() * 0.45f - 24.dp.toPx()) * 0.6f) }
    // where the user wants no trace of it, there is none here either
    val pullPrivate = config.pullToPrivate && space != null && !(space.locked && space.hidden)
    val privateAt = rememberUpdatedState(if (pullPrivate) privateThreshold else null)
    val pulledUp: (Float) -> Float = { (it * 0.6f).coerceIn(0f, privateAt.value?.times(1.1f) ?: (pullThreshold * 1.4f)) }
    val searchPull = rememberUpdatedState(config.pullToSearch)
    val pullHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        snapshotFlow { pullPx >= pullThreshold }.collect {
            if (it && searchPull.value) pullHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { privateAt.value?.let { pullPx >= it } == true }.collect {
            if (it) pullHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        }
    }
    val dismissThreshold = with(density) { 110.dp.toPx() }
    val pullEnabled = !searchOpen && !privateOpen && !selectMode && (config.pullToSearch || pullPrivate)
    val pullEnabledState = rememberUpdatedState(pullEnabled)
    val dismissRef = remember { arrayOfNulls<() -> Unit>(1) }
    val releasePull: () -> Unit = {
        if (pullPrivate && pullPx >= privateThreshold) openPrivate() else if (config.pullToSearch && pullPx >= pullThreshold) revealSearch()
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
    val paneView = androidx.compose.ui.platform.LocalView.current
    val pullConn = remember {
        object : NestedScrollConnection {
            // raw over-scroll, including the dead zone
            var rawDown = 0f
            var rawUp = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (dismissPx > 0f && available.y < 0f) {
                    val c = maxOf(available.y, -dismissPx)
                    dismissPx += c
                    rawDown = if (dismissPx > 0f) deadZone + dismissPx / 0.6f else 0f // pulling again continues from here
                    return Offset(0f, c)
                }
                if (pullPx > 0f && available.y > 0f) {
                    val c = minOf(available.y, pullPx)
                    pullPx -= c
                    rawUp = if (pullPx > 0f) deadZone + pullPx / 0.6f else 0f
                    return Offset(0f, c)
                }
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || pullsBlocked()) return Offset.Zero
                if (available.y > 0f) {
                    rawDown += available.y
                    if (rawDown > deadZone) dismissPx = (rawDown - deadZone) * 0.6f
                    return Offset(0f, available.y)
                }
                if (available.y < 0f && pullEnabledState.value) {
                    rawUp += -available.y
                    if (rawUp > deadZone) pullPx = pulledUp(rawUp - deadZone)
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

    // Swipe left/right in the app area switches groups
    val swipeFlag = remember { booleanArrayOf(false) }
    val switchGroupBy: (Int) -> Unit = { step ->
        val idx = config.categories.indexOfFirst { it.id == selectedCategoryId }
        val next = config.categories.getOrNull(idx + step)
        if (next != null) {
            swipeFlag[0] = true
            selectedCategoryId = next.id
        }
    }
    val switchGroupNow by rememberUpdatedState(switchGroupBy)
    // the shown group can disappear (deleted, or a backup was imported)
    LaunchedEffect(config.categories) {
        if (config.categories.none { it.id == selectedCategoryId }) selectedCategoryId = config.categories.firstOrNull()?.id ?: CategoryIds.ALL
    }
    // Favourites follow an app whose main activity was renamed by an update, and leave when it's uninstalled
    LaunchedEffect(apps, isLoading) {
        if (isLoading || apps.isEmpty()) return@LaunchedEffect
        val dash = config.dash.mapNotNull { d ->
            if (!d.isApp || d.appKey in appsByKey) return@mapNotNull d
            if (d.appKey.endsWith(dev.an_dr.theapps.data.WORK_SUFFIX) && !config.showWork) return@mapNotNull d
            apps.firstOrNull { it.owner == dev.an_dr.theapps.data.ownerOf(d.appKey) }?.let { return@mapNotNull d.copy(appKey = it.key()) }
            d.takeIf { dev.an_dr.theapps.data.AppRepository.isInstalled(context, d.appKey) }
        }
        if (dash != config.dash) onConfigChange(config.copy(dash = dash))
    }
    val iconFor: (AppEntry) -> ImageBitmap = rememberIconProvider(config)


    // Icons are fully rendered (shape, colours, plate) by rememberIconProvider: no extra filter or clip
    val iconFilter: androidx.compose.ui.graphics.ColorFilter? = null
    val appIconShape: androidx.compose.ui.graphics.Shape = androidx.compose.ui.graphics.RectangleShape
    val drawerBorder: BorderStroke? = drawerBorderFor(config)
    val folderLook = folderLookFor(config)

    // Appearance animation: enter on first frame, play exit before dismissing
    var shown by remember { mutableStateOf(hosted) }
    val animScope = rememberCoroutineScope()
    // Start the open animation only once the system-bar insets are known; otherwise the drawer is laid out
    // without them for a frame or two and jumps when they arrive (visible flicker)
    val insetsTop = WindowInsets.systemBars.getTop(LocalDensity.current)
    val insetsReady = rememberUpdatedState(insetsTop > 0)
    LaunchedEffect(Unit) {
        withTimeoutOrNull(250) { snapshotFlow { insetsReady.value }.first { it } }
        shown = true
    }
    val animatedDismiss: () -> Unit = if (hosted) onDismiss else { {
        onClosing() // background clears first, then the drawer leaves
        if (config.animation == OpenAnimation.NONE) animScope.launch { delay(160); onDismiss() } else {
            animScope.launch {
                delay(60)
                shown = false
                delay(maxOf(config.animationMs, 220).toLong() + 20)
                onDismiss()
            }
        }
    } }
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
            enter = drawerEnter(config.animation, config.animationMs),
            exit = drawerExit(config.animation, config.animationMs)
        ) {
        // in landscape the camera is at the side
        val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
        val dir = LocalLayoutDirection.current
        val margins = config.margins(LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
        val mH = margins.side.dp
        val mTop = margins.top.dp
        val mBottom = margins.bottom.dp
        // The drawer always sits inside the status/navigation bars; margins are added on top.
        val padStart = bars.calculateStartPadding(dir) + mH
        val padEnd = bars.calculateEndPadding(dir) + mH
        val padTop = bars.calculateTopPadding() + mTop
        val padBottom = bars.calculateBottomPadding() + mBottom
        val panelShape = RoundedCornerShape(config.cornerRadius.dp)
        PullHint({ pullPx }, pullThreshold.takeIf { config.pullToSearch }, privateAt.value, Modifier.fillMaxSize().padding(start = padStart, end = padEnd, bottom = padBottom))
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = padStart, end = padEnd, top = padTop, bottom = padBottom)
                .graphicsLayer { translationY = dismissPx - pullPx; alpha = if (draggingHome) 0f else 1f }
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
            Box(Modifier.fillMaxSize().clip(panelShape)) {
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
                        selectedId = selectedCategoryId,
                        onSelect = {
                            swipeFlag[0] = false
                            selectedCategoryId = it.id
                        },
                        rows = config.tabRows,
                        // keep tabs clear of the panel's rounded corners
                        edgeInset = (config.cornerRadius.dp * 0.35f).coerceAtLeast(8.dp),
                        onReorder = { ids ->
                            onConfigChange(config.copy(categories = ids.mapNotNull { id -> config.categories.firstOrNull { it.id == id } }))
                        },
                        showNames = config.showGroupNames,
                        animate = config.inAppAnimations,
                        tabBounds = drag.tabBounds,
                        hoverId = drag.hoverTabId,
                        onLongPress = { cat -> groupMenuFor = cat },
                        onPullUp = if (pullEnabled) { px -> pullPx = pulledUp(px) } else null,
                        onPullEnd = releasePull
                    )
                }

                val gridPane: @Composable (Modifier) -> Unit = { paneModifier ->
                    val toggle: (AppItem) -> Unit = { a -> selected = if (a.key in selected) selected - a.key else selected + a.key }
                    val dashBlock: @Composable (String, dev.an_dr.theapps.data.DashStrip?, androidx.compose.ui.unit.Dp, androidx.compose.foundation.gestures.ScrollableState?) -> Unit = { catId, strip, cell, scroll ->
                        val openNow by androidx.compose.runtime.rememberUpdatedState { key: String, day: android.content.Intent? ->
                            apps.saved(key)?.let { a -> openFromWidget(context, a, day) { launchIfNormal(it, null) } } != null
                        }
                        val placeHere = remember { WidgetPlace(StyleUse.DRAWER_WIDGETS, onSearch = { searchOpen = true }, onSetup = { settingUp = it }, onOpen = { key, day -> openNow(key, day) }) }
                        androidx.compose.runtime.CompositionLocalProvider(LocalWidgetPlace provides placeHere) {
                        Dashboard(
                            items = config.dash.filter { it.groupId == catId },
                            rows = config.dashRowsFor(catId),
                            onRowsChange = { r -> onConfigChange(config.copy(dashRowsByGroup = config.dashRowsByGroup + (catId to r))) },
                            cellH = cell,
                            style = if (!config.dashTinted) dev.an_dr.theapps.data.DashStyle.NONE else config.dashStyle,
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
                            menuBorder = drawerBorder,
                            scrolls = strip == null && !config.widgetsPinned,
                            strip = strip,
                            scroll = scroll,
                            picked = selected,
                            onPick = toggle,
                            onDropOut = { a, tab, target ->
                                val many = a.key in selected
                                when {
                                    tab != null -> if (many) moveSelectionTo(tab) else moveAppTo(a.app, tab)
                                    target != null -> if (many) mergeSelection(target, catId) else merge(a, target, catId)
                                    else -> moveAppTo(a.app, catId) // back into the list
                                }
                            },
                            onDragHome = { draggingHome = true; onDismissProgress(1f) },
                            onDragHomeEnd = onDismiss,
                            onRemove = { r ->
                                if (!r.isApp) dev.an_dr.theapps.Widgets.delete(context, r.widgetId)
                                onConfigChange(config.copy(dash = config.dash.filterNot { it.id == r.id }))
                            }
                        )
                        }
                    }

                    fun hasDash(catId: String) = selectMode || config.dash.any { it.groupId == catId }
                    // With the phone on its side the area is a strip at the left or right, turned like the home screen
                    val screen = LocalConfiguration.current
                    val paneW = screen.screenWidthDp.dp - padStart - padEnd - 24.dp - if (vertical) 66.dp else 0.dp
                    fun usedRows(catId: String) = config.dash.filter { it.groupId == catId }.maxOfOrNull { it.y + it.h } ?: 0
                    fun allRows(catId: String) = maxOf(config.dashRowsFor(catId), usedRows(catId))
                    val clockwise = rememberTurn() == Turn.RIGHT
                    val dashSideNow = dashSide(config.dashAtBottomFor(selectedCategoryId))
                    val sideArea: @Composable (Side) -> Unit = { side ->
                        AnimatedContent(
                            targetState = selectedCategoryId.takeIf { !isLoading && dashSideNow == side && hasDash(it) },
                            transitionSpec = {
                                // the apps take their new width at once: they have an animation of their own
                                (if (config.inAppAnimations) fadeIn(tween(200, 40)) togetherWith fadeOut(tween(120)) else EnterTransition.None togetherWith ExitTransition.None)
                                    .using(androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() })
                            },
                            label = "side"
                        ) { id -> if (id != null) SideArea(side, if (config.dashTinted) config.dashStyle else dev.an_dr.theapps.data.DashStyle.NONE, stripWidth(config, allRows(id), paneW), config.iconSize.dp + 10.dp) { cell, scroll ->
                            dashBlock(id, dev.an_dr.theapps.data.DashStrip(clockwise, allRows(id)), cell, scroll)
                        } }
                    }
                    Row(
                        modifier = paneModifier
                            .spot(paneSpot)
                            .nestedScroll(pullConn)
                            .pointerInput(config.swipeGroups) {
                                // Runs in the Initial pass (before the scrolling grid) so a horizontal swipe is
                                // claimed even over scrollable content. Long-press drags are left alone.
                                val slop = viewConfiguration.touchSlop
                                val longPress = viewConfiguration.longPressTimeoutMillis
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    // the widget area pulls the drawer too, except where a list in a widget can scroll
                                    val at = down.position + paneSpot.origin
                                    val onArea = widgetBounds.values.any { it.holds(at) }
                                    if (onArea && paneView.widgetScrollsAt(at.x, at.y)) return@awaitEachGesture
                                    var mine = false // taken from the widget for good, so that it presses nothing
                                    var total = Offset.Zero
                                    var mode = 0 // 0 undecided, 1 horizontal swipe, 2 vertical/other
                                    var othersConsumed = false
                                    while (true) {
                                        val ch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) break
                                        total += ch.positionChange()
                                        if (mode == 0) {
                                            if (ch.uptimeMillis - down.uptimeMillis > longPress) { if (onArea) return@awaitEachGesture; mode = 2 }
                                            else if (onArea && kotlin.math.abs(total.x) > slop && kotlin.math.abs(total.x) > kotlin.math.abs(total.y)) return@awaitEachGesture
                                            else if (config.swipeGroups && kotlin.math.abs(total.x) > slop && kotlin.math.abs(total.x) > kotlin.math.abs(total.y) * 1.5f) mode = 1
                                            else if (kotlin.math.abs(total.y) > slop) mode = 2
                                        }
                                        if (mode == 1) ch.consume()
                                        if (mode == 2) {
                                            // see whether the grid / an icon drag used it (Final pass). On the widget area that is asked before
                                            // the widget gets it (Main pass): its buttons use every move, a list around it goes first
                                            val fin = awaitPointerEvent(if (onArea) PointerEventPass.Main else PointerEventPass.Final).changes.firstOrNull { it.id == down.id }
                                            if (fin == null || !fin.pressed) break
                                            if (fin.isConsumed || drag.item != null) {
                                                // an icon drag (or the grid) owns this touch: no pull gestures
                                                if (!othersConsumed) { othersConsumed = true; pullPx = 0f; dismissPx = 0f }
                                            }
                                            else if (pullsBlocked()) Unit
                                            else if (total.y > deadZone) { dismissPx = (total.y - deadZone) * 0.6f; pullPx = 0f }
                                            else if (pullEnabledState.value && -total.y > deadZone) { pullPx = pulledUp(-total.y - deadZone); dismissPx = 0f }
                                            // at once: a list too short to scroll would still take the finger as its own
                                            if (onArea && !othersConsumed && !pullsBlocked() && (total.y > 0f || pullEnabledState.value)) mine = true
                                            if (mine) fin.consume()
                                        }
                                    }
                                    val threshold = 56.dp.toPx()
                                    if (mode == 1 && kotlin.math.abs(total.x) > threshold) {
                                        switchGroupNow(if (total.x < 0) 1 else -1)
                                    } else if (mode == 2 && !othersConsumed) {
                                        if (dismissPx > 0f) releaseDismissState.value() else if (pullPx > 0f) releaseState.value()
                                    }
                                }
                            }
                            .padding(12.dp)
                    ) {
                        sideArea(Side.LEFT)
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                        val groupName = config.categories.firstOrNull { it.id == selectedCategoryId }?.name.orEmpty()
                        val barIcon: @Composable (androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit) -> Unit = { icon, desc, action ->
                            IconButton(onClick = action, modifier = Modifier.size(40.dp)) {
                                Icon(icon, contentDescription = desc, tint = TextSecondary, modifier = Modifier.size(21.dp))
                            }
                        }
                        // Top bar: group title and buttons
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                        ) {
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                val slot = if (config.showGroupTitle) groupName else ""
                                AnimatedContent(
                                    targetState = slot,
                                    transitionSpec = {
                                        (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 3 }) togetherWith
                                            (fadeOut(tween(120)) + slideOutVertically(tween(160)) { -it / 3 })
                                    },
                                    label = "topBarSlot"
                                ) { t ->
                                    Text(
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
                            if (!selectMode && config.searchButton) barIcon(Icons.Rounded.Search, "Search") { revealSearch() }
                            if (!selectMode && config.privateButton && space != null && !(space.locked && space.hidden))
                                barIcon(if (space.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, if (space.locked) "Unlock private space" else "Private space", openPrivate)
                            if (config.storeButton) barIcon(Icons.Rounded.Shop, "Play Store") { openPlayStore("") }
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

                        val anim = config.inAppAnimations
                        AnimatedContent(
                            targetState = isLoading to selectedCategoryId,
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
                        ) { (loading, catId) ->
                        val list = remember(apps, catId, config) {
                            itemsFor(catId)
                        }
                        if (loading) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Accent)
                            }
                        } else if (list.isEmpty() && !selectMode && config.dash.none { it.groupId == catId }) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (catId == CategoryIds.ALL) "Every app is in a group" else "No apps in this group",
                                    color = TextSecondary,
                                    fontSize = 14.sp
                                )
                            }
                        } else {
                            val groupDash = config.dash.filter { it.groupId == catId }
                            // Area shows when it has items, or while an app is being dragged (to drop into it)
                            val showDash = groupDash.isNotEmpty() || selectMode
                            Column(Modifier.fillMaxSize()) {
                            val dashBottom = config.dashAtBottomFor(catId)
                            val beside = dashSide(dashBottom) != null
                            val dashHere: (@Composable () -> Unit)? = if (showDash && !beside) { { dashBlock(catId, null, dashRowHeight(config), null) } } else null
                            if (config.widgetsPinned && !dashBottom) dashHere?.invoke()
                            Box(
                                Modifier
                                    .weight(1f)
                                    .then(
                                        if (config.appsCard) Modifier.appsCard() else Modifier
                                    )
                            ) {
                            AppGrid(
                                resetSignal = resetSignal,
                                header = dashHere.takeIf { !config.widgetsPinned && !dashBottom },
                                footer = dashHere.takeIf { !config.widgetsPinned && dashBottom },
                                onDropToDash = { a, x, y ->
                                    val at = dev.an_dr.theapps.data.DashItem("", catId, x = x, y = y)
                                    val to = if (beside) dev.an_dr.theapps.data.DashStrip(clockwise, allRows(catId)).stored(at) else at
                                    dropToArea(a, catId, to.x, to.y)
                                },
                                items = list,
                                showNames = config.showAppNames,
                                anim = anim,
                                reorderEnabled = config.sortMode == SortMode.MANUAL,
                                drag = drag,
                                iconFor = iconFor,
                                iconFilter = iconFilter,
                                iconShape = appIconShape,
                                folderLook = folderLook,
                                iconSize = config.iconSize.dp,
                                labelSize = config.labelSize,
                                labelLines = config.labelLines,
                                rowSpacing = config.rowSpacing.dp,
                                columns = when {
                                    LocalConfiguration.current.orientation != android.content.res.Configuration.ORIENTATION_LANDSCAPE -> config.columnsPortrait
                                    beside && showDash -> columnsBeside(config, allRows(catId), paneW)
                                    else -> config.columnsLandscape
                                },
                                hiddenKey = openFolderId?.let { "folder:$it" },
                                selectMode = selectMode,
                                selected = selected,
                                onToggleSelect = toggle,
                                onLaunch = launchIfNormal,
                                onOpenFolder = { f, r -> folderOrigin = r; openFolderId = f.folder.id },
                                onDragHome = { draggingHome = true; onDismissProgress(1f) },
                                onDragHomeEnd = onDismiss,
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
                            }
                            if (config.widgetsPinned && dashBottom) dashHere?.invoke()
                            }
                        }
                        }
                        AnimatedVisibility(
                            visible = selectMode,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column {
                            dashSideNow?.let { side ->
                                val id = selectedCategoryId
                                AreaControls(side, config.dashAtBottomFor(id), allRows(id), usedRows(id), { r -> onConfigChange(config.copy(dashRowsByGroup = config.dashRowsByGroup + (id to r))) },
                                    { b -> onConfigChange(config.copy(dashBottomByGroup = config.dashBottomByGroup + (id to b))) }, Modifier.padding(bottom = 6.dp))
                            }
                            SelectionBar(
                                count = selected.size,
                                onAddWidget = { widgetPickerFor = selectedCategoryId },
                                onMove = { showMovePicker = true },
                                onFolder = { folderFromSelection(selectedCategoryId) },
                                onHide = {
                                    onConfigChange(config.copy(hiddenPackages = config.hiddenPackages + selectedApps().map { it.owner }))
                                    exitSelect()
                                },
                                onUninstall = {
                                    selectedApps().distinctBy { it.owner }.forEach { uninstall(context, it) }
                                    exitSelect()
                                },
                                onDone = exitSelect
                            )
                            }
                        }
                        }
                        sideArea(Side.RIGHT)
                    }
                }

                // The drawer stays composed behind search (faded out), so it returns exactly as it was
                val drawerAlpha by animateFloatAsState(if (searchOpen || privateOpen) 0f else 1f, tween(if (config.inAppAnimations) 160 else 0), label = "drawerAlpha")
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = drawerAlpha }
                        .then(if (searchOpen || privateOpen) Modifier.clearAndSetSemantics {} else Modifier)
                ) {
                when (config.tabPosition) {
                    TabPosition.LEFT -> Row(Modifier.fillMaxSize()) { rail(); gridPane(Modifier.weight(1f).fillMaxHeight()) }
                    TabPosition.RIGHT -> Row(Modifier.fillMaxSize()) { gridPane(Modifier.weight(1f).fillMaxHeight()); rail() }
                    TabPosition.TOP -> Column(Modifier.fillMaxSize()) { rail(); gridPane(Modifier.weight(1f).fillMaxWidth()) }
                    TabPosition.BOTTOM -> Column(Modifier.fillMaxSize()) { gridPane(Modifier.weight(1f).fillMaxWidth()); rail() }
                }
                }
                AnimatedVisibility(
                    visible = searchOpen,
                    enter = if (config.inAppAnimations) fadeIn(tween(180)) + slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 12 } else EnterTransition.None,
                    exit = if (config.inAppAnimations) fadeOut(tween(120)) else ExitTransition.None
                ) {
                    SearchScreen(
                        apps = apps,
                        config = config,
                        iconFor = iconFor,
                        panelBottomGap = padBottom,
                        onLaunch = { app, r ->
                            val key = app.key()
                            onConfigChange(config.copy(recentSearches = (listOf(key) + (config.recentSearches - key)).take(8)))
                            onLaunchApp(app, r)
                        },
                        onMenu = { app, r -> appMenuAnchor = r; appForMenu = app },
                        onPlayStore = openPlayStore,
                        onPrivate = if (dev.an_dr.theapps.PrivateSpace.possible(context)) { { searchOpen = false; openPrivate() } } else null,
                        onClose = { searchOpen = false }
                    )
                }
                AnimatedVisibility(
                    visible = privateOpen,
                    enter = if (config.inAppAnimations) fadeIn(tween(180)) + slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 12 } else EnterTransition.None,
                    // locked: gone at once
                    exit = if (config.inAppAnimations && space?.locked == false) fadeOut(tween(120)) else ExitTransition.None
                ) {
                    PrivateScreen(
                        apps = space?.apps,
                        config = config,
                        iconFor = iconFor,
                        iconFilter = iconFilter,
                        onLaunch = onLaunchApp,
                        onMenu = { app, r -> privateMenu = app to r },
                        onStore = { dev.an_dr.theapps.PrivateSpace.openStore(context) },
                        onLock = { dev.an_dr.theapps.PrivateSpace.lock(context, true) },
                        onClose = { privateOpen = false }
                    )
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

    DrawerBack(active, selectMode, searchOpen || privateOpen, onDismiss = animatedDismiss, onLeaveEdit = exitSelect, onCloseSearch = { searchOpen = false; privateOpen = false })
    LaunchedEffect(resetSignal) {
        if (resetSignal == 0) return@LaunchedEffect
        exitSelect(); searchOpen = false; privateOpen = false; privateAsked = false; privateMenu = null; showSettings = false; showMovePicker = false; showAddCategory = false
        appForMenu = null; appToRename = null; homeWidgetsOf = null; groupMenuFor = null; categoryToManage = null; widgetPickerFor = null; openFolderId = null
        drag.reset(); draggingHome = false; pullPx = 0f; dismissPx = 0f
        swipeFlag[0] = false
        selectedCategoryId = config.categories.firstOrNull()?.id ?: CategoryIds.ALL
    }

    if (showMovePicker) {
        AlertDialog(
            onDismissRequest = { showMovePicker = false },
            containerColor = DialogBg,
            titleContentColor = TextPrimary,
            title = { Text(if (selected.size == 1) "Move 1 app to" else "Move ${selected.size} apps to") },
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
            previewGroup = remember(apps, config, selectedCategoryId) {
                // the group on screen, unless only another one has a widget area to show
                val withArea = config.dash.map { it.groupId }.filter { it in validCategoryIds }
                val id = if (selectedCategoryId in withArea) selectedCategoryId else withArea.firstOrNull() ?: selectedCategoryId
                PreviewGroup(id, itemsFor(id))
            },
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
            onHide = { onConfigChange(config.copy(hiddenPackages = config.hiddenPackages + app.owner)) },
            onSelect = { selectMode = true; selected = setOf(app.key()) },
            onSplit = { onLaunchSplit(app) },
            // widgets go into the widget area of the group being shown
            onAddWidget = { info -> onAddWidget(selectedCategoryId, info) },
            editMode = selectMode,
            onAddToHome = if (!dev.an_dr.theapps.HomeRole.isEnabled(context)) null else { {
                val home = dev.an_dr.theapps.data.HomeStore
                home.load(context)
                home.set(context, home.layout.add(dev.an_dr.theapps.data.HomeItem(UUID.randomUUID().toString(), appKey = app.key())))
                android.widget.Toast.makeText(context, "Added ${app.label} to the home screen", android.widget.Toast.LENGTH_SHORT).show()
            } },
            onHomeWidgets = if (onAddHomeWidget == null) null else { { homeWidgetsOf = app } },
            onDismiss = { appForMenu = null }
        )
    }
    privateMenu?.let { (app, at) -> PrivateAppMenu(app, iconFor(app), at, drawerBorder) { privateMenu = null } }
    homeWidgetsOf?.let { app ->
        AppWidgetsDialog(app, iconFor(app), drawerBorder, onPick = { homeWidgetsOf = null; onAddHomeWidget?.invoke(it) }, onDismiss = { homeWidgetsOf = null })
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

    settingUp?.let { OwnWidgetEditor(it, StyleUse.DRAWER_WIDGETS, apps) { settingUp = null } }
    widgetPickerFor?.let { gid ->
        WidgetPicker(
            ownStyle = StyleStore.book.of(StyleUse.DRAWER_WIDGETS),
            onOwn = { kind ->
                widgetPickerFor = null
                val id = StyleStore.add(context, kind)
                val (x, y) = dev.an_dr.theapps.data.DashGrid.place(config.dash.filter { it.groupId == gid }, kind.w, kind.h, config.dashRowsFor(gid))
                onConfigChange(config.copy(dash = config.dash + dev.an_dr.theapps.data.DashItem("w$id", gid, widgetId = id, x = x, y = y, w = kind.w, h = kind.h)))
                if (kind.needsSetup) settingUp = id
            },
            onPick = { info -> widgetPickerFor = null; onAddWidget(gid, info) },
            onDismiss = { widgetPickerFor = null }
        )
    }
    // Open folder
    openFolderId?.let { fid ->
        val f = itemsFor(selectedCategoryId).filterIsInstance<FolderItem>().firstOrNull { it.folder.id == fid }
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
                // like everywhere else, things only move in edit mode; otherwise a long-press is the app menu
                onMenu = if (selectMode) null else { app -> appMenuAnchor = null; appForMenu = app },
                onMenuDismiss = { appForMenu = null },
                dragOut = FolderDragOut(
                    possible = { selectMode || dev.an_dr.theapps.HomeDrag.possible },
                    start = { app, at ->
                        if (selectMode) { drag.item = AppItem(app); drag.hover(at) }
                        else {
                            dev.an_dr.theapps.HomeDrag.state = dev.an_dr.theapps.HomeDrag.State(app.key(), at)
                            draggingHome = true; onDismissProgress(1f)
                        }
                    },
                    move = { at -> if (draggingHome) dev.an_dr.theapps.HomeDrag.move(at) else drag.hover(at) },
                    end = { dropped ->
                        openFolderId = null
                        if (draggingHome) {
                            dev.an_dr.theapps.HomeDrag.end(if (dropped) dev.an_dr.theapps.HomeDrag.Phase.DROPPED else dev.an_dr.theapps.HomeDrag.Phase.CANCELLED)
                            onDismiss()
                        } else {
                            val app = drag.item as? AppItem
                            val target = if (app != null) drag.hover(drag.pointer) else null
                            val cell = drag.dashHover
                            val tab = drag.hoverTabId
                            if (dropped && app != null) when {
                                cell != null -> dropToArea(app, selectedCategoryId, cell.first, cell.second)
                                tab != null -> moveAppTo(app.app, tab)
                                target?.key == "folder:$fid" -> Unit // back where it came from
                                target != null -> merge(app, target, selectedCategoryId)
                                drag.overList -> moveAppTo(app.app, selectedCategoryId)
                            }
                            drag.reset()
                        }
                    }
                ),
                onRemoveApp = { app ->
                    val remaining = foldersWithout(setOf(app.key()))
                    onConfigChange(config.copy(folders = remaining))
                    if (remaining.none { it.id == fid }) openFolderId = null
                },
                onRename = { n -> onConfigChange(config.copy(folders = config.folders.map { if (it.id == fid) it.copy(name = n) else it })) },
                look = folderLook,
                view = config.openFolder,
                origin = folderOrigin,
                border = folderBorder(config, folderLook),
                tileCornerFraction = folderLook.cornerFraction,

                icons = folderIcons(config),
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
                        apps.filter { groupOf(it) == editing.id }.associate { it.owner to CategoryIds.ALL }
                    // its widget area goes with it: nothing could show or remove those widgets any more
                    config.dash.filter { it.groupId == editing.id && !it.isApp }.forEach { dev.an_dr.theapps.Widgets.delete(context, it.widgetId) }
                    onConfigChange(config.copy(
                        dash = config.dash.filterNot { it.groupId == editing.id },
                        dashRowsByGroup = config.dashRowsByGroup - editing.id,
                        dashBottomByGroup = config.dashBottomByGroup - editing.id,
                        appOrder = config.appOrder - editing.id,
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


/** Shown in the gap that opens under the drawer while it is being pulled up. */
@Composable
/** Where releasing opens the search, and further up the private space; null = not there. */
private fun PullHint(pulled: () -> Float, searchAt: Float?, privateAt: Float?, modifier: Modifier) {
    val px = pulled()
    if (px <= 0.5f) return
    val prog = (px / (searchAt ?: privateAt ?: return)).coerceIn(0f, 1f)
    val ready = prog >= 1f
    // on the way there it stays with the search: others may be looking
    val toPrivate = privateAt != null && (searchAt == null || px >= privateAt)
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().height(with(LocalDensity.current) { px.toDp() }).clipToBounds()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .graphicsLayer { alpha = prog; scaleX = 0.8f + 0.2f * prog; scaleY = scaleX }
                    .clip(RoundedCornerShape(20.dp))
                    .background(CardBg)
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Icon(if (toPrivate) Icons.Rounded.Lock else Icons.Rounded.Search, null, tint = if (ready) Accent else TextSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text((if (ready) "Release" else "Pull up") + if (toPrivate) " for private space" else " to search", color = TextPrimary, fontSize = 13.sp)
            }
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

/** Apart from the drawer itself, so that opening and closing doesn't recompose all of it. */
@Composable
private fun DrawerBack(active: () -> Boolean, editing: Boolean, searching: Boolean, onDismiss: () -> Unit, onLeaveEdit: () -> Unit, onCloseSearch: () -> Unit) {
    val on = active()
    BackHandler(enabled = on, onBack = onDismiss)
    BackHandler(enabled = on && editing, onBack = onLeaveEdit)
    BackHandler(enabled = on && searching, onBack = onCloseSearch)
}

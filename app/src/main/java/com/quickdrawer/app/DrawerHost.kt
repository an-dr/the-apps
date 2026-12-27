package com.quickdrawer.app

import android.os.Build
import android.widget.Toast
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import com.quickdrawer.app.data.forDrawer
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.CategoryStore
import com.quickdrawer.app.data.DashGrid
import com.quickdrawer.app.data.DashItem
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.HomeStore
import com.quickdrawer.app.data.dashRowsFor
import com.quickdrawer.app.ui.DrawerColors
import com.quickdrawer.app.ui.DrawerScreen
import com.quickdrawer.app.ui.colourOf
import com.quickdrawer.app.ui.key
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

fun applyColors(cfg: DrawerConfig) {
    DrawerColors.accent = colourOf(cfg.accentColor)
    DrawerColors.panel = colourOf(cfg.panelColor)
}

/**
 * Where the drawer is while the home screen hosts it: 0 = below the screen, 1 = open.
 * Everything that moves with it (drawer, home screen, blur, dim) reads [level], so it all follows the finger.
 */
class DrawerSlide {
    /** Set by the composition: animations need its frame clock. */
    var scope: CoroutineScope? = null
    private var job: Job? = null

    var shown by mutableFloatStateOf(0f)
        private set
    /** How far the open drawer has been pulled away by its own gestures, 0..1. */
    var pulledAway by mutableFloatStateOf(0f)
    /** Where it is heading, or resting. */
    var open by mutableStateOf(false)
        private set
    /** Counts how often the search was asked for by a widget. */
    var searches by androidx.compose.runtime.mutableIntStateOf(0)
        private set
    fun search() { searches++; settle(true) }
    val level: Float get() = shown * (1f - pulledAway)
    /** Pixels between closed and open: from the panel's top edge touching the bottom of the screen to its place. */
    var travel = 0f
    /** Set by the home screen, for [Smoothness]. */
    var pagesMoving: () -> Boolean = { false }

    fun drag(to: Float) {
        job?.cancel()
        shown = to.coerceIn(0f, 1f)
    }

    /** [velocity] is in drawer heights per second, positive when opening. */
    fun settle(open: Boolean, velocity: Float = 0f) {
        // already off screen (dragged away, or an app taken out of it): nothing left to animate
        if (!open && pulledAway >= 1f) return snapClosed()
        this.open = open
        job?.cancel()
        val s = scope ?: return if (open) shown = 1f else snapClosed()
        job = s.launch {
            animate(shown, if (open) 1f else 0f, velocity, com.quickdrawer.app.ui.restingSpring(1f, 650f)) { v, _ -> shown = v.coerceIn(0f, 1f) }
            if (!open) snapClosed()
        }
    }

    fun snapClosed() {
        job?.cancel()
        open = false
        shown = 0f
        pulledAway = 0f
    }
}

@Composable
fun rememberBlurSupported(activity: ComponentActivity): Boolean {
    if (Build.VERSION.SDK_INT < 31) return false
    var supported by remember { mutableStateOf(activity.windowManager.isCrossWindowBlurEnabled) }
    DisposableEffect(Unit) {
        val listener = java.util.function.Consumer<Boolean> { supported = it; BlurLog.add("system: blur allowed $it") }
        activity.windowManager.addCrossWindowBlurEnabledListener(listener)
        onDispose { activity.windowManager.removeCrossWindowBlurEnabledListener(listener) }
    }
    return supported
}

/** Applies and stores a changed config. */
fun saveConfig(ctx: Context, old: DrawerConfig, new: DrawerConfig, set: (DrawerConfig) -> Unit) {
    set(new)
    applyColors(new)
    CategoryStore(ctx.applicationContext).save(new)
    if (new.keepAlive != old.keepAlive) KeepAliveService.sync(ctx)
}

/** The home screen lives in its own file; a backup carries both. */
fun exportBackup(ctx: Context, config: DrawerConfig): String {
    HomeStore.load(ctx)
    return CategoryStore(ctx.applicationContext).exportJson(config.copy(home = HomeStore.layout, styles = com.quickdrawer.app.data.StyleStore.book))
}

/** False if [text] isn't a backup. */
fun importBackup(ctx: Context, text: String, change: (DrawerConfig) -> Unit): Boolean {
    val backup = CategoryStore(ctx.applicationContext).importJson(text) ?: return false
    backup.home?.let { HomeStore.set(ctx, it) }
    // one from before there were styles is turned into them, like the app itself was
    com.quickdrawer.app.data.StyleStore.set(ctx, backup.styles?.takeIf { it.uses.isNotEmpty() } ?: com.quickdrawer.app.data.StyleBook.from(backup, HomeStore.layout).copy(widgets = com.quickdrawer.app.data.StyleStore.book.widgets))
    change(backup.copy(home = null, styles = null))
    KeepAliveService.sync(ctx)
    return true
}

/** The drawer with everything it needs from its activity; used by the drawer's own window and by the home screen. */
@Composable
fun DrawerHost(
    activity: ComponentActivity,
    widgetAdder: WidgetAdder,
    apps: List<AppEntry>,
    isLoading: Boolean,
    config: DrawerConfig,
    /** Reads the config at the time of the call: adding a widget finishes long after it was started. */
    currentConfig: () -> DrawerConfig,
    setConfig: (DrawerConfig) -> Unit,
    blurSupported: Boolean,
    onLaunchApp: (AppEntry, Rect?) -> Unit,
    onDismiss: () -> Unit,
    onDismissProgress: (Float) -> Unit,
    onClosing: () -> Unit = {},
    closeSignal: Int = 0,
    hosted: Boolean = false,
    active: () -> Boolean = { true },
    resetSignal: Int = 0,
    searchSignal: Int = 0
) {
    val change: (DrawerConfig) -> Unit = { saveConfig(activity, currentConfig(), it, setConfig) }
    val labelled = remember(apps, config.customLabels, config.showWork) {
        val shown = if (config.showWork) apps else apps.filter { it.work == null }
        if (config.customLabels.isEmpty()) shown
        else shown.map { a -> config.customLabels[a.key()]?.let { a.copy(label = it) } ?: a }.sortedBy { it.label.lowercase() }
    }
    DrawerScreen(
        apps = labelled,
        isLoading = isLoading,
        config = remember(config, com.quickdrawer.app.data.StyleStore.book) { config.forDrawer() },
        onConfigChange = change,
        onLaunchApp = { entry, bounds -> onLaunchApp(entry, bounds) },
        onAddWidget = { gid, info ->
            widgetAdder.start(info) { id ->
                val c = currentConfig()
                val w = WidgetAdder.columns(info, DashGrid.COLS)
                val h = WidgetAdder.rows(info, 4)
                val (x, y) = DashGrid.place(c.dash.filter { it.groupId == gid }, w, h, c.dashRowsFor(gid))
                change(c.copy(dash = c.dash + DashItem("w$id", gid, widgetId = id, x = x, y = y, w = w, h = h)))
            }
        },
        onAddHomeWidget = if (!HomeRole.isEnabled(activity)) null else { info ->
            widgetAdder.start(info) { id ->
                WidgetAdder.toHome(activity, info, id)
                // the home screen is right behind: show it there
                if (hosted) onDismiss() else Toast.makeText(activity, "Added to the home screen", Toast.LENGTH_SHORT).show()
            }
        },
        onLaunchSplit = { entry ->
            SplitScreen.open(activity, entry, config.splitMethod, onDismiss)?.let { Toast.makeText(activity, it, Toast.LENGTH_LONG).show() }
        },
        onDismiss = onDismiss,
        closeSignal = closeSignal,
        onClosing = onClosing,
        onDismissProgress = onDismissProgress,
        blurSupported = blurSupported,
        appVersion = BuildConfig.VERSION_NAME,
        onExport = { exportBackup(activity, currentConfig()) },
        onImport = { importBackup(activity, it, change) },
        hosted = hosted,
        active = active,
        resetSignal = resetSignal,
        searchSignal = searchSignal
    )
}

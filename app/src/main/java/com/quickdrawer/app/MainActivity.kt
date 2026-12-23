package com.quickdrawer.app

import com.quickdrawer.app.data.dashRowsFor
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import kotlin.math.roundToInt
import android.view.WindowManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.AppRepository
import com.quickdrawer.app.data.BackgroundMode
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.CategoryStore
import com.quickdrawer.app.ui.DrawerScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val store = CategoryStore(applicationContext)
        applyColors(store.load())
        KeepAliveService.sync(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val scope = rememberCoroutineScope()
                var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
                var isLoading by remember { mutableStateOf(true) }
                var config by remember { mutableStateOf(store.load()) }
                onWidgetReady = { w ->
                    val inGroup = config.dash.filter { it.groupId == w.groupId }
                    val (x, y) = com.quickdrawer.app.data.DashGrid.place(inGroup, w.span, w.rows, config.dashRowsFor(w.groupId))
                    config = config.copy(dash = config.dash + com.quickdrawer.app.data.DashItem(
                        "w${w.id}", w.groupId, widgetId = w.id, x = x, y = y, w = w.span, h = w.rows
                    ))
                    store.save(config)
                }

                var blurSupported by remember { mutableStateOf(isBlurSupported()) }

                LaunchedEffect(config.background, config.blurRadius, config.dimAmount, blurSupported) {
                    applyWindowBackground(config, blurSupported)
                }
                LaunchedEffect(Unit) {
                    // Drawer first, then the background blur/dim eases in
                    if (config.animation != com.quickdrawer.app.data.OpenAnimation.NONE) kotlinx.coroutines.delay(config.animationMs.toLong())
                    animateBackground(config, blurSupported, 1f, 220L)
                }

                LaunchedEffect(Unit) {
                    apps = AppRepository.getApps(applicationContext)
                    isLoading = false
                }

                LaunchedEffect(resumeTick) {
                    // Back from App info / uninstall: pick up removed or renamed apps
                    if (resumeTick > 1) apps = AppRepository.getApps(applicationContext, forceRefresh = true)
                }
                val labelled = remember(apps, config.customLabels) {
                    if (config.customLabels.isEmpty()) apps
                    else apps.map { a -> config.customLabels["${a.packageName}/${a.activityName}"]?.let { a.copy(label = it) } ?: a }
                        .sortedBy { it.label.lowercase() }
                }
                DrawerScreen(
                    apps = labelled,
                    isLoading = isLoading,
                    config = config,
                    onConfigChange = { updated ->
                        val keepChanged = updated.keepAlive != config.keepAlive
                        config = updated
                        applyColors(updated)
                        store.save(updated)
                        if (keepChanged) KeepAliveService.sync(this@MainActivity)
                    },
                    onLaunchApp = { entry, bounds ->
                        launchApp(entry, if (config.inAppAnimations) bounds else null)
                    },
                    onAddWidget = { gid, info -> startAddWidget(gid, info) },
                    onLaunchSplit = { entry ->
                        SplitScreen.open(this@MainActivity, entry, config.splitMethod) { finish() }?.let { msg ->
                            android.widget.Toast.makeText(this@MainActivity, msg, android.widget.Toast.LENGTH_LONG).show()
                        }
                    },
                    onOpenAppInfo = { entry ->
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", entry.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        startActivity(intent)
                        finish()
                    },
                    onRefresh = {
                        scope.launch {
                            isLoading = true
                            apps = AppRepository.getApps(applicationContext, forceRefresh = true)
                            isLoading = false
                        }
                    },
                    onDismiss = { finish() },
                    closeSignal = closeSignal,
                    onClosing = { animateBackground(config, blurSupported, 0f, 160L) },
                    onDismissProgress = { f ->
                        // only while the user drags; leaves the opening fade-in alone otherwise
                        if (f > 0f || lastDragFraction > 0f) {
                            bgAnimator?.cancel()
                            bgLevel = 1f - f
                            applyWindowBackground(config, blurSupported)
                        }
                        lastDragFraction = f
                    },
                    blurSupported = blurSupported,
                    appVersion = BuildConfig.VERSION_NAME,
                    onExport = { store.exportJson(config) },
                    onImport = { text ->
                        val imported = store.importJson(text)
                        if (imported != null) {
                            config = imported
                            applyColors(imported)
                            store.save(imported)
                            KeepAliveService.sync(this@MainActivity)
                        }
                        imported != null
                    }
                )

                androidx.compose.runtime.DisposableEffect(Unit) {
                    val listener = java.util.function.Consumer<Boolean> { blurSupported = it }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        windowManager.addCrossWindowBlurEnabledListener(listener)
                    }
                    onDispose {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            windowManager.removeCrossWindowBlurEnabledListener(listener)
                        }
                    }
                }
            }
        }
    }

    private var resumeTick by androidx.compose.runtime.mutableIntStateOf(0)

    // ---- widgets: allocate id → (ask to bind) → (configure) → add
    private var onWidgetReady: ((com.quickdrawer.app.data.WidgetDef) -> Unit)? = null
    private var pendingWidget: Triple<Int, String, android.appwidget.AppWidgetProviderInfo>? = null

    override fun onStart() { super.onStart(); visible = true; startedAt = android.os.SystemClock.uptimeMillis(); instance = java.lang.ref.WeakReference(this); runCatching { Widgets.host(this).startListening() } }
    override fun onStop() { super.onStop(); visible = false; runCatching { Widgets.host(this).stopListening() } }

    /** Bumped to ask the drawer to close with its normal exit animation (used by the toggle shortcut). */
    private var startedAt = 0L
    private var closeSignal by androidx.compose.runtime.mutableIntStateOf(0)
    fun requestClose() { closeSignal++ }

    private fun startAddWidget(groupId: String, info: android.appwidget.AppWidgetProviderInfo) {
        val host = Widgets.host(this)
        val id = host.allocateAppWidgetId()
        pendingWidget = Triple(id, groupId, info)
        if (Widgets.manager(this).bindAppWidgetIdIfAllowed(id, info.provider)) configureOrAdd()
        else @Suppress("DEPRECATION") startActivityForResult(
            Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider),
            REQ_BIND
        )
    }

    private fun configureOrAdd() {
        val (id, _, info) = pendingWidget ?: return
        if (info.configure != null) {
            runCatching {
                Widgets.host(this).startAppWidgetConfigureActivityForResult(this, id, 0, REQ_CONFIG, null)
            }.onFailure { finishAddWidget() }
        } else finishAddWidget()
    }

    private fun finishAddWidget() {
        val (id, gid, info) = pendingWidget ?: return
        pendingWidget = null
        onWidgetReady?.invoke(com.quickdrawer.app.data.WidgetDef(id, gid, info.suggestedSpanCompat(), info.suggestedRowsCompat()))
    }

    private fun android.appwidget.AppWidgetProviderInfo.suggestedSpanCompat() =
        (if (Build.VERSION.SDK_INT >= 31 && targetCellWidth > 0) targetCellWidth else (minWidth + 30) / 70).coerceIn(1, 4)
    private fun android.appwidget.AppWidgetProviderInfo.suggestedRowsCompat() =
        (if (Build.VERSION.SDK_INT >= 31 && targetCellHeight > 0) targetCellHeight else (minHeight + 30) / 70).coerceIn(1, 4)

    @Deprecated("Widget bind/configure use the classic result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        val pending = pendingWidget ?: return
        when (requestCode) {
            REQ_BIND -> if (resultCode == RESULT_OK) configureOrAdd() else { Widgets.delete(this, pending.first); pendingWidget = null }
            REQ_CONFIG -> if (resultCode == RESULT_OK) finishAddWidget() else { Widgets.delete(this, pending.first); pendingWidget = null }
        }
    }

    companion object {
        /** True while the drawer is on screen; read by [ToggleActivity]. */
        @Volatile var visible = false
        var instance: java.lang.ref.WeakReference<MainActivity>? = null
        private const val REQ_BIND = 7101
        private const val REQ_CONFIG = 7102
    }

    /** Opening the app while the drawer is already showing closes it, so the app itself works as a toggle. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // only a toggle when the drawer was already on screen; coming back from Home also
        // restarts the activity (onStart runs just before onNewIntent), and that must open it
        val justStarted = android.os.SystemClock.uptimeMillis() - startedAt < 700
        if (visible && !justStarted && !isFinishing) requestClose()
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }

    private fun applyColors(cfg: DrawerConfig) {
        com.quickdrawer.app.ui.DrawerColors.accent = androidx.compose.ui.graphics.Color(cfg.accentColor)
        com.quickdrawer.app.ui.DrawerColors.panel = androidx.compose.ui.graphics.Color(cfg.panelColor)
    }

    private fun isBlurSupported(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && windowManager.isCrossWindowBlurEnabled

    /** Blur/dim whatever is behind this translucent window (home screen or the app underneath). */
    /** 0 = no blur/dim, 1 = full; animated so the background eases in and out with the drawer. */
    private var bgLevel = 0f
    private var lastDragFraction = 0f
    private var bgAnimator: android.animation.ValueAnimator? = null

    private fun animateBackground(cfg: DrawerConfig, blurSupported: Boolean, to: Float, ms: Long) {
        bgAnimator?.cancel()
        bgAnimator = android.animation.ValueAnimator.ofFloat(bgLevel, to).apply {
            duration = ms.coerceAtLeast(120L)
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener {
                bgLevel = it.animatedValue as Float
                applyWindowBackground(cfg, blurSupported)
            }
            start()
        }
    }

    private var appliedBlur = -1
    private var appliedDim = -1f

    private fun applyWindowBackground(cfg: DrawerConfig, blurSupported: Boolean) {
        val useBlur = cfg.background == BackgroundMode.BLUR && blurSupported
        // Each window-attribute change makes the system rebuild the blur; step it (20 levels) and skip no-ops
        val level = (bgLevel * 20f).roundToInt() / 20f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (useBlur) {
                val radius = (cfg.blurRadius * level).toInt()
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                if (radius != appliedBlur) {
                    appliedBlur = radius
                    window.attributes = window.attributes.apply { blurBehindRadius = radius }
                }
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            }
        }
        if (cfg.background == BackgroundMode.NONE) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val dim = cfg.dimAmount * level
            if (dim != appliedDim) {
                appliedDim = dim
                window.setDimAmount(dim)
            }
        }
    }

    private fun launchApp(entry: AppEntry, from: androidx.compose.ui.geometry.Rect?, split: Boolean = false) {
        // Native "grow from the icon" launch animation
        val options = from?.let {
            android.app.ActivityOptions.makeScaleUpAnimation(
                window.decorView, it.left.toInt(), it.top.toInt(), it.width.toInt(), it.height.toInt()
            ).toBundle()
        }
        try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(entry.packageName, entry.activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                // Experimental: ask the system to open it next to the current app (split screen)
                if (split) addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            }
            startActivity(intent, if (split) null else options)
        } catch (_: Exception) {
            packageManager.getLaunchIntentForPackage(entry.packageName)?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(it)
            }
        }
        finish()
    }
}

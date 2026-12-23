package com.quickdrawer.app

import com.quickdrawer.app.data.dashRowsFor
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
                        launchEntry(entry, if (config.inAppAnimations) bounds else null)
                        finish()
                    },
                    onAddWidget = { gid, info ->
                        widgetAdder.start(info) { id ->
                            val w = WidgetAdder.columns(info, 4)
                            val h = WidgetAdder.rows(info, 4)
                            val (x, y) = com.quickdrawer.app.data.DashGrid.place(config.dash.filter { it.groupId == gid }, w, h, config.dashRowsFor(gid))
                            config = config.copy(dash = config.dash + com.quickdrawer.app.data.DashItem("w$id", gid, widgetId = id, x = x, y = y, w = w, h = h))
                            store.save(config)
                        }
                    },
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
                    onExport = { run {
                        // the home screen lives in its own file; a backup carries both
                        com.quickdrawer.app.data.HomeStore.load(this@MainActivity)
                        store.exportJson(config.copy(home = com.quickdrawer.app.data.HomeStore.layout))
                    } },
                    onImport = { text ->
                        val backup = store.importJson(text)
                        backup?.home?.let { com.quickdrawer.app.data.HomeStore.set(this@MainActivity, it) }
                        val imported = backup?.copy(home = null)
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

    private val widgetAdder = WidgetAdder(this)

    override fun onStart() { super.onStart(); visible = true; startedAt = android.os.SystemClock.uptimeMillis(); instance = java.lang.ref.WeakReference(this); Widgets.startListening(this) }
    override fun onStop() { super.onStop(); visible = false; Widgets.stopListening(this) }

    /** Bumped to ask the drawer to close with its normal exit animation (used by the toggle shortcut). */
    private var startedAt = 0L
    private var closeSignal by androidx.compose.runtime.mutableIntStateOf(0)
    fun requestClose() { closeSignal++ }

    @Deprecated("Widget bind/configure use the classic result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        widgetAdder.onResult(requestCode, resultCode)
    }

    companion object {
        /** True while the drawer is on screen; read by [ToggleActivity]. */
        @Volatile var visible = false
        var instance: java.lang.ref.WeakReference<MainActivity>? = null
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
}

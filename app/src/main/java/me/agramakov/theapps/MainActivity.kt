package me.agramakov.theapps

import android.content.Intent
import android.os.Build
import android.os.Bundle
import kotlin.math.roundToInt
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import me.agramakov.theapps.data.forDrawer
import me.agramakov.theapps.data.StyleStore
import me.agramakov.theapps.data.AppEntry
import me.agramakov.theapps.data.AppRepository
import kotlinx.coroutines.flow.filterNotNull
import me.agramakov.theapps.data.BackgroundMode
import me.agramakov.theapps.data.DrawerConfig
import me.agramakov.theapps.data.CategoryStore

class MainActivity : ComponentActivity(), OpensApps {
    override val opener = AppOpener()
    override var openingStyle = me.agramakov.theapps.data.AppOpening.SYSTEM
        private set
    /** An app was opened: the drawer stays under it until it covers the screen. */
    private var leaving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Our own home screen carries the drawer itself; a second one on top would only be slower
        HomeActivity.current?.let { it.showDrawer(); finish(); return }
        enableEdgeToEdge()

        me.agramakov.theapps.ui.WallpaperColours.load(this)
        val store = CategoryStore(applicationContext)
        StyleStore.load(this)
        applyColors(store.load())
        KeepAliveService.sync(this)
        AppWatcher.start(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
                var isLoading by remember { mutableStateOf(true) }
                var config by remember { mutableStateOf(store.load()) }
                androidx.compose.runtime.SideEffect { openingStyle = config.opening }
                val blurSupported = rememberBlurSupported(this)

                LaunchedEffect(config.background, config.blurRadius, config.dimAmount, blurSupported) {
                    applyWindowBackground(config, blurSupported)
                }
                LaunchedEffect(Unit) {
                    // Drawer first, then the background blur/dim eases in
                    if (config.animation != me.agramakov.theapps.data.OpenAnimation.NONE) kotlinx.coroutines.delay(config.animationMs.toLong())
                    animateBackground(config, blurSupported, 1f, 220L)
                }

                LaunchedEffect(Unit) {
                    AppRepository.getApps(applicationContext)
                    // also delivers later changes: installs, uninstalls, the work profile being paused
                    AppRepository.apps.filterNotNull().collect { apps = it; isLoading = false }
                }
                DrawerHost(
                    activity = this,
                    widgetAdder = widgetAdder,
                    apps = apps,
                    isLoading = isLoading,
                    config = config,
                    currentConfig = { config },
                    setConfig = { config = it },
                    blurSupported = blurSupported,
                    onLaunchApp = { entry, bounds -> 
                        launchEntry(entry, bounds, config.opening, config.forDrawer())
                        if (opener.sheet == null) finish() else {
                            leaving = true
                            window.decorView.postDelayed({ if (leaving) finish() }, 1200) // the app didn't open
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
                    }
                )
                me.agramakov.theapps.ui.OpeningLayer(opener, apps)
            }
        }
    }

    private val widgetAdder = WidgetAdder(this)

    override fun onStart() { super.onStart(); visible = true; startedAt = android.os.SystemClock.uptimeMillis(); instance = java.lang.ref.WeakReference(this); Widgets.startListening(this) }
    override fun onPause() { super.onPause(); opener.onPause() }
    override fun onResume() { super.onResume(); opener.onResume() }
    override fun onStop() { super.onStop(); opener.onStop(); if (leaving) finish(); if (instance?.get() === this) visible = false; Widgets.stopListening(this) }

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

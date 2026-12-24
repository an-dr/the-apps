package com.quickdrawer.app

import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Telephony
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.lifecycleScope
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.AppRepository
import com.quickdrawer.app.data.BackgroundMode
import com.quickdrawer.app.data.CategoryIds
import com.quickdrawer.app.data.CategoryStore
import com.quickdrawer.app.ui.AppItem
import com.quickdrawer.app.ui.PreviewGroup
import com.quickdrawer.app.ui.SettingsDialog
import com.quickdrawer.app.ui.SettingsPage
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.HomeItem
import com.quickdrawer.app.data.HomeLayout
import com.quickdrawer.app.data.HomeStore
import com.quickdrawer.app.data.styled
import com.quickdrawer.app.ui.HomeIcons
import com.quickdrawer.app.ui.HomeScreen
import com.quickdrawer.app.ui.LocalQuarter
import com.quickdrawer.app.ui.TurnedArea
import com.quickdrawer.app.ui.Upright
import com.quickdrawer.app.ui.OpeningLayer
import com.quickdrawer.app.ui.key
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

/** The Apps as the phone's home screen. Off until the user turns it on in Settings; the drawer opens on top of it. */
class HomeActivity : ComponentActivity(), OpensApps {
    override val opener = AppOpener()
    override val openingStyle get() = config.opening
    private var apps by mutableStateOf<List<AppEntry>>(emptyList())
    private var config by mutableStateOf(DrawerConfig())
    private var homePresses by mutableIntStateOf(0)
    private val widgetAdder = WidgetAdder(this)
    private val main = Handler(Looper.getMainLooper())
    private val markHealthy = Runnable { HomeRole.startedFine(this) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!HomeRole.guardStart(this)) {
            Toast.makeText(this, "The Apps' home screen kept crashing, so it was turned off.", Toast.LENGTH_LONG).show()
            HomeRole.openSystemChoice(this)
            finish()
            return
        }
        main.postDelayed(markHealthy, 8000)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false

        HomeStore.load(this)
        Shortcuts.refresh(this)
        reloadConfig()
        KeepAliveService.sync(this)
        AppWatcher.start(this)
        lifecycleScope.launch {
            AppRepository.getApps(applicationContext)
            AppRepository.apps.filterNotNull().collect {
                apps = it
                if (!HomeStore.layout.seeded) seedDock()
            }
        }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val scope = rememberCoroutineScope()
                SideEffect { slide.scope = scope }
                val named = remember(apps, config.customLabels) {
                    apps.map { a -> config.customLabels[a.key()]?.let { a.copy(label = it) } ?: a }
                }
                val blurSupported = rememberBlurSupported(this)
                var settings by remember { mutableStateOf(false) }
                val layout = HomeStore.layout
                val blur = config.background == BackgroundMode.BLUR && blurSupported
                LaunchedEffect(blur, config.blurRadius) {
                    // stepped: every change makes the system blur the wallpaper again
                    snapshotFlow { (slide.level * 20).roundToInt() / 20f }.collect { setWallpaperBlur(if (blur) (config.blurRadius * it).toInt() else 0) }
                }
                val quarter = if (layout.turns) turning.quarter else 0
                androidx.compose.runtime.CompositionLocalProvider(LocalQuarter provides quarter) { Box(Modifier.fillMaxSize()) {
                    HomeScreen(
                        apps = named + Shortcuts.entries,
                        config = remember(layout, config) { layout.styled(config) },
                        layout = layout,
                        onLayout = { HomeStore.set(this@HomeActivity, it) },
                        homePresses = homePresses,
                        returns = returns,
                        slide = slide,
                        icons = homeIcons,
                        quarter = quarter,
                        onLaunch = { app, from -> launchEntry(app, from, config.opening, HomeStore.layout.styled(config)) },
                        onNotifications = { openNotifications(this@HomeActivity) },
                        onSettings = { settings = true },
                        onAddWidget = ::addWidget
                    )
                    if (settings) SettingsDialog(
                        config = config, blurSupported = blurSupported, appVersion = BuildConfig.VERSION_NAME, start = SettingsPage.HOME_LAYOUT,
                        onExport = { exportBackup(this@HomeActivity, config) },
                        onImport = { text -> importBackup(this@HomeActivity, text) { saveConfig(this@HomeActivity, config, it) { c -> config = c } } },
                        onConfigChange = { saveConfig(this@HomeActivity, config, it) { c -> config = c } },
                        onDismiss = { settings = false },
                        previewGroup = remember(named) { PreviewGroup(CategoryIds.ALL, named.map(::AppItem)) }, allApps = named
                    )
                    val dim = if (config.background == BackgroundMode.NONE) 0f else config.dimAmount
                    Box(Modifier.fillMaxSize().drawBehind { if (slide.level > 0f) drawRect(Color.Black, alpha = dim * slide.level) })

                    // Built in advance and kept below the screen, so it's there from the first movement of the finger
                    var ready by remember { mutableStateOf(false) }
                    LaunchedEffect(apps.isNotEmpty()) {
                        if (apps.isEmpty()) return@LaunchedEffect
                        withTimeoutOrNull(600) { snapshotFlow { slide.shown > 0f }.first { it } }
                        ready = true
                    }
                    // After it closed, it starts over (first group, no search) for the next time
                    var session by remember { mutableIntStateOf(0) }
                    LaunchedEffect(Unit) {
                        snapshotFlow { slide.shown > 0f }.drop(1).collect { if (!it) session++ }
                    }
                    val top = WindowInsets.systemBars.getTop(LocalDensity.current) + with(LocalDensity.current) { config.marginV.dp.toPx() }
                    val drawer: @Composable () -> Unit = {
                            DrawerHost(
                                activity = this@HomeActivity,
                                widgetAdder = widgetAdder,
                                apps = apps,
                                isLoading = apps.isEmpty(),
                                config = config,
                                currentConfig = { config },
                                setConfig = { config = it },
                                blurSupported = blurSupported,
                                onLaunchApp = { app, from ->
                                    launchEntry(app, from, config.opening, config)
                                    leaving = true
                                    // normally closed in onStop, unseen; this is for an app that didn't open
                                    main.postDelayed({ if (leaving) { leaving = false; slide.settle(false) } }, 1200)
                                },
                                onDismiss = { slide.settle(false) },
                                onDismissProgress = { slide.pulledAway = it },
                                hosted = true,
                                active = { slide.open },
                                resetSignal = session
                            )
                    }
                    // turned, it is laid out like in landscape; its panel starts at another edge then
                    val edge = if (quarter == 0) top else with(LocalDensity.current) { config.marginH.dp.toPx() }
                    if (ready) DrawerSlot(slide, edge) {
                        val onScreen by remember { derivedStateOf { slide.shown > 0f } }
                        var whole by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
                        SideEffect {
                            val upright = Upright(quarter, androidx.compose.ui.geometry.Size(whole.width.toFloat(), whole.height.toFloat()))
                            HomeDrag.toHome = { upright.toScreen(it) }
                        }
                        Box(Modifier.fillMaxSize().onSizeChanged { whole = it }) { key(quarter) { if (quarter == 0) drawer() else TurnedArea(quarter, hidden = !onScreen, content = drawer) } }
                    }
                    OpeningLayer(opener, apps, quarter)
                } }
            }
        }
    }

    private val slide = DrawerSlide()
    internal val turning by lazy { Turning(applicationContext) }
    /** How the phone is held, in degrees clockwise; normally reported by its sensor. */
    internal fun held(degrees: Int) = turning.held(degrees)
    private val homeIcons = HomeIcons()
    private val closingIcon = ClosingIcon(this) { homeIcons.landed() }
    /** An app was opened from the drawer: close it once the home screen is out of sight. */
    private var leaving = false
    private var startedAt = 0L
    private var returns by mutableIntStateOf(0)

    val drawerOpen: Boolean get() = slide.open
    fun showDrawer() = slide.settle(true)
    fun hideDrawer() = slide.settle(false)

    private var wallpaperBlur = 0
    private fun setWallpaperBlur(radius: Int) {
        if (Build.VERSION.SDK_INT < 31 || radius == wallpaperBlur) return
        wallpaperBlur = radius
        // unlike "blur behind" this doesn't lay the window out again on every step
        window.setBackgroundBlurRadius(radius)
    }

    private fun reloadConfig() {
        com.quickdrawer.app.ui.WallpaperColours.load(this)
        config = CategoryStore(applicationContext).load()
        applyColors(config)
    }

    /** [stack]: the widget to put it on, instead of a place of its own. */
    private fun addWidget(info: AppWidgetProviderInfo, page: Int, stack: String?) = widgetAdder.start(info) { id ->
        val l = HomeStore.layout
        if (stack != null && l[stack] != null) return@start HomeStore.set(this, l.stackOn(stack, id))
        WidgetAdder.toHome(this, info, id, page)
    }

    /** First run: put the phone's own phone, messages, browser and camera apps in the dock. */
    private fun seedDock() {
        fun handler(i: Intent) = packageManager.resolveActivity(i, 0)?.activityInfo?.packageName
        val packages = listOfNotNull(
            handler(Intent(Intent.ACTION_DIAL)),
            Telephony.Sms.getDefaultSmsPackage(this),
            handler(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://example.com"))),
            handler(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        ).distinct()
        val l = HomeStore.layout
        val dock = packages.mapNotNull { p -> apps.firstOrNull { it.owner == p } }.take(l.dockSlots)
            .mapIndexed { i, a -> HomeItem(UUID.randomUUID().toString(), HomeLayout.DOCK, x = i, appKey = a.key()) }
        // anything already on the home screen (added from the drawer) stays; only an empty dock is filled
        val items = if (l.items.any { it.page == HomeLayout.DOCK }) l.items else l.items + dock
        HomeStore.set(this, l.copy(seeded = true, items = items))
    }

    override fun onStart() {
        super.onStart()
        shown = this
        startedAt = SystemClock.uptimeMillis()
        returns++
        turning.start()
        Shortcuts.refreshMissing(this)
        Widgets.startListening(this)
    }

    override fun onResume() {
        super.onResume()
        opener.clear()
        reloadConfig() // the drawer on top may have changed the icon theme or colours
    }

    override fun onPause() {
        super.onPause()
        opener.onPause()
    }

    /** A touch while the icon is still landing: the screen has to be the real one. */
    override fun onUserInteraction() {
        super.onUserInteraction()
        closingIcon.finish()
    }

    override fun onStop() {
        super.onStop()
        turning.stop()
        opener.clear()
        if (shown === this) shown = null
        if (leaving) { leaving = false; slide.snapClosed() }
        Widgets.stopListening(this)
        // leaving normally counts as a healthy run
        main.removeCallbacks(markHealthy)
        HomeRole.startedFine(this)
    }

    /** Home button: close the drawer if it's open and go back to the first page. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!intent.hasCategory(Intent.CATEGORY_HOME)) return
        MainActivity.instance?.get()?.takeIf { !it.isFinishing }?.finish()
        // coming from an app: it shrinks into its icon, and the page stays the one it was opened from
        val arriving = shown == null || SystemClock.uptimeMillis() - startedAt < 700
        val from = GestureHome.from(intent)
        opener.clear()
        // an app in landscape leaves the screen turned for a moment: positions mean something else then
        @Suppress("DEPRECATION") val turnedScreen = windowManager.defaultDisplay.rotation != android.view.Surface.ROTATION_0
        if (from != null && !turnedScreen && config.closeIntoIcon && config.inAppAnimations) homeIcons.closing(from.app, from.user, opener.fromWidget)?.let { closingIcon.start(from, it) }
        when {
            !slide.open -> if (!arriving) homePresses++
            // arriving from another app: be home at once; pressed on the drawer: slide it away
            arriving -> slide.snapClosed()
            else -> slide.settle(false)
        }
    }

    companion object {
        /** On screen, possibly with the drawer over it. */
        val visible: Boolean get() = shown != null
        /** The home screen, while it is on screen. */
        val current: HomeActivity? get() = shown
        private var shown: HomeActivity? = null
    }

    @Deprecated("Widget bind/configure use the classic result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        widgetAdder.onResult(requestCode, resultCode)
    }
}

/**
 * Where the drawer waits below the screen and slides from. Only the layer moves with the finger; nothing inside
 * is composed, laid out or drawn again.
 */
@Composable
private fun DrawerSlot(slide: DrawerSlide, panelTop: Float, content: @Composable () -> Unit) {
    val onScreen by remember { derivedStateOf { slide.shown > 0f } }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                // the empty margin above the panel doesn't count: the panel shows from the first pixel of the swipe
                slide.travel = (size.height - panelTop).coerceAtLeast(size.height / 4f)
                // closed, it waits entirely off screen: its transparent margin would cover the dock and take its touches
                translationY = if (slide.shown > 0f) (1f - slide.shown) * slide.travel else size.height
                compositingStrategy = if (slide.shown < 1f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                alpha = if (slide.shown > 0f) 1f else 0f
            }
            .then(if (onScreen) Modifier else Modifier.clearAndSetSemantics {})
    ) { content() }
}

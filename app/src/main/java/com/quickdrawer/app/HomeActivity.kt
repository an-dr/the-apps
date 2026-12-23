package com.quickdrawer.app

import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.lifecycleScope
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.AppRepository
import com.quickdrawer.app.data.CategoryStore
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.HomeItem
import com.quickdrawer.app.data.HomeLayout
import com.quickdrawer.app.data.HomeStore
import com.quickdrawer.app.ui.DrawerColors
import com.quickdrawer.app.ui.HomeScreen
import com.quickdrawer.app.ui.key
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/** The Apps as the phone's home screen. Off until the user turns it on in Settings; the drawer opens on top of it. */
class HomeActivity : ComponentActivity() {
    private var apps by mutableStateOf<List<AppEntry>>(emptyList())
    private var config by mutableStateOf(DrawerConfig())
    private var homePresses by mutableIntStateOf(0)
    private val widgetAdder = WidgetAdder(this)
    private val main = Handler(Looper.getMainLooper())
    private val markHealthy = Runnable { HomeRole.startedFine(this) }
    private var refresh: Job? = null

    private val packagesChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val pkg = intent.data?.schemeSpecificPart
            if (intent.action == Intent.ACTION_PACKAGE_REMOVED && pkg != null && !intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) {
                HomeStore.set(context, HomeStore.layout.withoutPackage(pkg).compact())
            }
            // updates come in bursts: reload once they settle
            refresh?.cancel()
            refresh = lifecycleScope.launch { delay(600); apps = AppRepository.getApps(applicationContext, forceRefresh = true) }
        }
    }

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
        reloadConfig()
        KeepAliveService.sync(this)
        registerReceiver(packagesChanged, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        })
        lifecycleScope.launch {
            apps = AppRepository.getApps(applicationContext)
            if (!HomeStore.layout.seeded) seedDock()
        }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val named = remember(apps, config.customLabels) {
                    apps.map { a -> config.customLabels[a.key()]?.let { a.copy(label = it) } ?: a }
                }
                HomeScreen(
                    apps = named,
                    config = config,
                    layout = HomeStore.layout,
                    onLayout = { HomeStore.set(this, it) },
                    homePresses = homePresses,
                    onLaunch = { app, from -> launchEntry(app, from.takeIf { config.inAppAnimations }) },
                    onOpenDrawer = ::openDrawer,
                    onAddWidget = ::addWidget
                )
            }
        }
    }

    private fun reloadConfig() {
        config = CategoryStore(applicationContext).load()
        DrawerColors.accent = Color(config.accentColor)
        DrawerColors.panel = Color(config.panelColor)
    }

    private fun openDrawer() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun addWidget(info: AppWidgetProviderInfo, page: Int) = widgetAdder.start(info) { id ->
        val l = HomeStore.layout
        HomeStore.set(this, l.add(
            HomeItem("w$id", w = WidgetAdder.columns(info, l.cols), h = WidgetAdder.rows(info, l.rows), widgetId = id), fromPage = page
        ))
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
        val dock = packages.mapNotNull { p -> apps.firstOrNull { it.packageName == p } }.take(l.dockSlots)
            .mapIndexed { i, a -> HomeItem(UUID.randomUUID().toString(), HomeLayout.DOCK, x = i, appKey = a.key()) }
        // anything already on the home screen (added from the drawer) stays; only an empty dock is filled
        val items = if (l.items.any { it.page == HomeLayout.DOCK }) l.items else l.items + dock
        HomeStore.set(this, l.copy(seeded = true, items = items))
    }

    override fun onStart() {
        super.onStart()
        shown = this
        Widgets.startListening(this)
    }

    override fun onResume() {
        super.onResume()
        reloadConfig() // the drawer on top may have changed the icon theme or colours
    }

    override fun onStop() {
        super.onStop()
        if (shown === this) shown = null
        Widgets.stopListening(this)
        // leaving normally counts as a healthy run
        main.removeCallbacks(markHealthy)
        HomeRole.startedFine(this)
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(packagesChanged) }
        super.onDestroy()
    }

    /** Home button: close the drawer if it's open and go back to the first page. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!intent.hasCategory(Intent.CATEGORY_HOME)) return
        MainActivity.instance?.get()?.takeIf { !it.isFinishing }?.finish()
        homePresses++
    }

    companion object {
        /** On screen, possibly with the drawer over it. */
        val visible: Boolean get() = shown != null
        private var shown: HomeActivity? = null
    }

    @Deprecated("Widget bind/configure use the classic result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        widgetAdder.onResult(requestCode, resultCode)
    }
}

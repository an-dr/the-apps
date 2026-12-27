package me.agramakov.theapps.ui

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import me.agramakov.theapps.Phone
import me.agramakov.theapps.ScreenTest
import me.agramakov.theapps.data.AppEntry
import me.agramakov.theapps.data.DrawerConfig

/** Shows the drawer and records what it asks for. Every icon drag needs a phone-sized panel, so margins are off. */
abstract class DrawerTest : ScreenTest() {
    protected var config by mutableStateOf(DrawerConfig(marginV = 0, marginH = 0, iconModelV2 = true))
    protected var apps by mutableStateOf(
        listOf(
            Phone.entry("Maps"), Phone.entry("Notes"), Phone.entry("Clock"), Phone.entry("Radio"), Phone.entry("Bank"),
            Phone.entry("Chat", "social"), Phone.entry("Forum", "social"), Phone.entry("Music", "media"), Phone.entry("Chess", "games")
        ).sortedBy { it.label }
    )
    protected var loading by mutableStateOf(false)
    protected var closeSignal by mutableIntStateOf(0)
    protected val launched = mutableListOf<String>()
    protected val split = mutableListOf<String>()
    protected val widgets = mutableListOf<Pair<String, AppWidgetProviderInfo>>()
    protected val homeWidgets = mutableListOf<AppWidgetProviderInfo>()
    protected var closed = 0
    /** Tells the drawer that the phone is on its side; the window stays as it is. */
    protected var wide by mutableStateOf<Boolean?>(null)
    protected var pulled = 0f

    protected fun app(label: String): AppEntry = apps.first { it.label == label }
    protected fun key(label: String) = app(label).key()

    protected fun open(hosted: Boolean = false, blur: Boolean = true) {
        ui.setContent { androidx.compose.material3.MaterialTheme(androidx.compose.material3.darkColorScheme()) {
            val screen = androidx.compose.ui.platform.LocalConfiguration.current
            val turned = wide?.let { w -> android.content.res.Configuration(screen).apply { orientation = if (w) android.content.res.Configuration.ORIENTATION_LANDSCAPE else android.content.res.Configuration.ORIENTATION_PORTRAIT } } ?: screen
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalConfiguration provides turned) {
            DrawerScreen(
                apps = apps, isLoading = loading, config = config, onConfigChange = { config = it },
                onLaunchApp = { a, _ -> launched += a.label }, onLaunchSplit = { split += it.label },
                onAddWidget = { g, i -> widgets += g to i }, onAddHomeWidget = { homeWidgets += it }, onDismiss = { closed++ }, blurSupported = blur, appVersion = "9.9",
                onExport = { "backup" }, onImport = { it == "backup" }, onDismissProgress = { pulled = maxOf(pulled, it) },
                closeSignal = closeSignal, hosted = hosted
            )
            }
        } }
        settle(1000)
    }

    protected fun editMode() { tapIcon("More"); tap(if (shows("Edit mode: Off")) "Edit mode: Off" else "Edit mode: On") }
}

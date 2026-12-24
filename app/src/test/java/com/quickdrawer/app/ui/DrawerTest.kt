package com.quickdrawer.app.ui

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.quickdrawer.app.Phone
import com.quickdrawer.app.ScreenTest
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.DrawerConfig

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
    protected var pulled = 0f

    protected fun app(label: String): AppEntry = apps.first { it.label == label }
    protected fun key(label: String) = app(label).key()

    protected fun open(hosted: Boolean = false, blur: Boolean = true, quarter: Int = 0) {
        ui.setContent { androidx.compose.material3.MaterialTheme(androidx.compose.material3.darkColorScheme()) {
            val drawer = @androidx.compose.runtime.Composable { DrawerScreen(
                apps = apps, isLoading = loading, config = config, onConfigChange = { config = it },
                onLaunchApp = { a, _ -> launched += a.label }, onLaunchSplit = { split += it.label },
                onAddWidget = { g, i -> widgets += g to i }, onAddHomeWidget = { homeWidgets += it }, onDismiss = { closed++ }, blurSupported = blur, appVersion = "9.9",
                onExport = { "backup" }, onImport = { it == "backup" }, onDismissProgress = { pulled = maxOf(pulled, it) },
                closeSignal = closeSignal, hosted = hosted
            ) }
            androidx.compose.runtime.CompositionLocalProvider(LocalQuarter provides quarter) { if (quarter == 0) drawer() else TurnedArea(quarter) { drawer() } }
        } }
        settle(1000)
    }

    protected fun editMode() { tapIcon("More"); tap(if (shows("Edit mode: Off")) "Edit mode: Off" else "Edit mode: On") }
}

package me.agramakov.theapps

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.remember
import me.agramakov.theapps.data.CategoryStore
import me.agramakov.theapps.ui.PinShortcutSheet
import me.agramakov.theapps.ui.PinWidgetSheet
import me.agramakov.theapps.ui.WallpaperColours
import me.agramakov.theapps.ui.drawerBorderFor

/**
 * Another app wants to put a widget or a shortcut on the home screen. Android sends that to the current home app, and
 * tells apps that it isn't possible at all if the home app has nothing like this.
 */
class PinActivity : ComponentActivity() {
    private val widgetAdder = WidgetAdder(this)
    private companion object { const val TAKEN_BACK = "The app took its request back. Try again there." }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = runCatching { getSystemService(LauncherApps::class.java).getPinItemRequest(intent) }.getOrNull()
        if (request?.isValid != true) return finish()
        val shortcut = if (request.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT) request.shortcutInfo ?: return finish() else null
        val info = if (shortcut == null) request.getAppWidgetProviderInfo(this) ?: return finish() else null
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        WallpaperColours.load(this)
        val config = CategoryStore(applicationContext).load()
        applyColors(config)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                if (shortcut != null) PinShortcutSheet(remember { Shortcuts.entry(this, shortcut) }, drawerBorderFor(config), onCancel = ::finish, onAdd = {
                    val taken = runCatching { request.accept() }.getOrDefault(false)
                    val added = taken && Shortcuts.toHome(this, shortcut)
                    Toast.makeText(this, if (added) "Added to the home screen" else if (taken) "It's already on the home screen" else TAKEN_BACK, Toast.LENGTH_SHORT).show()
                    finish()
                })
                else if (info != null) PinWidgetSheet(info, drawerBorderFor(config), onCancel = ::finish, onAdd = {
                    // the app that asked sets its widget up itself once it hears that it was added
                    widgetAdder.start(info, setup = false) { id ->
                        val taken = runCatching { request.accept(Bundle().apply { putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, id) }) }.getOrDefault(false)
                        if (taken) WidgetAdder.toHome(this, info, id) else Widgets.delete(this, id)
                        Toast.makeText(this, if (taken) "Added to the home screen" else TAKEN_BACK, Toast.LENGTH_SHORT).show()
                        finish()
                    }
                })
            }
        }
    }

    @Deprecated("Widget binding uses the classic result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        widgetAdder.onResult(requestCode, resultCode)
    }
}

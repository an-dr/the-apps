package com.quickdrawer.app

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
import com.quickdrawer.app.data.CategoryStore
import com.quickdrawer.app.ui.PinWidgetSheet
import com.quickdrawer.app.ui.WallpaperColours
import com.quickdrawer.app.ui.drawerBorderFor

/**
 * Another app wants to put one of its widgets on the home screen. Android sends that to the current home app, and
 * tells apps that it isn't possible at all if the home app has nothing like this.
 */
class PinActivity : ComponentActivity() {
    private val widgetAdder = WidgetAdder(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = runCatching { getSystemService(LauncherApps::class.java).getPinItemRequest(intent) }.getOrNull()
        val info = request?.takeIf { it.isValid }?.getAppWidgetProviderInfo(this) ?: return finish()
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        WallpaperColours.load(this)
        val config = CategoryStore(applicationContext).load()
        applyColors(config)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                PinWidgetSheet(info, drawerBorderFor(config), onCancel = ::finish, onAdd = {
                    // the app that asked sets its widget up itself once it hears that it was added
                    widgetAdder.start(info, setup = false) { id ->
                        val taken = runCatching { request.accept(Bundle().apply { putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, id) }) }.getOrDefault(false)
                        if (taken) WidgetAdder.toHome(this, info, id) else Widgets.delete(this, id)
                        Toast.makeText(this, if (taken) "Added to the home screen" else "The app took its request back. Try again there.", Toast.LENGTH_SHORT).show()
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

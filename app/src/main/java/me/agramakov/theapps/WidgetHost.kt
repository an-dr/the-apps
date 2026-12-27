package me.agramakov.theapps

import android.app.Activity
import android.app.ActivityOptions
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/** One AppWidgetHost for the whole app; widget views are recreated each time the drawer opens. */
object Widgets {
    private const val HOST_ID = 0x7A99
    @Volatile private var hostRef: AppWidgetHost? = null

    /** Its views tell when their app has changed them: the background may be another one then. */
    private class Host(ctx: Context) : AppWidgetHost(ctx, HOST_ID) {
        override fun onCreateView(context: Context, id: Int, info: AppWidgetProviderInfo?): android.appwidget.AppWidgetHostView = object : android.appwidget.AppWidgetHostView(context) {
            override fun updateAppWidget(views: android.widget.RemoteViews?) {
                super.updateAppWidget(views)
                me.agramakov.theapps.ui.WidgetPlates.changed(id)
            }
        }
    }

    fun host(ctx: Context): AppWidgetHost =
        hostRef ?: synchronized(this) { hostRef ?: Host(ctx.applicationContext).also { hostRef = it } }

    // The home screen and the drawer can be on screen together; widgets update while either one is
    private val listeners = mutableSetOf<Any>()

    fun startListening(owner: Context) {
        listeners += owner
        runCatching { host(owner).startListening() }
    }

    fun stopListening(owner: Context) {
        listeners -= owner
        if (listeners.isEmpty()) runCatching { host(owner).stopListening() }
    }

    fun manager(ctx: Context): AppWidgetManager = AppWidgetManager.getInstance(ctx.applicationContext)

    fun info(ctx: Context, id: Int): AppWidgetProviderInfo? = manager(ctx).getAppWidgetInfo(id)

    /** Home-screen widgets the user can add, sorted by app then name. */
    fun providers(ctx: Context): List<AppWidgetProviderInfo> =
        listOfNotNull(android.os.Process.myUserHandle(), WorkProfile.user(ctx))
            .flatMap { runCatching { manager(ctx).getInstalledProvidersForProfile(it) }.getOrDefault(emptyList()) }
            .filter { (it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0 }
            .sortedWith(compareBy({ appLabel(ctx, it).lowercase() }, { it.loadLabel(ctx.packageManager).lowercase() }))

    /** Home-screen widgets of one app. */
    fun of(ctx: Context, app: me.agramakov.theapps.data.AppEntry): List<AppWidgetProviderInfo> = runCatching {
        manager(ctx).getInstalledProvidersForPackage(app.packageName, app.work ?: android.os.Process.myUserHandle())
    }.getOrNull().orEmpty().filter { (it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0 }

    fun isWork(info: AppWidgetProviderInfo) = info.profile != android.os.Process.myUserHandle()

    fun appLabel(ctx: Context, info: AppWidgetProviderInfo): String {
        val name = runCatching {
            ctx.getSystemService(android.content.pm.LauncherApps::class.java)
                .getApplicationInfo(info.provider.packageName, 0, info.profile).loadLabel(ctx.packageManager).toString()
        }.getOrDefault(info.provider.packageName)
        return if (isWork(info)) "$name (work)" else name
    }

    fun appIcon(ctx: Context, info: AppWidgetProviderInfo): ImageBitmap? = runCatching {
        val app = ctx.getSystemService(android.content.pm.LauncherApps::class.java).getApplicationInfo(info.provider.packageName, 0, info.profile)
        ctx.packageManager.run { getUserBadgedIcon(app.loadIcon(this), info.profile) }.toBitmap(96, 96).asImageBitmap()
    }.getOrNull()

    /** Opens the widget's own settings screen. False if there is none or it refused. */
    fun configure(ctx: Context, id: Int, requestCode: Int = REQ_RECONFIGURE): Boolean {
        val activity = generateSequence(ctx) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull() ?: return false
        // from Android 14 the system only opens it if we say that we want it on screen
        @Suppress("DEPRECATION")
        val options = if (Build.VERSION.SDK_INT >= 34) ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle() else null
        return runCatching { host(ctx).startAppWidgetConfigureActivityForResult(activity, id, 0, requestCode, options) }.isSuccess
    }

    /** Changing an existing widget: nothing to do afterwards, whatever the result. */
    private const val REQ_RECONFIGURE = 7103

    /** Ids below zero are the app's own widgets. */
    fun delete(ctx: Context, id: Int) = if (id < 0) me.agramakov.theapps.data.StyleStore.remove(ctx, id) else runCatching { host(ctx).deleteAppWidgetId(id) }.let {}
}

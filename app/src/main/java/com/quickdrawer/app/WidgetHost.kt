package com.quickdrawer.app

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context

/** One AppWidgetHost for the whole app; widget views are recreated each time the drawer opens. */
object Widgets {
    private const val HOST_ID = 0x7A99
    @Volatile private var hostRef: AppWidgetHost? = null

    fun host(ctx: Context): AppWidgetHost =
        hostRef ?: synchronized(this) { hostRef ?: AppWidgetHost(ctx.applicationContext, HOST_ID).also { hostRef = it } }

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

    fun isWork(info: AppWidgetProviderInfo) = info.profile != android.os.Process.myUserHandle()

    fun appLabel(ctx: Context, info: AppWidgetProviderInfo): String {
        val name = runCatching {
            ctx.getSystemService(android.content.pm.LauncherApps::class.java)
                .getApplicationInfo(info.provider.packageName, 0, info.profile).loadLabel(ctx.packageManager).toString()
        }.getOrDefault(info.provider.packageName)
        return if (isWork(info)) "$name (work)" else name
    }

    fun delete(ctx: Context, id: Int) = runCatching { host(ctx).deleteAppWidgetId(id) }
}

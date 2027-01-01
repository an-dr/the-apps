package dev.an_dr.theapps

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Build
import dev.an_dr.theapps.data.HomeItem
import dev.an_dr.theapps.data.HomeStore

/** Adding a widget: allocate an id, ask to bind if needed, show the widget's own setup, then [Pending.done]. */
class WidgetAdder(private val activity: Activity) {
    private class Pending(val id: Int, val info: AppWidgetProviderInfo, val setup: Boolean, val done: (Int) -> Unit)
    private var pending: Pending? = null

    /** [setup]: open the widget's own setup, if it has one. */
    fun start(info: AppWidgetProviderInfo, setup: Boolean = true, done: (id: Int) -> Unit) {
        cancel()
        val id = Widgets.host(activity).allocateAppWidgetId()
        pending = Pending(id, info, setup, done)
        if (Widgets.manager(activity).bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)) configureOrFinish()
        else @Suppress("DEPRECATION") activity.startActivityForResult(
            Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile),
            REQ_BIND
        )
    }

    private fun configureOrFinish() {
        val p = pending ?: return
        if (!p.setup || p.info.configure == null) return finish()
        if (!Widgets.configure(activity, p.id, REQ_CONFIG)) finish()
    }

    private fun finish() {
        val p = pending ?: return
        pending = null
        p.done(p.id)
    }

    private fun cancel() {
        pending?.let { Widgets.delete(activity, it.id) }
        pending = null
    }

    fun onResult(requestCode: Int, resultCode: Int) {
        when (requestCode) {
            REQ_BIND -> if (resultCode == Activity.RESULT_OK) configureOrFinish() else cancel()
            REQ_CONFIG -> if (resultCode == Activity.RESULT_OK) finish() else cancel()
        }
    }

    companion object {
        private const val REQ_BIND = 7101
        private const val REQ_CONFIG = 7102

        /** Puts a widget that was just set up on the home screen, on [page] or the next one with room. */
        fun toHome(ctx: android.content.Context, info: AppWidgetProviderInfo, id: Int, page: Int = HomeStore.layout.home) {
            HomeStore.load(ctx)
            val l = HomeStore.layout
            HomeStore.set(ctx, l.add(HomeItem("w$id", w = columns(info, l.cols), h = rows(info, l.rows), widgetId = id), fromPage = page))
        }

        fun columns(i: AppWidgetProviderInfo, max: Int) =
            (if (Build.VERSION.SDK_INT >= 31 && i.targetCellWidth > 0) i.targetCellWidth else (i.minWidth + 30) / 70).coerceIn(1, max)
        fun rows(i: AppWidgetProviderInfo, max: Int) =
            (if (Build.VERSION.SDK_INT >= 31 && i.targetCellHeight > 0) i.targetCellHeight else (i.minHeight + 30) / 70).coerceIn(1, max)
    }
}

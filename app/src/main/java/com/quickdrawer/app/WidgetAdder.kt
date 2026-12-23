package com.quickdrawer.app

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Build

/** Adding a widget: allocate an id, ask to bind if needed, show the widget's own setup, then [Pending.done]. */
class WidgetAdder(private val activity: Activity) {
    private class Pending(val id: Int, val info: AppWidgetProviderInfo, val done: (Int) -> Unit)
    private var pending: Pending? = null

    fun start(info: AppWidgetProviderInfo, done: (id: Int) -> Unit) {
        cancel()
        val id = Widgets.host(activity).allocateAppWidgetId()
        pending = Pending(id, info, done)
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
        if (p.info.configure == null) return finish()
        runCatching { Widgets.host(activity).startAppWidgetConfigureActivityForResult(activity, p.id, 0, REQ_CONFIG, null) }
            .onFailure { finish() }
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

        fun columns(i: AppWidgetProviderInfo, max: Int) =
            (if (Build.VERSION.SDK_INT >= 31 && i.targetCellWidth > 0) i.targetCellWidth else (i.minWidth + 30) / 70).coerceIn(1, max)
        fun rows(i: AppWidgetProviderInfo, max: Int) =
            (if (Build.VERSION.SDK_INT >= 31 && i.targetCellHeight > 0) i.targetCellHeight else (i.minHeight + 30) / 70).coerceIn(1, max)
    }
}

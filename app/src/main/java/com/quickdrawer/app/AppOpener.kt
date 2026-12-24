package com.quickdrawer.app

import android.app.Activity
import android.app.ActivityOptions
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentSender
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.AppOpening
import com.quickdrawer.app.data.DrawerConfig

/** The chosen way for apps to open; Android's own while animations are off. */
val DrawerConfig.opening: AppOpening get() = if (inAppAnimations) appOpening else AppOpening.SYSTEM

/** A window that apps are opened from. */
interface OpensApps {
    val opener: AppOpener
    val openingStyle: AppOpening
}

/**
 * Growing out of an icon. Android only lets the phone's own home app animate another app's window freely, so this
 * draws the first half itself: the icon becomes a sheet in the app's colour that grows to the whole screen, and the
 * app's window appears on top of it.
 */
class AppOpener {
    /** [app] is null when only its package is known, as for a widget. */
    class Sheet(val from: Rect, val app: AppEntry?, val owner: ComponentName?, val look: DrawerConfig)

    var sheet by mutableStateOf<Sheet?>(null)
        private set
    private var waiting: Pair<Sheet, Long>? = null

    /** Widget whose app was opened last; it is what that app closes into. */
    var fromWidget: Int? = null
        private set

    fun open(app: AppEntry, from: Rect, look: DrawerConfig) {
        fromWidget = null
        sheet = Sheet(from, app, if (app.shortcut == null) ComponentName(app.packageName, app.activityName) else null, look)
    }

    /** A button in a widget may open its app, or do something without a window: that is only clear once ours is left. */
    internal fun mayOpen(widget: Int, owner: String?, from: Rect, grow: Boolean) {
        fromWidget = widget
        // the search box opens see-through, with this window staying in view
        waiting = if (grow && owner != "com.google.android.googlequicksearchbox") Sheet(from, null, owner?.let { ComponentName(it, "") }, DrawerConfig()) to SystemClock.uptimeMillis() else null
    }

    fun onPause() {
        waiting?.let { (s, since) -> if (SystemClock.uptimeMillis() - since < 1200) sheet = s }
        waiting = null
    }

    fun openedFromIcon() { fromWidget = null }
    fun clear() { sheet = null }
    fun clear(done: Sheet) { if (sheet === done) sheet = null }
}

/**
 * How Android should bring in the window. For another app it ignores animations of our own and only offers to scale
 * it up from a rectangle while it fades in, or to uncover it from one; every style is made out of those two.
 */
internal fun openingOptions(v: View, style: AppOpening, from: Rect?): Bundle? {
    val w = v.width; val h = v.height
    fun grow(x: Float, y: Float, part: Float) = ActivityOptions.makeScaleUpAnimation(v, (w * x).toInt(), (h * y).toInt(), (w * part).toInt(), (h * part).toInt())
    return when (style) {
        // over our own sheet, so it only has to fade in
        AppOpening.GROW -> if (from == null) null else grow(0f, 0f, 1f)
        AppOpening.REVEAL -> from?.let { ActivityOptions.makeClipRevealAnimation(v, it.left.toInt(), it.top.toInt(), it.width.toInt(), it.height.toInt()) }
        AppOpening.SLIDE -> grow(0.04f, 0.4f, 0.92f)
        AppOpening.ZOOM -> grow(0.1f, 0.1f, 0.8f)
        AppOpening.FADE -> grow(0f, 0f, 1f)
        AppOpening.SYSTEM -> null
        AppOpening.NONE -> ActivityOptions.makeCustomAnimation(v.context, 0, 0)
    }?.toBundle()
}

/**
 * Widgets start their apps through the context they were created with. This one adds the opening animation; everything
 * else in the widget's own options is kept.
 */
internal class WidgetContext(base: Context, private val widget: Int) : ContextWrapper(base) {
    var view: AppWidgetHostView? = null

    override fun startIntentSender(intent: IntentSender, fillInIntent: Intent?, flagsMask: Int, flagsValues: Int, extraFlags: Int, options: Bundle?) =
        super.startIntentSender(intent, fillInIntent, flagsMask, flagsValues, extraFlags, runCatching { animated(options, intent.creatorPackage) }.getOrDefault(options))

    fun animated(theirs: Bundle?, owner: String?): Bundle? {
        val v = view ?: return theirs
        val window = generateSequence<Context>(this) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull() ?: return theirs
        val host = window as? OpensApps ?: return theirs
        val at = IntArray(2).also(v::getLocationInWindow)
        val from = Rect(at[0].toFloat(), at[1].toFloat(), (at[0] + v.width).toFloat(), (at[1] + v.height).toFloat())
        host.opener.mayOpen(widget, owner, from, host.openingStyle == AppOpening.GROW)
        val ours = openingOptions(window.window.decorView, host.openingStyle, from) ?: return theirs
        return Bundle(ours).apply {
            theirs?.keySet()?.forEach { k -> if (!k.contains("anim", true) && !k.endsWith("packageName")) @Suppress("DEPRECATION") when (val x = theirs.get(k)) {
                is Int -> putInt(k, x); is Boolean -> putBoolean(k, x); is Long -> putLong(k, x); is String -> putString(k, x)
                is android.os.Parcelable -> putParcelable(k, x)
            } }
        }
    }
}

fun Widgets.createView(ctx: Context, id: Int, info: AppWidgetProviderInfo): AppWidgetHostView {
    val c = WidgetContext(ctx, id)
    return host(ctx).createView(c, id, info).also { c.view = it }
}

/** The colour an app starts with, as its splash screen would have it. Reads the app's theme: call in the background. */
object StartColours {
    private val known = java.util.concurrent.ConcurrentHashMap<String, Int>()

    fun plain(ctx: Context) = Color(if (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES) 0xFF1B1B1F else 0xFFFAFAFA)

    fun of(ctx: Context, app: ComponentName): Color? {
        val key = "${app.packageName} ${ctx.resources.configuration.uiMode}"
        known[key]?.let { return Color(it) }
        return runCatching {
            val pm = ctx.packageManager
            val activity = if (app.className.isEmpty()) pm.getLaunchIntentForPackage(app.packageName)?.component ?: return null else app
            val theirs = ctx.createPackageContext(app.packageName, 0).apply { setTheme(pm.getActivityInfo(activity, 0).themeResource) }
            // in ascending order, as Android wants it
            val wanted = if (Build.VERSION.SDK_INT >= 31) intArrayOf(android.R.attr.windowBackground, android.R.attr.windowSplashScreenBackground) else intArrayOf(android.R.attr.windowBackground)
            val a = theirs.obtainStyledAttributes(wanted)
            val found = wanted.indices.reversed().firstNotNullOfOrNull { i -> (a.getDrawable(i) as? ColorDrawable)?.color?.takeIf { it ushr 24 == 255 } }
            a.recycle()
            found?.also { known[key] = it }?.let { Color(it) }
        }.getOrNull()
    }
}

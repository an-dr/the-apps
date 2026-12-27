package me.agramakov.theapps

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
import me.agramakov.theapps.data.AppEntry
import me.agramakov.theapps.data.AppOpening
import me.agramakov.theapps.data.DrawerConfig

/** The chosen way for apps to open; Android's own while animations are off. */
val DrawerConfig.opening: AppOpening get() = if (inAppAnimations) appOpening else AppOpening.SYSTEM

/** A window that apps are opened from. */
interface OpensApps {
    val opener: AppOpener
    val openingStyle: AppOpening
}

/**
 * The opening animation. Android only lets the phone's own home app animate another app's window freely; all others
 * get a plain fade. So this draws the movement itself: a sheet in the app's colour, with its icon, comes in the chosen
 * way (out of the icon, from below, ...) and the app's window fades in on top once it is ready.
 */
class AppOpener {
    /** [app] is null when only its package is known, as for a widget. */
    class Sheet(val from: Rect, val app: AppEntry?, val owner: ComponentName?, val look: DrawerConfig, val style: AppOpening, val tile: me.agramakov.theapps.ui.StartTile? = null)

    var sheet by mutableStateOf<Sheet?>(null)
        private set
    private var waiting: Sheet? = null

    /** Widget whose app was opened last; it is what that app closes into. */
    var fromWidget: Int? = null
        private set

    fun open(app: AppEntry, from: Rect, look: DrawerConfig, style: AppOpening, tile: me.agramakov.theapps.ui.StartTile? = null) {
        openedFromIcon()
        sheet = Sheet(from, app, if (app.shortcut == null) ComponentName(app.packageName, app.activityName) else null, look, style, tile)
    }

    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private val late = Runnable { waiting?.let { sheet = it }; waiting = null }

    /** What was pressed in a widget last, until it is clear what that did. */
    private var pressed: Press? = null
    private var pressedAt = 0L

    /**
     * A button in a widget may open its app, or do something without a window: that is only clear once ours is left.
     * And not even then: many widgets go through an invisible activity to tick off an entry, for which this window
     * pauses as well, and is back in a moment. So what a [press] did is remembered; for a new one there is a short wait.
     */
    internal fun mayOpen(widget: Int, owner: String?, from: Rect, style: AppOpening, press: Press? = null) {
        main.removeCallbacks(late)
        fromWidget = widget; pressed = press; pressedAt = SystemClock.uptimeMillis()
        // the search box opens see-through, with this window staying in view
        waiting = if (style.drawn && owner != "com.google.android.googlequicksearchbox") Sheet(from, null, owner?.let { ComponentName(it, "") }, DrawerConfig(), style) else null
    }

    fun onPause() {
        // this has another reason
        if (SystemClock.uptimeMillis() - pressedAt >= 1200) { waiting = null; pressed = null }
        val s = waiting ?: return
        val opens = pressed?.let(Presses::opens)
        when {
            opens == false -> waiting = null
            opens == true || pressed == null -> { sheet = s; waiting = null }
            else -> main.postDelayed(late, 250)
        }
    }

    /** This window is in front again. If it never was out of sight, nothing has opened. */
    fun onResume() { if (settle(false)) fromWidget = null; clear() }

    fun onStop() { settle(true); clear() }

    private fun settle(opened: Boolean): Boolean {
        main.removeCallbacks(late); waiting = null
        val p = pressed ?: return false
        pressed = null; Presses.learn(p, opened)
        return true
    }

    fun openedFromIcon() { fromWidget = null; pressed = null; waiting = null; main.removeCallbacks(late) }
    fun clear() { sheet = null }
    fun clear(done: Sheet) { if (sheet === done) sheet = null }
}

/** A button in a widget: what it sends, and what it adds for the entry it belongs to. */
internal data class Press(val sender: IntentSender, val adds: String)

/** Whether pressing something in a widget opens a window. */
internal object Presses {
    private val known = object : LinkedHashMap<Press, Boolean>(64, 0.75f, true) {
        override fun removeEldestEntry(e: Map.Entry<Press, Boolean>) = size > 300
    }

    fun learn(p: Press, opened: Boolean) { known[p] = opened }

    /** Null = not known. The entries of a list share their sender: once one of them only did something, any other may too. */
    fun opens(p: Press): Boolean? = known[p] ?: if (known.any { (k, opened) -> !opened && k.sender == p.sender }) false else null

    fun of(sender: IntentSender, adds: Intent?) = Press(sender, runCatching { describe(adds) }.getOrDefault(""))

    private fun describe(i: Intent?): String = if (i == null) "" else "${i.action} ${i.dataString} ${i.component?.flattenToShortString()} " + i.extras?.let { b ->
        @Suppress("DEPRECATION") b.keySet().sorted().joinToString { k -> k + "=" + when (val v = b.get(k)) { is Intent -> "(" + describe(v) + ")"; is Number, is String, is Boolean -> v.toString(); else -> v?.javaClass?.name } }
    }

    /** False if it is certain that there will be no window. */
    fun mayOpen(sender: IntentSender, adds: Intent?): Boolean {
        // Google's library for widgets says it itself, for the entries of a list
        val kind = runCatching { adds?.getStringExtra("ACTION_TYPE") }.getOrNull()
        if (kind in setOf("BROADCAST", "SERVICE", "FOREGROUND_SERVICE", "CALLBACK")) return false
        return Build.VERSION.SDK_INT < 31 || isActivity(sender) != false
    }

    /** Only a PendingIntent can be asked; in a parcel the two are the same. */
    @androidx.annotation.RequiresApi(31)
    private fun isActivity(sender: IntentSender): Boolean? = runCatching {
        val p = android.os.Parcel.obtain()
        try { sender.writeToParcel(p, 0); p.setDataPosition(0); android.app.PendingIntent.readPendingIntentOrNullFromParcel(p)?.isActivity } finally { p.recycle() }
    }.getOrNull()
}

/** How Android should bring in the window itself: over our sheet it only fades in, in its place. */
internal fun openingOptions(v: View, style: AppOpening): Bundle? = when {
    style.drawn -> ActivityOptions.makeScaleUpAnimation(v, 0, 0, v.width, v.height).toBundle()
    style == AppOpening.NONE -> ActivityOptions.makeCustomAnimation(v.context, 0, 0).toBundle()
    else -> null
}

/**
 * Widgets start their apps through the context they were created with. This one adds the opening animation; everything
 * else in the widget's own options is kept.
 */
internal class WidgetContext(base: Context, private val widget: Int) : ContextWrapper(base) {
    var view: AppWidgetHostView? = null

    override fun startIntentSender(intent: IntentSender, fillInIntent: Intent?, flagsMask: Int, flagsValues: Int, extraFlags: Int, options: Bundle?) =
        super.startIntentSender(intent, fillInIntent, flagsMask, flagsValues, extraFlags, if (Presses.mayOpen(intent, fillInIntent)) runCatching { animated(options, intent.creatorPackage, Presses.of(intent, fillInIntent)) }.getOrDefault(options) else options)

    fun animated(theirs: Bundle?, owner: String?, press: Press? = null): Bundle? {
        val v = view ?: return theirs
        val window = generateSequence<Context>(this) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull() ?: return theirs
        val host = window as? OpensApps ?: return theirs
        val at = IntArray(2).also(v::getLocationInWindow)
        val from = Rect(at[0].toFloat(), at[1].toFloat(), (at[0] + v.width).toFloat(), (at[1] + v.height).toFloat())
        host.opener.mayOpen(widget, owner, from, host.openingStyle, press)
        val ours = openingOptions(window.window.decorView, host.openingStyle) ?: return theirs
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

package me.agramakov.theapps

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.view.accessibility.AccessibilityEvent
import me.agramakov.theapps.data.AppEntry
import me.agramakov.theapps.data.SplitMethod

/** Accessibility service used only to trigger the system "split screen" action. Holds no screen data. */
class SplitService : AccessibilityService() {
    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    companion object {
        @Volatile var instance: SplitService? = null
    }
}

object SplitScreen {
    private val main = Handler(Looper.getMainLooper())

    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION") // its replacement only exists from Android 10
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName) == AppOpsManager.MODE_ALLOWED
    }

    fun accessibilityOn(): Boolean = SplitService.instance != null

    fun intentFor(entry: AppEntry, adjacent: Boolean) = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        component = ComponentName(entry.packageName, entry.activityName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (adjacent) addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
    }

    /** Last app in the foreground before the drawer (skips The Apps and the home screen). */
    fun previousApp(ctx: Context): String? {
        if (!hasUsageAccess(ctx)) return null
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        // every launcher counts as "home", also the phone's own one, which still shows the recent apps
        val launchers = ctx.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet() + ctx.packageName + "com.android.systemui"
        fun lastSince(ms: Long): String? {
            val events = usm.queryEvents(now - ms, now)
            var last: String? = null
            val e = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED && e.packageName !in launchers) last = e.packageName
            }
            return last
        }
        // an app that has been open for long was resumed long ago, so look further back when needed
        return lastSince(10 * 60_000L) ?: lastSince(12 * 60 * 60_000L)
    }

    /**
     * Opens [entry] in split screen using [method]. Calls [finish] to close the drawer at the right moment.
     * Returns a short message when the method can't run (missing permission, no previous app).
     */
    fun open(activity: Activity, entry: AppEntry, method: SplitMethod, finish: () -> Unit): String? {
        when (method) {
            SplitMethod.ADJACENT -> {
                if (runCatching { activity.startActivity(intentFor(entry, adjacent = true)) }.isFailure) return "Split screen: can't open ${entry.label}"
                finish()
            }
            SplitMethod.REOPEN_PREVIOUS -> {
                val prev = previousApp(activity) ?: return if (!hasUsageAccess(activity))
                    "Split screen: allow Usage access in Settings → System" else "Split screen: no previous app found"
                val prevIntent = activity.packageManager.getLaunchIntentForPackage(prev) ?: return "Split screen: can't reopen $prev"
                activity.startActivity(prevIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                // give the previous app a moment to come back, then open the new one next to it
                main.postDelayed({
                    runCatching { activity.startActivity(intentFor(entry, adjacent = true)) }
                    finish()
                }, 450)
            }
            SplitMethod.ACCESSIBILITY -> {
                val svc = SplitService.instance ?: return "Split screen: enable The Apps in Accessibility settings"
                finish() // drawer away so the system splits the app underneath
                main.postDelayed({
                    svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                    main.postDelayed({ runCatching { svc.startActivity(intentFor(entry, adjacent = true)) } }, 700)
                }, 250)
            }
        }
        return null
    }
}

package me.agramakov.theapps

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context

/**
 * Pulls down the notification shade. Android has no public call for it; launchers use this internal one, and
 * the accessibility service (if it's on for split screen) covers phones that block it. False if neither worked.
 */
@SuppressLint("WrongConstant", "PrivateApi")
fun openNotifications(ctx: Context): Boolean {
    val viaStatusBar = runCatching {
        val bar = ctx.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(bar)
    }.isSuccess
    return viaStatusBar || SplitService.instance?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS) == true
}

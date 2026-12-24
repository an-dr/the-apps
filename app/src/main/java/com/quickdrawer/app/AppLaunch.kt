package com.quickdrawer.app

import android.app.Activity
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.Process
import android.widget.Toast
import androidx.compose.ui.geometry.Rect
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.AppOpening
import com.quickdrawer.app.data.DrawerConfig

/** The chosen way for apps to open; Android's own while animations are off. */
val DrawerConfig.opening: AppOpening get() = if (inAppAnimations) appOpening else AppOpening.SYSTEM

private fun Activity.openingOptions(style: AppOpening, from: Rect?): Bundle? {
    val v = window.decorView
    fun own(anim: Int) = ActivityOptions.makeCustomAnimation(this, anim, R.anim.app_stay)
    return when (style) {
        AppOpening.GROW -> from?.let { ActivityOptions.makeScaleUpAnimation(v, it.left.toInt(), it.top.toInt(), it.width.toInt(), it.height.toInt()) }
        AppOpening.REVEAL -> from?.let { ActivityOptions.makeClipRevealAnimation(v, it.left.toInt(), it.top.toInt(), it.width.toInt(), it.height.toInt()) }
        AppOpening.SLIDE -> own(R.anim.app_slide_in)
        AppOpening.ZOOM -> own(R.anim.app_zoom_in)
        AppOpening.FADE -> own(R.anim.app_fade_in)
        AppOpening.SYSTEM -> null
        AppOpening.NONE -> ActivityOptions.makeCustomAnimation(this, 0, 0)
    }?.toBundle()
}

/** Opens an app or a shortcut; [from] is its icon on the screen. */
fun Activity.launchEntry(entry: AppEntry, from: Rect?, opening: AppOpening = AppOpening.SYSTEM) {
    val options = openingOptions(opening, from)
    entry.shortcut?.let { id ->
        val opened = runCatching {
            getSystemService(LauncherApps::class.java).startShortcut(entry.packageName, id, null, options, entry.work ?: Process.myUserHandle())
        }.isSuccess
        if (!opened) Toast.makeText(this, "${entry.label} isn't available any more", Toast.LENGTH_LONG).show()
        return
    }
    if (entry.work != null) {
        // a paused profile: Android itself offers to turn work apps on
        val opened = runCatching {
            getSystemService(LauncherApps::class.java)
                .startMainActivity(ComponentName(entry.packageName, entry.activityName), entry.work, null, options)
        }.isSuccess
        if (!opened) Toast.makeText(this, "Couldn't open the work app ${entry.label}", Toast.LENGTH_LONG).show()
        return
    }
    try {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(ComponentName(entry.packageName, entry.activityName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
            options
        )
    } catch (_: Exception) {
        packageManager.getLaunchIntentForPackage(entry.packageName)?.let {
            runCatching { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}

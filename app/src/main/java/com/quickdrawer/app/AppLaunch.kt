package com.quickdrawer.app

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process
import android.widget.Toast
import androidx.compose.ui.geometry.Rect
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.AppOpening
import com.quickdrawer.app.data.DrawerConfig

/** Opens an app or a shortcut; [from] is its icon on the screen. */
fun Activity.launchEntry(entry: AppEntry, from: Rect?, opening: AppOpening = AppOpening.SYSTEM, look: DrawerConfig = DrawerConfig()) {
    if (this is OpensApps) if (opening == AppOpening.GROW && from != null) opener.open(entry, from, look) else opener.openedFromIcon()
    val options = openingOptions(window.decorView, opening, from)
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
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                .addFlags(if (opening == AppOpening.NONE) Intent.FLAG_ACTIVITY_NO_ANIMATION else 0),
            options
        )
    } catch (_: Exception) {
        packageManager.getLaunchIntentForPackage(entry.packageName)?.let {
            runCatching { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}

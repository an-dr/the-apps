package me.agramakov.theapps

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process
import android.widget.Toast
import androidx.compose.ui.geometry.Rect
import me.agramakov.theapps.data.AppEntry
import me.agramakov.theapps.data.AppOpening
import me.agramakov.theapps.data.DrawerConfig

/** Time for the first frames of the sheet: an app that is already running is there almost at once. */
private const val HEAD_START = 48L

/** Opens an app or a shortcut; [from] is its icon on the screen. */
fun Activity.launchEntry(entry: AppEntry, from: Rect?, opening: AppOpening = AppOpening.SYSTEM, look: DrawerConfig = DrawerConfig(), tile: me.agramakov.theapps.ui.StartTile? = null) {
    if (this is OpensApps) {
        if (opening.drawn && from != null) {
            opener.open(entry, from, look, opening, tile)
            window.decorView.postDelayed({ start(entry, opening) }, HEAD_START)
            return
        }
        opener.openedFromIcon()
    }
    start(entry, opening)
}

private fun Activity.start(entry: AppEntry, opening: AppOpening) {
    val options = openingOptions(window.decorView, opening)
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

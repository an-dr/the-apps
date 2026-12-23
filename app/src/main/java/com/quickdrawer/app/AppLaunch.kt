package com.quickdrawer.app

import android.app.Activity
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Intent
import androidx.compose.ui.geometry.Rect
import com.quickdrawer.app.data.AppEntry

/** Opens an app, unfolding it out of its icon when [from] is given. */
fun Activity.launchEntry(entry: AppEntry, from: Rect?) {
    val options = from?.let {
        ActivityOptions.makeClipRevealAnimation(
            window.decorView, it.left.toInt(), it.top.toInt(), it.width.toInt(), it.height.toInt()
        ).toBundle()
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

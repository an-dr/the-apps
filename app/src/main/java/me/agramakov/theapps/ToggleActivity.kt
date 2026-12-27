package me.agramakov.theapps

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Invisible entry point for buttons, gestures and automation apps.
 * TOGGLE (default): close the drawer if it is showing, otherwise open it.
 * OPEN / CLOSE: one direction only.
 */
class ToggleActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action == Intent.ACTION_CREATE_SHORTCUT) {
            // a launcher asked for a shortcut: hand it a "toggle" one
            val target = Intent(ACTION_TOGGLE).setClassName(packageName, ToggleActivity::class.java.name)
            val sm = getSystemService(android.content.pm.ShortcutManager::class.java)
            val info = android.content.pm.ShortcutInfo.Builder(this, "toggle")
                .setShortLabel(getString(R.string.shortcut_toggle))
                .setIcon(android.graphics.drawable.Icon.createWithResource(this, R.mipmap.ic_launcher))
                .setIntent(target).build()
            // modern result for launchers, plus the legacy extras that button-mapping apps read
            val result = (runCatching { sm.createShortcutResultIntent(info) }.getOrNull() ?: Intent())
                .putExtra(Intent.EXTRA_SHORTCUT_INTENT, target)
                .putExtra(Intent.EXTRA_SHORTCUT_NAME, getString(R.string.shortcut_toggle))
                .putExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE, Intent.ShortcutIconResource.fromContext(this, R.mipmap.ic_launcher))
            setResult(RESULT_OK, result)
            finish()
            return
        }
        val drawer = MainActivity.instance?.get()?.takeIf { MainActivity.visible && !it.isFinishing }
        // with our home screen in front, its built-in drawer is the one to use
        val home = HomeActivity.current
        if (home != null && drawer == null) {
            when (intent?.action) {
                ACTION_OPEN -> home.showDrawer()
                ACTION_CLOSE -> home.hideDrawer()
                else -> if (home.drawerOpen) home.hideDrawer() else home.showDrawer()
            }
            finish()
            overridePendingTransition(0, 0)
            return
        }
        val wantOpen = when (intent?.action) {
            ACTION_OPEN -> true
            ACTION_CLOSE -> false
            else -> drawer == null
        }
        if (wantOpen) {
            if (drawer == null) startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else {
            drawer?.requestClose()
        }
        finish()
        overridePendingTransition(0, 0)
    }

    companion object {
        const val ACTION_TOGGLE = "me.agramakov.theapps.action.TOGGLE"
        const val ACTION_OPEN = "me.agramakov.theapps.action.OPEN"
        const val ACTION_CLOSE = "me.agramakov.theapps.action.CLOSE"
    }
}

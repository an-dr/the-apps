package com.quickdrawer.app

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
            setResult(RESULT_OK, sm.createShortcutResultIntent(info))
            finish()
            return
        }
        val drawer = MainActivity.instance?.get()?.takeIf { MainActivity.visible && !it.isFinishing }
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
        const val ACTION_TOGGLE = "com.quickdrawer.app.action.TOGGLE"
        const val ACTION_OPEN = "com.quickdrawer.app.action.OPEN"
        const val ACTION_CLOSE = "com.quickdrawer.app.action.CLOSE"
    }
}

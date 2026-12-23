package com.quickdrawer.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Shadows.shadowOf

/** Sets up what is installed on the simulated phone. */
object Phone {
    val ctx: Context get() = ApplicationProvider.getApplicationContext()

    fun install(pkg: String, label: String, category: Int = ApplicationInfo.CATEGORY_UNDEFINED) {
        val app = ApplicationInfo().apply {
            packageName = pkg; name = label; nonLocalizedLabel = label; this.category = category
            flags = ApplicationInfo.FLAG_INSTALLED; enabled = true
        }
        val main = ActivityInfo().apply {
            packageName = pkg; name = "$pkg.Main"; nonLocalizedLabel = label; applicationInfo = app; exported = true; enabled = true
        }
        val pm = shadowOf(ctx.packageManager)
        pm.installPackage(PackageInfo().apply { packageName = pkg; applicationInfo = app; activities = arrayOf(main) })
        pm.addIntentFilterForActivity(ComponentName(pkg, "$pkg.Main"), IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
    }

    /** A handful of apps across several groups. */
    fun installSome() {
        install("com.maps", "Maps", ApplicationInfo.CATEGORY_MAPS)
        install("com.chat", "Chat", ApplicationInfo.CATEGORY_SOCIAL)
        install("com.mail", "Mail", ApplicationInfo.CATEGORY_PRODUCTIVITY)
        install("com.music", "Music", ApplicationInfo.CATEGORY_AUDIO)
        install("com.chess", "Chess", ApplicationInfo.CATEGORY_GAME)
        install("com.notes", "Notes")
        install("com.clock", "Clock")
    }
}

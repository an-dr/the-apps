package me.agramakov.theapps

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

/** Turning The Apps' home screen on and off, and asking Android to use it. */
object HomeRole {
    private fun component(ctx: Context) = ComponentName(ctx, HomeActivity::class.java)

    /** The home screen is offered to Android at all (off by default, so other launchers never compete with it). */
    fun isEnabled(ctx: Context): Boolean =
        ctx.packageManager.getComponentEnabledSetting(component(ctx)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    /** Off also gives the home button back to another launcher, because Android can no longer start this one. */
    fun setEnabled(ctx: Context, on: Boolean) = ctx.packageManager.setComponentEnabledSetting(
        component(ctx),
        if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.DONT_KILL_APP
    )

    fun isDefault(ctx: Context): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return ctx.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == ctx.packageName
    }

    /** Android's own "use as home app?" question, where it exists. */
    fun requestIntent(ctx: Context): Intent? {
        if (Build.VERSION.SDK_INT < 29) return null
        val roles = ctx.getSystemService(RoleManager::class.java) ?: return null
        return if (roles.isRoleAvailable(RoleManager.ROLE_HOME)) roles.createRequestRoleIntent(RoleManager.ROLE_HOME) else null
    }

    fun openSystemChoice(ctx: Context) {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    // ---- crash guard: a home screen that keeps crashing would lock the user out of the phone

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("home_guard", Context.MODE_PRIVATE)

    /** Call on start. After three starts in a row that never got going, switches itself off and returns false. */
    fun guardStart(ctx: Context): Boolean {
        val n = prefs(ctx).getInt("failed", 0)
        if (n >= 3) {
            startedFine(ctx)
            setEnabled(ctx, false)
            return false
        }
        // commit, not apply: it has to be on disk before anything can crash
        prefs(ctx).edit().putInt("failed", n + 1).commit()
        return true
    }

    fun startedFine(ctx: Context) = prefs(ctx).edit().putInt("failed", 0).apply()
}

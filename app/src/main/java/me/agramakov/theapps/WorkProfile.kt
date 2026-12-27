package me.agramakov.theapps

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.widget.Toast

/** The phone's work profile, if it has one. */
object WorkProfile {
    fun user(ctx: Context): UserHandle? = runCatching {
        val la = ctx.getSystemService(LauncherApps::class.java)
        la.profiles.firstOrNull { it != Process.myUserHandle() && isWork(la, it) }
    }.getOrNull()

    /** From Android 15 the system says what kind of profile it is (work, private space, cloned apps). */
    private fun isWork(la: LauncherApps, user: UserHandle): Boolean {
        if (Build.VERSION.SDK_INT < 35) return true
        val type = runCatching { la.getLauncherUserInfo(user)?.userType }.getOrNull() ?: return true
        return type == UserManager.USER_TYPE_PROFILE_MANAGED
    }

    fun isPaused(ctx: Context, user: UserHandle): Boolean =
        runCatching { ctx.getSystemService(UserManager::class.java).isQuietModeEnabled(user) }.getOrDefault(false)

    /** Android only lets the current home app pause the work profile, from Android 9. */
    fun canPause(ctx: Context): Boolean = Build.VERSION.SDK_INT >= 28 && HomeRole.isDefault(ctx)

    fun setPaused(ctx: Context, user: UserHandle, paused: Boolean) {
        if (Build.VERSION.SDK_INT < 28) return
        // its result is ignored: false can just mean that it asks for the lock-screen code first
        runCatching { ctx.getSystemService(UserManager::class.java).requestQuietModeEnabled(paused, user) }
            .onFailure { Toast.makeText(ctx, "Android didn't allow changing the work profile", Toast.LENGTH_LONG).show() }
    }
}

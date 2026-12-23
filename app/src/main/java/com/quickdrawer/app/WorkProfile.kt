package com.quickdrawer.app

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager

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

    /** Android only allows this for the current home app. False if it was refused. */
    fun setPaused(ctx: Context, user: UserHandle, paused: Boolean): Boolean = runCatching {
        ctx.getSystemService(UserManager::class.java).requestQuietModeEnabled(paused, user)
        // the call returns false when it first asks for the lock-screen code, which isn't a failure
    }.isSuccess
}

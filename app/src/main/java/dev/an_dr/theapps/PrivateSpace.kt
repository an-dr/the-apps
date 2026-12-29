package dev.an_dr.theapps

import android.app.ActivityOptions
import android.content.Context
import android.content.IntentSender
import android.content.pm.LauncherApps
import android.content.pm.LauncherUserInfo
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.an_dr.theapps.data.AppEntry
import dev.an_dr.theapps.data.AppRepository
import dev.an_dr.theapps.ui.Background
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What Android offers for its private space. */
interface PrivatePhone {
    /** Null without a private space, or while Android doesn't tell. */
    fun user(ctx: Context): UserHandle?
    fun locked(ctx: Context, user: UserHandle): Boolean
    /** The user wants no trace of it while it is locked. */
    fun hidden(ctx: Context, user: UserHandle): Boolean
    /** Unlocking makes Android ask for the fingerprint or code. */
    fun lock(ctx: Context, user: UserHandle, locked: Boolean)
    fun apps(ctx: Context, user: UserHandle): List<AppEntry>
    fun store(ctx: Context, user: UserHandle): IntentSender?
}

/**
 * Android's private space: apps behind a lock of their own. Android 15 and newer, and only for the default home app.
 *
 * Its apps are kept here and nowhere else. They are not in [AppRepository], so they can't get into a group, the search,
 * the recent searches, the home screen or a backup.
 */
object PrivateSpace {
    /** [apps]: null while they are loading. A locked one has none, not even in memory. */
    data class State(val user: UserHandle, val locked: Boolean, val hidden: Boolean, val apps: List<AppEntry>?)

    internal var phone: PrivatePhone? = phoneOf()
    internal fun phoneOf(): PrivatePhone? = if (Build.VERSION.SDK_INT >= 35) Android15 else null

    var state by mutableStateOf<State?>(null)
        internal set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    /** Whether there could be one: true without one too, so that nobody can tell from it. */
    fun possible(ctx: Context) = phone != null && HomeRole.isDefault(ctx)

    fun user(ctx: Context): UserHandle? = runCatching { phone?.user(ctx) }.getOrNull()

    /** [again] also reads the apps again if nothing else has changed. */
    fun refresh(context: Context, again: Boolean = false) {
        val p = phone ?: return
        val ctx = context.applicationContext
        job?.cancel()
        job = scope.launch {
            val now = withContext(Background.dispatcher) {
                runCatching { p.user(ctx)?.let { State(it, p.locked(ctx, it), p.hidden(ctx, it), null) } }.getOrNull()
            }
            val old = state
            if (now == null || now.locked) { state = now?.copy(apps = emptyList()); dev.an_dr.theapps.ui.IconCache.forgetPrivate(); return@launch }
            val known = old?.takeIf { it.user == now.user && !it.locked }?.apps
            state = now.copy(apps = known)
            if (known != null && !again) return@launch
            val apps = withContext(Background.dispatcher) { runCatching { p.apps(ctx, now.user) }.getOrDefault(emptyList()) }
            state = now.copy(apps = apps.sortedBy { it.label.lowercase() })
        }
    }

    fun lock(ctx: Context, locked: Boolean) {
        val s = state ?: return
        runCatching { phone?.lock(ctx, s.user, locked) }
            .onFailure { Toast.makeText(ctx, "Android didn't allow changing the private space", Toast.LENGTH_LONG).show() }
    }

    /** Where Android sets one up. */
    fun openSettings(ctx: Context) {
        runCatching { ctx.startActivity(android.content.Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun openStore(ctx: Context) {
        val s = state ?: return
        val opened = runCatching {
            phone?.store(ctx, s.user)?.let {
                // since Android 14 the one who sends it has to say that a window may open
                val o = if (Build.VERSION.SDK_INT >= 34) ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle() else null
                ctx.startIntentSender(it, null, 0, 0, 0, o)
            } != null
        }.getOrDefault(false)
        if (!opened) Toast.makeText(ctx, "The private space has no app store", Toast.LENGTH_LONG).show()
    }
}

@RequiresApi(35)
private object Android15 : PrivatePhone {
    private fun la(ctx: Context) = ctx.getSystemService(LauncherApps::class.java)
    private fun users(ctx: Context) = ctx.getSystemService(UserManager::class.java)

    override fun user(ctx: Context) = la(ctx).profiles.firstOrNull {
        it != Process.myUserHandle() && la(ctx).getLauncherUserInfo(it)?.userType == UserManager.USER_TYPE_PROFILE_PRIVATE
    }

    override fun locked(ctx: Context, user: UserHandle) = users(ctx).isQuietModeEnabled(user)

    override fun hidden(ctx: Context, user: UserHandle) = Build.VERSION.SDK_INT >= 36 &&
        la(ctx).getLauncherUserInfo(user)?.userConfig?.getBoolean(LauncherUserInfo.PRIVATE_SPACE_ENTRYPOINT_HIDDEN, false) == true

    override fun lock(ctx: Context, user: UserHandle, locked: Boolean) {
        // its result is ignored: false can just mean that it asks for the lock-screen code first
        users(ctx).requestQuietModeEnabled(locked, user)
    }

    override fun apps(ctx: Context, user: UserHandle) = AppRepository.appsOf(ctx, user, paused = false).map { it.copy(private = true) }

    override fun store(ctx: Context, user: UserHandle) = la(ctx).getAppMarketActivityIntent(null, user)
}

package dev.an_dr.theapps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import androidx.core.content.ContextCompat
import dev.an_dr.theapps.data.AppRepository
import dev.an_dr.theapps.data.HomeLayout
import dev.an_dr.theapps.data.HomeStore
import dev.an_dr.theapps.data.WORK_SUFFIX
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Notices apps being installed, updated, removed or paused, in the personal and the work profile, and reloads
 * the app list. Runs as long as the process does, so a cached list is never out of date.
 */
object AppWatcher {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var reload: Job? = null
    private var started = false

    /** Another profile got locked, unlocked, added or removed. */
    private val PRIVATE = setOf(
        "android.intent.action.PROFILE_AVAILABLE", "android.intent.action.PROFILE_UNAVAILABLE", "android.intent.action.PROFILE_ACCESSIBLE",
        "android.intent.action.PROFILE_INACCESSIBLE", "android.intent.action.PROFILE_ADDED", "android.intent.action.PROFILE_REMOVED"
    )

    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext

        fun changed() {
            // updates come in bursts: reload once they settle
            reload?.cancel()
            reload = scope.launch { delay(600); Shortcuts.refresh(app); PrivateSpace.refresh(app, again = true); launch(Dispatchers.Default) { AppRepository.getApps(app, forceRefresh = true) } }
        }
        fun forget(change: HomeLayout.() -> HomeLayout) {
            HomeStore.load(app)
            val new = HomeStore.layout.change()
            if (new != HomeStore.layout) HomeStore.set(app, new.compact())
        }

        app.getSystemService(LauncherApps::class.java).registerCallback(object : LauncherApps.Callback() {
            override fun onPackageAdded(pkg: String, user: UserHandle) = changed()
            override fun onPackageChanged(pkg: String, user: UserHandle) = changed()
            override fun onPackageRemoved(pkg: String, user: UserHandle) {
                // a private copy has nothing to do with the ones that are shown elsewhere
                if (user == Process.myUserHandle() || user != PrivateSpace.user(app)) forget { withoutApp(if (user == Process.myUserHandle()) pkg else pkg + WORK_SUFFIX) }
                changed()
            }
            override fun onPackagesAvailable(pkgs: Array<out String>, user: UserHandle, replacing: Boolean) = changed()
            override fun onPackagesUnavailable(pkgs: Array<out String>, user: UserHandle, replacing: Boolean) = changed()
            override fun onPackagesSuspended(pkgs: Array<out String>, user: UserHandle) = changed()
            override fun onPackagesUnsuspended(pkgs: Array<out String>, user: UserHandle) = changed()
            override fun onShortcutsChanged(pkg: String, shortcuts: MutableList<android.content.pm.ShortcutInfo>, user: UserHandle) = Shortcuts.refresh(app)
        }, Handler(Looper.getMainLooper()))

        ContextCompat.registerReceiver(app, object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_MANAGED_PROFILE_REMOVED) forget { withoutWork() }
                // locking has to show at once
                if (intent.action in PRIVATE) PrivateSpace.refresh(app) else changed()
            }
        }, IntentFilter().apply {
            PRIVATE.forEach(::addAction)
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
        }, ContextCompat.RECEIVER_EXPORTED)
    }
}

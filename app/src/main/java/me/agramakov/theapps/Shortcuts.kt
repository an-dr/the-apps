package me.agramakov.theapps

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.os.Process
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import me.agramakov.theapps.data.AppEntry
import me.agramakov.theapps.data.AppRepository
import me.agramakov.theapps.data.HomeItem
import me.agramakov.theapps.data.HomeLayout
import me.agramakov.theapps.data.HomeStore
import me.agramakov.theapps.data.WORK_SUFFIX
import me.agramakov.theapps.data.isShortcut
import me.agramakov.theapps.data.ownerOf
import me.agramakov.theapps.ui.Background
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Things apps put on the home screen: a website, a chat, a playlist. Each is an [AppEntry] whose activity is
 * "#" and the shortcut's id, so on the home screen it moves, goes into folders and is styled like any app.
 * Android keeps the shortcuts themselves and only shows them to the current home app.
 */
object Shortcuts {
    var entries by mutableStateOf<List<AppEntry>>(emptyList())
        private set

    private fun service(ctx: Context) = ctx.getSystemService(LauncherApps::class.java)

    private fun keyOf(s: ShortcutInfo) = "${s.`package`}/#${s.id}" + if (s.userHandle != Process.myUserHandle()) WORK_SUFFIX else ""
    private fun keysIn(l: HomeLayout) = l.items.flatMap { it.appKeys }.filter(::isShortcut).toSet()

    /** Reads them again in the background, if there are any on the home screen. */
    fun refresh(ctx: Context) {
        val app = ctx.applicationContext
        if (keysIn(HomeStore.layout).isEmpty()) return
        CoroutineScope(SupervisorJob() + Background.dispatcher).launch { load(app) }
    }

    /** After a restart, or when The Apps just became the home app, some may not be known yet. */
    fun refreshMissing(ctx: Context) {
        if (keysIn(HomeStore.layout).any { k -> entries.none { it.savedKey == k } }) refresh(ctx)
    }

    private fun load(ctx: Context) {
        val query = LauncherApps.ShortcutQuery().setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC)
        val work = WorkProfile.user(ctx)
        // not the home app at the moment, or the phone is still locked: keep what we have
        val found = runCatching { listOfNotNull(Process.myUserHandle(), work).flatMap { service(ctx).getShortcuts(query, it).orEmpty() } }.getOrNull() ?: return
        val wanted = keysIn(HomeStore.layout)
        entries = found.filter { keyOf(it) in wanted }.mapNotNull { entry(ctx, it) }
    }

    fun entry(ctx: Context, s: ShortcutInfo): AppEntry? {
        val work = s.userHandle.takeIf { it != Process.myUserHandle() }
        val pm = ctx.packageManager
        val owner = runCatching { pm.getApplicationIcon(s.`package`) }.getOrDefault(pm.defaultActivityIcon)
        val icon = runCatching { service(ctx).getShortcutIconDrawable(s, ctx.resources.displayMetrics.densityDpi) }.getOrNull() ?: owner
        return AppRepository.entry(
            s.`package`, "#${s.id}", ctx.applicationInfo, work, !s.isEnabled || (work != null && WorkProfile.isPaused(ctx, work)), { s.shortLabel ?: s.longLabel }, { icon }
        )?.copy(badge = owner.toBitmap(48, 48, Bitmap.Config.ARGB_8888).asImageBitmap())
    }

    /** Puts a shortcut that was just accepted on the home screen; false if it is already there. */
    fun toHome(ctx: Context, s: ShortcutInfo): Boolean {
        HomeStore.load(ctx)
        val key = keyOf(s)
        if (key in keysIn(HomeStore.layout)) return false
        entry(ctx, s)?.let { new -> entries = entries.filter { it.savedKey != key } + new }
        HomeStore.set(ctx, HomeStore.layout.add(HomeItem(UUID.randomUUID().toString(), appKey = key)))
        return true
    }

    /** Tells Android which ones left the home screen, so the apps know as well. */
    fun release(ctx: Context, old: HomeLayout, new: HomeLayout) {
        val kept = keysIn(new)
        (keysIn(old) - kept).map(::ownerOf).distinct().forEach { owner ->
            val user = if (owner.endsWith(WORK_SUFFIX)) WorkProfile.user(ctx) ?: return@forEach else Process.myUserHandle()
            val ids = kept.filter { ownerOf(it) == owner }.map { it.removeSuffix(WORK_SUFFIX).substringAfter("/#") }
            runCatching { service(ctx).pinShortcuts(owner.removeSuffix(WORK_SUFFIX), ids, user) }
        }
    }
}

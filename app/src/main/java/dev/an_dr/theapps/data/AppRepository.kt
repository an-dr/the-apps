package dev.an_dr.theapps.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.os.UserHandle
import dev.an_dr.theapps.WorkProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object AppRepository {
    @Volatile
    private var cachedApps: List<AppEntry>? = null

    private var cachedLocales: String? = null
    private val loading = Mutex()

    private fun locales(ctx: Context) = ctx.resources.configuration.locales.toLanguageTags()
    private fun cached(ctx: Context) = cachedApps?.takeIf { cachedLocales == locales(ctx) }

    private val _apps = MutableStateFlow<List<AppEntry>?>(null)
    /** The latest list; null until the first load. */
    val apps: StateFlow<List<AppEntry>?> = _apps

    suspend fun getApps(context: Context, forceRefresh: Boolean = false): List<AppEntry> {
        if (!forceRefresh) cached(context)?.let { return it }
        // the service, the drawer and the home screen can all ask at startup: load once, share the result
        // (all of it in the background, so the lock never waits for a busy screen)
        return withContext(Dispatchers.IO) {
            loading.withLock { if (forceRefresh) load(context) else cached(context) ?: load(context) }
        }
    }

    private fun load(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)

        @Suppress("DEPRECATION")
        val personal = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
            .filter { it.activityInfo.packageName != context.packageName }
            .distinctBy { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
            .mapNotNull { i ->
                val a = i.activityInfo
                entry(a.packageName, a.name, a.applicationInfo, null, false, { i.loadLabel(pm) }, { i.loadIcon(pm) })
            }

        val entries = (personal + workApps(context)).sortedBy { it.label.lowercase() }
        cachedLocales = locales(context)
        cachedApps = entries
        _apps.value = entries
        return entries
    }

    private fun workApps(context: Context): List<AppEntry> {
        val user = WorkProfile.user(context) ?: return emptyList()
        val paused = WorkProfile.isPaused(context, user)
        val found = runCatching { appsOf(context, user, paused) }.getOrDefault(emptyList())
        // a paused profile may not answer: keep showing what we knew, as paused
        return if (found.isEmpty() && paused) cachedApps.orEmpty().filter { it.work == user }.map { it.copy(paused = true) } else found
    }

    /** The apps of another profile. */
    internal fun appsOf(context: Context, user: UserHandle, paused: Boolean): List<AppEntry> =
        context.getSystemService(LauncherApps::class.java).getActivityList(null, user).mapNotNull { a ->
            entry(a.componentName.packageName, a.componentName.className, a.applicationInfo, user, paused, { a.label }, { a.getIcon(0) })
        }

    /** The same app with its icon at [px] pixels, loaded from the app itself. Call in the background. */
    fun large(context: Context, app: AppEntry, px: Int): AppEntry? = runCatching {
        val component = ComponentName(app.packageName, app.activityName)
        val la = context.getSystemService(LauncherApps::class.java)
        val found = if (app.work == null) null else la.getActivityList(app.packageName, app.work).firstOrNull { it.componentName == component }
        val info = found?.applicationInfo ?: context.packageManager.getApplicationInfo(app.packageName, 0)
        entry(app.packageName, app.activityName, info, app.work, app.paused, { app.label }, {
            // the densest icon there is, scaled down rather than up
            found?.getIcon(android.util.DisplayMetrics.DENSITY_XXXHIGH) ?: context.packageManager.getActivityIcon(component)
        }, px)
    }.getOrNull()

    internal fun entry(
        pkg: String, activity: String, info: ApplicationInfo, work: UserHandle?, paused: Boolean,
        label: () -> CharSequence?, icon: () -> Drawable, size: Int = 128
    ): AppEntry? = try {
        val drawable = icon()
        val full = fullBleed(drawable, size)
        AppEntry(
            packageName = pkg,
            activityName = activity,
            label = label()?.toString()?.trim().orEmpty().ifEmpty { pkg },
            defaultCategoryId = mapAndroidCategory(info.category),
            icon = drawable.toBitmap(width = size, height = size).asImageBitmap(),
            fullIcon = full.asImageBitmap(),
            glyph = IconGlyph.glyph(drawable, full, size).asImageBitmap(),
            mainColour = IconGlyph.mainColour(full),
            work = work,
            paused = paused || info.flags and ApplicationInfo.FLAG_SUSPENDED != 0
        )
    } catch (_: Exception) {
        null
    }

    /** Whether the app behind a saved key still exists. When in doubt, yes: the answer is used to clean up. */
    fun isInstalled(context: Context, key: String): Boolean {
        val pkg = key.substringBefore('/')
        if (!key.endsWith(WORK_SUFFIX)) return runCatching { context.packageManager.getApplicationInfo(pkg, 0) }.isSuccess
        val user = WorkProfile.user(context) ?: return false
        return WorkProfile.isPaused(context, user) ||
            runCatching { context.getSystemService(LauncherApps::class.java).getApplicationInfo(pkg, 0, user) }.isSuccess
    }

    /**
     * Square, unmasked icon so our own clip shape is the only shape.
     * Adaptive icons: draw background + foreground layers (108dp canvas, 72dp visible -> 25% bleed per side).
     * Legacy icons: centered on a white plate.
     */
    private fun fullBleed(d: Drawable, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val oldBounds = Rect(d.bounds)
        if (d is AdaptiveIconDrawable) {
            val inset = size / 4
            listOfNotNull(d.background, d.foreground).forEach {
                it.setBounds(-inset, -inset, size + inset, size + inset)
                it.draw(c)
            }
        } else {
            c.drawColor(android.graphics.Color.WHITE)
            val pad = (size * 0.16f).toInt()
            d.setBounds(pad, pad, size - pad, size - pad)
            d.draw(c)
            d.bounds = oldBounds
        }
        return bmp
    }

    private fun mapAndroidCategory(category: Int): String = when (category) {
        ApplicationInfo.CATEGORY_GAME -> CategoryIds.GAMES
        ApplicationInfo.CATEGORY_AUDIO,
        ApplicationInfo.CATEGORY_VIDEO,
        ApplicationInfo.CATEGORY_IMAGE -> CategoryIds.MEDIA
        ApplicationInfo.CATEGORY_SOCIAL,
        ApplicationInfo.CATEGORY_NEWS -> CategoryIds.SOCIAL
        ApplicationInfo.CATEGORY_PRODUCTIVITY,
        ApplicationInfo.CATEGORY_MAPS,
        ApplicationInfo.CATEGORY_ACCESSIBILITY -> CategoryIds.TOOLS
        else -> "" // no automatic group
    }
}

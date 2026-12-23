package com.quickdrawer.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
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

    fun isCached(ctx: Context): Boolean = cached(ctx) != null

    suspend fun getApps(context: Context, forceRefresh: Boolean = false): List<AppEntry> {
        if (!forceRefresh) cached(context)?.let { return it }
        // the service, the drawer and the home screen can all ask at startup: load once, share the result
        return loading.withLock {
            if (forceRefresh) load(context) else cached(context) ?: load(context)
        }
    }

    private suspend fun load(context: Context): List<AppEntry> {
        return withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }

            @Suppress("DEPRECATION")
            val resolved = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)

            val selfPackage = context.packageName
            val entries = resolved
                .asSequence()
                .filter { it.activityInfo.packageName != selfPackage }
                .distinctBy { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
                .mapNotNull { info ->
                    try {
                        val appInfo = info.activityInfo.applicationInfo
                        val label = info.loadLabel(pm)?.toString()?.trim()
                            ?.ifEmpty { info.activityInfo.packageName }
                            ?: info.activityInfo.packageName
                        val drawable = info.loadIcon(pm)
                        val icon = drawable.toBitmap(width = 128, height = 128).asImageBitmap()
                        val fullBmp = fullBleed(drawable, 128)
                        val fullIcon = fullBmp.asImageBitmap()
                        val glyph = IconGlyph.glyph(drawable, fullBmp, 128).asImageBitmap()
                        val mainColour = IconGlyph.mainColour(fullBmp)
                        AppEntry(
                            packageName = info.activityInfo.packageName,
                            activityName = info.activityInfo.name,
                            label = label,
                            defaultCategoryId = mapAndroidCategory(appInfo.category),
                            icon = icon,
                            fullIcon = fullIcon,
                            glyph = glyph,
                            mainColour = mainColour
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
                .sortedBy { it.label.lowercase() }
                .toList()

            cachedLocales = locales(context)
            cachedApps = entries
            entries
        }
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

package com.quickdrawer.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AppRepository {
    @Volatile
    private var cachedApps: List<AppEntry>? = null

    suspend fun getApps(context: Context, forceRefresh: Boolean = false): List<AppEntry> {
        if (!forceRefresh) {
            cachedApps?.let { return it }
        }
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
                        val icon = info.loadIcon(pm)
                            .toBitmap(width = 128, height = 128)
                            .asImageBitmap()
                        AppEntry(
                            packageName = info.activityInfo.packageName,
                            activityName = info.activityInfo.name,
                            label = label,
                            defaultCategoryId = mapAndroidCategory(appInfo.category),
                            icon = icon
                        )
                    } catch (_: Exception) {
                        null
                    }
                }
                .sortedBy { it.label.lowercase() }
                .toList()

            cachedApps = entries
            entries
        }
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
        else -> CategoryIds.OTHER
    }
}

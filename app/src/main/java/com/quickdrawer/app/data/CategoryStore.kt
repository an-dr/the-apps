package com.quickdrawer.app.data

import android.content.Context
import kotlinx.serialization.json.Json
import java.io.File

class CategoryStore(context: Context) {
    private val file = File(context.filesDir, "drawer_config.json")
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun load(): DrawerConfig {
        if (!file.exists()) return DrawerConfig()
        return try {
            val raw = json.decodeFromString<DrawerConfig>(file.readText())
            val loaded = if (raw.railOnRight && raw.tabPosition == TabPosition.LEFT) {
                raw.copy(tabPosition = TabPosition.RIGHT, railOnRight = false)
            } else raw
            // Ensure built-in "All" tab always exists
            if (loaded.categories.none { it.id == CategoryIds.ALL }) {
                loaded.copy(categories = defaultCategories() + loaded.categories.filterNot { it.isBuiltIn })
            } else {
                loaded
            }
        } catch (_: Exception) {
            DrawerConfig()
        }
    }

    fun save(config: DrawerConfig) {
        try {
            file.writeText(json.encodeToString(DrawerConfig.serializer(), config))
        } catch (_: Exception) {
            // Ignore write errors on full storage
        }
    }
}

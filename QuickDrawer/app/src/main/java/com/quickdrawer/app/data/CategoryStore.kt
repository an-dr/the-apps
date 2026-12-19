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
            val loaded = json.decodeFromString<DrawerConfig>(file.readText())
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

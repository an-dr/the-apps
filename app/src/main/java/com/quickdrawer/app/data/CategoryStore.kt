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
            val renamed = loaded.copy(categories = loaded.categories.map {
                if (it.id == CategoryIds.ALL && it.name == "All") it.copy(name = "Ungrouped", iconKey = "inbox") else it
            })
            if (renamed.categories.none { it.id == CategoryIds.ALL }) {
                renamed.copy(categories = defaultCategories() + renamed.categories.filterNot { it.isBuiltIn })
            } else {
                renamed
            }
        } catch (_: Exception) {
            DrawerConfig()
        }
    }

    fun exportJson(config: DrawerConfig): String = json.encodeToString(DrawerConfig.serializer(), config)

    /** Returns null if the text isn't a valid backup. */
    fun importJson(text: String): DrawerConfig? = try {
        json.decodeFromString(DrawerConfig.serializer(), text)
    } catch (_: Exception) {
        null
    }

    fun save(config: DrawerConfig) {
        try {
            file.writeText(json.encodeToString(DrawerConfig.serializer(), config))
        } catch (_: Exception) {
            // Ignore write errors on full storage
        }
    }
}

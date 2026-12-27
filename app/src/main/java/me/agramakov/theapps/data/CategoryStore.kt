package me.agramakov.theapps.data

import android.content.Context
import kotlinx.serialization.json.Json
import java.io.File

class CategoryStore(context: Context) {
    private val file = File(context.filesDir, "drawer_config.json")
    private val previous = File(context.filesDir, "drawer_config.bak.json")
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun load(): DrawerConfig = current ?: synchronized(CategoryStore) {
        // an unreadable file falls back to the last good one: starting over would lose every group and folder
        current ?: (read(file) ?: read(previous) ?: DrawerConfig()).also { current = it }
    }

    private fun read(f: File): DrawerConfig? =
        if (!f.exists()) null else runCatching { upgrade(json.decodeFromString<DrawerConfig>(f.readText())) }.getOrNull()

    /** Brings a config or backup written by any older version up to the current model. */
    private fun upgrade(raw: DrawerConfig): DrawerConfig {
        val positioned = if (raw.railOnRight && raw.tabPosition == TabPosition.LEFT)
            raw.copy(tabPosition = TabPosition.RIGHT, railOnRight = false) else raw
        val c = migrateWidgets(migrateIcons(positioned))
        val renamed = c.copy(categories = c.categories.map {
            if (it.id == CategoryIds.ALL && it.name == "All") it.copy(name = "Ungrouped", iconKey = "inbox") else it
        })
        // the Ungrouped tab must always exist
        return if (renamed.categories.any { it.id == CategoryIds.ALL }) renamed
            else renamed.copy(categories = defaultCategories() + renamed.categories.filterNot { it.isBuiltIn })
    }

    fun exportJson(config: DrawerConfig): String = json.encodeToString(DrawerConfig.serializer(), config)

    /** Returns null if the text isn't a valid backup. */
    fun importJson(text: String): DrawerConfig? = try {
        upgrade(json.decodeFromString(DrawerConfig.serializer(), text))
    } catch (_: Exception) {
        null
    }

    /** Takes effect at once for every [load]; the file follows in the background (sliders save many times a second). */
    fun save(config: DrawerConfig) {
        current = config
        writer.execute {
            if (current !== config) return@execute // a newer save is already queued
            runCatching {
                // write aside, then swap, so a crash half-way can't leave a broken file
                val tmp = File(file.path + ".tmp")
                tmp.writeText(json.encodeToString(DrawerConfig.serializer(), config))
                if (file.exists()) file.renameTo(previous)
                tmp.renameTo(file)
            }
        }
    }

    /** Older configs had an "original vs themed" switch and separate filters; map them onto the layered model. */
    private fun migrateIcons(c: DrawerConfig): DrawerConfig {
        if (c.iconModelV2) return c
        return if (c.iconStyle == IconStyle.THEMED) c.copy(
            iconModelV2 = true,
            iconContent = IconContent.GLYPH,
            plateType = when {
                c.themedPlate && c.themedOutline > 0f -> PlateType.FILL_OUTLINE
                c.themedPlate -> PlateType.FILL
                c.themedOutline > 0f -> PlateType.OUTLINE
                else -> PlateType.NONE
            },
            themedOutline = if (c.themedOutline > 0f) c.themedOutline else 1f,
            iconColour = when (c.themedGlyph) {
                GlyphColour.WHITE -> IconColour.WHITE
                GlyphColour.APP -> IconColour.APP
                GlyphColour.ACCENT -> IconColour.ACCENT
                GlyphColour.CUSTOM -> IconColour.CUSTOM
            },
            iconScale = c.themedGlyphScale
        ) else c.copy(
            iconModelV2 = true,
            iconContent = IconContent.FULL,
            plateType = PlateType.NONE,
            iconColour = when (c.iconFilter) {
                IconFilter.ORIGINAL -> IconColour.ORIGINAL
                IconFilter.MUTED -> IconColour.MUTED
                IconFilter.GRAYSCALE -> IconColour.GRAYSCALE
                IconFilter.TINTED -> IconColour.CUSTOM
            },
            themedGlyphColor = if (c.iconFilter == IconFilter.TINTED) c.iconTint else c.themedGlyphColor,
            iconScale = 1f
        )
    }

    /** Widgets from the first version become items in the new per-group grid. */
    private fun migrateWidgets(c: DrawerConfig): DrawerConfig {
        if (c.widgets.isEmpty() || c.dash.isNotEmpty()) return c
        var dash = emptyList<DashItem>()
        c.widgets.forEach { w ->
            val inGroup = dash.filter { it.groupId == w.groupId }
            val (x, y) = DashGrid.place(inGroup, w.span, w.rows, c.dashRows)
            dash = dash + DashItem("w${w.id}", w.groupId, widgetId = w.id, x = x, y = y, w = w.span, h = w.rows)
        }
        return c.copy(dash = dash, widgets = emptyList())
    }

    private companion object {
        @Volatile var current: DrawerConfig? = null
        val writer: java.util.concurrent.ExecutorService = java.util.concurrent.Executors.newSingleThreadExecutor()
    }
}

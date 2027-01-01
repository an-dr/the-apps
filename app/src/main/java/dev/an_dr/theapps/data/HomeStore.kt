package dev.an_dr.theapps.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The home screen's layout, shared by the home screen and the drawer (both run in this process).
 * Kept apart from the drawer's config so the two can't overwrite each other's changes.
 */
object HomeStore {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private var loaded = false

    var layout by mutableStateOf(HomeLayout())
        private set

    private fun file(ctx: Context) = File(ctx.filesDir, "home_layout.json")

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val f = file(ctx)
        if (!f.exists()) return
        runCatching { layout = json.decodeFromString(HomeLayout.serializer(), f.readText()).kept() }
            // keep an unreadable file for rescue instead of overwriting it with an empty home
            .onFailure { runCatching { f.copyTo(File(ctx.filesDir, "home_layout.broken.json"), overwrite = true) } }
    }

    fun set(ctx: Context, to: HomeLayout) {
        val old = layout
        val new = to.kept()
        layout = new
        loaded = true
        dev.an_dr.theapps.Shortcuts.release(ctx, old, new)
        runCatching {
            // write aside, then swap: a crash mid-write can't leave half a layout
            val tmp = File(ctx.filesDir, "home_layout.tmp")
            tmp.writeText(json.encodeToString(HomeLayout.serializer(), new))
            if (!tmp.renameTo(file(ctx))) file(ctx).writeText(tmp.readText())
        }
    }
}

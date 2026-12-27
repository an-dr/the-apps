package me.agramakov.theapps.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.agramakov.theapps.PhoneNow
import me.agramakov.theapps.data.AppEntry
import me.agramakov.theapps.data.OPENS_NOTHING
import me.agramakov.theapps.data.OwnWidget
import me.agramakov.theapps.data.StyleStore
import me.agramakov.theapps.data.TapGroup
import me.agramakov.theapps.data.isShortcut
import me.agramakov.theapps.data.ownerOf

/** The app saved as [key], also when an update has renamed its start screen. Null = it's gone. */
internal fun List<AppEntry>.saved(key: String): AppEntry? =
    firstOrNull { it.key() == key } ?: if (isShortcut(key)) null else firstOrNull { it.shortcut == null && ownerOf(it.key()) == ownerOf(key) }

/**
 * Opens [app] from a widget. [at] leads to the day or event that was tapped, if the app knows such things; otherwise it
 * just starts, through [launch].
 */
internal fun openFromWidget(ctx: Context, app: AppEntry, at: Intent?, launch: (AppEntry) -> Unit) {
    if (at == null || app.work != null || !PhoneNow.open(ctx, Intent(at).setPackage(app.packageName))) launch(app)
}

/** Apps made for this come first: those that say so to Android, and those whose name says it. */
internal fun suitable(ctx: Context, group: TapGroup, apps: List<AppEntry>): List<AppEntry> {
    val category = when (group) {
        TapGroup.CALENDAR -> Intent.CATEGORY_APP_CALENDAR
        TapGroup.WEATHER -> if (Build.VERSION.SDK_INT >= 33) Intent.CATEGORY_APP_WEATHER else null
        TapGroup.SEARCH -> Intent.CATEGORY_APP_BROWSER
        TapGroup.STORAGE -> if (Build.VERSION.SDK_INT >= 29) Intent.CATEGORY_APP_FILES else null
        else -> null
    }
    val words = when (group) {
        TapGroup.CLOCK -> listOf("clock", "alarm", "hodiny", "budík")
        TapGroup.CALENDAR -> listOf("calend", "kalend")
        TapGroup.WEATHER -> listOf("weather", "meteo", "počas", "pocas", "forecast", "windy")
        TapGroup.NOTE -> listOf("note", "keep", "poznám", "notion", "obsidian")
        TapGroup.SEARCH -> listOf("search", "google", "browser", "firefox", "chrome")
        TapGroup.BATTERY -> listOf("battery", "baterie")
        TapGroup.STORAGE -> listOf("files", "storage", "soubory", "cleaner")
    }
    val made = if (category == null) emptySet() else runCatching {
        ctx.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0).mapTo(HashSet()) { it.activityInfo.packageName }
    }.getOrDefault(emptySet())
    return apps.filter { a -> a.packageName in made || words.any { a.label.contains(it, true) || a.packageName.contains(it, true) } }
}

/** What a tap opens for each type of widget. */
@Composable
internal fun WidgetTapsPage(apps: List<AppEntry>) {
    val ctx = LocalContext.current; val book = StyleStore.book
    Card("A tap opens") {
        TapGroup.entries.forEach { g ->
            OpensRow(g.title, g, book.opens[g], g.usual, apps) { StyleStore.set(ctx, StyleStore.book.opening(g, it)) }
        }
        Hint("For the widgets made by The Apps. One widget can open something else: hold it, then Set up and style. Widgets of other apps decide themselves what they open.")
    }
}

/** The same for one widget. */
@Composable
internal fun OwnWidgetTaps(w: OwnWidget, apps: List<AppEntry>) {
    val g = w.kind.opens ?: return
    val ctx = LocalContext.current; val book = StyleStore.book
    val shared = nameOf(book.opens[g], g.usual, apps)
    Card("A tap opens") {
        OpensRow("This widget", g, w.opens, "As all: $shared", apps) { StyleStore.widget(w.id)?.let { now -> StyleStore.change(ctx, now.copy(opens = it)) } }
        OpensRow("All ${g.word} widgets", g, book.opens[g], g.usual, apps) { StyleStore.set(ctx, StyleStore.book.opening(g, it)) }
    }
}

private fun nameOf(opens: String?, usual: String, apps: List<AppEntry>) =
    if (opens == null) usual else if (opens == OPENS_NOTHING) "Nothing" else apps.saved(opens)?.label ?: "$usual (the chosen app is gone)"

/** A row that shows what is opened and lets choose something else; [usual] is what happens without a choice. */
@Composable
private fun OpensRow(title: String, group: TapGroup, opens: String?, usual: String, apps: List<AppEntry>, onChange: (String?) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val app = opens?.let(apps::saved)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Choose an app") { choosing = true }.padding(vertical = 9.dp)
    ) {
        Text(title, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(nameOf(opens, usual, apps), color = Accent, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.weight(1.3f))
        if (app != null) { Spacer(Modifier.width(10.dp)); Image(app.icon, null, Modifier.size(26.dp)) }
    }
    if (choosing) FullscreenPanel(title, { choosing = false }) {
        val ctx = LocalContext.current
        var query by rememberSaveable { mutableStateOf("") }
        val all = remember(apps) { apps.filter { it.shortcut == null }.sortedBy { it.label.lowercase() } }
        val first = remember(all) { suitable(ctx, group, all) }
        val pick: (String?) -> Unit = { choosing = false; onChange(it) }
        Column(Modifier.fillMaxSize()) {
            OutlinedTextField(query, { query = it }, singleLine = true, placeholder = { Text("Find an app") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                val looked = query.trim()
                if (looked.isEmpty()) {
                    item { Choice(usual, null, opens == null) { pick(null) } }
                    if (usual != "Nothing") item { Choice("Nothing", null, opens == OPENS_NOTHING) { pick(OPENS_NOTHING) } }
                    if (first.isNotEmpty()) {
                        item { Heading("Suggested") }
                        items(first) { a -> Choice(a.label, a, app == a) { pick(a.key()) } }
                    }
                    item { Heading("All apps") }
                }
                items(if (looked.isEmpty()) all else all.filter { it.label.contains(looked, true) }) { a -> Choice(a.label, a, app == a) { pick(a.key()) } }
            }
        }
    }
}

@Composable
private fun Heading(text: String) = Text(text, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 4.dp))

@Composable
private fun Choice(text: String, app: AppEntry?, chosen: Boolean, onClick: () -> Unit) = Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 9.dp)
) {
    if (app != null) { Image(app.icon, null, Modifier.size(34.dp)); Spacer(Modifier.width(14.dp)) }
    Text(text, color = if (chosen) Accent else TextPrimary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    if (app?.work != null) Text("Work", color = TextSecondary, fontSize = 12.sp)
    if (chosen) Text("✓", color = Accent, fontSize = 15.sp, modifier = Modifier.padding(start = 10.dp))
}

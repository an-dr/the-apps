package com.quickdrawer.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.Weather
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.BuiltInStyles
import com.quickdrawer.app.data.Control
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.FolderStyle
import com.quickdrawer.app.data.IconColour
import com.quickdrawer.app.data.IconContent
import com.quickdrawer.app.data.IconShape
import com.quickdrawer.app.data.OwnKind
import com.quickdrawer.app.data.OwnWidget
import com.quickdrawer.app.data.Place
import com.quickdrawer.app.data.Style
import com.quickdrawer.app.data.StyleBook
import com.quickdrawer.app.data.StyleStore
import com.quickdrawer.app.data.StyleUse
import com.quickdrawer.app.data.WidgetFont
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.math.roundToInt

private fun StyleBook.offered(): List<Style> = all.filter { it.id != "wallpaper" || WallpaperColours.available }

/** [name], or with a number if there is one already. */
internal fun StyleBook.freeName(name: String): String = generateSequence(1) { it + 1 }.map { if (it == 1) name else "$name $it" }.first { n -> all.none { it.name == n } }

/** Which style something uses, right where that thing is set up. */
@Composable
internal fun StyleChoice(use: StyleUse, onEdit: (String) -> Unit) {
    val ctx = LocalContext.current; val book = StyleStore.book
    val now = book.of(use) ?: return
    Card("Style") {
        MenuSelect(use.title, book.offered(), now, { it.name }) { StyleStore.set(ctx, book.copy(uses = book.uses + (use to it.id))) }
        TextButton(onClick = { onEdit(now.id) }) { Text(if (now.builtIn) "Look at ${now.name}" else "Change ${now.name}", color = Accent) }
    }
}

/** Every style, and what is drawn in which. */
@Composable
internal fun StylesPage(config: DrawerConfig, apps: List<AppEntry>, homeOn: Boolean, onEdit: (String) -> Unit) {
    val ctx = LocalContext.current; val book = StyleStore.book
    Card("Where they are used") {
        StyleUse.entries.filter { homeOn || !it.home }.forEach { use ->
            MenuSelect(use.title, book.offered(), book.of(use) ?: BuiltInStyles.first(), { it.name }) { StyleStore.set(ctx, book.copy(uses = book.uses + (use to it.id))) }
        }
    }
    val row: @Composable (Style) -> Unit = { s ->
        val uses = book.usesOf(s.id).filter { homeOn || !it.home }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(14.dp)).clickable { onEdit(s.id) }.padding(6.dp)
        ) {
            StyleSwatch(s, config, apps)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(s.name, color = TextPrimary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (uses.isEmpty()) "Not used" else uses.joinToString { it.title }, color = TextSecondary, fontSize = 12.sp, lineHeight = 15.sp)
            }
        }
    }
    Card("Your styles") {
        book.styles.forEach { row(it) }
        if (book.styles.isEmpty()) Hint("Open one of the styles below to copy it, then change anything about the copy.")
        TextButton(onClick = {
            val new = BuiltInStyles.first { it.id == "square-line" }.copy(id = UUID.randomUUID().toString(), name = book.freeName("New style"))
            StyleStore.set(ctx, book.put(new)); onEdit(new.id)
        }) { Text("New style", color = Accent) }
    }
    Card("Built in") { (book.offered() - book.styles.toSet()).forEach { row(it) } }
}

/** An icon and a folder in the style, on a bit of wallpaper. */
@Composable
private fun StyleSwatch(s: Style, config: DrawerConfig, apps: List<AppEntry>) {
    val c = remember(s, config) { s.folders(s.icons(config)) }
    val iconFor = rememberIconProvider(c)
    Row(
        Modifier.size(104.dp, 56.dp).clip(RoundedCornerShape(12.dp)).finePattern().clearAndSetSemantics {},
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
    ) {
        apps.firstOrNull()?.let { Image(iconFor(it), null, Modifier.size(38.dp)) }
        if (apps.isNotEmpty()) FolderIcon(apps.take(4), 38.dp, iconFor, null, folderLookFor(c))
    }
}

/** What to look at; stays while styles are switched, so they can be compared. */
private var lookAt by mutableIntStateOf(0)

/** One thing at a time in style [s], as large as it really is. */
@Composable
internal fun StylePreview(s: Style, config: DrawerConfig, group: PreviewGroup, apps: List<AppEntry>, blurSupported: Boolean) {
    val c = remember(s, config) { s.folders(s.icons(config)) }
    Column {
        Segments(listOf("Icons", "Folders", "Widgets"), lookAt) { lookAt = it }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(236.dp), contentAlignment = Alignment.Center) {
            when (lookAt) {
                0 -> IconPreview(c, group, apps, wallpaperBlur = if (blurSupported) s.blur else 0)
                1 -> FolderPreview(c, group, apps)
                else -> WidgetPreview(s, if (blurSupported) s.blur else 0)
            }
        }
    }
}

@Composable
private fun WidgetPreview(s: Style, blur: Int) {
    var area by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val one: @Composable (OwnKind, Modifier) -> Unit = { kind, m ->
        Box(m) {
            if (s.opacity < 1f) BlurredWallpaper(blur, Modifier.fillMaxSize(), RoundedCornerShape(s.corners.dp)) { area }
            OwnWidgetView(OwnWidget(0, kind, controls = listOf(Control.WIFI, Control.BLUETOOTH, Control.TORCH, Control.ROTATE)), s, sample = true)
        }
    }
    Column(
        Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).onPlaced { area = it }.finePattern().padding(12.dp).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.weight(1.5f), horizontalArrangement = Arrangement.spacedBy(8.dp)) { one(OwnKind.CLOCK, Modifier.weight(1.25f).fillMaxSize()); one(OwnKind.WEATHER, Modifier.weight(1f).fillMaxSize()) }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) { one(OwnKind.CONTROLS, Modifier.weight(1.25f).fillMaxSize()); one(OwnKind.DATE, Modifier.weight(1f).fillMaxSize()) }
    }
}

/** All about one style. Built-in ones can only be looked at, used and copied. */
@Composable
internal fun StyleEditor(s: Style, homeOn: Boolean, blurSupported: Boolean, onEdit: (String?) -> Unit) {
    val ctx = LocalContext.current; val book = StyleStore.book
    val set: (Style) -> Unit = { StyleStore.set(ctx, StyleStore.book.put(it)) }
    val copy = {
        val new = s.copy(id = UUID.randomUUID().toString(), name = book.freeName("My ${s.name.removePrefix("My ")}"))
        StyleStore.set(ctx, book.put(new)); onEdit(new.id)
    }
    if (s.builtIn) Card(s.name) {
        Hint("This one comes with the app and stays as it is. Copy it to change it.")
        TextButton(onClick = copy) { Text("Copy and change", color = Accent) }
    } else Card("Name") {
        OutlinedTextField(s.name, { set(s.copy(name = it.take(30))) }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    }
    Card("Used for") {
        StyleUse.entries.filter { homeOn || !it.home }.forEach { use ->
            val on = book.uses[use] == s.id
            // switching off isn't a choice of what to use instead
            ToggleRow(use.title, if (on) null else "Now ${book.of(use)?.name}", on) { if (it) StyleStore.set(ctx, book.copy(uses = book.uses + (use to s.id))) }
        }
        Hint("To take a style off something, give that another one.")
    }
    if (s.builtIn) return
    Card("Background of icons, folders and widgets") {
        MenuSelect("Shape", IconShape.entries, s.shape, { if (it == IconShape.ORIGINAL) "System" else prettyEnum(it) }) { set(s.copy(shape = it)) }
        ColourRow("Fill colour", s.fill) { set(s.copy(fill = it)) }
        LabeledSlider("Fill opacity", "${(s.opacity * 100).roundToInt()}%", s.opacity, 0f..1f) { set(s.copy(opacity = it)) }
        if (s.opacity < 1f) {
            LabeledSlider("Blur behind it", if (s.blur == 0) "Off" else "${s.blur} dp", s.blur.toFloat(), 0f..60f) { set(s.copy(blur = it.roundToInt())) }
            Hint(if (blurSupported) "On the home screen, where the wallpaper is behind it." else "Needs Android 12+ with blur enabled (off in battery saver).")
        }
        LabeledSlider("Outline", if (s.outline <= 0f) "Off" else "%.1f dp".format(s.outline), s.outline, 0f..3f) { set(s.copy(outline = (it * 10).roundToInt() / 10f)) }
        if (s.outline > 0f) ColourRow("Outline colour", s.outlineColour) { set(s.copy(outlineColour = it)) }
    }
    Card("Icons") {
        ToggleRow("Background", "Off: only the symbol or the app's own icon", s.iconBackground) { set(s.copy(iconBackground = it)) }
        MenuSelect("Symbol", IconContent.entries, s.iconContent, { if (it == IconContent.FULL) "App icon" else "Glyph" }) { set(s.copy(iconContent = it)) }
        MenuSelect("Symbol colour", IconColour.entries, s.iconColour, {
            when (it) {
                IconColour.ORIGINAL -> "Original"; IconColour.MUTED -> "Muted"; IconColour.GRAYSCALE -> "Grey"
                IconColour.WHITE -> "White"; IconColour.APP -> "App pastel"; IconColour.ACCENT -> "Style's accent"; IconColour.CUSTOM -> "Custom"
            }
        }) { set(s.copy(iconColour = it)) }
        if (s.iconColour == IconColour.CUSTOM) ColourRow("Custom colour", s.customColour) { set(s.copy(customColour = it)) }
        LabeledSlider("Size inside the shape", "${(s.iconScale * 100).roundToInt()}%", s.iconScale, 0.4f..1.2f) { set(s.copy(iconScale = it)) }
    }
    Card("Folders") {
        MenuSelect("Contents", FolderStyle.entries, s.folderContents, { when (it) { FolderStyle.GRID4 -> "2×2"; FolderStyle.GRID9 -> "3×3"; FolderStyle.STACK -> "Stack"; FolderStyle.FIRST -> "First app" } }) { set(s.copy(folderContents = it)) }
        ToggleRow("App count badge", null, s.folderCount) { set(s.copy(folderCount = it)) }
        LabeledSlider("Opacity when open", "${(s.openOpacity * 100).roundToInt()}%", s.openOpacity, 0.1f..1f) { set(s.copy(openOpacity = it)) }
        LabeledSlider("Corners when open", "${s.openCorners} dp", s.openCorners.toFloat(), 0f..48f) { set(s.copy(openCorners = it.roundToInt())) }
        LabeledSlider("Darken behind", "${(s.openDim * 100).roundToInt()}%", s.openDim, 0f..0.9f) { set(s.copy(openDim = it)) }
    }
    Card("Text and widgets") {
        ColourRow("Text", s.text) { set(s.copy(text = it)) }
        ColourRow("Accent", s.accent) { set(s.copy(accent = it)) }
        MenuSelect("Letters", WidgetFont.entries, s.font, { prettyEnum(it) }) { set(s.copy(font = it)) }
        LabeledSlider("Widget corners", "${s.corners} dp", s.corners.toFloat(), 0f..48f) { set(s.copy(corners = it.roundToInt())) }
        Hint("For The Apps' own widgets. Widgets of other apps bring their own look.")
    }
    Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = copy) { Text("Copy", color = Accent) }
        TextButton(onClick = { StyleStore.set(ctx, book.delete(s.id)); onEdit(null) }) { Text("Delete", color = androidx.compose.ui.graphics.Color(0xFFF7768E)) }
    }
}

// ---------------------------------------------------------------- the app's own widgets

/** Rows of the app's own widgets for the picker, drawn as they will look. */
@Composable
internal fun OwnWidgetChoices(kinds: List<OwnKind>, style: Style, onPick: (OwnKind) -> Unit) {
    val card: @Composable (OwnKind, Modifier, Dp) -> Unit = { kind, m, h ->
        Column(m.clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Add") { onPick(kind) }.padding(6.dp)) {
            Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(14.dp)).finePattern().padding(8.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                OwnWidgetView(OwnWidget(0, kind, controls = if (kind == OwnKind.CONTROLS) Control.entries.take(5) else emptyList()), style, if (kind.w == 1) Modifier.size(h - 16.dp) else Modifier, sample = true)
            }
            Text(kind.title, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, top = 5.dp), maxLines = 1)
            Text("${kind.about}, ${kind.w}×${kind.h}", color = TextSecondary, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    Column(Modifier.fillMaxWidth()) {
        // small ones share a row
        val (large, small) = kinds.partition { it.w > 2 }
        large.forEach { card(it, Modifier.fillMaxWidth(), if (it.h == 1) 78.dp else if (it.h == 2) 130.dp else 200.dp) }
        small.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth()) { row.forEach { card(it, Modifier.weight(1f), 124.dp) }; if (row.size == 1) Spacer(Modifier.weight(1f)) } }
    }
}

/** Sets up one of the app's own widgets. */
@Composable
internal fun OwnWidgetEditor(id: Int, use: StyleUse, onDismiss: () -> Unit) {
    val ctx = LocalContext.current; val book = StyleStore.book
    val w = book.widgets.firstOrNull { it.id == id } ?: return
    val set: (OwnWidget) -> Unit = { StyleStore.change(ctx, it) }
    val shared = book.of(use) ?: BuiltInStyles.first()
    FullscreenPanel(w.kind.title, onDismiss) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(if (w.kind.h == 1) 104.dp else 180.dp).clip(RoundedCornerShape(18.dp)).finePattern().padding(14.dp), contentAlignment = Alignment.Center) {
                OwnWidgetView(w, book.find(w.style) ?: shared, if (w.kind.w == 1) Modifier.size(76.dp) else if (w.kind.w == 2) Modifier.width(180.dp) else Modifier)
            }
            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                when (w.kind) {
                    OwnKind.NOTE -> Card("Note") { OutlinedTextField(w.text, { set(w.copy(text = it.take(200))) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) }
                    OwnKind.COUNTDOWN -> Card("Count to") {
                        OutlinedTextField(w.text, { set(w.copy(text = it.take(40))) }, singleLine = true, placeholder = { Text("What happens then") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        val day = if (w.day == 0L) LocalDate.now() else LocalDate.ofEpochDay(w.day)
                        TextButton(onClick = {
                            android.app.DatePickerDialog(ctx, { _, y, m, d -> StyleStore.widget(id)?.let { set(it.copy(day = LocalDate.of(y, m + 1, d).toEpochDay())) } }, day.year, day.monthValue - 1, day.dayOfMonth).show()
                        }) { Text(if (w.day == 0L) "Choose a date" else day.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG)), color = Accent) }
                    }
                    OwnKind.WORLD -> Card("City") {
                        val zones = remember { ZoneId.getAvailableZoneIds().filter { '/' in it && !it.startsWith("Etc") && !it.startsWith("SystemV") }.sortedBy { it.substringAfterLast('/') } }
                        Find("A large city", zones, { it.substringAfterLast('/').replace('_', ' ') + ", " + it.substringBefore('/') }, w.zone) { set(w.copy(zone = it)) }
                    }
                    OwnKind.WEATHER, OwnKind.FORECAST, OwnKind.SUN -> Card("Weather") {
                        if (w.kind == OwnKind.FORECAST) ToggleRow("By the hour", "Off: by the day", w.hourly) { set(w.copy(hourly = it)) }
                        ToggleRow("Fahrenheit", null, book.fahrenheit) { StyleStore.set(ctx, StyleStore.book.copy(fahrenheit = it)) }
                        PlaceChoice(book.place) { StyleStore.set(ctx, StyleStore.book.copy(place = it)) }
                    }
                    OwnKind.CONTROLS -> Card("Buttons") {
                        Control.entries.forEach { c ->
                            val on = c in w.controls
                            ToggleRow(c.title, null, on) { if (on) { if (w.controls.size > 1) set(w.copy(controls = w.controls - c)) } else set(w.copy(controls = w.controls + c)) }
                        }
                        Hint("They stand in the order you switch them on.")
                    }
                    OwnKind.BUTTON -> Card("Button") { MenuSelect("What it does", Control.entries, w.controls.firstOrNull() ?: Control.TORCH, { it.title }) { set(w.copy(controls = listOf(it))) } }
                    else -> Unit
                }
                if (w.kind == OwnKind.CONTROLS || w.kind == OwnKind.BUTTON) Card("What Android allows") {
                    Hint("Torch, sound, do not disturb and auto-rotate switch right away, the last two after you allow it once. Lock screen, screenshot, quick settings and power menu need The Apps switched on under Accessibility. The others open Android's own switch, as apps may not flip those themselves.")
                }
                Card("Style") {
                    MenuSelect("Style", listOf<Style?>(null) + book.offered(), book.find(w.style), { it?.name ?: "As other widgets here (${shared.name})" }) { set(w.copy(style = it?.id)) }
                }
            }
        }
    }
}

/** A search field and what it finds; the chosen one is above it. */
@Composable
private fun Find(hint: String, all: List<String>, name: (String) -> String, chosen: String, onChoose: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    if (chosen.isNotEmpty()) Text("✓ ${name(chosen)}", color = Accent, fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
    OutlinedTextField(query, { query = it }, singleLine = true, placeholder = { Text(hint) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    if (query.isNotBlank()) all.filter { name(it).contains(query.trim(), ignoreCase = true) }.take(8).forEach { Result(name(it)) { query = ""; onChoose(it) } }
}

@Composable
private fun Result(text: String, onClick: () -> Unit) =
    Text(text, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp))

@Composable
private fun PlaceChoice(chosen: Place?, onChoose: (Place) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Place>?>(emptyList()) }
    if (chosen != null) Text("✓ ${chosen.name}", color = Accent, fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
    OutlinedTextField(query, { query = it }, singleLine = true, placeholder = { Text("Town or city") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
    LaunchedEffect(query) {
        found = emptyList()
        if (query.trim().length < 2) return@LaunchedEffect
        delay(400) // not for every letter
        found = withContext(Background.dispatcher) { Weather.find(query) }
    }
    if (query.isNotBlank()) found?.forEach { Result(it.name) { query = ""; onChoose(it) } } ?: Hint("Can't search right now. Is there a connection?")
    Hint("One place for all weather widgets. The forecast comes from Open-Meteo, which is told only the place's coordinates.")
}

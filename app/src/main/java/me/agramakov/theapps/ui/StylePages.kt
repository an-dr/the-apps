package me.agramakov.theapps.ui

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Icon
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.animation.AnimatedVisibility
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
import me.agramakov.theapps.Weather
import me.agramakov.theapps.data.AppEntry
import me.agramakov.theapps.data.BuiltInStyles
import me.agramakov.theapps.data.Control
import me.agramakov.theapps.data.DrawerConfig
import me.agramakov.theapps.data.FolderStyle
import me.agramakov.theapps.data.IconColour
import me.agramakov.theapps.data.IconContent
import me.agramakov.theapps.data.IconShape
import me.agramakov.theapps.data.OwnKind
import me.agramakov.theapps.data.OwnWidget
import me.agramakov.theapps.data.Place
import me.agramakov.theapps.data.Style
import me.agramakov.theapps.data.StyleBook
import me.agramakov.theapps.data.StyleStore
import me.agramakov.theapps.data.StyleUse
import me.agramakov.theapps.data.WidgetFont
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
internal fun StyleChoice(use: StyleUse, config: DrawerConfig, apps: List<AppEntry>, onEdit: (String) -> Unit) {
    val ctx = LocalContext.current; val book = StyleStore.book
    val now = book.of(use) ?: return
    Card("Style") {
        StyleStrip(use, now, config, apps) { if (it != null) StyleStore.set(ctx, book.copy(uses = book.uses + (use to it.id))) }
        TextButton(onClick = { onEdit(now.id) }) { Text(if (now.builtIn) "Look at ${now.name}" else "Change ${now.name}", color = Accent) }
    }
}

/** All styles next to each other, drawn as what [use] is about, so trying one is a tap and hides nothing. */
@Composable
private fun StyleStrip(use: StyleUse, chosen: Style?, config: DrawerConfig, apps: List<AppEntry>, /** What it means to choose none, if that is possible. */ none: String? = null, noneLike: Style? = null, onPick: (Style?) -> Unit) {
    val styles = (if (none != null) listOf<Style?>(null) else emptyList()) + StyleStore.book.offered()
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (styles.indexOfFirst { it?.id == chosen?.id } - 1).coerceAtLeast(0))
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("styles")) {
        items(styles, key = { it?.id ?: "" }) { s ->
            val on = s?.id == chosen?.id
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(112.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (on) Accent.copy(alpha = 0.18f) else Color.Transparent)
                    .border(1.5.dp, if (on) Accent else Color.Transparent, RoundedCornerShape(16.dp))
                    .selectable(on, role = Role.RadioButton) { onPick(s) }.padding(6.dp)
            ) {
                StyleSwatch(s ?: noneLike ?: BuiltInStyles.first(), config, apps, use, Modifier.fillMaxWidth().height(64.dp))
                Text(s?.name ?: none.orEmpty(), color = if (on) TextPrimary else TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

/** Every style, and what is drawn in which. */
@Composable
internal fun StylesPage(config: DrawerConfig, apps: List<AppEntry>, homeOn: Boolean, onEdit: (String) -> Unit) {
    val ctx = LocalContext.current; val book = StyleStore.book
    /** Only one is open, so the list stays short. */
    var choosing by rememberSaveable { mutableStateOf<StyleUse?>(null) }
    Card("Where they are used") {
        StyleUse.entries.filter { homeOn || !it.home }.forEach { use ->
            val now = book.of(use) ?: BuiltInStyles.first()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = "Choose a style") { choosing = if (choosing == use) null else use }.padding(vertical = 5.dp)
            ) {
                Column(Modifier.weight(1f)) { Text(use.title, color = TextPrimary, fontSize = 14.sp); Text(now.name, color = Accent, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                StyleSwatch(now, config, apps, use, Modifier.size(92.dp, 50.dp))
            }
            AnimatedVisibility(choosing == use) { StyleStrip(use, now, config, apps) { if (it != null) StyleStore.set(ctx, book.copy(uses = book.uses + (use to it.id))) } }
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

/** The style on a bit of wallpaper: an icon and a folder, or only what [use] is about. */
@Composable
private fun StyleSwatch(s: Style, config: DrawerConfig, apps: List<AppEntry>, use: StyleUse? = null, modifier: Modifier = Modifier.size(104.dp, 56.dp)) {
    val c = remember(s, config) { s.folders(s.icons(config)) }
    val iconFor = rememberIconProvider(c)
    Row(
        modifier.clip(RoundedCornerShape(12.dp)).finePattern().clearAndSetSemantics {},
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
    ) {
        if (use == StyleUse.HOME_WIDGETS || use == StyleUse.DRAWER_WIDGETS) return@Row OwnWidgetView(OwnWidget(0, OwnKind.DAY), s, Modifier.padding(vertical = 4.dp).fillMaxHeight().aspectRatio(1.25f), sample = true)
        val folders = use == StyleUse.HOME_FOLDERS || use == StyleUse.DRAWER_FOLDERS
        if (!folders) apps.take(if (use == null) 1 else 2).forEach { Image(iconFor(it), null, Modifier.size(38.dp)) }
        if (apps.isNotEmpty() && (folders || use == null)) FolderIcon(apps.take(if (s.folderContents == FolderStyle.GRID9) 9 else 4), if (folders) 46.dp else 38.dp, iconFor, null, folderLookFor(c))
    }
}

/** What to look at; stays while styles are switched, so they can be compared. */
private var lookAt by mutableIntStateOf(0)

/** One thing at a time in style [s], as large as it really is. */
@Composable
internal fun StylePreview(s: Style, config: DrawerConfig, group: PreviewGroup, apps: List<AppEntry>) {
    val blurred = me.agramakov.theapps.PictureBlur.on
    val c = remember(s, config) { s.folders(s.icons(config)) }
    Column {
        Segments(listOf("Icons", "Folders", "Widgets"), lookAt) { lookAt = it }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(236.dp), contentAlignment = Alignment.Center) {
            when (lookAt) {
                0 -> IconPreview(c, group, apps, wallpaperBlur = if (blurred) s.blur else 0)
                1 -> FolderPreview(c, group, apps, if (blurred) s.openBlur else 0)
                else -> WidgetPreview(s, if (blurred) s.blur else 0)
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
internal fun StyleEditor(s: Style, homeOn: Boolean, onEdit: (String?) -> Unit) {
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
            Hint(if (me.agramakov.theapps.PictureBlur.on) "On the home screen, where the wallpaper is behind it." else "Needs access to your wallpaper: System, Wallpaper blur. Without it, things are just see-through.")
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
        LabeledSlider("Blur when open", if (s.openBlur == 0) "Off" else "${s.openBlur} dp", s.openBlur.toFloat(), 0f..60f) { set(s.copy(openBlur = it.roundToInt())) }
        if (s.openBlur > 0) Hint(if (s.openOpacity >= 1f) "Can be seen once the opacity when open is below 100%." else if (me.agramakov.theapps.PictureBlur.on) "On the home screen, where the wallpaper is behind it." else "Needs access to your wallpaper: System, Wallpaper blur.")
        LabeledSlider("Corners when open", "${s.openCorners} dp", s.openCorners.toFloat(), 0f..48f) { set(s.copy(openCorners = it.roundToInt())) }
        LabeledSlider("Darken behind", "${(s.openDim * 100).roundToInt()}%", s.openDim, 0f..0.9f) { set(s.copy(openDim = it)) }
    }
    Card("Text and widgets") {
        ColourRow("Text", s.text) { set(s.copy(text = it)) }
        ColourRow("Accent", s.accent) { set(s.copy(accent = it)) }
        MenuSelect("Letters", WidgetFont.entries, s.font, { prettyEnum(it) }) { set(s.copy(font = it)) }
        LabeledSlider("Widget corners", "${s.corners} dp", s.corners.toFloat(), 0f..48f) { set(s.copy(corners = it.roundToInt())) }
        Hint("For The Apps' own widgets. Those of other apps bring their own look, but can take the background, blur and outline of the style: hold one on the home screen.")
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
internal fun OwnWidgetEditor(id: Int, use: StyleUse, apps: List<AppEntry>, onDismiss: () -> Unit) {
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
                        ControlChoices(w.controls, numbered = true) { c -> if (c !in w.controls) set(w.copy(controls = w.controls + c)) else if (w.controls.size > 1) set(w.copy(controls = w.controls - c)) }
                        Hint("They stand in the order you tap them.")
                    }
                    OwnKind.BUTTON -> Card("What it does") { ControlChoices(w.controls, numbered = false) { set(w.copy(controls = listOf(it))) } }
                    else -> Unit
                }
                if (w.kind == OwnKind.CONTROLS || w.kind == OwnKind.BUTTON) Card("What Android allows") {
                    Hint("Torch, sound, do not disturb and auto-rotate switch right away, the last two after you allow it once. Lock screen, screenshot, quick settings and power menu need The Apps switched on under Accessibility. The others open Android's own switch, as apps may not flip those themselves.")
                }
                OwnWidgetTaps(w, apps)
                Card("Style") {
                    StyleStrip(use, book.find(w.style), remember { DrawerConfig() }, emptyList(), none = "As the others", noneLike = shared) { set(w.copy(style = it?.id)) }
                }
            }
        }
    }
}

/** All controls as they look on the button; those taken have their place in the row. */
@Composable
private fun ControlChoices(taken: List<Control>, numbered: Boolean, onTap: (Control) -> Unit) {
    Control.entries.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { c ->
                val on = c in taken
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    modifier = Modifier.weight(1f).height(76.dp).clip(RoundedCornerShape(14.dp)).background(if (on) Accent.copy(alpha = 0.22f) else SearchBg)
                        .border(1.5.dp, if (on) Accent else Color.Transparent, RoundedCornerShape(14.dp)).selectable(on) { onTap(c) }.padding(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(controlIcon(c), null, tint = if (on) TextPrimary else TextSecondary, modifier = Modifier.size(24.dp))
                        if (on && numbered) Text("${taken.indexOf(c) + 1}", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp).clearAndSetSemantics {})
                    }
                    Text(c.title, color = if (on) TextPrimary else TextSecondary, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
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

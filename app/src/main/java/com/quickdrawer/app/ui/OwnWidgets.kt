package com.quickdrawer.app.ui

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.Controls
import com.quickdrawer.app.Day
import com.quickdrawer.app.Event
import com.quickdrawer.app.Forecast
import com.quickdrawer.app.Hour
import com.quickdrawer.app.Now
import com.quickdrawer.app.PhoneNow
import com.quickdrawer.app.Weather
import com.quickdrawer.app.data.OPENS_NOTHING
import com.quickdrawer.app.data.BuiltInStyles
import com.quickdrawer.app.data.Control
import com.quickdrawer.app.data.OwnKind
import com.quickdrawer.app.data.OwnWidget
import com.quickdrawer.app.data.Place
import com.quickdrawer.app.data.Style
import com.quickdrawer.app.data.StyleStore
import com.quickdrawer.app.data.StyleUse
import com.quickdrawer.app.data.WidgetFont
import com.quickdrawer.app.daysUntil
import com.quickdrawer.app.moonName
import com.quickdrawer.app.moonPhase
import com.quickdrawer.app.timeAt
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DateStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Which styles widgets here follow, and how strong the blur behind them may be right now. */
internal class WidgetPlace(val use: StyleUse, val editing: Boolean = false, val frost: (() -> Float)? = null, /** How much of a widget of this size is in sight. */ val seen: ((Size) -> Seen?)? = null, val onSearch: () -> Unit = {}, val onSetup: (Int) -> Unit = {}, /** Opens the app with this key, at a day or event if given; false = it is gone. */ val onOpen: (String, Intent?) -> Boolean = { _, _ -> true })
internal val LocalWidgetPlace = compositionLocalOf { WidgetPlace(StyleUse.HOME_WIDGETS) }

/** Corners of what is at the front of a stack: the app's own widgets have those of their style. */
internal fun widgetCorners(id: Int): androidx.compose.ui.unit.Dp {
    val book = StyleStore.book
    if (id >= 0) return 20.dp
    return ((book.find(book.widgets.firstOrNull { it.id == id }?.style) ?: book.of(StyleUse.HOME_WIDGETS))?.corners ?: 20f).toFloat().dp
}

internal fun ownWidgetBlurs(id: Int): Boolean {
    val book = StyleStore.book
    val s = book.find(book.widgets.firstOrNull { it.id == id }?.style) ?: book.of(StyleUse.HOME_WIDGETS) ?: BuiltInStyles.first()
    return s.blur > 0 && s.opacity < 1f
}

/** The app's own widget with this id, as it is set up. */
@Composable
internal fun OwnWidgetHost(id: Int) {
    val book = StyleStore.book
    val w = book.widgets.firstOrNull { it.id == id }
    val place = LocalWidgetPlace.current
    if (w == null) return Box(Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).background(SearchBg), contentAlignment = Alignment.Center) { Text("Widget unavailable", color = TextSecondary, fontSize = 12.sp) }
    val style = book.find(w.style) ?: book.of(place.use) ?: BuiltInStyles.first()
    OwnWidgetView(w, style, frost = place.frost, seen = place.seen, onSearch = place.onSearch, onSetup = { place.onSetup(id) })
}

/** What a widget has to draw with. */
private class Ink(val style: Style, val sample: Boolean, /** App a tap opens, "" for nothing, null for the usual. */ val opens: String?, val onOpen: (String, Intent?) -> Boolean) {
    val text = colourOf(style.text)
    val soft = text.copy(alpha = 0.62f)
    val faint = text.copy(alpha = 0.16f)
    val accent = colourOf(style.accent)
    val family = when (style.font) { WidgetFont.SERIF -> FontFamily.Serif; WidgetFont.MONO, WidgetFont.DOTS -> FontFamily.Monospace; else -> FontFamily.Default }
    val weight = when (style.font) { WidgetFont.LIGHT -> FontWeight.Light; WidgetFont.BOLD -> FontWeight.Bold; else -> FontWeight.Medium }
}

/** The background a style gives a widget. [sample] shows made-up content that does nothing: for previews. */
@Composable
internal fun OwnWidgetView(
    w: OwnWidget, style: Style, modifier: Modifier = Modifier, sample: Boolean = false, frost: (() -> Float)? = null, seen: ((Size) -> Seen?)? = null, onSearch: () -> Unit = {}, onSetup: () -> Unit = {}
) {
    val opens = StyleStore.book.opensOf(w); val place = LocalWidgetPlace.current
    val ink = remember(style, sample, colourOf(style.text), colourOf(style.accent), opens, place) { Ink(style, sample, opens, place.onOpen) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val least = minOf(maxWidth, maxHeight)
        // one button is a round one, like an icon
        val corner = if (w.kind == OwnKind.BUTTON) minOf(maxWidth, maxHeight) * cornerOf(style.shape) else minOf(style.corners.dp, minOf(maxWidth, maxHeight) / 2)
        val shape = RoundedCornerShape(corner)
        val blur = with(LocalDensity.current) { style.blur.dp.roundToPx() }
        val room = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val square = if (w.kind == OwnKind.BUTTON) Modifier.align(Alignment.Center).size(minOf(maxWidth, maxHeight)) else Modifier.fillMaxSize()
        Box(square) {
            val part = corner / least
            if (frost != null && style.opacity < 1f) Box(Modifier.fillMaxSize().frosted(blur, part, { Rect(Offset.Zero, it) }, seen?.let { s -> { own -> s(room)?.moved((own.width - room.width) / 2, (own.height - room.height) / 2) } }, strength = frost))
            BoxWithConstraints(
                Modifier.fillMaxSize().clip(shape).background(colourOf(style.fill).let { it.copy(alpha = it.alpha * style.opacity) })
                    .then(if (style.outline > 0f) Modifier.border((style.outline * 1.1f).dp, colourOf(style.outlineColour), shape) else Modifier),
                contentAlignment = Alignment.Center
            ) { Content(w, ink, onSearch, onSetup) }
        }
    }
}

@Composable
private fun BoxWithConstraintsScope.Content(w: OwnWidget, ink: Ink, onSearch: () -> Unit, onSetup: () -> Unit) {
    val wide = maxWidth > maxHeight * 1.7f
    when (w.kind) {
        OwnKind.CLOCK -> Clock(ink, wide)
        OwnKind.ANALOGUE -> Analogue(ink)
        OwnKind.WORLD -> World(w, ink, onSetup)
        OwnKind.DATE -> DateLine(ink, wide)
        OwnKind.DAY -> Day(ink)
        OwnKind.MONTH -> Month(ink)
        OwnKind.AGENDA -> Agenda(ink)
        // the whole widget, whatever it shows; asking for a place first lies on top of it
        OwnKind.WEATHER, OwnKind.FORECAST, OwnKind.SUN, OwnKind.MOON -> BoxWithConstraints(Modifier.fillMaxSize().opens(ink, "Open the weather", usual = null), contentAlignment = Alignment.Center) {
            when (w.kind) { OwnKind.WEATHER -> WeatherNow(ink, wide, onSetup); OwnKind.FORECAST -> ForecastRow(w, ink, onSetup); OwnKind.SUN -> Sun(ink, onSetup); else -> Moon(ink) }
        }
        OwnKind.CONTROLS -> ControlGrid(w.controls.ifEmpty { listOf(Control.TORCH) }, ink)
        OwnKind.BUTTON -> ControlButton(w.controls.firstOrNull() ?: Control.TORCH, ink, Modifier.fillMaxSize(), plain = true)
        OwnKind.VOLUME -> Volume(ink)
        OwnKind.MUSIC -> Music(ink)
        OwnKind.BATTERY -> BatteryLevel(ink)
        OwnKind.STORAGE -> Storage(ink)
        OwnKind.ALARM -> NextAlarm(ink)
        OwnKind.COUNTDOWN -> Countdown(w, ink, onSetup)
        OwnKind.YEAR -> Year(ink)
        OwnKind.NOTE -> Note(w, ink, onSetup)
        OwnKind.SEARCH -> SearchBar(ink, onSearch)
    }
}

// ---------------------------------------------------------------- pieces

/** Runs [work] only while the screen is on and in front, and again when it is back: nothing here may use the battery unseen. */
@Composable
private fun WhileShown(work: suspend () -> Unit) {
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(owner) { owner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) { work() } }
}

/** The current time, new every minute. */
@Composable
private fun now(ink: Ink): ZonedDateTime {
    if (ink.sample) return remember { ZonedDateTime.of(2026, 5, 14, 10, 9, 0, 0, ZoneId.of("Europe/Prague")) }
    var t by remember { mutableStateOf(Now.clock()) }
    WhileShown { while (true) { t = Now.clock(); delay(60_000L - (t.second * 1000L + t.nano / 1_000_000)) } }
    return t
}

/** [text] as large as the space allows, in the style's letters. */
@Composable
private fun Big(text: String, ink: Ink, modifier: Modifier, colour: Color = ink.text, align: TextAlign = TextAlign.Center) {
    val dots = if (ink.style.font == WidgetFont.DOTS) dottable(text) else null
    if (dots != null) DotText(dots, colour, modifier, if (align == TextAlign.Start) 0f else 0.5f)
    else Box(modifier, contentAlignment = if (align == TextAlign.Start) Alignment.CenterStart else Alignment.Center) {
        BasicText(
            text, style = TextStyle(color = colour, fontFamily = ink.family, fontWeight = ink.weight, textAlign = align), maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 160.sp, stepSize = 1.sp)
        )
    }
}

@Composable
private fun Small(text: String, ink: Ink, modifier: Modifier = Modifier, colour: Color = ink.soft, lines: Int = 1, size: Int = 12, align: TextAlign = TextAlign.Start) =
    Text(text, color = colour, fontSize = size.sp, lineHeight = (size * 1.3f).sp, fontFamily = ink.family, maxLines = lines, overflow = TextOverflow.Ellipsis, textAlign = align, modifier = modifier)

private fun Modifier.tap(ink: Ink, what: String, action: () -> Unit) = if (ink.sample) this else clickable(onClickLabel = what, onClick = action)

/**
 * A tap opens the app chosen for this widget, else does the [usual] thing, if there is one. [at]: the day or event the
 * app should show.
 */
private fun Modifier.opens(ink: Ink, what: String, at: () -> Intent? = { null }, usual: (() -> Unit)?) = when {
    ink.sample || ink.opens == OPENS_NOTHING || (ink.opens == null && usual == null) -> this
    else -> clickable(onClickLabel = if (ink.opens == null) what else "Open the app") { if (ink.opens == null || !ink.onOpen(ink.opens, at())) usual?.invoke() }
}
private fun Modifier.opensClock(ink: Ink, ctx: Context) = opens(ink, "Open the clock") { PhoneNow.open(ctx, PhoneNow.alarmsIntent()) }
private fun Modifier.opensCalendar(ink: Ink, ctx: Context) = opens(ink, "Open the calendar", { PhoneNow.dayIntent() }) { PhoneNow.open(ctx, PhoneNow.dayIntent()) }

private fun day(d: DayOfWeek, short: Boolean = false) = d.getDisplayName(if (short) DateStyle.SHORT else DateStyle.FULL, Locale.getDefault())
private fun month(t: ZonedDateTime) = t.month.getDisplayName(DateStyle.FULL, Locale.getDefault())

@Composable
private fun clockFormat(ink: Ink): DateTimeFormatter {
    val ctx = LocalContext.current
    return remember { DateTimeFormatter.ofPattern(if (ink.sample || android.text.format.DateFormat.is24HourFormat(ctx)) "HH:mm" else "h:mm") }
}

/** A bar or ring that is [part] full. */
@Composable
private fun Ring(part: Float, ink: Ink, modifier: Modifier, colour: Color = ink.accent) = Canvas(modifier) {
    val stroke = size.minDimension * 0.11f
    val at = Offset(stroke / 2, stroke / 2); val s = Size(size.width - stroke, size.height - stroke)
    drawArc(ink.faint, 0f, 360f, false, at, s, style = Stroke(stroke))
    drawArc(colour, -90f, 360f * part.coerceIn(0f, 1f), false, at, s, style = Stroke(stroke, cap = StrokeCap.Round))
}

/** Asks for what is missing. */
@Composable
private fun Ask(text: String, ink: Ink, action: () -> Unit) = Box(Modifier.fillMaxSize().tap(ink, text, action).padding(10.dp), contentAlignment = Alignment.Center) { Small(text, ink, lines = 3, align = TextAlign.Center) }

// ---------------------------------------------------------------- time

@Composable
private fun Clock(ink: Ink, wide: Boolean) {
    val ctx = LocalContext.current; val t = now(ink); val format = clockFormat(ink)
    Column(Modifier.fillMaxSize().opensClock(ink, ctx).padding(horizontal = 16.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (wide) Big(format.format(t), ink, Modifier.weight(1f).fillMaxWidth())
        else format.format(t).split(":").forEachIndexed { i, part -> Big(part, ink, Modifier.weight(1f).fillMaxWidth(), if (i == 1) ink.accent else ink.text) }
        Small("${day(t.dayOfWeek)}, ${t.dayOfMonth} ${month(t)}", ink, Modifier.padding(top = 4.dp), size = 13)
    }
}

@Composable
private fun Analogue(ink: Ink) {
    val ctx = LocalContext.current; val t = now(ink)
    Canvas(Modifier.fillMaxSize().opensClock(ink, ctx).semantics { contentDescription = "${t.hour}:${"%02d".format(t.minute)}" }.padding(12.dp)) {
        val r = size.minDimension / 2; val c = Offset(size.width / 2, size.height / 2)
        fun at(turn: Double, far: Float) = c + Offset((sin(turn * 2 * Math.PI) * r * far).toFloat(), (-cos(turn * 2 * Math.PI) * r * far).toFloat())
        for (i in 0 until 60) {
            val hour = i % 5 == 0
            if (ink.style.font == WidgetFont.DOTS) { if (hour) drawCircle(if (i == 0) ink.accent else ink.soft, r * 0.035f, at(i / 60.0, 0.94f)) }
            else if (hour || r > 60.dp.toPx()) drawLine(if (hour) ink.soft else ink.faint, at(i / 60.0, if (hour) 0.86f else 0.93f), at(i / 60.0, 0.98f), r * 0.022f, StrokeCap.Round)
        }
        drawLine(ink.text, c, at((t.hour % 12 + t.minute / 60.0) / 12, 0.5f), r * 0.085f, StrokeCap.Round)
        drawLine(ink.text, c, at(t.minute / 60.0, 0.76f), r * 0.055f, StrokeCap.Round)
        drawCircle(ink.accent, r * 0.075f, c)
    }
}

@Composable
private fun World(w: OwnWidget, ink: Ink, onSetup: () -> Unit) {
    val zone = remember(w.zone) { runCatching { ZoneId.of(w.zone) }.getOrNull() } ?: if (ink.sample) ZoneId.of("Asia/Tokyo") else return Ask("Tap to choose a city", ink, onSetup)
    val here = now(ink); val there = here.withZoneSameInstant(zone)
    val hours = (there.offset.totalSeconds - here.offset.totalSeconds) / 3600f
    Column(Modifier.fillMaxSize().opensClock(ink, LocalContext.current).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Small(zone.id.substringAfterLast('/').replace('_', ' '), ink)
        Big(clockFormat(ink).format(there), ink, Modifier.weight(1f).fillMaxWidth(), align = TextAlign.Start)
        Small((if (hours == 0f) "Same time" else (if (hours > 0) "+" else "−") + (if (hours % 1 == 0f) "${kotlin.math.abs(hours.toInt())}" else "${kotlin.math.abs(hours)}") + " h") + if (there.toLocalDate() != here.toLocalDate()) ", ${day(there.dayOfWeek, true)}" else "", ink, size = 11)
    }
}

@Composable
private fun DateLine(ink: Ink, wide: Boolean) {
    val ctx = LocalContext.current; val t = now(ink)
    val box = Modifier.fillMaxSize().opensCalendar(ink, ctx).padding(horizontal = 14.dp, vertical = 10.dp)
    if (wide) Row(box, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Big("${t.dayOfMonth}", ink, Modifier.fillMaxHeight().weight(0.42f), ink.accent)
        Column(Modifier.weight(0.58f)) { Small(day(t.dayOfWeek), ink, colour = ink.text, size = 15); Small(month(t), ink, size = 13) }
    } else Column(box, horizontalAlignment = Alignment.CenterHorizontally) {
        Small(day(t.dayOfWeek), ink, colour = ink.text, size = 14); Big("${t.dayOfMonth}", ink, Modifier.weight(1f).fillMaxWidth(), ink.accent); Small(month(t), ink)
    }
}

@Composable
private fun Day(ink: Ink) {
    val ctx = LocalContext.current; val t = now(ink)
    Column(Modifier.fillMaxSize().opensCalendar(ink, ctx).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Small(day(t.dayOfWeek, true), ink, colour = ink.accent, size = 11); Big("${t.dayOfMonth}", ink, Modifier.weight(1f).fillMaxWidth())
    }
}

@Composable
private fun Month(ink: Ink) {
    val ctx = LocalContext.current; val today = now(ink)
    val first = today.toLocalDate().withDayOfMonth(1)
    val start = if (ink.sample) DayOfWeek.MONDAY else WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val before = (first.dayOfWeek.value - start.value + 7) % 7
    val weeks = (before + first.lengthOfMonth() + 6) / 7
    Column(Modifier.fillMaxSize().opensCalendar(ink, ctx).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Small(month(today), ink, Modifier.padding(start = 6.dp, bottom = 2.dp), ink.text, size = 14)
        Row(Modifier.fillMaxWidth()) { for (i in 0..6) Small(day(start.plus(i.toLong()), true).take(2), ink, Modifier.weight(1f), size = 9, align = TextAlign.Center) }
        for (week in 0 until weeks) Row(Modifier.fillMaxWidth().weight(1f)) {
            for (i in 0..6) {
                val n = week * 7 + i - before + 1
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    if (n == today.dayOfMonth) Box(Modifier.fillMaxHeight(0.96f).aspectRatio(1f, matchHeightConstraintsFirst = true).clip(CircleShape).background(ink.accent))
                    if (n in 1..first.lengthOfMonth()) Small("$n", ink, colour = if (n == today.dayOfMonth) onTop(ink.accent) else if (i >= 5 && start == DayOfWeek.MONDAY) ink.soft else ink.text, size = 11)
                }
            }
        }
    }
}

/** Black or white, whichever can be read on [c]. */
private fun onTop(c: Color) = if (0.299f * c.red + 0.587f * c.green + 0.114f * c.blue > 0.55f) Color(0xFF15171C) else Color.White

@Composable
private fun BoxWithConstraintsScope.Agenda(ink: Ink) {
    val ctx = LocalContext.current; val t = now(ink); val format = clockFormat(ink)
    var allowed by remember { mutableStateOf(ink.sample || PhoneNow.mayReadCalendar(ctx)) }
    val ask = if (ink.sample) null else rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    if (!allowed) return Ask("Tap to show your calendar here", ink) { runCatching { ask?.launch(Manifest.permission.READ_CALENDAR) } }
    val room = ((maxHeight - 20.dp) / 38.dp).toInt().coerceIn(1, 12)
    var events by remember { mutableStateOf<List<Event>?>(if (ink.sample) sampleEvents(t) else null) }
    if (!ink.sample) LaunchedEffect(t, room) { events = withContext(Background.dispatcher) { PhoneNow.events(ctx, room) } }
    val list = events ?: return
    Column(Modifier.fillMaxSize().opensCalendar(ink, ctx).padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.SpaceEvenly) {
        if (list.isEmpty()) Small("Nothing in the next two weeks", ink, size = 13)
        list.take(room).forEach { e ->
            val at = java.time.Instant.ofEpochMilli(e.begin).atZone(t.zone)
            val when_ = when (at.toLocalDate()) { t.toLocalDate() -> "Today"; t.toLocalDate().plusDays(1) -> "Tomorrow"; else -> if (at < t) "Now" else "${day(at.dayOfWeek, true)} ${at.dayOfMonth}" }
            Row(Modifier.fillMaxWidth().opens(ink, "Open", { PhoneNow.eventIntent(e) }) { PhoneNow.open(ctx, PhoneNow.eventIntent(e)) }, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(4.dp, 28.dp).clip(CircleShape).background(if (e.colour == 0) ink.accent else Color(e.colour).copy(alpha = 1f)))
                Spacer(Modifier.width(10.dp))
                Column { Small(e.title, ink, colour = ink.text, size = 13); Small(when_ + if (e.allDay) "" else ", ${format.format(at)}", ink, size = 11) }
            }
        }
    }
}

private fun sampleEvents(t: ZonedDateTime) = listOf("Coffee with Eva" to 2L, "Dentist" to 26L, "Trip to the lake" to 75L).mapIndexed { i, (n, h) -> t.plusHours(h).toInstant().toEpochMilli().let { Event(i.toLong(), n, it, it, false, 0) } }

@Composable
private fun NextAlarm(ink: Ink) {
    val ctx = LocalContext.current; val t = now(ink)
    val at = if (ink.sample) t.plusHours(21).withMinute(30) else PhoneNow.nextAlarm(ctx)
    Row(Modifier.fillMaxSize().opens(ink, "Open alarms", { PhoneNow.alarmsIntent() }) { PhoneNow.open(ctx, PhoneNow.alarmsIntent()) }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Alarm, null, tint = ink.accent, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(10.dp))
        if (at == null) Small("No alarm", ink, size = 14)
        else Column(Modifier.fillMaxHeight()) { Big(clockFormat(ink).format(at), ink, Modifier.weight(1f).fillMaxWidth(), align = TextAlign.Start); Small(if (at.toLocalDate() == t.toLocalDate()) "Today" else day(at.dayOfWeek), ink, size = 11) }
    }
}

@Composable
private fun Countdown(w: OwnWidget, ink: Ink, onSetup: () -> Unit) {
    if (w.day == 0L && !ink.sample) return Ask("Tap to choose a date", ink, onSetup)
    now(ink) // a new day changes it
    val days = if (ink.sample) 42 else daysUntil(w.day)
    Column(Modifier.fillMaxSize().opensCalendar(ink, LocalContext.current).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Big("${kotlin.math.abs(days)}", ink, Modifier.weight(1f).fillMaxWidth(), ink.accent)
        Small(if (days == 0L) "Today" else (if (kotlin.math.abs(days) == 1L) "day" else "days") + if (days < 0) " since" else " to go", ink)
        val name = w.text.ifBlank { if (ink.sample) "Holiday" else "" }
        if (name.isNotEmpty()) Small(name, ink, colour = ink.text, size = 13)
    }
}

@Composable
private fun Year(ink: Ink) {
    val t = now(ink); val all = t.toLocalDate().lengthOfYear(); val passed = t.dayOfYear
    Column(Modifier.fillMaxSize().opensCalendar(ink, LocalContext.current).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Canvas(Modifier.weight(1f).fillMaxWidth()) {
            // as many columns as make the dots' spacing equal both ways
            var columns = 1
            while (columns < all && size.width / columns * ((all + columns - 1) / columns) > size.height) columns++
            val step = size.width / columns
            for (i in 0 until all) drawCircle(if (i + 1 == passed) ink.accent else if (i < passed) ink.text else ink.faint, step * 0.33f, Offset((i % columns + 0.5f) * step, (i / columns + 0.5f) * step))
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) { Small("${t.year}", ink, Modifier.weight(1f), ink.text); Small("${passed * 100 / all}%", ink) }
    }
}

// ---------------------------------------------------------------- weather

private fun weatherIcon(code: Int, day: Boolean): ImageVector = when (code) {
    0, 1 -> if (day) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    in 51..67, in 80..82 -> Icons.Rounded.Umbrella
    in 71..77, 85, 86 -> Icons.Rounded.AcUnit
    in 95..99 -> Icons.Rounded.Thunderstorm
    45, 48 -> Icons.Rounded.Grain
    else -> Icons.Rounded.Cloud
}

private val SampleForecast: Forecast = run {
    val start = 1778752800L // the hour of the samples' clock
    val codes = listOf(1, 2, 61, 3, 0, 95, 71)
    Forecast(
        Place("Prague", 50.09, 14.42), start, 18.4, 17.0, 2, true,
        (0..23).map { Hour(start + it * 3600L, 18.0 + 4 * sin(it / 4.0), codes[it / 3 % 7], it < 11) },
        (0..6).map { Day(LocalDate.of(2026, 5, 14).toEpochDay() + it, codes[it], 8.0 + it % 3, 19.0 + it % 4, it * 10, start - 18_000 + it * 86_400L, start + 38_000 + it * 86_400L) }, "Europe/Prague"
    )
}

/** The forecast, kept fresh while it's shown; asks for a place first. Null while there is nothing to show. */
@Composable
private fun forecast(ink: Ink, onSetup: () -> Unit): Forecast? {
    if (ink.sample) return SampleForecast
    val ctx = LocalContext.current; val place = StyleStore.book.place
    if (place == null) { Ask("Tap to choose a place for the weather", ink, onSetup); return null }
    val t = now(ink)
    LaunchedEffect(place, t.hour * 2 + t.minute / 30) { withContext(Background.dispatcher) { Weather.refresh(ctx) } }
    val f = Weather.forecast?.takeIf { it.place == place }
    if (f == null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Small("No weather yet", ink) }
    return f
}

@Composable
private fun WeatherNow(ink: Ink, wide: Boolean, onSetup: () -> Unit) {
    val f = forecast(ink, onSetup) ?: return; val warm = StyleStore.book.fahrenheit
    val today = f.days.firstOrNull()
    val range = today?.let { "${Weather.degrees(it.max, warm)} / ${Weather.degrees(it.min, warm)}" }.orEmpty()
    if (wide) Row(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(weatherIcon(f.code, f.day), null, tint = ink.accent, modifier = Modifier.size(36.dp)); Spacer(Modifier.width(12.dp))
        Big(Weather.degrees(f.temp, warm), ink, Modifier.fillMaxHeight().weight(0.45f), align = TextAlign.Start)
        Column(Modifier.weight(0.55f)) { Small(Weather.describe(f.code), ink, colour = ink.text, size = 14); Small(range, ink); Small(f.place.name.substringBefore(','), ink, size = 11) }
    } else Column(Modifier.fillMaxSize().padding(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Small(f.place.name.substringBefore(','), ink, Modifier.weight(1f)); Icon(weatherIcon(f.code, f.day), null, tint = ink.accent, modifier = Modifier.size(24.dp)) }
        Big(Weather.degrees(f.temp, warm), ink, Modifier.weight(1f).fillMaxWidth(), align = TextAlign.Start)
        Small(Weather.describe(f.code), ink, colour = ink.text, size = 13); Small(range, ink)
    }
}

@Composable
private fun BoxWithConstraintsScope.ForecastRow(w: OwnWidget, ink: Ink, onSetup: () -> Unit) {
    val f = forecast(ink, onSetup) ?: return; val warm = StyleStore.book.fahrenheit
    val zone = runCatching { ZoneId.of(f.zone) }.getOrDefault(ZoneId.systemDefault())
    val room = (maxWidth / 52.dp).toInt().coerceIn(2, 7)
    val t = now(ink); val format = clockFormat(ink)
    val columns: List<Triple<String, ImageVector, List<String>>> =
        if (w.hourly) f.hours.filter { it.at + 3600 > t.toEpochSecond() }.filterIndexed { i, _ -> i % 2 == 0 }.take(room).map { Triple(format.format(timeAt(it.at, zone)), weatherIcon(it.code, it.day), listOf(Weather.degrees(it.temp, warm))) }
        else f.days.filter { it.date >= t.toLocalDate().toEpochDay() }.take(room).map { Triple(day(LocalDate.ofEpochDay(it.date).dayOfWeek, true), weatherIcon(it.code, true), listOf(Weather.degrees(it.max, warm), Weather.degrees(it.min, warm))) }
    val tall = maxHeight > 110.dp
    Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 10.dp)) {
        if (tall) Small("${f.place.name.substringBefore(',')}, ${Weather.degrees(f.temp, warm)}, ${Weather.describe(f.code).lowercase()}", ink, Modifier.padding(start = 6.dp), ink.text, size = 13)
        Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
            columns.forEach { (name, icon, temps) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Small(name, ink, size = 11); Icon(icon, null, tint = ink.accent, modifier = Modifier.size(20.dp))
                    temps.take(if (tall) 2 else 1).forEachIndexed { i, s -> Small(s, ink, colour = if (i == 0) ink.text else ink.soft, size = 12) }
                }
            }
        }
    }
}

@Composable
private fun Sun(ink: Ink, onSetup: () -> Unit) {
    val f = forecast(ink, onSetup) ?: return; val zone = runCatching { ZoneId.of(f.zone) }.getOrDefault(ZoneId.systemDefault()); val format = clockFormat(ink)
    val t = now(ink); val s = t.toEpochSecond()
    val today = f.days.firstOrNull { it.date == t.toLocalDate().toEpochDay() } ?: f.days.firstOrNull() ?: return
    val part = ((s - today.sunrise).toFloat() / (today.sunset - today.sunrise).coerceAtLeast(1)).coerceIn(0f, 1f)
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Canvas(Modifier.weight(1f).fillMaxWidth()) {
            fun at(p: Float) = Offset(size.width * (0.06f + 0.88f * p), size.height * (0.95f - 0.8f * sin(p * Math.PI).toFloat()))
            for (i in 0..24) drawCircle(if (i / 24f <= part && s in today.sunrise..today.sunset) ink.accent else ink.faint, 1.6.dp.toPx(), at(i / 24f))
            if (s in today.sunrise..today.sunset) drawCircle(ink.accent, 5.dp.toPx(), at(part))
        }
        Row(Modifier.fillMaxWidth()) { Small(format.format(timeAt(today.sunrise, zone)), ink, Modifier.weight(1f)); Icon(Icons.Rounded.WbTwilight, null, tint = ink.soft, modifier = Modifier.size(14.dp)); Small(format.format(timeAt(today.sunset, zone)), ink, Modifier.weight(1f), align = TextAlign.End) }
    }
}

@Composable
private fun BoxWithConstraintsScope.Moon(ink: Ink) {
    val phase = moonPhase(now(ink))
    Column(Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.weight(1f).fillMaxWidth().semantics { contentDescription = moonName(phase) }) {
            val r = size.minDimension / 2; val c = Offset(size.width / 2, size.height / 2)
            drawCircle(ink.faint, r, c)
            // the lit side is half a circle and half an ellipse; growing it is on the right
            val bend = cos(phase * 2 * Math.PI).toFloat() * r
            val lit = Path().apply {
                val grows = phase < 0.5
                arcTo(Rect(c, r), -90f, if (grows) 180f else -180f, true)
                val edge = Rect(c.x - kotlin.math.abs(bend), c.y - r, c.x + kotlin.math.abs(bend), c.y + r)
                arcTo(edge, 90f, if ((bend > 0) == grows) -180f else 180f, false)
                close()
            }
            drawPath(lit, ink.text)
        }
        if (this@Moon.maxHeight > 110.dp) Small(moonName(phase), ink, Modifier.padding(top = 6.dp), align = TextAlign.Center)
    }
}

// ---------------------------------------------------------------- the phone

internal fun controlIcon(c: Control): ImageVector = when (c) {
    Control.TORCH -> Icons.Rounded.FlashlightOn; Control.RINGER -> Icons.Rounded.NotificationsActive; Control.DND -> Icons.Rounded.DoNotDisturbOn; Control.ROTATE -> Icons.Rounded.ScreenRotation
    Control.WIFI -> Icons.Rounded.Wifi; Control.DATA -> Icons.Rounded.Language; Control.BLUETOOTH -> Icons.Rounded.Bluetooth; Control.HOTSPOT -> Icons.Rounded.WifiTethering; Control.AIRPLANE -> Icons.Rounded.AirplanemodeActive
    Control.LOCATION -> Icons.Rounded.LocationOn; Control.NFC -> Icons.Rounded.Nfc; Control.SAVER -> Icons.Rounded.BatterySaver; Control.LOCK -> Icons.Rounded.Lock; Control.SCREENSHOT -> Icons.Rounded.Screenshot
    Control.PANEL -> Icons.Rounded.Tune; Control.POWER -> Icons.Rounded.PowerSettingsNew; Control.CAMERA -> Icons.Rounded.PhotoCamera; Control.TIMER -> Icons.Rounded.Timer; Control.SETTINGS -> Icons.Rounded.Settings
}

@Composable
private fun ControlButton(c: Control, ink: Ink, modifier: Modifier, plain: Boolean = false) {
    val ctx = LocalContext.current
    var looked by remember { mutableIntStateOf(0) }
    if (!ink.sample) WhileShown { Controls.watch(ctx); while (true) { looked++; delay(2000) } } // other things switch them too
    val on = if (ink.sample) c.ordinal % 3 == 0 else { looked; if (c == Control.TORCH) Controls.torch else Controls.isOn(ctx, c) == true }
    BoxWithConstraints(
        modifier.clip(if (plain) RoundedCornerShape(0) else iconShape(ink.style.shape)).background(if (on) ink.accent else if (plain) Color.Transparent else ink.faint)
            .semantics { contentDescription = c.title; role = Role.Button; selected = on }
            .tap(ink, c.title) { Controls.press(ctx, c); looked++ },
        contentAlignment = Alignment.Center
    ) { Icon(controlIcon(c), null, tint = if (on) onTop(ink.accent) else ink.text, modifier = Modifier.size(minOf(maxWidth, maxHeight) * 0.46f)) }
}

@Composable
private fun BoxWithConstraintsScope.ControlGrid(list: List<Control>, ink: Ink) {
    val gap = 10.dp
    // the number of rows that makes the buttons largest
    val (rows, side) = (1..list.size).map { r -> val n = (list.size + r - 1) / r; r to minOf((maxWidth - gap * (n + 1)) / n, (maxHeight - gap * (r + 1)) / r) }.maxBy { it.second }
    Column(Modifier.fillMaxSize().padding(vertical = gap / 2), verticalArrangement = Arrangement.SpaceEvenly) {
        list.chunked((list.size + rows - 1) / rows).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { row.forEach { ControlButton(it, ink, Modifier.size(side.coerceAtLeast(24.dp))) } }
        }
    }
}

@Composable
private fun Volume(ink: Ink) {
    val ctx = LocalContext.current; val audio = remember { ctx.getSystemService(AudioManager::class.java) }
    val max = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var level by remember { mutableFloatStateOf(if (ink.sample) 0.6f else audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()) }
    val set: (Float) -> Unit = { level = it.coerceIn(0f, 1f); runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, (level * max).roundToInt(), 0) } }
    if (!ink.sample) Listen("android.media.VOLUME_CHANGED_ACTION") { level = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat() }
    Box(
        Modifier.fillMaxSize().then(
            if (ink.sample) Modifier else Modifier
                .pointerInput(Unit) { detectTapGestures { set(it.x / size.width) } }
                .pointerInput(Unit) { detectHorizontalDragGestures { ch, _ -> ch.consume(); set(ch.position.x / size.width) } }
        ).semantics { contentDescription = "Volume ${(level * 100).roundToInt()}%" }
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(level).background(ink.accent))
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = if (level > 0.12f) onTop(ink.accent) else ink.text, modifier = Modifier.align(Alignment.CenterStart).padding(start = 18.dp).size(24.dp))
    }
}

@Composable
private fun Music(ink: Ink) {
    val ctx = LocalContext.current; val audio = remember { ctx.getSystemService(AudioManager::class.java) }
    var playing by remember { mutableStateOf(false) }
    if (!ink.sample) WhileShown { while (true) { playing = audio.isMusicActive; delay(1500) } }
    Row(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        listOf(Triple(Icons.Rounded.SkipPrevious, "Previous", KeyEvent.KEYCODE_MEDIA_PREVIOUS), Triple(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE), Triple(Icons.Rounded.SkipNext, "Next", KeyEvent.KEYCODE_MEDIA_NEXT)).forEach { (icon, name, key) ->
            val main = key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            Box(Modifier.fillMaxHeight().aspectRatio(1f, true).clip(iconShape(ink.style.shape)).background(if (main) ink.accent else ink.faint).semantics { contentDescription = name; role = Role.Button }.tap(ink, name) { PhoneNow.media(ctx, key) }, contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = if (main) onTop(ink.accent) else ink.text, modifier = Modifier.fillMaxSize(0.55f))
            }
        }
    }
}

/** Runs [heard] whenever Android announces [action]. */
@Composable
private fun Listen(action: String, heard: (Intent) -> Unit) {
    val ctx = LocalContext.current
    DisposableEffect(action) {
        val r = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = heard(i) }
        androidx.core.content.ContextCompat.registerReceiver(ctx, r, IntentFilter(action), androidx.core.content.ContextCompat.RECEIVER_EXPORTED)
        onDispose { ctx.unregisterReceiver(r) }
    }
}

@Composable
private fun BatteryLevel(ink: Ink) {
    val ctx = LocalContext.current
    var b by remember { mutableStateOf(if (ink.sample) PhoneNow.Battery(76, true, false) else PhoneNow.battery(ctx)) }
    if (!ink.sample) Listen(Intent.ACTION_BATTERY_CHANGED) { b = PhoneNow.batteryOf(it) }
    val now = b ?: return Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Small("Battery unknown", ink) }
    Row(Modifier.fillMaxSize().opens(ink, "Battery settings") { PhoneNow.open(ctx, Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.fillMaxHeight().aspectRatio(1f, true), contentAlignment = Alignment.Center) {
            Ring(now.percent / 100f, ink, Modifier.fillMaxSize(), if (now.percent <= 15 && !now.charging) Color(0xFFF05D5E) else ink.accent)
            if (now.charging) Icon(Icons.Rounded.Bolt, null, tint = ink.text, modifier = Modifier.fillMaxSize(0.42f))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.fillMaxHeight()) { Big("${now.percent}%", ink, Modifier.weight(1f).fillMaxWidth(), align = TextAlign.Start); Small(if (now.full) "Full" else if (now.charging) "Charging" else "On battery", ink, size = 11) }
    }
}

@Composable
private fun Storage(ink: Ink) {
    val ctx = LocalContext.current; val t = now(ink)
    val rows = remember(t) { if (ink.sample) listOf(Triple("Storage", 91L, 128L), Triple("Memory", 5L, 8L)) else listOf("Storage" to PhoneNow.storage(ctx), "Memory" to PhoneNow.memory(ctx)).map { (n, v) -> Triple(n, v.first shr 30, (v.second shr 30).coerceAtLeast(1)) } }
    Column(Modifier.fillMaxSize().opens(ink, "Storage settings") { PhoneNow.open(ctx, Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.SpaceEvenly) {
        rows.forEach { (name, used, all) ->
            Column {
                Row { Small(name, ink, Modifier.weight(1f), ink.text); Small("$used / $all GB", ink, size = 11) }
                Box(Modifier.fillMaxWidth().padding(top = 3.dp).height(6.dp).clip(CircleShape).background(ink.faint)) { Box(Modifier.fillMaxHeight().fillMaxWidth(used / all.toFloat()).clip(CircleShape).background(ink.accent)) }
            }
        }
    }
}

@Composable
private fun Note(w: OwnWidget, ink: Ink, onSetup: () -> Unit) {
    val text = w.text.ifBlank { if (ink.sample) "Water the plants" else return Ask("Tap to write a note", ink, onSetup) }
    Box(Modifier.fillMaxSize().opens(ink, "Change the note", usual = onSetup).padding(14.dp), contentAlignment = Alignment.Center) {
        BasicText(text, style = TextStyle(color = ink.text, fontFamily = ink.family, fontWeight = ink.weight, textAlign = TextAlign.Center), autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 28.sp, stepSize = 1.sp), overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SearchBar(ink: Ink, onSearch: () -> Unit) = Row(Modifier.fillMaxSize().opens(ink, "Search", usual = onSearch).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(Icons.Rounded.Search, null, tint = ink.accent, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(12.dp)); Small(if (ink.opens.isNullOrEmpty()) "Search apps" else "Search", ink, size = 15)
}

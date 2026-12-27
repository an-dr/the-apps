package me.agramakov.theapps.ui

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import me.agramakov.theapps.Controls
import me.agramakov.theapps.Now
import me.agramakov.theapps.Phone
import me.agramakov.theapps.PhoneNow
import me.agramakov.theapps.ScreenTest
import me.agramakov.theapps.Weather
import me.agramakov.theapps.data.BuiltInStyles
import me.agramakov.theapps.data.Control
import me.agramakov.theapps.data.OwnKind
import me.agramakov.theapps.data.Place
import me.agramakov.theapps.data.StyleBook
import me.agramakov.theapps.data.StyleStore
import me.agramakov.theapps.data.StyleUse
import me.agramakov.theapps.moonName
import me.agramakov.theapps.moonPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import java.time.ZoneId
import java.time.ZonedDateTime

class OwnWidgetsTest : ScreenTest() {
    private var id by mutableStateOf(0)
    private var size by mutableStateOf(DpSize(180.dp, 180.dp))
    private var asked = 0
    private var searched = 0
    private val ctx get() = Phone.ctx

    private fun show(kind: OwnKind, w: Int = 180, h: Int = 180, style: String = "pastel") {
        if (StyleStore.book.uses.isEmpty()) StyleStore.set(ctx, StyleBook(uses = StyleUse.entries.associateWith { style }))
        size = DpSize(w.dp, h.dp); id = StyleStore.add(ctx, kind)
        ui.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalWidgetPlace provides WidgetPlace(StyleUse.HOME_WIDGETS, frost = { 1f }, onSearch = { searched++ }, onSetup = { asked = it }, onOpen = { key, at -> opened += key to at?.action; key != "com.gone/x" })) {
                Column { Box(Modifier.size(size)) { OwnWidgetHost(id) } }
            }
        }
        byHand(); settle(300)
    }
    private val opened = mutableListOf<Pair<String, String?>>()
    private fun next(kind: OwnKind, w: Int = 180, h: Int = 180) { size = DpSize(w.dp, h.dp); id = StyleStore.add(ctx, kind); settle(300) }
    private fun change(f: (me.agramakov.theapps.data.OwnWidget) -> me.agramakov.theapps.data.OwnWidget) { StyleStore.change(ctx, f(StyleStore.widget(id)!!)); settle(300) }
    private fun started() = shadowOf(ui.activity).nextStartedActivity ?: shadowOf(ctx as android.app.Application).nextStartedActivity

    @Test fun timeWidgets() {
        show(OwnKind.CLOCK, 360, 120); assertShows("Thursday, 14 May"); assertShows("10:09", true); tap("Thursday, 14 May"); assertEquals(android.provider.AlarmClock.ACTION_SHOW_ALARMS, started()!!.action)
        size = DpSize(100.dp, 180.dp); settle(); assertShows("09")
        next(OwnKind.ANALOGUE); assertTrue(showsIcon("10:09")); next(OwnKind.DATE, 180, 80); assertShows("14"); size = DpSize(100.dp, 160.dp); settle(); assertShows("May"); next(OwnKind.DAY, 80, 80); assertShows("Thu")
        next(OwnKind.MONTH, 360, 280); assertShows("31"); assertGone("32"); tap("May"); assertEquals(Intent.ACTION_VIEW, started()!!.action)
        next(OwnKind.YEAR, 360, 120); assertShows("2026"); assertShows("36%"); next(OwnKind.MOON, 80, 80); size = DpSize(180.dp, 180.dp); settle(); assertShows("Waning crescent")
        next(OwnKind.ALARM, 180, 80); assertShows("No alarm")
        next(OwnKind.WORLD, 180, 80); tap("Tap to choose a city"); assertEquals(id, asked); change { it.copy(zone = "Asia/Tokyo") }; assertShows("5:09"); assertShows("+7 h"); change { it.copy(zone = "Asia/Kolkata") }; assertShows("+3.5 h")
        next(OwnKind.COUNTDOWN); assertShows("Tap to choose a date"); val today = java.time.LocalDate.of(2026, 5, 14).toEpochDay()
        change { it.copy(day = today + 1, text = "Holiday") }; assertShows("day to go"); assertShows("Holiday"); change { it.copy(day = today - 10) }; assertShows("days since"); change { it.copy(day = today) }; assertShows("Today")
        next(OwnKind.NOTE); tap("Tap to write a note"); change { it.copy(text = "Milk") }; assertShows("Milk")
        next(OwnKind.SEARCH, 360, 70); tap("Search apps"); assertEquals(1, searched); id = -99; settle(); assertShows("Widget unavailable")
    }

    @Test fun tapsOpenTheChosenApp() {
        show(OwnKind.DATE, 180, 80); fun all(g: me.agramakov.theapps.data.TapGroup, key: String?) { StyleStore.set(ctx, StyleStore.book.opening(g, key)); settle(300) }
        all(me.agramakov.theapps.data.TapGroup.CALENDAR, "com.a/x"); tap("May"); assertEquals("com.a/x" to Intent.ACTION_VIEW, opened.last()); assertNull(started())
        change { it.copy(opens = "com.b/x") }; tap("May"); assertEquals("com.b/x", opened.last().first)
        change { it.copy(opens = "com.gone/x") }; tap("May"); assertEquals(Intent.ACTION_VIEW, started()!!.action) // no such app any more: the usual one
        val before = opened.size; change { it.copy(opens = "") }; tap("May"); assertEquals(before, opened.size); assertNull(started())
        next(OwnKind.MOON); assertGone("Open"); all(me.agramakov.theapps.data.TapGroup.WEATHER, "com.w/x"); tap("Waning crescent"); assertEquals("com.w/x" to null, opened.last())
        next(OwnKind.SEARCH, 360, 70); all(me.agramakov.theapps.data.TapGroup.SEARCH, "com.s/x"); tap("Search"); assertEquals("com.s/x", opened.last().first); assertEquals(0, searched)
        // at the right day if the app can, otherwise it just starts
        val a = Phone.entry("Maps"); val launched = mutableListOf<String>(); val day = me.agramakov.theapps.PhoneNow.dayIntent()
        openFromWidget(ctx, a, day) { launched += it.label }; assertEquals("com.maps", started()!!.`package`); openFromWidget(ctx, a, null) { launched += it.label }; assertEquals(listOf("Maps"), launched)
        assertEquals(a, listOf(a).saved("com.maps/com.maps.Old")); assertNull(listOf(a).saved("com.bank/x")); assertNull(listOf(a).saved("com.maps/#x"))
    }

    @Test fun dotLettersCoverWhatWidgetsSay() {
        assertEquals("CTVRTEK 14:09", dottable("Čtvrtek 14:09")); assertNull(dottable("木曜日")); show(OwnKind.CLOCK, 360, 120, "dots"); assertShows("10:09")
    }

    private val answer = """{"timezone":"Europe/Prague","current":{"temperature_2m":18.4,"apparent_temperature":17.1,"weather_code":61,"is_day":1},
        "hourly":{"time":[1778742000,1778745600,1778749200],"temperature_2m":[17.6,18.4,19.2],"weather_code":[61,3,0],"is_day":[1,1,1]},
        "daily":{"time":[1778709600,1778796000],"weather_code":[61,95],"temperature_2m_max":[21.2,24.0],"temperature_2m_min":[9.4,11.0],"precipitation_probability_max":[70,null],"sunrise":[1778728200,1778814500],"sunset":[1778783900,1778870400]}}"""

    @Test fun weatherWidgets() {
        val pages = mutableListOf<String>(); var online = true
        Weather.get = { pages += it; if (online) answer else throw java.io.IOException() }
        show(OwnKind.WEATHER); tap("Tap to choose a place for the weather"); assertEquals(id, asked); assertTrue(pages.isEmpty())
        val prague = Place("Prague, Czechia", 50.09, 14.42); StyleStore.set(ctx, StyleStore.book.copy(place = prague)); settle(600)
        assertShows("18°"); assertShows("Rain"); assertShows("21° / 9°"); assertShows("Prague"); assertTrue("latitude=50.09&longitude=14.42" in pages.single())
        size = DpSize(360.dp, 90.dp); settle(); assertShows("21° / 9°"); StyleStore.set(ctx, StyleStore.book.copy(fahrenheit = true)); settle(); assertShows("65°"); StyleStore.set(ctx, StyleStore.book.copy(fahrenheit = false))
        next(OwnKind.FORECAST, 360, 160); assertShows("Fri"); assertShows("24°"); change { it.copy(hourly = true) }; assertShows("10:00"); size = DpSize(360.dp, 90.dp); settle(); assertShows("18°")
        next(OwnKind.SUN, 180, 90); assertShows("5:10"); Weather.refresh(ctx); assertEquals(1, pages.size) // still fresh
        online = false; Now.clock = { ZonedDateTime.of(2026, 5, 14, 12, 0, 0, 0, ZoneId.of("Europe/Prague")) }; Weather.refresh(ctx); assertNotNull(Weather.forecast)
        Weather.forecast = null; Weather.refresh(ctx); assertNotNull(Weather.forecast) // from the last time
        StyleStore.set(ctx, StyleStore.book.copy(place = Place("Brno", 49.2, 16.6))); settle(600); assertShows("No weather yet"); assertNull(Weather.find("Brno"))
        assertEquals((0..99).filter { Weather.describe(it) != "Unknown" }.size, (0..99).count { Weather.describe(it).isNotEmpty() && Weather.describe(it) != "Unknown" })
    }

    @Test fun phoneWidgets() {
        ctx.sendStickyBroadcast(Intent(Intent.ACTION_BATTERY_CHANGED).putExtra("level", 40).putExtra("scale", 100).putExtra("status", 2))
        show(OwnKind.BATTERY, 180, 80); assertShows("40%"); assertShows("Charging"); assertNull(PhoneNow.batteryOf(null))
        next(OwnKind.STORAGE, 180, 80); assertShows("Memory"); next(OwnKind.VOLUME, 360, 80); ui.onAllNodes(androidx.compose.ui.test.isRoot())[0].performTouchInput { down(androidx.compose.ui.geometry.Offset(20f, 60f)); for (i in 1..10) moveBy(androidx.compose.ui.geometry.Offset(70f, 0f), 16); up() }; settle(300)
        val audio = ctx.getSystemService(android.media.AudioManager::class.java); assertEquals(audio.getStreamMaxVolume(3), audio.getStreamVolume(3))
        next(OwnKind.MUSIC, 360, 80); tapIcon("Play"); tapIcon("Next")
        next(OwnKind.AGENDA, 360, 160); tap("Tap to show your calendar here"); assertTrue(PhoneNow.events(ctx, 3).isEmpty())
        shadowOf(ctx as android.app.Application).grantPermissions(android.Manifest.permission.READ_CALENDAR); next(OwnKind.AGENDA, 360, 160)
    }

    @Test fun eventsAreRead() {
        shadowOf(ctx as android.app.Application).grantPermissions(android.Manifest.permission.READ_CALENDAR)
        val now = Now.clock().toInstant().toEpochMilli(); val day = 86_400_000L
        org.robolectric.shadows.ShadowContentResolver.registerProviderInternal("com.android.calendar", object : android.content.ContentProvider() {
            override fun onCreate() = true
            override fun query(u: android.net.Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?) = android.database.MatrixCursor(p).apply {
                addRow(arrayOf(1L, "Over", now - day, now - 1000, 0, 0)); addRow(arrayOf(2L, "Lunch", now + 3_600_000, now + 7_200_000, 0, -65536)); addRow(arrayOf(3L, "", now + day, now + 2 * day, 0, 0)); addRow(arrayOf(4L, "Holiday", java.time.LocalDate.of(2026, 5, 20).toEpochDay() * day, java.time.LocalDate.of(2026, 5, 21).toEpochDay() * day, 1, 0))
            }
            override fun getType(u: android.net.Uri): String? = null
            override fun insert(u: android.net.Uri, v: android.content.ContentValues?): android.net.Uri? = null
            override fun delete(u: android.net.Uri, s: String?, a: Array<out String>?) = 0
            override fun update(u: android.net.Uri, v: android.content.ContentValues?, s: String?, a: Array<out String>?) = 0
        })
        show(OwnKind.AGENDA, 360, 200); assertShows("Lunch"); assertShows("Today, 11:09"); assertShows("(no title)"); assertShows("Wed 20"); assertGone("Over")
        tap("Lunch"); assertTrue(started()!!.data.toString().endsWith("/2"))
    }

    @Test fun controlsSwitchWhatTheyMay() {
        val camera = ctx.getSystemService(android.hardware.camera2.CameraManager::class.java)
        shadowOf(camera).addCamera("0", org.robolectric.shadows.ShadowCameraCharacteristics.newCameraCharacteristics().also { shadowOf(it).set(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE, true) })
        show(OwnKind.CONTROLS, 360, 90); change { it.copy(controls = Control.entries) }; Control.entries.forEach { assertTrue(it.title, showsIcon(it.title)) }
        size = DpSize(360.dp, 300.dp); settle()
        val audio = ctx.getSystemService(android.media.AudioManager::class.java); tapIcon("Sound"); assertEquals(android.media.AudioManager.RINGER_MODE_VIBRATE, audio.ringerMode); tapIcon("Sound"); assertEquals(android.media.AudioManager.RINGER_MODE_NORMAL, audio.ringerMode)
        val n = ctx.getSystemService(android.app.NotificationManager::class.java); Controls.press(ctx, Control.DND); assertEquals(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, started()!!.action)
        shadowOf(n).setNotificationPolicyAccessGranted(true); Controls.press(ctx, Control.DND); assertEquals(true, Controls.isOn(ctx, Control.DND)); Controls.press(ctx, Control.DND); assertEquals(false, Controls.isOn(ctx, Control.DND))
        org.robolectric.shadows.ShadowSettings.ShadowSystem.reset(); Controls.press(ctx, Control.ROTATE); org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true)
        while (started() != null) Unit
        for (c in Control.entries - listOf(Control.TORCH, Control.RINGER, Control.DND, Control.ROTATE)) { Controls.press(ctx, c); assertNotNull(c.title, started()) }
        Controls.press(ctx, Control.TORCH); Control.entries.forEach { Controls.isOn(ctx, it) }
        next(OwnKind.BUTTON, 80, 80); assertTrue(showsIcon("Torch"))
    }

    @Test fun previewsShowEveryKindInEveryStyle() {
        var style by mutableStateOf(BuiltInStyles.first()); val picked = mutableListOf<OwnKind>()
        ui.setContent { androidx.compose.foundation.lazy.LazyColumn { item { OwnWidgetChoices(OwnKind.entries, style) { picked += it } } } }
        for (s in BuiltInStyles) { style = s; settle(200) }
        tap("Clock"); assertEquals(listOf(OwnKind.CLOCK), picked)
        assertEquals("Full moon", moonName(moonPhase(ZonedDateTime.of(2024, 9, 18, 3, 0, 0, 0, ZoneId.of("UTC"))))); assertEquals("New moon", moonName(moonPhase(ZonedDateTime.of(2024, 10, 2, 19, 0, 0, 0, ZoneId.of("UTC"))))); assertFalse(picked.isEmpty())
    }

    @Test fun settingWidgetsUp() {
        StyleStore.set(ctx, StyleBook(uses = StyleUse.entries.associateWith { "pastel" })); var open by mutableStateOf<Int?>(null)
        ui.setContent { open?.let { OwnWidgetEditor(it, StyleUse.HOME_WIDGETS, listOf(Phone.entry("Agenda+", pkg = "com.agenda"), Phone.entry("Calendar"), Phone.entry("Maps"))) { open = null } } }
        fun edit(k: OwnKind) { id = StyleStore.add(ctx, k); open = id; settle() }; fun w() = StyleStore.widget(id)!!
        edit(OwnKind.NOTE); typeInDialog("Milk"); settle(); assertEquals("Milk", w().text)
        edit(OwnKind.WORLD); typeInDialog("toky"); settle(); tap("Tokyo, Asia"); assertEquals("Asia/Tokyo", w().zone); assertShows("✓ Tokyo, Asia")
        Weather.get = { """{"results":[{"name":"Brno","admin1":"South Moravian","country":"Czechia","latitude":49.2,"longitude":16.6}]}""" }
        edit(OwnKind.FORECAST); tap("By the hour"); assertTrue(w().hourly); tap("Fahrenheit"); assertTrue(StyleStore.book.fahrenheit); typeInDialog("Brno"); settle(1000); tap("Brno, South Moravian, Czechia"); assertEquals(49.2, StyleStore.book.place!!.lat, 0.0)
        Weather.get = { throw java.io.IOException() }; typeInDialog("Oslo"); settle(1000); assertShows("Can't search right now", true)
        edit(OwnKind.CONTROLS); tap("Torch"); assertFalse(Control.TORCH in w().controls); tap("Torch"); assertEquals(Control.TORCH, w().controls.last())
        edit(OwnKind.BUTTON); tap("Do not disturb"); assertEquals(listOf(Control.DND), w().controls)
        tap("Original"); assertEquals("original", w().style); tap("As the others"); assertNull(w().style)
        edit(OwnKind.DATE); assertShows("As all: The phone's calendar"); tap("This widget"); assertShows("Suggested"); tap("Calendar"); assertEquals("com.calendar/com.calendar.Main", w().opens)
        tap("All calendar widgets"); typeInDialog("agen"); settle(); assertGone("Suggested"); tap("Agenda+"); assertEquals("com.agenda/com.agenda.Main", StyleStore.book.opens[me.agramakov.theapps.data.TapGroup.CALENDAR])
        tap("This widget"); tap("As all: Agenda+"); assertNull(w().opens); tap("All calendar widgets"); tap("Nothing"); assertEquals("", StyleStore.book.opensOf(w()))
        change { it.copy(opens = "com.gone/x") }; assertShows("(the chosen app is gone)", true)
        edit(OwnKind.COUNTDOWN); topText("Choose a date").performClick(); val d = org.robolectric.shadows.ShadowDatePickerDialog.getLatestDialog() as android.app.DatePickerDialog
        ui.runOnUiThread { d.updateDate(2027, 0, 1); d.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick() }; Phone.pass(100); assertEquals(java.time.LocalDate.of(2027, 1, 1).toEpochDay(), w().day)
    }
}

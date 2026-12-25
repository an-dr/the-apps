package com.quickdrawer.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.quickdrawer.app.data.Control
import com.quickdrawer.app.data.Place
import com.quickdrawer.app.data.StyleStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** What the app's own widgets show. */
object Now {
    /** Tests stop the clock. */
    var clock: () -> ZonedDateTime = { ZonedDateTime.now() }
}

// ---------------------------------------------------------------- weather

@Serializable
data class Hour(val at: Long, val temp: Double, val code: Int, val day: Boolean)

@Serializable
data class Day(val date: Long, val code: Int, val min: Double, val max: Double, val rain: Int, val sunrise: Long, val sunset: Long)

/** Temperatures in °C, moments in seconds since 1970, dates in days since then. */
@Serializable
data class Forecast(val place: Place, val read: Long, val temp: Double, val feels: Double, val code: Int, val day: Boolean, val hours: List<Hour>, val days: List<Day>, val zone: String)

/** From open-meteo.com: free, without an account, and it is only told a place's coordinates. */
object Weather {
    private val json = Json { ignoreUnknownKeys = true }
    var forecast by mutableStateOf<Forecast?>(null)
    @Volatile private var busy = false

    /** Loads a page; tests answer themselves. */
    var get: (String) -> String = { url ->
        (URL(url).openConnection() as HttpURLConnection).run {
            connectTimeout = 10_000; readTimeout = 10_000
            try { inputStream.bufferedReader().readText() } finally { disconnect() }
        }
    }

    private fun file(ctx: Context) = File(ctx.filesDir, "weather.json")

    /** Reads the forecast again if it is older than half an hour or for another place. Call it away from the main thread. */
    fun refresh(ctx: Context) {
        val place = StyleStore.book.place ?: return
        val now = Now.clock().toEpochSecond()
        if (forecast == null) forecast = runCatching { json.decodeFromString(Forecast.serializer(), file(ctx).readText()) }.getOrNull()
        val old = forecast
        if (busy || (old != null && old.place == place && now - old.read < 1800)) return
        busy = true
        try {
            val new = read(place, get(
                "https://api.open-meteo.com/v1/forecast?latitude=${place.lat}&longitude=${place.lon}&current=temperature_2m,apparent_temperature,weather_code,is_day" +
                    "&hourly=temperature_2m,weather_code,is_day&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset" +
                    "&timezone=auto&forecast_days=7&timeformat=unixtime"
            ), now)
            forecast = new
            file(ctx).writeText(json.encodeToString(Forecast.serializer(), new))
        } catch (_: Exception) {
            // no connection: the last one stays, unless it's for somewhere else
            if (old != null && old.place != place) forecast = null
        } finally { busy = false }
    }

    private fun JsonObject.list(name: String): JsonArray = getValue(name).jsonArray
    private fun JsonArray.num(i: Int): Double = get(i).jsonPrimitive.doubleOrNull ?: 0.0

    internal fun read(place: Place, text: String, now: Long): Forecast {
        val o = json.parseToJsonElement(text).jsonObject
        val c = o.getValue("current").jsonObject
        fun cur(n: String) = c.getValue(n).jsonPrimitive.doubleOrNull ?: 0.0
        val h = o.getValue("hourly").jsonObject
        val d = o.getValue("daily").jsonObject
        val zone = o.getValue("timezone").jsonPrimitive.content
        return Forecast(
            place, now, cur("temperature_2m"), cur("apparent_temperature"), cur("weather_code").toInt(), cur("is_day") > 0,
            h.list("time").indices.map { Hour(h.list("time").num(it).toLong(), h.list("temperature_2m").num(it), h.list("weather_code").num(it).toInt(), h.list("is_day").num(it) > 0) },
            d.list("time").indices.map {
                Day(
                    Instant.ofEpochSecond(d.list("time").num(it).toLong()).atZone(runCatching { ZoneId.of(zone) }.getOrDefault(ZoneId.systemDefault())).toLocalDate().toEpochDay(),
                    d.list("weather_code").num(it).toInt(), d.list("temperature_2m_min").num(it), d.list("temperature_2m_max").num(it),
                    d.list("precipitation_probability_max").num(it).toInt(), d.list("sunrise").num(it).toLong(), d.list("sunset").num(it).toLong()
                )
            }, zone
        )
    }

    /** Towns called something like [name]; null if there is no connection. */
    fun find(name: String): List<Place>? = runCatching {
        val o = json.parseToJsonElement(get("https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(name.trim(), "UTF-8")}&count=8&language=en&format=json")).jsonObject
        o["results"]?.jsonArray.orEmpty().map { it.jsonObject }.map { p ->
            fun s(n: String) = p[n]?.jsonPrimitive?.content
            Place(listOfNotNull(s("name"), s("admin1").takeIf { it != s("name") }, s("country")).joinToString(", "), p.getValue("latitude").jsonPrimitive.doubleOrNull!!, p.getValue("longitude").jsonPrimitive.doubleOrNull!!)
        }
    }.getOrNull()

    fun degrees(celsius: Double, fahrenheit: Boolean): String = "${Math.round(if (fahrenheit) celsius * 9 / 5 + 32 else celsius)}°"

    /** WMO code to words. */
    fun describe(code: Int): String = when (code) {
        0 -> "Clear"; 1 -> "Mostly clear"; 2 -> "Partly cloudy"; 3 -> "Overcast"; 45, 48 -> "Fog"
        in 51..57 -> "Drizzle"; 66, 67 -> "Freezing rain"; in 61..65 -> "Rain"; in 71..77 -> "Snow"
        in 80..82 -> "Showers"; 85, 86 -> "Snow showers"; in 95..99 -> "Thunderstorm"; else -> "Unknown"
    }
}

/** How far the moon is in its cycle, 0..1: 0 new, 0.5 full. */
fun moonPhase(at: ZonedDateTime): Double {
    val newMoon = LocalDateTime.of(2000, 1, 6, 18, 14).atZone(ZoneId.of("UTC"))
    val days = ChronoUnit.MINUTES.between(newMoon, at) / 1440.0
    return ((days / 29.530588853) % 1.0 + 1.0) % 1.0
}

fun moonName(phase: Double): String =
    listOf("New moon", "Waxing crescent", "First quarter", "Waxing gibbous", "Full moon", "Waning gibbous", "Last quarter", "Waning crescent")[(phase * 8 + 0.5).toInt() % 8]

// ---------------------------------------------------------------- the phone

class Event(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean, val colour: Int)

object PhoneNow {
    fun mayReadCalendar(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** What is on now or comes up within two weeks. */
    fun events(ctx: Context, max: Int): List<Event> {
        if (!mayReadCalendar(ctx)) return emptyList()
        val now = Now.clock()
        val from = now.toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, from); ContentUris.appendId(it, from + 14 * 86_400_000L) }.build()
        val columns = arrayOf(CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.DISPLAY_COLOR)
        return runCatching {
            ctx.contentResolver.query(uri, columns, "${CalendarContract.Instances.VISIBLE} = 1", null, "${CalendarContract.Instances.BEGIN} ASC")?.use { c ->
                buildList {
                    while (c.moveToNext() && size < max) {
                        val allDay = c.getInt(4) == 1
                        // days without a time are stored in UTC; here they are this place's days
                        fun local(t: Long) = if (!allDay) t else Instant.ofEpochMilli(t).atZone(ZoneId.of("UTC")).toLocalDate().atStartOfDay(now.zone).toInstant().toEpochMilli()
                        if (local(c.getLong(3)) > from) add(Event(c.getLong(0), c.getString(1).orEmpty().ifBlank { "(no title)" }, local(c.getLong(2)), local(c.getLong(3)), allDay, c.getInt(5)))
                    }
                }
            }
        }.getOrNull().orEmpty()
    }

    class Battery(val percent: Int, val charging: Boolean, val full: Boolean)

    fun battery(ctx: Context): Battery? = batteryOf(ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
    fun batteryOf(i: Intent?): Battery? {
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: return null
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return if (level < 0) null else Battery(level * 100 / i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1), status == BatteryManager.BATTERY_STATUS_CHARGING, status == BatteryManager.BATTERY_STATUS_FULL)
    }

    fun nextAlarm(ctx: Context): ZonedDateTime? = ctx.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime?.let { Instant.ofEpochMilli(it).atZone(Now.clock().zone) }

    /** Used and all of it, in bytes: storage, then memory. */
    fun storage(ctx: Context): Pair<Long, Long> = android.os.StatFs(ctx.filesDir.path).let { it.totalBytes - it.availableBytes to it.totalBytes }
    fun memory(ctx: Context): Pair<Long, Long> = android.app.ActivityManager.MemoryInfo().also { ctx.getSystemService(android.app.ActivityManager::class.java).getMemoryInfo(it) }.let { it.totalMem - it.availMem to it.totalMem }

    fun open(ctx: Context, i: Intent): Boolean = runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    fun openCalendar(ctx: Context, at: Long = Now.clock().toInstant().toEpochMilli()) =
        open(ctx, Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").also { ContentUris.appendId(it, at) }.build()))
    fun openEvent(ctx: Context, e: Event) = open(
        ctx, Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id)).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end)
    )
    fun openClock(ctx: Context) = open(ctx, Intent(AlarmClock.ACTION_SHOW_ALARMS))

    fun media(ctx: Context, key: Int) = ctx.getSystemService(AudioManager::class.java).run {
        dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key)); dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
    }
}

// ---------------------------------------------------------------- controls

/**
 * The buttons of the "Controls" widgets. Android lets apps switch only some things themselves; for the others the
 * button opens Android's own switch or settings page.
 */
object Controls {
    var torch by mutableStateOf(false)
        private set
    private var watching = false

    /** Follows the torch, which other apps can switch too. */
    fun watch(ctx: Context) {
        if (watching) return
        watching = true
        runCatching {
            ctx.applicationContext.getSystemService(CameraManager::class.java).registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(id: String, on: Boolean) { torch = on }
            }, Handler(Looper.getMainLooper()))
        }
    }

    private fun audio(ctx: Context) = ctx.getSystemService(AudioManager::class.java)
    private fun notifications(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)

    /** Whether it is on; null if that can't be told, or if it isn't something to be on or off. */
    fun isOn(ctx: Context, c: Control): Boolean? = runCatching {
        fun global(name: String) = Settings.Global.getInt(ctx.contentResolver, name, 0) == 1
        fun network(t: Int) = ctx.getSystemService(ConnectivityManager::class.java).run { getNetworkCapabilities(activeNetwork)?.hasTransport(t) == true }
        when (c) {
            Control.TORCH -> torch
            Control.RINGER -> audio(ctx).ringerMode == AudioManager.RINGER_MODE_NORMAL
            Control.DND -> notifications(ctx).currentInterruptionFilter.let { it != NotificationManager.INTERRUPTION_FILTER_ALL && it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN }
            Control.ROTATE -> Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
            Control.WIFI -> network(NetworkCapabilities.TRANSPORT_WIFI)
            Control.DATA -> ctx.getSystemService(ConnectivityManager::class.java).activeNetwork != null
            Control.BLUETOOTH -> global("bluetooth_on")
            Control.AIRPLANE -> global(Settings.Global.AIRPLANE_MODE_ON)
            Control.LOCATION -> androidx.core.location.LocationManagerCompat.isLocationEnabled(ctx.getSystemService(android.location.LocationManager::class.java))
            Control.NFC -> android.nfc.NfcAdapter.getDefaultAdapter(ctx)?.isEnabled
            Control.SAVER -> ctx.getSystemService(PowerManager::class.java).isPowerSaveMode
            else -> null
        }
    }.getOrNull()

    fun press(ctx: Context, c: Control) {
        fun go(action: String) = PhoneNow.open(ctx, Intent(action))
        fun panel(action: String, before: String) = if (Build.VERSION.SDK_INT >= 29) go(action) else go(before)
        fun system(action: Int, since: Int) {
            val service = SplitService.instance
            when {
                Build.VERSION.SDK_INT < since -> Toast.makeText(ctx, "Needs a newer Android", Toast.LENGTH_SHORT).show()
                service != null -> service.performGlobalAction(action)
                else -> { Toast.makeText(ctx, "Allow The Apps under Accessibility to use this", Toast.LENGTH_LONG).show(); go(Settings.ACTION_ACCESSIBILITY_SETTINGS) }
            }
        }
        runCatching {
            when (c) {
                Control.TORCH -> ctx.getSystemService(CameraManager::class.java).run {
                    cameraIdList.firstOrNull { getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }?.let { setTorchMode(it, !torch) }
                }
                // vibrate, not silent: silent counts as "do not disturb" and needs its permission
                Control.RINGER -> audio(ctx).run { ringerMode = if (ringerMode == AudioManager.RINGER_MODE_NORMAL) AudioManager.RINGER_MODE_VIBRATE else AudioManager.RINGER_MODE_NORMAL }
                Control.DND -> notifications(ctx).run {
                    if (!isNotificationPolicyAccessGranted) go(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    else setInterruptionFilter(if (isOn(ctx, c) == true) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                }
                Control.ROTATE ->
                    if (!Settings.System.canWrite(ctx)) PhoneNow.open(ctx, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.fromParts("package", ctx.packageName, null)))
                    else Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (isOn(ctx, c) == true) 0 else 1)
                Control.WIFI -> panel("android.settings.panel.action.WIFI", Settings.ACTION_WIFI_SETTINGS)
                Control.DATA -> panel("android.settings.panel.action.INTERNET_CONNECTIVITY", Settings.ACTION_WIRELESS_SETTINGS)
                Control.NFC -> panel("android.settings.panel.action.NFC", Settings.ACTION_NFC_SETTINGS)
                Control.BLUETOOTH -> go(Settings.ACTION_BLUETOOTH_SETTINGS)
                Control.HOTSPOT -> if (!go("android.settings.TETHER_SETTINGS")) go(Settings.ACTION_WIRELESS_SETTINGS)
                Control.AIRPLANE -> go(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
                Control.LOCATION -> go(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                Control.SAVER -> go(Settings.ACTION_BATTERY_SAVER_SETTINGS)
                Control.LOCK -> system(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN, 28)
                Control.SCREENSHOT -> system(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT, 28)
                Control.PANEL -> system(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, 26)
                Control.POWER -> system(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_POWER_DIALOG, 26)
                Control.CAMERA -> go(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                Control.TIMER -> if (!go(AlarmClock.ACTION_SET_TIMER)) PhoneNow.openClock(ctx)
                Control.SETTINGS -> go(Settings.ACTION_SETTINGS)
            }
        }
    }
}

/** Seconds since 1970 as a time of day at [zone]. */
fun timeAt(seconds: Long, zone: ZoneId): LocalTime = Instant.ofEpochSecond(seconds).atZone(zone).toLocalTime()
fun daysUntil(day: Long): Long = day - LocalDate.from(Now.clock()).toEpochDay()

package com.quickdrawer.app

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.quickdrawer.app.ui.BlurKeeper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What happens to the blur, written down while the user wants that. It stays in memory until the user copies it. */
object BlurLog {
    private class Line(val key: String, val at: Long, var text: String, var times: Int = 1)

    private const val MOST = 600
    private val lines = ArrayDeque<Line>()
    private var count = 0
    /** Goes up with each change, for whoever shows the log. Never read here: what draws would be drawn again for its own notes. */
    var changes by mutableIntStateOf(0)
        private set
    var on by mutableStateOf(false)
        private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("debug", Context.MODE_PRIVATE)
    fun load(ctx: Context) {
        val was = on
        on = prefs(ctx).getBoolean("blur_log", false)
        if (on && !was) add("--- the app has started")
    }
    fun turn(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean("blur_log", on).apply(); this.on = on
        if (on) add("--- switched on")
    }
    fun clear() { lines.clear(); changes = ++count }

    /** Several in a row with the same [key] become one line, with the last text. On the main thread. */
    fun add(text: String, key: String = text) {
        if (!on) return
        val last = lines.lastOrNull()
        if (last?.key == key) { last.text = text; last.times++ } else lines += Line(key, System.currentTimeMillis(), text)
        while (lines.size > MOST) lines.removeFirst()
        changes = ++count
    }

    fun text(newestFirst: Boolean = false): String {
        val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT)
        return (if (newestFirst) lines.reversed() else lines).joinToString("\n") { "${time.format(Date(it.at))} ${it.text}${if (it.times > 1) " (x${it.times})" else ""}" }
    }

    fun copy(ctx: Context) {
        val about = "The Apps ${BuildConfig.VERSION_NAME}, ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (${Build.VERSION.SDK_INT}), ${Build.DISPLAY}"
        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Blur log", about + "\n" + text()))
    }

    /** The user sees that it is gone: note how everything stands, copy that, then try to bring it back. */
    fun gone(a: Activity) {
        add("### THE USER SAYS: BLUR IS GONE"); add("system: ${system(a)}"); add("picture: ${PictureBlur.state} ${PictureBlur.about}")
        val keeper = if (Build.VERSION.SDK_INT >= 31) BlurKeeper.of(a.window.decorView) else null
        add((if (Build.VERSION.SDK_INT >= 31) keeper?.describe() else null) ?: "no blur was ever made in this window")
        if (Build.VERSION.SDK_INT >= 31) keeper?.startOver("asked by the user")
        // with what became of it
        a.window.decorView.postDelayed({
            if (Build.VERSION.SDK_INT >= 31 && keeper != null) add("after that: ${keeper.describe()}")
            copy(a)
            Toast.makeText(a, "Log copied. Did the blur come back?", Toast.LENGTH_LONG).show()
        }, 700)
    }

    private fun system(ctx: Context): String {
        val p = ctx.getSystemService(PowerManager::class.java)
        return listOfNotNull(
            if (Build.VERSION.SDK_INT >= 31) "blur allowed ${ctx.getSystemService(android.view.WindowManager::class.java).isCrossWindowBlurEnabled}" else null,
            "battery saver ${p.isPowerSaveMode}", if (Build.VERSION.SDK_INT >= 29) "heat ${runCatching { p.currentThermalStatus }.getOrNull()} of 6" else null
        ).joinToString()
    }

    /** Things outside the app that could be the reason. Returns what stops it. */
    fun watch(ctx: Context): () -> Unit {
        add("system: ${system(ctx)}")
        val seen = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = add("phone: ${i.action?.substringAfterLast('.')}, ${system(c)}")
        }
        val what = IntentFilter().apply {
            listOf(Intent.ACTION_SCREEN_ON, Intent.ACTION_SCREEN_OFF, Intent.ACTION_USER_PRESENT, Intent.ACTION_POWER_CONNECTED, Intent.ACTION_POWER_DISCONNECTED, PowerManager.ACTION_POWER_SAVE_MODE_CHANGED).forEach(::addAction)
        }
        androidx.core.content.ContextCompat.registerReceiver(ctx, seen, what, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        if (Build.VERSION.SDK_INT < 29) return { ctx.unregisterReceiver(seen) }
        val p = ctx.getSystemService(PowerManager::class.java)
        val heat = PowerManager.OnThermalStatusChangedListener { add("phone: heat $it of 6") }
        // it throws if the phone refuses, and nothing here is worth a crash
        runCatching { p.addThermalStatusListener(ctx.mainExecutor, heat) }.onFailure { add("no news about heat: $it") }
        return { ctx.unregisterReceiver(seen); runCatching { p.removeThermalStatusListener(heat) } }
    }
}

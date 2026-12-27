package me.agramakov.theapps

import android.app.Activity
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Measures how long the frames of the home screen take, while the user wants that. Nothing is stored or sent. */
object Smoothness {
    enum class What(val title: String) { PAGES("Swiping pages"), DRAWER("Drawer moving") }

    /** Times in milliseconds. [late]: frames that missed their turn. */
    data class Result(val frames: Int = 0, val late: Int = 0, val app: Float = 0f, val gpu: Float = 0f, val slowest: Float = 0f) {
        /** One more frame: [app] and [gpu] become the new averages. */
        fun plus(app: Float, gpu: Float, all: Float, allowed: Float) = Result(
            frames + 1, late + if (all > allowed) 1 else 0,
            this.app + (app - this.app) / (frames + 1), this.gpu + (gpu - this.gpu) / (frames + 1), maxOf(slowest, all)
        )
        override fun toString() = if (frames == 0) "Nothing measured yet" else
            "$frames frames, ${Math.round(late * 100f / frames)}%% late\nApp %.1f ms, graphics %.1f ms, slowest %.0f ms".format(java.util.Locale.ROOT, app, gpu, slowest)
    }

    var on by mutableStateOf(false)
        private set
    val results = mutableStateMapOf<What, Result>()

    fun turn(on: Boolean) { this.on = on; if (on) results.clear() }

    private var thread: HandlerThread? = null
    private var listener: Window.OnFrameMetricsAvailableListener? = null

    /** [moving]: what is going on right now, if anything worth measuring. */
    fun watch(a: Activity, moving: () -> What?) {
        if (!on || listener != null) return
        val t = HandlerThread("smoothness").also { it.start(); thread = it }
        val main = Handler(a.mainLooper)
        @Suppress("DEPRECATION") val turn = 1000f / a.windowManager.defaultDisplay.refreshRate
        listener = Window.OnFrameMetricsAvailableListener { _, m, _ ->
            fun ms(id: Int) = m.getMetric(id) / 1_000_000f
            val app = ms(FrameMetrics.INPUT_HANDLING_DURATION) + ms(FrameMetrics.ANIMATION_DURATION) + ms(FrameMetrics.LAYOUT_MEASURE_DURATION) + ms(FrameMetrics.DRAW_DURATION)
            val gpu = if (android.os.Build.VERSION.SDK_INT >= 31) ms(FrameMetrics.GPU_DURATION) else ms(FrameMetrics.COMMAND_ISSUE_DURATION)
            val allowed = if (android.os.Build.VERSION.SDK_INT >= 31) ms(FrameMetrics.DEADLINE) else turn
            val all = ms(FrameMetrics.TOTAL_DURATION)
            main.post { note(moving(), app, gpu, all, allowed) }
        }.also { a.window.addOnFrameMetricsAvailableListener(it, Handler(t.looper)) }
    }

    fun note(what: What?, app: Float, gpu: Float, all: Float, allowed: Float) {
        if (what != null && on) results[what] = (results[what] ?: Result()).plus(app, gpu, all, allowed)
    }

    fun rest(a: Activity) {
        listener?.let { runCatching { a.window.removeOnFrameMetricsAvailableListener(it) } }; listener = null
        thread?.quitSafely(); thread = null
    }
}

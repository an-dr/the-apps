package com.quickdrawer.app.ui

import android.content.Context
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView

/** Which way the phone is turned while the screen is in landscape. */
enum class Turn {
    NONE,
    /** The top of the phone is on the left. */
    LEFT,
    /** The top of the phone is on the right. */
    RIGHT;

    /** Clockwise degrees something upright in portrait appears turned by. */
    val degrees: Float get() = when (this) { NONE -> 0f; LEFT -> -90f; RIGHT -> 90f }
}

internal fun turnFor(landscape: Boolean, rotation: Int): Turn = when {
    !landscape -> Turn.NONE
    rotation == Surface.ROTATION_90 -> Turn.LEFT
    rotation == Surface.ROTATION_270 -> Turn.RIGHT
    else -> Turn.NONE // a tablet that is landscape by nature
}

@Composable
internal fun rememberTurn(): Turn {
    val view = LocalView.current
    // going from one landscape straight to the other changes nothing but the display
    var changes by remember { mutableIntStateOf(0) }
    DisposableEffect(view) {
        val displays = view.context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(id: Int) = Unit
            override fun onDisplayRemoved(id: Int) = Unit
            override fun onDisplayChanged(id: Int) { changes++ }
        }
        displays.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose { displays.unregisterDisplayListener(listener) }
    }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    return remember(landscape, changes) { turnFor(landscape, view.display?.rotation ?: 0) }
}

/** Translates between the screen as it is and the same phone in portrait, where it measures [upright]. */
data class Held(val turn: Turn, val upright: Size) {
    fun now(p: Offset): Offset = when (turn) { Turn.RIGHT -> Offset(upright.height - p.y, p.x); Turn.LEFT -> Offset(p.y, upright.width - p.x); Turn.NONE -> p }
    fun portrait(p: Offset): Offset = when (turn) { Turn.RIGHT -> Offset(p.y, upright.height - p.x); Turn.LEFT -> Offset(upright.width - p.y, p.x); Turn.NONE -> p }
    fun now(r: Rect): Rect = around(now(r.topLeft), now(r.bottomRight))
    fun portrait(r: Rect): Rect = around(portrait(r.topLeft), portrait(r.bottomRight))
    /** Works both ways. */
    fun swap(s: Size): Size = if (turn == Turn.NONE) s else Size(s.height, s.width)

    private fun around(a: Offset, b: Offset) = Rect(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))
}

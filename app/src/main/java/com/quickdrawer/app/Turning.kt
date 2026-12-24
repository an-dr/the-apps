package com.quickdrawer.app

import android.content.Context
import android.provider.Settings
import android.view.OrientationEventListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs

/**
 * How the phone is held. The home screen itself never rotates, so everything on it keeps its place; what is on it
 * turns by [quarter] quarter turns to be upright: -1 when the phone was turned clockwise, 1 the other way.
 */
class Turning(private val ctx: Context) {
    var quarter by mutableIntStateOf(0)
        private set

    private val sensor = object : OrientationEventListener(ctx) {
        override fun onOrientationChanged(degrees: Int) = held(degrees)
    }

    /** [degrees] clockwise from upright, or negative while lying flat. */
    fun held(degrees: Int) {
        val new = quarterFor(degrees, quarter)
        if (new != quarter) quarter = if (allowed()) new else 0
    }

    private fun allowed() = Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1

    fun start() {
        if (!allowed()) quarter = 0
        if (sensor.canDetectOrientation()) sensor.enable()
    }

    fun stop() = sensor.disable()

    companion object {
        /** In between two directions, flat, or upside down it stays as it was. */
        internal fun quarterFor(degrees: Int, now: Int): Int = when {
            degrees < 0 -> now
            minOf(degrees, 360 - degrees) < 35 -> 0
            abs(degrees - 90) < 35 -> -1
            abs(degrees - 270) < 35 -> 1
            else -> now
        }
    }
}

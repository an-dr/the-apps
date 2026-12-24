package com.quickdrawer.app.ui

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.performTouchInput
import com.quickdrawer.app.ScreenTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A finger on a turned screen: its movement has to arrive turned as well. */
class TurnedTouchTest : ScreenTest() {
    private val seen = mutableListOf<Offset>()

    @Test fun movementsArriveTurned() {
        ui.setContent {
            TurnedArea(-1) {
                Box(Modifier.fillMaxSize().semantics { contentDescription = "area" }.pointerInput(Unit) {
                    awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { seen += it.position } }
                })
            }
        }
        settle()
        val decor = ui.activity.window.decorView; val upright = Upright(-1, Size(decor.width.toFloat(), decor.height.toFloat()))
        val path = (0..5).map { Offset(300f, 200f + it * 40f) } // straight down, for whoever holds the phone
        val at = SystemClock.uptimeMillis()
        path.forEachIndexed { i, p ->
            val s = upright.toScreen(p)
            val action = when (i) { 0 -> MotionEvent.ACTION_DOWN; path.lastIndex -> MotionEvent.ACTION_UP; else -> MotionEvent.ACTION_MOVE }
            ui.runOnUiThread { MotionEvent.obtain(at, at + i * 16L, action, s.x, s.y, 0).let { decor.dispatchTouchEvent(it); it.recycle() } }; settle(50)
        }
        val real = seen.toList(); seen.clear()
        icon("area").performTouchInput { down(Offset(300f, 200f)); for (i in 1..4) moveTo(Offset(300f, 200f + i * 40f), 16); up() }; settle()
        assertTrue("finger: $real\ninjected: $seen", real.isNotEmpty() && real.zip(path).all { (a, b) -> (a - b).getDistance() < 2f })
        assertEquals("injected", path.take(5), seen.take(5))
    }
}

package com.quickdrawer.app

import android.view.View
import android.view.View.MeasureSpec
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.core.graphics.Insets
import com.quickdrawer.app.ui.TurnedFrame
import com.quickdrawer.app.ui.Upright
import com.quickdrawer.app.ui.turned
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TurningTest {
    @Test fun followsTheSensorWithoutFlickering() {
        assertEquals(-1, Turning.quarterFor(90, 0)); assertEquals(1, Turning.quarterFor(270, 0)); assertEquals(0, Turning.quarterFor(350, 1))
        for (d in listOf(-1, 45, 180, 315)) for (q in -1..1) assertEquals(q, Turning.quarterFor(d, q))
    }

    @Test fun positionsGoThereAndBack() {
        for (q in -1..1) {
            val u = Upright(q, Size(400f, 900f)); val r = Rect(10f, 20f, 60f, 140f)
            assertEquals(r, u.toScreen(u.toContent(r))); assertEquals(Offset(7f, 9f), u.toContent(u.toScreen(Offset(7f, 9f))))
        }
        // turned clockwise, the top left of what you see is the bottom left of the screen
        assertEquals(Offset(0f, 900f), Upright(-1, Size(400f, 900f)).toScreen(Offset.Zero))
        assertEquals(Insets.of(0, 0, 30, 0), Insets.of(0, 30, 0, 0).turned(-1)); assertEquals(Insets.of(30, 0, 0, 0), Insets.of(0, 30, 0, 0).turned(1))
    }

    @Test fun framesSwapWidthAndHeight() {
        val f = TurnedFrame(Phone.ctx); val v = View(Phone.ctx); f.addView(v); f.turn(-1, animate = false)
        f.measure(MeasureSpec.makeMeasureSpec(400, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(900, MeasureSpec.EXACTLY)); f.layout(0, 0, 400, 900)
        assertEquals(listOf(900, 400), listOf(v.width, v.height)); assertEquals(listOf(-250, 250), listOf(v.left, v.top)); assertEquals(-90f, v.rotation)
    }
}

package com.quickdrawer.app

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.view.SurfaceControl
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Rect
import com.quickdrawer.app.ui.Frost
import kotlin.math.roundToInt

/** Where a closing app goes: [at] in window pixels, and what is there. */
class Landing(val at: Rect, val picture: Bitmap, /** What is behind a see-through fill. */ val blur: LandingBlur? = null)

/** The wallpaper blurred by [radius] pixels, [at] within the picture, with corners of [corner] pixels. */
class LandingBlur(val at: Rect, val corner: Float, val radius: Int)

/**
 * The icon on its way with a closing app. Android's gesture code fades the app's window out as it shrinks and, at the
 * same time, stretches this surface over the same rectangle, so the window turns into the icon. The real icon stays
 * hidden until it says that it is done.
 */
class ClosingIcon(private val activity: Activity, private val onLanded: () -> Unit) {
    private var view: SurfaceView? = null
    /** Below the picture on the same surface, so it goes wherever Android takes that. */
    private var blur: SurfaceControl? = null
    /** Counts them, as a late "done" may belong to the one before. */
    private var current = 0
    private val main = Handler(Looper.getMainLooper())
    private val tooLong = Runnable { finish() }

    fun start(question: GestureHome, landing: Landing) {
        // one that is still on its way makes room, but nothing has landed: the new icon has just been hidden
        main.removeCallbacks(tooLong)
        view?.let { (it.parent as? ViewGroup)?.removeView(it) }
        view = null
        dropBlur()
        val number = ++current
        val origin = IntArray(2).also { activity.window.decorView.getLocationOnScreen(it) }
        val onScreen = landing.at.translate(origin[0].toFloat(), origin[1].toFloat())
        val done = Message.obtain().apply { replyTo = Messenger(Handler(Looper.getMainLooper()) { if (current == number) finish(); true }) }
        // the place is needed at once; the surface follows as soon as it exists
        question.closeInto(onScreen, null, done)
        main.postDelayed(tooLong, 2500)
        if (Build.VERSION.SDK_INT < 29) return
        val v = SurfaceView(activity)
        v.setZOrderOnTop(true)
        v.holder.setFormat(PixelFormat.TRANSLUCENT)
        v.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(h: SurfaceHolder) = Unit
            override fun surfaceChanged(h: SurfaceHolder, format: Int, w: Int, height: Int) {
                val c = runCatching { h.lockHardwareCanvas() }.getOrNull() ?: return
                c.drawColor(0, PorterDuff.Mode.CLEAR)
                c.drawBitmap(landing.picture, null, android.graphics.Rect(0, 0, w, height), Paint(Paint.FILTER_BITMAP_FLAG))
                h.unlockCanvasAndPost(c)
                if (view === v && blur == null && Build.VERSION.SDK_INT >= 31) blur = landing.blur?.let { Frost.behind(v.surfaceControl, it) }
                if (view === v) question.closeInto(onScreen, v.surfaceControl, done)
            }
            override fun surfaceDestroyed(h: SurfaceHolder) = Unit
        })
        view = v
        activity.findViewById<ViewGroup>(android.R.id.content).addView(v, FrameLayout.LayoutParams(landing.at.width.roundToInt(), landing.at.height.roundToInt()).apply {
            leftMargin = landing.at.left.roundToInt(); topMargin = landing.at.top.roundToInt()
        })
    }

    private fun dropBlur() {
        val old = blur ?: return
        blur = null
        if (Build.VERSION.SDK_INT >= 29) runCatching { SurfaceControl.Transaction().use { it.reparent(old, null).apply() } }
        old.release()
    }

    /** Done, or the user touched the screen already. */
    fun finish() {
        main.removeCallbacks(tooLong)
        onLanded()
        val old = view ?: return
        view = null
        // It goes in the very frame that shows the real icon. With both there a see-through fill would be twice as
        // dark for a moment, with neither there would be a gap.
        if (Build.VERSION.SDK_INT >= 31) {
            Frost.refresh() // the blur at home takes over from the one that flew in
            Snapshot.sendApplyNotifications() // the home screen redraws in the next frame, not in one after it
            runCatching { old.rootSurfaceControl?.applyTransactionOnDraw(SurfaceControl.Transaction().setVisibility(old.surfaceControl, false)) }
            activity.window.decorView.invalidate()
        }
        val number = current
        main.postDelayed({ (old.parent as? ViewGroup)?.removeView(old); if (current == number) dropBlur() }, 80)
    }
}

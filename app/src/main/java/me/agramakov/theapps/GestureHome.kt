package me.agramakov.theapps

import android.content.ComponentName
import android.content.Intent
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.os.Message
import android.os.UserHandle
import android.view.SurfaceControl
import androidx.compose.ui.geometry.Rect

/**
 * Swiping home from an app: Android's own gesture code shrinks the app's window and asks the home app, inside the
 * "home" intent, where the app's icon is ("gesture_nav_contract_v1", since Android 11). Without an answer the
 * window just goes to the middle of the screen. Phones may leave this out; then there is nothing to answer.
 */
class GestureHome private constructor(val app: ComponentName, val user: UserHandle, private val question: Message) {
    /** [icon] is in screen pixels, [surface] what to show there; [done] is sent back when the window has landed. */
    fun closeInto(icon: Rect, surface: SurfaceControl?, done: Message) {
        val answer = Message.obtain().apply {
            copyFrom(question)
            data = Bundle().apply {
                putParcelable("gesture_nav_contract_icon_position", RectF(icon.left, icon.top, icon.right, icon.bottom))
                if (Build.VERSION.SDK_INT >= 29) putParcelable("gesture_nav_contract_surface_control", surface)
                putParcelable("gesture_nav_contract_finish_callback", done)
            }
        }
        runCatching { question.replyTo.send(answer) }
    }

    companion object {
        private const val CONTRACT = "gesture_nav_contract_v1"

        @Suppress("DEPRECATION")
        fun from(intent: Intent): GestureHome? = runCatching {
            val b = intent.getBundleExtra(CONTRACT) ?: return null
            intent.removeExtra(CONTRACT)
            GestureHome(
                b.getParcelable(Intent.EXTRA_COMPONENT_NAME)!!, b.getParcelable(Intent.EXTRA_USER)!!,
                b.getParcelable<Message>("android.intent.extra.REMOTE_CALLBACK")!!.also { it.replyTo!! }
            )
        }.getOrNull()
    }
}

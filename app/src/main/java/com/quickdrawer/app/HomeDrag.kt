package com.quickdrawer.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.quickdrawer.app.data.HomeStore

/**
 * An app being dragged out of the drawer onto the home screen underneath. The finger stays with the drawer's
 * window, so the drawer turns invisible and reports the movement here; the home screen draws and drops the app.
 */
object HomeDrag {
    enum class Phase { MOVING, DROPPED, CANCELLED }
    data class State(val appKey: String, val at: Offset, val phase: Phase = Phase.MOVING)

    var state by mutableStateOf<State?>(null)

    /** Only while the home screen is really behind the drawer, not when the drawer covers another app. */
    val possible: Boolean get() = HomeActivity.visible && !HomeStore.layout.locked

    fun move(at: Offset) { state = state?.copy(at = at) }
    fun end(phase: Phase) { state = state?.copy(phase = phase) }
}

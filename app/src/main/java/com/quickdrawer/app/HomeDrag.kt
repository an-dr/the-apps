package com.quickdrawer.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.quickdrawer.app.data.HomeStore

/**
 * An app or folder being dragged out of the drawer onto the home screen underneath. The finger stays with the drawer's
 * window, so the drawer turns invisible and reports the movement here; the home screen draws and drops the app.
 */
object HomeDrag {
    enum class Phase { MOVING, DROPPED, CANCELLED }
    /** Either [appKey] or, for a folder, its name and apps. */
    data class State(
        val appKey: String, val at: Offset, val phase: Phase = Phase.MOVING,
        val folderName: String = "", val folderApps: List<String> = emptyList()
    )

    var state by mutableStateOf<State?>(null)

    /** Only while the home screen is really behind the drawer, not when the drawer covers another app. */
    val possible: Boolean get() = HomeActivity.visible && !HomeStore.layout.locked

    /** From the drawer's coordinates to the home screen's: the drawer may be turned. */
    var toHome: (Offset) -> Offset = { it }

    fun begin(s: State) { state = s.copy(at = toHome(s.at)) }
    fun move(at: Offset) { state = state?.copy(at = toHome(at)) }
    fun end(phase: Phase) { state = state?.copy(phase = phase) }
}

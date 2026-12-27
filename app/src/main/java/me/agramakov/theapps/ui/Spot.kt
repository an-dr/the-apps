package me.agramakov.theapps.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot

/**
 * Where something is, worked out when somebody asks. Being told of every change instead (onGloballyPositioned) is work
 * for each icon in each frame while a page or the whole drawer moves, although only the next touch wants to know.
 */
class Spot {
    private var at: LayoutCoordinates? = null
    private var lastInRoot: Rect? = null
    private var lastInWindow: Rect? = null
    private val now get() = at?.takeIf { it.isAttached }

    internal fun put(c: LayoutCoordinates) { at = c }
    /** The last known one for something that is gone. */
    val inRoot: Rect? get() = now?.boundsInRoot()?.also { lastInRoot = it } ?: lastInRoot
    val inWindow: Rect? get() = now?.boundsInWindow()?.also { lastInWindow = it } ?: lastInWindow
    val origin: Offset get() = now?.positionInRoot() ?: Offset.Zero
    fun toRoot(p: Offset): Offset = now?.localToRoot(p) ?: p
    fun holds(p: Offset) = inRoot?.contains(p) == true
}

internal fun Modifier.spot(s: Spot): Modifier = onPlaced(s::put)

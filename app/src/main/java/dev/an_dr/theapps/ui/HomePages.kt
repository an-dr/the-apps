package dev.an_dr.theapps.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

/**
 * A spring for something that goes from 0 to 1 while a whole screen moves. An ordinary one counts as arrived when 1% is
 * left and jumps the rest: that is 10 to 20 pixels of a screen, plain to see.
 */
internal fun restingSpring(dampingRatio: Float, stiffness: Float) = spring(dampingRatio, stiffness, visibilityThreshold = 0.0003f)

/**
 * Which page of the home screen is shown and how far the next one has been pulled in. Compose's own pager measures and
 * composes something in every frame of a swipe; the home screen places its pages itself and needs only this number.
 */
class HomePages(start: Int, private val count: () -> Int) {
    /** In pages: 1.25 is a quarter of the way from the second to the third. */
    var position by mutableFloatStateOf(start.toFloat())
        private set
    /** Tells its readers only when it is another one. */
    val currentPage by derivedStateOf { position.roundToInt() }
    val currentPageOffsetFraction get() = position - position.roundToInt()
    var isScrollInProgress by mutableStateOf(false)
        private set
    private val mutex = MutatorMutex()
    private val last get() = (count() - 1).coerceAtLeast(0).toFloat()

    /** Follows the finger by [pages]; stops at the first and the last one. */
    fun drag(pages: Float) { position = (position + pages).coerceIn(0f, last) }

    /** [velocity] in pages per second: the page goes on as fast as the finger let it go, but never past its place. */
    suspend fun animateScrollToPage(page: Int, velocity: Float = 0f, stiffness: Float = 400f) = mutex.mutate {
        val to = page.toFloat().coerceIn(0f, last)
        if (position == to) return@mutate
        isScrollInProgress = true
        val most = kotlin.math.sqrt(stiffness) * kotlin.math.abs(to - position) // faster, this spring would overshoot
        try { animate(position, to, velocity.coerceIn(-most, most), restingSpring(1f, stiffness)) { v, _ -> position = v.coerceIn(0f, last) } } finally { isScrollInProgress = false }
        position = to
    }

    /** The finger is down again: whatever is still moving stops here. */
    suspend fun stop() = mutex.mutate(androidx.compose.foundation.MutatePriority.UserInput) {}

    /** Pages came or went before this one: it is still the same, with another number. */
    fun shift(by: Int) { position = (position + by).coerceAtLeast(0f) }

    /** The last page may be gone. */
    fun fit() { if (position > last) position = last }

    companion object {
        fun saver(count: () -> Int) = Saver<HomePages, Int>({ it.currentPage }, { HomePages(it, count) })
    }
}

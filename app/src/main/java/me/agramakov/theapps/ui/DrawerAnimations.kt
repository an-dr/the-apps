package me.agramakov.theapps.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import me.agramakov.theapps.data.OpenAnimation

// Only none and fade are offered: anything richer is hidden behind the system's own app-launch animation.
// Every other value comes from an old config and means "animated".

fun drawerEnter(animation: OpenAnimation, ms: Int): EnterTransition =
    if (animation == OpenAnimation.NONE) EnterTransition.None else fadeIn(tween(ms, easing = LinearOutSlowInEasing))

/** Slides down off the screen, mirroring the system's slide-in on open. */
fun drawerExit(animation: OpenAnimation, ms: Int): ExitTransition {
    if (animation == OpenAnimation.NONE) return ExitTransition.None
    val t = maxOf(ms, 220)
    return slideOutVertically(tween(t, easing = FastOutLinearInEasing)) { it } + fadeOut(tween(t, delayMillis = t / 2))
}

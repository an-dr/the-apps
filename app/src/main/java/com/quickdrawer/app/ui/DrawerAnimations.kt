package com.quickdrawer.app.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import com.quickdrawer.app.data.OpenAnimation
import com.quickdrawer.app.data.TabPosition

/** SLIDE comes in from the side the tabs are on, so it follows the layout. */
fun drawerEnter(anim: OpenAnimation, ms: Int, pos: TabPosition): EnterTransition {
    val fade = fadeIn(tween(ms, easing = LinearOutSlowInEasing))
    return when (anim) {
        OpenAnimation.NONE -> EnterTransition.None
        OpenAnimation.FADE -> fade
        OpenAnimation.SCALE -> fade + scaleIn(tween(ms, easing = LinearOutSlowInEasing), initialScale = 0.9f)
        OpenAnimation.POP -> fade + scaleIn(
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 2_000_000f / (ms * ms).coerceAtLeast(1)),
            initialScale = 0.75f
        )
        OpenAnimation.SLIDE -> fade + when (pos) {
            TabPosition.LEFT -> slideInHorizontally(tween(ms, easing = LinearOutSlowInEasing)) { -it / 3 }
            TabPosition.RIGHT -> slideInHorizontally(tween(ms, easing = LinearOutSlowInEasing)) { it / 3 }
            TabPosition.TOP -> slideInVertically(tween(ms, easing = LinearOutSlowInEasing)) { -it / 3 }
            TabPosition.BOTTOM -> slideInVertically(tween(ms, easing = LinearOutSlowInEasing)) { it / 3 }
        }
    }
}

fun drawerExit(anim: OpenAnimation, ms: Int, pos: TabPosition): ExitTransition {
    val t = (ms * 0.8f).toInt()
    val fade = fadeOut(tween(t, easing = FastOutLinearInEasing))
    return when (anim) {
        OpenAnimation.NONE -> ExitTransition.None
        OpenAnimation.FADE -> fade
        OpenAnimation.SCALE, OpenAnimation.POP -> fade + scaleOut(tween(t, easing = FastOutLinearInEasing), targetScale = 0.92f)
        OpenAnimation.SLIDE -> fade + when (pos) {
            TabPosition.LEFT -> slideOutHorizontally(tween(t)) { -it / 3 }
            TabPosition.RIGHT -> slideOutHorizontally(tween(t)) { it / 3 }
            TabPosition.TOP -> slideOutVertically(tween(t)) { -it / 3 }
            TabPosition.BOTTOM -> slideOutVertically(tween(t)) { it / 3 }
        }
    }
}

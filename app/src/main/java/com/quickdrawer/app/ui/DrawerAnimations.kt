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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.Alignment

import com.quickdrawer.app.data.TabPosition

/** SLIDE comes in from the side the tabs are on, so it follows the layout. */
/** Only None and Fade are offered: anything richer is hidden behind the system's own app-launch animation. */
fun effectiveAnimation(anim: OpenAnimation) = if (anim == OpenAnimation.NONE) OpenAnimation.NONE else OpenAnimation.FADE

fun drawerEnter(animIn: OpenAnimation, ms: Int, pos: TabPosition): EnterTransition {
    val anim = effectiveAnimation(animIn)
    val fade = fadeIn(tween(ms, easing = LinearOutSlowInEasing))
    return when (anim) {
        OpenAnimation.NONE -> EnterTransition.None
        OpenAnimation.FADE -> fade
        OpenAnimation.SCALE -> fade + scaleIn(tween(ms, easing = LinearOutSlowInEasing), initialScale = 0.9f)
        OpenAnimation.POP -> fade + scaleIn(
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 2_000_000f / (ms * ms).coerceAtLeast(1)),
            initialScale = 0.75f
        )
        OpenAnimation.RISE -> fade + slideInVertically(spring(dampingRatio = 0.85f, stiffness = stiff(ms))) { it }
        OpenAnimation.DROP -> fade + slideInVertically(spring(dampingRatio = 0.75f, stiffness = stiff(ms))) { -it }
        OpenAnimation.ZOOM -> fadeIn(tween(ms / 2)) + scaleIn(spring(dampingRatio = 0.55f, stiffness = stiff(ms)), initialScale = 0.4f)
        OpenAnimation.REVEAL -> fadeIn(tween(ms / 3)) // circle clip is driven by the transition in DrawerScreen
        OpenAnimation.UNFOLD -> fade + expandVertically(tween(ms, easing = LinearOutSlowInEasing), expandFrom = Alignment.CenterVertically)
        OpenAnimation.SLIDE -> fade + when (pos) {
            TabPosition.LEFT -> slideInHorizontally(tween(ms, easing = LinearOutSlowInEasing)) { -it / 3 }
            TabPosition.RIGHT -> slideInHorizontally(tween(ms, easing = LinearOutSlowInEasing)) { it / 3 }
            TabPosition.TOP -> slideInVertically(tween(ms, easing = LinearOutSlowInEasing)) { -it / 3 }
            TabPosition.BOTTOM -> slideInVertically(tween(ms, easing = LinearOutSlowInEasing)) { it / 3 }
        }
    }
}

fun drawerExit(animIn: OpenAnimation, ms: Int, pos: TabPosition): ExitTransition {
    val anim = effectiveAnimation(animIn)
    val t = (ms * 0.8f).toInt()
    val fade = fadeOut(tween(t, easing = FastOutLinearInEasing))
    return when (anim) {
        OpenAnimation.NONE -> ExitTransition.None
        // leave by sliding down off the screen, mirroring the system's slide-in on open
        OpenAnimation.FADE -> slideOutVertically(tween(maxOf(ms, 220), easing = FastOutLinearInEasing)) { it } +
            fadeOut(tween(maxOf(ms, 220), delayMillis = maxOf(ms, 220) / 2))
        OpenAnimation.SCALE, OpenAnimation.POP -> fade + scaleOut(tween(t, easing = FastOutLinearInEasing), targetScale = 0.92f)
        OpenAnimation.RISE -> fade + slideOutVertically(tween(t, easing = FastOutLinearInEasing)) { it }
        OpenAnimation.DROP -> fade + slideOutVertically(tween(t, easing = FastOutLinearInEasing)) { -it }
        OpenAnimation.ZOOM -> fade + scaleOut(tween(t, easing = FastOutLinearInEasing), targetScale = 0.5f)
        OpenAnimation.REVEAL -> fadeOut(tween(t, delayMillis = t / 2))
        OpenAnimation.UNFOLD -> fade + shrinkVertically(tween(t, easing = FastOutLinearInEasing), shrinkTowards = Alignment.CenterVertically)
        OpenAnimation.SLIDE -> fade + when (pos) {
            TabPosition.LEFT -> slideOutHorizontally(tween(t)) { -it / 3 }
            TabPosition.RIGHT -> slideOutHorizontally(tween(t)) { it / 3 }
            TabPosition.TOP -> slideOutVertically(tween(t)) { -it / 3 }
            TabPosition.BOTTOM -> slideOutVertically(tween(t)) { it / 3 }
        }
    }
}

private fun stiff(ms: Int): Float = (2_000_000f / (ms * ms).coerceAtLeast(1)).coerceIn(100f, 3000f)

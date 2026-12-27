package me.agramakov.theapps.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val TopLetters = "qwertyuiop"
private const val Digits = "1234567890"

/** The drawer's own keyboard for app search: appears instantly, letters and digits only. */
@Composable
fun SearchKeyboard(
    enterLabel: String,
    enterEnabled: Boolean,
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onSystemKeyboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    var digits by remember { mutableStateOf(false) }
    val rowH = if (LocalConfiguration.current.screenHeightDp < 480) 34.dp else 48.dp

    @Composable
    fun RowScope.letters(keys: String) = keys.forEach { c ->
        Key(c.toString(), weight = 1f, onPress = { onKey(c) }) {
            Text(c.toString(), color = TextPrimary, fontSize = 20.sp)
        }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        KeyRow(rowH) { letters(if (digits) Digits else TopLetters) }
        KeyRow(rowH) {
            Spacer(Modifier.weight(0.5f))
            letters("asdfghjkl")
            Spacer(Modifier.weight(0.5f))
        }
        KeyRow(rowH) {
            Key(if (digits) "Letters" else "Digits", weight = 1.5f, background = Color.Transparent, onPress = { digits = !digits }) {
                Text(if (digits) "abc" else "123", color = TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
            letters("zxcvbnm")
            Key("Backspace", weight = 1.5f, background = Color.Transparent, repeat = true, onPress = onBackspace) {
                Icon(Icons.Rounded.Backspace, null, tint = TextSecondary, modifier = Modifier.size(22.dp))
            }
        }
        KeyRow(rowH) {
            Key("Use system keyboard", weight = 1.5f, background = Color.Transparent, onRelease = true, onPress = onSystemKeyboard) {
                Icon(Icons.Rounded.Keyboard, null, tint = TextSecondary, modifier = Modifier.size(22.dp))
            }
            Key("Space", weight = 5.5f, onPress = { onKey(' ') }) {}
            Key(
                enterLabel, weight = 3f, onRelease = true,
                background = if (enterEnabled) Accent else SearchBg,
                onPress = { if (enterEnabled) onEnter() }
            ) {
                val onAccent = if (Accent.luminance() > 0.35f) Color.Black else Color.White
                Text(enterLabel, color = if (enterEnabled) onAccent else TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun KeyRow(height: androidx.compose.ui.unit.Dp, content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(5.dp), content = content)

/**
 * Types on touch-down, like a real keyboard, so quick overlapping taps are never lost.
 * [onRelease] keys (the ones that leave the screen) wait for the finger to lift, so sliding off cancels.
 */
@Composable
private fun RowScope.Key(
    label: String,
    weight: Float,
    background: Color = SearchBg,
    repeat: Boolean = false,
    onRelease: Boolean = false,
    onPress: () -> Unit,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    val action by rememberUpdatedState(onPress)
    var pressed by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .background(if (pressed) TextPrimary.copy(alpha = 0.18f) else Color.Transparent)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = label
                onClick { action(); true }
            }
            .pointerInput(repeat, onRelease) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    pressed = true
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    if (!onRelease) action()
                    if (repeat) {
                        var wait = 400L
                        while (withTimeoutOrNull(wait) { waitForUpOrCancellation(); true } == null) {
                            action()
                            wait = 55L
                        }
                    } else {
                        val up = waitForUpOrCancellation()
                        if (onRelease && up != null) action()
                    }
                    pressed = false
                }
            }
    ) { content() }
}

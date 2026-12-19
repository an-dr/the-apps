package com.quickdrawer.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** Live theme; reading these in composables recomposes when they change. Derived shades follow the panel color. */
object DrawerColors {
    var accent by mutableStateOf(Color(0xFF7AA2F7))
    var panel by mutableStateOf(Color(0xFF161922))
}

val PanelSwatches: List<Long> = listOf(
    0xFF161922, // navy (default)
    0xFF000000, // AMOLED black
    0xFF1E1E1E, // graphite
    0xFF1E1628, // plum
    0xFF14201B, // forest
    0xFF2A1A16, // espresso
    0xFFF3F4F8, // light
)

private val isLight: Boolean get() = DrawerColors.panel.luminance() > 0.5f

internal val Accent: Color get() = DrawerColors.accent
internal val CardBg: Color get() = DrawerColors.panel
internal val RailBg: Color get() = if (isLight) lerp(DrawerColors.panel, Color.Black, 0.05f) else lerp(DrawerColors.panel, Color.Black, 0.3f)
internal val SearchBg: Color get() = if (isLight) lerp(DrawerColors.panel, Color.Black, 0.07f) else lerp(DrawerColors.panel, Color.White, 0.07f)
internal val DialogBg: Color get() = if (isLight) Color(0xFFFFFFFF) else lerp(DrawerColors.panel, Color.White, 0.05f)
internal val TextPrimary: Color get() = if (isLight) Color(0xFF1A1D26) else Color(0xFFE6EAF5)
internal val TextSecondary: Color get() = if (isLight) Color(0xFF5A6275) else Color(0xFF9AA3B8)

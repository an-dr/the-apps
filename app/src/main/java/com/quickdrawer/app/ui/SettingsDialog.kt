package com.quickdrawer.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.BackgroundMode
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.TabPosition
import kotlin.math.roundToInt

@Composable
fun SettingsDialog(
    config: DrawerConfig,
    blurSupported: Boolean,
    onConfigChange: (DrawerConfig) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1D2230),
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("Settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SectionTitle("Tabs position")
                ChipRow(
                    options = TabPosition.entries,
                    selected = config.tabPosition,
                    label = { it.name.lowercase().replaceFirstChar(Char::uppercase) },
                    onSelect = { onConfigChange(config.copy(tabPosition = it)) }
                )

                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Slide to select", color = TextPrimary, fontSize = 14.sp)
                        Text("Touch the tabs and slide your finger to switch", fontSize = 11.sp)
                    }
                    Switch(
                        checked = config.slideToSelect,
                        onCheckedChange = { onConfigChange(config.copy(slideToSelect = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = Accent)
                    )
                }

                Spacer(Modifier.height(14.dp))
                SectionTitle("Background")
                ChipRow(
                    options = BackgroundMode.entries,
                    selected = config.background,
                    label = { it.name.lowercase().replaceFirstChar(Char::uppercase) },
                    enabled = { it != BackgroundMode.BLUR || blurSupported },
                    onSelect = { onConfigChange(config.copy(background = it)) }
                )
                if (!blurSupported) {
                    Text(
                        "Blur needs Android 12+ with blur enabled (off in battery saver or if disabled in developer options).",
                        fontSize = 11.sp
                    )
                }

                if (config.background == BackgroundMode.BLUR) {
                    LabeledSlider(
                        label = "Blur strength",
                        valueText = "${config.blurRadius}",
                        value = config.blurRadius.toFloat(),
                        range = 5f..150f,
                        onChange = { onConfigChange(config.copy(blurRadius = it.roundToInt())) }
                    )
                }
                if (config.background != BackgroundMode.NONE) {
                    LabeledSlider(
                        label = "Dim",
                        valueText = "${(config.dimAmount * 100).roundToInt()}%",
                        value = config.dimAmount,
                        range = 0f..0.9f,
                        onChange = { onConfigChange(config.copy(dimAmount = it)) }
                    )
                }
                LabeledSlider(
                    label = "Panel opacity",
                    valueText = "${(config.panelOpacity * 100).roundToInt()}%",
                    value = config.panelOpacity,
                    range = 0.3f..1f,
                    onChange = { onConfigChange(config.copy(panelOpacity = it)) }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = Accent) }
        }
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun <T> ChipRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    enabled: (T) -> Boolean = { true },
    onSelect: (T) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { opt ->
            FilterChip(
                selected = opt == selected,
                enabled = enabled(opt),
                onClick = { onSelect(opt) },
                label = { Text(label(opt), fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Accent.copy(alpha = 0.25f),
                    selectedLabelColor = TextPrimary,
                    labelColor = TextSecondary
                )
            )
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(valueText, fontSize = 12.sp)
    }
    Slider(
        value = value,
        onValueChange = onChange,
        valueRange = range,
        colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent)
    )
}

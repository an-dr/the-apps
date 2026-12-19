package com.quickdrawer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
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
import com.quickdrawer.app.data.IconFilter
import com.quickdrawer.app.data.IconShape
import com.quickdrawer.app.data.OpenAnimation
import com.quickdrawer.app.data.SortMode
import com.quickdrawer.app.data.TabPosition
import kotlin.math.roundToInt

@Composable
fun SettingsDialog(
    config: DrawerConfig,
    blurSupported: Boolean,
    appVersion: String,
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
                    label = { prettyEnum(it) },
                    onSelect = { onConfigChange(config.copy(tabPosition = it)) }
                )

                ToggleRow("Slide to select", "Touch the tabs and slide your finger to switch", config.slideToSelect) {
                    onConfigChange(config.copy(slideToSelect = it))
                }

                ToggleRow("Show group names", "Off: tabs show icons only", config.showGroupNames) {
                    onConfigChange(config.copy(showGroupNames = it))
                }

                Spacer(Modifier.height(14.dp))
                SectionTitle("Grouping & order")
                ToggleRow("Auto-group by app type", "Off: apps stay in Ungrouped until you move them", config.autoGroup) {
                    onConfigChange(config.copy(autoGroup = it))
                }
                Spacer(Modifier.height(8.dp))
                Text("Sort apps", color = TextPrimary, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                ChipRow(
                    options = SortMode.entries,
                    selected = config.sortMode,
                    label = { if (it == SortMode.NAME) "A–Z" else "Manual (drag)" },
                    onSelect = { onConfigChange(config.copy(sortMode = it)) }
                )
                Text("Long-press an icon and drag: onto a tab to move it there, between icons to reorder (Manual).", fontSize = 11.sp)

                Spacer(Modifier.height(14.dp))
                SectionTitle("App icons")
                ChipRow(
                    options = IconFilter.entries,
                    selected = config.iconFilter,
                    label = { prettyEnum(it) },
                    onSelect = { onConfigChange(config.copy(iconFilter = it)) }
                )
                if (config.iconFilter == IconFilter.TINTED) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TintSwatches.forEach { c ->
                            Box(
                                Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(c))
                                    .border(
                                        width = if (c == config.iconTint) 2.dp else 0.dp,
                                        color = TextPrimary,
                                        shape = CircleShape
                                    )
                                    .clickable { onConfigChange(config.copy(iconTint = c)) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Shape", color = TextPrimary, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                ChipRow(
                    options = IconShape.entries,
                    selected = config.iconShape,
                    label = { prettyEnum(it) },
                    onSelect = { onConfigChange(config.copy(iconShape = it)) }
                )
                ToggleRow("Show app names", null, config.showAppNames) {
                    onConfigChange(config.copy(showAppNames = it))
                }

                Spacer(Modifier.height(14.dp))
                SectionTitle("Open animation")
                ChipRow(
                    options = OpenAnimation.entries,
                    selected = config.animation,
                    label = { prettyEnum(it) },
                    onSelect = { onConfigChange(config.copy(animation = it)) }
                )
                if (config.animation != OpenAnimation.NONE) {
                    LabeledSlider(
                        label = "Duration",
                        valueText = "${config.animationMs} ms",
                        value = config.animationMs.toFloat(),
                        range = 80f..600f,
                        onChange = { onConfigChange(config.copy(animationMs = (it / 10).roundToInt() * 10)) }
                    )
                }

                ToggleRow("In-app animations", "Group switching, icon press and app launch", config.inAppAnimations) {
                    onConfigChange(config.copy(inAppAnimations = it))
                }

                Spacer(Modifier.height(14.dp))
                SectionTitle("Background")
                ChipRow(
                    options = BackgroundMode.entries,
                    selected = config.background,
                    label = { prettyEnum(it) },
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
        },
        dismissButton = {
            Text("v$appVersion", fontSize = 11.sp, color = TextSecondary)
        }
    )
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp)
            if (subtitle != null) Text(subtitle, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Accent)
        )
    }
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
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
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

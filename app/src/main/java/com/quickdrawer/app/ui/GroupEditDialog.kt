package com.quickdrawer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.CategoryDef

/**
 * Create (existing == null) or edit a group. Name may be left empty: the tab then shows only its icon.
 * [onDelete] is null for built-in groups.
 */
@Composable
fun GroupEditDialog(
    existing: CategoryDef?,
    onDismiss: () -> Unit,
    onSave: (name: String, iconKey: String, color: Long?) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var selectedIcon by remember { mutableStateOf(existing?.iconKey ?: "folder") }
    var color by remember { mutableStateOf(existing?.color) }
    var iconQuery by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogBg,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text(if (existing == null) "New Group" else "Edit Group") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("Colour:", fontSize = 12.sp, color = TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    // "Theme" = no custom colour
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(SearchBg)
                            .border(if (color == null) 2.dp else 1.dp, if (color == null) TextPrimary else TextSecondary.copy(alpha = 0.3f), CircleShape)
                            .clickable { color = null }
                    ) { Text("A", color = TextSecondary, fontSize = 11.sp) }
                    GroupColors.forEach { c ->
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(if (color == c) 2.dp else 0.dp, TextPrimary, CircleShape)
                                .clickable { color = c }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = iconQuery,
                    onValueChange = { iconQuery = it },
                    placeholder = { Text("Find icon (e.g. music, bank, car)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                val iconTint = color?.let { Color(it) } ?: Accent
                val keys = SelectableIconKeys.filter { iconQuery.isBlank() || it.contains(iconQuery.trim().lowercase()) }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(40.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(220.dp)
                ) {
                    items(keys) { key ->
                        val isSelected = key == selectedIcon
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) iconTint.copy(alpha = 0.25f) else SearchBg)
                                .clickable { selectedIcon = key }
                        ) {
                            Icon(
                                iconForKey(key),
                                contentDescription = key,
                                tint = if (isSelected) iconTint else (color?.let { Color(it).copy(alpha = 0.8f) } ?: TextSecondary),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                if (onDelete != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { if (confirmDelete) onDelete() else confirmDelete = true }
                            .background(if (confirmDelete) Color(0x33F7768E) else Color.Transparent)
                            .height(40.dp)
                    ) {
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Rounded.Delete, null, tint = Color(0xFFF7768E), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (confirmDelete) "Tap again to delete (its apps become ungrouped)" else "Delete group",
                            color = Color(0xFFF7768E),
                            fontSize = 13.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim(), selectedIcon, color) }) {
                Text(if (existing == null) "Create" else "Save", color = Accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

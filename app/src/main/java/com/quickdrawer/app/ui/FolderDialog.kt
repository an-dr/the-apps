package com.quickdrawer.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.AppEntry

/** Open folder: rename, launch apps, long-press an app to take it out, or ungroup everything. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderDialog(
    folder: FolderItem,
    iconFor: (AppEntry) -> ImageBitmap,
    iconFilter: ColorFilter?,
    iconShape: Shape,
    onLaunch: (AppEntry) -> Unit,
    onRemoveApp: (AppEntry) -> Unit,
    onRename: (String) -> Unit,
    onUngroup: () -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(folder.folder.id) { mutableStateOf(folder.folder.name) }
    val close = {
        if (name.trim() != folder.folder.name) onRename(name.trim())
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = close,
        containerColor = DialogBg,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("Folder name") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Column {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(68.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.heightIn(max = 320.dp)
                ) {
                    items(folder.apps, key = { it.key() }) { app ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = { onLaunch(app) },
                                    onLongClick = { onRemoveApp(app) }
                                )
                                .padding(6.dp)
                        ) {
                            Image(
                                bitmap = iconFor(app),
                                contentDescription = app.label,
                                colorFilter = iconFilter,
                                modifier = Modifier.size(44.dp).clip(iconShape)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                app.label, color = TextPrimary, fontSize = 11.sp, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Long-press an app to take it out of the folder.", fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Done", color = Accent) } },
        dismissButton = { TextButton(onClick = onUngroup) { Text("Ungroup", color = TextSecondary) } }
    )
}

package com.quickdrawer.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.AppEntry

/**
 * Android-style open folder: dimmed backdrop, a rounded card with the name on top (tap to rename)
 * and the apps in a grid. Tap outside or Back to close. Long-press an app to take it out.
 */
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
    BackHandler(onBack = close)

    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 600f)) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f * appear.value))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = close)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .graphicsLayer {
                    val s = 0.85f + 0.15f * appear.value
                    scaleX = s; scaleY = s; alpha = appear.value
                }
                .fillMaxWidth(0.86f)
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(SearchBg)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            Box(Modifier.fillMaxWidth()) {
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = TextPrimary, fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(Accent),
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 44.dp).fillMaxWidth()
                )
                IconButton(onClick = onUngroup, modifier = Modifier.align(Alignment.CenterEnd).size(36.dp)) {
                    Icon(Icons.Rounded.FolderOff, contentDescription = "Ungroup folder", tint = TextSecondary, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (folder.apps.size <= 4) folder.apps.size.coerceAtLeast(2) else 4),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 380.dp)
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
                            modifier = Modifier.size(48.dp).clip(iconShape)
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            app.label, color = TextPrimary, fontSize = 11.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

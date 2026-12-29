package dev.an_dr.theapps.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.an_dr.theapps.data.AppEntry
import dev.an_dr.theapps.data.DrawerConfig

/**
 * The apps of the unlocked private space, over the whole drawer. [apps]: null while they are loading.
 * Title, buttons and icons are where the drawer has them, so that nothing jumps.
 */
@Composable
fun PrivateScreen(
    apps: List<AppEntry>?,
    config: DrawerConfig,
    iconFor: (AppEntry) -> ImageBitmap,
    iconFilter: ColorFilter? = null,
    onLaunch: (AppEntry, Rect?) -> Unit,
    onMenu: (AppEntry, Rect?) -> Unit,
    onStore: () -> Unit,
    onLock: () -> Unit,
    onClose: () -> Unit
) {
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    Column(
        Modifier
            .fillMaxSize()
            // keep touches away from the drawer underneath
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = {})
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(
                "Private space", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 6.dp)
            )
            Bar(Icons.Rounded.Lock, "Lock the private space", onLock)
            Bar(Icons.Rounded.Shop, "Install private apps", onStore)
            Bar(Icons.Rounded.Close, "Close private space", onClose)
        }
        Spacer(Modifier.height(10.dp))
        if (apps?.isEmpty() == true) Text(
            "No private apps yet. The store button above installs them here, separate from your other apps.",
            color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )
        Box(Modifier.weight(1f).then(if (config.appsCard && !apps.isNullOrEmpty()) Modifier.appsCard() else Modifier)) {
            AppGrid(
                items = remember(apps) { apps.orEmpty().map(::AppItem) },
                showNames = config.showAppNames, anim = config.inAppAnimations, reorderEnabled = false, drag = remember { DragState() },
                iconFor = iconFor, iconFilter = iconFilter, iconShape = RectangleShape, folderLook = folderLookFor(config),
                iconSize = config.iconSize.dp, labelSize = config.labelSize, labelLines = config.labelLines, rowSpacing = config.rowSpacing.dp,
                columns = if (landscape) config.columnsLandscape else config.columnsPortrait,
                onLaunch = onLaunch, onMenu = { item, at -> if (item is AppItem) onMenu(item.app, at) },
                // nothing can be moved here, least of all out of here
                onOpenFolder = { _, _ -> }, onReorder = {}, onDropOnTab = { _, _ -> }, onMerge = { _, _ -> }
            )
        }
    }
}

@Composable
private fun Bar(icon: ImageVector, text: String, onClick: () -> Unit) =
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) { Icon(icon, text, tint = TextSecondary, modifier = Modifier.size(21.dp)) }

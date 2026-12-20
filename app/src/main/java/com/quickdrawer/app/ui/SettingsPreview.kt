package com.quickdrawer.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.BackgroundMode
import com.quickdrawer.app.data.BorderStyle
import com.quickdrawer.app.data.DrawerConfig
import com.quickdrawer.app.data.DrawerStyle
import com.quickdrawer.app.data.FolderDef
import com.quickdrawer.app.data.IconShape
import com.quickdrawer.app.data.SearchMode
import com.quickdrawer.app.data.TabPosition
import kotlinx.coroutines.delay

/**
 * A small live drawer that redraws with the current settings: background, panel, border, tabs, title,
 * search bar, icon size/shape/filter/labels, columns and a folder tile. [replay] re-runs the open animation.
 */
@Composable
fun SettingsPreview(config: DrawerConfig, apps: List<AppEntry>, replay: Int, modifier: Modifier = Modifier, showOpenFolder: Boolean = false) {
    var shown by remember { mutableStateOf(true) }
    LaunchedEffect(replay) {
        if (replay > 0) { shown = false; delay(config.animationMs + 150L); shown = true }
    }
    val iconFor: (AppEntry) -> androidx.compose.ui.graphics.ImageBitmap = rememberIconProvider(config)
    val filter: androidx.compose.ui.graphics.ColorFilter? = null
    val shape: androidx.compose.ui.graphics.Shape = androidx.compose.ui.graphics.RectangleShape
    val look = FolderLook(config.folderStyle, config.folderBg, if (config.folderMatchIconShape) iconShape(config.iconShape) else null, config.folderShowCount, androidx.compose.ui.graphics.RectangleShape)
    val border = if (config.borderWidth <= 0f) null else BorderStroke(
        config.borderWidth.dp,
        when (config.borderStyle) {
            BorderStyle.SUBTLE -> TextSecondary.copy(alpha = 0.25f)
            BorderStyle.ACCENT -> Accent.copy(alpha = 0.7f)
            BorderStyle.LIGHT -> Color.White.copy(alpha = 0.6f)
        }
    )
    val vertical = config.tabPosition == TabPosition.LEFT || config.tabPosition == TabPosition.RIGHT
    val sheet = config.drawerStyle == DrawerStyle.SHEET
    val corner = config.cornerRadius.dp * 0.7f
    val panelShape = if (sheet) RoundedCornerShape(topStart = corner, topEnd = corner, bottomStart = 18.dp, bottomEnd = 18.dp) else RoundedCornerShape(corner)
    val folderApps = apps.take(4)
    val gridApps = apps.drop(4).take(14)

    Box(
        modifier
            .fillMaxWidth()
            .height(250.dp)
            .clip(RoundedCornerShape(18.dp))
    ) {
        // Fake wallpaper, blurred/dimmed like the real background setting
        Box(
            Modifier
                .fillMaxSize()
                .then(if (config.background == BackgroundMode.BLUR) Modifier.blur((config.blurRadius / 6).dp) else Modifier)
                .background(Brush.linearGradient(listOf(Color(0xFF9C6ADE), Color(0xFF5E7FD6), Color(0xFF23253A), Color(0xFFB9BCC9))))
        )
        if (config.background != BackgroundMode.NONE) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = config.dimAmount)))
        }
        AnimatedVisibility(
            visible = shown,
            enter = drawerEnter(config.animation, config.animationMs, config.tabPosition),
            exit = drawerExit(config.animation, config.animationMs, config.tabPosition)
        ) {
            Surface(
                shape = panelShape,
                color = CardBg.copy(alpha = config.panelOpacity),
                border = border,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (sheet) 0.dp else (config.marginH / 2).coerceAtMost(16).dp + 6.dp,
                        end = if (sheet) 0.dp else (config.marginH / 2).coerceAtMost(16).dp + 6.dp,
                        top = (config.marginV / 6).coerceAtMost(24).dp + 8.dp,
                        bottom = if (sheet) 0.dp else ((if (config.marginBottom < 0) config.marginV else config.marginBottom) / 6).coerceAtMost(24).dp + 8.dp
                    )
            ) {
                val content: @Composable (Modifier) -> Unit = { m ->
                    Column(m.padding(8.dp)) {
                        if (config.searchMode == SearchMode.ALWAYS) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(SearchBg)
                                    .padding(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Search, null, tint = TextSecondary, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Search apps...", color = TextSecondary, fontSize = 10.sp)
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                        if (config.showGroupTitle) {
                            Text(
                                config.categories.firstOrNull()?.name.orEmpty(),
                                color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
                            )
                        }
                        LazyVerticalGrid(
                            columns = if (config.columnsPortrait > 0) GridCells.Fixed(config.columnsPortrait)
                                      else GridCells.Adaptive(config.iconSize.dp + 30.dp),
                            userScrollEnabled = false,
                            verticalArrangement = Arrangement.spacedBy(config.rowSpacing.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (folderApps.size >= 2) item {
                                Cell(config, "Folder") {
                                    FolderIcon(folderApps, config.iconSize.dp, iconFor, filter, look)
                                }
                            }
                            items(gridApps) { a ->
                                Cell(config, a.label) {
                                    Image(iconFor(a), null, colorFilter = filter, modifier = Modifier.size(config.iconSize.dp).clip(shape))
                                }
                            }
                        }
                    }
                }
                val rail: @Composable () -> Unit = { MiniRail(config, vertical) }
                when (config.tabPosition) {
                    TabPosition.LEFT -> Row { rail(); content(Modifier.weight(1f)) }
                    TabPosition.RIGHT -> Row { content(Modifier.weight(1f)); rail() }
                    TabPosition.TOP -> Column { rail(); content(Modifier.weight(1f)) }
                    TabPosition.BOTTOM -> Column { content(Modifier.weight(1f)); rail() }
                }
            }
        }
        if (showOpenFolder && folderApps.size >= 2) {
            val size = if (config.folderSameAsDrawer) config.iconSize else config.folderIconSize
            val lsize = if (config.folderSameAsDrawer) config.labelSize else config.folderLabelSize
            val lines = if (config.folderSameAsDrawer) config.labelLines else config.folderLabelLines
            val names = if (config.folderSameAsDrawer) config.showAppNames else config.folderShowNames
            val all = apps.take(8)
            val cols = if (config.folderColumns > 0) config.folderColumns else minOf(4, all.size)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(SearchBg)
                        .padding(12.dp)
                ) {
                    Text("Folder", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    all.chunked(cols).take(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            row.forEach { a ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                    Image(iconFor(a), null, colorFilter = filter, modifier = Modifier.size(size.dp).clip(shape))
                                    if (names) Text(a.label, color = TextPrimary, fontSize = lsize.sp, maxLines = lines, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                                }
                            }
                            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Cell(config: DrawerConfig, label: String, icon: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 2.dp)) {
        icon()
        if (config.showAppNames) {
            Spacer(Modifier.height(3.dp))
            Text(
                label, color = TextPrimary, fontSize = config.labelSize.sp, lineHeight = (config.labelSize + 2).sp,
                maxLines = config.labelLines, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MiniRail(config: DrawerConfig, vertical: Boolean) {
    val cats = config.categories.take(7)
    val tab: @Composable (Int) -> Unit = { i ->
        val c = cats[i]
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(2.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (i == 0) Accent.copy(alpha = 0.22f) else Color.Transparent)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            val own = c.color?.let { Color(it) }
            Icon(iconForKey(c.iconKey), null, tint = if (i == 0) (own ?: Accent) else (own?.copy(alpha = 0.75f) ?: TextSecondary), modifier = Modifier.size(16.dp))
            if (config.showGroupNames && c.name.isNotBlank()) {
                Text(c.name, color = TextSecondary, fontSize = 7.sp, maxLines = 1)
            }
        }
    }
    val twoRows = config.tabRows == 2
    if (vertical) {
        Row(Modifier.fillMaxHeight().background(RailBg).padding(4.dp)) {
            cats.indices.chunked(if (twoRows) (cats.size + 1) / 2 else cats.size).forEach { col ->
                Column { col.forEach { tab(it) } }
            }
        }
    } else {
        Column(Modifier.fillMaxWidth().background(RailBg).padding(4.dp)) {
            cats.indices.chunked(if (twoRows) (cats.size + 1) / 2 else cats.size).forEach { row ->
                Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) { row.forEach { tab(it) } }
            }
        }
    }
}

package dev.an_dr.theapps.ui

import kotlin.math.roundToInt
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.an_dr.theapps.data.margins
import dev.an_dr.theapps.data.AppEntry
import dev.an_dr.theapps.data.BackgroundMode
import dev.an_dr.theapps.data.BorderStyle
import dev.an_dr.theapps.data.DashStyle
import dev.an_dr.theapps.data.DrawerConfig
import dev.an_dr.theapps.data.TabPosition
import dev.an_dr.theapps.data.dashAtBottomFor
import dev.an_dr.theapps.data.dashRowsFor
import dev.an_dr.theapps.data.openFolder
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.geometry.center

/** The group shown in the settings previews, with its real contents. */
data class PreviewGroup(val id: String, val items: List<GridItem>)

/** Outline of the drawer panel for the current settings. */
fun drawerBorderFor(config: DrawerConfig): BorderStroke? = if (config.borderWidth <= 0f) null else BorderStroke(
    config.borderWidth.dp,
    when (config.borderStyle) {
        BorderStyle.SUBTLE -> TextSecondary.copy(alpha = 0.25f)
        BorderStyle.ACCENT -> Accent.copy(alpha = 0.7f)
        BorderStyle.LIGHT -> Color.White.copy(alpha = 0.6f)
    }
)

/**
 * The whole screen in miniature, upright and sideways. It is built from the drawer's own components at their
 * real sizes and scaled down through the density, so proportions match the real thing.
 */
@Composable
fun DrawerPreview(config: DrawerConfig, group: PreviewGroup, apps: List<AppEntry>, blurSupported: Boolean) {
    val screen = LocalConfiguration.current
    val short = minOf(screen.screenWidthDp, screen.screenHeightDp).dp
    val long = maxOf(screen.screenWidthDp, screen.screenHeightDp).dp
    val height = minOf(290.dp, screen.screenHeightDp.dp * 0.34f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 12.dp
        val uprightW = height * (short / long)
        val sidewaysW = minOf(maxWidth - uprightW - gap, height * (long / short))
        Row(
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            MiniScreen(config, group, apps, blurSupported, short, long, uprightW)
            MiniScreen(config, group, apps, blurSupported, long, short, sidewaysW)
        }
    }
}

@Composable
private fun MiniScreen(
    config: DrawerConfig, group: PreviewGroup, apps: List<AppEntry>, blurSupported: Boolean,
    screenW: Dp, screenH: Dp, width: Dp
) {
    val real = LocalDensity.current
    val scale = width / screenW
    val barTop = with(real) { WindowInsets.systemBars.getTop(real).toDp() }
    val barBottom = with(real) { WindowInsets.systemBars.getBottom(real).toDp() }
    val blur = with(real) { config.blurRadius.toDp() }
    val margins = config.margins(screenW > screenH)
    val frame = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .size(width, screenH * scale)
            .clip(frame)
            .border(1.dp, TextSecondary.copy(alpha = 0.3f), frame)
            .clearAndSetSemantics {}
    ) {
        CompositionLocalProvider(LocalDensity provides Density(real.density * scale, real.fontScale)) {
            HomeScreen(Modifier.fillMaxSize().then(if (config.background == BackgroundMode.BLUR && blurSupported) Modifier.blur(blur) else Modifier))
            if (config.background != BackgroundMode.NONE) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = config.dimAmount)))
            Surface(
                shape = RoundedCornerShape(config.cornerRadius.dp),
                color = CardBg.copy(alpha = config.panelOpacity),
                border = drawerBorderFor(config),
                modifier = Modifier.fillMaxSize().padding(
                    start = margins.side.dp, end = margins.side.dp,
                    top = barTop + margins.top.dp,
                    bottom = barBottom + margins.bottom.dp
                )
            ) { MiniDrawer(config, group, apps, landscape = screenW > screenH) }
        }
        // look, don't touch
        Box(Modifier.matchParentSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
        })
    }
}

@Composable
private fun MiniDrawer(config: DrawerConfig, group: PreviewGroup, apps: List<AppEntry>, landscape: Boolean) {
    val iconFor = rememberIconProvider(config)
    val drag = remember { DragState() }
    val bounds = remember { mutableMapOf<Int, Spot>() }
    val vertical = config.tabPosition == TabPosition.LEFT || config.tabPosition == TabPosition.RIGHT
    val rail: @Composable () -> Unit = {
        CategoryRail(
            categories = config.categories, selectedId = group.id, vertical = vertical, slideToSelect = false,
            showNames = config.showGroupNames, rows = config.tabRows, animate = false,
            edgeInset = (config.cornerRadius.dp * 0.35f).coerceAtLeast(8.dp),
            onSelect = {}, onLongPress = {}, onReorder = {}
        )
    }
    val pane: @Composable (Modifier) -> Unit = { m ->
        BoxWithConstraints(m.padding(PaneBleed)) {
            val dash = config.dash.filter { it.groupId == group.id }
            val atBottom = config.dashAtBottomFor(group.id)
            val rows = maxOf(config.dashRowsFor(group.id), dash.maxOfOrNull { it.y + it.h } ?: 0)
            val area: @Composable (dev.an_dr.theapps.data.DashStrip?, Dp) -> Unit = { strip, cell ->
                Dashboard(
                    items = dash, rows = rows, cellH = cell, strip = strip,
                    style = if (config.dashTinted) config.dashStyle else DashStyle.NONE,
                    apps = remember(apps) { apps.associateBy { it.key() } }, iconFor = iconFor, iconSize = config.iconSize.dp,
                    drag = drag, editable = false, liveWidgets = false, atBottom = atBottom,
                    joinRail = config.widgetsPinned && atBottom && config.tabPosition == TabPosition.BOTTOM,
                    gestureBounds = bounds, onLaunch = { _, _ -> }, onUpdate = {}, onRemove = {}
                )
            }
            // shown turned to the left
            val side = if (landscape && dash.isNotEmpty()) sideFor(atBottom, clockwise = false) else null
            val dashBlock: (@Composable () -> Unit)? = if (dash.isEmpty() || side != null) null else { { area(null, dashRowHeight(config)) } }
            val pane = maxWidth
            val strip: @Composable (Side) -> Unit = { s ->
                if (s == side) SideArea(s, if (config.dashTinted) config.dashStyle else DashStyle.NONE, stripWidth(config, rows, pane), config.iconSize.dp + 10.dp) { cell, _ -> area(dev.an_dr.theapps.data.DashStrip(false, rows), cell) }
            }
            Row(Modifier.fillMaxSize()) {
            strip(Side.LEFT)
            Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(
                    if (config.showGroupTitle) config.categories.firstOrNull { it.id == group.id }?.name.orEmpty() else "",
                    color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 6.dp)
                )
                listOf(Icons.Rounded.Search, Icons.Rounded.Shop, Icons.Rounded.MoreVert).forEach {
                    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { Icon(it, null, tint = TextSecondary, modifier = Modifier.size(21.dp)) }
                }
            }
            Spacer(Modifier.height(10.dp))
            val pinned = config.widgetsPinned
            if (pinned && !atBottom) dashBlock?.invoke()
            Box(Modifier.weight(1f).then(if (config.appsCard) Modifier.appsCard() else Modifier)) {
                AppGrid(
                    items = group.items, showNames = config.showAppNames, anim = false, reorderEnabled = false, drag = drag,
                    iconFor = iconFor, iconFilter = null, iconShape = RectangleShape, folderLook = folderLookFor(config),
                    iconSize = config.iconSize.dp, labelSize = config.labelSize, labelLines = config.labelLines,
                    rowSpacing = config.rowSpacing.dp, columns = if (side != null) columnsBeside(config, rows, pane) else if (landscape) config.columnsLandscape else config.columnsPortrait,
                    onLaunch = { _, _ -> }, onOpenFolder = { _, _ -> }, onMenu = { _, _ -> }, onReorder = {},
                    onDropOnTab = { _, _ -> }, onMerge = { _, _ -> },
                    header = dashBlock.takeIf { !pinned && !atBottom },
                    footer = dashBlock.takeIf { !pinned && atBottom }
                )
            }
            if (pinned && atBottom) dashBlock?.invoke()
            }
            strip(Side.RIGHT)
            }
        }
    }
    when (config.tabPosition) {
        TabPosition.LEFT -> Row(Modifier.fillMaxSize()) { rail(); pane(Modifier.weight(1f).fillMaxHeight()) }
        TabPosition.RIGHT -> Row(Modifier.fillMaxSize()) { pane(Modifier.weight(1f).fillMaxHeight()); rail() }
        TabPosition.TOP -> Column(Modifier.fillMaxSize()) { rail(); pane(Modifier.weight(1f).fillMaxWidth()) }
        TabPosition.BOTTOM -> Column(Modifier.fillMaxSize()) { pane(Modifier.weight(1f).fillMaxWidth()); rail() }
    }
}

/** Stand-in home screen: has enough detail for blur, dim and opacity to be visible. */
@Composable
private fun HomeScreen(modifier: Modifier) = Box(modifier.wallpaper())

private val WallpaperBrush = Brush.linearGradient(listOf(Color(0xFF9C6ADE), Color(0xFF5E7FD6), Color(0xFF2B4A6B), Color(0xFFD9A08B)))

/** A wallpaper with lines fine enough to show what blur does to them. */
internal fun Modifier.finePattern() = this.background(WallpaperBrush).drawBehind {
    val step = 11.dp.toPx()
    var x = -size.height
    while (x < size.width) { drawLine(Color.White.copy(alpha = 0.3f), Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 2.dp.toPx()); x += step }
}

private fun Modifier.wallpaper() =
    this.background(WallpaperBrush)
        .drawBehind {
            val cell = 84.dp.toPx()
            val icon = 52.dp.toPx()
            val cols = (size.width / cell).toInt().coerceAtLeast(1)
            val stepX = size.width / cols
            val colours = listOf(Color.White, Color(0xFFFFD166), Color(0xFF9EE6B8), Color(0xFF20222B))
            for (row in 1..(size.height / cell).toInt()) for (col in 0 until cols) drawRoundRect(
                colours[(row * 3 + col) % colours.size],
                Offset(col * stepX + (stepX - icon) / 2, row * cell - icon / 2), Size(icon, icon), CornerRadius(icon * 0.3f)
            )
        }

/** The part of the preview's [area] that is behind an icon of [size], blurred. */
@Composable
internal fun BlurredWallpaper(blur: Int, size: Dp, corner: Float, area: () -> androidx.compose.ui.layout.LayoutCoordinates?) {
    BlurredWallpaper(blur, Modifier.size(size), RoundedCornerShape(size * corner), area)
}

@Composable
internal fun BlurredWallpaper(blur: Int, modifier: Modifier, shape: androidx.compose.ui.graphics.Shape, area: () -> androidx.compose.ui.layout.LayoutCoordinates?) {
    if (blur <= 0) return
    var at by remember { mutableStateOf(androidx.compose.ui.unit.IntOffset.Zero) }
    Box(
        modifier.clip(shape).onGloballyPositioned { me ->
            area()?.takeIf { it.isAttached }?.let { a -> a.localPositionOf(me, Offset.Zero).let { at = androidx.compose.ui.unit.IntOffset(it.x.roundToInt(), it.y.roundToInt()) } }
        }
    ) {
        Box(
            Modifier.layout { m, c ->
                val whole = area()?.takeIf { it.isAttached }?.size ?: androidx.compose.ui.unit.IntSize(c.maxWidth, c.maxHeight)
                val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(whole.width, whole.height))
                layout(c.maxWidth, c.maxHeight) { p.place(-at.x, -at.y) }
            }.blur(blur.dp).finePattern()
        )
    }
}

/** Icons, folder and labels at the size they have in the drawer. */
@Composable
fun IconPreview(config: DrawerConfig, group: PreviewGroup, apps: List<AppEntry>, /** On a wallpaper instead of the panel, blurred by this many dp behind see-through fills. */ wallpaperBlur: Int? = null) {
    val iconFor = rememberIconProvider(config)
    val look = folderLookFor(config)
    val sample = remember(group, apps) {
        (group.items.flatMap { if (it is FolderItem) it.apps else listOf((it as AppItem).app) } + apps).distinctBy { it.key() }.take(16)
    }
    if (sample.isEmpty()) return
    val folder = remember(group, sample) { group.items.filterIsInstance<FolderItem>().firstOrNull() }
    var area by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val cells: List<Pair<String, @Composable () -> Unit>> =
        listOf<Pair<String, @Composable () -> Unit>>(
            (folder?.label ?: "Folder") to {
                if (wallpaperBlur != null && look.fill.alpha < 1f) BlurredWallpaper(wallpaperBlur, config.iconSize.dp, look.cornerFraction, { area })
                FolderIcon(folder?.apps ?: sample.takeLast(9), config.iconSize.dp, iconFor, null, look)
            }
        ) + sample.take(7).map { a -> a.label to {
            if (wallpaperBlur != null && hasPlate(config) && config.plateOpacity < 1f) BlurredWallpaper(wallpaperBlur, config.iconSize.dp, cornerOf(config.iconShape), { area })
            Image(iconFor(a), null, Modifier.size(config.iconSize.dp))
        } }
    Column(
        verticalArrangement = Arrangement.spacedBy(config.rowSpacing.dp.coerceAtMost(16.dp)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .onPlaced { area = it }
            .then(if (wallpaperBlur != null) Modifier.finePattern() else Modifier.background(CardBg))
            .border(1.dp, TextSecondary.copy(alpha = 0.2f), RoundedCornerShape(18.dp))
            .padding(vertical = 14.dp, horizontal = 6.dp)
            .clearAndSetSemantics {}
    ) {
        cells.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (label, icon) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Box { icon() }
                        if (config.showAppNames) {
                            Spacer(Modifier.height(5.dp))
                            Text(
                                label, color = TextPrimary, fontSize = config.labelSize.sp, lineHeight = (config.labelSize + 2).sp,
                                maxLines = config.labelLines, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Around an open folder: its style's outline, or the panel's. */
internal fun folderBorder(config: DrawerConfig, look: FolderLook) = if (config.openFolder.ownOutline) look.outline else drawerBorderFor(config)

/** A closed folder at its real size, and next to it one open over other icons, scaled down. */
@Composable
fun FolderPreview(config: DrawerConfig, group: PreviewGroup, apps: List<AppEntry>, /** On a wallpaper, blurred by this many dp behind the open folder. */ wallpaperBlur: Int? = null) {
    var area by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val iconFor = rememberIconProvider(config)
    val look = folderLookFor(config)
    val folder = remember(group) { group.items.filterIsInstance<FolderItem>().firstOrNull() }
    val inside = remember(folder, apps) { folder?.apps ?: apps.take(5) }
    if (inside.isEmpty()) return
    val name = folder?.label ?: "Folder"
    val view = config.openFolder
    val icons = folderIcons(config)
    val label: @Composable (String, Int, Int, Color) -> Unit = { text, size, lines, colour ->
        Text(text, color = colour, fontSize = size.sp, lineHeight = (size + 2).sp, maxLines = lines, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.size(96.dp, 110.dp), verticalArrangement = Arrangement.Center) {
            FolderIcon(inside, config.iconSize.dp, iconFor, null, look)
            if (config.showAppNames) { Spacer(Modifier.height(5.dp)); label(name, config.labelSize, config.labelLines, TextPrimary) }
        }
        Box(Modifier.weight(1f).height(230.dp).clip(RoundedCornerShape(18.dp)).onGloballyPositioned { area = it }.then(if (wallpaperBlur != null) Modifier.finePattern() else Modifier.background(CardBg)).border(1.dp, TextSecondary.copy(alpha = 0.2f), RoundedCornerShape(18.dp))) {
            val real = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(real.density * 0.62f, real.fontScale)) {
                // the icons behind it, for opacity and darkening to be visible
                Column(verticalArrangement = Arrangement.spacedBy(26.dp), modifier = Modifier.padding(16.dp)) {
                    repeat(4) { r -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        repeat(4) { c -> (apps.ifEmpty { inside }).let { a -> Image(iconFor(a[(r * 4 + c) % a.size]), null, Modifier.size(config.iconSize.dp)) } }
                    } }
                }
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = view.dim)))
                val shape = RoundedCornerShape(view.corners.dp)
                val border = folderBorder(config, look).takeIf { view.outline }
                val ink = view.text?.let { colourOf(it) } ?: TextPrimary
                val cols = folderColumns(view, inside.size)
                Box(Modifier.matchParentSize().padding(8.dp), contentAlignment = if (view.anchored) Alignment.TopStart else Alignment.Center) {
                    Box(Modifier.folderWidth(view, icons, inside.size)) {
                    if (wallpaperBlur != null && view.opacity < 1f) BlurredWallpaper(wallpaperBlur, Modifier.matchParentSize(), shape) { area }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().clip(shape).background(folderColour(view))
                            .then(if (border != null) Modifier.border(border, shape) else Modifier).padding(horizontal = 16.dp, vertical = 18.dp)
                    ) {
                        if (view.title) {
                            Text(name, color = ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Spacer(Modifier.height(16.dp))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(view.rowSpacing.dp)) {
                            inside.take(cols * 3).chunked(cols).forEach { row ->
                                Row(Modifier.fillMaxWidth()) {
                                    row.forEach { a ->
                                        Column(Modifier.weight(1f).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Image(iconFor(a), null, Modifier.size(icons.iconSize))
                                            if (icons.showNames) { Spacer(Modifier.height(5.dp)); label(a.label, icons.labelSize, icons.labelLines, ink) }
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
        }
    }
}

/** A small phone screen for things that move. */
@Composable
private fun MovingScreen(content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) = Box(Modifier.fillMaxWidth().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
    Box(
        Modifier.size(150.dp, 260.dp).clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(listOf(Color(0xFF35506B), Color(0xFF5B3A63))))
            .border(1.dp, TextSecondary.copy(alpha = 0.3f), RoundedCornerShape(20.dp)),
        content = content
    )
}

@Composable
private fun rememberPhase(ms: Int): androidx.compose.runtime.State<Float> =
    androidx.compose.animation.core.rememberInfiniteTransition(label = "preview").animateFloat(
        0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(ms, easing = androidx.compose.animation.core.LinearEasing)), label = "phase"
    )

/** [t] eased from 0 at [from] to 1 at [to]. */
internal fun ramp(t: Float, from: Float, to: Float): Float = androidx.compose.animation.core.FastOutSlowInEasing.transform(((t - from) / (to - from)).coerceIn(0f, 1f))

/** Two pages of real icons going back and forth, moved by the same code as the home screen's. */
@Composable
fun SwipePreview(config: DrawerConfig, apps: List<AppEntry>) {
    val iconFor = rememberIconProvider(config)
    val phase = rememberPhase(3600)
    val style = if (config.inAppAnimations) config.pageTransition else dev.an_dr.theapps.data.PageTransition.SLIDE
    MovingScreen {
        repeat(2) { page ->
            val offset = { page - ramp(phase.value, 0.15f, 0.4f) + ramp(phase.value, 0.65f, 0.9f) }
            Box(Modifier.fillMaxSize().graphicsLayer { pageTransition(style, offset()); translationX = style.position(offset()) * size.width }) {
                PreviewIcons(apps.drop(page * 9).ifEmpty { apps }, 3 + page, iconFor)
            }
        }
        Canvas(Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 14.dp).fillMaxWidth().height(12.dp).graphicsLayer {
            // comes with each swipe and goes a moment after it
            val t = phase.value
            alpha = if (!config.pageBarHides) 1f else ramp(t, 0.12f, 0.17f) * (1f - ramp(t, 0.5f, 0.56f)) + ramp(t, 0.62f, 0.67f) * (1f - ramp(t, 0.96f, 1f))
        }) {
            pageBar(config.pageLook, 2, ramp(phase.value, 0.15f, 0.4f) - ramp(phase.value, 0.65f, 0.9f), 0f, false)
        }
        if (config.pageNameLook != dev.an_dr.theapps.data.PageNameLook.NONE) androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
            val stay = config.pageNamesStay / 3600f
            val place = with(LocalDensity.current) { PageNamePlace(Rect(12.dp.toPx(), h - 26.dp.toPx(), w - 12.dp.toPx(), h - 14.dp.toPx()), Rect(0f, 0f, w, h), 6.dp.toPx(), Turn.NONE) }
            PageNames(config.pageNameLook, listOf("Home", "Music"), { ramp(phase.value, 0.15f, 0.4f) - ramp(phase.value, 0.65f, 0.9f) }, {
                val t = phase.value
                // after the second swipe the picture begins anew
                maxOf(ramp(t, 0.14f, 0.18f) * (1f - ramp(t, 0.4f + stay, 0.44f + stay)), ramp(t, 0.64f, 0.68f), 1f - ramp(t, (stay - 0.1f).coerceAtLeast(0f), (stay - 0.06f).coerceAtLeast(0.01f)))
            }, place, { style.position(it) * w }, small = true)
        }
    }
}

@Composable
private fun PreviewIcons(apps: List<AppEntry>, rows: Int, iconFor: (AppEntry) -> ImageBitmap) {
    if (apps.isNotEmpty()) Column(Modifier.padding(top = 26.dp, start = 12.dp, end = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        repeat(rows) { r -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            repeat(3) { c -> Image(iconFor(apps[(r * 3 + c) % apps.size]), null, Modifier.size(30.dp)) }
        } }
    }
}

/** An app opening from its icon and closing again, slower than for real. */
@Composable
fun OpeningPreview(config: DrawerConfig, apps: List<AppEntry>, homeOn: Boolean) {
    val app = apps.getOrNull(4) ?: apps.firstOrNull() ?: return
    val iconFor = rememberIconProvider(config)
    val phase = rememberPhase(4200)
    val style = if (config.inAppAnimations) config.appOpening else dev.an_dr.theapps.data.AppOpening.SYSTEM
    val behind = if (config.inAppAnimations && homeOn) config.launchBackdrop else dev.an_dr.theapps.data.LaunchBackdrop.STILL
    val intoIcon = config.inAppAnimations && homeOn && config.closeIntoIcon
    val picture = iconFor(app)
    val colour = dev.an_dr.theapps.StartColours.plain(androidx.compose.ui.platform.LocalContext.current)
    MovingScreen {
        val open = { ramp(phase.value, 0.12f, 0.32f) }
        val closed = { ramp(phase.value, 0.62f, 0.82f) }
        Box(Modifier.fillMaxSize().graphicsLayer { val t = open() * (1f - closed()); scaleX = behind.scale(t); scaleY = scaleX; alpha = behind.alpha(t) }) {
            PreviewIcons(apps, 4, iconFor)
        }
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            // the middle icon of the second row
            val s = 30.dp.toPx()
            val icon = androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset((size.width - s) / 2, 26.dp.toPx() + s + 16.dp.toPx()), androidx.compose.ui.geometry.Size(s, s))
            val o = open(); val c = closed()
            if (o <= 0f || c >= 1f) return@Canvas
            if (c <= 0f) return@Canvas openingSheet(style, icon, s * if (config.iconShape == dev.an_dr.theapps.data.IconShape.CIRCLE) 0.5f else 0.27f, o, colour, picture)
            // as Android does it: the window fades while it shrinks, and the icon is under it all the way
            val full = androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset.Zero, size)
            val r = lerpRect(full, if (intoIcon) icon else icon.translate(size.center - icon.center), c)
            if (intoIcon) drawImage(picture, dstOffset = androidx.compose.ui.unit.IntOffset(r.left.toInt(), r.top.toInt()), dstSize = androidx.compose.ui.unit.IntSize(r.width.toInt(), r.height.toInt()))
            drawRoundRect(colour, r.topLeft, r.size, androidx.compose.ui.geometry.CornerRadius(r.width * 0.06f + r.width * 0.44f * c), alpha = (1f - c / 0.85f).coerceIn(0f, 1f))
        }
    }
}

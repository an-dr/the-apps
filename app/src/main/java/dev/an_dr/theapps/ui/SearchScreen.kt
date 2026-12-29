package dev.an_dr.theapps.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.an_dr.theapps.data.AppEntry
import dev.an_dr.theapps.data.AppSearch
import dev.an_dr.theapps.data.DrawerConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Full-panel app search: results on top, the query and keyboard at the bottom within thumb reach.
 * The highlighted first result is what the keyboard's Open key launches.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(
    apps: List<AppEntry>,
    config: DrawerConfig,
    iconFor: (AppEntry) -> ImageBitmap,
    /** Space between the panel's bottom edge and the screen's; the system keyboard covers this first. */
    panelBottomGap: Dp,
    onLaunch: (AppEntry, Rect?) -> Unit,
    onMenu: (AppEntry, Rect?) -> Unit,
    onPlayStore: (query: String) -> Unit,
    /** Opens the private space, or sets one up; null if the phone has no such thing. */
    onPrivate: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var systemKeyboard by remember { mutableStateOf(!config.inAppKeyboard) }

    val index by produceState<AppSearch?>(null, apps) { value = withContext(Background.dispatcher) { AppSearch(apps) } }
    // hidden apps can still be found by name, but never show up as recent
    val recent = remember(apps, config.recentSearches, config.hiddenPackages) {
        val byKey = apps.associateBy { it.key() }
        config.recentSearches.mapNotNull { byKey[it] }.filterNot { it.owner in config.hiddenPackages }
    }
    val results = remember(index, query, config.recentSearches) {
        index?.find(query, config.recentSearches) { it.key() }.orEmpty()
    }
    val typed = query.isNotBlank()
    val shown = if (typed) results else recent
    // the only way in while it is hidden, so it is offered whether there is one or not
    val toPrivate = onPrivate?.takeIf { query.trim().length >= 7 && "private space".startsWith(query.trim().lowercase()) }
    val noMatch = toPrivate == null && typed && index != null && results.isEmpty()

    var firstBounds by remember { mutableStateOf<Rect?>(null) }
    val enter: () -> Unit = {
        if (typed) {
            val best = results.firstOrNull()
            if (best != null) onLaunch(best, firstBounds) else if (toPrivate != null) toPrivate() else if (noMatch) onPlayStore(query.trim())
        }
    }

    val gridState = rememberLazyGridState()
    LaunchedEffect(query) { gridState.scrollToItem(0) }

    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val columns = if (landscape) config.columnsLandscape else config.columnsPortrait
    val density = LocalDensity.current
    val imeGap = with(density) { WindowInsets.ime.getBottom(density).toDp() } - panelBottomGap

    Column(
        Modifier
            .fillMaxSize()
            // keep touches away from the drawer underneath
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = {})
            .padding(12.dp)
            .padding(bottom = imeGap.coerceAtLeast(0.dp))
    ) {
        LazyVerticalGrid(
            state = gridState,
            columns = if (columns > 0) GridCells.Fixed(columns) else GridCells.Adaptive(config.iconSize.dp + 30.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            if (!typed) item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    if (recent.isEmpty()) "Type an app's name or initials" else "Recent searches",
                    color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 4.dp)
                )
            }
            if (noMatch) item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "No app matches “${query.trim()}”", color = TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
                )
            }
            itemsIndexed(shown, key = { _, a -> a.key() }) { i, app ->
                val best = typed && i == 0
                ResultCell(
                    app, config, iconFor, best,
                    onBounds = { if (best) firstBounds = it },
                    onLaunch = { onLaunch(app, it) },
                    onMenu = { onMenu(app, it) }
                )
            }
            if (toPrivate != null) item(key = "private", span = { GridItemSpan(maxLineSpan) }) {
                WideRow(Icons.Rounded.Lock, "Private space: set up or open", toPrivate)
            }
            if (typed) item(key = "store", span = { GridItemSpan(maxLineSpan) }) {
                WideRow(Icons.Rounded.Shop, "Search Play Store for “${query.trim()}”") { onPlayStore(query.trim()) }
            }
        }

        Spacer(Modifier.height(8.dp))
        QueryBar(
            query = query,
            onQuery = { query = it },
            appCount = apps.size,
            systemKeyboard = systemKeyboard,
            onInAppKeyboard = { systemKeyboard = false },
            onEnter = enter,
            onClose = onClose
        )
        if (!systemKeyboard) {
            Spacer(Modifier.height(10.dp))
            SearchKeyboard(
                enterLabel = if (noMatch) "Store" else "Open",
                enterEnabled = typed && (results.isNotEmpty() || noMatch || toPrivate != null),
                onKey = { c -> if (c != ' ' || (query.isNotEmpty() && !query.endsWith(' '))) query = (query + c).take(40) },
                onBackspace = { query = query.dropLast(1) },
                onEnter = enter,
                onSystemKeyboard = { systemKeyboard = true }
            )
        }
    }
}

@Composable
private fun WideRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) = Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
        .fillMaxWidth()
        .padding(top = 6.dp)
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 12.dp)
) {
    Icon(icon, null, tint = TextSecondary, modifier = Modifier.size(20.dp))
    Spacer(Modifier.width(12.dp))
    Text(text, color = TextPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun QueryBar(
    query: String,
    onQuery: (String) -> Unit,
    appCount: Int,
    systemKeyboard: Boolean,
    onInAppKeyboard: () -> Unit,
    onEnter: () -> Unit,
    onClose: () -> Unit
) {
    val style = TextStyle(color = TextPrimary, fontSize = 18.sp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(SearchBg)
            .padding(start = 18.dp, end = 4.dp)
    ) {
        Icon(Icons.Rounded.Search, null, tint = TextSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) Text(
                "Search $appCount apps", color = TextSecondary, fontSize = 16.sp, maxLines = 1,
                modifier = Modifier.padding(start = 6.dp)
            )
            if (systemKeyboard) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { delay(80); runCatching { focus.requestFocus() } }
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    singleLine = true,
                    textStyle = style,
                    cursorBrush = SolidColor(Accent),
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onEnter() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                )
            } else Row(verticalAlignment = Alignment.CenterVertically) {
                Text(query, style = style, maxLines = 1, overflow = TextOverflow.StartEllipsis, modifier = Modifier.weight(1f, fill = false))
                BlinkingCursor(query)
            }
        }
        if (systemKeyboard) BarButton(Icons.Rounded.Keyboard, "Use the drawer's keyboard", onInAppKeyboard)
        // clears the text first, then closes search
        BarButton(Icons.Rounded.Close, if (query.isEmpty()) "Close search" else "Clear") {
            if (query.isEmpty()) onClose() else onQuery("")
        }
    }
}

@Composable
private fun BarButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) =
    IconButton(onClick = onClick) { Icon(icon, label, tint = TextSecondary, modifier = Modifier.size(21.dp)) }

/** Stays solid while typing, blinks when idle. */
@Composable
private fun BlinkingCursor(text: String) {
    var on by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(text) {
        on = 1f
        while (true) { delay(550); on = 1f - on }
    }
    Box(Modifier.padding(start = 1.dp).size(2.dp, 22.dp).graphicsLayer { alpha = on }.background(Accent))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ResultCell(
    app: AppEntry,
    config: DrawerConfig,
    iconFor: (AppEntry) -> ImageBitmap,
    best: Boolean,
    onBounds: (Rect) -> Unit,
    onLaunch: (Rect?) -> Unit,
    onMenu: (Rect?) -> Unit
) {
    var bounds by remember { mutableStateOf<Rect?>(null) }
    LaunchedEffect(best, bounds) { if (best) bounds?.let(onBounds) }
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(shape)
            .background(if (best) Accent.copy(alpha = 0.16f) else Color.Transparent)
            .then(if (best) Modifier.border(1.dp, Accent.copy(alpha = 0.55f), shape) else Modifier)
            .combinedClickable(
                onClick = { onLaunch(bounds) },
                onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onMenu(bounds) }
            )
            .padding(horizontal = 4.dp, vertical = 8.dp)
    ) {
        Image(
            iconFor(app), null,
            modifier = Modifier.size(config.iconSize.dp).onGloballyPositioned { bounds = it.boundsInWindow() }
        )
        Spacer(Modifier.height(5.dp))
        // always named here, even when labels are off in the drawer: the name is what was typed
        Text(
            app.label, color = TextPrimary, fontSize = config.labelSize.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, fontWeight = if (best) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.fillMaxWidth()
        )
    }
}

package dev.an_dr.theapps.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.Window
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.core.view.drawToBitmap
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.window.PopupProperties
import dev.an_dr.theapps.data.BlurArea
import dev.an_dr.theapps.data.WidgetBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt

/** What is known about the backgrounds of other apps' widgets. Android doesn't tell, so they are looked at. */
internal object WidgetPlates {
    /** By widget; null = looked at, and there is none. */
    val found = mutableStateMapOf<Int, WidgetShape?>()
    /** Lines around their backgrounds, with the colour, as shown at the moment. */
    val edges = HashMap<Int, Pair<Bitmap, Int>>()
    private val updates = mutableStateMapOf<Int, Int>()
    /** The app has changed its widget. */
    fun changed(id: Int) { updates[id] = (updates[id] ?: 0) + 1 }
    fun version(id: Int) = updates[id] ?: 0

    /** A piece of what a window shows. The wallpaper isn't in it: that is behind the window. */
    var copy: (Window, android.graphics.Rect, (Bitmap?) -> Unit) -> Unit = ::copyWindow

    private fun copyWindow(window: Window, part: android.graphics.Rect, done: (Bitmap?) -> Unit) {
        if (Build.VERSION.SDK_INT < 26) return done(null)
        val b = Bitmap.createBitmap(part.width(), part.height(), Bitmap.Config.ARGB_8888)
        runCatching { PixelCopy.request(window, part, b, { done(if (it == PixelCopy.SUCCESS) b else null) }, Handler(Looper.getMainLooper())) }.onFailure { done(null) }
    }

    /** These are shown as they are for a moment, to be looked at. */
    val bare = mutableStateMapOf<Int, Boolean>()
    /** A widget drawn on its own, off the screen: without its round corners, but also without anything done to it. */
    var alone: (View) -> Bitmap? = { v -> runCatching { v.drawToBitmap() }.getOrNull() }

    /** Some points of that, to see whether a widget has changed more than its text. */
    private class Sample(val w: Int, val h: Int, val points: IntArray) {
        fun like(o: Sample) = same(o, 40, 12, 0.12f) && points.indices.count { abs((points[it] ushr 24) - (o.points[it] ushr 24)) > 40 } <= points.size * 0.05f
        /** Something else is there where the widget itself ([alone]) has nothing: the sheet of an app that opens, say. */
        fun covered(alone: Sample) = w == alone.w && h == alone.h && points.indices.count { (alone.points[it] ushr 24) < 8 && (points[it] ushr 24) > 60 } > points.size * 0.02f
        /** Nothing moves on it, other than something small like the seconds of a clock. */
        fun still(o: Sample) = same(o, 6, 6, 0.03f)
        private fun same(o: Sample, alpha: Int, colour: Int, but: Float) =
            w == o.w && h == o.h && points.indices.count { a -> abs((points[a] ushr 24) - (o.points[a] ushr 24)) > alpha || !alike(points[a], o.points[a], colour) } <= points.size * but
    }
    private fun sample(b: Bitmap) = Sample(b.width, b.height, IntArray(1024) { b.getPixel((it % 32 * 2 + 1) * b.width / 64, (it / 32 * 2 + 1) * b.height / 64) })
    private fun drawnAlone(view: View) = alone(view)?.let { b -> sample(b).also { b.recycle() } }
    private fun pressed(v: View): Boolean = v.isPressed || (v is android.view.ViewGroup && (0 until v.childCount).any { pressed(v.getChildAt(it)) })
    private val drawn = HashMap<Int, Sample>()

    /** What was found at other sizes: turning the phone goes back and forth between two. */
    private class Known(val size: IntSize, val shape: WidgetShape?, val sample: Sample?)
    private val known = HashMap<Int, List<Known>>()
    private val sizes = HashMap<Int, IntSize>()
    /** Made to fit from another size, so to be looked at soon. */
    val rough = HashSet<Int>()
    private fun near(a: IntSize, b: IntSize) = abs(a.width - b.width) < 4 && abs(a.height - b.height) < 4

    /** Widget [id] has this size now. */
    fun sized(id: Int, size: IntSize) {
        if (id !in found || size.width < 1 || size.height < 1) return
        val shape = found[id]
        val was = sizes[id] ?: shape?.let { IntSize(it.outline.width, it.outline.height) } ?: return
        if (near(was, size)) return
        if (id !in rough) known[id] = (listOf(Known(was, shape, drawn[id])) + known[id].orEmpty().filterNot { near(it.size, was) }).take(3)
        val k = known[id]?.firstOrNull { near(it.size, size) }
        found[id] = if (k != null) k.shape else (if (id in rough) known[id]?.firstOrNull()?.shape else shape)?.fitted(size.width, size.height) // always from one that was seen
        k?.sample?.let { drawn[id] = it } ?: drawn.remove(id)
        sizes[id] = size
        if (k == null) rough += id else rough -= id
        changed(id)
    }

    /**
     * Looks at widget [id], which has to be on the screen with nothing over it. If its background [isVeiled], or the
     * wallpaper picture is behind it, the screen doesn't show what the widget itself looks like: it is seen without that
     * for a moment, but only if it has changed.
     *
     * A picture counts only if the widget was still before and after it: a touch leaves a circle of another colour that
     * grows and fades, which would be taken for a background. What was found before stays until then.
     */
    suspend fun look(id: Int, view: View, isVeiled: Boolean) {
        var now = drawnAlone(view)
        if (id in found && (now == null || drawn[id]?.like(now) == true)) return
        for (left in TRIES downTo 0) {
            if (left < TRIES) { delay(400); now = drawnAlone(view) }
            val hidden = isVeiled || id in edges || dev.an_dr.theapps.PictureBlur.on
            val first = picture(view) ?: return
            val before = sample(first); first.recycle()
            delay(200)
            var b = picture(view) ?: return
            // some widgets never rest: those are taken as they are in the end
            if (left > 0 && (pressed(view) || !sample(b).still(before))) { b.recycle(); continue }
            if (hidden) {
                b.recycle()
                b = try { bare[id] = true; delay(150); picture(view) } finally { bare.remove(id) } ?: return
                if (left > 0) {
                    delay(150)
                    val after = picture(view)?.let { a -> sample(a).also { a.recycle() } }
                    if (pressed(view) || after?.still(before) == false) { b.recycle(); continue }
                }
            }
            if (left > 0 && now?.let { sample(b).covered(it) } == true) { b.recycle(); continue }
            found[id] = withContext(Dispatchers.Default) {
                val all = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
                shapeOf(b.width, b.height, all).also { b.recycle() }
            }
            now?.let { drawn[id] = it } ?: drawn.remove(id)
            sizes[id] = IntSize(view.width, view.height); rough -= id
            return
        }
    }
    private const val TRIES = 5

    private suspend fun picture(view: View): Bitmap? {
        val window = chain(view.context).filterIsInstance<Activity>().firstOrNull()?.window ?: return null
        val at = IntArray(2).also(view::getLocationInWindow)
        val part = android.graphics.Rect(at[0], at[1], at[0] + view.width, at[1] + view.height)
        val whole = window.decorView
        if (part.isEmpty || part.left < 0 || part.top < 0 || part.right > whole.width || part.bottom > whole.height) return null
        return suspendCancellableCoroutine { c -> copy(window, part) { if (c.isActive) c.resume(it) } }
    }

    private fun chain(c: Context) = generateSequence(c) { (it as? ContextWrapper)?.baseContext }
}

/**
 * Another app's widget with its background see-through and the wallpaper blurred behind it as [blur] says. [atRest]: it is on the screen as it is, with
 * nothing moving or over it, so it can be looked at. [look] even without blur, to know what could be blurred.
 */
@Composable
internal fun BlurredWidget(id: Int, blur: WidgetBlur, look: Boolean, view: () -> View?, atRest: () -> Boolean, seen: (Size) -> Seen?, strength: () -> Float, content: @Composable () -> Unit) {
    val rest by rememberUpdatedState(atRest)
    val needed = look || (blur.radius > 0 && blur.area == BlurArea.BACKGROUND) || blur.solid < 100 || blur.outline > 0f
    val solid by rememberUpdatedState(blur.solid)
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    // Out of sight, the window keeps its last picture: often the sheet of the app that was opened, over everything
    if (needed) LaunchedEffect(id, owner) { owner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
        snapshotFlow { rest() to WidgetPlates.version(id) }.collectLatest { (still, _) ->
            if (!still) return@collectLatest
            // widgets draw late, and some change all the time
            delay(if (WidgetPlates.found[id] == null || id in WidgetPlates.rough) 300 else 1200)
            view()?.let { WidgetPlates.look(id, it, solid < 100) }
        }
    } }
    val plate = WidgetPlates.found[id]
    val veil = remember(plate, blur.solid) { Veil.of(plate, blur.solid / 100f) }
    val on = blur.radius > 0 && (blur.area == BlurArea.ALL || (plate != null && (plate.through || veil != null)))
    val come by animateFloatAsState(if (on) 1f else 0f, tween(280), label = "widget blur")
    val density = LocalDensity.current
    Box(
        Modifier.fillMaxSize().onSizeChanged { WidgetPlates.sized(id, it) }.then(
            if (!on) Modifier
            else with(density) {
                val whole = blur.area == BlurArea.ALL
                Modifier.frosted(
                    // without a mask the corners are the user's; with one, they matter only where a stack cuts it
                    blur.radius.dp.roundToPx(), 0f, { Rect(Offset.Zero, it) }, seen, (if (whole) blur.corners else 20).dp.toPx().let { r -> { r } }, if (whole) null else plate?.behind
                ) { if (id in WidgetPlates.bare) 0f else strength() * come }
            }
        )
    ) { Box(if (veil == null || id in WidgetPlates.bare) Modifier else Modifier.fillMaxSize().graphicsLayer { renderEffect = veil }) { content() }; Edge(id, blur, plate) }
}

/** The line around it. It is worked out once for each width. */
@Composable
private fun Edge(id: Int, blur: WidgetBlur, plate: WidgetShape?) {
    val wide = with(LocalDensity.current) { (blur.outline * 1.1f).dp.toPx() }; val colour = colourOf(blur.outlineColour)
    if (wide > 0f && blur.area == BlurArea.ALL) { Box(Modifier.fillMaxSize().border((blur.outline * 1.1f).dp, colour, RoundedCornerShape(blur.corners.dp))); return }
    val line by androidx.compose.runtime.produceState<Bitmap?>(null, plate, wide) { value = if (plate == null || wide <= 0f) null else withContext(Background.dispatcher) { edgeOf(plate.behind, wide) } }
    androidx.compose.runtime.SideEffect { line?.let { WidgetPlates.edges[id] = it to colour.toArgb() } ?: WidgetPlates.edges.remove(id) }
    val mask = line ?: return
    val paint = remember { android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG) }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        // it isn't part of what the app draws, so it is left out while that is looked at
        if (id !in WidgetPlates.bare) drawIntoCanvas { paint.color = colour.toArgb(); it.nativeCanvas.drawBitmap(mask, null, android.graphics.RectF(0f, 0f, size.width, size.height), paint) }
    }
}

/** Background and blur of one widget of another app. It is next to the widget, not over it: that is the preview. */
@Composable
internal fun WidgetBlurPanel(id: Int, title: String, blur: WidgetBlur, style: dev.an_dr.theapps.data.Style, atTop: Boolean, border: BorderStroke?, onChange: (WidgetBlur) -> Unit, onDismiss: () -> Unit) {
    Popup(alignment = if (atTop) Alignment.TopCenter else Alignment.BottomCenter, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp).widthIn(max = 460.dp).fillMaxWidth()
                .then(if (border != null) Modifier.border(border, shape) else Modifier).clip(shape).background(DialogBg).padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Background, blur, outline", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(title, color = TextSecondary, fontSize = 12.sp, maxLines = 1)
                }
                TextButton(onClick = onDismiss) { Text("Done", color = Accent) }
            }
            ToggleRow("As in my style", "“${style.name}”, the one of your home widgets", blur.styled) { onChange(blur.copy(styled = it)) }
            // it stays next to the widget, however much there is to set
            val room = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp * 0.45f
            Column(Modifier.heightIn(max = room).verticalScroll(rememberScrollState())) {
            val ctx = LocalContext.current
            val looked = id in WidgetPlates.found; val plate = WidgetPlates.found[id]
            val wallpaper = remember { Veil.wallpaper(ctx) }
            val readable = remember(plate) { plate?.let { Veil.readable(it.colours, wallpaper) } }
            if (blur.styled) Hint(if (looked && plate == null) "No background found in this widget, so there is nothing for the style to change."
                    else if (plate != null && plate.colours.isEmpty() && style.opacity < 1f) "It has no plain background colour, so it can't be made see-through."
                    else "It takes how see-through the background is, the blur and the outline from that. Its colours and text stay its own.")
            else {
            if (Veil.possible) {
                LabeledSlider("Its background", if (blur.solid >= 100) "As it is" else "${blur.solid}%", blur.solid.toFloat(), 10f..100f) { onChange(blur.copy(solid = it.roundToInt())) }
                if (looked && readable == null) Hint("No plain background colour found in this widget, so it can't be made see-through.")
                else if (readable != null && blur.solid < readable) Hint("Below $readable% its text can be hard to read on your wallpaper.")
                else if (readable != null && blur.solid >= 100) TextButton(onClick = { onChange(blur.copy(solid = readable, radius = if (blur.radius == 0) 24 else blur.radius)) }) { Text("Make it see-through and readable", color = Accent) }
                else Hint("Only the backgrounds get see-through, of any shape. Text and pictures stay solid, and grey text gets stronger.")
            }
            LabeledSlider("Blur", if (blur.radius == 0) "Off" else "${blur.radius} dp", blur.radius.toFloat(), 0f..60f) { onChange(blur.copy(radius = it.roundToInt())) }
            if (blur.radius > 0 && !dev.an_dr.theapps.PictureBlur.on) Hint("Needs access to your wallpaper: System, Wallpaper blur. Without it, it is just see-through.")
            Segments(listOf("Behind its background", "Behind all of it"), blur.area.ordinal) { onChange(blur.copy(area = BlurArea.entries[it])) }
            if (blur.area == BlurArea.ALL) LabeledSlider("Corners", "${blur.corners} dp", blur.corners.toFloat(), 0f..60f) { onChange(blur.copy(corners = it.roundToInt())) }
            else if (looked && plate == null) Hint("No background found in this widget, so nothing is blurred. Behind all of it works for any.")
            else if (plate != null && !plate.through && blur.solid >= 100) Hint("Its background is solid, so no blur can be seen until you make it see-through.")
            LabeledSlider("Outline", if (blur.outline <= 0f) "Off" else "%.1f dp".format(blur.outline), blur.outline, 0f..3f) { onChange(blur.copy(outline = (it * 10).roundToInt() / 10f)) }
            if (blur.outline > 0f) ColourRow("Outline colour", blur.outlineColour) { onChange(blur.copy(outlineColour = it)) }
            }
            }
        }
    }
}

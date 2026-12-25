package com.quickdrawer.app.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.quickdrawer.app.data.BlurArea
import com.quickdrawer.app.data.WidgetBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/** See-through background of a widget: [at] is where it was in a widget of the size [of], with corners of [corner] pixels. */
internal class Plate(private val at: Rect, private val corner: Float, private val of: Size) {
    /** The same distance from the edges in a widget of another size. */
    fun within(size: Size) = Rect(at.left, at.top, size.width - (of.width - at.right), size.height - (of.height - at.bottom))
    /** As a part of the shorter side. */
    val corners get() = corner / at.minDimension
}

/**
 * Finds the background of a widget in its picture, of which [alpha] tells how solid it is at a place. Null if there is
 * none (only text on the wallpaper, or several separate parts) or if nothing can be seen through it.
 */
internal fun plateOf(w: Int, h: Int, alpha: (Int, Int) -> Int): Plate? {
    if (w < 24 || h < 24) return null
    fun samples(l: Int, t: Int, r: Int, b: Int) = (0 until 20).flatMap { y -> (0 until 20).map { x -> alpha(l + (r - l) * (2 * x + 1) / 40, t + (b - t) * (2 * y + 1) / 40) } }
    // most of what is there is the background; a shadow around it is a lot fainter
    val there = samples(0, 0, w, h).filter { it > 7 }.sorted()
    if (there.isEmpty()) return null
    val solid = maxOf(8, there[there.size / 2] / 2)
    fun median(at: (Int) -> Int?) = (1..9).mapNotNull(at).sorted().let { if (it.size < 5) null else it[it.size / 2] }
    val left = median { i -> (h / 4 + h * i / 20).let { y -> (0 until w).firstOrNull { alpha(it, y) >= solid } } } ?: return null
    val right = median { i -> (h / 4 + h * i / 20).let { y -> (w - 1 downTo 0).firstOrNull { alpha(it, y) >= solid } } } ?: return null
    val top = median { i -> (w / 4 + w * i / 20).let { x -> (0 until h).firstOrNull { alpha(x, it) >= solid } } } ?: return null
    val bottom = median { i -> (w / 4 + w * i / 20).let { x -> (h - 1 downTo 0).firstOrNull { alpha(x, it) >= solid } } } ?: return null
    if (right - left < 20 || bottom - top < 20) return null
    val inside = samples(left, top, right + 1, bottom + 1)
    if (inside.count { it >= solid } < inside.size * 0.85f || inside.count { it in solid..242 } < inside.size * 0.3f) return null
    // a round corner of radius r starts 0.29 r in from the corner of the box
    val half = minOf(right - left, bottom - top) / 2
    fun cut(x: Int, dx: Int, y: Int, dy: Int) = (0..half).firstOrNull { alpha(x + dx * it, y + dy * it) >= solid } ?: 0
    val cuts = listOf(cut(left, 1, top, 1), cut(right, -1, top, 1), cut(left, 1, bottom, -1), cut(right, -1, bottom, -1)).sorted()
    return Plate(Rect(left.toFloat(), top.toFloat(), right + 1f, bottom + 1f), (cuts[1] / 0.2929f).coerceAtMost(half.toFloat()), Size(w.toFloat(), h.toFloat()))
}

/** What is known about the backgrounds of other apps' widgets. Android doesn't tell, so they are looked at. */
internal object WidgetPlates {
    /** By widget; null = looked at, and there is none to see through. */
    val found = mutableStateMapOf<Int, Plate?>()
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

    /** Looks at widget [id], which has to be on the screen with nothing over it. */
    suspend fun look(id: Int, view: View) {
        val window = chain(view.context).filterIsInstance<Activity>().firstOrNull()?.window ?: return
        val at = IntArray(2).also(view::getLocationInWindow)
        val part = android.graphics.Rect(at[0], at[1], at[0] + view.width, at[1] + view.height)
        val whole = window.decorView
        if (part.isEmpty || part.left < 0 || part.top < 0 || part.right > whole.width || part.bottom > whole.height) return
        val picture = suspendCancellableCoroutine<Bitmap?> { c -> copy(window, part) { if (c.isActive) c.resume(it) } } ?: return
        found[id] = withContext(Dispatchers.Default) {
            val w = picture.width; val h = picture.height
            val all = IntArray(w * h).also { picture.getPixels(it, 0, w, 0, 0, w, h) }
            picture.recycle()
            plateOf(w, h) { x, y -> all[y * w + x] ushr 24 }
        }
    }

    private fun chain(c: Context) = generateSequence(c) { (it as? ContextWrapper)?.baseContext }
}

/**
 * Another app's widget with the wallpaper blurred behind it as [blur] says. [atRest]: it is on the screen as it is, with
 * nothing moving or over it, so it can be looked at. [look] even without blur, to know what could be blurred.
 */
@Composable
internal fun BlurredWidget(id: Int, blur: WidgetBlur, look: Boolean, view: () -> View?, atRest: () -> Boolean, seen: (Size) -> Seen?, strength: () -> Float, content: @Composable () -> Unit) {
    val rest by rememberUpdatedState(atRest)
    val needed = look || (blur.radius > 0 && blur.area == BlurArea.BACKGROUND)
    if (needed) LaunchedEffect(id) {
        snapshotFlow { rest() to WidgetPlates.version(id) }.collectLatest { (still, _) ->
            if (!still) return@collectLatest
            // widgets draw late, and some change all the time
            delay(if (WidgetPlates.found[id] == null) 300 else 1200)
            view()?.let { WidgetPlates.look(id, it) }
        }
    }
    val plate = WidgetPlates.found[id]
    val on = blur.radius > 0 && (blur.area == BlurArea.ALL || plate != null)
    val come by animateFloatAsState(if (on) 1f else 0f, tween(280), label = "widget blur")
    val density = LocalDensity.current
    Box(
        Modifier.fillMaxSize().then(
            if (!on) Modifier
            else with(density) {
                val whole = blur.area == BlurArea.ALL
                Modifier.frosted(
                    blur.radius.dp.roundToPx(), plate?.corners ?: 0f, { if (whole) Rect(Offset.Zero, it) else plate?.within(it) ?: Rect.Zero },
                    seen, if (whole) blur.corners.dp.toPx() else null
                ) { strength() * come }
            }
        )
    ) { content() }
}

/** Blur behind one widget of another app. It is next to the widget, not over it: that is the preview. */
@Composable
internal fun WidgetBlurPanel(id: Int, title: String, blur: WidgetBlur, atTop: Boolean, border: BorderStroke?, onChange: (WidgetBlur) -> Unit, onDismiss: () -> Unit) {
    Popup(alignment = if (atTop) Alignment.TopCenter else Alignment.BottomCenter, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp).widthIn(max = 460.dp).fillMaxWidth()
                .then(if (border != null) Modifier.border(border, shape) else Modifier).clip(shape).background(DialogBg).padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Blur behind the widget", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(title, color = TextSecondary, fontSize = 12.sp, maxLines = 1)
                }
                TextButton(onClick = onDismiss) { Text("Done", color = Accent) }
            }
            LabeledSlider("Blur", if (blur.radius == 0) "Off" else "${blur.radius} dp", blur.radius.toFloat(), 0f..60f) { onChange(blur.copy(radius = it.roundToInt())) }
            Segments(listOf("Its background", "Whole widget"), blur.area.ordinal) { onChange(blur.copy(area = BlurArea.entries[it])) }
            if (blur.area == BlurArea.ALL) LabeledSlider("Corners", "${blur.corners} dp", blur.corners.toFloat(), 0f..60f) { onChange(blur.copy(corners = it.roundToInt())) }
            else if (id in WidgetPlates.found && WidgetPlates.found[id] == null) Hint("No see-through background found in this widget, so nothing is blurred. Whole widget works for any.")
            else Hint("Only where the widget has a see-through background, found by looking at it.")
        }
    }
}

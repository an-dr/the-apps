package me.agramakov.theapps.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import androidx.core.view.drawToBitmap

/**
 * Widget [id] as a picture, for when it is carried or an app closes into it. A widget that draws itself into a picture
 * leaves out its round corners, as Android cuts those off on the screen only; [corner] are the ones of its place there.
 * Null if it can't be drawn that way.
 */
internal fun pictureOfWidget(view: View, id: Int, corner: Float): Bitmap? = runCatching {
    val raw = view.drawToBitmap()
    val all = RectF(0f, 0f, raw.width.toFloat(), raw.height.toFloat())
    val out = Bitmap.createBitmap(raw.width, raw.height, Bitmap.Config.ARGB_8888)
    // seen on the screen before: that is its outline, whatever shape it has
    WidgetPlates.found[id]?.let { seen ->
        val c = Canvas(out)
        // a mask is filled with what the paint has
        c.drawBitmap(seen.outline, null, all, Paint(Paint.FILTER_BITMAP_FLAG).apply { shader = BitmapShader(raw, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) })
        WidgetPlates.edges[id]?.let { (line, colour) -> c.drawBitmap(line, null, all, Paint(Paint.FILTER_BITMAP_FLAG).apply { color = colour }) }
        return@runCatching out
    }
    val shape = Path().apply { addRoundRect(all, corner, corner, Path.Direction.CW) }
    val own = roundPart(view, view, 0f, 0f)
    if (own != null) {
        // only the corners go: there may be something beside the background
        val corners = Path().apply { addRect(own.first, Path.Direction.CW); op(Path().apply { addRoundRect(own.first, own.second, own.second, Path.Direction.CW) }, Path.Op.DIFFERENCE) }
        shape.op(corners, Path.Op.DIFFERENCE)
    }
    out.also {
        Canvas(it).drawPath(shape, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(raw, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) })
    }
}.getOrNull()

/** The outermost part that covers most of the widget and is cut to a round shape, with the radius of that. */
private fun roundPart(v: View, root: View, x: Float, y: Float): Pair<RectF, Float>? {
    if (v.visibility != View.VISIBLE || v.width < root.width * 0.7f || v.height < root.height * 0.7f) return null
    if (v.clipToOutline) {
        val o = Outline(); v.outlineProvider?.getOutline(v, o); val r = android.graphics.Rect()
        if (o.getRect(r) && o.radius > 0f) return RectF(r).apply { offset(x, y) } to o.radius
    }
    return (v as? ViewGroup)?.children?.firstNotNullOfOrNull { roundPart(it, root, x + it.left - v.scrollX, y + it.top - v.scrollY) }
}

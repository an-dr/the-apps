package me.agramakov.theapps.ui

import android.app.WallpaperManager
import android.content.Context
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.luminance

/** Makes the background of a finished picture see-through and leaves what is on it, by colour. For widgets of other apps. */
internal object Veil {
    val possible get() = Build.VERSION.SDK_INT >= 33

    /**
     * ground: the colour of the background at each place, in steps of cell; keep: how much of it stays. What differs from
     * the background there and close by stays solid. Grey text gets further away from its background the less there is of
     * that: it would be the first to drown in the wallpaper.
     */
    @androidx.annotation.VisibleForTesting internal var code = """
uniform shader content;
uniform shader ground;
uniform float cell;
uniform float keep;
float most(float3 v) { return max(v.r, max(v.g, v.b)); }
half4 main(float2 p) {
    float4 c = float4(content.eval(p));
    if (c.a < 0.004) return half4(c);
    float3 rgb = c.rgb / c.a;
    float3 back = float3(ground.eval(p).rgb);
    float3 back1 = float3(ground.eval(p + float2(cell, 0.0)).rgb);
    float3 back2 = float3(ground.eval(p - float2(cell, 0.0)).rgb);
    float3 back3 = float3(ground.eval(p + float2(0.0, cell)).rgb);
    float3 back4 = float3(ground.eval(p - float2(0.0, cell)).rgb);
    float off = min(most(abs(rgb - back)), min(min(most(abs(rgb - back1)), most(abs(rgb - back2))), min(most(abs(rgb - back3)), most(abs(rgb - back4)))));
    float same = 1.0 - smoothstep(0.03, 0.15, off);
    float grey = 1.0 - smoothstep(0.10, 0.25, most(rgb) - min(rgb.r, min(rgb.g, rgb.b)));
    float3 eye = float3(0.299, 0.587, 0.114);
    float l = dot(rgb, eye);
    float b = dot(back, eye);
    float n = clamp(abs(l - b) / max(l > b ? 1.0 - b : b, 0.01), 0.001, 1.0);
    float3 further = clamp(back + (rgb - back) * pow(n, 0.6 * (keep - 1.0)), 0.0, 1.0);
    rgb = mix(rgb, further, grey * (1.0 - same));
    float a = c.a * (1.0 - (1.0 - keep) * same);
    return half4(half3(rgb * a), half(a));
}"""

    /** Null if this Android can't, or if there is nothing to do. */
    fun of(shape: WidgetShape?, keep: Float): RenderEffect? {
        if (Build.VERSION.SDK_INT < 33 || shape?.ground == null || keep >= 1f) return null
        return runCatching { make(shape, keep) }.getOrNull()
    }

    @androidx.annotation.RequiresApi(33)
    internal fun shader(shape: WidgetShape, keep: Float) = RuntimeShader(code).apply {
        val clamp = android.graphics.Shader.TileMode.CLAMP
        setInputShader("ground", android.graphics.BitmapShader(shape.ground!!, clamp, clamp).apply {
            filterMode = android.graphics.BitmapShader.FILTER_MODE_NEAREST
            setLocalMatrix(android.graphics.Matrix().apply { setScale(shape.cell.toFloat(), shape.cell.toFloat()) })
        })
        setFloatUniform("cell", shape.cell.toFloat())
        setFloatUniform("keep", keep)
    }

    @androidx.annotation.VisibleForTesting
    internal var make: (WidgetShape, Float) -> RenderEffect? = { shape, keep ->
        if (Build.VERSION.SDK_INT < 33) null else android.graphics.RenderEffect.createRuntimeShaderEffect(shader(shape, keep), "content").asComposeRenderEffect()
    }

    /** The same for a [picture] that is drawn on a hardware canvas. */
    fun paint(picture: android.graphics.Bitmap, shape: WidgetShape?, keep: Float): android.graphics.Paint? {
        if (Build.VERSION.SDK_INT < 33 || shape?.ground == null || keep >= 1f) return null
        return runCatching {
            val clamp = android.graphics.Shader.TileMode.CLAMP
            android.graphics.Paint().apply { shader = shader(shape, keep).apply { setInputShader("content", android.graphics.BitmapShader(picture, clamp, clamp)) } }
        }.getOrNull()
    }

    /** Main colours of the wallpaper; none if Android doesn't tell. */
    fun wallpaper(ctx: Context): List<Color> {
        if (Build.VERSION.SDK_INT < 27) return emptyList()
        val c = runCatching { WallpaperManager.getInstance(ctx).getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull() ?: return emptyList()
        return listOfNotNull(c.primaryColor, c.secondaryColor, c.tertiaryColor).map { Color(it.toArgb()) }
    }

    /** Of several backgrounds, the most delicate one counts. */
    fun readable(backs: List<Int>, behind: List<Color>): Int? = backs.maxOfOrNull { readable(it, behind) }

    /**
     * Percent of a background of the colour [back] that has to stay for its text to be easy to read over each of [behind].
     * The text is taken to be white on dark and black on light backgrounds.
     */
    fun readable(back: Int, behind: List<Color>): Int {
        val b = Color(back or (0xFF shl 24)); val dark = b.luminance() < 0.18f
        fun fine(keep: Int) = behind.all { w ->
            // mixed the way the screen does it, not the way it looks even (lerp)
            fun mix(x: Float, y: Float) = x + (y - x) * keep / 100f
            val l = Color(mix(w.red, b.red), mix(w.green, b.green), mix(w.blue, b.blue)).luminance()
            (if (dark) 1.05f / (l + 0.05f) else (l + 0.05f) / 0.05f) >= 6f
        }
        return (40..95 step 5).firstOrNull(::fine) ?: 95
    }
}

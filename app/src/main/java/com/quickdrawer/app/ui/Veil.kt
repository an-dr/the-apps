package com.quickdrawer.app.ui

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
     * [back] is the colour of the background, keep how much of it stays. What differs from it stays solid. Grey text gets
     * further away from the background the less there is of that: it would be the first to drown in the wallpaper.
     */
    @androidx.annotation.VisibleForTesting internal var code = """
uniform shader content;
uniform float3 back;
uniform float keep;
half4 main(float2 p) {
    float4 c = float4(content.eval(p));
    if (c.a < 0.004) return half4(c);
    float3 rgb = c.rgb / c.a;
    float3 off = abs(rgb - back);
    float same = 1.0 - smoothstep(0.03, 0.15, max(off.r, max(off.g, off.b)));
    float grey = 1.0 - smoothstep(0.10, 0.25, max(rgb.r, max(rgb.g, rgb.b)) - min(rgb.r, min(rgb.g, rgb.b)));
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
    fun of(back: Int, keep: Float): RenderEffect? {
        if (Build.VERSION.SDK_INT < 33 || keep >= 1f) return null
        return runCatching { make(back, keep) }.getOrNull()
    }

    @androidx.annotation.RequiresApi(33)
    internal fun shader(back: Int, keep: Float) = RuntimeShader(code).apply {
        setFloatUniform("back", (back shr 16 and 255) / 255f, (back shr 8 and 255) / 255f, (back and 255) / 255f)
        setFloatUniform("keep", keep)
    }

    @androidx.annotation.VisibleForTesting
    internal var make: (Int, Float) -> RenderEffect? = { back, keep ->
        if (Build.VERSION.SDK_INT < 33) null else android.graphics.RenderEffect.createRuntimeShaderEffect(shader(back, keep), "content").asComposeRenderEffect()
    }

    /** The same for a [picture] that is drawn on a hardware canvas. */
    fun paint(picture: android.graphics.Bitmap, back: Int?, keep: Float): android.graphics.Paint? {
        if (Build.VERSION.SDK_INT < 33 || back == null || keep >= 1f) return null
        return runCatching {
            val clamp = android.graphics.Shader.TileMode.CLAMP
            android.graphics.Paint().apply { shader = shader(back, keep).apply { setInputShader("content", android.graphics.BitmapShader(picture, clamp, clamp)) } }
        }.getOrNull()
    }

    /** Main colours of the wallpaper; none if Android doesn't tell. */
    fun wallpaper(ctx: Context): List<Color> {
        if (Build.VERSION.SDK_INT < 27) return emptyList()
        val c = runCatching { WallpaperManager.getInstance(ctx).getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull() ?: return emptyList()
        return listOfNotNull(c.primaryColor, c.secondaryColor, c.tertiaryColor).map { Color(it.toArgb()) }
    }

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

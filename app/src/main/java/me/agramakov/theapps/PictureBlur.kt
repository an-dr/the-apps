package me.agramakov.theapps

import android.app.WallpaperManager
import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RectF
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import me.agramakov.theapps.data.HomeStore
import me.agramakov.theapps.data.PictureFit
import me.agramakov.theapps.ui.Background
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.ceil
import kotlin.math.sqrt

/** The wallpaper as a picture. [parts]: what of it is on an upright and on a turned screen, as fractions; null = not known. [zoom]: how much Android enlarges it. */
class WallpaperPicture(val image: Bitmap, private val parts: List<List<Float>?>, private val zoom: Float) {
    /** From the picture to a screen of this size. */
    fun onScreen(w: Int, h: Int, fit: PictureFit): Matrix {
        val iw = image.width.toFloat(); val ih = image.height.toFloat()
        val part = parts.getOrNull(if (w > h) 1 else 0)?.let { RectF(it[0] * iw, it[1] * ih, it[2] * iw, it[3] * ih) } ?: RectF(0f, 0f, iw, ih)
        // it fills the screen; what is too wide is for moving along with the pages, and starts at the left
        val s = maxOf(w / part.width(), h / part.height())
        return Matrix().apply {
            setTranslate(-part.left, -part.top - (part.height() - h / s) / 2); postScale(s, s)
            postScale(zoom * fit.zoom, zoom * fit.zoom, w / 2f, h / 2f); postTranslate(fit.x * w, fit.y * h)
        }
    }
}

/**
 * The wallpaper is read once, blurred, and shown behind things like through a window. That needs access to it, and one that
 * is a picture; without either, things are just see-through. Android could blur what is behind a window itself, but it
 * takes all of that away as soon as there are more than ten such things on the screen, and stops in battery saver.
 */
object PictureBlur {
    enum class State { READING, READY, LIVE, NO_ACCESS, FAILED }

    var state by mutableStateOf(State.READING)
        private set
    /** More about [state], for settings. */
    var about by mutableStateOf("")
        private set
    var picture by mutableStateOf<WallpaperPicture?>(null)
        private set
    val on get() = picture != null
    /** The user is lining it up with the real wallpaper. */
    var aligning by mutableStateOf(false)

    /** Best first. */
    internal var readers: List<WallpaperReader> = listOf(ShizukuReader, FilesReader)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @Serializable
    private class Saved(val id: Int, val by: String, val parts: List<List<Float>?>)

    private fun file(ctx: Context) = File(ctx.noBackupFilesDir, "wallpaper")
    private fun notes(ctx: Context) = File(ctx.noBackupFilesDir, "wallpaper.json")
    private var shownId = 0
    private var job: Job? = null

    /** Reads the wallpaper if it is a new one, or in any case if [again]. */
    fun refresh(ctx: Context, again: Boolean = false) {
        val app = ctx.applicationContext; val before = job
        job = scope.launch { before?.join(); load(app, again) }
    }

    /** For tests: as after installing. */
    internal fun forget() { job?.cancel(); shownId = 0; drop(State.READING, "") }

    private fun drop(s: State, text: String) {
        if (picture == null && state == s && about == text) return
        picture = null; state = s; about = text; startOver()
    }

    private suspend fun load(ctx: Context, again: Boolean) {
        val wm = WallpaperManager.getInstance(ctx)
        val live = runCatching { wm.wallpaperInfo }.getOrNull()
        if (live != null) return drop(State.LIVE, runCatching { live.loadLabel(ctx.packageManager).toString() }.getOrDefault(""))
        val id = runCatching { wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM) }.getOrDefault(0)
        if (!again && id == shownId && (picture != null || state == State.FAILED)) return
        val saved = if (again) null else withContext(Background.dispatcher) { runCatching { Json.decodeFromString(Saved.serializer(), notes(ctx).readText()) }.getOrNull()?.takeIf { it.id == id && file(ctx).exists() } }
        if (saved == null) { if (readers.none { it.allowed(ctx) }) return drop(State.NO_ACCESS, ""); drop(State.READING, "") }
        var why = "it isn't a picture"
        val got = withContext(Background.dispatcher) {
            val s = saved ?: readers.filter { it.allowed(ctx) }.firstNotNullOfOrNull { r -> runCatching { take(ctx, r, id) }.onFailure { why = "${r.title}: ${it.cause ?: it}" }.getOrNull() }
            s?.let { runCatching { decode(ctx, it) }.onFailure { e -> why = "$e" }.getOrNull()?.to(it.by) }
        }
        shownId = id
        if (got == null) return drop(State.FAILED, why)
        startOver(); picture = got.first; state = State.READY; about = got.second
    }

    private fun long(ctx: Context) = ctx.resources.displayMetrics.let { maxOf(it.widthPixels, it.heightPixels) }

    private fun take(ctx: Context, r: WallpaperReader, id: Int): Saved? {
        val screen = Point().also { @Suppress("DEPRECATION") ctx.getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(0).getRealSize(it) }
        val short = minOf(screen.x, screen.y); val long = maxOf(screen.x, screen.y)
        val parts = r.read(ctx, file(ctx), listOf(Point(short, long), Point(long, short))) ?: return null
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(file(ctx).path, it) }
        if (size.outWidth <= 0) return null
        val w = size.outWidth.toFloat(); val h = size.outHeight.toFloat()
        return Saved(id, r.title, parts.map { p -> p?.takeIf { !it.isEmpty }?.let { listOf(it.left / w, it.top / h, it.right / w, it.bottom / h) } })
            .also { notes(ctx).writeText(Json.encodeToString(Saved.serializer(), it)) }
    }

    private fun decode(ctx: Context, s: Saved): WallpaperPicture {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(file(ctx).path, o)
        o.inJustDecodeBounds = false; o.inSampleSize = 1; while (o.outHeight / (o.inSampleSize * 2) >= long(ctx)) o.inSampleSize *= 2
        return WallpaperPicture(BitmapFactory.decodeFile(file(ctx).path, o) ?: error("Not a picture"), s.parts, systemZoom())
    }

    /** Phones may show the wallpaper a little enlarged, to have something to zoom out to. */
    private fun systemZoom(): Float = if (Build.VERSION.SDK_INT < 29) 1f else runCatching {
        val r = Resources.getSystem(); @Suppress("DiscouragedApi") r.getFloat(r.getIdentifier("config_wallpaperMaxScale", "dimen", "android"))
    }.getOrDefault(1f).takeIf { it in 1f..1.5f } ?: 1f

    /** Blurred wallpaper for a screen, [small] times smaller than that. */
    class Blurred(val image: Bitmap, val small: Int) { val shader = android.graphics.BitmapShader(image, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP) }

    private data class Key(val radius: Int, val w: Int, val h: Int, val fit: PictureFit)
    private val made = mutableStateMapOf<Key, Blurred>()
    /** When each was last asked for. */
    private val used = HashMap<Key, Long>()
    private val making = HashSet<Key>()
    private var clock = 0L
    /** Another wallpaper: what is being made of the old one isn't waited for. */
    private fun startOver() { made.clear(); making.clear() }

    /** Read while drawing. If it isn't there yet, it will be drawn again with it. */
    fun blurred(radius: Int, w: Int, h: Int): Blurred? {
        val p = picture ?: return null
        val k = Key(radius, w, h, HomeStore.layout.pictureFit); used[k] = ++clock
        made[k]?.let { return it }
        if (making.add(k)) scope.launch {
            val b = withContext(Background.dispatcher) { runCatching { make(p, k) }.getOrNull() }
            if (picture !== p) return@launch
            making -= k
            if (b == null) return@launch
            made[k] = b
            if (made.size > 8) made.keys.minByOrNull { used[it] ?: 0 }?.let { made -= it; used -= it }
        }
        // while a slider moves, the last one is better than none
        return made.entries.filter { it.key.w == w && it.key.h == h }.maxByOrNull { used[it.key] ?: 0 }?.value
    }

    private fun make(p: WallpaperPicture, k: Key): Blurred {
        // Android's blur of the same radius is as soft as this
        val sigma = k.radius * 0.57735f
        var small = 2; while (small < 16 && sigma / (small * 2) >= 3f) small *= 2
        var b = Bitmap.createBitmap(ceil(k.w / 2f).toInt(), ceil(k.h / 2f).toInt(), Bitmap.Config.ARGB_8888)
        Canvas(b).drawBitmap(p.image, p.onScreen(k.w, k.h, k.fit).apply { postScale(0.5f, 0.5f) }, Paint(Paint.FILTER_BITMAP_FLAG))
        var s = 2
        while (s < small) { b = Bitmap.createScaledBitmap(b, ceil(b.width / 2f).toInt(), ceil(b.height / 2f).toInt(), true); s *= 2 }
        val w = b.width; val h = b.height; val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        soften(px, w, h, sigma / small)
        return Blurred(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888), small)
    }

    /** Three times the mean of the neighbours is as good as a real Gaussian blur. */
    internal fun soften(px: IntArray, w: Int, h: Int, sigma: Float) {
        val r = ((sqrt(4 * sigma * sigma + 1) - 1) / 2 + 0.5f).toInt()
        if (r < 1) return
        val line = IntArray(maxOf(w, h))
        repeat(3) {
            for (y in 0 until h) mean(px, line, y * w, 1, w, r)
            for (x in 0 until w) mean(px, line, x, w, h, r)
        }
    }

    private fun mean(px: IntArray, line: IntArray, from: Int, step: Int, n: Int, r: Int) {
        for (i in 0 until n) line[i] = px[from + i * step]
        var red = 0; var green = 0; var blue = 0; val of = 2 * r + 1
        for (i in -r..r) { val c = line[i.coerceIn(0, n - 1)]; red += c shr 16 and 255; green += c shr 8 and 255; blue += c and 255 }
        for (i in 0 until n) {
            px[from + i * step] = (0xFF shl 24) or ((red + r) / of shl 16) or ((green + r) / of shl 8) or ((blue + r) / of)
            val a = line[(i + r + 1).coerceAtMost(n - 1)]; val b = line[(i - r).coerceAtLeast(0)]
            red += (a shr 16 and 255) - (b shr 16 and 255); green += (a shr 8 and 255) - (b shr 8 and 255); blue += (a and 255) - (b and 255)
        }
    }
}

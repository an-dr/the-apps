package me.agramakov.theapps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Point
import android.graphics.Rect
import android.os.Bundle
import android.os.Looper
import android.os.ParcelFileDescriptor
import androidx.core.view.drawToBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import me.agramakov.theapps.data.HomeItem
import me.agramakov.theapps.data.HomeLayout
import me.agramakov.theapps.data.HomeStore
import me.agramakov.theapps.data.PictureFit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File
import kotlin.math.abs

/** The wallpaper blurred by the app itself. */
@RunWith(AndroidJUnit4::class)
class PictureBlurTest {
    private val ctx get() = Phone.ctx
    @Before fun start() = Phone.reset()
    @After fun end() = Phone.reset()

    /** Red on the left, blue on the right. */
    private fun wallpaper(w: Int, h: Int) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
        val c = Canvas(it); c.drawColor(Color.BLUE); c.drawRect(0f, 0f, w / 2f, h.toFloat(), Paint().apply { color = Color.RED })
    }
    private fun File.put(b: Bitmap) = outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    private inner class Fake(var may: Boolean = true, val image: Bitmap? = wallpaper(400, 800), val parts: List<Rect?> = listOf(null, null)) : WallpaperReader {
        override val title = "Fake"; var reads = 0
        override fun allowed(ctx: Context) = may
        override fun read(ctx: Context, to: File, sizes: List<Point>): List<Rect?>? { reads++; to.put(image ?: return null); return parts }
    }

    private fun idle() = repeat(10) { shadowOf(Looper.getMainLooper()).idle() }
    private fun use(r: WallpaperReader) { PictureBlur.readers = listOf(r); PictureBlur.refresh(ctx); idle() }

    @Test fun readsTheWallpaperOnce() {
        val f = Fake(may = false); use(f); assertEquals(PictureBlur.State.NO_ACCESS, PictureBlur.state); assertFalse(PictureBlur.on)
        f.may = true; PictureBlur.refresh(ctx); idle(); assertEquals(PictureBlur.State.READY, PictureBlur.state); assertEquals("Fake", PictureBlur.about); assertEquals(1, f.reads)
        PictureBlur.refresh(ctx); idle(); assertEquals(1, f.reads)
        // the app was started anew: the copy is still there, even without access
        PictureBlur.forget(); assertFalse(PictureBlur.on)
        f.may = false; use(f); assertTrue(PictureBlur.on); assertEquals(1, f.reads)
        f.may = true; PictureBlur.refresh(ctx, again = true); idle(); assertEquals(2, f.reads); assertTrue(PictureBlur.on)
        use(Fake(image = null)); PictureBlur.refresh(ctx, again = true); idle(); assertEquals(PictureBlur.State.FAILED, PictureBlur.state)
        val none = Fake(image = null); PictureBlur.readers = listOf(none); PictureBlur.refresh(ctx); idle(); assertEquals(0, none.reads) // not over and over
        PictureBlur.readers = listOf(object : WallpaperReader { override val title = "Bad"; override fun allowed(ctx: Context) = true; override fun read(ctx: Context, to: File, sizes: List<Point>) = throw IllegalStateException("no") })
        PictureBlur.refresh(ctx, again = true); idle(); assertTrue(PictureBlur.about, PictureBlur.about.startsWith("Bad:"))
    }

    @Test fun isPutWhereAndroidPutsIt() {
        fun at(p: WallpaperPicture, w: Int, h: Int, x: Float, y: Float, fit: PictureFit = PictureFit()) = floatArrayOf(x, y).also { p.onScreen(w, h, fit).mapPoints(it) }.toList()
        val wide = wallpaper(1000, 800)
        // fills the height, the left side first
        assertEquals(listOf(0f, 0f), at(WallpaperPicture(wide, listOf(null, null), 1f), 400, 1600, 0f, 0f)); assertEquals(listOf(400f, 1600f), at(WallpaperPicture(wide, listOf(null, null), 1f), 400, 1600, 200f, 800f))
        // the part that Android names, for each way up
        val parts = WallpaperPicture(wide, listOf(listOf(0.5f, 0f, 0.7f, 1f), listOf(0f, 0.25f, 1f, 0.75f)), 1f)
        assertEquals(0f, at(parts, 400, 1600, 500f, 0f)[0], 0.01f); assertEquals(400f, at(parts, 400, 1600, 700f, 0f)[0], 0.01f); assertEquals(0f, at(parts, 2000, 800, 0f, 200f)[1], 0.01f)
        // enlarged from the middle, and corrected by hand
        val big = WallpaperPicture(wide, listOf(null, null), 1.1f); assertEquals(200f, at(big, 400, 1600, 100f, 400f)[0], 0.01f); assertEquals(-20f, at(big, 400, 1600, 0f, 0f)[0], 0.01f)
        assertEquals(240f, at(big, 400, 1600, 100f, 400f, PictureFit(1.2f, 0.1f, 0f))[0], 0.01f)
    }

    @Test fun blurIsSoftAndKeepsTheColours() {
        val px = IntArray(101 * 5) { i -> if ((i % 101) < 50) Color.RED else Color.BLUE }; PictureBlur.soften(px, 101, 5, 5f)
        fun red(x: Int) = Color.red(px[2 * 101 + x])
        assertEquals(255, red(5)); assertEquals(0, red(95)); assertTrue("${red(50)}", red(50) in 110..145)
        assertTrue((10..90).all { red(it) <= red(it - 1) }); assertTrue("${red(45)}", red(45) in 195..225) // one sigma from the edge: 84% of it
        val same = px.copyOf(); PictureBlur.soften(px, 101, 5, 0.1f); assertTrue(px.contentEquals(same))
        use(Fake()); assertNull(PictureBlur.blurred(30, 200, 400)); idle(); val b = PictureBlur.blurred(30, 200, 400)!!; assertEquals(4, b.small); assertEquals(50, b.image.width)
        // another wallpaper while the last one is still being blurred
        assertTrue(PictureBlur.blurred(31, 200, 400) === b); PictureBlur.forget(); PictureBlur.refresh(ctx); for (i in 1..50) if (!PictureBlur.on) shadowOf(Looper.getMainLooper()).runOneTask()
        PictureBlur.blurred(31, 200, 400); idle(); assertNotNull(PictureBlur.blurred(31, 200, 400)); PictureBlur.blurred(30, 200, 400); idle()
        val c = PictureBlur.blurred(30, 200, 400)!!; assertFalse(c === b)
        // another strength: the old one until it is ready; and only a few are kept
        assertTrue(PictureBlur.blurred(60, 200, 400) === c); idle(); assertFalse(PictureBlur.blurred(60, 200, 400) === c)
        for (r in 1..12) { PictureBlur.blurred(r, 200, 400); idle() }; assertNotNull(PictureBlur.blurred(12, 200, 400))
    }

    /** What the phone's wallpaper service looks like from outside. */
    @Suppress("unused", "UNUSED_PARAMETER") class Service(private val file: File) {
        var asked = ""
        fun getWallpaperWithFeature(who: String, part: String?, back: Any?, which: Int, more: Bundle, user: Int, cropped: Boolean): ParcelFileDescriptor? { asked = "$who $part $which $user $cropped"; return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY) }
        fun getBitmapCrops(sizes: List<Point>, which: Int, original: Boolean, user: Int) = sizes.map { Rect(0, 0, it.x, it.y) }
    }

    @Test fun shizukuReadsAsTheShell() {
        assertFalse(ShizukuReader.running() || ShizukuReader.allowed(ctx) || ShizukuReader.installed(ctx)); ShizukuReader.ask()
        val f = File(ctx.cacheDir, "w.png").also { it.put(wallpaper(40, 80)) }; val s = Service(f); val real = ShizukuReader.service
        try {
            ShizukuReader.service = { s }; val to = File(ctx.cacheDir, "copy"); val parts = ShizukuReader.read(ctx, to, listOf(Point(4, 8), Point(8, 4)))
            assertEquals("com.android.shell null 1 0 true", s.asked); assertEquals(listOf(Rect(0, 0, 4, 8), Rect(0, 0, 8, 4)), parts); assertEquals(f.length(), to.length())
            ShizukuReader.service = { Any() }; assertTrue(runCatching { ShizukuReader.read(ctx, to, emptyList()) }.isFailure)
        } finally { ShizukuReader.service = real }
        assertFalse(FilesReader.allowed(ctx)); assertTrue(runCatching { FilesReader.read(ctx, File(ctx.cacheDir, "x"), listOf(Point(1, 2))) }.getOrNull().let { it == null || it.size == 1 })
    }
}

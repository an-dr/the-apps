package me.agramakov.theapps.data

import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.os.UserManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import me.agramakov.theapps.Phone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    @Before fun start() = Phone.reset()
    private fun load(force: Boolean = false) = Phone.watched { runBlocking { AppRepository.getApps(Phone.ctx, force) } }

    @Test fun listsAppsByNameWithTheirGroup() {
        Phone.installSome()
        Phone.install("com.video", "Video", ApplicationInfo.CATEGORY_VIDEO)
        Phone.install("com.photo", "Photo", ApplicationInfo.CATEGORY_IMAGE)
        Phone.install("com.news", "News", ApplicationInfo.CATEGORY_NEWS)
        Phone.install("com.office", "Office", ApplicationInfo.CATEGORY_PRODUCTIVITY)
        val apps = load()
        assertEquals(apps.map { it.label }.sortedBy { it.lowercase() }, apps.map { it.label })
        val group = apps.associate { it.label to it.defaultCategoryId }
        assertEquals("social", group["Chat"]); assertEquals("media", group["Music"]); assertEquals("games", group["Chess"])
        assertTrue(apps === load())
        assertEquals(apps, AppRepository.apps.value)
    }

    @Test fun refreshFindsNewApps() {
        Phone.installSome(); val before = load().size
        Phone.install("com.new", "New")
        assertEquals(before, load().size)
        assertEquals(before + 1, load(force = true).size)
    }

    @Test fun workAppsAreListedSeparatelyAndGreyWhenPaused() {
        Phone.install("com.mail", "Mail")
        Phone.addWorkProfile(); Phone.installWork("com.mail", "Mail")
        val apps = load().filter { it.label == "Mail" }
        assertEquals(setOf("com.mail", "com.mail@work"), apps.map { it.owner }.toSet())
        assertFalse(apps.any { it.paused })
        Phone.ctx.getSystemService(UserManager::class.java).requestQuietModeEnabled(true, Phone.workUser)
        assertEquals(listOf("com.mail@work"), load(force = true).filter { it.paused }.map { it.owner })
    }

    @Test fun tellsWhetherAnAppIsStillInstalled() {
        Phone.install("com.mail", "Mail")
        assertTrue(AppRepository.isInstalled(Phone.ctx, "com.mail/X"))
        assertFalse(AppRepository.isInstalled(Phone.ctx, "com.gone/X"))
        assertFalse(AppRepository.isInstalled(Phone.ctx, "com.mail/X@work"))
        Phone.addWorkProfile(); Phone.installWork("com.mail", "Mail")
        assertTrue(AppRepository.isInstalled(Phone.ctx, "com.mail/X@work"))
        assertFalse(AppRepository.isInstalled(Phone.ctx, "com.gone/X@work"))
    }

    @Test fun glyphKeepsTheLogoAndDropsTheBackground() {
        val icon = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        Canvas(icon).run { drawColor(Color.BLUE); drawCircle(32f, 32f, 14f, Paint().apply { color = Color.WHITE }) }
        val g = IconGlyph.glyph(ColorDrawable(Color.BLUE), icon, 64)
        assertEquals(0, Color.alpha(g.getPixel(1, 1)))
        assertTrue(Color.alpha(g.getPixel(32, 32)) > 200)
        assertNotNull(IconGlyph.glyph(ColorDrawable(Color.BLUE), icon, 32))
    }

    @Test fun glyphUsesTheAppsOwnMonochromeLayer() {
        val d = AdaptiveIconDrawable(ColorDrawable(Color.BLUE), ColorDrawable(Color.RED), ColorDrawable(Color.BLACK))
        val g = IconGlyph.glyph(d, Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888), 32)
        assertEquals(Color.WHITE, g.getPixel(16, 16))
    }

    @Test fun mainColourIsTheColourfulOne() {
        val b = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        b.eraseColor(Color.WHITE)
        assertEquals(Color.rgb(200, 200, 205), IconGlyph.mainColour(b))
        Canvas(b).drawRect(0f, 0f, 32f, 16f, Paint().apply { color = Color.RED })
        assertTrue(Color.red(IconGlyph.mainColour(b)) > 200 && Color.blue(IconGlyph.mainColour(b)) < 60)
    }
}

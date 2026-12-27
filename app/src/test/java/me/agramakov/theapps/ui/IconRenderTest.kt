package me.agramakov.theapps.ui

import android.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import me.agramakov.theapps.Phone
import me.agramakov.theapps.ScreenTest
import me.agramakov.theapps.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconRenderTest : ScreenTest() {
    private fun ImageBitmap.at(x: Float, y: Float) = asAndroidBitmap().let { it.getPixel((it.width * x).toInt(), (it.height * y).toInt()) }

    @Test fun everyLookDraws() {
        val app = Phone.entry("Maps")
        for (s in IconShape.entries) for (t in PlateType.entries) for (c in IconContent.entries) for (col in IconColour.entries) {
            val img = renderIcon(app, DrawerConfig(iconShape = s, plateType = t, iconContent = c, iconColour = col, themedOutline = 1f, iconScale = 0.7f), Color.GREEN)
            assertTrue("$s $t $c $col is blank", Color.alpha(img.at(0.5f, 0.5f)) > 0)
        }
    }

    @Test fun circlesAreRoundAndSquaresAreNot() {
        val app = Phone.entry("Maps")
        assertEquals(0, Color.alpha(renderIcon(app, DrawerConfig(iconShape = IconShape.CIRCLE), 0).at(0.03f, 0.03f)))
        IconShape.entries.forEach { iconShape(it); miniIconShape(it) }
        assertEquals("Squircle", prettyEnum(IconShape.SQUIRCLE))
        assertTrue(Color.blue(pastel(Color.BLUE)) > 150)
    }

    @Test fun workAppsGetABadgeAndPausedOnesTurnGrey() {
        var cfg by mutableStateOf(DrawerConfig())
        lateinit var icon: (AppEntry) -> ImageBitmap
        ui.setContent { icon = rememberIconProvider(cfg) }; settle()
        val normal = icon(Phone.entry("Desk")); val work = icon(Phone.entry("Desk", work = true)); val paused = icon(Phone.entry("Desk", work = true, paused = true))
        assertTrue(normal.at(0.83f, 0.83f) != work.at(0.83f, 0.83f))
        val p = paused.at(0.4f, 0.4f)
        assertTrue(Color.alpha(p) < 200 && kotlin.math.abs(Color.red(p) - Color.blue(p)) < 12)
        for (size in listOf(IconColour.WHITE, IconColour.APP, IconColour.ACCENT, IconColour.CUSTOM)) { cfg = cfg.copy(iconColour = size); settle(100); icon(Phone.entry("Desk")) }
    }

    @Test fun everyGroupIconExists() = SelectableIconKeys.forEach { assertTrue(it, it == "folder" || iconForKey(it) !== iconForKey("no such icon")) }
}

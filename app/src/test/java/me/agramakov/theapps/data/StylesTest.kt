package me.agramakov.theapps.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import me.agramakov.theapps.Phone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StylesTest {
    @Before fun reset() = Phone.reset()

    @Test fun firstStartKeepsTheDefaultLook() {
        val b = StyleBook.from(DrawerConfig(iconModelV2 = true), HomeLayout())
        assertEquals(emptyList<Style>(), b.styles); assertEquals(setOf("original"), b.uses.values.toSet()); assertEquals(StyleUse.entries.toSet(), b.uses.keys)
    }

    @Test fun earlierLooksBecomeStyles() {
        val c = DrawerConfig(iconModelV2 = true, plateType = PlateType.FILL_OUTLINE, iconShape = IconShape.CIRCLE, themedPlateColor = 0xFF112233, themedOutline = 1.4f, iconContent = IconContent.GLYPH, iconColour = IconColour.APP, iconScale = 0.6f, folderStyle = FolderStyle.GRID9)
        val home = IconLook.of(c.copy(plateOpacity = 0.3f, iconColour = IconColour.WHITE, folderSameAsIcons = false, folderPlateType = PlateType.OUTLINE, folderShape = IconShape.SQUARE, folderOutline = 2f, folderView = FolderView(opacity = 0.5f, corners = 9)))
        val layout = HomeLayout(icons = home, iconBlur = 12)
        val b = StyleBook.from(c, layout); assertEquals(listOf("My drawer", "My home", "My home folders"), b.styles.map { it.name })
        fun look(d: DrawerConfig) = listOf(d.plateType, d.iconShape, d.themedPlateColor, d.plateOpacity, d.themedOutline, d.iconContent, d.iconColour, d.iconScale)
        val drawer = b.of(StyleUse.DRAWER_ICONS)!!.icons(c); assertEquals(look(c), look(drawer))
        val old = home.applyTo(c); val now = b.of(StyleUse.HOME_ICONS)!!.icons(old); assertEquals(look(old), look(now)); assertEquals(12, now.iconBlur)
        val f = b.of(StyleUse.HOME_FOLDERS)!!.folders(old)
        assertEquals(listOf(PlateType.OUTLINE, IconShape.SQUARE, 2f, FolderStyle.GRID9, 0.5f, 9), listOf(f.folderPlateType, f.folderShape, f.folderOutline, f.folderStyle, f.openFolder.opacity, f.openFolder.corners))
        assertEquals(b.uses[StyleUse.DRAWER_ICONS], b.uses[StyleUse.DRAWER_FOLDERS])
    }

    @Test fun presetsBecomeBuiltInStyles() {
        val c = BuiltInStyles.first { it.id == "pastel" }.icons(DrawerConfig(iconModelV2 = true)).copy(iconBlur = null)
        assertEquals(setOf("pastel"), StyleBook.from(c, HomeLayout()).uses.values.toSet())
    }

    @Test fun deletedStylesLeaveNothingWithoutOne() {
        val s = Style("mine", "Mine"); val b = StyleBook(listOf(s), mapOf(StyleUse.HOME_ICONS to "mine", StyleUse.DRAWER_ICONS to "gone"), listOf(OwnWidget(-1, OwnKind.CLOCK, "mine")))
        assertEquals(listOf(StyleUse.HOME_ICONS), b.usesOf("mine")); assertEquals("original", b.of(StyleUse.DRAWER_ICONS)!!.id); assertNull(b.of(StyleUse.HOME_WIDGETS))
        val left = b.delete("mine"); assertEquals("original", left.uses[StyleUse.HOME_ICONS]); assertNull(left.widgets.single().style); assertTrue(left.styles.isEmpty())
        assertEquals(PlateType.OUTLINE, s.copy(opacity = 0f, outline = 1f).icons(DrawerConfig()).plateType); assertEquals(0xFF7AA2F7, s.copy(iconColour = IconColour.ACCENT).icons(DrawerConfig()).themedGlyphColor)
    }

    @Test fun storedAndReadAgain() {
        StyleStore.load(Phone.ctx); val id = StyleStore.add(Phone.ctx, OwnKind.CONTROLS); assertEquals(-1, id); assertEquals(-2, StyleStore.add(Phone.ctx, OwnKind.BUTTON))
        StyleStore.change(Phone.ctx, StyleStore.widget(-1)!!.copy(text = "x")); me.agramakov.theapps.Widgets.delete(Phone.ctx, -2); val saved = StyleStore.book
        val f = java.io.File(Phone.ctx.filesDir, "styles.json"); repeat(100) { if (!f.exists() || "\"x\"" !in f.readText()) Thread.sleep(20) }
        val text = f.readText(); Phone.reset(); f.writeText(text); StyleStore.load(Phone.ctx); assertEquals(saved, StyleStore.book)
        Phone.reset(); f.writeText("nonsense"); StyleStore.load(Phone.ctx); assertEquals("original", StyleStore.book.uses[StyleUse.HOME_ICONS]); assertTrue(java.io.File(Phone.ctx.filesDir, "styles.broken.json").exists())
    }
}

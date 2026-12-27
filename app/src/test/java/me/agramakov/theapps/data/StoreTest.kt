package me.agramakov.theapps.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import me.agramakov.theapps.Phone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.util.ReflectionHelpers

@RunWith(AndroidJUnit4::class)
class StoreTest {
    private lateinit var store: CategoryStore
    @Before fun start() { Phone.reset(); store = CategoryStore(Phone.ctx) }

    private fun restart() = ReflectionHelpers.setStaticField(CategoryStore::class.java, "current", null)
    private fun saved(c: DrawerConfig) { store.save(c); Phone.until("saved") { Phone.file("drawer_config.json").let { it.exists() && it.readText().contains("\"iconSize\": ${c.iconSize}") } } }

    @Test fun settingsSurviveARestart() {
        saved(DrawerConfig(iconSize = 61, iconModelV2 = true)); restart()
        assertEquals(61, store.load().iconSize)
    }

    @Test fun firstStartUsesDefaults() = assertEquals(defaultCategories(), store.load().categories)

    @Test fun brokenFileFallsBackToThePreviousOne() {
        saved(DrawerConfig(iconSize = 61)); saved(DrawerConfig(iconSize = 62)); restart()
        Phone.file("drawer_config.json").writeText("{ broken")
        assertEquals(61, store.load().iconSize)
    }

    @Test fun backupRoundTrip() {
        val c = DrawerConfig(iconModelV2 = true, hiddenPackages = setOf("a"), home = HomeLayout(cols = 5))
        assertEquals(c, store.importJson(store.exportJson(c)))
        assertNull(store.importJson("not a backup"))
    }

    private fun upgraded(c: DrawerConfig) = store.importJson(store.exportJson(c))!!

    @Test fun oldTabSideAndNamesAreConverted() {
        val old = DrawerConfig(railOnRight = true, categories = listOf(CategoryDef(CategoryIds.ALL, "All", "apps", true)))
        val c = upgraded(old)
        assertEquals(TabPosition.RIGHT, c.tabPosition)
        assertEquals("Ungrouped", c.categories.single().name)
    }

    @Test fun ungroupedTabAlwaysExists() {
        val c = upgraded(DrawerConfig(categories = listOf(CategoryDef("mine", "Mine", "star"))))
        assertTrue(c.categories.any { it.id == CategoryIds.ALL } && c.categories.any { it.id == "mine" })
    }

    @Test fun oldThemedIconsAreConverted() {
        fun themed(plate: Boolean, outline: Float, g: GlyphColour = GlyphColour.WHITE) =
            upgraded(DrawerConfig(iconStyle = IconStyle.THEMED, themedPlate = plate, themedOutline = outline, themedGlyph = g))
        assertEquals(PlateType.FILL_OUTLINE, themed(true, 1f).plateType)
        assertEquals(PlateType.FILL, themed(true, 0f).plateType)
        assertEquals(PlateType.OUTLINE, themed(false, 1f).plateType)
        assertEquals(PlateType.NONE, themed(false, 0f).plateType)
        assertEquals(
            listOf(IconColour.WHITE, IconColour.APP, IconColour.ACCENT, IconColour.CUSTOM),
            GlyphColour.entries.map { themed(true, 0f, it).iconColour }
        )
    }

    @Test fun oldFiltersAreConverted() {
        assertEquals(
            listOf(IconColour.ORIGINAL, IconColour.MUTED, IconColour.GRAYSCALE, IconColour.CUSTOM),
            IconFilter.entries.map { upgraded(DrawerConfig(iconFilter = it)).iconColour }
        )
        assertEquals(0xFF123456, upgraded(DrawerConfig(iconFilter = IconFilter.TINTED, iconTint = 0xFF123456)).themedGlyphColor)
    }

    @Test fun oldWidgetsMoveToTheGrid() {
        val c = upgraded(DrawerConfig(widgets = listOf(WidgetDef(1, "all", 2, 1), WidgetDef(2, "all", 2, 1), WidgetDef(3, "media", 4, 2))))
        assertEquals(listOf(0 to 0, 2 to 0, 0 to 0), c.dash.map { it.x to it.y })
        assertTrue(c.widgets.isEmpty())
    }

    @Test fun homeLayoutSurvivesARestart() {
        HomeStore.set(Phone.ctx, HomeLayout(cols = 6))
        ReflectionHelpers.setStaticField(HomeStore::class.java, "loaded", false)
        val file = Phone.file("home_layout.json"); val good = file.readText()
        HomeStore.set(Phone.ctx, HomeLayout()); file.writeText(good)
        ReflectionHelpers.setStaticField(HomeStore::class.java, "loaded", false)
        HomeStore.load(Phone.ctx); HomeStore.load(Phone.ctx)
        assertEquals(6, HomeStore.layout.cols)
    }

    @Test fun unreadableHomeLayoutIsKeptForRescue() {
        Phone.file("home_layout.json").writeText("???")
        HomeStore.load(Phone.ctx)
        assertEquals("???", Phone.file("home_layout.broken.json").readText())
        assertNotNull(HomeStore.layout)
    }
}

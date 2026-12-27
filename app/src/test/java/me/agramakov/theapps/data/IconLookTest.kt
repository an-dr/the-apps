package me.agramakov.theapps.data

import org.junit.Assert.assertEquals
import org.junit.Test

class IconLookTest {
    @Test fun homeLookSurvivesARoundTripAndLeavesTheRestAlone() {
        val drawer = DrawerConfig(iconSize = 40, marginH = 3)
        val home = DrawerConfig(
            iconSize = 60, labelSize = 14, labelLines = 2, plateType = PlateType.FILL_OUTLINE, iconShape = IconShape.CIRCLE,
            themedPlateColor = 1, themedOutline = 2f, themedOutlineColor = 3, iconContent = IconContent.GLYPH, iconColour = IconColour.CUSTOM,
            themedGlyphColor = 4, iconScale = 0.7f, folderStyle = FolderStyle.STACK, folderShowCount = true, folderSameAsIcons = false,
            folderPlateType = PlateType.OUTLINE, folderShape = IconShape.SQUARE, folderPlateColor = 5, folderOutline = 1.5f, folderOutlineColor = 6, folderView = FolderView(columns = 3, corners = 4)
        )
        assertEquals(home.copy(marginH = 3), IconLook.of(home).applyTo(drawer))
    }
}

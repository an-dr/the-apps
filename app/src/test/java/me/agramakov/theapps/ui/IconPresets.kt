package me.agramakov.theapps.ui

import me.agramakov.theapps.data.DrawerConfig
import me.agramakov.theapps.data.IconColour
import me.agramakov.theapps.data.IconContent
import me.agramakov.theapps.data.IconShape
import me.agramakov.theapps.data.PlateType

/** The icon themes there were before styles; still what old settings and backups contain. */
data class IconPreset(val name: String, val apply: (DrawerConfig) -> DrawerConfig)

val IconPresets = listOf(
    IconPreset("Original") { it.copy(plateOpacity = 1f, iconShape = IconShape.ORIGINAL, plateType = PlateType.NONE, iconContent = IconContent.FULL, iconColour = IconColour.ORIGINAL, iconScale = 1f) },
    IconPreset("Monochrome") { it.copy(plateOpacity = 1f, plateType = PlateType.NONE, iconContent = IconContent.GLYPH, iconColour = IconColour.WHITE, iconScale = 0.85f) },
    IconPreset("Pastel") { it.copy(plateOpacity = 1f, iconShape = IconShape.CIRCLE, plateType = PlateType.FILL, themedPlateColor = 0xFF0C0D10, iconContent = IconContent.GLYPH, iconColour = IconColour.APP, iconScale = 0.72f) },
    IconPreset("Square line") { it.copy(plateOpacity = 1f, iconShape = IconShape.SQUIRCLE, plateType = PlateType.FILL_OUTLINE, themedPlateColor = 0xFF0C0D10, themedOutline = 1f, themedOutlineColor = 0xFF3A3D45, iconContent = IconContent.GLYPH, iconColour = IconColour.WHITE, iconScale = 0.72f) },
    IconPreset("Circle line") { it.copy(plateOpacity = 1f, iconShape = IconShape.CIRCLE, plateType = PlateType.FILL_OUTLINE, themedPlateColor = 0xFF0C0D10, themedOutline = 1.2f, themedOutlineColor = 0xFF55585F, iconContent = IconContent.GLYPH, iconColour = IconColour.APP, iconScale = 0.7f) },
    IconPreset("Wallpaper") { it.copy(plateOpacity = 1f, iconShape = IconShape.CIRCLE, plateType = PlateType.FILL, themedPlateColor = WallpaperColours.choices[0][4], iconContent = IconContent.GLYPH, iconColour = IconColour.CUSTOM, themedGlyphColor = WallpaperColours.accent, iconScale = 0.72f) },
    IconPreset("Framed") { it.copy(plateOpacity = 1f, iconShape = IconShape.SQUIRCLE, plateType = PlateType.FILL, themedPlateColor = 0xFF1C1C1E, iconContent = IconContent.FULL, iconColour = IconColour.ORIGINAL, iconScale = 0.7f) },
)


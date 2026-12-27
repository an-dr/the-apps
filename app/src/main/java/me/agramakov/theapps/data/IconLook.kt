package me.agramakov.theapps.data

import kotlinx.serialization.Serializable

/** Everything on the Icons settings tab, so the home screen can have its own. */
@Serializable
data class IconLook(
    val iconSize: Int, val labelSize: Int, val labelLines: Int,
    val plateType: PlateType, val iconShape: IconShape, val plateColor: Long, val outline: Float, val outlineColor: Long,
    val content: IconContent, val colour: IconColour, val customColour: Long, val scale: Float,
    val folderStyle: FolderStyle, val folderShowCount: Boolean, val folderSameAsIcons: Boolean,
    val folderPlateType: PlateType, val folderShape: IconShape, val folderPlateColor: Long,
    val folderOutline: Float, val folderOutlineColor: Long,
    /** Null in looks saved before it existed: the drawer's. */
    val folderView: FolderView? = null,
    val plateOpacity: Float = 1f, val folderPlateOpacity: Float = 1f
) {
    fun applyTo(c: DrawerConfig) = c.copy(
        iconSize = iconSize, labelSize = labelSize, labelLines = labelLines,
        plateType = plateType, iconShape = iconShape, themedPlateColor = plateColor, themedOutline = outline, themedOutlineColor = outlineColor,
        iconContent = content, iconColour = colour, themedGlyphColor = customColour, iconScale = scale,
        folderStyle = folderStyle, folderShowCount = folderShowCount, folderSameAsIcons = folderSameAsIcons,
        folderPlateType = folderPlateType, folderShape = folderShape, folderPlateColor = folderPlateColor,
        folderOutline = folderOutline, folderOutlineColor = folderOutlineColor,
        folderView = folderView ?: c.folderView,
        plateOpacity = plateOpacity, folderPlateOpacity = folderPlateOpacity
    )

    companion object {
        fun of(c: DrawerConfig) = IconLook(
            c.iconSize, c.labelSize, c.labelLines,
            c.plateType, c.iconShape, c.themedPlateColor, c.themedOutline, c.themedOutlineColor,
            c.iconContent, c.iconColour, c.themedGlyphColor, c.iconScale,
            c.folderStyle, c.folderShowCount, c.folderSameAsIcons,
            c.folderPlateType, c.folderShape, c.folderPlateColor, c.folderOutline, c.folderOutlineColor, c.openFolder,
            c.plateOpacity, c.folderPlateOpacity
        )
    }
}

/** The drawer's config as the home screen should draw it: its own icon look if it has one. */
fun HomeLayout.styled(c: DrawerConfig): DrawerConfig = StyleStore.book.let { b ->
    val sized = (icons?.applyTo(c) ?: c).copy(showAppNames = showLabels)
    val styled = b.of(StyleUse.HOME_ICONS)?.icons(sized) ?: sized
    b.of(StyleUse.HOME_FOLDERS)?.folders(styled) ?: styled
}

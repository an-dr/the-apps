package com.quickdrawer.app.data

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.Serializable

data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val defaultCategoryId: String,
    val icon: ImageBitmap
)

@Serializable
data class CategoryDef(
    val id: String,
    val name: String,
    val iconKey: String,
    val isBuiltIn: Boolean = false
)

@Serializable
data class DrawerConfig(
    val categories: List<CategoryDef> = defaultCategories(),
    val appOverrides: Map<String, String> = emptyMap(), // packageName -> categoryId
    val hiddenPackages: Set<String> = emptySet(),
    val railOnRight: Boolean = false, // legacy, migrated to tabPosition
    val tabPosition: TabPosition = TabPosition.LEFT,
    val slideToSelect: Boolean = true,
    val background: BackgroundMode = BackgroundMode.DIM,
    val blurRadius: Int = 40,
    val dimAmount: Float = 0.55f,
    val panelOpacity: Float = 0.95f,
    val showGroupNames: Boolean = true,
    val showAppNames: Boolean = true,
    val iconFilter: IconFilter = IconFilter.ORIGINAL,
    val iconShape: IconShape = IconShape.ORIGINAL,
    val iconTint: Long = 0xFF7AA2F7,
    val animation: OpenAnimation = OpenAnimation.SCALE,
    val animationMs: Int = 220,
    val inAppAnimations: Boolean = true
)

@Serializable
enum class OpenAnimation { NONE, FADE, SCALE, SLIDE, POP }

@Serializable
enum class IconFilter { ORIGINAL, MUTED, GRAYSCALE, TINTED }

@Serializable
enum class IconShape { ORIGINAL, CIRCLE, SQUIRCLE, SQUARE }

@Serializable
enum class TabPosition { LEFT, RIGHT, TOP, BOTTOM }

@Serializable
enum class BackgroundMode { NONE, DIM, BLUR }

object CategoryIds {
    const val ALL = "all"
    const val SOCIAL = "social"
    const val MEDIA = "media"
    const val GAMES = "games"
    const val TOOLS = "tools"
    const val OTHER = "other"
}

fun defaultCategories(): List<CategoryDef> = listOf(
    CategoryDef(CategoryIds.ALL, "All", "apps", isBuiltIn = true),
    CategoryDef(CategoryIds.SOCIAL, "Social", "forum", isBuiltIn = true),
    CategoryDef(CategoryIds.MEDIA, "Media", "play", isBuiltIn = true),
    CategoryDef(CategoryIds.GAMES, "Games", "games", isBuiltIn = true),
    CategoryDef(CategoryIds.TOOLS, "Tools", "build", isBuiltIn = true),
    CategoryDef(CategoryIds.OTHER, "Other", "folder", isBuiltIn = true),
)

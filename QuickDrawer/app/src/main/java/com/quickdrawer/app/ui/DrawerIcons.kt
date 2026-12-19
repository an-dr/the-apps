package com.quickdrawer.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector

val SelectableIconKeys = listOf(
    "folder", "star", "work", "code", "home",
    "cart", "heart", "settings", "games", "play", "forum", "build"
)

fun iconForKey(key: String): ImageVector = when (key) {
    "apps" -> Icons.Rounded.Apps
    "forum" -> Icons.Rounded.Forum
    "play" -> Icons.Rounded.PlayCircle
    "games" -> Icons.Rounded.SportsEsports
    "build" -> Icons.Rounded.Build
    "star" -> Icons.Rounded.Star
    "work" -> Icons.Rounded.Work
    "code" -> Icons.Rounded.Code
    "home" -> Icons.Rounded.Home
    "cart" -> Icons.Rounded.ShoppingCart
    "heart" -> Icons.Rounded.Favorite
    "settings" -> Icons.Rounded.Settings
    else -> Icons.Rounded.Folder
}

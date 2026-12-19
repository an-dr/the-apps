package com.quickdrawer.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector

private val IconMap: Map<String, ImageVector> = linkedMapOf(
    "apps" to Icons.Rounded.Apps,
    "inbox" to Icons.Rounded.Inbox,
    "folder" to Icons.Rounded.Folder,
    "star" to Icons.Rounded.Star,
    "heart" to Icons.Rounded.Favorite,
    "home" to Icons.Rounded.Home,
    "work" to Icons.Rounded.Work,
    "code" to Icons.Rounded.Code,
    "terminal" to Icons.Rounded.Terminal,
    "build" to Icons.Rounded.Build,
    "settings" to Icons.Rounded.Settings,
    "forum" to Icons.Rounded.Forum,
    "chat" to Icons.Rounded.Chat,
    "mail" to Icons.Rounded.Email,
    "phone" to Icons.Rounded.Phone,
    "people" to Icons.Rounded.People,
    "play" to Icons.Rounded.PlayCircle,
    "music" to Icons.Rounded.MusicNote,
    "movie" to Icons.Rounded.Movie,
    "camera" to Icons.Rounded.PhotoCamera,
    "photo" to Icons.Rounded.Image,
    "games" to Icons.Rounded.SportsEsports,
    "puzzle" to Icons.Rounded.Extension,
    "book" to Icons.Rounded.MenuBook,
    "school" to Icons.Rounded.School,
    "news" to Icons.Rounded.Newspaper,
    "cart" to Icons.Rounded.ShoppingCart,
    "money" to Icons.Rounded.AccountBalanceWallet,
    "bank" to Icons.Rounded.AccountBalance,
    "map" to Icons.Rounded.Map,
    "car" to Icons.Rounded.DirectionsCar,
    "flight" to Icons.Rounded.Flight,
    "food" to Icons.Rounded.Restaurant,
    "fitness" to Icons.Rounded.FitnessCenter,
    "health" to Icons.Rounded.MonitorHeart,
    "pets" to Icons.Rounded.Pets,
    "cloud" to Icons.Rounded.Cloud,
    "lock" to Icons.Rounded.Lock,
    "smart_home" to Icons.Rounded.Lightbulb,
    "print" to Icons.Rounded.Print,
    "calendar" to Icons.Rounded.CalendarMonth,
    "bolt" to Icons.Rounded.Bolt,
    "rocket" to Icons.Rounded.RocketLaunch,
)

val SelectableIconKeys: List<String> = IconMap.keys.toList()

fun iconForKey(key: String): ImageVector = IconMap[key] ?: Icons.Rounded.Folder

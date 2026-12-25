package com.habittracker.app.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

data class WallpaperOption(
    val id: String,
    val label: String,
    val groundColor: Color,
    val isPro: Boolean
)

/** Page backgrounds. All stay light and low in colour, so white cards read clearly on them. */
object WallpaperTheme {
    val options = listOf(
        WallpaperOption("default", "Soft grey", Color(0xFFF4F6FA), isPro = false),
        WallpaperOption("cobalt_mist", "Blue mist", Color(0xFFE9F0FF), isPro = true),
        WallpaperOption("ice_frost", "Mint", Color(0xFFE9F6F1), isPro = true),
        WallpaperOption("sky_tint", "Sand", Color(0xFFF8F3EA), isPro = true),
        WallpaperOption("navy_veil", "Lilac", Color(0xFFF1EEFB), isPro = true)
    )

    fun colorFor(id: String): Color =
        (options.firstOrNull { it.id == id } ?: options.first()).groundColor
}

/** Behind everything. */
var PageGround by mutableStateOf(WallpaperTheme.options.first().groundColor)
    private set

fun applyWallpaperTheme(id: String) {
    PageGround = WallpaperTheme.colorFor(id)
}

/** Cards, bars and dialogs. */
val CardSurface = Color(0xFFFFFFFF)

/** Text fields and quiet controls inside a card. */
val FieldSurface = Color(0xFFF2F4F9)

/** The empty part of bars, rings and heat maps. */
val TrackSurface = Color(0xFFE6EAF2)

val Hairline = Color(0xFFE8ECF3)
val PrimaryText = Color(0xFF0F1B33)
val SecondaryText = Color(0xFF46536E)
val MutedText = Color(0xFF66718A)

/** The one accent: actions, selection and links. Habits bring their own colours. */
val CobaltBlue = Color(0xFF0055FF)
val CobaltLabel = Color(0xFFFFFFFF)
val BlueTint = Color(0xFFE7EFFF)

val NegativeRed = Color(0xFFD92D3A)
val RedTint = Color(0xFFFDECEE)
val PositiveGreen = Color(0xFF2C9A53)

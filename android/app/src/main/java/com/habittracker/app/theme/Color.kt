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

object WallpaperTheme {
    val options = listOf(
        WallpaperOption("default", "Clean White", Color(0xFFFFFFFF), isPro = false),
        WallpaperOption("cobalt_mist", "Electric Mist", Color(0xFFEEF4FF), isPro = true),
        WallpaperOption("ice_frost", "Ice Frost", Color(0xFFF4F8FF), isPro = true),
        WallpaperOption("sky_tint", "Sky Tint", Color(0xFFE6EEFF), isPro = true),
        WallpaperOption("navy_veil", "Navy Veil", Color(0xFFEAF0FA), isPro = true)
    )

    fun colorFor(id: String): Color =
        options.firstOrNull { it.id == id }?.groundColor ?: Color(0xFFFFFFFF)
}

var PageGround by mutableStateOf(Color(0xFFFFFFFF))
    private set

fun applyWallpaperTheme(id: String) {
    PageGround = WallpaperTheme.colorFor(id)
}

val CardSurface = Color(0xFFF2F6FF)
val PrimaryText = Color(0xFF0A193A)
val SecondaryText = Color(0xFF33466E)
val MutedText = Color(0xFF56688F)
val NavySurface = Color(0xFF0B1A3B)
val InverseSurface = NavySurface
val NavyElevated = Color(0xFF132959)
val NavyTrack = Color(0xFF1F3B73)
val InverseText = Color(0xFFFFFFFF)
val ElectricBlue = Color(0xFF0055FF)
val CobaltBlue = ElectricBlue
val ElectricBlueBright = Color(0xFF5EA2FF)
val CobaltLabel = Color(0xFFFFFFFF)
val NegativeRed = Color(0xFFDC2626)
val Hairline = Color(0xFFD4E0F7)

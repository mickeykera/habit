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
        WallpaperOption("cobalt_mist", "Cobalt Mist", Color(0xFFF0F4FF), isPro = true),
        WallpaperOption("warm_sand", "Warm Sand", Color(0xFFFAF6EE), isPro = true),
        WallpaperOption("sage_paper", "Sage Paper", Color(0xFFF2F7F4), isPro = true),
        WallpaperOption("lavender_haze", "Lavender Haze", Color(0xFFF5F3FF), isPro = true)
    )

    fun colorFor(id: String): Color =
        options.firstOrNull { it.id == id }?.groundColor ?: Color(0xFFFFFFFF)
}

var PageGround by mutableStateOf(Color(0xFFFFFFFF))
    private set

fun applyWallpaperTheme(id: String) {
    PageGround = WallpaperTheme.colorFor(id)
}

val CardSurface = Color(0xFFF7F6F6)
val PrimaryText = Color(0xFF201F20)
val SecondaryText = Color(0xFF494949)
val MutedText = Color(0xFF606060)
val InverseSurface = Color(0xFF141314)
val InverseText = Color(0xFFFCFCFD)
val CobaltBlue = Color(0xFF2E5BFF)
val CobaltLabel = Color(0xFFFCFCFD)
val NegativeRed = Color(0xFFDC2626)
val Hairline = Color(0xFFE0E0DF)

package com.example.core.designsystem

import androidx.compose.ui.graphics.Color

// Dominant colors extracted from Dapur Bumbu Jawa official logo:
// Primary: Royal Javanese Maroon (#820E12)
// Secondary: Burnished Heritage Gold (#C59338)
val DbjMaroon = Color(0xFF820E12)
val DbjMaroonDark = Color(0xFF5A0609)
val DbjMaroonLight = Color(0xFFB3393D)
val DbjMaroonContainer = Color(0xFFFCE8E8)
val DbjOnMaroonContainer = Color(0xFF410003)

val DbjGold = Color(0xFFC59338)
val DbjGoldBright = Color(0xFFE0B45A)
val DbjGoldDark = Color(0xFF8E661A)
val DbjGoldContainer = Color(0xFFFAF0DC)
val DbjOnGoldContainer = Color(0xFF2D1E00)

val DbjSpiceBrown = Color(0xFF6B4C2A)
val DbjSpiceContainer = Color(0xFFF3E6D8)

// Light Neutrals (iOS-inspired clean warm ivory & soft stone)
val LightBackground = Color(0xFFFAF8F5)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF2ECE4)
val LightOnSurface = Color(0xFF1C1917)
val LightOnSurfaceVariant = Color(0xFF635B55)
val LightOutline = Color(0xFFE3DAD0)

// Dark Neutrals
val DarkBackground = Color(0xFF14100F)
val DarkSurface = Color(0xFF1E1817)
val DarkSurfaceVariant = Color(0xFF2B2220)
val DarkOnSurface = Color(0xFFF6EFEA)
val DarkOnSurfaceVariant = Color(0xFFC7BBB2)
val DarkOutline = Color(0xFF463936)

// Semantic Status Colors
val StatusGreen = Color(0xFF1B873F)
val StatusGreenContainer = Color(0xFFE3F5E9)
val StatusOrange = Color(0xFFD97706)
val StatusOrangeContainer = Color(0xFFFEF3C7)
val StatusRed = Color(0xFFC62828)
val StatusRedContainer = Color(0xFFFDECEC)
val StatusBlue = Color(0xFF1D6FD8)
val StatusBlueContainer = Color(0xFFE6F0FD)

fun parseHexColorOrDefault(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        val cleaned = hex.trim().removePrefix("#")
        val colorInt = when (cleaned.length) {
            6 -> ("FF$cleaned").toLong(16)
            8 -> cleaned.toLong(16)
            else -> return fallback
        }
        Color(colorInt)
    } catch (_: Exception) {
        fallback
    }
}

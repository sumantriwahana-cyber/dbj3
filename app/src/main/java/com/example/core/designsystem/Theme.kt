package com.example.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val DbjShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DapurBumbuJawaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    primaryHex: String? = null,
    secondaryHex: String? = null,
    content: @Composable () -> Unit
) {
    val brandPrimary = parseHexColorOrDefault(primaryHex, DbjMaroon)
    val brandSecondary = parseHexColorOrDefault(secondaryHex, DbjGold)

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = DbjMaroonLight,
            onPrimary = Color.White,
            primaryContainer = DbjMaroonDark,
            onPrimaryContainer = DbjMaroonContainer,
            secondary = DbjGoldBright,
            onSecondary = Color(0xFF281900),
            secondaryContainer = DbjGoldDark,
            onSecondaryContainer = DbjGoldContainer,
            tertiary = DbjSpiceContainer,
            background = DarkBackground,
            onBackground = DarkOnSurface,
            surface = DarkSurface,
            onSurface = DarkOnSurface,
            surfaceVariant = DarkSurfaceVariant,
            onSurfaceVariant = DarkOnSurfaceVariant,
            outline = DarkOutline,
            error = Color(0xFFEF5350),
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = brandPrimary,
            onPrimary = Color.White,
            primaryContainer = DbjMaroonContainer,
            onPrimaryContainer = DbjOnMaroonContainer,
            secondary = brandSecondary,
            onSecondary = Color.White,
            secondaryContainer = DbjGoldContainer,
            onSecondaryContainer = DbjOnGoldContainer,
            tertiary = DbjSpiceBrown,
            onTertiary = Color.White,
            tertiaryContainer = DbjSpiceContainer,
            background = LightBackground,
            onBackground = LightOnSurface,
            surface = LightSurface,
            onSurface = LightOnSurface,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightOnSurfaceVariant,
            outline = LightOutline,
            error = StatusRed,
            onError = Color.White,
            errorContainer = StatusRedContainer
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DbjTypography,
        shapes = DbjShapes,
        content = content
    )
}

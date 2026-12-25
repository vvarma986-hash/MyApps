package com.shreejewellers.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Navy = Color(0xFF071B2E)
private val NavyVariant = Color(0xFF122B45)
private val Gold = Color(0xFFD7B56D)
private val GoldSoft = Color(0xFFF1D9A3)
private val Ivory = Color(0xFFF7F3E8)
private val Cream = Color(0xFFF2EDE1)
private val Success = Color(0xFF38B57A)
private val Warning = Color(0xFFE5A23D)
private val Danger = Color(0xFFCC4F4F)

private val DarkColorScheme = darkColorScheme(
    primary = Gold,
    onPrimary = Navy,
    secondary = GoldSoft,
    tertiary = Ivory,
    background = Navy,
    onBackground = Ivory,
    surface = NavyVariant,
    onSurface = Ivory,
    error = Danger,
    primaryContainer = NavyVariant,
    onPrimaryContainer = Ivory,
)

private val LightColorScheme = lightColorScheme(
    primary = Gold,
    onPrimary = Navy,
    secondary = GoldSoft,
    tertiary = Ivory,
    background = Cream,
    onBackground = Navy,
    surface = Ivory,
    onSurface = Navy,
    error = Danger,
    primaryContainer = Ivory,
    onPrimaryContainer = Navy,
)

@Composable
fun ShreeJewellersTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}

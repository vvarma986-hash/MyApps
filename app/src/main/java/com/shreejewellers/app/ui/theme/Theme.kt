package com.shreejewellers.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.shreejewellers.app.data.repository.AppRepository

enum class AppColorPalette(
    val key: String,
    val title: String,
    val lightPrimary: Color,
    val darkPrimary: Color,
    val lightSecondary: Color,
    val darkSecondary: Color,
    val lightTertiary: Color,
    val darkTertiary: Color,
) {
    EMERALD(
        "emerald", "Emerald & gold",
        Color(0xFF145C45), Color(0xFF83D0AC),
        Color(0xFFD7AD55), Color(0xFFE8C675),
        Color(0xFFF2DFAF), Color(0xFF39472E),
    ),
    NAVY(
        "navy", "Navy & gold",
        Color(0xFF163B5B), Color(0xFF9BC8EE),
        Color(0xFFD7B56D), Color(0xFFE8CF8E),
        Color(0xFFE7EEF3), Color(0xFF29394A),
    ),
    PLUM(
        "plum", "Plum & rose",
        Color(0xFF71445F), Color(0xFFE0AFCB),
        Color(0xFFC982A4), Color(0xFFEDBBD2),
        Color(0xFFF5E8ED), Color(0xFF493441),
    ),
    TERRACOTTA(
        "terracotta", "Terracotta & sand",
        Color(0xFF9B4D35), Color(0xFFFFB69B),
        Color(0xFFD8B88A), Color(0xFFE9C99A),
        Color(0xFFF4E8D7), Color(0xFF4A3C31),
    ),
    WHITE(
        "white", "White & gold",
        Color(0xFF806221), Color(0xFFE8C675),
        Color(0xFFD7AD55), Color(0xFFE8C675),
        Color(0xFFF7F1E2), Color(0xFF39472E),
    ),
    BLACK(
        "black", "Black & gold",
        Color(0xFF5C4514), Color(0xFFE8C675),
        Color(0xFFD7AD55), Color(0xFFE8C675),
        Color(0xFFE8D8AA), Color(0xFF39472E),
    ),
    CUSTOM(
        "custom", "Custom colors",
        Color(0xFF145C45), Color(0xFF83D0AC),
        Color(0xFFD7AD55), Color(0xFFE8C675),
        Color(0xFFF2DFAF), Color(0xFF39472E),
    );

    companion object {
        fun fromKey(key: String?): AppColorPalette =
            entries.firstOrNull { it.key == key } ?: EMERALD
    }
}

val LocalBusinessName = staticCompositionLocalOf { AppRepository.DEFAULT_BUSINESS_NAME }

@Composable
fun ShreeJewellersTheme(
    darkTheme: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    val businessName by repository.observeAppSetting(AppRepository.SETTING_BUSINESS_NAME)
        .collectAsState(initial = AppRepository.DEFAULT_BUSINESS_NAME)
    val paletteKey by repository.observeAppSetting(AppRepository.SETTING_COLOR_PALETTE)
        .collectAsState(initial = AppColorPalette.EMERALD.key)
    val themeMode by repository.observeAppSetting(AppRepository.SETTING_THEME_MODE)
        .collectAsState(initial = "SYSTEM")
    val customPrimary by repository.observeAppSetting(AppRepository.SETTING_CUSTOM_PRIMARY)
        .collectAsState(initial = "#145C45")
    val customSecondary by repository.observeAppSetting(AppRepository.SETTING_CUSTOM_SECONDARY)
        .collectAsState(initial = "#D7AD55")
    val customAccent by repository.observeAppSetting(AppRepository.SETTING_CUSTOM_ACCENT)
        .collectAsState(initial = "#F2DFAF")
    val customBackground by repository.observeAppSetting(AppRepository.SETTING_CUSTOM_BACKGROUND)
        .collectAsState(initial = "#F3F6F3")
    val customCard by repository.observeAppSetting(AppRepository.SETTING_CUSTOM_CARD)
        .collectAsState(initial = "#FFFFFF")
    val customText by repository.observeAppSetting(AppRepository.SETTING_CUSTOM_TEXT)
        .collectAsState(initial = "#17231F")
    val selectedDarkTheme = darkTheme ?: when (themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }
    val palette = AppColorPalette.fromKey(paletteKey)
    val custom = palette == AppColorPalette.CUSTOM
    val primary = if (custom) configuredColor(customPrimary, palette.lightPrimary)
        else if (selectedDarkTheme) palette.darkPrimary else palette.lightPrimary
    val secondary = if (custom) configuredColor(customSecondary, palette.lightSecondary)
        else if (selectedDarkTheme) palette.darkSecondary else palette.lightSecondary
    val tertiary = if (custom) configuredColor(customAccent, palette.lightTertiary)
        else if (selectedDarkTheme) palette.darkTertiary else palette.lightTertiary
    val configuredBackground = configuredColor(
        customBackground,
        if (selectedDarkTheme) Color(0xFF111A16) else Color(0xFFF3F6F3),
    )
    val configuredCard = configuredColor(
        customCard,
        if (selectedDarkTheme) Color(0xFF1D2923) else Color.White,
    )
    val configuredText = configuredColor(
        customText,
        if (selectedDarkTheme) Color(0xFFF2F5F2) else Color(0xFF17231F),
    )
    val colorScheme = if (selectedDarkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = if (custom) readableForeground(primary) else Color(0xFF10241C),
            secondary = secondary,
            onSecondary = if (custom) readableForeground(secondary) else Color(0xFF10241C),
            tertiary = tertiary,
            secondaryContainer = if (custom) configuredCard else Color(0xFF4A573D),
            onSecondaryContainer = if (custom) configuredText else Color(0xFFF2F5F2),
            background = if (custom) configuredBackground else Color(0xFF111A16),
            onBackground = if (custom) configuredText else Color(0xFFF2F5F2),
            surface = if (custom) configuredCard else Color(0xFF1D2923),
            onSurface = if (custom) configuredText else Color(0xFFF2F5F2),
            error = Color(0xFFFF8A80),
            primaryContainer = Color(0xFF284437),
            onPrimaryContainer = if (custom) configuredText else Color(0xFFE4F2E9),
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = if (custom) readableForeground(primary) else Color.White,
            secondary = secondary,
            onSecondary = if (custom) readableForeground(secondary) else Color(0xFF17231F),
            tertiary = tertiary,
            secondaryContainer = if (custom) tertiary else Color(0xFFF2DFAF),
            onSecondaryContainer = if (custom) configuredText else Color(0xFF17231F),
            background = if (custom) configuredBackground else Color(0xFFF3F6F3),
            onBackground = if (custom) configuredText else Color(0xFF17231F),
            surface = if (custom) configuredCard else Color.White,
            onSurface = if (custom) configuredText else Color(0xFF17231F),
            error = Color(0xFFB3261E),
            primaryContainer = Color(0xFFE1EEE6),
            onPrimaryContainer = if (custom) configuredText else Color(0xFF173C2E),
        )
    }

    CompositionLocalProvider(LocalBusinessName provides businessName.orEmpty().ifBlank {
        AppRepository.DEFAULT_BUSINESS_NAME
    }) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}

private fun configuredColor(value: String?, fallback: Color): Color {
    if (value == null || !Regex("^#[0-9A-Fa-f]{6}$").matches(value)) return fallback
    return Color(android.graphics.Color.parseColor(value))
}

private fun readableForeground(background: Color): Color {
    val luminance = 0.2126 * background.red + 0.7152 * background.green + 0.0722 * background.blue
    return if (luminance > 0.179) Color.Black else Color.White
}

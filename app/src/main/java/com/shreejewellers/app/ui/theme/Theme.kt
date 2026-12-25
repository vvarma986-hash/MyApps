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
    );

    companion object {
        fun fromKey(key: String?): AppColorPalette =
            entries.firstOrNull { it.key == key } ?: EMERALD
    }
}

val LocalBusinessName = staticCompositionLocalOf { AppRepository.DEFAULT_BUSINESS_NAME }

@Composable
fun ShreeJewellersTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context) { AppRepository(context) }
    val businessName by repository.observeAppSetting(AppRepository.SETTING_BUSINESS_NAME)
        .collectAsState(initial = AppRepository.DEFAULT_BUSINESS_NAME)
    val paletteKey by repository.observeAppSetting(AppRepository.SETTING_COLOR_PALETTE)
        .collectAsState(initial = AppColorPalette.EMERALD.key)
    val palette = AppColorPalette.fromKey(paletteKey)
    val primary = if (darkTheme) palette.darkPrimary else palette.lightPrimary
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF10241C),
            secondary = palette.darkSecondary,
            tertiary = palette.darkTertiary,
            background = Color(0xFF111A16),
            onBackground = Color(0xFFF2F5F2),
            surface = Color(0xFF1D2923),
            onSurface = Color(0xFFF2F5F2),
            error = Color(0xFFFF8A80),
            primaryContainer = Color(0xFF284437),
            onPrimaryContainer = Color(0xFFE4F2E9),
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            secondary = palette.lightSecondary,
            tertiary = palette.lightTertiary,
            background = Color(0xFFF3F6F3),
            onBackground = Color(0xFF17231F),
            surface = Color.White,
            onSurface = Color(0xFF17231F),
            error = Color(0xFFB3261E),
            primaryContainer = Color(0xFFE1EEE6),
            onPrimaryContainer = Color(0xFF173C2E),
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

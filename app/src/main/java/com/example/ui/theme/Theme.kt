package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AppThemeMode(val id: String, val displayName: String, val isDark: Boolean) {
    CLASSIC_LIBRARY("classic_library", "Classic Library", true),
    DARK_WALNUT("dark_walnut", "Dark Walnut", true),
    MIDNIGHT_AMOLED("midnight_amoled", "Midnight AMOLED", true),
    ROYAL_GOLD("royal_gold", "Royal Gold", true),
    NORDIC_LIGHT("nordic_light", "Nordic Paper", false);

    companion object {
        fun fromId(id: String): AppThemeMode = entries.find { it.id == id } ?: CLASSIC_LIBRARY
    }
}

private val ClassicLibraryScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = Color(0xFF1A140B),
    primaryContainer = ChampagneGoldContainer,
    onPrimaryContainer = ChampagneGold,
    secondary = SoftLavender,
    onSecondary = Color(0xFF19122B),
    secondaryContainer = SoftLavenderContainer,
    onSecondaryContainer = SoftLavender,
    tertiary = ApexSuccess,
    background = ObsidianBg,
    onBackground = WarmIvoryText,
    surface = ObsidianSurface,
    onSurface = WarmIvoryText,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = StoneSecondaryText,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF28282C),
    error = ApexError,
    onError = Color.White
)

private val DarkWalnutScheme = darkColorScheme(
    primary = Color(0xFFE8B973),
    onPrimary = Color(0xFF1D1308),
    primaryContainer = Color(0xFF3E2D1A),
    onPrimaryContainer = Color(0xFFF4D39D),
    secondary = Color(0xFFD6A888),
    onSecondary = Color(0xFF22150D),
    secondaryContainer = Color(0xFF362419),
    onSecondaryContainer = Color(0xFFECD0BA),
    background = WalnutBg,
    onBackground = Color(0xFFF6EFE6),
    surface = WalnutSurface,
    onSurface = Color(0xFFF6EFE6),
    surfaceVariant = WalnutElevated,
    onSurfaceVariant = Color(0xFFB5A495),
    outline = WalnutBorder,
    error = ApexError,
    onError = Color.White
)

private val MidnightAmoledScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF241D11),
    onPrimaryContainer = ChampagneGold,
    secondary = SoftLavender,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF1C162C),
    onSecondaryContainer = SoftLavender,
    background = AmoledBg,
    onBackground = WarmIvoryText,
    surface = AmoledSurface,
    onSurface = WarmIvoryText,
    surfaceVariant = AmoledElevated,
    onSurfaceVariant = StoneSecondaryText,
    outline = AmoledBorder,
    error = ApexError,
    onError = Color.White
)

private val RoyalGoldScheme = darkColorScheme(
    primary = Color(0xFFF2C96B),
    onPrimary = Color(0xFF181205),
    primaryContainer = Color(0xFF3B2E12),
    onPrimaryContainer = Color(0xFFF8DCA0),
    secondary = Color(0xFF7DD3FC),
    onSecondary = Color(0xFF0A1D29),
    secondaryContainer = Color(0xFF152936),
    onSecondaryContainer = Color(0xFFBAE6FD),
    background = Color(0xFF0D1017),
    onBackground = Color(0xFFF8F6F0),
    surface = Color(0xFF151923),
    onSurface = Color(0xFFF8F6F0),
    surfaceVariant = Color(0xFF1E2432),
    onSurfaceVariant = Color(0xFFA0A8B8),
    outline = Color(0xFF2D3546),
    error = ApexError,
    onError = Color.White
)

private val NordicLightScheme = lightColorScheme(
    primary = NordicGold,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF5E6CC),
    onPrimaryContainer = Color(0xFF3F2A0B),
    secondary = Color(0xFF6D5BD0),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF2E1E78),
    background = NordicBg,
    onBackground = NordicText,
    surface = NordicSurface,
    onSurface = NordicText,
    surfaceVariant = NordicElevated,
    onSurfaceVariant = NordicSecondary,
    outline = NordicBorder,
    error = ApexError,
    onError = Color.White
)

val ApexShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ApexReaderTheme(
    appThemeMode: AppThemeMode = AppThemeMode.CLASSIC_LIBRARY,
    content: @Composable () -> Unit
) {
    val colorScheme = when (appThemeMode) {
        AppThemeMode.CLASSIC_LIBRARY -> ClassicLibraryScheme
        AppThemeMode.DARK_WALNUT -> DarkWalnutScheme
        AppThemeMode.MIDNIGHT_AMOLED -> MidnightAmoledScheme
        AppThemeMode.ROYAL_GOLD -> RoyalGoldScheme
        AppThemeMode.NORDIC_LIGHT -> NordicLightScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ApexTypography,
        shapes = ApexShapes,
        content = content
    )
}

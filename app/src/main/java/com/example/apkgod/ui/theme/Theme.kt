package com.example.apkgod.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.apkgod.data.AccentColorOption
import com.example.apkgod.data.AppThemeMode

@Immutable
data class AppAccentPalette(
    val option: AccentColorOption = AccentColorOption.SKY,
    val primary: Color = SkyPrimary,
    val gradientEnd: Color = SkyHighlight,
    val softBox: Color = SkySoftDark,
    val onPrimary: Color = SkyOnPrimary
)

val LocalAppAccentPalette = staticCompositionLocalOf { AppAccentPalette() }

fun accentPaletteFor(option: AccentColorOption, darkTheme: Boolean): AppAccentPalette =
    AppAccentPalette(
        option = option,
        primary = Color(option.primaryHex),
        gradientEnd = Color(option.gradientEndHex),
        softBox = Color(if (darkTheme) option.softBoxDarkHex else option.softBoxLightHex),
        onPrimary = if (option.darkTextOnPrimary) Color(0xFF06131C) else Color.White
    )

private fun buildDarkColorScheme(accent: AppAccentPalette) = darkColorScheme(
    primary = accent.primary,
    onPrimary = accent.onPrimary,
    primaryContainer = accent.softBox,
    onPrimaryContainer = if (accent.option == AccentColorOption.SKY) SkyHighlight else Color.White,
    secondary = IndigoSecondary,
    onSecondary = SlateOnSecondary,
    tertiary = EmeraldTertiary,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = DarkError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer
)

private fun buildLightColorScheme(accent: AppAccentPalette) = lightColorScheme(
    primary = accent.primary,
    onPrimary = accent.onPrimary,
    primaryContainer = accent.softBox,
    onPrimaryContainer = Color(0xFF0F172A),
    secondary = LightSecondary,
    onSecondary = Color.White,
    tertiary = EmeraldTertiary,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutline,
    error = LightError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer
)

@Composable
fun ApkGodTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    accentColor: AccentColorOption = AccentColorOption.SKY,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }

    val accentPalette = accentPaletteFor(accentColor, useDark)
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> buildDarkColorScheme(accentPalette)
        else -> buildLightColorScheme(accentPalette)
    }

    CompositionLocalProvider(LocalAppAccentPalette provides accentPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ApkGodTypography,
            content = content
        )
    }
}

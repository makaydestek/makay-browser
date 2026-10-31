package com.makay.browser.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.makay.browser.data.ThemeRepository

/** Makay ekosistem ortak paleti — Cleaner / Wallpaper ile aynı */
val MakayPrimary = Color(0xFF3F8CFF)
val MakaySecondary = Color(0xFF2EB050)
val MakayTertiary = Color(0xFFFF9F0A)
val MakayBackground = Color(0xFFF5F5F5)
val MakaySurface = Color(0xFFFFFFFF)
val MakayError = Color(0xFFFF453A)
val MakayAmoled = Color(0xFF000000)
val MakayCardDark = Color(0xFF1C1C1E)

private val LightColorScheme = lightColorScheme(
    primary = MakayPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FF),
    onPrimaryContainer = Color(0xFF0A2A66),
    secondary = MakaySecondary,
    onSecondary = Color.White,
    tertiary = MakayTertiary,
    onTertiary = Color.White,
    background = MakayBackground,
    onBackground = Color(0xFF111111),
    surface = MakaySurface,
    onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFE8E8ED),
    onSurfaceVariant = Color(0xFF3A3A3C),
    error = MakayError,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = MakayPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1A3A7A),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = MakaySecondary,
    onSecondary = Color.White,
    tertiary = MakayTertiary,
    onTertiary = Color.Black,
    background = MakayAmoled,
    onBackground = Color.White,
    surface = MakayCardDark,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFF8E8E93),
    error = MakayError,
    onError = Color.White
)

@Composable
fun MakayBrowserTheme(
    themeRepository: ThemeRepository? = null,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val useDynamic = themeRepository?.dynamicColor?.collectAsState()?.value ?: dynamicColor
    val themeMode = themeRepository?.themeMode?.collectAsState()?.value

    val resolvedDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM, null -> darkTheme
    }

    val colorScheme = when {
        useDynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (resolvedDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        resolvedDark -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(colorScheme = colorScheme, content = content)
}

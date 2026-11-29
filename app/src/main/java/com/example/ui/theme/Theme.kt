package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

private val LightIceColorScheme = lightColorScheme(
    primary = IceLightPrimary,
    onPrimary = Color.White,
    primaryContainer = IceLightPrimaryContainer,
    onPrimaryContainer = IceLightOnPrimaryContainer,
    secondary = IceLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = IceLightSecondaryContainer,
    onSecondaryContainer = IceLightOnSecondaryContainer,
    tertiary = PlayoffGreenLight,
    onTertiary = Color.White,
    background = IceLightBackground,
    onBackground = IceLightTextPrimary,
    surface = IceLightSurface,
    onSurface = IceLightTextPrimary,
    surfaceVariant = IceLightSurfaceVariant,
    onSurfaceVariant = IceLightTextSecondary,
    outline = IceLightOutline,
    outlineVariant = IceLightOutline,
    error = IceLightLiveRed,
    onError = Color.White,
    errorContainer = IceLightLiveContainer,
    onErrorContainer = IceLightOnLiveContainer
)

private val DarkArenaColorScheme = darkColorScheme(
    primary = ArenaDarkPrimary,
    onPrimary = ArenaDarkOnPrimary,
    primaryContainer = ArenaDarkPrimaryContainer,
    onPrimaryContainer = ArenaDarkOnPrimaryContainer,
    secondary = ArenaDarkSecondary,
    onSecondary = ArenaDarkOnPrimary,
    secondaryContainer = ArenaDarkSecondaryContainer,
    onSecondaryContainer = ArenaDarkOnSecondaryContainer,
    tertiary = PlayoffGreenDark,
    onTertiary = ArenaDarkOnPrimary,
    background = ArenaDarkBackground,
    onBackground = ArenaDarkTextPrimary,
    surface = ArenaDarkSurface,
    onSurface = ArenaDarkTextPrimary,
    surfaceVariant = ArenaDarkSurfaceVariant,
    onSurfaceVariant = ArenaDarkTextSecondary,
    outline = ArenaDarkOutline,
    outlineVariant = ArenaDarkOutline,
    error = ArenaDarkLiveRed,
    onError = ArenaDarkOnLiveRed,
    errorContainer = ArenaDarkLiveContainer,
    onErrorContainer = ArenaDarkOnLiveContainer
)

data class ChlhlExtendedColors(
    val playoffAccent: Color,
    val awardGold: Color,
    val liveAccent: Color,
    val liveContainer: Color,
    val cardBorder: Color,
    val isDark: Boolean
)

val LocalChlhlColors = staticCompositionLocalOf {
    ChlhlExtendedColors(
        playoffAccent = PlayoffGreenLight,
        awardGold = AwardGoldLight,
        liveAccent = IceLightLiveRed,
        liveContainer = IceLightLiveContainer,
        cardBorder = IceLightOutline,
        isDark = false
    )
}

private val ChlhlShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun ChlhlTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (useDark) DarkArenaColorScheme else LightIceColorScheme
    val extendedColors = if (useDark) {
        ChlhlExtendedColors(
            playoffAccent = PlayoffGreenDark,
            awardGold = AwardGoldDark,
            liveAccent = ArenaDarkLiveRed,
            liveContainer = ArenaDarkLiveContainer,
            cardBorder = ArenaDarkOutline,
            isDark = true
        )
    } else {
        ChlhlExtendedColors(
            playoffAccent = PlayoffGreenLight,
            awardGold = AwardGoldLight,
            liveAccent = IceLightLiveRed,
            liveContainer = IceLightLiveContainer,
            cardBorder = IceLightOutline,
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !useDark
            insetsController.isAppearanceLightNavigationBars = !useDark
        }
    }

    CompositionLocalProvider(LocalChlhlColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ChlhlTypography,
            shapes = ChlhlShapes,
            content = content
        )
    }
}

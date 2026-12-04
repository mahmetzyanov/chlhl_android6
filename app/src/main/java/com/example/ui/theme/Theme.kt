package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

private val LightFlashscoreColorScheme = lightColorScheme(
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

private val DarkFlashscoreColorScheme = darkColorScheme(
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
    val headerBackground: Color,
    val headerContent: Color,
    val headerSecondary: Color,
    val sectionHeaderBg: Color,
    val playoffAccent: Color,
    val winGreen: Color,
    val drawAmber: Color,
    val lossRed: Color,
    val awardGold: Color,
    val liveAccent: Color,
    val liveContainer: Color,
    val cardBorder: Color,
    val isDark: Boolean
)

val LocalChlhlColors = staticCompositionLocalOf {
    ChlhlExtendedColors(
        headerBackground = FlashscoreNavy,
        headerContent = Color.White,
        headerSecondary = Color(0xFF9EB3BE),
        sectionHeaderBg = IceLightSurfaceVariant,
        playoffAccent = PlayoffGreenLight,
        winGreen = PlayoffGreenLight,
        drawAmber = AwardGoldLight,
        lossRed = LossRedLight,
        awardGold = AwardGoldLight,
        liveAccent = IceLightLiveRed,
        liveContainer = IceLightLiveContainer,
        cardBorder = IceLightOutline,
        isDark = false
    )
}

private val ChlhlShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp)
)

@Composable
fun resolveDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun ChlhlTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = resolveDarkTheme(themeMode)
    val context = LocalContext.current

    val targetScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> DarkFlashscoreColorScheme
        else -> LightFlashscoreColorScheme
    }

    val colorScheme = animateColorScheme(targetScheme)
    val extendedColors = if (useDark) {
        ChlhlExtendedColors(
            headerBackground = FlashscoreNavyDark,
            headerContent = Color.White,
            headerSecondary = Color(0xFF8EA3AE),
            sectionHeaderBg = ArenaDarkSurfaceVariant,
            playoffAccent = PlayoffGreenDark,
            winGreen = PlayoffGreenDark,
            drawAmber = AwardGoldDark,
            lossRed = LossRedDark,
            awardGold = AwardGoldDark,
            liveAccent = ArenaDarkLiveRed,
            liveContainer = ArenaDarkLiveContainer,
            cardBorder = colorScheme.outlineVariant,
            isDark = true
        )
    } else {
        ChlhlExtendedColors(
            headerBackground = FlashscoreNavy,
            headerContent = Color.White,
            headerSecondary = Color(0xFFA6BBC6),
            sectionHeaderBg = IceLightSurfaceVariant,
            playoffAccent = PlayoffGreenLight,
            winGreen = PlayoffGreenLight,
            drawAmber = AwardGoldLight,
            lossRed = LossRedLight,
            awardGold = AwardGoldLight,
            liveAccent = IceLightLiveRed,
            liveContainer = IceLightLiveContainer,
            cardBorder = colorScheme.outlineVariant,
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            // Top bar uses dark Flashscore navy (#001E28) in both light and dark modes
            insetsController.isAppearanceLightStatusBars = false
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

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    val animSpec = tween<Color>(durationMillis = 220)
    val primary by animateColorAsState(target.primary, animSpec, label = "theme_primary")
    val onPrimary by animateColorAsState(target.onPrimary, animSpec, label = "theme_on_primary")
    val primaryContainer by animateColorAsState(target.primaryContainer, animSpec, label = "theme_primary_container")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, animSpec, label = "theme_on_primary_container")
    val background by animateColorAsState(target.background, animSpec, label = "theme_background")
    val onBackground by animateColorAsState(target.onBackground, animSpec, label = "theme_on_background")
    val surface by animateColorAsState(target.surface, animSpec, label = "theme_surface")
    val onSurface by animateColorAsState(target.onSurface, animSpec, label = "theme_on_surface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, animSpec, label = "theme_surface_variant")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, animSpec, label = "theme_on_surface_variant")
    val outline by animateColorAsState(target.outline, animSpec, label = "theme_outline")
    val outlineVariant by animateColorAsState(target.outlineVariant, animSpec, label = "theme_outline_variant")

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        outline = outline,
        outlineVariant = outlineVariant
    )
}

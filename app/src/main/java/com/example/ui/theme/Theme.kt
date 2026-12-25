package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.JournalThemeId

private val ParchmentColorScheme = lightColorScheme(
    primary = ParchmentPrimary,
    onPrimary = ParchmentOnPrimary,
    primaryContainer = ParchmentPrimaryContainer,
    onPrimaryContainer = ParchmentOnPrimaryContainer,
    secondary = ParchmentSecondary,
    onSecondary = ParchmentOnSecondary,
    secondaryContainer = ParchmentSecondaryContainer,
    onSecondaryContainer = ParchmentOnSecondaryContainer,
    tertiary = ParchmentTertiary,
    onTertiary = ParchmentOnPrimary,
    background = ParchmentBg,
    onBackground = ParchmentInk,
    surface = ParchmentSurface,
    onSurface = ParchmentInk,
    surfaceVariant = ParchmentSurfaceAlt,
    onSurfaceVariant = ParchmentInkMuted,
    surfaceContainerLowest = ParchmentSurface,
    surfaceContainerLow = ParchmentBg,
    surfaceContainer = ParchmentSurfaceAlt,
    surfaceContainerHigh = ParchmentSurfaceHigh,
    surfaceContainerHighest = ParchmentDivider,
    outline = ParchmentDivider,
    outlineVariant = ParchmentDivider.copy(alpha = 0.65f),
    error = ParchmentError,
    onError = Color.White
)

private val MidnightColorScheme = darkColorScheme(
    primary = MidnightPrimary,
    onPrimary = MidnightOnPrimary,
    primaryContainer = MidnightPrimaryContainer,
    onPrimaryContainer = MidnightOnPrimaryContainer,
    secondary = MidnightSecondary,
    onSecondary = MidnightOnSecondary,
    secondaryContainer = MidnightSecondaryContainer,
    onSecondaryContainer = MidnightOnSecondaryContainer,
    tertiary = MidnightTertiary,
    onTertiary = MidnightOnPrimary,
    background = MidnightBg,
    onBackground = MidnightInk,
    surface = MidnightSurface,
    onSurface = MidnightInk,
    surfaceVariant = MidnightSurfaceAlt,
    onSurfaceVariant = MidnightInkMuted,
    surfaceContainerLowest = MidnightBg,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = MidnightSurfaceAlt,
    surfaceContainerHigh = MidnightSurfaceHigh,
    surfaceContainerHighest = MidnightDivider,
    outline = MidnightDivider,
    outlineVariant = MidnightDivider.copy(alpha = 0.6f),
    error = MidnightError,
    onError = Color(0xFF2D0A08)
)

private val SageColorScheme = lightColorScheme(
    primary = SagePrimary,
    onPrimary = SageOnPrimary,
    primaryContainer = SagePrimaryContainer,
    onPrimaryContainer = SageOnPrimaryContainer,
    secondary = SageSecondary,
    onSecondary = SageOnSecondary,
    secondaryContainer = SageSecondaryContainer,
    onSecondaryContainer = SageOnSecondaryContainer,
    tertiary = SageTertiary,
    onTertiary = Color.White,
    background = SageBg,
    onBackground = SageInk,
    surface = SageSurface,
    onSurface = SageInk,
    surfaceVariant = SageSurfaceAlt,
    onSurfaceVariant = SageInkMuted,
    surfaceContainerLowest = SageSurface,
    surfaceContainerLow = SageBg,
    surfaceContainer = SageSurfaceAlt,
    surfaceContainerHigh = SageSurfaceHigh,
    surfaceContainerHighest = SageDivider,
    outline = SageDivider,
    outlineVariant = SageDivider.copy(alpha = 0.65f),
    error = SageError,
    onError = Color.White
)

private val DuskColorScheme = darkColorScheme(
    primary = DuskPrimary,
    onPrimary = DuskOnPrimary,
    primaryContainer = DuskPrimaryContainer,
    onPrimaryContainer = DuskOnPrimaryContainer,
    secondary = DuskSecondary,
    onSecondary = DuskOnSecondary,
    secondaryContainer = DuskSecondaryContainer,
    onSecondaryContainer = DuskOnSecondaryContainer,
    tertiary = DuskTertiary,
    onTertiary = DuskOnPrimary,
    background = DuskBg,
    onBackground = DuskInk,
    surface = DuskSurface,
    onSurface = DuskInk,
    surfaceVariant = DuskSurfaceAlt,
    onSurfaceVariant = DuskInkMuted,
    surfaceContainerLowest = DuskBg,
    surfaceContainerLow = DuskSurface,
    surfaceContainer = DuskSurfaceAlt,
    surfaceContainerHigh = DuskSurfaceHigh,
    surfaceContainerHighest = DuskDivider,
    outline = DuskDivider,
    outlineVariant = DuskDivider.copy(alpha = 0.6f),
    error = DuskError,
    onError = Color(0xFF2E0B09)
)

val MyStoryShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class JournalExtraColors(
    val isDark: Boolean,
    val hairline: Color,
    val quoteBar: Color,
    val heroScrimTop: Color,
    val heroScrimBottom: Color,
    val privateBadgeBg: Color,
    val privateBadgeFg: Color,
    val publicBadgeBg: Color,
    val publicBadgeFg: Color
)

private val LocalJournalColors = staticCompositionLocalOf {
    JournalExtraColors(
        isDark = false,
        hairline = ParchmentDivider,
        quoteBar = ParchmentPrimary,
        heroScrimTop = Color(0x331B130C),
        heroScrimBottom = Color(0xCC241810),
        privateBadgeBg = ParchmentSurfaceAlt,
        privateBadgeFg = ParchmentInkMuted,
        publicBadgeBg = ParchmentSecondaryContainer,
        publicBadgeFg = ParchmentOnSecondaryContainer
    )
}

object JournalTheme {
    val extra: JournalExtraColors
        @Composable
        @ReadOnlyComposable
        get() = LocalJournalColors.current
}

fun themePreviewSwatches(themeId: JournalThemeId): Triple<Color, Color, Color> = when (themeId) {
    JournalThemeId.PARCHMENT -> Triple(ParchmentBg, ParchmentSurface, ParchmentPrimary)
    JournalThemeId.MIDNIGHT_INK -> Triple(MidnightBg, MidnightSurface, MidnightPrimary)
    JournalThemeId.BOTANICAL_SAGE -> Triple(SageBg, SageSurface, SagePrimary)
    JournalThemeId.DUSK_VELVET -> Triple(DuskBg, DuskSurface, DuskPrimary)
}

@Composable
fun MyStoryTheme(
    themeId: JournalThemeId = JournalThemeId.PARCHMENT,
    content: @Composable () -> Unit
) {
    val (colorScheme: ColorScheme, extra: JournalExtraColors) = when (themeId) {
        JournalThemeId.PARCHMENT -> ParchmentColorScheme to JournalExtraColors(
            isDark = false,
            hairline = ParchmentDivider,
            quoteBar = ParchmentPrimary,
            heroScrimTop = Color(0x381E150D),
            heroScrimBottom = Color(0xD924170F),
            privateBadgeBg = ParchmentSurfaceAlt,
            privateBadgeFg = ParchmentInkMuted,
            publicBadgeBg = ParchmentSecondaryContainer,
            publicBadgeFg = ParchmentOnSecondaryContainer
        )
        JournalThemeId.MIDNIGHT_INK -> MidnightColorScheme to JournalExtraColors(
            isDark = true,
            hairline = MidnightDivider,
            quoteBar = MidnightPrimary,
            heroScrimTop = Color(0x4D0A0D12),
            heroScrimBottom = Color(0xE60D1117),
            privateBadgeBg = MidnightSurfaceHigh,
            privateBadgeFg = MidnightInkMuted,
            publicBadgeBg = MidnightSecondaryContainer,
            publicBadgeFg = MidnightOnSecondaryContainer
        )
        JournalThemeId.BOTANICAL_SAGE -> SageColorScheme to JournalExtraColors(
            isDark = false,
            hairline = SageDivider,
            quoteBar = SagePrimary,
            heroScrimTop = Color(0x33142017),
            heroScrimBottom = Color(0xD916241A),
            privateBadgeBg = SageSurfaceAlt,
            privateBadgeFg = SageInkMuted,
            publicBadgeBg = SagePrimaryContainer,
            publicBadgeFg = SageOnPrimaryContainer
        )
        JournalThemeId.DUSK_VELVET -> DuskColorScheme to JournalExtraColors(
            isDark = true,
            hairline = DuskDivider,
            quoteBar = DuskPrimary,
            heroScrimTop = Color(0x4D130E14),
            heroScrimBottom = Color(0xE6151017),
            privateBadgeBg = DuskSurfaceHigh,
            privateBadgeFg = DuskInkMuted,
            publicBadgeBg = DuskSecondaryContainer,
            publicBadgeFg = DuskOnSecondaryContainer
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !extra.isDark
            insetsController.isAppearanceLightNavigationBars = !extra.isDark
        }
    }

    CompositionLocalProvider(LocalJournalColors provides extra) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MyStoryTypography,
            shapes = MyStoryShapes,
            content = content
        )
    }
}

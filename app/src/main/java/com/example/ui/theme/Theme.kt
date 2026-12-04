package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.data.AccentColor
import com.example.data.MainThemeColor

val DawnShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

data class SurfacePalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    val outline: Color,
    val outlineVariant: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val error: Color,
    val errorContainer: Color
)

data class AccentPalette(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color
)

data class IconPreviewColors(
    val backgroundStart: Color,
    val backgroundEnd: Color,
    val glyphColor: Color
)

private val ObsidianSurfacePalette = SurfacePalette(
    isDark = true,
    background = ObsidianBg,
    surface = ObsidianSurface,
    surfaceHigh = ObsidianSurfaceHigh,
    surfaceHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    onSurface = WarmTextPrimary,
    onSurfaceVariant = WarmTextSecondary,
    error = ErrorRedDark,
    errorContainer = ErrorContainerDark
)

private val AlabasterSurfacePalette = SurfacePalette(
    isDark = false,
    background = AlabasterBg,
    surface = AlabasterSurface,
    surfaceHigh = AlabasterSurfaceHigh,
    surfaceHighest = AlabasterSurfaceHighest,
    outline = AlabasterOutline,
    outlineVariant = AlabasterOutlineVariant,
    onSurface = InkTextPrimary,
    onSurfaceVariant = InkTextSecondary,
    error = ErrorRedLight,
    errorContainer = ErrorContainerLight
)

private val MidnightSurfacePalette = SurfacePalette(
    isDark = true,
    background = MidnightBg,
    surface = MidnightSurface,
    surfaceHigh = MidnightSurfaceHigh,
    surfaceHighest = MidnightSurfaceHighest,
    outline = MidnightOutline,
    outlineVariant = MidnightOutlineVariant,
    onSurface = MidnightTextPrimary,
    onSurfaceVariant = MidnightTextSecondary,
    error = ErrorRedDark,
    errorContainer = ErrorContainerDark
)

private val ForestSurfacePalette = SurfacePalette(
    isDark = true,
    background = ForestBg,
    surface = ForestSurface,
    surfaceHigh = ForestSurfaceHigh,
    surfaceHighest = ForestSurfaceHighest,
    outline = ForestOutline,
    outlineVariant = ForestOutlineVariant,
    onSurface = ForestTextPrimary,
    onSurfaceVariant = ForestTextSecondary,
    error = ErrorRedDark,
    errorContainer = ErrorContainerDark
)

private val PlumSurfacePalette = SurfacePalette(
    isDark = true,
    background = PlumBg,
    surface = PlumSurface,
    surfaceHigh = PlumSurfaceHigh,
    surfaceHighest = PlumSurfaceHighest,
    outline = PlumOutline,
    outlineVariant = PlumOutlineVariant,
    onSurface = PlumTextPrimary,
    onSurfaceVariant = PlumTextSecondary,
    error = ErrorRedDark,
    errorContainer = ErrorContainerDark
)

fun resolveIsDark(mainThemeColor: MainThemeColor, systemIsDark: Boolean): Boolean =
    when (mainThemeColor) {
        MainThemeColor.DEFAULT -> systemIsDark
        MainThemeColor.ALABASTER -> false
        MainThemeColor.OBSIDIAN,
        MainThemeColor.MIDNIGHT,
        MainThemeColor.FOREST,
        MainThemeColor.PLUM -> true
    }

fun surfacePaletteFor(mainThemeColor: MainThemeColor, systemIsDark: Boolean): SurfacePalette =
    when (mainThemeColor) {
        MainThemeColor.DEFAULT -> if (systemIsDark) ObsidianSurfacePalette else AlabasterSurfacePalette
        MainThemeColor.OBSIDIAN -> ObsidianSurfacePalette
        MainThemeColor.MIDNIGHT -> MidnightSurfacePalette
        MainThemeColor.FOREST -> ForestSurfacePalette
        MainThemeColor.PLUM -> PlumSurfacePalette
        MainThemeColor.ALABASTER -> AlabasterSurfacePalette
    }

fun accentPaletteFor(accentColor: AccentColor, isDark: Boolean): AccentPalette =
    if (isDark) {
        when (accentColor) {
            AccentColor.AMBER -> AccentPalette(
                primary = AmberGlow,
                onPrimary = AmberOnPrimary,
                primaryContainer = AmberContainer,
                onPrimaryContainer = AmberOnContainer,
                secondary = SunriseGold,
                onSecondary = SunriseOnSecondary,
                secondaryContainer = SunriseContainer,
                onSecondaryContainer = SunriseOnContainer,
                tertiary = CoralAccent,
                onTertiary = CoralOnTertiary,
                tertiaryContainer = CoralContainer,
                onTertiaryContainer = CoralOnContainer
            )
            AccentColor.CORAL -> AccentPalette(
                primary = Color(0xFFFF8A7A),
                onPrimary = Color(0xFF470C06),
                primaryContainer = Color(0xFF661B12),
                onPrimaryContainer = Color(0xFFFFDAD4),
                secondary = Color(0xFFE7BDB6),
                onSecondary = Color(0xFF3E2622),
                secondaryContainer = Color(0xFF563B37),
                onSecondaryContainer = Color(0xFFFFDAD4),
                tertiary = AmberGlow,
                onTertiary = AmberOnPrimary,
                tertiaryContainer = AmberContainer,
                onTertiaryContainer = AmberOnContainer
            )
            AccentColor.TEAL -> AccentPalette(
                primary = Color(0xFF4FD8C6),
                onPrimary = Color(0xFF003731),
                primaryContainer = Color(0xFF005048),
                onPrimaryContainer = Color(0xFF71F7E3),
                secondary = Color(0xFFB1CCC6),
                onSecondary = Color(0xFF1C3531),
                secondaryContainer = Color(0xFF334B47),
                onSecondaryContainer = Color(0xFFCDE8E2),
                tertiary = Color(0xFFA8C8FF),
                onTertiary = Color(0xFF08305F),
                tertiaryContainer = Color(0xFF234777),
                onTertiaryContainer = Color(0xFFD5E3FF)
            )
            AccentColor.COBALT -> AccentPalette(
                primary = Color(0xFF7AB8FF),
                onPrimary = Color(0xFF002F5C),
                primaryContainer = Color(0xFF004684),
                onPrimaryContainer = Color(0xFFD2E4FF),
                secondary = Color(0xFFBAC8DB),
                onSecondary = Color(0xFF253140),
                secondaryContainer = Color(0xFF3B4858),
                onSecondaryContainer = Color(0xFFD6E4F7),
                tertiary = Color(0xFFB8C3FF),
                onTertiary = Color(0xFF212B66),
                tertiaryContainer = Color(0xFF38427E),
                onTertiaryContainer = Color(0xFFDDE1FF)
            )
            AccentColor.EMERALD -> AccentPalette(
                primary = Color(0xFF6EE09B),
                onPrimary = Color(0xFF00391D),
                primaryContainer = Color(0xFF00522C),
                onPrimaryContainer = Color(0xFF8BFDB6),
                secondary = Color(0xFFB6CCB9),
                onSecondary = Color(0xFF223527),
                secondaryContainer = Color(0xFF384B3D),
                onSecondaryContainer = Color(0xFFD2E8D5),
                tertiary = Color(0xFFA5CED0),
                onTertiary = Color(0xFF073638),
                tertiaryContainer = Color(0xFF234D4F),
                onTertiaryContainer = Color(0xFFC1EAEC)
            )
            AccentColor.LAVENDER -> AccentPalette(
                primary = Color(0xFFC8B3FF),
                onPrimary = Color(0xFF331B75),
                primaryContainer = Color(0xFF4A348D),
                onPrimaryContainer = Color(0xFFE5DEFF),
                secondary = Color(0xFFCBC3DC),
                onSecondary = Color(0xFF322E41),
                secondaryContainer = Color(0xFF494458),
                onSecondaryContainer = Color(0xFFE7DFF8),
                tertiary = Color(0xFFF4B2CC),
                onTertiary = Color(0xFF4C1F34),
                tertiaryContainer = Color(0xFF65354B),
                onTertiaryContainer = Color(0xFFFFD8E6)
            )
        }
    } else {
        when (accentColor) {
            AccentColor.AMBER -> AccentPalette(
                primary = AmberDeep,
                onPrimary = AmberLightOnPrimary,
                primaryContainer = AmberLightContainer,
                onPrimaryContainer = AmberLightOnContainer,
                secondary = SandSecondary,
                onSecondary = AmberLightOnPrimary,
                secondaryContainer = SandLightContainer,
                onSecondaryContainer = SandLightOnContainer,
                tertiary = TerracottaTertiary,
                onTertiary = AmberLightOnPrimary,
                tertiaryContainer = TerracottaLightContainer,
                onTertiaryContainer = TerracottaLightOnContainer
            )
            AccentColor.CORAL -> AccentPalette(
                primary = Color(0xFFC43E30),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFDAD4),
                onPrimaryContainer = Color(0xFF410002),
                secondary = Color(0xFF775651),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFFFDAD4),
                onSecondaryContainer = Color(0xFF2C1512),
                tertiary = Color(0xFF9B6500),
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFFFDEA8),
                onTertiaryContainer = Color(0xFF331E00)
            )
            AccentColor.TEAL -> AccentPalette(
                primary = Color(0xFF006B60),
                onPrimary = Color.White,
                primaryContainer = Color(0xFF7CF8E6),
                onPrimaryContainer = Color(0xFF00201C),
                secondary = Color(0xFF4A635F),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFCCE8E2),
                onSecondaryContainer = Color(0xFF06201C),
                tertiary = Color(0xFF3F6374),
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFC3E8FB),
                onTertiaryContainer = Color(0xFF001F2A)
            )
            AccentColor.COBALT -> AccentPalette(
                primary = Color(0xFF1560B5),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFD5E3FF),
                onPrimaryContainer = Color(0xFF001C3B),
                secondary = Color(0xFF545F71),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFD8E3F8),
                onSecondaryContainer = Color(0xFF111C2B),
                tertiary = Color(0xFF5D55A6),
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFE4DFFF),
                onTertiaryContainer = Color(0xFF180C60)
            )
            AccentColor.EMERALD -> AccentPalette(
                primary = Color(0xFF157845),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFA4F5C1),
                onPrimaryContainer = Color(0xFF00210E),
                secondary = Color(0xFF4F6354),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFD1E8D5),
                onSecondaryContainer = Color(0xFF0C1F13),
                tertiary = Color(0xFF3B6470),
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFBEEAF7),
                onTertiaryContainer = Color(0xFF001F27)
            )
            AccentColor.LAVENDER -> AccentPalette(
                primary = Color(0xFF6349B0),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE7DEFF),
                onPrimaryContainer = Color(0xFF1F005F),
                secondary = Color(0xFF615B71),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE7DFF8),
                onSecondaryContainer = Color(0xFF1D192B),
                tertiary = Color(0xFF7D5263),
                onTertiary = Color.White,
                tertiaryContainer = Color(0xFFFFD8E6),
                onTertiaryContainer = Color(0xFF311020)
            )
        }
    }

fun buildDawnColorScheme(
    mainThemeColor: MainThemeColor,
    accentColor: AccentColor,
    systemIsDark: Boolean
): ColorScheme {
    val surface = surfacePaletteFor(mainThemeColor, systemIsDark)
    val accent = accentPaletteFor(accentColor, surface.isDark)
    return if (surface.isDark) {
        darkColorScheme(
            primary = accent.primary,
            onPrimary = accent.onPrimary,
            primaryContainer = accent.primaryContainer,
            onPrimaryContainer = accent.onPrimaryContainer,
            secondary = accent.secondary,
            onSecondary = accent.onSecondary,
            secondaryContainer = accent.secondaryContainer,
            onSecondaryContainer = accent.onSecondaryContainer,
            tertiary = accent.tertiary,
            onTertiary = accent.onTertiary,
            tertiaryContainer = accent.tertiaryContainer,
            onTertiaryContainer = accent.onTertiaryContainer,
            background = surface.background,
            onBackground = surface.onSurface,
            surface = surface.surface,
            onSurface = surface.onSurface,
            surfaceVariant = surface.surfaceHigh,
            onSurfaceVariant = surface.onSurfaceVariant,
            surfaceContainerLowest = surface.background,
            surfaceContainerLow = surface.surface,
            surfaceContainer = surface.surfaceHigh,
            surfaceContainerHigh = surface.surfaceHighest,
            surfaceContainerHighest = surface.surfaceHighest,
            outline = surface.outline,
            outlineVariant = surface.outlineVariant,
            error = surface.error,
            errorContainer = surface.errorContainer
        )
    } else {
        lightColorScheme(
            primary = accent.primary,
            onPrimary = accent.onPrimary,
            primaryContainer = accent.primaryContainer,
            onPrimaryContainer = accent.onPrimaryContainer,
            secondary = accent.secondary,
            onSecondary = accent.onSecondary,
            secondaryContainer = accent.secondaryContainer,
            onSecondaryContainer = accent.onSecondaryContainer,
            tertiary = accent.tertiary,
            onTertiary = accent.onTertiary,
            tertiaryContainer = accent.tertiaryContainer,
            onTertiaryContainer = accent.onTertiaryContainer,
            background = surface.background,
            onBackground = surface.onSurface,
            surface = surface.surface,
            onSurface = surface.onSurface,
            surfaceVariant = surface.surfaceHigh,
            onSurfaceVariant = surface.onSurfaceVariant,
            surfaceContainerLowest = surface.surface,
            surfaceContainerLow = surface.background,
            surfaceContainer = surface.surfaceHigh,
            surfaceContainerHigh = surface.surfaceHighest,
            surfaceContainerHighest = surface.surfaceHighest,
            outline = surface.outline,
            outlineVariant = surface.outlineVariant,
            error = surface.error,
            errorContainer = surface.errorContainer
        )
    }
}

fun mainThemeSwatchColor(mainThemeColor: MainThemeColor): Color =
    when (mainThemeColor) {
        MainThemeColor.DEFAULT -> ObsidianSurface
        MainThemeColor.OBSIDIAN -> ObsidianSurface
        MainThemeColor.MIDNIGHT -> MidnightSurfaceHigh
        MainThemeColor.FOREST -> ForestSurfaceHigh
        MainThemeColor.PLUM -> PlumSurfaceHigh
        MainThemeColor.ALABASTER -> AlabasterBg
    }

fun accentSwatchColor(accentColor: AccentColor): Color =
    accentPaletteFor(accentColor, isDark = true).primary

fun accentNotificationArgb(accentColor: AccentColor): Int =
    accentPaletteFor(accentColor, isDark = true).primary.toArgb()

fun iconPreviewColorsFor(
    mainThemeColor: MainThemeColor,
    accentColor: AccentColor
): IconPreviewColors {
    val (bgStart, bgEnd) = when (mainThemeColor) {
        MainThemeColor.DEFAULT,
        MainThemeColor.OBSIDIAN -> Color(0xFF24211B) to Color(0xFF12110E)
        MainThemeColor.MIDNIGHT -> Color(0xFF1B2A47) to Color(0xFF0B111E)
        MainThemeColor.FOREST -> Color(0xFF1B3225) to Color(0xFF0C1611)
        MainThemeColor.PLUM -> Color(0xFF2E1F3A) to Color(0xFF150F1A)
        MainThemeColor.ALABASTER -> Color(0xFFFFFDF9) to Color(0xFFE6DCC8)
    }
    val useLightIconGlyph = mainThemeColor == MainThemeColor.ALABASTER
    val glyphColor = accentPaletteFor(accentColor, isDark = !useLightIconGlyph).primary
    return IconPreviewColors(
        backgroundStart = bgStart,
        backgroundEnd = bgEnd,
        glyphColor = glyphColor
    )
}

@Composable
fun DawnTheme(
    mainThemeColor: MainThemeColor = MainThemeColor.DEFAULT,
    accentColor: AccentColor = AccentColor.AMBER,
    darkThemeOverride: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val systemDark = darkThemeOverride ?: isSystemInDarkTheme()
    val colorScheme = buildDawnColorScheme(
        mainThemeColor = mainThemeColor,
        accentColor = accentColor,
        systemIsDark = systemDark
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DawnTypography,
        shapes = DawnShapes,
        content = content
    )
}

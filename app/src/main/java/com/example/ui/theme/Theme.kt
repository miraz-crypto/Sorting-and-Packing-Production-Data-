package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class GradeColors(
    val gradeA: Color,
    val gradeASoft: Color,
    val gradeB: Color,
    val gradeBSoft: Color,
    val rejection: Color,
    val rejectionSoft: Color,
    val border: Color,
    val plant1: Color,
    val plant2: Color,
    val plant3: Color
)

val LocalGradeColors = staticCompositionLocalOf {
    GradeColors(
        gradeA = GradeAGreen,
        gradeASoft = GradeASoftLight,
        gradeB = GradeBAmber,
        gradeBSoft = GradeBSoftLight,
        rejection = GradeRejectionRed,
        rejectionSoft = GradeRejectionSoftLight,
        border = SurfaceLightBorder,
        plant1 = Plant1Color,
        plant2 = Plant2Color,
        plant3 = Plant3Color
    )
}

private val LightColorScheme = lightColorScheme(
    primary = SlateTealPrimary,
    onPrimary = Color.White,
    primaryContainer = SlateTealContainer,
    onPrimaryContainer = OnSlateTealContainer,
    secondary = TerracottaSecondary,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = OnTerracottaContainer,
    tertiary = KilnGoldTertiary,
    onTertiary = Color.White,
    tertiaryContainer = KilnGoldContainer,
    onTertiaryContainer = OnKilnGoldContainer,
    background = SurfaceLightBg,
    onBackground = TextPrimaryLight,
    surface = SurfaceLightCard,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceLightVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = SurfaceLightBorder,
    outlineVariant = SurfaceLightVariant,
    error = GradeRejectionRed,
    onError = Color.White,
    errorContainer = GradeRejectionSoftLight,
    onErrorContainer = GradeRejectionRed
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF5DC1BF),
    onPrimary = Color(0xFF042627),
    primaryContainer = Color(0xFF154F51),
    onPrimaryContainer = Color(0xFFCDECEB),
    secondary = Color(0xFFE79565),
    onSecondary = Color(0xFF3E1805),
    secondaryContainer = Color(0xFF5E2B11),
    onSecondaryContainer = Color(0xFFFFDEC9),
    tertiary = Color(0xFFF3C35F),
    onTertiary = Color(0xFF3B2202),
    tertiaryContainer = Color(0xFF543506),
    onTertiaryContainer = Color(0xFFFFEAB9),
    background = SurfaceDarkBg,
    onBackground = TextPrimaryDark,
    surface = SurfaceDarkCard,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceDarkVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = SurfaceDarkBorder,
    outlineVariant = SurfaceDarkVariant,
    error = GradeRejectionRedDark,
    onError = Color(0xFF3F0707),
    errorContainer = GradeRejectionSoftDark,
    onErrorContainer = Color(0xFFFFD0D0)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SortingPackingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val gradeColors = if (darkTheme) {
        GradeColors(
            gradeA = GradeAGreenDark,
            gradeASoft = GradeASoftDark,
            gradeB = GradeBAmberDark,
            gradeBSoft = GradeBSoftDark,
            rejection = GradeRejectionRedDark,
            rejectionSoft = GradeRejectionSoftDark,
            border = SurfaceDarkBorder,
            plant1 = Color(0xFF2DD4BF),
            plant2 = Color(0xFFFB923C),
            plant3 = Color(0xFF60A5FA)
        )
    } else {
        GradeColors(
            gradeA = GradeAGreen,
            gradeASoft = GradeASoftLight,
            gradeB = GradeBAmber,
            gradeBSoft = GradeBSoftLight,
            rejection = GradeRejectionRed,
            rejectionSoft = GradeRejectionSoftLight,
            border = SurfaceLightBorder,
            plant1 = Plant1Color,
            plant2 = Plant2Color,
            plant3 = Plant3Color
        )
    }

    CompositionLocalProvider(LocalGradeColors provides gradeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}

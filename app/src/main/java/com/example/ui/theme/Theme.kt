package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.Subject

private val LightColorScheme = lightColorScheme(
    primary = BlueprintNavy,
    onPrimary = Color.White,
    primaryContainer = BlueprintIndigoSoft,
    onPrimaryContainer = BlueprintIndigoDark,
    secondary = PhysicsTeal,
    onSecondary = Color.White,
    secondaryContainer = PhysicsTealContainer,
    onSecondaryContainer = PhysicsTealOnContainer,
    tertiary = ChemistryEmerald,
    onTertiary = Color.White,
    tertiaryContainer = ChemistryEmeraldContainer,
    onTertiaryContainer = ChemistryEmeraldOnContainer,
    background = PaperLightBg,
    onBackground = InkLightPrimary,
    surface = PaperLightSurface,
    onSurface = InkLightPrimary,
    surfaceVariant = PaperLightSurfaceVariant,
    onSurfaceVariant = InkLightSecondary,
    surfaceContainerLowest = PaperLightSurface,
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainer = PaperLightSurfaceVariant,
    surfaceContainerHigh = PaperLightSurfaceHigh,
    surfaceContainerHighest = Color(0xFFDCE3EE),
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = RevisionCrimson,
    onError = Color.White,
    errorContainer = RevisionCrimsonContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = MathsBlueDark,
    onPrimary = Color(0xFF0A192F),
    primaryContainer = MathsBlueDarkContainer,
    onPrimaryContainer = Color(0xFFBFDBFE),
    secondary = PhysicsTealDark,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = PhysicsTealDarkContainer,
    onSecondaryContainer = Color(0xFFA5F3FC),
    tertiary = ChemistryEmeraldDark,
    onTertiary = Color(0xFF022C22),
    tertiaryContainer = ChemistryEmeraldDarkContainer,
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = PaperDarkBg,
    onBackground = InkDarkPrimary,
    surface = PaperDarkSurface,
    onSurface = InkDarkPrimary,
    surfaceVariant = PaperDarkSurfaceVariant,
    onSurfaceVariant = InkDarkSecondary,
    surfaceContainerLowest = PaperDarkBg,
    surfaceContainerLow = Color(0xFF0E1726),
    surfaceContainer = PaperDarkSurface,
    surfaceContainerHigh = PaperDarkSurfaceVariant,
    surfaceContainerHighest = PaperDarkSurfaceHigh,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = RevisionCrimsonDark,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA)
)

val JeeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

data class SubjectAccent(
    val primary: Color,
    val container: Color,
    val onContainer: Color
)

@Composable
fun subjectAccent(subject: Subject, darkTheme: Boolean = isSystemInDarkTheme()): SubjectAccent {
    return when (subject) {
        Subject.MATHS -> if (darkTheme) {
            SubjectAccent(MathsBlueDark, MathsBlueDarkContainer, Color(0xFFBFDBFE))
        } else {
            SubjectAccent(MathsBlue, MathsBlueContainer, MathsBlueOnContainer)
        }
        Subject.PHYSICS -> if (darkTheme) {
            SubjectAccent(PhysicsTealDark, PhysicsTealDarkContainer, Color(0xFFA5F3FC))
        } else {
            SubjectAccent(PhysicsTeal, PhysicsTealContainer, PhysicsTealOnContainer)
        }
        Subject.CHEMISTRY -> if (darkTheme) {
            SubjectAccent(ChemistryEmeraldDark, ChemistryEmeraldDarkContainer, Color(0xFFA7F3D0))
        } else {
            SubjectAccent(ChemistryEmerald, ChemistryEmeraldContainer, ChemistryEmeraldOnContainer)
        }
        Subject.GENERAL -> if (darkTheme) {
            SubjectAccent(GeneralSlateDark, GeneralSlateDarkContainer, Color(0xFFCBD5E1))
        } else {
            SubjectAccent(GeneralSlate, GeneralSlateContainer, InkLightPrimary)
        }
    }
}

@Composable
fun JeeNoteTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = JeeTypography,
        shapes = JeeShapes,
        content = content
    )
}

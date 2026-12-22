package id.paslab.editor.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.paslab.editor.R

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold)
)

val PasLabMonoStyle = TextStyle(
    fontFamily = JetBrainsMonoFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.sp,
    fontFeatureSettings = "tnum"
)

val PasLabMonoCompactStyle = TextStyle(
    fontFamily = JetBrainsMonoFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    letterSpacing = 0.sp,
    fontFeatureSettings = "tnum"
)

private val DarkStudioColorScheme = darkColorScheme(
    primary = Color(0xFFF2F0EA),
    onPrimary = Color(0xFF141619),
    primaryContainer = Color(0xFF282B33),
    onPrimaryContainer = Color(0xFFF2F0EA),
    secondary = Color(0xFFD4953B),
    onSecondary = Color(0xFF1B1408),
    secondaryContainer = Color(0xFF332613),
    onSecondaryContainer = Color(0xFFF0C886),
    tertiary = Color(0xFF2EA86B),
    onTertiary = Color(0xFF071F12),
    tertiaryContainer = Color(0xFF123020),
    onTertiaryContainer = Color(0xFF8BE0B2),
    background = Color(0xFF101113),
    onBackground = Color(0xFFECEAE3),
    surface = Color(0xFF101113),
    onSurface = Color(0xFFECEAE3),
    surfaceVariant = Color(0xFF1D2026),
    onSurfaceVariant = Color(0xFFA7ACB5),
    surfaceContainerLowest = Color(0xFF0B0C0E),
    surfaceContainerLow = Color(0xFF16181C),
    surfaceContainer = Color(0xFF1D2026),
    surfaceContainerHigh = Color(0xFF252931),
    surfaceContainerHighest = Color(0xFF2E333D),
    outline = Color(0xFF3A404B),
    outlineVariant = Color(0xFF282D35),
    error = Color(0xFFE56B6F),
    onError = Color(0xFF2A090B),
    errorContainer = Color(0xFF3D1719),
    onErrorContainer = Color(0xFFF7B8BA)
)

private val LightPrintLabColorScheme = lightColorScheme(
    primary = Color(0xFF16181B),
    onPrimary = Color(0xFFF6F5F0),
    primaryContainer = Color(0xFFE2DFD7),
    onPrimaryContainer = Color(0xFF16181B),
    secondary = Color(0xFF9E6312),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF3E4CE),
    onSecondaryContainer = Color(0xFF472B04),
    tertiary = Color(0xFF1B7A4B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD6EDE0),
    onTertiaryContainer = Color(0xFF0A3921),
    background = Color(0xFFF4F3EF),
    onBackground = Color(0xFF17191C),
    surface = Color(0xFFF4F3EF),
    onSurface = Color(0xFF17191C),
    surfaceVariant = Color(0xFFEFECE5),
    onSurfaceVariant = Color(0xFF585D66),
    surfaceContainerLowest = Color(0xFFE9E7E1),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFEFECE5),
    surfaceContainerHigh = Color(0xFFE4E0D8),
    surfaceContainerHighest = Color(0xFFDAD5CC),
    outline = Color(0xFFC7C2B8),
    outlineVariant = Color(0xFFDDD9D0),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

val PasLabTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp
    )
)

val PasLabShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun PasLabTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkStudioColorScheme else LightPrintLabColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = PasLabTypography,
        shapes = PasLabShapes,
        content = content
    )
}

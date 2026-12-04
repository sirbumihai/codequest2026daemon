package ro.hackathon.taskvault.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Paleta aplicației: indigo (încredere, securitate) + teal (acțiune), fundal ușor rece. */
object Palette {
    val Indigo = Color(0xFF4F46E5)
    val IndigoDark = Color(0xFF3730A3)
    val IndigoLight = Color(0xFFE0E7FF)
    val Teal = Color(0xFF0D9488)
    val TealLight = Color(0xFFCCFBF1)
    val Amber = Color(0xFFD97706)
    val AmberLight = Color(0xFFFEF3C7)
    val Red = Color(0xFFDC2626)
    val RedLight = Color(0xFFFEE2E2)
    val Green = Color(0xFF16A34A)
    val GreenLight = Color(0xFFDCFCE7)
    val Slate = Color(0xFF64748B)
    val SlateLight = Color(0xFFF1F5F9)
    val Background = Color(0xFFF6F7FB)
}

private val Colors = lightColorScheme(
    primary = Palette.Indigo,
    onPrimary = Color.White,
    primaryContainer = Palette.IndigoLight,
    onPrimaryContainer = Palette.IndigoDark,
    secondary = Palette.Teal,
    onSecondary = Color.White,
    secondaryContainer = Palette.TealLight,
    onSecondaryContainer = Color(0xFF134E4A),
    tertiary = Palette.Amber,
    error = Palette.Red,
    background = Palette.Background,
    surface = Color.White,
    surfaceVariant = Color(0xFFEEF0F7),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = t.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun TaskVaultTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, shapes = AppShapes, typography = AppTypography, content = content)
}

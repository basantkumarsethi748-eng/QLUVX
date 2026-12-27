package com.example.qluvx.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qluvx.R

object QoraColors {
    val BgOled = Color(0xFF0A0A0F)
    val Surface = Color(0xFF13131E)
    val SurfaceGlass = Color(0xCC181826)
    val SurfaceElevated = Color(0xFF1E1E30)
    val Border = Color(0xFF2B2B40)
    val BorderBright = Color(0x3DFFFFFF)

    val Coral = Color(0xFFFF4D6D)
    val Violet = Color(0xFF8B5CF6)
    val Teal = Color(0xFF14B8A6)
    val Amber = Color(0xFFFBBF24)
    val OnlineGreen = Color(0xFF22C55E)
    val Danger = Color(0xFFFB7185)

    val TextPrimary = Color(0xFFF8F8FC)
    val TextSecondary = Color(0xFFA4A4BE)
    val TextMuted = Color(0xFF6E6E8A)

    val PrimaryGradient = Brush.horizontalGradient(listOf(Coral, Violet))
    val SpectrumGradient = Brush.linearGradient(listOf(Coral, Violet, Teal))
    val AuroraStage = Brush.verticalGradient(listOf(Color(0xFF261238), Color(0xFF0E1B2B), Color(0xFF0A0A0F)))
    val SunsetStage = Brush.verticalGradient(listOf(Color(0xFF3A1228), Color(0xFF291638), Color(0xFF0A0A0F)))
    val OceanStage = Brush.verticalGradient(listOf(Color(0xFF092A32), Color(0xFF101936), Color(0xFF0A0A0F)))
    val MidnightStage = Brush.verticalGradient(listOf(Color(0xFF181826), Color(0xFF0F0F19), Color(0xFF0A0A0F)))
}

val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val PlusJakartaFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

private val QoraDarkColors = darkColorScheme(
    primary = QoraColors.Coral,
    onPrimary = Color.White,
    secondary = QoraColors.Violet,
    onSecondary = Color.White,
    tertiary = QoraColors.Teal,
    onTertiary = Color.Black,
    background = QoraColors.BgOled,
    onBackground = QoraColors.TextPrimary,
    surface = QoraColors.Surface,
    onSurface = QoraColors.TextPrimary,
    surfaceVariant = QoraColors.SurfaceElevated,
    onSurfaceVariant = QoraColors.TextSecondary,
    outline = QoraColors.Border,
    error = QoraColors.Danger,
    onError = Color.Black
)

val QoraTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val QoraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun QoraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = QoraDarkColors,
        typography = QoraTypography,
        shapes = QoraShapes,
        content = content
    )
}

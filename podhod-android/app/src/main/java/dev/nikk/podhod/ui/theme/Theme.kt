package dev.nikk.podhod.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Дизайн-токены из UI-кита. */
object C {
    val Bg = Color(0xFF0B0B0D)
    val Surface = Color(0xFF121215)
    val Surface2 = Color(0xFF191A1E)
    val Surface3 = Color(0xFF202127)
    val Line = Color(0x14FFFFFF)
    val LineStrong = Color(0x24FFFFFF)
    val Text = Color(0xFFF3F4F6)
    val Text2 = Color(0xFF9EA3AD)
    val Text3 = Color(0xFF6C7079)
    val Accent = Color(0xFFFF4D2E)
    val AccentInk = Color(0xFF180706)
    val AccentSoft = Color(0x1FFF4D2E)
    val Danger = Color(0xFFE0685E)

    val Chest = Color(0xFFE0685E)
    val Back = Color(0xFF5E8BD6)
    val Legs = Color(0xFF6FAE7B)
    val Shoulders = Color(0xFFD9A15B)
    val Arms = Color(0xFFA97BC4)
    val Core = Color(0xFF5FA8A2)
    val Cardio = Color(0xFFC96A7A)

    fun group(name: String): Color = when (name) {
        "Грудь" -> Chest
        "Спина" -> Back
        "Ноги" -> Legs
        "Плечи" -> Shoulders
        "Руки" -> Arms
        "Пресс" -> Core
        "Кардио" -> Cardio
        else -> Text2
    }
}

val MonoFont = FontFamily.Monospace

/** Текстовые стили: заголовки, подписи, моноширинные цифры. */
object T {
    val Label = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.9.sp,
        color = C.Text2
    )
    val Title = TextStyle(
        fontSize = 20.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        color = C.Text
    )
    val Hero = TextStyle(
        fontSize = 22.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        color = C.Text
    )
    val Body = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, color = C.Text)
    val BodyStrong = TextStyle(
        fontSize = 15.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.SemiBold,
        color = C.Text
    )
    val Body2 = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = C.Text2)
    val Small = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, color = C.Text3)
    val Tiny = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, color = C.Text3)
    val Tag = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, color = C.Text2, letterSpacing = 0.2.sp)
    val Button = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
    val Mono = TextStyle(
        fontFamily = MonoFont,
        fontFeatureSettings = "tnum",
        fontSize = 13.sp,
        color = C.Text2
    )
    val MonoValue = TextStyle(
        fontFamily = MonoFont,
        fontFeatureSettings = "tnum",
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        color = C.Text
    )
    val MonoStat = TextStyle(
        fontFamily = MonoFont,
        fontFeatureSettings = "tnum",
        fontSize = 24.sp,
        fontWeight = FontWeight.Medium,
        color = C.Text
    )
    val MonoHero = TextStyle(
        fontFamily = MonoFont,
        fontFeatureSettings = "tnum",
        fontSize = 25.sp,
        fontWeight = FontWeight.Medium,
        color = C.Text
    )
}

private val PodhodColors = darkColorScheme(
    primary = C.Accent,
    onPrimary = C.AccentInk,
    primaryContainer = C.AccentSoft,
    onPrimaryContainer = C.Accent,
    secondary = C.Text2,
    onSecondary = C.Text,
    background = C.Bg,
    onBackground = C.Text,
    surface = C.Surface,
    onSurface = C.Text,
    surfaceVariant = C.Surface2,
    onSurfaceVariant = C.Text2,
    outline = C.LineStrong,
    outlineVariant = C.Line,
    error = C.Danger,
    onError = C.Text,
    scrim = Color(0xCC000000)
)

private val PodhodShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

private val PodhodTypography = Typography(
    headlineSmall = T.Title,
    titleLarge = T.Title,
    titleMedium = T.Hero,
    bodyLarge = T.Body,
    bodyMedium = T.Body2,
    labelLarge = T.Button,
    labelMedium = T.Label
)

@Composable
fun PodhodTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PodhodColors,
        typography = PodhodTypography,
        shapes = PodhodShapes,
        content = content
    )
}

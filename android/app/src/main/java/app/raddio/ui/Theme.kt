package app.raddio.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Ink = Color(0xFF101112)
val Panel = Color(0xFF191A1C)
val Line = Color(0xFF2C2D30)
val Lime = Color(0xFFC9FA52)
val Cream = Color(0xFFF4F3EA)
val Muted = Color(0xFFA1A1A2)
val Purple = Color(0xFFBA9AEC)
val PurpleInk = Color(0xFF17121E)
val MapLand = Color(0xFF546453)
val MapEmpty = Color(0xFF333B35)

val TileColors = listOf(
    Color(0xFFC9F476), Color(0xFFFFA884), Color(0xFFA3BEE9), Color(0xFFEAB8DE),
    Color(0xFFEDCE81), Color(0xFFB8A5EB), Color(0xFFE9A897), Color(0xFF8ACDC1),
    Color(0xFFD4C3A6), Color(0xFF9CBEE5), Color(0xFFC1CDC3), Color(0xFFD2DF95),
)

val CoverColors = listOf(
    Color(0xFFDB683D) to Color(0xFF251914),
    Color(0xFFB8DA62) to Color(0xFF263523),
    Color(0xFFB2A1DF) to Color(0xFF292032),
    Color(0xFF9DCBD0) to Color(0xFF192E37),
    Color(0xFFDCAC83) to Color(0xFF49301F),
    Color(0xFFE0A6AC) to Color(0xFF4A2434),
    Color(0xFF9AB0E8) to Color(0xFF1F2E4A),
)

private val scheme = darkColorScheme(
    primary = Lime,
    onPrimary = Color(0xFF16200B),
    background = Ink,
    onBackground = Cream,
    surface = Panel,
    onSurface = Cream,
    surfaceVariant = Color(0xFF222427),
    onSurfaceVariant = Muted,
    outline = Line,
)

private val type = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 38.sp, letterSpacing = (-1.2).sp, color = Cream),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.6).sp, color = Cream),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Cream),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = Cream),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, color = Muted),
    labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp),
)

@Composable
fun RaddioTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}

val ItalicTitle = TextStyle(fontWeight = FontWeight.Medium, fontStyle = FontStyle.Italic, fontSize = 40.sp, lineHeight = 38.sp, letterSpacing = (-1.2).sp)

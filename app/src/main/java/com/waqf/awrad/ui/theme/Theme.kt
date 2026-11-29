package com.waqf.awrad.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.waqf.awrad.R
import com.waqf.awrad.data.Palette
import com.waqf.awrad.data.ThemeMode
import com.waqf.awrad.data.ZikrFont

/**
 * Faces.
 *
 * [Readex] carries the interface. It does NOT carry scripture: it has no ﷺ (U+FDFA) and none of
 * the Quranic marks the Uthmanic text needs (U+06E1, U+06DA, U+06E5, …), so a verse set in it
 * would show empty boxes. The faces offered for the zikr body are all checked against every
 * codepoint in assets/azkar.json — see `tools/check_fonts.py`.
 */
val Readex = FontFamily(
    Font(R.font.readex_regular, FontWeight.Normal),
    Font(R.font.readex_medium, FontWeight.Medium),
    Font(R.font.readex_semibold, FontWeight.SemiBold),
    Font(R.font.readex_bold, FontWeight.Bold),
)

val NotoSansArabic = FontFamily(
    Font(R.font.noto_sans_arabic_regular, FontWeight.Normal),
    Font(R.font.noto_sans_arabic_medium, FontWeight.Medium),
    Font(R.font.noto_sans_arabic_bold, FontWeight.Bold),
)

val Amiri = FontFamily(
    Font(R.font.amiri_regular, FontWeight.Normal),
    Font(R.font.amiri_bold, FontWeight.Bold),
)

val Scheherazade = FontFamily(
    Font(R.font.scheherazade_regular, FontWeight.Normal),
    Font(R.font.scheherazade_bold, FontWeight.Bold),
)

/**
 * ﷺ is U+FDFA, and Readex has no glyph for it: a chapter title such as
 * «فصل في الصلاة على النبي ﷺ» would show an empty box in the header and the chapter list.
 * So any interface text taken from the book goes through here, and falls back to the face that
 * does draw it. `tools/check_fonts.py` guards both halves of this rule.
 */
const val SALLA = '\uFDFA'

fun uiFamily(text: String): FontFamily =
    if (text.indexOf(SALLA) >= 0) NotoSansArabic else Readex

/** The face the zikr body is set in, chosen by the reader. */
fun ZikrFont.family(): FontFamily = when (this) {
    ZikrFont.SANS -> NotoSansArabic
    ZikrFont.NASKH -> Amiri
    ZikrFont.SCHEHERAZADE -> Scheherazade
}

/** Scheherazade draws small for its point size; Amiri a little small too. */
fun ZikrFont.sizeFactor(): Float = when (this) {
    ZikrFont.SANS -> 1f
    ZikrFont.NASKH -> 1.06f
    ZikrFont.SCHEHERAZADE -> 1.22f
}

@Immutable
data class AwradColors(
    val background: Color,
    val surface: Color,
    val card: Color,
    val cardBorder: Color,
    val ink: Color,
    val inkSoft: Color,
    val mute: Color,
    val accent: Color,
    val accentSoft: Color,
    val gold: Color,
    val goldInk: Color,
    val goldSoft: Color,
    val fadlBg: Color,
    val chipGreenBg: Color,
    val track: Color,
    /** The wash behind the reader: a ripple from the finger, the halo around the ring. */
    val aura: Color,
    val isDark: Boolean,
)

/** Five palettes. Each sets one ground, one ink, one gold and one ring — four roles, no more. */
private val Mihbara = AwradColors(
    background = Color(0xFFF2EEE4), surface = Color(0xFFFFFDF7), card = Color(0xFFFBF8F1),
    cardBorder = Color(0x59B8912F), ink = Color(0xFF1E2724), inkSoft = Color(0xFF474F4A),
    mute = Color(0xFF7A8079), accent = Color(0xFF15675A), accentSoft = Color(0xFFDCEAE6),
    gold = Color(0xFFB8912F), goldInk = Color(0xFF7E6220), goldSoft = Color(0xFFEFE7D3),
    fadlBg = Color(0xFFF3ECDB), chipGreenBg = Color(0xFFDCEAE6), track = Color(0xFFE2D7BE),
    aura = Color(0x1A15675A), isDark = false,
)

private val Layl = AwradColors(
    background = Color(0xFF071513), surface = Color(0xFF0E201D), card = Color(0xFF122722),
    cardBorder = Color(0x4DD7B263), ink = Color(0xFFEDE6D4), inkSoft = Color(0xFFD2CAB6),
    mute = Color(0xFF8CA09A), accent = Color(0xFF4FC3AA), accentSoft = Color(0xFF17443C),
    gold = Color(0xFFD7B263), goldInk = Color(0xFFE8CB92), goldSoft = Color(0xFF2A3A2C),
    fadlBg = Color(0xFF173832), chipGreenBg = Color(0xFF17443C), track = Color(0xFF213A34),
    aura = Color(0x214FC3AA), isDark = true,
)

private val Sahar = AwradColors(
    background = Color(0xFF140F1E), surface = Color(0xFF1D1529), card = Color(0xFF231A31),
    cardBorder = Color(0x4DE79C7A), ink = Color(0xFFF4E7E4), inkSoft = Color(0xFFDCCBD2),
    mute = Color(0xFFA294A8), accent = Color(0xFFC08BD6), accentSoft = Color(0xFF32224A),
    gold = Color(0xFFE79C7A), goldInk = Color(0xFFF2BFA4), goldSoft = Color(0xFF3A2639),
    fadlBg = Color(0xFF261B36), chipGreenBg = Color(0xFF32224A), track = Color(0xFF33253F),
    aura = Color(0x24E79C7A), isDark = true,
)

private val Zaytoun = AwradColors(
    background = Color(0xFFEEF0E3), surface = Color(0xFFF8FAEF), card = Color(0xFFF3F5E8),
    cardBorder = Color(0x598A7B33), ink = Color(0xFF232A1D), inkSoft = Color(0xFF4A5240),
    mute = Color(0xFF6F7865), accent = Color(0xFF4C6B3C), accentSoft = Color(0xFFDFE7D4),
    gold = Color(0xFF8A7B33), goldInk = Color(0xFF63571F), goldSoft = Color(0xFFE6E8D2),
    fadlBg = Color(0xFFE9ECDA), chipGreenBg = Color(0xFFDFE7D4), track = Color(0xFFD5DAC4),
    aura = Color(0x1A4C6B3C), isDark = false,
)

private val Nuhas = AwradColors(
    background = Color(0xFF15110E), surface = Color(0xFF1E1813), card = Color(0xFF241C16),
    cardBorder = Color(0x4DE08A3C), ink = Color(0xFFF2E3D2), inkSoft = Color(0xFFDBC8B2),
    mute = Color(0xFF9E8B79), accent = Color(0xFFCF7A2E), accentSoft = Color(0xFF3A2515),
    gold = Color(0xFFE08A3C), goldInk = Color(0xFFF0AE71), goldSoft = Color(0xFF34251A),
    fadlBg = Color(0xFF2A2017), chipGreenBg = Color(0xFF3A2515), track = Color(0xFF38291D),
    aura = Color(0x26E08A3C), isDark = true,
)

/** Brand constants kept for the few places that paint outside a palette (the splash, the seal). */
object Brand {
    val Deep = Color(0xFF071513)
    val Gold = Color(0xFFD7B263)
    val GoldLight = Color(0xFFE8CB92)
    val TealBright = Color(0xFF1D7A6B)
}

fun Palette.colors(systemDark: Boolean): AwradColors = when (this) {
    Palette.AUTO -> if (systemDark) Layl else Mihbara
    Palette.MIHBARA -> Mihbara
    Palette.LAYL -> Layl
    Palette.SAHAR -> Sahar
    Palette.ZAYTOUN -> Zaytoun
    Palette.NUHAS -> Nuhas
}

/** Swatch shown in the settings picker, without building the whole theme. */
fun Palette.swatch(systemDark: Boolean): AwradColors = colors(systemDark)

val LocalAwradColors = staticCompositionLocalOf { Mihbara }
val LocalZikrFont = staticCompositionLocalOf { ZikrFont.SANS }
/** False when the reader asked for less motion, or the system did. */
val LocalMotion = staticCompositionLocalOf { true }

object AwradTheme {
    val colors: AwradColors @Composable get() = LocalAwradColors.current
    val zikrFont: ZikrFont @Composable get() = LocalZikrFont.current
    val motion: Boolean @Composable get() = LocalMotion.current
}

private val ui = TextStyle(fontFamily = Readex)

private val AppTypography = Typography(
    displaySmall = ui.copy(fontWeight = FontWeight.Bold, fontSize = 27.sp),
    headlineMedium = ui.copy(fontWeight = FontWeight.Bold, fontSize = 23.sp),
    headlineSmall = ui.copy(fontWeight = FontWeight.SemiBold, fontSize = 19.sp),
    titleLarge = ui.copy(fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
    titleMedium = ui.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
    titleSmall = ui.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp),
    bodyLarge = ui.copy(fontSize = 15.sp, lineHeight = 26.sp),
    bodyMedium = ui.copy(fontSize = 13.sp, lineHeight = 23.sp),
    bodySmall = ui.copy(fontSize = 11.5f.sp, lineHeight = 19.sp),
    labelLarge = ui.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp),
    labelMedium = ui.copy(fontWeight = FontWeight.Medium, fontSize = 11.5f.sp),
    labelSmall = ui.copy(fontWeight = FontWeight.Normal, fontSize = 10.5f.sp),
)

@Composable
fun AwradTheme(
    mode: ThemeMode,
    palette: Palette = Palette.AUTO,
    zikrFont: ZikrFont = ZikrFont.SANS,
    motion: Boolean = true,
    content: @Composable () -> Unit,
) {
    val systemDark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val c = palette.colors(systemDark)
    val scheme = if (c.isDark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.background, secondary = c.gold, onSecondary = c.background,
            background = c.background, onBackground = c.ink, surface = c.surface, onSurface = c.ink,
            surfaceVariant = c.card, onSurfaceVariant = c.mute, outline = c.cardBorder,
            surfaceContainerLow = c.surface, surfaceContainer = c.surface, surfaceContainerHigh = c.card,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = Color.White, secondary = c.gold, onSecondary = Color.White,
            background = c.background, onBackground = c.ink, surface = c.surface, onSurface = c.ink,
            surfaceVariant = c.card, onSurfaceVariant = c.mute, outline = c.cardBorder,
            surfaceContainerLow = c.surface, surfaceContainer = c.surface, surfaceContainerHigh = c.card,
        )
    }
    CompositionLocalProvider(
        LocalAwradColors provides c,
        LocalZikrFont provides zikrFont,
        LocalMotion provides motion,
    ) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}

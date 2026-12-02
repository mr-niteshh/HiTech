package com.hitech.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hitech.R

/** Neo-Brutalist palette: flat saturated blocks, near-black ink, warm paper background. */
@Immutable
class BrutalColors(
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val yellow: Color,
    val pink: Color,
    val blue: Color,
    val green: Color,
    val red: Color,
    val purple: Color,
    val orange: Color,
    val header: Color, // top bar fill
    val onHeader: Color,
    val onAccent: Color, // text drawn on top of the accent colours (always dark for contrast)
    val dark: Boolean,
)

val LightBrutal = BrutalColors(
    bg = Color(0xFFFFF4DF), surface = Color(0xFFFFFFFF), ink = Color(0xFF14121F), muted = Color(0xFF5E5A6E),
    yellow = Color(0xFFFFD23F), pink = Color(0xFFFF8FAB), blue = Color(0xFF6EC1FF), green = Color(0xFF5EE6A8),
    red = Color(0xFFFF6B6B), purple = Color(0xFFB79CFF), orange = Color(0xFFFFA24C),
    header = Color(0xFFB79CFF), onHeader = Color(0xFF14121F),
    onAccent = Color(0xFF14121F), dark = false,
)

val DarkBrutal = BrutalColors(
    bg = Color(0xFF0F0E17), surface = Color(0xFF1C1A29), ink = Color(0xFFF6F1E4), muted = Color(0xFFA9A5BC),
    yellow = Color(0xFFFFD23F), pink = Color(0xFFFF7FA1), blue = Color(0xFF5DB4FF), green = Color(0xFF4DDC9A),
    red = Color(0xFFFF6464), purple = Color(0xFFB08CFF), orange = Color(0xFFFFA04A),
    header = Color(0xFFB08CFF), onHeader = Color(0xFF14121F),
    onAccent = Color(0xFF14121F), dark = true,
)

val OceanBrutal = BrutalColors(
    bg = Color(0xFFEAF6FF), surface = Color(0xFFFFFFFF), ink = Color(0xFF0B1B33), muted = Color(0xFF4B607F),
    yellow = Color(0xFFFFC83D), pink = Color(0xFFFF6B9A), blue = Color(0xFF5AA9FF), green = Color(0xFF35D6A0),
    red = Color(0xFFFF6B6B), purple = Color(0xFF8E6BFF), orange = Color(0xFFFF9A3D),
    header = Color(0xFF2F80ED), onHeader = Color(0xFFFFFFFF), onAccent = Color(0xFF0B1B33), dark = false,
)

val MintBrutal = BrutalColors(
    bg = Color(0xFFEFFBF3), surface = Color(0xFFFFFFFF), ink = Color(0xFF10261B), muted = Color(0xFF52705F),
    yellow = Color(0xFFFFD23F), pink = Color(0xFFFF7A9C), blue = Color(0xFF5CC8FF), green = Color(0xFF3FD68E),
    red = Color(0xFFFF6B6B), purple = Color(0xFFB28CFF), orange = Color(0xFFFF9F45),
    header = Color(0xFF1FBF75), onHeader = Color(0xFF10261B), onAccent = Color(0xFF10261B), dark = false,
)

val SunsetBrutal = BrutalColors(
    bg = Color(0xFFFFF1E6), surface = Color(0xFFFFFFFF), ink = Color(0xFF2B1020), muted = Color(0xFF7A5568),
    yellow = Color(0xFFFFD23F), pink = Color(0xFFFF4F8B), blue = Color(0xFF5CC8FF), green = Color(0xFF2EC4A6),
    red = Color(0xFFFF5A5A), purple = Color(0xFF9B6BFF), orange = Color(0xFFFF9F1C),
    header = Color(0xFFFF6B3D), onHeader = Color(0xFF2B1020), onAccent = Color(0xFF2B1020), dark = false,
)

val TealBrutal = BrutalColors(
    bg = Color(0xFF0B1514), surface = Color(0xFF14272A), ink = Color(0xFFE9FFF8), muted = Color(0xFF8FB5AE),
    yellow = Color(0xFFFFD23F), pink = Color(0xFFFF7FA1), blue = Color(0xFF5DB4FF), green = Color(0xFF4DDC9A),
    red = Color(0xFFFF6464), purple = Color(0xFFA78BFA), orange = Color(0xFFFFA04A),
    header = Color(0xFF14B8A6), onHeader = Color(0xFF06201E), onAccent = Color(0xFF06201E), dark = true,
)

/** Selectable themes. "classic" follows the phone's light/dark setting. */
class ThemeOption(val id: String, val label: String)

val ThemeOptions = listOf(
    ThemeOption("classic", "Classic"),
    ThemeOption("ocean", "Ocean"),
    ThemeOption("mint", "Mint"),
    ThemeOption("sunset", "Sunset"),
    ThemeOption("teal", "Midnight Teal"),
)

fun paletteFor(id: String, systemDark: Boolean): BrutalColors = when (id) {
    "ocean" -> OceanBrutal
    "mint" -> MintBrutal
    "sunset" -> SunsetBrutal
    "teal" -> TealBrutal
    else -> if (systemDark) DarkBrutal else LightBrutal
}

val LocalBrutal = staticCompositionLocalOf { LightBrutal }

object BFonts {
    val display = FontFamily(Font(R.font.archivo_black, FontWeight.Normal))
    val body = FontFamily(
        Font(R.font.space_grotesk_regular, FontWeight.Normal),
        Font(R.font.space_grotesk_medium, FontWeight.Medium),
        Font(R.font.space_grotesk_bold, FontWeight.Bold),
    )
    val mono = FontFamily(
        Font(R.font.space_mono_regular, FontWeight.Normal),
        Font(R.font.space_mono_bold, FontWeight.Bold),
    )
}

object BType {
    val h1 = TextStyle(fontFamily = BFonts.display, fontSize = 30.sp, lineHeight = 34.sp)
    val h2 = TextStyle(fontFamily = BFonts.display, fontSize = 22.sp, lineHeight = 26.sp)
    val h3 = TextStyle(fontFamily = BFonts.display, fontSize = 17.sp, lineHeight = 21.sp)
    val big = TextStyle(fontFamily = BFonts.display, fontSize = 38.sp, lineHeight = 40.sp)
    val body = TextStyle(fontFamily = BFonts.body, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp)
    val bodyBold = TextStyle(fontFamily = BFonts.body, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 21.sp)
    val small = TextStyle(fontFamily = BFonts.body, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp)
    val label = TextStyle(fontFamily = BFonts.mono, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.6.sp)
    val mono = TextStyle(fontFamily = BFonts.mono, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp)
    val button = TextStyle(fontFamily = BFonts.display, fontSize = 15.sp, lineHeight = 18.sp, letterSpacing = 0.3.sp)
}

object BDim {
    val border = 2.5.dp
    val shadow = 4.dp
    val radius = 10.dp
    val maxContent = 720.dp
    val gutter = 16.dp
}

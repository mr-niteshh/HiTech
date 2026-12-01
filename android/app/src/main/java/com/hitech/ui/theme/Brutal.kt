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
    val onAccent: Color, // text drawn on top of the accent colours (always dark for contrast)
    val dark: Boolean,
)

val LightBrutal = BrutalColors(
    bg = Color(0xFFFFF6DC), surface = Color(0xFFFFFFFF), ink = Color(0xFF111111), muted = Color(0xFF5B5547),
    yellow = Color(0xFFFFD93D), pink = Color(0xFFFF8FB1), blue = Color(0xFF8EC5FF), green = Color(0xFF7BE495),
    red = Color(0xFFFF6B5E), purple = Color(0xFFC5A8FF), orange = Color(0xFFFFA94D),
    onAccent = Color(0xFF111111), dark = false,
)

val DarkBrutal = BrutalColors(
    bg = Color(0xFF14110D), surface = Color(0xFF221E18), ink = Color(0xFFF4EDDB), muted = Color(0xFFB4AA94),
    yellow = Color(0xFFE5B800), pink = Color(0xFFE56B93), blue = Color(0xFF5FA3E8), green = Color(0xFF4CC46C),
    red = Color(0xFFE5503F), purple = Color(0xFFA47FE8), orange = Color(0xFFE88A2E),
    onAccent = Color(0xFF111111), dark = true,
)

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

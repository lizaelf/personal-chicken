package com.personal.chicken.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.chicken.R

/** Colours, spacing and type, kept in step with the iOS app's `Theme.swift`. */
object ChickenColors {
    val canvas = Color(0xFFFDF6EC)
    /** #EF6856, the one accent: buttons, selection, charts, icons. Text on it is [surface]. */
    val coral = Color(0xFFEF6856)
    /** The one ink, for every primary label and glyph. */
    val fgPrimary = Color(0xFF2C1F1C)
    /** 4.5:1 even on its own tint ([bgSoft]). */
    val fgSecondary = Color(0xFF695E57)
    /** 3:1 on canvas, the floor for a de-emphasised but readable label. */
    val fgRest = Color(0xFF998D85)
    /** 4.5:1 on surface. */
    val fgPositive = Color(0xFF2E8253)
    /** The one surface: cards, buttons, sheets, the selected tab. */
    val surface = Color(0xFFFFF8F1)
    val bgMuted = Color(0xFFF0E4D8)
    val calToday = Color(0xFFFBE2E1)
    val borderAccent = Color(0xFFE8A09A)
    /** Fill of every resting circle and chip: day pickers, unit toggle, calendar days. */
    val bgSoft = fgSecondary.copy(alpha = 0.12f)
    val scrim = Color.Black.copy(alpha = 0.25f)
    val strokeMuted = fgSecondary.copy(alpha = 0.2f)
    val strokeFree = fgSecondary.copy(alpha = 0.24f)
    val strokeFreeChip = fgSecondary.copy(alpha = 0.28f)
    val todayRing = fgPrimary.copy(alpha = 0.35f)
    val gridWeak = fgPrimary.copy(alpha = 0.06f)
    val gridStrong = fgPrimary.copy(alpha = 0.12f)
    val shadow = Color.Black.copy(alpha = 0.07f)
}

/** Spacing on a 4/8/12/16/24 grid, as `Theme.Space` on iOS. */
object ChickenSpace {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val gutter = 16.dp
    val cardGap = 8.dp
    val tabGap = 9.dp
    val tabTop = 12.dp
    val tabHeight = 43.dp
}

/** Radii: 16 chips and icon buttons, 18 tabs, 20 CTAs, 30 cards. */
object ChickenRadius {
    val sm = 16.dp
    val md = 18.dp
    val lg = 20.dp
    val xl = 30.dp
}

object ChickenFonts {
    /**
     * Gaegu (SIL Open Font License) for titles, buttons, tabs and every number. This is the same modified copy the iOS
     * app bundles: drawn 35% larger (units per em 741), letters 7.5% of an em closer, no line gap.
     */
    val gaegu = FontFamily(Font(R.font.gaegu))

    /** Nunito (SIL Open Font License), a variable font, at its regular weight for the rest. */
    val nunito = FontFamily(
        Font(R.font.nunito, weight = FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    )
}

/** Sizes of the iOS text styles, in sp. */
object ChickenSize {
    val countdown = 128.sp
    val display = 84.sp
    val pickerMark = 40.sp
    val picker = 34.sp
    /** The welcome screen's title, a step above the other onboarding titles. */
    val hero = 38.sp
    val charm = 32.sp
    val stat = 30.sp
    val title = 24.sp
    val title2 = 22.sp
    val title3 = 20.sp
    val headline = 17.sp
    val row = 16.sp
    val body = 15.sp
    val callout = 14.sp
    val chip = 13.sp
    val caption = 12.sp
    val iconSm = 14.dp
    val iconMd = 20.dp
    val iconInline = 9.dp
}

/**
 * Characters the heading takes from Nunito: the word space, too wide in Gaegu, and curly quotes and the ellipsis, which
 * Gaegu draws full-width for Korean text, leaving a gap in "I’ll".
 */
private const val FROM_NUNITO = " \u2018\u2019\u201C\u201D\u2026"

/** Digits and the signs that sit inside a number ("+7.3", "12,480", "1/2", "4:05"). */
private const val NUMBER_CHARACTERS = "0123456789+−.,:/%"

/**
 * Text in the heading face: Gaegu, with the characters in [FROM_NUNITO] taken from Nunito.
 */
fun headingText(text: String): AnnotatedString = buildAnnotatedString {
    text.forEach { char ->
        if (char in FROM_NUNITO) withStyle(SpanStyle(fontFamily = ChickenFonts.nunito)) { append(char) }
        else withStyle(SpanStyle(fontFamily = ChickenFonts.gaegu)) { append(char) }
    }
}

/** Text in the body face: Nunito, with every number handed to Gaegu so numbers read in the heading face everywhere. */
fun bodyText(text: String): AnnotatedString = buildAnnotatedString {
    text.forEach { char ->
        val family = if (char in NUMBER_CHARACTERS) ChickenFonts.gaegu else ChickenFonts.nunito
        withStyle(SpanStyle(fontFamily = family)) { append(char) }
    }
}

/** The line height that keeps Gaegu's large glyphs from crowding, matching the iOS look. */
fun lineHeightFor(size: TextUnit): TextUnit = (size.value * 1.25f).sp

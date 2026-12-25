package com.aroet.netspeed.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aroet.netspeed.R

/** Barlow reads like instrument-panel lettering: used for the body copy. */
val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
)

/** Barlow Condensed carries every number and heading. */
val BarlowCondensed = FontFamily(
    Font(R.font.barlowcondensed_medium, FontWeight.Medium),
    Font(R.font.barlowcondensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlowcondensed_bold, FontWeight.Bold),
)

object AppType {
    val title = TextStyle(
        fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = 0.2.sp,
    )
    val heroNumber = TextStyle(
        fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold,
        fontSize = 92.sp, lineHeight = 92.sp, letterSpacing = (-1).sp,
    )
    val heroUnit = TextStyle(
        fontFamily = Barlow, fontWeight = FontWeight.Medium,
        fontSize = 20.sp, lineHeight = 24.sp,
    )
    val bigValue = TextStyle(
        fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold,
        fontSize = 44.sp, lineHeight = 46.sp,
    )
    val bigUnit = TextStyle(
        fontFamily = Barlow, fontWeight = FontWeight.Medium,
        fontSize = 18.sp, lineHeight = 22.sp,
    )
    val value = TextStyle(
        fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp, lineHeight = 28.sp,
    )
    val valueSmall = TextStyle(
        fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp, lineHeight = 22.sp,
    )
    val section = TextStyle(
        fontFamily = Barlow, fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp, lineHeight = 20.sp,
    )
    val body = TextStyle(
        fontFamily = Barlow, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 21.sp,
    )
    val bodyMedium = TextStyle(
        fontFamily = Barlow, fontWeight = FontWeight.Medium,
        fontSize = 15.sp, lineHeight = 21.sp,
    )
    val caption = TextStyle(
        fontFamily = Barlow, fontWeight = FontWeight.Medium,
        fontSize = 13.sp, lineHeight = 17.sp,
    )
}

/** Material typography for stock components such as dialogs and text fields. */
val AppTypography = Typography(
    titleLarge = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 30.sp),
    bodyLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 17.sp),
)

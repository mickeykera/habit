package com.habittracker.app.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.habittracker.app.R

val HostGrotesk = FontFamily(
    Font(R.font.host_grotesk_regular, FontWeight.Normal),
    Font(R.font.host_grotesk_medium, FontWeight.Medium),
    Font(R.font.host_grotesk_semibold, FontWeight.SemiBold),
    Font(R.font.host_grotesk_bold, FontWeight.Bold)
)

/** Every text size in the app. Digits in this typeface share one width, so numbers line up. */
object AppType {
    private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
        fontFamily = HostGrotesk,
        fontSize = size.sp,
        lineHeight = line.sp,
        fontWeight = weight,
        letterSpacing = tracking.em
    )

    /** Screen titles. */
    val Title = style(28, 34, FontWeight.Bold, -0.02)

    /** One key figure on a screen. */
    val Figure = style(34, 40, FontWeight.Bold, -0.02)

    /** Titles of pages and dialogs. */
    val Heading = style(20, 26, FontWeight.SemiBold, -0.01)

    /** Titles inside a screen. */
    val Section = style(17, 22, FontWeight.SemiBold)
    val Body = style(16, 22, FontWeight.Normal)
    val BodyStrong = style(16, 22, FontWeight.Medium)
    val Button = style(16, 20, FontWeight.SemiBold)
    val Label = style(14, 20, FontWeight.Normal)
    val LabelStrong = style(14, 18, FontWeight.SemiBold)
    val Caption = style(12, 16, FontWeight.Medium)
}

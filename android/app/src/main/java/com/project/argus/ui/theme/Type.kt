package com.project.argus.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.project.argus.R

private val Montserrat = FontFamily(
    Font(R.font.montserrat_regular, FontWeight.Normal),
    Font(R.font.montserrat_medium, FontWeight.Medium),
    Font(R.font.montserrat_semibold, FontWeight.SemiBold)
)

private fun style(size: Int, height: Int, weight: FontWeight, tracking: Double = 0.0) =
    TextStyle(fontFamily = Montserrat, fontWeight = weight, fontSize = size.sp,
        lineHeight = height.sp, letterSpacing = tracking.sp)

val Typography = Typography(
    displayLarge = style(56, 64, FontWeight.SemiBold, -1.5),
    displayMedium = style(46, 54, FontWeight.SemiBold, -1.2),
    displaySmall = style(36, 44, FontWeight.SemiBold, -0.9),
    headlineLarge = style(31, 39, FontWeight.SemiBold, -0.8),
    headlineMedium = style(25, 32, FontWeight.SemiBold, -0.7),
    headlineSmall = style(22, 29, FontWeight.SemiBold, -0.5),
    titleLarge = style(18, 25, FontWeight.SemiBold, -0.35),
    titleMedium = style(16, 23, FontWeight.SemiBold, -0.2),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 21, FontWeight.Normal),
    bodySmall = style(12, 18, FontWeight.Normal),
    labelLarge = style(14, 20, FontWeight.Medium),
    labelMedium = style(13, 19, FontWeight.Medium),
    labelSmall = style(12, 18, FontWeight.Medium)
)

internal val TelemetryReading = Typography.displayMedium.copy(fontFeatureSettings = "tnum")

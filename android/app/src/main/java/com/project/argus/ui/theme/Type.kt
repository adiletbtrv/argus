package com.project.argus.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val MaterialType = Typography()

val Typography = MaterialType.copy(
    headlineMedium = MaterialType.headlineMedium.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.45).sp
    ),
    titleLarge = MaterialType.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = MaterialType.titleMedium.copy(fontWeight = FontWeight.SemiBold)
)

internal val TelemetryReading = MaterialType.headlineLarge.copy(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Bold,
    letterSpacing = 0.sp
)

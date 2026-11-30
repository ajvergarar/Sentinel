package com.sanmateo.sentinel.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.sanmateo.sentinel.model.Severity

// Paleta de Sentinel
val Navy = Color(0xFF1B2A4A)
val NavyDark = Color(0xFF121D35)
val Teal = Color(0xFF10B981)
val AppBackground = Color(0xFFF3F5F9)
val TextPrimary = Color(0xFF1F2937)
val TextSecondary = Color(0xFF6B7280)
val CardStroke = Color(0xFFE1E5EC)

val SevCritical = Color(0xFFDC2626)
val SevHigh = Color(0xFFEA580C)
val SevMedium = Color(0xFFD97706)
val SevLow = Color(0xFF2563EB)

private val SentinelColors = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    secondary = Teal,
    onSecondary = Color.White,
    background = AppBackground,
    onBackground = TextPrimary,
    surface = Color.White,
    onSurface = TextPrimary,
    outline = CardStroke
)

/** MaterialTheme de Sentinel: colores y tipografía de toda la app en un solo lugar. */
@Composable
fun SentinelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SentinelColors,
        typography = Typography(),
        content = content
    )
}

/** Color de cada nivel de severidad. */
fun Severity.color(): Color = when (this) {
    Severity.CRITICAL -> SevCritical
    Severity.HIGH -> SevHigh
    Severity.MEDIUM -> SevMedium
    Severity.LOW -> SevLow
}

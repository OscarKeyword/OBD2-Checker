package com.obdinspector.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.obdinspector.app.inspection.Severity

val Bg = Color(0xFF0E1116)
val Card = Color(0xFF181C23)
val Accent = Color(0xFF4FC3F7)
val Ok = Color(0xFF66BB6A)
val Warn = Color(0xFFFFB74D)
val Bad = Color(0xFFEF5350)
val Muted = Color(0xFF8A93A3)

fun Severity.color(): Color = when (this) {
    Severity.ALERTA -> Bad
    Severity.AVISO -> Warn
    Severity.OK -> Ok
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = Color(0xFF00131C),
            background = Bg,
            surface = Bg,
            surfaceVariant = Card,
            surfaceContainer = Card,
            onSurface = Color(0xFFE6E9EF),
            onSurfaceVariant = Muted,
            error = Bad,
        ),
        content = content,
    )
}

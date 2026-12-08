package com.nezyops.echo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val EchoCharcoal = Color(0xFF121A22)
val EchoSurface = Color(0xFF1A2531)
val EchoIce = Color(0xFF7FD8FF)
val EchoIceDim = Color(0xFFBFE9FF)
val EchoText = Color(0xFFE6F2FA)

@Composable
fun EchoTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = EchoIce,
        onPrimary = Color.Black,
        secondary = EchoIceDim,
        background = EchoCharcoal,
        surface = EchoSurface,
        onBackground = EchoText,
        onSurface = EchoText
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

package com.sharmadhiraj.giko.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The colours of the orb, the floating button and the frame around the hidden screen. */
val GLOW = listOf(Color(0xFF6D5BFF), Color(0xFFB45CFF), Color(0xFFFF6FA3), Color(0xFFFFB36B), Color(0xFF6D5BFF))
val GLOW_ASKS = listOf(Color(0xFFFFB03A), Color(0xFFFF7A45), Color(0xFFFFB03A))
val GLOW_FAILED = listOf(Color(0xFF9A98AB), Color(0xFFC3C1D1), Color(0xFF9A98AB))

/** The main button wears Giko's violet, dark enough for white text. */
val BUTTON_GLOW = listOf(Color(0xFF6C4CF1), Color(0xFF9247EC))

private val light = lightColorScheme(
    primary = Color(0xFF6C4CF1), onPrimary = Color.White, primaryContainer = Color(0xFFE6E2FF), onPrimaryContainer = Color(0xFF1B1055),
    secondaryContainer = Color(0xFFEDEAFB), onSecondaryContainer = Color(0xFF2A2742),
    background = Color(0xFFFBFAFF), onBackground = Color(0xFF17151F), surface = Color(0xFFFBFAFF), onSurface = Color(0xFF17151F),
    surfaceVariant = Color(0xFFEFEDF8), onSurfaceVariant = Color(0xFF5D5A6E), surfaceContainerLow = Color(0xFFF4F2FC),
    surfaceContainerHigh = Color(0xFFEFEDF8), outline = Color(0xFFC9C5DA), outlineVariant = Color(0xFFE2DFEE), error = Color(0xFFB3261E),
)
private val dark = darkColorScheme(
    primary = Color(0xFFBFB0FF), onPrimary = Color(0xFF24106E), primaryContainer = Color(0xFF432BA8), onPrimaryContainer = Color(0xFFE6E2FF),
    secondaryContainer = Color(0xFF2A2740), onSecondaryContainer = Color(0xFFE3DFF7),
    background = Color(0xFF0F0D16), onBackground = Color(0xFFEAE7F4), surface = Color(0xFF0F0D16), onSurface = Color(0xFFEAE7F4),
    surfaceVariant = Color(0xFF211F2D), onSurfaceVariant = Color(0xFFABA7BD), surfaceContainerLow = Color(0xFF181622),
    surfaceContainerHigh = Color(0xFF211F2D), outline = Color(0xFF4A465C), outlineVariant = Color(0xFF2E2B3C), error = Color(0xFFFFB4AB),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (isSystemInDarkTheme()) dark else light,
    shapes = Shapes(small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp)),
    content = content,
)

package com.shahmdmahi.rougepdf.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Design tokens for the RougePDF visual system. */
object RougeColors {
    // Light theme (Warm Parchment, Ink, Deep Rouge)
    val LightPrimary = Color(0xFFA31621)
    val LightOnPrimary = Color(0xFFFFFFFF)
    val LightPrimaryContainer = Color(0xFFFBE9EB)
    val LightOnPrimaryContainer = Color(0xFF410006)
    val LightSecondary = Color(0xFF5C4B47)
    val LightOnSecondary = Color(0xFFFFFFFF)
    val LightSecondaryContainer = Color(0xFFEDE2DC)
    val LightOnSecondaryContainer = Color(0xFF281D1A)
    val LightBackground = Color(0xFFFAF6F1)
    val LightOnBackground = Color(0xFF1C1917)
    val LightSurface = Color(0xFFFFFFFF)
    val LightOnSurface = Color(0xFF1C1917)
    val LightSurfaceVariant = Color(0xFFF1EAE2)
    val LightOnSurfaceVariant = Color(0xFF574E4A)
    val LightOutline = Color(0xFFD6CCC2)
    val LightOutlineVariant = Color(0xFFE6DDD3)
    val LightError = Color(0xFFB3261E)
    val LightOnError = Color(0xFFFFFFFF)

    // Dark theme (Deep Ink, Warm Paper, Luminous Carmine)
    val DarkPrimary = Color(0xFFF06A72)
    val DarkOnPrimary = Color(0xFF3B060B)
    val DarkPrimaryContainer = Color(0xFF5C1119)
    val DarkOnPrimaryContainer = Color(0xFFFFDAD9)
    val DarkSecondary = Color(0xFFD4C2BC)
    val DarkOnSecondary = Color(0xFF362925)
    val DarkSecondaryContainer = Color(0xFF3D312E)
    val DarkOnSecondaryContainer = Color(0xFFF0DFD9)
    val DarkBackground = Color(0xFF141211)
    val DarkOnBackground = Color(0xFFF4EFEA)
    val DarkSurface = Color(0xFF1E1A19)
    val DarkOnSurface = Color(0xFFF4EFEA)
    val DarkSurfaceVariant = Color(0xFF2A2422)
    val DarkOnSurfaceVariant = Color(0xFFCBBFB9)
    val DarkOutline = Color(0xFF463D3A)
    val DarkOutlineVariant = Color(0xFF322B29)
    val DarkError = Color(0xFFF2B8B5)
    val DarkOnError = Color(0xFF601410)
}

object RougeSpacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 24.dp
    val Xxl = 32.dp
    val MinTouchTarget = 48.dp
}

object RougeRadii {
    val Small = RoundedCornerShape(8.dp)
    val Medium = RoundedCornerShape(12.dp)
    val Large = RoundedCornerShape(16.dp)
    val Pill = RoundedCornerShape(50)
}

object RougeElevation {
    val None = 0.dp
    val Subtle = 1.dp
}

object RougeMotion {
    const val FAST_MS: Int = 150
    const val STANDARD_MS: Int = 250
}

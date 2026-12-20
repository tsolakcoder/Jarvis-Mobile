package com.jarvis.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.jarvis.mobile.core.model.AccentOption

object JarvisColors {
    val Background = Color(0xFF05080F)
    val Surface = Color(0xFF101722)
    val SurfaceElevated = Color(0xFF151F2E)
    val Cyan = Color(0xFF00D9FF)
    val Secondary = Color(0xFF0077FF)
    val Text = Color(0xFFF1F7FF)
    val Muted = Color(0xFF8492A6)
    val Success = Color(0xFF22C55E)
    val Warning = Color(0xFFF59E0B)
    val Error = Color(0xFFEF4444)

    val LightBackground = Color(0xFFF3F6FB)
    val LightSurface = Color(0xFFFFFFFF)
    val LightText = Color(0xFF0B1220)
    val LightMuted = Color(0xFF52627A)
}

@Composable
fun JarvisTheme(
    darkTheme: Boolean = true,
    accentOption: AccentOption = AccentOption.CYAN,
    content: @Composable () -> Unit
) {
    val primary = when (accentOption) {
        AccentOption.CYAN -> JarvisColors.Cyan
        AccentOption.COBALT -> Color(0xFF38BDF8)
        AccentOption.EMERALD -> Color(0xFF10B981)
        AccentOption.AMBER -> JarvisColors.Warning
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF031018),
            secondary = JarvisColors.Secondary,
            onSecondary = JarvisColors.Text,
            background = JarvisColors.Background,
            onBackground = JarvisColors.Text,
            surface = JarvisColors.Surface,
            onSurface = JarvisColors.Text,
            surfaceVariant = JarvisColors.SurfaceElevated,
            onSurfaceVariant = JarvisColors.Muted,
            error = JarvisColors.Error,
            onError = Color.White,
            outline = JarvisColors.Muted.copy(alpha = 0.24f)
        )
    } else {
        lightColorScheme(
            primary = if (accentOption == AccentOption.CYAN) Color(0xFF0284C7) else primary,
            onPrimary = Color.White,
            secondary = JarvisColors.Secondary,
            onSecondary = Color.White,
            background = JarvisColors.LightBackground,
            onBackground = JarvisColors.LightText,
            surface = JarvisColors.LightSurface,
            onSurface = JarvisColors.LightText,
            surfaceVariant = Color(0xFFE9EFF7),
            onSurfaceVariant = JarvisColors.LightMuted,
            error = JarvisColors.Error,
            onError = Color.White,
            outline = JarvisColors.LightText.copy(alpha = 0.14f)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

package com.nova.player.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Nova Player Theme System
 *
 * Implements Material 3 Expressive with:
 * - Dynamic color extraction from user wallpaper
 * - Dark/Light system themes
 * - Custom accent colors for controls
 * - Shape-morphing navigation
 */

sealed class LightTheme {
    object Default : LightTheme()
}

sealed class DarkTheme {
    object Default : DarkTheme()
}

sealed class ColorScheme(
    val primary: Color = Color(0xFF6750A4),
    val onPrimary: Color = Color.White,
    val primaryContainer: Color = Color(0xFFEADDFF),
    val onPrimaryContainer: Color = Color(0xFF21005D),
    val secondary: Color = Color(0xFF625B71),
    val tertiary: Color = Color(0xFF7D5260),
    val background: Color = Color(0xFFFFFBFE),
    val surface: Color = Color.White,
    val error: Color = Color(0xFFB3261E),
    val controlColor: Color = primary,
    val seekColor: Color = primary
)

val LocalControlColor = composables { Color.Unspecified }
val LocalSeekColor = composables { Color.Unspecified }

@Composable
fun getDynamicColorScheme(): ColorScheme {
    return extractColors(Color.ExtractMode.FIT_WINDOW)
}

private fun extractColors(extractMode: Color.ExtractMode): ColorScheme {
    return when (extractMode) {
        Color.ExtractMode.FIT_WINDOW -> {
            // Extract from window for dynamic theming
            ColorScheme().apply {
                this.primary = Color(0xFF6750A4)
                this.controlColor = Color(0xFF6750A4)
                this.seekColor = Color(0xFF2E7D32)
            }
        }
        else -> ColorScheme()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useAccentColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemInDarkTheme = isSystemInDarkTheme()

    // Get control colors from settings or use defaults
    val controlColor = LocalControlColor.current ?: if (darkTheme) Color(0xFFBB86FC) else Color(0xFF6200EE)
    val seekColor = LocalSeekColor.current ?: if (darkTheme) Color(0xFF03DAC6) else Color(0xFF03BCFF)

    val colorScheme = when {
        useAccentColor -> {
            // Use custom accent colors
            when (darkTheme) {
                true -> {
                    DarkTheme.Default.material3_dark_colorScheme(
                        primary = controlColor,
                        secondary = seekColor,
                        background = Color.Black,
                        surface = Color(0xFF1C1B1F)
                    )
                }
                false -> {
                    LightTheme.Default.material3_light_colorScheme(
                        primary = controlColor,
                        secondary = seekColor,
                        background = Color.White,
                        surface = Color.White
                    )
                }
            }
        }
        else -> {
            if (darkTheme) {
                DarkTheme.Default.material3_dark_colorScheme()
            } else {
                LightTheme.Default.material3_light_colorScheme()
            }
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Material3Typography(),
        shapes = MaterialTheme.shapes.copy(
            Large = RoundedCornerShape(size = MaterialTheme.shapes.Largest),
            ExtraLarge = RoundedCornerShape(size = MaterialTheme.shapes Largest)
        ),
        content = content
    )
}

// Material 3 Expressive Shapes
object NovaShapes {
    val playButtonShape = RoundedCornerShape(
        topStart = 20.dp,
        bottomStart = 20.dp,
        topEnd = 56.dp,
        bottomEnd = 56.dp
    )

    val transportControlsShape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = 16.dp,
        bottomEnd = 16.dp
    )

    val buttonShape = ButtonDefaults.ButtonShape()
}

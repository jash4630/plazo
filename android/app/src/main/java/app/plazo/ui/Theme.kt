package app.plazo.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/** Colores de urgencia, propios de JashFlow. El resto sale de MaterialTheme. */
@Immutable
data class Urgency(val warm: Color, val warmBg: Color, val hot: Color, val hotBg: Color)

private val LightUrgency = Urgency(Color(0xFF8F5600), Color(0xFFFBECCF), Color(0xFFB3301F), Color(0xFFFBE3DF))
private val DarkUrgency = Urgency(Color(0xFFF0B95C), Color(0xFF392B12), Color(0xFFFF9B8B), Color(0xFF42201B))
val LocalUrgency = staticCompositionLocalOf { LightUrgency }

private val Light = lightColorScheme(
    primary = Color(0xFF5A51E6), onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E8FD), onPrimaryContainer = Color(0xFF5A51E6),
    secondaryContainer = Color(0xFFE9E8FD), onSecondaryContainer = Color(0xFF5A51E6),
    background = Color(0xFFF5F6FB), onBackground = Color(0xFF111827),
    surface = Color(0xFFF5F6FB), onSurface = Color(0xFF111827), onSurfaceVariant = Color(0xFF565F73),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFE8EAF4),
    outline = Color(0xFF8D95AA), outlineVariant = Color(0xFFDCDFEB), error = Color(0xFFB3301F),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFA5B4FC), onPrimary = Color(0xFF111827),
    primaryContainer = Color(0xFF2A2F5A), onPrimaryContainer = Color(0xFFA5B4FC),
    secondaryContainer = Color(0xFF2A2F5A), onSecondaryContainer = Color(0xFFA5B4FC),
    background = Color(0xFF111827), onBackground = Color(0xFFEEF0FB),
    surface = Color(0xFF111827), onSurface = Color(0xFFEEF0FB), onSurfaceVariant = Color(0xFFA0A9BF),
    surfaceContainerLowest = Color(0xFF1A2336), surfaceContainerLow = Color(0xFF1A2336), surfaceContainer = Color(0xFF1A2336),
    surfaceContainerHigh = Color(0xFF1A2336), surfaceContainerHighest = Color(0xFF2D3850),
    outline = Color(0xFF78829A), outlineVariant = Color(0xFF2D3850), error = Color(0xFFFF9B8B),
)

@Composable
fun PlazoTheme(mode: String, content: @Composable () -> Unit) {
    val dark = if (mode == "auto") isSystemInDarkTheme() else mode == "dark"
    val activity = LocalContext.current as? ComponentActivity
    SideEffect {
        activity?.window?.let { window ->
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(LocalUrgency provides if (dark) DarkUrgency else LightUrgency) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light,
            shapes = Shapes(small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp)),
            content = content,
        )
    }
}

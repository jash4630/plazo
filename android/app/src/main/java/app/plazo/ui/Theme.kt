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

/** Colores de urgencia, propios de Plazo. El resto sale de MaterialTheme. */
@Immutable
data class Urgency(val warm: Color, val warmBg: Color, val hot: Color, val hotBg: Color)

private val LightUrgency = Urgency(Color(0xFF8F5600), Color(0xFFFBECCF), Color(0xFFB3301F), Color(0xFFFBE3DF))
private val DarkUrgency = Urgency(Color(0xFFF0B95C), Color(0xFF392B12), Color(0xFFFF9B8B), Color(0xFF42201B))
val LocalUrgency = staticCompositionLocalOf { LightUrgency }

private val Light = lightColorScheme(
    primary = Color(0xFF0F6B5C), onPrimary = Color.White,
    primaryContainer = Color(0xFFE0EFEB), onPrimaryContainer = Color(0xFF0F6B5C),
    secondaryContainer = Color(0xFFE0EFEB), onSecondaryContainer = Color(0xFF0F6B5C),
    background = Color(0xFFF3F6F5), onBackground = Color(0xFF14211D),
    surface = Color(0xFFF3F6F5), onSurface = Color(0xFF14211D), onSurfaceVariant = Color(0xFF586862),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFE8EEEC),
    outline = Color(0xFF94A39D), outlineVariant = Color(0xFFD9E1DE), error = Color(0xFFB3301F),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF63C9B5), onPrimary = Color(0xFF06231D),
    primaryContainer = Color(0xFF1D332E), onPrimaryContainer = Color(0xFF63C9B5),
    secondaryContainer = Color(0xFF1D332E), onSecondaryContainer = Color(0xFF63C9B5),
    background = Color(0xFF0F1513), onBackground = Color(0xFFE8EFEC),
    surface = Color(0xFF0F1513), onSurface = Color(0xFFE8EFEC), onSurfaceVariant = Color(0xFF9BABA5),
    surfaceContainerLowest = Color(0xFF18201D), surfaceContainerLow = Color(0xFF18201D), surfaceContainer = Color(0xFF18201D),
    surfaceContainerHigh = Color(0xFF18201D), surfaceContainerHighest = Color(0xFF2B3733),
    outline = Color(0xFF71817B), outlineVariant = Color(0xFF2B3733), error = Color(0xFFFF9B8B),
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

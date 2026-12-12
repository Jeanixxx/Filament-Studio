package mx.taller.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import java.util.Locale

private val Claro = lightColorScheme(
    primary = Color(0xFF1E4A7A), onPrimary = Color.White,
    background = Color(0xFFF6F8FB), surface = Color.White,
    onBackground = Color(0xFF17212F), onSurface = Color(0xFF17212F),
    onSurfaceVariant = Color(0xFF55606F), outline = Color(0xFFD5DAE1),
    primaryContainer = Color(0xFFDCE8F7), secondaryContainer = Color(0xFFFDF0CC),
)
private val Oscuro = darkColorScheme(
    primary = Color(0xFF6FA8E8), onPrimary = Color(0xFF0B1B2E),
    background = Color(0xFF10161F), surface = Color(0xFF18212D),
    onBackground = Color(0xFFE8ECF2), onSurface = Color(0xFFE8ECF2),
    onSurfaceVariant = Color(0xFFA9B3C1), outline = Color(0xFF334053),
)

@Composable
fun TallerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Oscuro else Claro, content = content)
}

fun Long.money(): String = "$" + String.format(Locale.US, "%,.2f", this / 100.0)

/** Texto -> número; acepta coma decimal. */
fun String.num(): Double = replace(',', '.').toDoubleOrNull() ?: 0.0

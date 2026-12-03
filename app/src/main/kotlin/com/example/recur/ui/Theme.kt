package com.example.recur.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import com.example.recur.data.Category

private val Light = lightColorScheme(
    primary = Color(0xFF3F44B5), onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E0FF), onPrimaryContainer = Color(0xFF00006E),
    tertiaryContainer = Color(0xFFFFDCC2), onTertiaryContainer = Color(0xFF2E1500),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFBFC2FF), onPrimary = Color(0xFF0E1287),
    primaryContainer = Color(0xFF272B9C), onPrimaryContainer = Color(0xFFE0E0FF),
    tertiaryContainer = Color(0xFF6B3B0F), onTertiaryContainer = Color(0xFFFFDCC2),
)

@Composable
fun RecurTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

/** Brand-neutral accent colours for avatars and charts (readable with white text in both themes). */
val Accents = listOf(
    Color(0xFFD97757), Color(0xFF10A37F), Color(0xFF4285F4), Color(0xFF8E5CD9), Color(0xFFE5484D),
    Color(0xFF1DB954), Color(0xFFE09A00), Color(0xFF00A3A3), Color(0xFF5B6CF0), Color(0xFF64748B),
)

fun accent(index: Int): Color = Accents[index.mod(Accents.size)]

val Category.color: Color
    get() = when (this) {
        Category.AI -> Accents[0]
        Category.ENTERTAINMENT -> Accents[4]
        Category.PRODUCTIVITY -> Accents[2]
        Category.CLOUD -> Accents[7]
        Category.OTHER -> Accents[9]
    }

/** Tabular figures so animated numbers don't jiggle sideways. */
val Tabular = TextStyle(fontFeatureSettings = "tnum")

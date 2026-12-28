package com.jusdots.jusnotes.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFD9D9D9),
    secondary = Color(0xFFB8B8B8),
    tertiary = Color(0xFFE8E8E8),
    background = Color(0xFF0A0A0A),
    surface = Color(0xFF111111),
    surfaceVariant = Color(0xFF202020)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF222222),
    secondary = Color(0xFF454545),
    tertiary = Color(0xFF5A5A5A),
    background = Color(0xFFF5F5F2),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE8E8E5)

    /* Other default colors to override
    background = Color(0xFFFFFBFE),
    surface = Color(0xFFFFFBFE),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
    */
)

@Composable
fun JusNotesTheme(
    theme: String = "Dark",
    darkTheme: Boolean = androidx.compose.foundation.isSystemInDarkTheme(),
    accentColor: Int = 0xFFD7FF3F.toInt(),
    content: @Composable () -> Unit
) {
    val palette = when (theme) {
        "Catppuccin" -> if (darkTheme) listOf(Color(0xFF1E1E2E), Color(0xFFCDD6F4), Color(0xFFCBA6F7), Color(0xFFF5C2E7), Color(0xFF313244)) else listOf(Color(0xFFEFF1F5), Color(0xFF4C4F69), Color(0xFF8839EF), Color(0xFFEA76CB), Color(0xFFDCE0E8))
        "Gruvbox" -> if (darkTheme) listOf(Color(0xFF282828), Color(0xFFEBDBB2), Color(0xFFB8BB26), Color(0xFFFE8019), Color(0xFF3C3836)) else listOf(Color(0xFFFBF1C7), Color(0xFF3C3836), Color(0xFF79740E), Color(0xFFAF3A03), Color(0xFFF2E5BC))
        "Nord" -> if (darkTheme) listOf(Color(0xFF2E3440), Color(0xFFECEFF4), Color(0xFF88C0D0), Color(0xFF81A1C1), Color(0xFF3B4252)) else listOf(Color(0xFFECEFF4), Color(0xFF2E3440), Color(0xFF5E81AC), Color(0xFF81A1C1), Color(0xFFE5E9F0))
        "Everforest" -> if (darkTheme) listOf(Color(0xFF2D353B), Color(0xFFD3C6AA), Color(0xFFA7C080), Color(0xFFE69875), Color(0xFF343F44)) else listOf(Color(0xFFFDF6E3), Color(0xFF5C6A72), Color(0xFF8DA101), Color(0xFFF57D26), Color(0xFFF4F0D9))
        "Nothing OS" -> if (darkTheme) listOf(Color(0xFF090909), Color(0xFFF4F4F4), Color(0xFFEDEDED), Color(0xFFD7FF3F), Color(0xFF171717)) else listOf(Color(0xFFF4F4F2), Color(0xFF101010), Color(0xFF202020), Color(0xFF789000), Color(0xFFE4E4E0))
        "Liquid Glass" -> if (darkTheme) listOf(Color(0xFF10151D), Color(0xFFF3F6FA), Color(0xFFB6D3FF), Color(0xFF9DBFFF), Color(0xFF263344)) else listOf(Color(0xFFE8EEF7), Color(0xFF172234), Color(0xFF426BAA), Color(0xFF6F91CC), Color(0xFFD8E3F2))
        else -> null
    }
    val baseColorScheme = if (palette != null) {
        val (background, onSurface, primary, tertiary, surfaceVariant) = palette
        if (darkTheme) darkColorScheme(
            primary = primary, secondary = tertiary, tertiary = tertiary,
            background = background, surface = background.copy(alpha = 0.96f),
            surfaceVariant = surfaceVariant, onSurface = onSurface,
            onBackground = onSurface, onSurfaceVariant = onSurface.copy(alpha = 0.72f),
            surfaceContainerLow = surfaceVariant.copy(alpha = if (theme == "Liquid Glass") 0.68f else 1f),
            surfaceContainer = surfaceVariant.copy(alpha = if (theme == "Liquid Glass") 0.78f else 1f),
            surfaceContainerHigh = surfaceVariant.copy(alpha = if (theme == "Liquid Glass") 0.86f else 0.92f),
            surfaceContainerHighest = surfaceVariant.copy(alpha = if (theme == "Liquid Glass") 0.9f else 0.98f)
        ) else lightColorScheme(
            primary = primary, secondary = tertiary, tertiary = tertiary,
            background = background, surface = background.copy(alpha = 0.96f),
            surfaceVariant = surfaceVariant, onSurface = onSurface,
            onBackground = onSurface, onSurfaceVariant = onSurface.copy(alpha = 0.72f),
            surfaceContainerLow = surfaceVariant.copy(alpha = if (theme == "Liquid Glass") 0.68f else 1f),
            surfaceContainer = surfaceVariant.copy(alpha = if (theme == "Liquid Glass") 0.78f else 1f),
            surfaceContainerHigh = surfaceVariant.copy(alpha = if (theme == "Liquid Glass") 0.86f else 0.92f),
            surfaceContainerHighest = surfaceVariant.copy(alpha = if (theme == "Liquid Glass") 0.9f else 0.98f)
        )
    } else when (theme) {
        "Material You" -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (darkTheme) DarkColorScheme else LightColorScheme
            }
        }
        "Dark" -> DarkColorScheme
        "Light" -> LightColorScheme
        else -> { // "System"
            if (darkTheme) DarkColorScheme else LightColorScheme
        }
    }
    val accent = Color(accentColor)
    val colorScheme = if (theme == "Material You") baseColorScheme else baseColorScheme.copy(
        primary = accent,
        secondary = if (palette == null) accent else baseColorScheme.secondary,
        tertiary = if (palette == null) accent else baseColorScheme.tertiary
    )

    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            val window = (view.context as android.app.Activity).window
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(colorScheme.background.toArgb()))
            
            val isAppearanceLightStatusBars = when (theme) {
                "Light" -> true
                "Dark", "Material You" -> false
                else -> !darkTheme
            }
            
            val insetsController = androidx.core.view.WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = isAppearanceLightStatusBars
            insetsController.isAppearanceLightNavigationBars = isAppearanceLightStatusBars
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

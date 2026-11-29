package com.example.mymesender.ui.theme
import androidx.compose.material3.*; import androidx.compose.runtime.*; import androidx.compose.ui.graphics.Color
import com.example.mymesender.data.AppSettings

val LocalAppSettings = staticCompositionLocalOf { AppSettings() }

@Composable fun MessegeTheme(themeStyle: String, appSettings: AppSettings = AppSettings(), content: @Composable () -> Unit) {
    val tgLight = lightColorScheme(
        primary = Color(0xFF2481CC), secondary = Color(0xFF3390EC),
        background = Color(0xFFF1F2F6), surface = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFE7E9EF),
        surfaceVariant = Color(0xFFE5E7EB), onBackground = Color(0xFF111827),
        onSurface = Color(0xFF111827), onSurfaceVariant = Color(0xFF6B7280),
        outlineVariant = Color(0xFFE5E7EB)
    )
    val tgDark = darkColorScheme(
        primary = Color(0xFF8774E1), secondary = Color(0xFF3390EC),
        background = Color(0xFF18191D), surface = Color(0xFF18191D),
        surfaceContainerLow = Color(0xFF21232A), surfaceContainerHigh = Color(0xFF2B2D38),
        surfaceVariant = Color(0xFF2C2F38), onBackground = Color(0xFFFFFFFF),
        onSurface = Color(0xFFFFFFFF), onSurfaceVariant = Color(0xFF8E929F),
        outlineVariant = Color(0xFF2C2F38)
    )
    CompositionLocalProvider(LocalAppSettings provides appSettings) {
        MaterialTheme(colorScheme = if (themeStyle == "LIGHT") tgLight else tgDark, content = content)
    }
}
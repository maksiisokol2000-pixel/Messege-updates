package com.example.mymesender.ui.components
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background; import androidx.compose.foundation.border; import androidx.compose.foundation.layout.Box; import androidx.compose.foundation.layout.width; import androidx.compose.foundation.layout.height; import androidx.compose.foundation.layout.size; import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape; import androidx.compose.foundation.shape.RoundedCornerShape; import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable; import androidx.compose.ui.Modifier; import androidx.compose.ui.draw.clip; import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset; import androidx.compose.ui.graphics.Brush; import androidx.compose.ui.graphics.Color; import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp; import androidx.compose.ui.unit.dp
import com.example.mymesender.data.AppSettings; import com.example.mymesender.ui.settings.messegeAccents; import com.example.mymesender.ui.theme.LocalAppSettings

@Composable fun LiquidGlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    accent: Color = messegeAccents.getOrElse(LocalAppSettings.current.accentColorIndex) { Color(0xFF3390EC) },
    enabled: Boolean = LocalAppSettings.current.glassEnabled,
    intensity: Int = 78,
    reflection: Boolean = true,
    elevation: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.5f
    if (!enabled) {
        val solidBg = if (isDark) Color(0xFF21232A) else Color.White
        val solidBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
        Box(modifier = modifier.shadow(4.dp, shape).clip(shape).background(solidBg).border(0.8.dp, solidBorder, shape), content = content)
        return
    }
    val glassBody = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF2C303B).copy(alpha = 0.68f), Color(0xFF1A1D24).copy(alpha = 0.78f)))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.82f), Color(0xFFF3F6FC).copy(alpha = 0.72f)))
    }
    val specularSheen = if (isDark) {
        Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.22f), accent.copy(alpha = 0.09f), Color.Transparent, Color.White.copy(alpha = 0.08f)),
            start = Offset(0f, 0f), end = Offset(420f, 260f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.65f), accent.copy(alpha = 0.06f), Color.Transparent, Color.White.copy(alpha = 0.30f)),
            start = Offset(0f, 0f), end = Offset(420f, 260f)
        )
    }
    val iosRim = if (isDark) {
        Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.62f), Color.White.copy(alpha = 0.16f), accent.copy(alpha = 0.28f), Color.White.copy(alpha = 0.34f)),
            start = Offset(0f, 0f), end = Offset(300f, 300f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color.White, Color.White.copy(alpha = 0.55f), accent.copy(alpha = 0.22f), Color.White.copy(alpha = 0.85f)),
            start = Offset(0f, 0f), end = Offset(300f, 300f)
        )
    }
    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.45f) else Color(0xFF0F172A).copy(alpha = 0.12f)
    Box(
        modifier = modifier
            .shadow(elevation, shape, spotColor = shadowColor, ambientColor = shadowColor)
            .clip(shape)
            .background(glassBody)
            .background(specularSheen)
            .border(1.1.dp, iosRim, shape),
        content = content
    )
}

@Composable fun AppGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    settings: AppSettings = LocalAppSettings.current,
    elevation: Dp = 8.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val accent = messegeAccents.getOrElse(settings.accentColorIndex) { messegeAccents.first() }
    LiquidGlassBox(modifier = modifier, shape = shape, accent = accent, enabled = settings.glassEnabled, elevation = elevation, content = content)
}
@Composable fun VerifiedCreatorBadge(size: Dp = 18.dp) {
    androidx.compose.foundation.Canvas(modifier = Modifier.width(size).height(size)) {
        val cx = this.size.width / 2f; val cy = this.size.height / 2f; val rOuter = this.size.minDimension / 2f; val rInner = rOuter * 0.80f
        val path = androidx.compose.ui.graphics.Path()
        for (i in 0 until 20) {
            val angle = Math.toRadians((i * 18.0) - 90.0); val r = if (i % 2 == 0) rOuter else rInner
            val x = cx + (r * kotlin.math.cos(angle)).toFloat(); val y = cy + (r * kotlin.math.sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, Color(0xFF3390EC))
        val check = androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - rOuter * 0.34f, cy + rOuter * 0.02f)
            lineTo(cx - rOuter * 0.08f, cy + rOuter * 0.28f)
            lineTo(cx + rOuter * 0.38f, cy - rOuter * 0.24f)
        }
        drawPath(check, Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(width = rOuter * 0.20f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}
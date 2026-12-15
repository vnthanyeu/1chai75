package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BgCyanGlow
import com.example.ui.theme.BgDark
import com.example.ui.theme.BgDeep
import com.example.ui.theme.BgMagentaGlow
import com.example.ui.theme.BgVioletGlow
import com.example.ui.theme.GlassInnerSheen
import com.example.ui.theme.GlassIridescentCyan
import com.example.ui.theme.GlassIridescentPink
import com.example.ui.theme.GlassSpecularSoft
import com.example.ui.theme.GlassSpecularStrong
import com.example.ui.theme.LiquidGlassCardBase
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure black OLED backdrop behind Liquid Glass surfaces so translucent
 * layers and specular highlights stand out crisply against true black.
 */
@Composable
fun LiquidAmbientBackground(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BgDark),
    )
}

/**
 * Smoked dark Liquid Glass container with reduced frosted haze,
 * subtle top specular edge, and deep black depth shading.
 */
@Composable
fun LiquidGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    baseColor: Color = LiquidGlassCardBase,
    borderWidth: Dp = 1.dp,
    shadowElevation: Dp = 6.dp,
    accentRim: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            GlassSpecularStrong,
            GlassSpecularSoft,
            accentRim?.copy(alpha = 0.28f) ?: Color(0x33000000),
            Color(0x42000000),
        ),
    )

    Surface(
        modifier = modifier,
        shape = shape,
        color = baseColor,
        border = BorderStroke(borderWidth, rimBrush),
        shadowElevation = shadowElevation,
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.055f),
                            Color.White.copy(alpha = 0.02f),
                            Color.Black.copy(alpha = 0.06f),
                            Color.Black.copy(alpha = 0.14f),
                        ),
                    )
                )
                .drawWithContent {
                    drawContent()
                    // Subtle top glass specular reflection
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                GlassInnerSheen.copy(alpha = 0.07f),
                                Color.Transparent,
                            ),
                            startY = 0f,
                            endY = size.height * 0.14f,
                        ),
                        topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                        size = Size(
                            width = (size.width - 2.dp.toPx()).coerceAtLeast(0f),
                            height = (size.height * 0.14f).coerceAtLeast(0f),
                        ),
                        cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                    )
                },
            content = content,
        )
    }
}

fun Modifier.liquidGlassPill(
    shape: Shape,
    fillBrush: Brush,
    borderBrush: Brush,
): Modifier = this
    .clip(shape)
    .background(fillBrush)
    .border(width = 1.dp, brush = borderBrush, shape = shape)

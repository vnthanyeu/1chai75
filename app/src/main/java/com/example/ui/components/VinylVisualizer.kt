package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.example.model.WaveTheme
import com.example.ui.theme.BgDark
import com.example.ui.theme.GlassSpecularStrong
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurpleLight
import com.example.ui.theme.VinylBlack
import com.example.ui.theme.VinylCenterDark
import com.example.ui.theme.VinylCenterLight
import com.example.ui.theme.VinylCenterMid
import com.example.ui.theme.VinylGroove
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun VinylVisualizer(
    isPlaying: Boolean,
    waveTheme: WaveTheme,
    modifier: Modifier = Modifier,
) {
    var wavePhase by remember { mutableFloatStateOf(0f) }
    var discAngle by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                    wavePhase += if (isPlaying) dt * 3.3f else dt * 0.9f
                    if (isPlaying) {
                        discAngle = (discAngle + dt * 30f) % 360f
                    }
                }
                lastNanos = frameNanos
            }
        }
    }

    Box(
        modifier = modifier.aspectRatio(1f),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val minDim = min(size.width, size.height)
            val baseWaveRadius = minDim * 0.355f
            val discRadius = minDim * 0.328f
            val segments = 64

            val freqValues = FloatArray(segments)
            var bassSum = 0f
            if (isPlaying) {
                for (i in 0 until segments) {
                    val sim = abs(sin(wavePhase * 1.4f + i * 0.25f)) * 0.65f +
                        abs(cos(wavePhase * 2.1f - i * 0.15f)) * 0.35f
                    freqValues[i] = sim
                }
                bassSum = (sin(wavePhase * 2.5f) * 0.5f + 0.5f) * 1800f
            } else {
                for (i in 0 until segments) {
                    freqValues[i] = 0.08f + sin(wavePhase + i * 0.2f) * 0.04f
                }
            }

            val outerPoints = ArrayList<Offset>(segments)
            val innerPoints = ArrayList<Offset>(segments)
            val ampScale = minDim * 0.085f
            val rippleAmp1 = minDim * (if (isPlaying) 0.012f else 0.004f)
            val rippleAmp2 = minDim * (if (isPlaying) 0.010f else 0.004f)

            for (i in 0 until segments) {
                val angle = (i.toFloat() / segments) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)
                val amp = freqValues[i]
                val r1 = baseWaveRadius + amp * ampScale + sin(i * 0.35f + wavePhase * 1.8f) * rippleAmp1
                val r2 = baseWaveRadius - 4.dp.toPx() + amp * (ampScale * 0.66f) + cos(i * 0.25f - wavePhase * 1.5f) * rippleAmp2

                outerPoints.add(Offset(cx + cos(angle) * r1, cy + sin(angle) * r1))
                innerPoints.add(Offset(cx + cos(angle) * r2, cy + sin(angle) * r2))
            }

            val (stroke1, stroke2) = resolveWaveColors(waveTheme, wavePhase * 28f)

            // Liquid refractive aura behind the glass lens & vinyl
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        stroke1.copy(alpha = if (isPlaying) 0.24f else 0.12f),
                        stroke2.copy(alpha = 0.10f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = minDim * 0.49f,
                ),
                radius = minDim * 0.49f,
                center = Offset(cx, cy),
            )

            // Soft outer glow + smooth closed quadratic curves
            val innerPath = buildSmoothClosedPath(innerPoints)
            val outerPath = buildSmoothClosedPath(outerPoints)

            drawPath(
                path = innerPath,
                color = stroke2.copy(alpha = 0.30f),
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = innerPath,
                color = stroke2,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            drawPath(
                path = outerPath,
                color = stroke1.copy(alpha = 0.32f),
                style = Stroke(width = 9.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = outerPath,
                color = stroke1,
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // Bass-reactive vinyl disc scale inside a Liquid Glass bezel ring
            val bassIntensity = min(1f, bassSum / 2200f)
            val discScale = if (isPlaying) 1f + bassIntensity * 0.055f else 1f

            scale(scale = discScale, pivot = Offset(cx, cy)) {
                // Subtle dark smoked glass outer halo ring
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.12f),
                            Color.Black.copy(alpha = 0.25f),
                            stroke1.copy(alpha = 0.16f),
                        ),
                    ),
                    radius = discRadius + 5.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx()),
                )

                rotate(degrees = discAngle, pivot = Offset(cx, cy)) {
                    // Subtle drop shadow ring
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.35f),
                        radius = discRadius + 2.dp.toPx(),
                        center = Offset(cx, cy),
                    )
                    // Main vinyl body
                    drawCircle(
                        color = VinylBlack,
                        radius = discRadius,
                        center = Offset(cx, cy),
                    )
                    // Grooves
                    val grooveStart = discRadius * 0.42f
                    val grooveEnd = discRadius * 0.94f
                    val grooveCount = 12
                    for (g in 0 until grooveCount) {
                        val r = grooveStart + (grooveEnd - grooveStart) * (g.toFloat() / grooveCount)
                        drawCircle(
                            color = VinylGroove,
                            radius = r,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.1.dp.toPx()),
                        )
                    }
                    // Subtle specular reflection on vinyl
                    drawArc(
                        color = Color.White.copy(alpha = 0.06f),
                        startAngle = -55f,
                        sweepAngle = 52f,
                        useCenter = true,
                        topLeft = Offset(cx - discRadius, cy - discRadius),
                        size = Size(discRadius * 2f, discRadius * 2f),
                    )
                    drawArc(
                        color = Color.White.copy(alpha = 0.04f),
                        startAngle = 125f,
                        sweepAngle = 52f,
                        useCenter = true,
                        topLeft = Offset(cx - discRadius, cy - discRadius),
                        size = Size(discRadius * 2f, discRadius * 2f),
                    )
                    // Subtle crystal rim around vinyl
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                GlassSpecularStrong,
                                Color.Black.copy(alpha = 0.28f),
                                stroke2.copy(alpha = 0.32f),
                            ),
                        ),
                        radius = discRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx()),
                    )

                    // Center jewel label
                    val labelRadius = discRadius * 0.35f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(VinylCenterLight, VinylCenterMid, VinylCenterDark),
                            center = Offset(cx - labelRadius * 0.2f, cy - labelRadius * 0.2f),
                            radius = labelRadius * 1.2f,
                        ),
                        radius = labelRadius,
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.22f),
                        radius = labelRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )

                    // Spindle hole
                    drawCircle(
                        color = BgDark,
                        radius = discRadius * 0.08f,
                        center = Offset(cx, cy),
                    )
                }

                // Soft fixed top glass lens arc reflection
                drawArc(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.11f),
                            Color.Transparent,
                        ),
                    ),
                    startAngle = 205f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(cx - discRadius * 0.96f, cy - discRadius * 0.96f),
                    size = Size(discRadius * 1.92f, discRadius * 1.92f),
                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}

private fun buildSmoothClosedPath(points: List<Offset>): Path {
    val path = Path()
    val n = points.size
    if (n < 3) return path
    val prev = points[n - 1]
    path.moveTo((prev.x + points[0].x) / 2f, (prev.y + points[0].y) / 2f)
    for (i in 0 until n) {
        val p0 = points[i]
        val p1 = points[(i + 1) % n]
        val midX = (p0.x + p1.x) / 2f
        val midY = (p0.y + p1.y) / 2f
        path.quadraticTo(p0.x, p0.y, midX, midY)
    }
    path.close()
    return path
}

private fun resolveWaveColors(theme: WaveTheme, hueShift: Float): Pair<Color, Color> {
    return when (theme) {
        WaveTheme.PINK -> NeonPink to NeonPurpleLight.copy(alpha = 0.72f)
        WaveTheme.CYAN -> NeonCyan to Color(0x9E38BDF8)
        WaveTheme.WHITE -> Color.White to Color(0xA6E2E8F0)
        WaveTheme.RAINBOW -> {
            val h1 = ((hueShift % 360f) + 360f) % 360f
            val h2 = (((hueShift + 120f) % 360f) + 360f) % 360f
            Color.hsl(h1, 0.95f, 0.62f) to Color.hsl(h2, 0.95f, 0.62f, alpha = 0.72f)
        }
    }
}

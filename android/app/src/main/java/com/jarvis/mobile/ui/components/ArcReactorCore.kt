package com.jarvis.mobile.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jarvis.mobile.core.model.CoreState
import com.jarvis.mobile.ui.theme.JarvisColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original Arc Reactor-inspired animated AI core rendered cleanly with Compose Canvas.
 * Supports all 7 states and respects reduced-motion accessibility setting.
 */
@Composable
fun ArcReactorCore(
    state: CoreState,
    audioLevel: Float = 0f,
    reducedMotion: Boolean = false,
    size: Dp = 210.dp,
    modifier: Modifier = Modifier
) {
    val accentColor = when (state) {
        CoreState.SUCCESS -> JarvisColors.Success
        CoreState.ERROR -> JarvisColors.Error
        CoreState.EXECUTING -> JarvisColors.Cyan
        CoreState.LISTENING -> Color(0xFF38BDF8)
        CoreState.SPEAKING -> JarvisColors.Cyan
        CoreState.THINKING -> JarvisColors.Secondary
        CoreState.IDLE -> JarvisColors.Cyan
    }

    val transition = rememberInfiniteTransition(label = "jarvis_core")
    val spinCw by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    CoreState.THINKING -> 4200
                    CoreState.EXECUTING -> 2600
                    else -> 18000
                },
                easing = LinearEasing
            )
        ),
        label = "spin_cw"
    )
    val spinCcw by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (state == CoreState.EXECUTING) 2200 else 11000, easing = LinearEasing)
        ),
        label = "spin_ccw"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state == CoreState.EXECUTING || state == CoreState.SPEAKING) 550 else 2200
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val effectiveCw = if (reducedMotion) 0f else spinCw
    val effectiveCcw = if (reducedMotion) 0f else spinCcw
    val effectivePulse = if (reducedMotion) 1f else pulse

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = this.size.minDimension / 2f

        // Ambient glow field
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentColor.copy(alpha = 0.30f), Color.Transparent),
                center = center,
                radius = radius * (0.95f + audioLevel * 0.12f)
            ),
            radius = radius,
            center = center
        )

        // Outer segmented ring
        rotate(effectiveCw, pivot = center) {
            val r = radius * 0.84f
            for (i in 0 until 6) {
                drawArc(
                    color = accentColor.copy(alpha = if (state == CoreState.THINKING) 0.72f else 0.38f),
                    startAngle = i * 60f + 8f,
                    sweepAngle = 38f,
                    useCenter = false,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Middle counter-rotating tick ring
        rotate(effectiveCcw, pivot = center) {
            val rInner = radius * 0.68f
            val rOuter = radius * 0.74f
            val ticks = 24
            for (i in 0 until ticks) {
                val angle = (i * (360f / ticks)) * (PI / 180.0)
                val cosA = cos(angle).toFloat()
                val sinA = sin(angle).toFloat()
                drawLine(
                    color = accentColor.copy(alpha = if (i % 3 == 0) 0.85f else 0.28f),
                    start = Offset(center.x + cosA * rInner, center.y + sinA * rInner),
                    end = Offset(center.x + cosA * rOuter, center.y + sinA * rOuter),
                    strokeWidth = if (i % 3 == 0) 2.5.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Inner voice-reactive or pulsing ring
        val reactiveScale = effectivePulse + (if (state == CoreState.LISTENING || state == CoreState.SPEAKING) audioLevel * 0.15f else 0f)
        drawCircle(
            color = accentColor.copy(alpha = 0.6f),
            radius = radius * 0.50f * reactiveScale,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )

        // Core nucleus
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.92f),
                    accentColor.copy(alpha = 0.85f),
                    accentColor.copy(alpha = 0.22f)
                ),
                center = center,
                radius = radius * 0.36f * reactiveScale
            ),
            radius = radius * 0.32f * reactiveScale,
            center = center
        )
    }
}

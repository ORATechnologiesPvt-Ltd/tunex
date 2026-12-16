package com.zyvo.tunex.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import com.zyvo.tunex.core.AgentState
import com.zyvo.tunex.ui.theme.Accent
import com.zyvo.tunex.ui.theme.TextDim

/** Premium monochrome orb — its motion mirrors the agent state. */
@Composable
fun TuneXOrb(state: AgentState, modifier: Modifier = Modifier) {
    val active = state in setOf(
        AgentState.THINKING, AgentState.OBSERVING, AgentState.EXECUTING,
        AgentState.VERIFYING, AgentState.LISTENING
    )
    val transition = rememberInfiniteTransition(label = "orb")
    val pulse by transition.animateFloat(
        initialValue = 0.92f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            tween(if (active) 900 else 2400, easing = FastOutSlowInEasing), RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val spin by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing)),
        label = "spin"
    )

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = minOf(size.width, size.height) / 2f * 0.62f * pulse

        for (i in 6 downTo 1) {
            drawCircle(
                color = Accent.copy(alpha = 0.035f * i),
                radius = r * (1f + i * 0.13f),
                center = Offset(cx, cy)
            )
        }
        drawCircle(color = Accent.copy(alpha = 0.07f), radius = r * 1.04f, center = Offset(cx, cy))
        val ring = Brush.sweepGradient(
            colors = listOf(TextDim, Accent.copy(alpha = 0.85f), TextDim, Accent.copy(alpha = 0.25f), TextDim)
        )
        rotate(spin) {
            drawCircle(
                brush = ring,
                radius = r,
                center = Offset(cx, cy),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f)
            )
        }
        drawCircle(color = Accent.copy(alpha = 0.92f), radius = r * 0.30f, center = Offset(cx, cy))
        drawCircle(color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f), radius = r * 0.16f, center = Offset(cx, cy))
    }
}

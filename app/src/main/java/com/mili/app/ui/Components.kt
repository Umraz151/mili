package com.mili.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import com.mili.app.core.Phase
import kotlin.math.PI
import kotlin.math.sin

/** The Mili mark: the M drawn as a single voice stroke. */
@Composable
fun MiliMark(size: Dp, modifier: Modifier = Modifier, mono: Color? = null) {
    val p = LocalMiliPalette.current
    val brush = mono?.let { Brush.linearGradient(listOf(it, it)) }
        ?: Brush.linearGradient(listOf(p.accent, p.accent2, p.accent3))
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.22f, h * 0.76f)
            lineTo(w * 0.22f, h * 0.26f)
            lineTo(w * 0.5f, h * 0.60f)
            lineTo(w * 0.78f, h * 0.26f)
            lineTo(w * 0.78f, h * 0.76f)
        }
        drawPath(
            path = path,
            brush = brush,
            style = Stroke(width = w * 0.155f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun Orb(size: Dp, phase: Phase, modifier: Modifier = Modifier) {
    val p = LocalMiliPalette.current
    val transition = rememberInfiniteTransition(label = "orb")
    val barAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "bars"
    )
    val ringAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
        label = "rings"
    )
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val c = center

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.accent.copy(alpha = if (p.dark) 0.26f else 0.16f), Color.Transparent),
                center = c,
                radius = r * 1.1f
            ),
            radius = r * 1.1f,
            center = c
        )

        if (phase != Phase.IDLE) {
            for (i in 0..1) {
                val prog = (ringAnim + i * 0.5f) % 1f
                drawCircle(
                    color = p.accent.copy(alpha = 0.20f * (1f - prog)),
                    radius = r * (0.72f + 0.40f * prog),
                    center = c,
                    style = Stroke(width = r * 0.012f)
                )
            }
        } else {
            drawCircle(color = p.border, radius = r * 0.95f, center = c, style = Stroke(width = 1.5f))
        }

        drawCircle(
            brush = Brush.sweepGradient(
                listOf(p.accent, p.accent2, p.accent3, p.accent),
                center = c
            ),
            radius = r * 0.80f,
            center = c,
            style = Stroke(width = r * 0.105f)
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.cardAlt, p.bg),
                center = c,
                radius = r * 0.74f
            ),
            radius = r * 0.735f,
            center = c
        )

        val barCount = 5
        val barWidth = r * 0.055f
        val gap = r * 0.105f
        val startX = c.x - (gap * (barCount - 1)) / 2f
        for (i in 0 until barCount) {
            val phaseOffset = i * 0.7f
            val wave = when (phase) {
                Phase.IDLE -> 0.22f + 0.05f * sin(i.toFloat())
                Phase.SPEAKING -> 0.35f + 0.55f * (0.5f + 0.5f * sin((barAnim * 2f * PI).toFloat() + phaseOffset))
                Phase.THINKING -> 0.25f + 0.2f * (0.5f + 0.5f * sin((barAnim * 2f * PI).toFloat() + phaseOffset))
                else -> 0.30f + 0.60f * (0.5f + 0.5f * sin((barAnim * 2f * PI).toFloat() + phaseOffset))
            }
            val barHeight = r * 0.85f * wave
            val x = startX + i * gap
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(p.accent, p.accent3),
                    startY = c.y - barHeight / 2f,
                    endY = c.y + barHeight / 2f
                ),
                topLeft = Offset(x - barWidth / 2f, c.y - barHeight / 2f),
                size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val p = LocalMiliPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(p.card)
            .border(1.dp, p.border, RoundedCornerShape(22.dp))
            .padding(padding),
        content = content
    )
}

@Composable
fun GradientButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val p = LocalMiliPalette.current
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .then(
                if (enabled) {
                    Modifier.background(
                        Brush.horizontalGradient(listOf(p.accent, p.accent2, p.accent3))
                    )
                } else {
                    Modifier.background(p.cardAlt).border(1.dp, p.border, shape)
                }
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) Color.White else p.faint,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun GhostButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = LocalMiliPalette.current
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(shape)
            .background(if (p.dark) p.cardAlt else Color(0xFFEDF1F9))
            .border(1.dp, p.border, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val p = LocalMiliPalette.current
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = p.faint,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.6.sp
    )
}

@Composable
fun Pill(text: String, dot: Color? = null, modifier: Modifier = Modifier) {
    val p = LocalMiliPalette.current
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(p.cardAlt)
            .border(1.dp, p.border, CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dot != null) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dot)
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(text, color = if (dot != null) p.text else p.dim, fontSize = 12.5.sp)
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    val p = LocalMiliPalette.current
    Column(modifier) {
        Text(title, color = p.text, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp)
        if (subtitle != null) {
            Spacer(Modifier.height(8.dp))
            Text(subtitle, color = p.dim, fontSize = 15.sp, lineHeight = 22.sp)
        }
    }
}

@Composable
fun RowItem(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val p = LocalMiliPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                Text(subtitle, color = p.faint, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun CenterNotice(text: String, modifier: Modifier = Modifier) {
    val p = LocalMiliPalette.current
    Text(
        text = text,
        modifier = modifier.fillMaxWidth(),
        color = p.dim,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        lineHeight = 19.sp
    )
}

@Composable
fun SpacerH(h: Dp) = Spacer(Modifier.height(h))

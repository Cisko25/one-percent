package com.onepercent.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.onepercent.game.model.CursedPhone
import com.onepercent.game.model.PerkType
import com.onepercent.game.model.ToggleType

/**
 * Custom geometric brand artwork for One Percent.
 * Zero system emojis — every icon is resolution-independent vector Canvas art.
 */

@Composable
fun BatteryBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    isDead: Boolean = false,
    accentColor: Color = OnePercentColors.DangerRed
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.065f

        // Top battery cap
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.36f, h * 0.06f),
            size = Size(w * 0.28f, h * 0.10f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )

        // Outer shell
        drawRoundRect(
            color = OnePercentColors.Surface,
            topLeft = Offset(w * 0.20f, h * 0.15f),
            size = Size(w * 0.60f, h * 0.78f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
        )
        drawRoundRect(
            color = if (isDead) accentColor else Color.White,
            topLeft = Offset(w * 0.20f, h * 0.15f),
            size = Size(w * 0.60f, h * 0.78f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
            style = Stroke(width = stroke)
        )

        if (!isDead) {
            // 1% critical sliver at bottom
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(w * 0.27f, h * 0.74f),
                size = Size(w * 0.46f, h * 0.12f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            // Sharp electric bolt inside
            val bolt = Path().apply {
                moveTo(w * 0.54f, h * 0.27f)
                lineTo(w * 0.38f, h * 0.52f)
                lineTo(w * 0.50f, h * 0.52f)
                lineTo(w * 0.45f, h * 0.68f)
                lineTo(w * 0.63f, h * 0.44f)
                lineTo(w * 0.51f, h * 0.44f)
                close()
            }
            drawPath(bolt, color = accentColor)
        } else {
            // Diagonal slash across dead battery
            drawLine(
                color = accentColor,
                start = Offset(w * 0.30f, h * 0.30f),
                end = Offset(w * 0.70f, h * 0.78f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun VoltBoltIcon(
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    color: Color = OnePercentColors.WarningAmber
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val bolt = Path().apply {
            moveTo(w * 0.58f, h * 0.06f)
            lineTo(w * 0.18f, h * 0.54f)
            lineTo(w * 0.48f, h * 0.54f)
            lineTo(w * 0.38f, h * 0.94f)
            lineTo(w * 0.82f, h * 0.44f)
            lineTo(w * 0.52f, h * 0.44f)
            close()
        }
        drawPath(bolt, color = color)
    }
}

@Composable
fun CursedPhoneArt(
    phone: CursedPhone,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.06f

        when (phone) {
            CursedPhone.HAND_ME_DOWN -> {
                drawRoundRect(
                    color = Color(0xFF1F242D),
                    topLeft = Offset(w * 0.22f, h * 0.08f),
                    size = Size(w * 0.56f, h * 0.84f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                )
                drawRoundRect(
                    color = Color(0xFFA1A1AA),
                    topLeft = Offset(w * 0.22f, h * 0.08f),
                    size = Size(w * 0.56f, h * 0.84f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = Stroke(width = stroke)
                )
                // Cracked glass fracture lines
                val crack = Path().apply {
                    moveTo(w * 0.24f, h * 0.30f)
                    lineTo(w * 0.48f, h * 0.44f)
                    lineTo(w * 0.62f, h * 0.35f)
                    moveTo(w * 0.48f, h * 0.44f)
                    lineTo(w * 0.74f, h * 0.66f)
                }
                drawPath(crack, color = OnePercentColors.DangerRed, style = Stroke(width = stroke * 0.75f, cap = StrokeCap.Round))
            }

            CursedPhone.RGB_GAMING -> {
                val rgbBrush = Brush.linearGradient(
                    colors = listOf(Color(0xFF00F5FF), Color(0xFFA855F7), Color(0xFFFF2E93))
                )
                drawRoundRect(
                    color = Color(0xFF120B24),
                    topLeft = Offset(w * 0.20f, h * 0.08f),
                    size = Size(w * 0.60f, h * 0.84f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                )
                drawRoundRect(
                    brush = rgbBrush,
                    topLeft = Offset(w * 0.20f, h * 0.08f),
                    size = Size(w * 0.60f, h * 0.84f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = Stroke(width = stroke * 1.15f)
                )
                // Glowing RGB X-vents
                drawLine(Color(0xFF00F5FF), Offset(w * 0.35f, h * 0.34f), Offset(w * 0.65f, h * 0.64f), strokeWidth = stroke * 0.8f, cap = StrokeCap.Round)
                drawLine(Color(0xFFFF2E93), Offset(w * 0.65f, h * 0.34f), Offset(w * 0.35f, h * 0.64f), strokeWidth = stroke * 0.8f, cap = StrokeCap.Round)
            }

            CursedPhone.MOMS_PHONE -> {
                // Thick rose-gold case + blinding white screen glare
                drawRoundRect(
                    color = Color(0xFFFDE68A),
                    topLeft = Offset(w * 0.18f, h * 0.08f),
                    size = Size(w * 0.64f, h * 0.84f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                )
                drawRoundRect(
                    color = Color(0xFFF59E0B),
                    topLeft = Offset(w * 0.18f, h * 0.08f),
                    size = Size(w * 0.64f, h * 0.84f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                    style = Stroke(width = stroke)
                )
                // Giant notification badge dots
                drawCircle(OnePercentColors.DangerRed, radius = w * 0.13f, center = Offset(w * 0.72f, h * 0.20f))
                drawLine(Color(0xFF92400E), Offset(w * 0.32f, h * 0.44f), Offset(w * 0.68f, h * 0.44f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(Color(0xFF92400E), Offset(w * 0.32f, h * 0.60f), Offset(w * 0.58f, h * 0.60f), strokeWidth = stroke, cap = StrokeCap.Round)
            }

            CursedPhone.BRICK_2005 -> {
                // Stubby antenna
                drawRoundRect(
                    color = Color(0xFF94A3B8),
                    topLeft = Offset(w * 0.62f, h * 0.02f),
                    size = Size(w * 0.10f, h * 0.18f),
                    cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                )
                // Chunky indestructible body
                drawRoundRect(
                    color = Color(0xFF334155),
                    topLeft = Offset(w * 0.24f, h * 0.16f),
                    size = Size(w * 0.52f, h * 0.78f),
                    cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
                )
                drawRoundRect(
                    color = Color(0xFF94A3B8),
                    topLeft = Offset(w * 0.24f, h * 0.16f),
                    size = Size(w * 0.52f, h * 0.78f),
                    cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                    style = Stroke(width = stroke)
                )
                // Tiny monochrome green LCD
                drawRoundRect(
                    color = Color(0xFF84CC16),
                    topLeft = Offset(w * 0.33f, h * 0.26f),
                    size = Size(w * 0.34f, h * 0.22f),
                    cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                )
                // 3x3 T9 keypad dots
                for (r in 0..2) {
                    for (c in 0..2) {
                        drawCircle(
                            color = Color(0xFFCBD5E1),
                            radius = w * 0.032f,
                            center = Offset(w * (0.37f + c * 0.13f), h * (0.58f + r * 0.11f))
                        )
                    }
                }
            }

            CursedPhone.FOLD_FLOP_Z -> {
                // Wide dual-panel foldable silhouette
                drawRoundRect(
                    color = Color(0xFF151E2A),
                    topLeft = Offset(w * 0.10f, h * 0.12f),
                    size = Size(w * 0.80f, h * 0.76f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
                )
                drawRoundRect(
                    color = Color(0xFF38BDF8),
                    topLeft = Offset(w * 0.10f, h * 0.12f),
                    size = Size(w * 0.80f, h * 0.76f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                    style = Stroke(width = stroke)
                )
                // Center hinge crease
                drawLine(
                    color = Color(0xFF94A3B8),
                    start = Offset(w * 0.50f, h * 0.12f),
                    end = Offset(w * 0.50f, h * 0.88f),
                    strokeWidth = stroke * 0.9f
                )
            }

            CursedPhone.GOLD_FLEX_PRO -> {
                val goldBrush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFDE047), Color(0xFFD4AF37), Color(0xFF92400E))
                )
                drawRoundRect(
                    color = Color(0xFF1A160E),
                    topLeft = Offset(w * 0.20f, h * 0.08f),
                    size = Size(w * 0.60f, h * 0.84f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                )
                drawRoundRect(
                    brush = goldBrush,
                    topLeft = Offset(w * 0.20f, h * 0.08f),
                    size = Size(w * 0.60f, h * 0.84f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                    style = Stroke(width = stroke * 1.2f)
                )
                // Triple pro camera cluster
                drawCircle(Color(0xFFD4AF37), radius = w * 0.06f, center = Offset(w * 0.36f, h * 0.24f))
                drawCircle(Color(0xFFD4AF37), radius = w * 0.06f, center = Offset(w * 0.36f, h * 0.40f))
                drawCircle(Color(0xFFD4AF37), radius = w * 0.06f, center = Offset(w * 0.50f, h * 0.32f))
            }

            CursedPhone.CYBERDECK_ROOT -> {
                drawRect(
                    color = Color(0xFF030A06),
                    topLeft = Offset(w * 0.16f, h * 0.10f),
                    size = Size(w * 0.68f, h * 0.80f)
                )
                drawRect(
                    color = Color(0xFF00FF66),
                    topLeft = Offset(w * 0.16f, h * 0.10f),
                    size = Size(w * 0.68f, h * 0.80f),
                    style = Stroke(width = stroke)
                )
                // Terminal prompt lines >_
                val prompt = Path().apply {
                    moveTo(w * 0.28f, h * 0.30f)
                    lineTo(w * 0.40f, h * 0.40f)
                    lineTo(w * 0.28f, h * 0.50f)
                }
                drawPath(prompt, color = Color(0xFF00FF66), style = Stroke(width = stroke * 0.9f, cap = StrokeCap.Round))
                drawLine(Color(0xFF00FF66), Offset(w * 0.46f, h * 0.50f), Offset(w * 0.68f, h * 0.50f), strokeWidth = stroke)
                drawLine(Color(0xFF00FF66).copy(alpha = 0.4f), Offset(w * 0.28f, h * 0.68f), Offset(w * 0.72f, h * 0.68f), strokeWidth = stroke * 0.7f)
            }
        }
    }
}

/**
 * Signature visual screen overlay drawn live during gameplay so each equipped phone
 * looks and feels unmistakably like that exact device.
 */
@Composable
fun PhoneChassisOverlay(
    phone: CursedPhone,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (phone) {
            CursedPhone.HAND_ME_DOWN -> {
                // Subtle cracked glass fracture in the top-right corner
                val crack = Path().apply {
                    moveTo(w * 0.98f, h * 0.04f)
                    lineTo(w * 0.84f, h * 0.11f)
                    lineTo(w * 0.78f, h * 0.07f)
                    moveTo(w * 0.84f, h * 0.11f)
                    lineTo(w * 0.91f, h * 0.19f)
                    moveTo(w * 0.84f, h * 0.11f)
                    lineTo(w * 0.72f, h * 0.15f)
                }
                drawPath(crack, color = Color.White.copy(alpha = 0.12f), style = Stroke(width = 2.5f))
            }
            CursedPhone.RGB_GAMING -> {
                val rgb = Brush.linearGradient(
                    colors = listOf(Color(0xFF00F5FF), Color(0xFFA855F7), Color(0xFFFF2E93), Color(0xFF00F5FF))
                )
                drawRect(brush = rgb, style = Stroke(width = 8f))
            }
            CursedPhone.MOMS_PHONE -> {
                // Warm golden glow along top & bottom edges
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0x28FBBF24), Color.Transparent, Color(0x22FB7185))
                    )
                )
            }
            CursedPhone.BRICK_2005 -> {
                // Retro monochrome LCD scanlines
                val step = 14f
                var y = 0f
                while (y < h) {
                    drawLine(
                        color = Color(0xFF84CC16).copy(alpha = 0.05f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 2f
                    )
                    y += step
                }
            }
            CursedPhone.FOLD_FLOP_Z -> {
                // Subtle vertical fold crease right down the middle
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.08f),
                            Color.Black.copy(alpha = 0.25f),
                            Color.White.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        startX = w * 0.46f,
                        endX = w * 0.54f
                    )
                )
            }
            CursedPhone.GOLD_FLEX_PRO -> {
                val gold = Brush.linearGradient(
                    colors = listOf(Color(0xFFFDE047), Color(0xFFD4AF37), Color(0xFF92400E), Color(0xFFFDE047))
                )
                drawRect(brush = gold, style = Stroke(width = 6f))
            }
            CursedPhone.CYBERDECK_ROOT -> {
                // Hacker matrix grid lines
                val step = 48f
                var x = 0f
                while (x < w) {
                    drawLine(Color(0xFF00FF66).copy(alpha = 0.04f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                    x += step
                }
                var y = 0f
                while (y < h) {
                    drawLine(Color(0xFF00FF66).copy(alpha = 0.04f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                    y += step
                }
                drawRect(color = Color(0xFF00FF66).copy(alpha = 0.4f), style = Stroke(width = 4f))
            }
        }
    }
}

@Composable
fun ToggleBrandIcon(
    type: ToggleType,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.10f

        when (type) {
            ToggleType.WIFI -> {
                drawArc(color, 220f, 100f, false, Offset(w * 0.08f, h * 0.20f), Size(w * 0.84f, h * 0.84f), style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(color, 225f, 90f, false, Offset(w * 0.24f, h * 0.38f), Size(w * 0.52f, h * 0.52f), style = Stroke(stroke, cap = StrokeCap.Round))
                drawCircle(color, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.78f))
            }
            ToggleType.BLUETOOTH -> {
                val bt = Path().apply {
                    moveTo(w * 0.32f, h * 0.28f)
                    lineTo(w * 0.72f, h * 0.68f)
                    lineTo(w * 0.50f, h * 0.88f)
                    lineTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.72f, h * 0.32f)
                    lineTo(w * 0.32f, h * 0.72f)
                }
                drawPath(bt, color = color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            ToggleType.FLASHLIGHT -> {
                // Light cone
                val beam = Path().apply {
                    moveTo(w * 0.34f, h * 0.36f)
                    lineTo(w * 0.20f, h * 0.12f)
                    lineTo(w * 0.80f, h * 0.12f)
                    lineTo(w * 0.66f, h * 0.36f)
                    close()
                }
                drawPath(beam, color = color.copy(alpha = 0.45f))
                drawRoundRect(color, Offset(w * 0.36f, h * 0.36f), Size(w * 0.28f, h * 0.54f), CornerRadius(w * 0.08f, w * 0.08f))
            }
            ToggleType.HOTSPOT -> {
                drawCircle(color, radius = w * 0.10f, center = Offset(w * 0.50f, h * 0.54f))
                drawArc(color, 140f, 80f, false, Offset(w * 0.12f, h * 0.16f), Size(w * 0.76f, h * 0.76f), style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(color, -40f, 80f, false, Offset(w * 0.12f, h * 0.16f), Size(w * 0.76f, h * 0.76f), style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(color, 150f, 60f, false, Offset(w * 0.26f, h * 0.30f), Size(w * 0.48f, h * 0.48f), style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(color, -30f, 60f, false, Offset(w * 0.26f, h * 0.30f), Size(w * 0.48f, h * 0.48f), style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
fun TrophyIcon(
    color: Color = OnePercentColors.WarningAmber,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        // Cup
        drawRoundRect(color, Offset(w * 0.26f, h * 0.14f), Size(w * 0.48f, h * 0.44f), CornerRadius(w * 0.12f, w * 0.12f))
        // Handles
        drawArc(color, 90f, 180f, false, Offset(w * 0.10f, h * 0.20f), Size(w * 0.26f, h * 0.26f), style = Stroke(stroke))
        drawArc(color, -90f, 180f, false, Offset(w * 0.64f, h * 0.20f), Size(w * 0.26f, h * 0.26f), style = Stroke(stroke))
        // Stem + Base
        drawLine(color, Offset(w * 0.50f, h * 0.58f), Offset(w * 0.50f, h * 0.80f), strokeWidth = stroke * 1.4f)
        drawRoundRect(color, Offset(w * 0.28f, h * 0.78f), Size(w * 0.44f, h * 0.12f), CornerRadius(w * 0.05f, w * 0.05f))
    }
}

@Composable
fun ProfileGlyphIcon(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawCircle(color, radius = w * 0.19f, center = Offset(w * 0.50f, h * 0.32f))
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(w * 0.16f, h * 0.54f),
            size = Size(w * 0.68f, h * 0.56f)
        )
    }
}

@Composable
fun PauseBarsIcon(
    color: Color = Color.White,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(color, Offset(w * 0.18f, h * 0.14f), Size(w * 0.24f, h * 0.72f), CornerRadius(w * 0.06f, w * 0.06f))
        drawRoundRect(color, Offset(w * 0.58f, h * 0.14f), Size(w * 0.24f, h * 0.72f), CornerRadius(w * 0.06f, w * 0.06f))
    }
}

@Composable
fun BrightnessGlyphIcon(
    isHigh: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.10f
        drawCircle(color, radius = w * 0.22f, center = Offset(w * 0.50f, h * 0.50f))
        if (isHigh) {
            for (angle in 0 until 360 step 45) {
                val rad = Math.toRadians(angle.toDouble())
                val start = Offset(
                    (w * 0.50f + kotlin.math.cos(rad) * w * 0.32f).toFloat(),
                    (h * 0.50f + kotlin.math.sin(rad) * h * 0.32f).toFloat()
                )
                val end = Offset(
                    (w * 0.50f + kotlin.math.cos(rad) * w * 0.45f).toFloat(),
                    (h * 0.50f + kotlin.math.sin(rad) * h * 0.45f).toFloat()
                )
                drawLine(color, start, end, strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
fun HeatCoreIcon(
    color: Color = OnePercentColors.DangerRed,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.08f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.38f, h * 0.10f),
            size = Size(w * 0.24f, h * 0.56f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(width = stroke)
        )
        drawCircle(color = color, radius = w * 0.20f, center = Offset(w * 0.50f, h * 0.72f))
        drawRect(color = color, topLeft = Offset(w * 0.44f, h * 0.30f), size = Size(w * 0.12f, h * 0.34f))
    }
}

@Composable
fun RouletteWheelIcon(
    color: Color = Color(0xFFFACC15),
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.08f
        drawCircle(color = color, radius = w * 0.42f, style = Stroke(width = stroke))
        drawCircle(color = OnePercentColors.DangerRed, radius = w * 0.16f)
        for (angle in 0 until 360 step 60) {
            val rad = Math.toRadians(angle.toDouble())
            drawLine(
                color = color,
                start = Offset(w * 0.50f, h * 0.50f),
                end = Offset(
                    (w * 0.50f + kotlin.math.cos(rad) * w * 0.40f).toFloat(),
                    (h * 0.50f + kotlin.math.sin(rad) * h * 0.40f).toFloat()
                ),
                strokeWidth = stroke * 0.7f
            )
        }
    }
}

@Composable
fun PerkBadgeIcon(
    perk: PerkType,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val accent = when (perk) {
        PerkType.OLED_BLACKOUT -> Color(0xFF94A3B8)
        PerkType.AD_BLOCKER -> Color(0xFF38BDF8)
        PerkType.SPAM_SHIELD -> Color(0xFFF43F5E)
        PerkType.LIQUID_COOLING -> Color(0xFF06B6D4)
        PerkType.COMBO_SIPHON -> Color(0xFFFACC15)
        PerkType.TURBO_THUMB -> Color(0xFF22C55E)
        PerkType.DIM_LOCK -> Color(0xFFA78BFA)
        PerkType.CHARGER_MAGNET -> Color(0xFF34D399)
    }
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val hex = Path().apply {
            moveTo(w * 0.50f, h * 0.06f)
            lineTo(w * 0.90f, h * 0.28f)
            lineTo(w * 0.90f, h * 0.72f)
            lineTo(w * 0.50f, h * 0.94f)
            lineTo(w * 0.10f, h * 0.72f)
            lineTo(w * 0.10f, h * 0.28f)
            close()
        }
        drawPath(hex, color = accent.copy(alpha = 0.22f))
        drawPath(hex, color = accent, style = Stroke(width = w * 0.08f, join = StrokeJoin.Round))
        drawCircle(color = accent, radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.50f))
    }
}

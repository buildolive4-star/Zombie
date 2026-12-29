package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DzGlassHud
import com.example.ui.theme.DzHazardAmber
import com.example.ui.theme.DzSteelBorder
import com.example.ui.theme.DzTextPrimary
import com.example.ui.theme.RajdhaniFamily
import kotlin.math.hypot

@Composable
fun VirtualJoystick(
    modifier: Modifier = Modifier,
    size: Dp = 118.dp,
    onMove: (x: Float, y: Float) -> Unit
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                val maxRadius = size.toPx() * 0.36f
                detectDragGestures(
                    onDragStart = { start ->
                        val center = Offset(size.toPx() / 2f, size.toPx() / 2f)
                        val delta = start - center
                        val dist = hypot(delta.x, delta.y).coerceAtLeast(1f)
                        val clamped = if (dist > maxRadius) delta * (maxRadius / dist) else delta
                        knobOffset = clamped
                        onMove(clamped.x / maxRadius, -clamped.y / maxRadius)
                    },
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val center = Offset(size.toPx() / 2f, size.toPx() / 2f)
                        val delta = change.position - center
                        val dist = hypot(delta.x, delta.y).coerceAtLeast(1f)
                        val clamped = if (dist > maxRadius) delta * (maxRadius / dist) else delta
                        knobOffset = clamped
                        onMove(clamped.x / maxRadius, -clamped.y / maxRadius)
                    }
                )
            }
            .testTag("virtual_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = this.size.minDimension / 2f - 4f
            // Outer tactical ring
            drawCircle(Color(0x550C1216), radius = r, center = c)
            drawCircle(Color(0x6694A3B8), radius = r, center = c, style = Stroke(width = 2.5f))
            drawCircle(Color(0x33F59E0B), radius = r * 0.55f, center = c, style = Stroke(width = 1.5f))
            // Cardinal ticks
            val tick = 10f
            drawLine(DzHazardAmber.copy(alpha = 0.65f), Offset(c.x, c.y - r + 2f), Offset(c.x, c.y - r + tick), 2f)
            drawLine(DzHazardAmber.copy(alpha = 0.45f), Offset(c.x, c.y + r - 2f), Offset(c.x, c.y + r - tick), 2f)
            drawLine(DzHazardAmber.copy(alpha = 0.45f), Offset(c.x - r + 2f, c.y), Offset(c.x - r + tick, c.y), 2f)
            drawLine(DzHazardAmber.copy(alpha = 0.45f), Offset(c.x + r - 2f, c.y), Offset(c.x + r - tick, c.y), 2f)
            // Movable thumb nub
            val kCenter = c + knobOffset
            drawCircle(Color(0xB8F59E0B), radius = r * 0.34f, center = kCenter)
            drawCircle(Color(0xFF13181B), radius = r * 0.16f, center = kCenter)
        }
    }
}

@Composable
fun TacticalActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    accent: Color = DzHazardAmber,
    buttonSize: Dp = 48.dp,
    tag: String,
    onClick: () -> Unit
) {
    val bg = if (active) accent.copy(alpha = 0.32f) else DzGlassHud
    val border = if (active) accent else DzSteelBorder.copy(alpha = 0.8f)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(buttonSize)
            .clip(CircleShape)
            .background(bg)
            .border(1.5.dp, border, CircleShape)
            .pointerInput(onClick) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.any { it.pressed && !it.previousPressed }) {
                            event.changes.forEach { it.consume() }
                            onClick()
                        }
                    }
                }
            }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accent else DzTextPrimary,
            modifier = Modifier.size(if (buttonSize >= 56.dp) 26.dp else 20.dp)
        )
    }
}

@Composable
fun HoldFireButton(
    modifier: Modifier = Modifier,
    size: Dp = 74.dp,
    label: String = "FIRE",
    accent: Color,
    onPressChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (pressed) accent.copy(alpha = 0.65f) else accent.copy(alpha = 0.30f))
            .border(2.5.dp, if (pressed) DzTextPrimary else accent, CircleShape)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val isDown = event.changes.any { it.pressed }
                        if (isDown != pressed) {
                            pressed = isDown
                            onPressChanged(isDown)
                        }
                    }
                }
            }
            .testTag("fire_button"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = DzTextPrimary,
            fontFamily = RajdhaniFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            letterSpacing = 1.5.sp
        )
    }
}

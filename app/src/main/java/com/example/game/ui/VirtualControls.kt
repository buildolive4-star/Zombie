package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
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

/**
 * Computes dead-zone-filtered, radially normalized joystick output in [-1, 1].
 * Exposed internally so unit tests can verify dead-zone and diagonal stability.
 */
internal fun mapJoystickVector(dx: Float, dy: Float, maxRadius: Float, deadZone: Float = 0.12f): Pair<Float, Float> {
    if (maxRadius <= 0f) return 0f to 0f
    val dist = hypot(dx, dy)
    val norm = (dist / maxRadius).coerceIn(0f, 1f)
    if (norm <= deadZone || dist < 0.001f) return 0f to 0f
    val scaled = ((norm - deadZone) / (1f - deadZone)).coerceIn(0f, 1f)
    val nx = dx / dist
    val ny = dy / dist
    return (nx * scaled) to (-ny * scaled)
}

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
            .pointerInput(size) {
                val maxRadius = size.toPx() * 0.38f
                val center = Offset(size.toPx() / 2f, size.toPx() / 2f)
                awaitPointerEventScope {
                    var activePointerId: PointerId? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        if (activePointerId == null) {
                            val down = event.changes.firstOrNull { it.pressed && !it.previousPressed && !it.isConsumed }
                            if (down != null) {
                                activePointerId = down.id
                                down.consume()
                                val delta = down.position - center
                                val dist = hypot(delta.x, delta.y).coerceAtLeast(0.001f)
                                knobOffset = if (dist > maxRadius) delta * (maxRadius / dist) else delta
                                val (mx, my) = mapJoystickVector(delta.x, delta.y, maxRadius)
                                onMove(mx, my)
                            }
                        } else {
                            val tracked = event.changes.firstOrNull { it.id == activePointerId }
                            if (tracked == null || !tracked.pressed) {
                                tracked?.consume()
                                activePointerId = null
                                knobOffset = Offset.Zero
                                onMove(0f, 0f)
                            } else {
                                tracked.consume()
                                val delta = tracked.position - center
                                val dist = hypot(delta.x, delta.y).coerceAtLeast(0.001f)
                                knobOffset = if (dist > maxRadius) delta * (maxRadius / dist) else delta
                                val (mx, my) = mapJoystickVector(delta.x, delta.y, maxRadius)
                                onMove(mx, my)
                            }
                        }
                    }
                }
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
                        val tap = event.changes.firstOrNull { it.pressed && !it.previousPressed && !it.isConsumed }
                        if (tap != null) {
                            tap.consume()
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
                    var activePointerId: PointerId? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        if (activePointerId == null) {
                            val down = event.changes.firstOrNull { it.pressed && !it.previousPressed && !it.isConsumed }
                            if (down != null) {
                                activePointerId = down.id
                                down.consume()
                                if (!pressed) {
                                    pressed = true
                                    onPressChanged(true)
                                }
                            }
                        } else {
                            val tracked = event.changes.firstOrNull { it.id == activePointerId }
                            if (tracked == null || !tracked.pressed) {
                                tracked?.consume()
                                activePointerId = null
                                if (pressed) {
                                    pressed = false
                                    onPressChanged(false)
                                }
                            } else {
                                tracked.consume()
                            }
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

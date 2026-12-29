package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.GameHudState
import com.example.ui.theme.DzBioGreen
import com.example.ui.theme.DzCrimson
import com.example.ui.theme.DzHazardAmber
import com.example.ui.theme.DzSteelBorder
import com.example.ui.theme.DzTextPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MinimapCanvas(
    hud: GameHudState,
    size: Dp = 84.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xBB0C1216))
            .border(1.5.dp, DzSteelBorder, CircleShape)
            .clickable { onClick() }
            .testTag("minimap_button"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val r = this.size.minDimension / 2f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val range = 95f // world meters shown
            val scale = (r - 6f) / range

            // Radar rings
            drawCircle(Color(0x2294A3B8), radius = r * 0.5f, center = Offset(cx, cy), style = Stroke(1f))
            drawLine(Color(0x2294A3B8), Offset(cx, 4f), Offset(cx, this.size.height - 4f), 1f)
            drawLine(Color(0x2294A3B8), Offset(4f, cy), Offset(this.size.width - 4f, cy), 1f)

            // Entities relative to player
            for (e in hud.minimapEntities) {
                val dx = (e.x - hud.playerX) * scale
                val dz = (e.z - hud.playerZ) * scale
                val distSq = dx * dx + dz * dz
                val maxR = r - 7f
                val (px, py) = if (distSq > maxR * maxR && e.kind in setOf(1, 4, 6)) {
                    val d = kotlin.math.sqrt(distSq)
                    (cx + dx / d * maxR) to (cy + dz / d * maxR)
                } else {
                    (cx + dx) to (cy + dz)
                }
                if (distSq > maxR * maxR && e.kind !in setOf(1, 4, 6)) continue
                when (e.kind) {
                    0 -> drawCircle(DzCrimson, radius = 3.0f, center = Offset(px, py))
                    1 -> drawCircle(Color(0xFFD946EF), radius = 5.5f, center = Offset(px, py))
                    2 -> drawCircle(Color(0xFF38BDF8), radius = 3.6f, center = Offset(px, py))
                    3 -> drawCircle(DzBioGreen, radius = 2.8f, center = Offset(px, py))
                    4 -> drawCircle(DzHazardAmber, radius = 5.2f, center = Offset(px, py))
                    5 -> drawCircle(Color(0xFFFB923C), radius = 4.0f, center = Offset(px, py))
                    6 -> drawCircle(Color(0xFFFDE047), radius = 4.8f, center = Offset(px, py))
                }
            }

            // Player heading arrow
            val rad = hud.playerYawDeg * PI.toFloat() / 180f
            val fwdX = -sin(rad)
            val fwdY = -cos(rad)
            val path = Path().apply {
                moveTo(cx + fwdX * 7f, cy + fwdY * 7f)
                lineTo(cx - fwdY * 4.5f - fwdX * 4f, cy + fwdX * 4.5f - fwdY * 4f)
                lineTo(cx + fwdY * 4.5f - fwdX * 4f, cy - fwdX * 4.5f - fwdY * 4f)
                close()
            }
            drawPath(path, DzTextPrimary)
        }
        Text(
            text = "N",
            color = DzHazardAmber,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

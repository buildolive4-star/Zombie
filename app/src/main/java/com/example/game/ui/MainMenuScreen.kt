package com.example.game.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.DzCrimson
import com.example.ui.theme.DzHazardAmber
import com.example.ui.theme.DzObsidian
import com.example.ui.theme.DzSteelBorder
import com.example.ui.theme.DzTextMuted
import com.example.ui.theme.DzTextPrimary
import com.example.ui.theme.DzTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.RajdhaniFamily

@Composable
fun MainMenuScreen(
    hasSave: Boolean,
    onNewGame: () -> Unit,
    onContinue: () -> Unit,
    onOpenSettings: () -> Unit,
    onExit: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "menu_bg")
    val slowScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(14000), RepeatMode.Reverse),
        label = "scale"
    )
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_menu_hero) else null

    Box(modifier = Modifier.fillMaxSize().background(DzObsidian)) {
        AsyncImage(
            model = R.drawable.img_menu_hero,
            contentDescription = "Dead Zone ruined city key art",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = slowScale
                    scaleY = slowScale
                }
        )

        // Atmospheric directional scrim keeping hero art bright on the right
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xEB080B0D),
                            0.42f to Color(0xB80A0D0F),
                            0.78f to Color(0x400A0D0F),
                            1.0f to Color(0x280A0D0F)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 32.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.fillMaxHeight().width(290.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(14.dp)
                            .background(DzCrimson)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "QUARANTINE PROTOCOL // 09",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = DzHazardAmber,
                        letterSpacing = 1.6.sp
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "DEAD ZONE",
                    fontFamily = OswaldFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 52.sp,
                    lineHeight = 50.sp,
                    letterSpacing = 4.sp,
                    color = DzTextPrimary
                )
                Text(
                    text = "THE APOCALYPSE",
                    fontFamily = RajdhaniFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    letterSpacing = 6.sp,
                    color = DzCrimson
                )
                Spacer(Modifier.height(22.dp))

                Button(
                    onClick = onNewGame,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DzHazardAmber, contentColor = DzObsidian),
                    modifier = Modifier.width(232.dp).height(48.dp).testTag("new_game_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("NEW GAME", style = MaterialTheme.typography.labelLarge, fontSize = 15.sp)
                }

                Spacer(Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onContinue,
                    enabled = hasSave,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, if (hasSave) DzSteelBorder else Color(0xFF232B31)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0x8813181B),
                        contentColor = DzTextPrimary,
                        disabledContentColor = DzTextMuted
                    ),
                    modifier = Modifier.width(232.dp).height(48.dp).testTag("continue_button")
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("CONTINUE", style = MaterialTheme.typography.labelLarge)
                }

                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, DzSteelBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0x8813181B),
                            contentColor = DzTextPrimary
                        ),
                        modifier = Modifier.width(134.dp).height(48.dp).testTag("settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("SETTINGS", style = MaterialTheme.typography.labelLarge, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onExit,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, DzSteelBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0x8813181B),
                            contentColor = DzTextSecondary
                        ),
                        modifier = Modifier.width(90.dp).height(48.dp).testTag("exit_button")
                    ) {
                        Icon(Icons.Default.ExitToApp, contentDescription = "Exit")
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Compact bottom-right feature telemetry pill
            Box(modifier = Modifier.fillMaxHeight(), contentAlignment = Alignment.BottomEnd) {
                Surface(
                    color = Color(0x990D1215),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, DzSteelBorder.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        MenuStat("10", "REGIONS")
                        MenuStat("16", "WEAPONS")
                        MenuStat("9", "INFECTED")
                        MenuStat("7", "VEHICLES")
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontFamily = OswaldFamily, fontSize = 18.sp, color = DzHazardAmber, fontWeight = FontWeight.Bold)
        Text(label, fontFamily = JetBrainsMonoFamily, fontSize = 8.sp, color = DzTextSecondary, letterSpacing = 1.sp)
    }
}

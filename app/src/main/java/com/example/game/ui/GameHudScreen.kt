package com.example.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.ActiveOverlay
import com.example.game.data.GameHudState
import com.example.game.engine.GameSimulation
import com.example.ui.theme.DzBioGreen
import com.example.ui.theme.DzCrimson
import com.example.ui.theme.DzGlassHud
import com.example.ui.theme.DzHazardAmber
import com.example.ui.theme.DzHealthGreen
import com.example.ui.theme.DzHungerOrange
import com.example.ui.theme.DzObsidian
import com.example.ui.theme.DzStaminaGold
import com.example.ui.theme.DzSteelBorder
import com.example.ui.theme.DzTextPrimary
import com.example.ui.theme.DzTextSecondary
import com.example.ui.theme.DzThirstCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.RajdhaniFamily

@Composable
fun GameHudScreen(
    hud: GameHudState,
    sim: GameSimulation,
    showPerfMonitor: Boolean = true,
    onOpenOverlay: (ActiveOverlay) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Right-side multi-touch camera look zone using dedicated PointerId (never steals joystick/fire touches)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        var lookPointerId: PointerId? = null
                        while (true) {
                            val event = awaitPointerEvent()
                            if (lookPointerId == null) {
                                val start = event.changes.firstOrNull {
                                    it.pressed && !it.previousPressed && !it.isConsumed && it.position.x > size.width * 0.30f
                                }
                                if (start != null) {
                                    lookPointerId = start.id
                                    start.consume()
                                }
                            } else {
                                val tracked = event.changes.firstOrNull { it.id == lookPointerId }
                                if (tracked == null || !tracked.pressed) {
                                    lookPointerId = null
                                } else {
                                    val delta = tracked.positionChange()
                                    if (delta != Offset.Zero) {
                                        tracked.consume()
                                        sim.applyCameraDrag(delta.x, delta.y)
                                    }
                                }
                            }
                        }
                    }
                }
        )

        // Screen-edge crimson damage flash vignette
        if (hud.damageFlashAlpha > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, DzCrimson.copy(alpha = hud.damageFlashAlpha * 0.58f))
                        )
                    )
            )
        }

        // Center Crosshair + Hitmarker
        if (!hud.inVehicle) {
            Canvas(modifier = Modifier.size(48.dp).align(Alignment.Center)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val gap = if (hud.isAiming) 5f else 11f
                val len = if (hud.isAiming) 8f else 10f
                val col = if (hud.isAiming) DzHazardAmber else Color(0xCCFFFFFF)
                drawLine(col, Offset(c.x - gap - len, c.y), Offset(c.x - gap, c.y), 2.2f)
                drawLine(col, Offset(c.x + gap, c.y), Offset(c.x + gap + len, c.y), 2.2f)
                drawLine(col, Offset(c.x, c.y - gap - len), Offset(c.x, c.y - gap), 2.2f)
                drawLine(col, Offset(c.x, c.y + gap), Offset(c.x, c.y + gap + len), 2.2f)
                drawCircle(col, radius = 2.2f, center = c)

                if (hud.hitMarkerAlpha > 0.04f) {
                    val hmCol = (if (hud.hitMarkerCrit) DzHazardAmber else Color.White).copy(alpha = hud.hitMarkerAlpha)
                    val s = 6f; val e = 15f
                    drawLine(hmCol, Offset(c.x - e, c.y - e), Offset(c.x - s, c.y - s), 3f)
                    drawLine(hmCol, Offset(c.x + e, c.y - e), Offset(c.x + s, c.y - s), 3f)
                    drawLine(hmCol, Offset(c.x - e, c.y + e), Offset(c.x - s, c.y + s), 3f)
                    drawLine(hmCol, Offset(c.x + e, c.y + e), Offset(c.x + s, c.y + s), 3f)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // ─── TOP HUD ROW ───
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Top-Left: Vitals & Survival Bars + Region/Clock
                Surface(
                    color = DzGlassHud,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, DzSteelBorder.copy(alpha = 0.65f))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp).width(166.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(hud.regionName, fontFamily = OswaldFamily, fontSize = 11.sp, color = DzTextPrimary, maxLines = 1)
                        }
                        val hour = hud.timeOfDayHours.toInt().toString().padStart(2, '0')
                        val min = ((hud.timeOfDayHours % 1f) * 60f).toInt().toString().padStart(2, '0')
                        Text("D${hud.dayNumber} $hour:$min • ${hud.weather.label} • ${hud.fps}FPS", fontFamily = JetBrainsMonoFamily, fontSize = 8.sp, color = DzHazardAmber)
                        Spacer(Modifier.height(4.dp))
                        MiniBar(if (hud.inVehicle) hud.vehicleHull / hud.vehicleMaxHull else hud.health / hud.maxHealth, if (hud.inVehicle) DzThirstCyan else if (hud.health < 30f) DzCrimson else DzHealthGreen, 6.dp)
                        Spacer(Modifier.height(3.dp))
                        MiniBar(if (hud.inVehicle) hud.vehicleFuel / 100f else hud.stamina / 100f, if (hud.inVehicle) DzHazardAmber else DzStaminaGold, 3.5.dp)
                        Spacer(Modifier.height(3.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                            MiniBar(hud.hunger / 100f, DzHungerOrange, 2.5.dp, Modifier.weight(1f))
                            MiniBar(hud.thirst / 100f, DzThirstCyan, 2.5.dp, Modifier.weight(1f))
                        }
                        if (showPerfMonitor) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${"%.1f".format(hud.frameTimeMs)}ms • DC:${hud.drawCalls} • ZMB:${hud.activeZombies} • ${hud.memoryUsedMb}MB",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 7.5.sp,
                                color = DzTextSecondary
                            )
                        }
                    }
                }

                // Top-Center: Mission Objective / Horde Alert / Boss Bar
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(260.dp)) {
                    Surface(
                        color = DzGlassHud,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, if (hud.hordeActive) DzCrimson else DzSteelBorder.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (hud.hordeActive) "HORDE ALERT • ${hud.hordeRemaining} LEFT"
                                else "CH.${hud.chapterIndex + 1}: ${hud.objectiveText.uppercase()}",
                                fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold,
                                fontSize = 11.sp, color = if (hud.hordeActive) DzCrimson else DzTextPrimary, maxLines = 1
                            )
                            Text(
                                "${hud.objectiveProgress}/${hud.objectiveTarget}  •  ${hud.distanceToObjective}m  •  KILLS: ${hud.kills}",
                                fontFamily = JetBrainsMonoFamily, fontSize = 8.sp, color = DzHazardAmber
                            )
                        }
                    }

                    if (hud.bossHpFraction > 0.001f) {
                        Spacer(Modifier.height(4.dp))
                        Text(hud.bossName, fontFamily = OswaldFamily, fontSize = 11.sp, color = DzCrimson, letterSpacing = 1.5.sp)
                        LinearProgressIndicator(
                            progress = { hud.bossHpFraction },
                            color = DzCrimson,
                            trackColor = Color(0x88201010),
                            modifier = Modifier.fillMaxWidth().height(7.dp)
                        )
                    }

                    hud.activeBanner?.let { b ->
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            color = Color(0xCC1A1208),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, DzHazardAmber)
                        ) {
                            Text(
                                b,
                                fontFamily = OswaldFamily, fontSize = 13.sp,
                                color = DzHazardAmber, letterSpacing = 1.4.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Top-Right: Tactical Minimap + Pause/Flashlight
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TacticalActionButton(Icons.Default.Pause, "Pause", buttonSize = 48.dp, tag = "pause_button") {
                            onOpenOverlay(ActiveOverlay.PAUSE)
                        }
                        TacticalActionButton(
                            Icons.Default.FlashlightOn, "Flashlight",
                            active = hud.flashlightOn, accent = DzHazardAmber,
                            buttonSize = 48.dp, tag = "flashlight_button"
                        ) { sim.toggleFlashlight() }
                    }
                    MinimapCanvas(hud = hud, size = 82.dp) {
                        onOpenOverlay(ActiveOverlay.MAP)
                    }
                }
            }

            // ─── BOTTOM HUD ROW (Joystick | Prompts/Dock | Combat Cluster) ───
            Box(modifier = Modifier.fillMaxWidth()) {
                // Bottom-Left: Sprint Badge + Virtual Movement Joystick
                Column(modifier = Modifier.align(Alignment.BottomStart), horizontalAlignment = Alignment.CenterHorizontally) {
                    TacticalActionButton(
                        Icons.Default.DirectionsRun, "Sprint",
                        active = hud.isSprinting, accent = DzBioGreen,
                        buttonSize = 48.dp, tag = "sprint_button"
                    ) { sim.toggleSprint() }
                    Spacer(Modifier.height(4.dp))
                    VirtualJoystick(size = 114.dp) { x, y ->
                        sim.inputMoveX = x
                        sim.inputMoveY = y
                    }
                }

                // Bottom-Center: Radio subtitle + Enter Vehicle prompt + Weapon/Ammo Dock
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    hud.radioMessage?.let { rm ->
                        Surface(
                            color = Color(0xBB0A0F12),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, if (rm.urgent) DzCrimson else DzSteelBorder)
                        ) {
                            Text(
                                "${rm.speaker}: ${rm.text}",
                                fontFamily = RajdhaniFamily, fontSize = 11.sp,
                                color = DzTextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (hud.nearVehiclePrompt != null || hud.inVehicle) {
                        Button(
                            onClick = { sim.interactVehicle() },
                            colors = ButtonDefaults.buttonColors(containerColor = DzThirstCyan, contentColor = DzObsidian),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.height(44.dp).testTag("vehicle_interact_button")
                        ) {
                            Icon(Icons.Default.DirectionsCar, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (hud.inVehicle) "EXIT ${hud.vehicleName} (${hud.vehicleSpeedKmh} KM/H)"
                                else "DRIVE ${hud.nearVehiclePrompt}",
                                fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp
                            )
                        }
                    }

                    // Bottom tactical dock (Ammo / Quick Med / Backpack / Map)
                    Surface(
                        color = DzGlassHud,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DzSteelBorder.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .clickable { sim.cycleWeapon() }
                                    .padding(horizontal = 4.dp)
                                    .testTag("weapon_readout")
                            ) {
                                Text(
                                    "${hud.currentWeaponName} ★${hud.weaponUpgradeLevel}",
                                    fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp, color = DzHazardAmber
                                )
                                Text(
                                    if (hud.isReloading) "RELOADING..." else "${hud.magAmmo} / ${hud.reserveAmmo}",
                                    fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp, color = DzTextPrimary
                                )
                            }
                            TacticalActionButton(Icons.Default.LocalHospital, "Heal", active = hud.health < 55f, accent = DzBioGreen, buttonSize = 48.dp, tag = "medkit_button") {
                                sim.useMedkit()
                            }
                            TacticalActionButton(Icons.Default.Backpack, "Inventory & Craft", buttonSize = 48.dp, tag = "inventory_button") {
                                onOpenOverlay(ActiveOverlay.INVENTORY)
                            }
                            TacticalActionButton(Icons.Default.Map, "World Map", buttonSize = 48.dp, tag = "map_button") {
                                onOpenOverlay(ActiveOverlay.MAP)
                            }
                        }
                    }
                }

                // Bottom-Right: Ergonomic Action Cluster (Fire, Aim, Reload, Jump/Slide, Crouch, Melee, Frag, Swap)
                if (!hud.inVehicle) {
                    Row(
                        modifier = Modifier.align(Alignment.BottomEnd),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TacticalActionButton(Icons.Default.SwapHoriz, "Switch Weapon", buttonSize = 48.dp, tag = "swap_button") { sim.cycleWeapon() }
                            TacticalActionButton(Icons.Default.Whatshot, "Grenade", accent = DzCrimson, buttonSize = 48.dp, tag = "grenade_button") { sim.throwQuickGrenade() }
                            TacticalActionButton(Icons.Default.SportsMma, "Melee", buttonSize = 48.dp, tag = "melee_button") { sim.triggerQuickMelee() }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TacticalActionButton(Icons.Default.GpsFixed, "Aim", active = hud.isAiming, accent = DzHazardAmber, buttonSize = 48.dp, tag = "aim_button") { sim.toggleAim() }
                                TacticalActionButton(Icons.Default.Refresh, "Reload", buttonSize = 48.dp, tag = "reload_button") { sim.startReload() }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TacticalActionButton(Icons.Default.KeyboardArrowUp, "Jump/Slide", buttonSize = 48.dp, tag = "jump_button") { sim.jumpOrSlide() }
                                    TacticalActionButton(Icons.Default.KeyboardArrowDown, "Crouch", active = hud.isCrouching, accent = DzHazardAmber, buttonSize = 48.dp, tag = "crouch_button") { sim.toggleCrouch() }
                                }
                                HoldFireButton(
                                    size = 76.dp,
                                    label = "FIRE",
                                    accent = DzCrimson
                                ) { firing -> sim.inputFiring = firing }
                            }
                        }
                    }
                } else {
                    // Vehicle drive throttle assist indicator bottom-right
                    Surface(
                        color = DzGlassHud,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, DzThirstCyan),
                        modifier = Modifier.align(Alignment.BottomEnd)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${hud.vehicleSpeedKmh}", fontFamily = OswaldFamily, fontSize = 30.sp, color = DzTextPrimary)
                            Text("KM/H", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = DzThirstCyan)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniBar(fraction: Float, color: Color, height: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier.fillMaxWidth()) {
    Box(
        modifier = modifier
            .height(height)
            .background(Color(0x661C242A), RoundedCornerShape(2.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(height)
                .background(color, RoundedCornerShape(2.dp))
        )
    }
}

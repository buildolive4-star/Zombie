package com.example.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.data.GameHudState
import com.example.game.data.GameSettings
import com.example.game.data.GraphicsPreset
import com.example.game.data.StoryCatalog
import com.example.game.data.WeaponCatalog
import com.example.game.data.WorldRegions
import com.example.ui.theme.DzBioGreen
import com.example.ui.theme.DzCharcoal
import com.example.ui.theme.DzCrimson
import com.example.ui.theme.DzFogScrim
import com.example.ui.theme.DzHazardAmber
import com.example.ui.theme.DzObsidian
import com.example.ui.theme.DzSlateElevated
import com.example.ui.theme.DzSlatePanel
import com.example.ui.theme.DzSteelBorder
import com.example.ui.theme.DzTextPrimary
import com.example.ui.theme.DzTextSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OswaldFamily
import com.example.ui.theme.RajdhaniFamily

@Composable
fun ChapterBriefingOverlay(chapterIndex: Int, onDeploy: () -> Unit) {
    val ch = StoryCatalog.chapters.getOrElse(chapterIndex) { StoryCatalog.chapters.first() }
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_chapter_briefing) else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6080B0D)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = DzCharcoal,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, DzHazardAmber.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(0.84f).height(300.dp)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(0.46f).fillMaxHeight()) {
                    AsyncImage(
                        model = R.drawable.img_chapter_briefing,
                        contentDescription = "Quarantine hospital briefing",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier.fillMaxSize().background(
                            Brush.horizontalGradient(listOf(Color.Transparent, DzCharcoal))
                        )
                    )
                }
                Column(
                    modifier = Modifier.weight(0.54f).fillMaxHeight().padding(22.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            "CHAPTER 0${ch.number} // ${ch.speaker}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = DzHazardAmber,
                            letterSpacing = 1.4.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            ch.title,
                            fontFamily = OswaldFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp,
                            color = DzTextPrimary,
                            letterSpacing = 2.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            ch.briefing,
                            fontFamily = RajdhaniFamily,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            color = DzTextSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = DzHazardAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "OBJECTIVE: ${ch.objectiveText.uppercase()}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = DzTextPrimary
                            )
                        }
                    }
                    Button(
                        onClick = onDeploy,
                        colors = ButtonDefaults.buttonColors(containerColor = DzHazardAmber, contentColor = DzObsidian),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("deploy_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("DEPLOY TO DEAD ZONE", fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun WorldMapOverlay(
    hud: GameHudState,
    onFastTravel: (String) -> Unit,
    onClose: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(DzFogScrim), contentAlignment = Alignment.Center) {
        Surface(
            color = DzCharcoal,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, DzSteelBorder),
            modifier = Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.86f)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                OverlayHeader("TACTICAL SECTOR MAP — 10 REGIONS", onClose)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Finite World Radar Map Canvas
                    Box(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                            .background(Color(0xFF0C1216), RoundedCornerShape(6.dp))
                            .border(1.dp, DzSteelBorder, RoundedCornerShape(6.dp))
                            .padding(10.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width; val h = size.height
                            val scale = (minOf(w, h) / (WorldRegions.WORLD_HALF_SIZE * 2.08f))
                            val cx = w / 2f; val cy = h / 2f

                            // Road network lines
                            drawLine(Color(0xFF333B42), Offset(cx - 160 * scale, cy), Offset(cx + 195 * scale, cy), 4f)
                            drawLine(Color(0xFF333B42), Offset(cx, cy - 248 * scale), Offset(cx, cy + 190 * scale), 4f)
                            drawLine(Color(0xFF333B42), Offset(cx - 135 * scale, cy - 135 * scale), Offset(cx + 165 * scale, cy - 135 * scale), 3f)
                            drawLine(Color(0xFF333B42), Offset(cx + 107 * scale, cy - 165 * scale), Offset(cx + 107 * scale, cy + 145 * scale), 3f)

                            // Region zones
                            for (r in WorldRegions.regions) {
                                val rx = cx + r.centerX * scale
                                val rz = cy + r.centerZ * scale
                                val rad = r.radius * scale * 0.65f
                                val rc = Color(r.mapColorHex)
                                drawCircle(rc.copy(alpha = 0.22f), radius = rad, center = Offset(rx, rz))
                                drawCircle(rc.copy(alpha = 0.7f), radius = 4.5f, center = Offset(rx, rz))
                            }

                            // Objective marker
                            drawCircle(DzHazardAmber, radius = 8f, center = Offset(cx + hud.objectiveX * scale, cy + hud.objectiveZ * scale))
                            // Player marker
                            drawCircle(DzTextPrimary, radius = 6f, center = Offset(cx + hud.playerX * scale, cy + hud.playerZ * scale))
                        }
                        Text(
                            "WHITE: YOU  •  AMBER: OBJECTIVE",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 8.sp,
                            color = DzTextSecondary,
                            modifier = Modifier.align(Alignment.BottomStart)
                        )
                    }

                    // Fast travel sector list
                    LazyColumn(
                        modifier = Modifier.weight(0.45f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(WorldRegions.regions) { r ->
                            Surface(
                                color = DzSlatePanel,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, if (hud.regionName == r.name) DzHazardAmber else DzSteelBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onFastTravel(r.id) }
                                    .testTag("region_${r.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(r.mapColorHex), modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(r.name, fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = DzTextPrimary)
                                        Text(r.description, fontFamily = RajdhaniFamily, fontSize = 11.sp, color = DzTextSecondary, maxLines = 1)
                                    }
                                    Text(
                                        r.dangerLevel,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 9.sp,
                                        color = if (r.dangerLevel == "EXTREME") DzCrimson else DzHazardAmber
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InventoryArmoryOverlay(
    hud: GameHudState,
    onEquipWeapon: (String) -> Unit,
    onUpgradeWeapon: (String) -> Unit,
    onUnlockWeapon: (String, Int) -> Unit,
    onCraft: (String) -> Unit,
    onUseMedkit: () -> Unit,
    onUseRation: () -> Unit,
    onUseWater: () -> Unit,
    onClose: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    Box(modifier = Modifier.fillMaxSize().background(DzFogScrim), contentAlignment = Alignment.Center) {
        Surface(
            color = DzCharcoal,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, DzSteelBorder),
            modifier = Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.86f)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                OverlayHeader("ARMORY & SURVIVAL GEAR  •  SCRAP: ${hud.scrap}", onClose)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TabPill("WEAPONS (${hud.unlockedWeaponIds.size}/${WeaponCatalog.all.size})", tab == 0, "tab_weapons") { tab = 0 }
                    TabPill("CRAFT & WORKBENCH", tab == 1, "tab_craft") { tab = 1 }
                    TabPill("SUPPLIES", tab == 2, "tab_supplies") { tab = 2 }
                }
                Spacer(Modifier.height(8.dp))

                when (tab) {
                    0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        items(WeaponCatalog.all) { w ->
                            val unlocked = w.id in hud.unlockedWeaponIds
                            val equipped = hud.currentWeaponId == w.id
                            val lvl = hud.weaponUpgradeLevels[w.id] ?: 1
                            val upgradeCost = lvl * 35
                            val unlockCost = 45 + (w.damage * 0.4f).toInt()
                            Surface(
                                color = if (equipped) DzSlateElevated else DzSlatePanel,
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, if (equipped) DzHazardAmber else DzSteelBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${w.name}  [LVL $lvl]",
                                            fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp, color = if (unlocked) DzTextPrimary else DzTextSecondary
                                        )
                                        Text(
                                            "${w.category.label} • DMG ${WeaponCatalog.upgradedDamage(w, lvl).toInt()} • ${w.description}",
                                            fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = DzTextSecondary
                                        )
                                    }
                                    if (unlocked) {
                                        if (lvl < 3) {
                                            OutlinedButton(
                                                onClick = { onUpgradeWeapon(w.id) },
                                                enabled = hud.scrap >= upgradeCost,
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier.height(40.dp)
                                            ) {
                                                Icon(Icons.Default.Build, null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("UPG $upgradeCost", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp)
                                            }
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        Button(
                                            onClick = { onEquipWeapon(w.id) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (equipped) DzBioGreen else DzHazardAmber,
                                                contentColor = DzObsidian
                                            ),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.height(40.dp)
                                        ) {
                                            Text(if (equipped) "EQUIPPED" else "EQUIP", fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }
                                    } else {
                                        Button(
                                            onClick = { onUnlockWeapon(w.id, unlockCost) },
                                            enabled = hud.scrap >= unlockCost,
                                            colors = ButtonDefaults.buttonColors(containerColor = DzSlateElevated, contentColor = DzHazardAmber),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.height(40.dp)
                                        ) {
                                            Text("CRAFT $unlockCost", fontFamily = JetBrainsMonoFamily, fontSize = 9.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        CraftRow("MEDKIT (+55 HP)", "20 SCRAP", hud.scrap >= 20) { onCraft("medkit") }
                        CraftRow("AMMO PACK (ALL GUNS)", "15 SCRAP", hud.scrap >= 15) { onCraft("ammo") }
                        CraftRow("2× FRAG GRENADES", "25 SCRAP", hud.scrap >= 25) { onCraft("grenade") }
                        CraftRow("VEHICLE FUEL CAN", "18 SCRAP", hud.scrap >= 18) { onCraft("fuel") }
                    }
                    2 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        CraftRow("MEDKITS OWNED: ${hud.medkits}", "USE (+55 HP)", hud.medkits > 0, onUseMedkit)
                        CraftRow("RATIONS OWNED: ${hud.rations}", "EAT (+55 HUNGER)", hud.rations > 0, onUseRation)
                        CraftRow("WATER OWNED: ${hud.waterBottles}", "DRINK (+60 THIRST)", hud.waterBottles > 0, onUseWater)
                        Surface(
                            color = DzSlatePanel,
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        ) {
                            Text(
                                "SIDE MISSION: ${hud.sideMissionText ?: "Explore sectors"}  •  FUEL CANS: ${hud.fuelCans}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = DzHazardAmber,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CraftRow(title: String, costLabel: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        color = DzSlatePanel,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, DzSteelBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = DzTextPrimary, modifier = Modifier.weight(1f))
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DzHazardAmber, contentColor = DzObsidian),
                modifier = Modifier.height(44.dp)
            ) {
                Text(costLabel, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun SettingsOverlay(
    settings: GameSettings,
    onUpdatePreset: (GraphicsPreset) -> Unit,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onClose: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(DzFogScrim), contentAlignment = Alignment.Center) {
        Surface(
            color = DzCharcoal,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, DzSteelBorder),
            modifier = Modifier.fillMaxWidth(0.76f).fillMaxHeight(0.84f)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                OverlayHeader("SETTINGS — GRAPHICS / CONTROLS / AUDIO", onClose)
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Text("GRAPHICS PRESET (DRAW DISTANCE / HORDE / RAIN)", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = DzHazardAmber)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GraphicsPreset.entries.forEach { preset ->
                                TabPill(preset.label, settings.graphicsPreset == preset, "gfx_${preset.name}") {
                                    onUpdatePreset(preset)
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            "CAMERA SENSITIVITY: ${"%.2f".format(settings.cameraSensitivity)}x",
                            fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = DzTextPrimary
                        )
                        Slider(
                            value = settings.cameraSensitivity,
                            onValueChange = { v -> onUpdateSettings { it.copy(cameraSensitivity = v) } },
                            valueRange = 0.4f..2.2f,
                            colors = SliderDefaults.colors(thumbColor = DzHazardAmber, activeTrackColor = DzHazardAmber)
                        )
                    }
                    item {
                        ToggleRow("SOUND EFFECTS (GUNS, ZOMBIES, BLASTS)", settings.sfxEnabled) { v ->
                            onUpdateSettings { it.copy(sfxEnabled = v) }
                        }
                    }
                    item {
                        ToggleRow("WEATHER AMBIENCE & THUNDER", settings.ambienceEnabled) { v ->
                            onUpdateSettings { it.copy(ambienceEnabled = v) }
                        }
                    }
                    item {
                        ToggleRow("MOBILE AUTO-FIRE ASSIST", settings.autoFireAssist) { v ->
                            onUpdateSettings { it.copy(autoFireAssist = v) }
                        }
                    }
                    item {
                        ToggleRow("INVERT LOOK Y-AXIS", settings.invertY) { v ->
                            onUpdateSettings { it.copy(invertY = v) }
                        }
                    }
                    item {
                        ToggleRow("PERFORMANCE MONITOR (FPS / MS / RAM)", settings.showPerfMonitor) { v ->
                            onUpdateSettings { it.copy(showPerfMonitor = v) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Surface(color = DzSlatePanel, shape = RoundedCornerShape(4.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = DzTextPrimary, modifier = Modifier.weight(1f))
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(checkedTrackColor = DzHazardAmber, checkedThumbColor = DzObsidian)
            )
        }
    }
}

@Composable
fun PauseOverlay(
    hud: GameHudState,
    onResume: () -> Unit,
    onOpenSettings: () -> Unit,
    onSave: () -> Unit,
    onTriggerHorde: () -> Unit,
    onMainMenu: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(DzFogScrim), contentAlignment = Alignment.Center) {
        Surface(
            color = DzCharcoal,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, DzSteelBorder),
            modifier = Modifier.width(340.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("PAUSED", fontFamily = OswaldFamily, fontSize = 30.sp, color = DzTextPrimary, letterSpacing = 3.sp)
                Text(
                    "CH.${hud.chapterIndex + 1} • KILLS: ${hud.kills} • HEADSHOTS: ${hud.headshots}",
                    fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = DzHazardAmber
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = DzHazardAmber, contentColor = DzObsidian),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_button")
                ) { Text("RESUME", fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onOpenSettings, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(4.dp)) {
                        Text("SETTINGS", fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = onSave, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(4.dp)) {
                        Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("SAVE", fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                OutlinedButton(
                    onClick = onTriggerHorde,
                    border = BorderStroke(1.dp, DzCrimson),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DzCrimson),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(4.dp)
                ) { Text("SPAWN HORDE EVENT (20+)", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp) }
                OutlinedButton(onClick = onMainMenu, modifier = Modifier.fillMaxWidth().height(46.dp), shape = RoundedCornerShape(4.dp)) {
                    Text("EXIT TO MENU", fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = DzTextSecondary)
                }
            }
        }
    }
}

@Composable
fun EndingChoiceOverlay(onChoose: (Boolean) -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0xEE080B0D)), contentAlignment = Alignment.Center) {
        Surface(
            color = DzCharcoal,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, DzHazardAmber),
            modifier = Modifier.width(460.dp)
        ) {
            Column(modifier = Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("FINAL DECISION", fontFamily = OswaldFamily, fontSize = 28.sp, color = DzHazardAmber, letterSpacing = 2.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Patient Zero has fallen. Choose the fate of the Dead Zone:",
                    fontFamily = RajdhaniFamily, fontSize = 14.sp, color = DzTextSecondary
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onChoose(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = DzBioGreen, contentColor = DzObsidian),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("BROADCAST CURE", fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    Button(
                        onClick = { onChoose(false) },
                        colors = ButtonDefaults.buttonColors(containerColor = DzCrimson, contentColor = DzTextPrimary),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("BURN THE ZONE", fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                }
            }
        }
    }
}

@Composable
fun EndRunScreen(
    isVictory: Boolean,
    hud: GameHudState,
    onRestart: () -> Unit,
    onMenu: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0xEB070A0C)), contentAlignment = Alignment.Center) {
        Surface(
            color = DzCharcoal,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.5.dp, if (isVictory) DzHazardAmber else DzCrimson),
            modifier = Modifier.width(420.dp)
        ) {
            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (isVictory) (hud.endingTitle ?: "SURVIVED") else "YOU DIED",
                    fontFamily = OswaldFamily,
                    fontSize = 36.sp,
                    color = if (isVictory) DzHazardAmber else DzCrimson,
                    letterSpacing = 3.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (isVictory) (hud.endingSummary ?: "The outbreak has ended.") else "The Dead Zone claimed another survivor.",
                    fontFamily = RajdhaniFamily, fontSize = 14.sp, color = DzTextSecondary
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    EndStat("${hud.kills}", "KILLS")
                    EndStat("${hud.headshots}", "HEADSHOTS")
                    EndStat("DAY ${hud.dayNumber}", "SURVIVED")
                    EndStat("${hud.score}", "SCORE")
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onRestart,
                        colors = ButtonDefaults.buttonColors(containerColor = DzHazardAmber, contentColor = DzObsidian),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("NEW RUN", fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = onMenu, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(4.dp)) {
                        Text("MAIN MENU", fontFamily = RajdhaniFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun EndStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontFamily = OswaldFamily, fontSize = 18.sp, color = DzTextPrimary, fontWeight = FontWeight.Bold)
        Text(label, fontFamily = JetBrainsMonoFamily, fontSize = 8.sp, color = DzTextSecondary)
    }
}

@Composable
private fun OverlayHeader(title: String, onClose: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontFamily = OswaldFamily, fontSize = 18.sp, color = DzTextPrimary, letterSpacing = 1.5.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onClose, modifier = Modifier.testTag("overlay_close_button")) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = DzTextPrimary)
        }
    }
}

@Composable
private fun TabPill(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Surface(
        color = if (selected) DzHazardAmber else DzSlatePanel,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, if (selected) DzHazardAmber else DzSteelBorder),
        modifier = Modifier
            .height(38.dp)
            .clickable { onClick() }
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                label,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = if (selected) DzObsidian else DzTextPrimary
            )
        }
    }
}

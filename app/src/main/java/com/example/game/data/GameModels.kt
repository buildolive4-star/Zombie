package com.example.game.data

enum class GraphicsPreset(
    val label: String,
    val drawDistance: Float,
    val fogDensity: Float,
    val maxActiveZombies: Int,
    val rainParticles: Int,
    val enableDynamicLights: Boolean
) {
    LOW("LOW", 145f, 0.0068f, 18, 80, false),
    MEDIUM("MEDIUM", 210f, 0.0046f, 28, 180, true),
    HIGH("HIGH", 270f, 0.0034f, 40, 320, true),
    ULTRA("ULTRA", 340f, 0.0024f, 56, 480, true)
}

enum class WeatherType(val label: String) {
    CLEAR("OVERCAST"),
    CLOUDY("CLOUDY"),
    FOG("DENSE FOG"),
    RAIN("RAIN"),
    STORM("THUNDERSTORM")
}

enum class WeaponCategory(val label: String) {
    PISTOL("PISTOLS"),
    ASSAULT("ASSAULT"),
    HEAVY("HEAVY"),
    SPECIAL("SPECIAL"),
    MELEE("MELEE")
}

enum class WeaponMeshStyle {
    PISTOL, REVOLVER, RIFLE, SHOTGUN, SNIPER, LMG, CROSSBOW, FLAMETHROWER, KNIFE, AXE, BAT, PIPE, GRENADE
}

data class WeaponSpec(
    val id: String,
    val name: String,
    val shortName: String,
    val category: WeaponCategory,
    val meshStyle: WeaponMeshStyle,
    val damage: Float,
    val fireRateRpm: Float,
    val magSize: Int,
    val reloadSeconds: Float,
    val recoilPitch: Float,
    val recoilSpread: Float,
    val range: Float,
    val pellets: Int = 1,
    val hearingRadius: Float = 55f,
    val isAutomatic: Boolean = false,
    val isMelee: Boolean = false,
    val isExplosive: Boolean = false,
    val isFlame: Boolean = false,
    val tracerColor: Int = 0xFFFFD166.toInt(),
    val bodyColor: Long = 0xFF323940L,
    val startingReserve: Int = 60,
    val description: String = ""
)

enum class ZombieType(
    val displayName: String,
    val baseHp: Float,
    val speed: Float,
    val damage: Float,
    val scale: Float,
    val bodyColorHex: Long,
    val accentColorHex: Long,
    val xpValue: Int,
    val isBoss: Boolean = false
) {
    WALKER("WALKER", 80f, 3.3f, 10f, 1.0f, 0xFF4B5C4E, 0xFF702424, 15),
    RUNNER("RUNNER", 58f, 6.4f, 9f, 0.94f, 0xFF5D4641, 0xFFD93025, 25),
    TANK("TANK", 280f, 2.5f, 24f, 1.48f, 0xFF3C443D, 0xFF8B2E2E, 60),
    CRAWLER("CRAWLER", 48f, 4.5f, 8f, 0.62f, 0xFF4E5245, 0xFF9E3A3A, 20),
    SCREAMER("SCREAMER", 72f, 3.8f, 7f, 0.98f, 0xFF5F5B48, 0xFFF59E0B, 40),
    ARMORED("ARMORED", 190f, 3.0f, 15f, 1.08f, 0xFF2E3842, 0xFF607080, 50),
    EXPLOSIVE("VOLATILE", 66f, 4.2f, 36f, 1.06f, 0xFF4C332C, 0xFFFB923C, 45),
    MUTANT("MUTANT", 230f, 5.1f, 20f, 1.28f, 0xFF413549, 0xFFC026D3, 75),
    BOSS("PATIENT ZERO", 1450f, 4.6f, 32f, 2.15f, 0xFF2B2026, 0xFFEF4444, 500, isBoss = true)
}

enum class VehicleType(
    val displayName: String,
    val maxSpeed: Float,
    val acceleration: Float,
    val turnRate: Float,
    val maxHull: Float,
    val length: Float,
    val width: Float,
    val height: Float,
    val bodyColorHex: Long
) {
    SPORTS("V8 COUPE", 34f, 22f, 2.2f, 150f, 4.4f, 2.0f, 1.32f, 0xFFB91C1C),
    SUV("TACTICAL SUV", 26f, 16f, 1.75f, 260f, 4.8f, 2.15f, 1.85f, 0xFF334155),
    PICKUP("RANGER PICKUP", 25f, 15f, 1.65f, 290f, 5.2f, 2.1f, 1.78f, 0xFF4B5548),
    MOTORCYCLE("SCRAMBLER", 36f, 27f, 2.75f, 100f, 2.3f, 0.85f, 1.2f, 0xFFD97706),
    MILITARY_JEEP("MILITARY JEEP", 27f, 18f, 1.85f, 340f, 4.5f, 2.1f, 1.82f, 0xFF46523C),
    ARMORED_APC("IRONCLAD APC", 21f, 13f, 1.35f, 650f, 6.2f, 2.7f, 2.35f, 0xFF3D4540),
    POLICE("INTERCEPTOR PD", 31f, 20f, 2.1f, 210f, 4.6f, 2.05f, 1.48f, 0xFF1F2937)
}

enum class LootType(val label: String, val colorHex: Long) {
    AMMO("AMMO CRATE", 0xFFF59E0B),
    MEDKIT("MEDKIT", 0xFF22C55E),
    FOOD("RATION PACK", 0xFFFB923C),
    WATER("CLEAN WATER", 0xFF38BDF8),
    FUEL("FUEL CAN", 0xFFEF4444),
    SCRAP("SALVAGE SCRAP", 0xFF94A3B8),
    WEAPON_DROP("SUPPLY DROP", 0xFFFBBF24)
}

enum class ScreenMode {
    MENU,
    PLAYING,
    GAME_OVER,
    VICTORY
}

enum class ActiveOverlay {
    NONE,
    PAUSE,
    MAP,
    INVENTORY,
    SETTINGS,
    CHAPTER_BRIEFING,
    ENDING_CHOICE
}

data class GameSettings(
    val graphicsPreset: GraphicsPreset = GraphicsPreset.MEDIUM,
    val cameraSensitivity: Float = 1.0f,
    val invertY: Boolean = false,
    val sfxEnabled: Boolean = true,
    val ambienceEnabled: Boolean = true,
    val autoFireAssist: Boolean = true,
    val targetFps60: Boolean = true,
    val showPerfMonitor: Boolean = true
)

data class RadioMessage(
    val speaker: String,
    val text: String,
    val urgent: Boolean = false
)

data class MinimapEntity(
    val x: Float,
    val z: Float,
    val kind: Int // 0=zombie, 1=boss, 2=vehicle, 3=loot, 4=objective, 5=campfire, 6=supplyDrop
)

data class GameHudState(
    val isPlaying: Boolean = false,
    val health: Float = 100f,
    val maxHealth: Float = 100f,
    val stamina: Float = 100f,
    val hunger: Float = 100f,
    val thirst: Float = 100f,
    val flashlightOn: Boolean = false,
    val flashlightBattery: Float = 100f,
    val isAiming: Boolean = false,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val isSliding: Boolean = false,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val inVehicle: Boolean = false,
    val vehicleName: String = "",
    val vehicleSpeedKmh: Int = 0,
    val vehicleHull: Float = 100f,
    val vehicleMaxHull: Float = 100f,
    val vehicleFuel: Float = 100f,
    val nearVehiclePrompt: String? = null,
    val nearSafeHousePrompt: Boolean = false,
    val nearLootPrompt: String? = null,
    val currentWeaponId: String = "m9",
    val currentWeaponName: String = "M9 PISTOL",
    val magAmmo: Int = 15,
    val magSize: Int = 15,
    val reserveAmmo: Int = 90,
    val weaponUpgradeLevel: Int = 1,
    val unlockedWeaponIds: Set<String> = setOf("m9", "knife", "grenade", "m4", "shotgun"),
    val weaponAmmoReserve: Map<String, Int> = emptyMap(),
    val weaponUpgradeLevels: Map<String, Int> = emptyMap(),
    val medkits: Int = 2,
    val rations: Int = 2,
    val waterBottles: Int = 2,
    val fuelCans: Int = 1,
    val scrap: Int = 25,
    val grenadeCount: Int = 4,
    val regionName: String = "ST. MERCY HOSPITAL",
    val regionDangerLevel: String = "LOW",
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYawDeg: Float = 0f,
    val timeOfDayHours: Float = 16.5f,
    val dayNumber: Int = 1,
    val weather: WeatherType = WeatherType.RAIN,
    val chapterIndex: Int = 0,
    val chapterTitle: String = "CODE BLACK",
    val objectiveText: String = "Scavenge Hospital Courtyard",
    val objectiveProgress: Int = 0,
    val objectiveTarget: Int = 1,
    val objectiveX: Float = 0f,
    val objectiveZ: Float = 0f,
    val distanceToObjective: Int = 0,
    val kills: Int = 0,
    val headshots: Int = 0,
    val hordeActive: Boolean = false,
    val hordeRemaining: Int = 0,
    val bossHpFraction: Float = 0f,
    val bossName: String = "",
    val hitMarkerAlpha: Float = 0f,
    val hitMarkerCrit: Boolean = false,
    val damageFlashAlpha: Float = 0f,
    val activeBanner: String? = null,
    val radioMessage: RadioMessage? = null,
    val fps: Int = 60,
    val frameTimeMs: Float = 16.6f,
    val drawCalls: Int = 0,
    val activeZombies: Int = 0,
    val memoryUsedMb: Int = 0,
    val minimapEntities: List<MinimapEntity> = emptyList(),
    val sideMissionText: String? = null,
    val score: Int = 0,
    val endingTitle: String? = null,
    val endingSummary: String? = null
)

data class SaveSnapshot(
    val hasSave: Boolean = false,
    val chapterIndex: Int = 0,
    val dayNumber: Int = 1,
    val kills: Int = 0,
    val headshots: Int = 0,
    val score: Int = 0,
    val health: Float = 100f,
    val hunger: Float = 100f,
    val thirst: Float = 100f,
    val scrap: Int = 30,
    val medkits: Int = 2,
    val rations: Int = 2,
    val waterBottles: Int = 2,
    val fuelCans: Int = 1,
    val grenades: Int = 4,
    val unlockedWeapons: Set<String> = setOf("m9", "m4", "shotgun", "knife", "axe", "grenade"),
    val upgradeLevels: Map<String, Int> = emptyMap(),
    val playerX: Float = 0f,
    val playerZ: Float = 10f,
    val timeOfDayHours: Float = 16.5f
)

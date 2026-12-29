package com.example.game.data

object WeaponCatalog {
    val all: List<WeaponSpec> = listOf(
        // Pistols
        WeaponSpec(
            id = "m9", name = "M9 PISTOL", shortName = "M9",
            category = WeaponCategory.PISTOL, meshStyle = WeaponMeshStyle.PISTOL,
            damage = 28f, fireRateRpm = 320f, magSize = 15, reloadSeconds = 1.4f,
            recoilPitch = 0.018f, recoilSpread = 0.012f, range = 70f,
            hearingRadius = 52f, tracerColor = 0xFFFFD166.toInt(), bodyColor = 0xFF2B3238,
            startingReserve = 105, description = "Reliable semi-auto sidearm."
        ),
        WeaponSpec(
            id = "heavy44", name = "HEAVY .44", shortName = ".44 HVY",
            category = WeaponCategory.PISTOL, meshStyle = WeaponMeshStyle.PISTOL,
            damage = 62f, fireRateRpm = 165f, magSize = 8, reloadSeconds = 1.8f,
            recoilPitch = 0.042f, recoilSpread = 0.014f, range = 82f,
            hearingRadius = 72f, tracerColor = 0xFFFFB703.toInt(), bodyColor = 0xFF4A4F55,
            startingReserve = 48, description = "Armor-cracking magnum pistol."
        ),
        WeaponSpec(
            id = "revolver", name = "PYTHON .357", shortName = "PYTHON",
            category = WeaponCategory.PISTOL, meshStyle = WeaponMeshStyle.REVOLVER,
            damage = 74f, fireRateRpm = 130f, magSize = 6, reloadSeconds = 2.1f,
            recoilPitch = 0.052f, recoilSpread = 0.010f, range = 90f,
            hearingRadius = 78f, tracerColor = 0xFFFFE599.toInt(), bodyColor = 0xFF7B8086,
            startingReserve = 42, description = "Devastating headshot wheelgun."
        ),
        // Assault
        WeaponSpec(
            id = "m4", name = "M4 CARBINE", shortName = "M4A1",
            category = WeaponCategory.ASSAULT, meshStyle = WeaponMeshStyle.RIFLE,
            damage = 31f, fireRateRpm = 640f, magSize = 30, reloadSeconds = 1.9f,
            recoilPitch = 0.017f, recoilSpread = 0.018f, range = 105f,
            hearingRadius = 82f, isAutomatic = true, tracerColor = 0xFFFFD166.toInt(),
            bodyColor = 0xFF282E34, startingReserve = 180, description = "Balanced military assault rifle."
        ),
        WeaponSpec(
            id = "scar", name = "TACTICAL SCAR", shortName = "SCAR-H",
            category = WeaponCategory.ASSAULT, meshStyle = WeaponMeshStyle.RIFLE,
            damage = 42f, fireRateRpm = 520f, magSize = 24, reloadSeconds = 2.1f,
            recoilPitch = 0.022f, recoilSpread = 0.014f, range = 120f,
            hearingRadius = 88f, isAutomatic = true, tracerColor = 0xFFFBBF24.toInt(),
            bodyColor = 0xFF6B5B45, startingReserve = 144, description = "High-caliber precision carbine."
        ),
        WeaponSpec(
            id = "burst", name = "BURST M16", shortName = "M16",
            category = WeaponCategory.ASSAULT, meshStyle = WeaponMeshStyle.RIFLE,
            damage = 34f, fireRateRpm = 720f, magSize = 30, reloadSeconds = 1.85f,
            recoilPitch = 0.014f, recoilSpread = 0.011f, range = 115f,
            hearingRadius = 80f, isAutomatic = true, tracerColor = 0xFFFFDC7A.toInt(),
            bodyColor = 0xFF343B42, startingReserve = 150, description = "Tight-grouping tactical rifle."
        ),
        // Heavy
        WeaponSpec(
            id = "shotgun", name = "COMBAT SHOTGUN", shortName = "SHOTTY",
            category = WeaponCategory.HEAVY, meshStyle = WeaponMeshStyle.SHOTGUN,
            damage = 22f, fireRateRpm = 88f, magSize = 8, reloadSeconds = 2.4f,
            recoilPitch = 0.068f, recoilSpread = 0.068f, range = 36f, pellets = 7,
            hearingRadius = 96f, tracerColor = 0xFFFFA500.toInt(), bodyColor = 0xFF3A3532,
            startingReserve = 48, description = "7-pellet close-quarters shredder."
        ),
        WeaponSpec(
            id = "sniper", name = "BOLT SNIPER", shortName = "SNIPER",
            category = WeaponCategory.HEAVY, meshStyle = WeaponMeshStyle.SNIPER,
            damage = 165f, fireRateRpm = 48f, magSize = 5, reloadSeconds = 2.6f,
            recoilPitch = 0.075f, recoilSpread = 0.002f, range = 220f,
            hearingRadius = 120f, tracerColor = 0xFFE0F2FE.toInt(), bodyColor = 0xFF3A433D,
            startingReserve = 30, description = "Extreme range, lethal headshots."
        ),
        WeaponSpec(
            id = "lmg", name = "M249 LMG", shortName = "LMG",
            category = WeaponCategory.HEAVY, meshStyle = WeaponMeshStyle.LMG,
            damage = 30f, fireRateRpm = 780f, magSize = 75, reloadSeconds = 3.2f,
            recoilPitch = 0.024f, recoilSpread = 0.032f, range = 100f,
            hearingRadius = 110f, isAutomatic = true, tracerColor = 0xFFFDE047.toInt(),
            bodyColor = 0xFF2B3130, startingReserve = 225, description = "Belt-fed horde suppression."
        ),
        // Special
        WeaponSpec(
            id = "crossbow", name = "CROSSBOW", shortName = "XBOW",
            category = WeaponCategory.SPECIAL, meshStyle = WeaponMeshStyle.CROSSBOW,
            damage = 115f, fireRateRpm = 62f, magSize = 1, reloadSeconds = 1.35f,
            recoilPitch = 0.015f, recoilSpread = 0.004f, range = 95f,
            hearingRadius = 10f, tracerColor = 0xFF94A3B8.toInt(), bodyColor = 0xFF4F463D,
            startingReserve = 28, description = "Silent carbon-bolt hunter."
        ),
        WeaponSpec(
            id = "flamethrower", name = "FLAMETHROWER", shortName = "FLAMER",
            category = WeaponCategory.SPECIAL, meshStyle = WeaponMeshStyle.FLAMETHROWER,
            damage = 20f, fireRateRpm = 620f, magSize = 80, reloadSeconds = 2.8f,
            recoilPitch = 0.008f, recoilSpread = 0.085f, range = 16f, pellets = 3,
            hearingRadius = 48f, isAutomatic = true, isFlame = true,
            tracerColor = 0xFFFF6B00.toInt(), bodyColor = 0xFF92400E,
            startingReserve = 240, description = "Ignites tight zombie hordes."
        ),
        WeaponSpec(
            id = "grenade", name = "FRAG GRENADE", shortName = "FRAG",
            category = WeaponCategory.SPECIAL, meshStyle = WeaponMeshStyle.GRENADE,
            damage = 260f, fireRateRpm = 60f, magSize = 1, reloadSeconds = 1.0f,
            recoilPitch = 0.01f, recoilSpread = 0.0f, range = 42f,
            hearingRadius = 135f, isExplosive = true,
            tracerColor = 0xFFEF4444.toInt(), bodyColor = 0xFF43533C,
            startingReserve = 4, description = "High-blast anti-horde ordnance."
        ),
        // Melee
        WeaponSpec(
            id = "knife", name = "COMBAT KNIFE", shortName = "KNIFE",
            category = WeaponCategory.MELEE, meshStyle = WeaponMeshStyle.KNIFE,
            damage = 46f, fireRateRpm = 140f, magSize = 1, reloadSeconds = 0.1f,
            recoilPitch = 0.008f, recoilSpread = 0f, range = 3.2f,
            hearingRadius = 6f, isMelee = true, bodyColor = 0xFF64748B,
            startingReserve = 0, description = "Silent fast tactical blade."
        ),
        WeaponSpec(
            id = "axe", name = "FIRE AXE", shortName = "AXE",
            category = WeaponCategory.MELEE, meshStyle = WeaponMeshStyle.AXE,
            damage = 88f, fireRateRpm = 78f, magSize = 1, reloadSeconds = 0.1f,
            recoilPitch = 0.02f, recoilSpread = 0f, range = 3.6f,
            hearingRadius = 12f, isMelee = true, bodyColor = 0xFFB91C1C,
            startingReserve = 0, description = "Cleaves skulls and wooden barricades."
        ),
        WeaponSpec(
            id = "bat", name = "SPIKED BAT", shortName = "BAT",
            category = WeaponCategory.MELEE, meshStyle = WeaponMeshStyle.BAT,
            damage = 64f, fireRateRpm = 105f, magSize = 1, reloadSeconds = 0.1f,
            recoilPitch = 0.014f, recoilSpread = 0f, range = 3.5f,
            hearingRadius = 10f, isMelee = true, bodyColor = 0xFF8B5A2B,
            startingReserve = 0, description = "High knockback blunt weapon."
        ),
        WeaponSpec(
            id = "pipe", name = "STEEL PIPE", shortName = "PIPE",
            category = WeaponCategory.MELEE, meshStyle = WeaponMeshStyle.PIPE,
            damage = 58f, fireRateRpm = 112f, magSize = 1, reloadSeconds = 0.1f,
            recoilPitch = 0.012f, recoilSpread = 0f, range = 3.4f,
            hearingRadius = 14f, isMelee = true, bodyColor = 0xFF5A6570,
            startingReserve = 0, description = "Heavy salvaged conduit club."
        )
    )

    private val byId = all.associateBy { it.id }

    fun get(id: String): WeaponSpec = byId[id] ?: all.first()

    fun upgradedDamage(spec: WeaponSpec, level: Int): Float =
        spec.damage * (1f + (level.coerceIn(1, 3) - 1) * 0.28f)

    fun upgradedMag(spec: WeaponSpec, level: Int): Int =
        if (spec.isMelee || spec.isExplosive || spec.magSize <= 1) spec.magSize
        else (spec.magSize * (1f + (level.coerceIn(1, 3) - 1) * 0.25f)).toInt()
}

package com.example.game.engine

import com.example.game.audio.SoundEngine
import com.example.game.data.GameHudState
import com.example.game.data.GameSettings
import com.example.game.data.LootType
import com.example.game.data.MinimapEntity
import com.example.game.data.ObjectiveKind
import com.example.game.data.RadioMessage
import com.example.game.data.SaveSnapshot
import com.example.game.data.StoryCatalog
import com.example.game.data.VehicleType
import com.example.game.data.WeaponCatalog
import com.example.game.data.WeaponSpec
import com.example.game.data.WorldRegions
import com.example.game.data.WeatherType
import com.example.game.data.ZombieType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class ZombieEntity(
    val id: Int,
    val type: ZombieType,
    var x: Float,
    var z: Float,
    var yaw: Float,
    var hp: Float = type.baseHp,
    val maxHp: Float = type.baseHp,
    var alive: Boolean = true,
    var alertTimer: Float = 0f,
    var targetX: Float = x,
    var targetZ: Float = z,
    var attackCooldown: Float = 0f,
    var screamCooldown: Float = 4f,
    var hitFlash: Float = 0f,
    var animPhase: Float = Random.nextFloat() * 6.28f,
    var aiTimer: Float = Random.nextFloat() * 0.25f,
    var knockVx: Float = 0f,
    var knockVz: Float = 0f,
    var deathTimer: Float = 0f
)

class VehicleEntity(
    val id: Int,
    val type: VehicleType,
    var x: Float,
    var z: Float,
    var yaw: Float,
    var speed: Float = 0f,
    var steer: Float = 0f,
    var hull: Float = type.maxHull,
    val maxHull: Float = type.maxHull,
    var fuel: Float = 100f
)

class BarrelEntity(
    var x: Float,
    var z: Float,
    var alive: Boolean = true
)

class LootEntity(
    val id: Int,
    val type: LootType,
    val x: Float,
    val z: Float,
    var collected: Boolean = false,
    val isSupplyDrop: Boolean = false
)

class TracerLine(
    val x0: Float, val y0: Float, val z0: Float,
    val x1: Float, val y1: Float, val z1: Float,
    val colorInt: Int,
    var life: Float,
    val maxLife: Float
)

class ParticleDot(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    val r: Float, val g: Float, val b: Float,
    var life: Float,
    val maxLife: Float,
    val size: Float = 0.22f
)

class GrenadeProjectile(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var fuse: Float = 1.65f
)

class GameSimulation(
    private val soundEngine: SoundEngine
) {
    // Player transform & motion
    @Volatile var playerX = 0f
    @Volatile var playerY = 0f
    @Volatile var playerZ = 14f
    @Volatile var playerVx = 0f
    @Volatile var playerVy = 0f
    @Volatile var playerVz = 0f
    @Volatile var playerYaw = 0f // facing North (-Z) down ruined city boulevard
    @Volatile var camPitch = 0.14f
    @Volatile var camYaw = 0f
    @Volatile var moveSpeed = 0f
    @Volatile var walkCycle = 0f
    @Volatile var isGrounded = true
    private var physicsAccum = 0f
    private val camDragLock = Any()
    private var pendingYawDelta = 0f
    private var pendingPitchDelta = 0f
    @Volatile var isCrouching = false
    @Volatile var isSprinting = false
    @Volatile var isSliding = false
    private var slideTimer = 0f
    @Volatile var isAiming = false
    @Volatile var flashlightOn = false
    @Volatile var flashlightBattery = 100f
    @Volatile var meleeSwingTimer = 0f
    @Volatile var recoilKick = 0f
    @Volatile var screenShake = 0f

    // Player stats
    @Volatile var health = 100f
    val maxHealth = 100f
    @Volatile var stamina = 100f
    @Volatile var hunger = 100f
    @Volatile var thirst = 100f
    @Volatile var playerDead = false
    @Volatile var chapterCompletedEvent = false
    @Volatile var gameVictoryEvent = false

    // Inventory & Weapons
    @Volatile var currentWeaponId = "m4"
    val unlockedWeapons = LinkedHashSet<String>(setOf("m9", "m4", "shotgun", "knife", "axe", "grenade"))
    private val magAmmoMap = HashMap<String, Int>()
    private val reserveAmmoMap = HashMap<String, Int>()
    private val upgradeMap = HashMap<String, Int>()
    @Volatile var medkits = 2
    @Volatile var rations = 2
    @Volatile var waterBottles = 2
    @Volatile var fuelCans = 1
    @Volatile var scrap = 35
    @Volatile var grenadeCount = 4
    private var fireCooldown = 0f
    private var reloadTimer = 0f
    private var reloadTotal = 1f
    @Volatile var isReloading = false

    // World & Dynamic lighting
    var colliders: List<ColliderBox> = emptyList()
    var campfires: List<CampfirePos> = emptyList()
    val zombies = ArrayList<ZombieEntity>()
    val vehicles = ArrayList<VehicleEntity>()
    val barrels = ArrayList<BarrelEntity>()
    val lootItems = ArrayList<LootEntity>()
    val tracers = ArrayList<TracerLine>()
    val particles = ArrayList<ParticleDot>()
    val grenades = ArrayList<GrenadeProjectile>()

    @Volatile var activeVehicle: VehicleEntity? = null
    @Volatile var timeOfDayHours = 17.85f // dramatic golden-hour low sunlight start
    @Volatile var dayNumber = 1
    @Volatile var weather = WeatherType.RAIN
    private var weatherTimer = 65f
    @Volatile var lightningFlash = 0f
    private var thunderCooldown = 12f
    @Volatile var lastDrawCalls = 0
    @Volatile var lastFrameTimeMs = 16.6f

    // Muzzle / Explosion dynamic light
    @Volatile var flashX = 0f
    @Volatile var flashY = 1.5f
    @Volatile var flashZ = 0f
    @Volatile var flashR = 1f
    @Volatile var flashG = 0.72f
    @Volatile var flashB = 0.35f
    @Volatile var flashStrength = 0f

    // Input state (thread-safe volatile)
    @Volatile var inputMoveX = 0f
    @Volatile var inputMoveY = 0f // +1 forward
    @Volatile var inputFiring = false
    @Volatile var inputPaused = true

    // Story / Missions / Score
    @Volatile var chapterIndex = 0
    @Volatile var objectiveProgress = 0
    @Volatile var kills = 0
    @Volatile var headshots = 0
    @Volatile var score = 0
    @Volatile var hordeActive = false
    @Volatile var hordeRemaining = 0
    private var nextEntityId = 1
    private var supplyDropTimer = 75f
    private var hitMarkerAlpha = 0f
    private var hitMarkerCrit = false
    private var damageFlashAlpha = 0f
    private var activeBanner: String? = null
    private var bannerTimer = 0f
    private var radioMessage: RadioMessage? = null
    private var radioTimer = 0f
    private var sideMissionIdx = 0
    private var worldSpawnTimer = 4f
    private var footFpsSmoothed = 60f

    @Volatile var settings = GameSettings()
    @Volatile var hudSnapshot = GameHudState()
    private var hudSyncAccum = 0f
    private var lastAutoFireCheck = 0f

    init {
        WeaponCatalog.all.forEach { w ->
            magAmmoMap[w.id] = w.magSize
            reserveAmmoMap[w.id] = w.startingReserve
            upgradeMap[w.id] = 1
        }
    }

    fun attachWorld(world: GeneratedWorldData) {
        colliders = world.colliders
        campfires = world.campfires
        if (vehicles.isEmpty()) {
            world.vehicleSpawns.forEach { v ->
                vehicles.add(VehicleEntity(nextEntityId++, v.type, v.x, v.z, v.yaw))
            }
        }
        if (barrels.isEmpty()) {
            world.barrelSpawns.forEach { b -> barrels.add(BarrelEntity(b.x, b.z)) }
        }
        if (lootItems.isEmpty()) {
            world.lootSpawns.forEach { l -> lootItems.add(LootEntity(nextEntityId++, l.type, l.x, l.z)) }
        }
        if (zombies.isEmpty()) {
            populateInitialZombies()
        }
    }

    fun startNewGame() {
        playerX = 0f; playerY = 0f; playerZ = 14f
        playerVx = 0f; playerVy = 0f; playerVz = 0f
        moveSpeed = 0f; walkCycle = 0f; physicsAccum = 0f
        playerYaw = 0f; camYaw = 0f; camPitch = 0.14f
        synchronized(camDragLock) { pendingYawDelta = 0f; pendingPitchDelta = 0f }
        activeVehicle = null
        health = 100f; stamina = 100f; hunger = 100f; thirst = 100f
        flashlightOn = false; flashlightBattery = 100f
        isCrouching = false; isSprinting = false; isSliding = false; isAiming = false; isReloading = false
        playerDead = false; chapterCompletedEvent = false; gameVictoryEvent = false
        chapterIndex = 0; objectiveProgress = 0
        kills = 0; headshots = 0; score = 0
        hordeActive = false; hordeRemaining = 0
        medkits = 2; rations = 2; waterBottles = 2; fuelCans = 1; scrap = 35; grenadeCount = 4
        timeOfDayHours = 17.85f; dayNumber = 1; weather = WeatherType.RAIN
        unlockedWeapons.clear()
        unlockedWeapons.addAll(setOf("m9", "m4", "shotgun", "knife", "axe", "grenade"))
        currentWeaponId = "m4"
        WeaponCatalog.all.forEach { w ->
            magAmmoMap[w.id] = w.magSize
            reserveAmmoMap[w.id] = w.startingReserve
            upgradeMap[w.id] = 1
        }
        barrels.forEach { it.alive = true }
        lootItems.removeAll { it.isSupplyDrop }
        lootItems.forEach { it.collected = false }
        vehicles.forEach { v -> v.hull = v.maxHull; v.fuel = 100f; v.speed = 0f }
        zombies.clear(); tracers.clear(); particles.clear(); grenades.clear()
        populateInitialZombies()
        val ch = StoryCatalog.chapters[0]
        showBanner("CHAPTER 1: ${ch.title}", 3.5f)
        showRadio(ch.speaker, ch.radioLine, urgent = true, duration = 6.5f)
        pushHudSnapshot()
    }

    fun loadFromSave(snap: SaveSnapshot) {
        startNewGame()
        chapterIndex = snap.chapterIndex.coerceIn(0, StoryCatalog.chapters.lastIndex)
        dayNumber = snap.dayNumber
        kills = snap.kills
        headshots = snap.headshots
        score = snap.score
        health = snap.health.coerceIn(25f, maxHealth)
        hunger = snap.hunger.coerceIn(20f, 100f)
        thirst = snap.thirst.coerceIn(20f, 100f)
        scrap = snap.scrap
        medkits = snap.medkits
        rations = snap.rations
        waterBottles = snap.waterBottles
        fuelCans = snap.fuelCans
        grenadeCount = snap.grenades
        unlockedWeapons.addAll(snap.unlockedWeapons)
        snap.upgradeLevels.forEach { (k, v) -> upgradeMap[k] = v.coerceIn(1, 3) }
        playerX = snap.playerX.coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
        playerZ = snap.playerZ.coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
        timeOfDayHours = snap.timeOfDayHours
        val ch = StoryCatalog.chapters[chapterIndex]
        if (ch.spawnBoss) spawnBoss()
        showBanner("RESUMED — CH.${ch.number}: ${ch.title}", 3.2f)
        showRadio(ch.speaker, ch.radioLine, duration = 6f)
        pushHudSnapshot()
    }

    fun createSaveSnapshot(): SaveSnapshot = SaveSnapshot(
        hasSave = true,
        chapterIndex = chapterIndex,
        dayNumber = dayNumber,
        kills = kills,
        headshots = headshots,
        score = score,
        health = health,
        hunger = hunger,
        thirst = thirst,
        scrap = scrap,
        medkits = medkits,
        rations = rations,
        waterBottles = waterBottles,
        fuelCans = fuelCans,
        grenades = grenadeCount,
        unlockedWeapons = unlockedWeapons.toSet(),
        upgradeLevels = upgradeMap.toMap(),
        playerX = playerX,
        playerZ = playerZ,
        timeOfDayHours = timeOfDayHours
    )

    private fun populateInitialZombies() {
        // Near Hospital courtyard (action within seconds!)
        val courtyard = listOf(
            -8f to -8f to ZombieType.WALKER,
            6f to -10f to ZombieType.WALKER,
            14f to -2f to ZombieType.RUNNER,
            -16f to -12f to ZombieType.WALKER,
            4f to -18f to ZombieType.WALKER,
            -2f to -28f to ZombieType.CRAWLER,
            24f to -14f to ZombieType.EXPLOSIVE
        )
        courtyard.forEach { (pos, type) ->
            zombies.add(ZombieEntity(nextEntityId++, type, pos.first, pos.second, Random.nextFloat() * 6.28f))
        }
        // Populate all other regions richly
        for (r in WorldRegions.regions) {
            if (r.id == "hospital") continue
            val count = when (r.id) {
                "downtown", "military" -> 7
                "factory", "highway" -> 6
                "lab" -> 5
                else -> 4
            }
            for (i in 0 until count) {
                val a = Random.nextFloat() * 6.28f
                val d = 8f + Random.nextFloat() * (r.radius * 0.65f)
                val zx = (r.centerX + cos(a) * d).coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
                val zz = (r.centerZ + sin(a) * d).coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
                val zType = when (r.id) {
                    "military" -> listOf(ZombieType.ARMORED, ZombieType.TANK, ZombieType.RUNNER, ZombieType.WALKER).random()
                    "factory" -> listOf(ZombieType.EXPLOSIVE, ZombieType.MUTANT, ZombieType.WALKER, ZombieType.RUNNER).random()
                    "downtown" -> listOf(ZombieType.WALKER, ZombieType.RUNNER, ZombieType.SCREAMER, ZombieType.ARMORED).random()
                    "lab" -> listOf(ZombieType.MUTANT, ZombieType.ARMORED, ZombieType.SCREAMER, ZombieType.TANK).random()
                    else -> listOf(ZombieType.WALKER, ZombieType.RUNNER, ZombieType.CRAWLER).random()
                }
                zombies.add(ZombieEntity(nextEntityId++, zType, zx, zz, Random.nextFloat() * 6.28f))
            }
        }
    }

    fun triggerHorde(count: Int, originX: Float = playerX, originZ: Float = playerZ) {
        hordeActive = true
        hordeRemaining = count
        soundEngine.playZombieScream()
        showBanner("HORDE INCOMING — $count HOSTILES", 4.0f)
        val cap = settings.graphicsPreset.maxActiveZombies
        val spawnNow = count.coerceAtMost((cap - zombies.count { it.alive }).coerceAtLeast(8))
        for (i in 0 until spawnNow) {
            val a = Random.nextFloat() * 6.28f
            val dist = 30f + Random.nextFloat() * 24f
            val sx = (originX + cos(a) * dist).coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
            val sz = (originZ + sin(a) * dist).coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
            val roll = Random.nextFloat()
            val t = when {
                roll < 0.42f -> ZombieType.WALKER
                roll < 0.68f -> ZombieType.RUNNER
                roll < 0.78f -> ZombieType.EXPLOSIVE
                roll < 0.87f -> ZombieType.SCREAMER
                roll < 0.94f -> ZombieType.ARMORED
                else -> ZombieType.TANK
            }
            zombies.add(ZombieEntity(nextEntityId++, t, sx, sz, 0f, alertTimer = 25f, targetX = originX, targetZ = originZ))
        }
    }

    private fun spawnBoss() {
        if (zombies.any { it.alive && it.type.isBoss }) return
        val bx = -16f; val bz = -224f
        zombies.add(ZombieEntity(nextEntityId++, ZombieType.BOSS, bx, bz, 0f, alertTimer = 999f, targetX = playerX, targetZ = playerZ))
        soundEngine.playZombieScream()
        showBanner("APEX BOSS: PATIENT ZERO", 4.5f)
    }

    fun stepFixed(rawDt: Float) {
        if (inputPaused || playerDead) return
        val clampedDt = rawDt.coerceIn(0.001f, 0.05f)
        lastFrameTimeMs = lastFrameTimeMs * 0.88f + (rawDt * 1000f).coerceIn(1f, 200f) * 0.12f
        footFpsSmoothed = footFpsSmoothed * 0.9f + (1f / clampedDt).coerceAtMost(120f) * 0.1f

        // Consume UI-thread camera drag deltas once per frame before sub-stepping
        consumePendingCameraDrag()

        val fixedDt = 1f / 60f
        physicsAccum = (physicsAccum + clampedDt).coerceAtMost(fixedDt * 4f)
        var steps = 0
        while (physicsAccum >= fixedDt && steps < 4) {
            step(fixedDt, updateMetrics = false)
            physicsAccum -= fixedDt
            steps++
        }
        // Keep sub-frame remainder responsive even on very high refresh rates
        if (steps == 0) {
            step(clampedDt, updateMetrics = false)
            physicsAccum = 0f
        }
    }

    fun step(rawDt: Float, updateMetrics: Boolean = true) {
        if (inputPaused || playerDead) return
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        if (updateMetrics) {
            lastFrameTimeMs = lastFrameTimeMs * 0.88f + (rawDt * 1000f).coerceIn(1f, 200f) * 0.12f
            footFpsSmoothed = footFpsSmoothed * 0.9f + (1f / dt).coerceAtMost(120f) * 0.1f
            consumePendingCameraDrag()
        }

        // Frame-rate-independent decay timers
        fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)
        meleeSwingTimer = (meleeSwingTimer - dt).coerceAtLeast(0f)
        recoilKick *= exp(-11f * dt)
        screenShake *= exp(-9f * dt)
        hitMarkerAlpha = (hitMarkerAlpha - dt * 3.8f).coerceAtLeast(0f)
        damageFlashAlpha = (damageFlashAlpha - dt * 2.4f).coerceAtLeast(0f)
        flashStrength = (flashStrength - dt * 14f).coerceAtLeast(0f)
        lightningFlash = (lightningFlash - dt * 4.2f).coerceAtLeast(0f)

        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) activeBanner = null
        }
        if (radioTimer > 0f) {
            radioTimer -= dt
            if (radioTimer <= 0f) radioMessage = null
        }

        // Dynamic Day-Night & Weather
        timeOfDayHours += dt * 0.045f // ~1 full day every 9 mins
        if (timeOfDayHours >= 24f) {
            timeOfDayHours -= 24f
            dayNumber++
            showBanner("DAY $dayNumber BEGINS", 3.0f)
        }
        weatherTimer -= dt
        if (weatherTimer <= 0f) {
            weatherTimer = 50f + Random.nextFloat() * 45f
            weather = WeatherType.entries.random()
            showBanner("WEATHER: ${weather.label}", 2.5f)
        }
        if (weather == WeatherType.STORM) {
            thunderCooldown -= dt
            if (thunderCooldown <= 0f) {
                thunderCooldown = 6f + Random.nextFloat() * 9f
                lightningFlash = 0.85f
                soundEngine.playThunder()
            }
        }
        // Auto flashlight suggestion at night
        if (flashlightOn) {
            flashlightBattery = (flashlightBattery - dt * 0.45f).coerceAtLeast(0f)
            if (flashlightBattery <= 0f) flashlightOn = false
        } else {
            flashlightBattery = (flashlightBattery + dt * 1.1f).coerceAtMost(100f)
        }

        // Survival drain & safe house campfire regen
        hunger = (hunger - dt * 0.08f).coerceAtLeast(0f)
        thirst = (thirst - dt * 0.11f).coerceAtLeast(0f)
        if (hunger <= 0f || thirst <= 0f) {
            health = (health - dt * 1.2f).coerceAtLeast(0f)
        }
        if (nearCampfire() && activeVehicle == null) {
            health = (health + dt * 3.8f).coerceAtMost(maxHealth)
            stamina = (stamina + dt * 18f).coerceAtMost(100f)
        }

        // Movement (Player or Vehicle)
        val veh = activeVehicle
        if (veh != null) {
            updateVehicleDriving(veh, dt)
        } else {
            updatePlayerMovement(dt)
        }

        // Reloading
        if (isReloading) {
            reloadTimer -= dt
            if (reloadTimer <= 0f) {
                completeReload()
            }
        }

        // Continuous firing + optional mobile auto-aim assist
        if (inputFiring && activeVehicle == null) {
            tryFireWeapon()
        } else if (settings.autoFireAssist && activeVehicle == null && !isReloading && fireCooldown <= 0f) {
            lastAutoFireCheck -= dt
            if (lastAutoFireCheck <= 0f) {
                lastAutoFireCheck = 0.12f
                val w = WeaponCatalog.get(currentWeaponId)
                if (!w.isMelee && !w.isExplosive && hasEnemyNearCrosshair(w.range * 0.85f)) {
                    tryFireWeapon()
                }
            }
        }

        updateGrenades(dt)
        updateZombies(dt)
        updateLootPickup()
        updateTracersAndParticles(dt)
        updateMissionAndEvents(dt)

        hudSyncAccum += dt
        if (hudSyncAccum >= 0.065f) {
            hudSyncAccum = 0f
            pushHudSnapshot()
        }
    }

    private fun updatePlayerMovement(dt: Float) {
        val fwdX = -sin(camYaw)
        val fwdZ = -cos(camYaw)
        val rightX = cos(camYaw)
        val rightZ = -sin(camYaw)

        // Apply dead-zone and normalize diagonal input smoothly
        val rawInX = inputMoveX.coerceIn(-1f, 1f)
        val rawInY = inputMoveY.coerceIn(-1f, 1f)
        val inMag = hypot(rawInX, rawInY)
        val normInX: Float
        val normInY: Float
        if (inMag > 0.08f) {
            val clampedMag = inMag.coerceAtMost(1f)
            normInX = (rawInX / inMag) * clampedMag
            normInY = (rawInY / inMag) * clampedMag
        } else {
            normInX = 0f
            normInY = 0f
        }

        val desiredDirX = rightX * normInX + fwdX * normInY
        val desiredDirZ = rightZ * normInX + fwdZ * normInY
        val mag = hypot(desiredDirX, desiredDirZ).coerceAtMost(1f)

        if (isSliding) {
            slideTimer -= dt
            if (slideTimer <= 0f) isSliding = false
        }

        val targetSpeed = when {
            isSliding -> 11.5f
            isAiming -> 3.6f
            isCrouching -> 3.4f
            isSprinting && stamina > 5f && mag > 0.2f -> 9.6f
            else -> 6.0f
        }

        if (isSprinting && mag > 0.2f && !isCrouching) {
            stamina = (stamina - dt * 16f).coerceAtLeast(0f)
            if (stamina <= 1f) isSprinting = false
        } else {
            stamina = (stamina + dt * 14f).coerceAtMost(100f)
        }

        // Smooth acceleration & deceleration (zero instant velocity snapping!)
        val targetVx: Float
        val targetVz: Float
        if (isSliding) {
            targetVx = -sin(playerYaw) * targetSpeed
            targetVz = -cos(playerYaw) * targetSpeed
        } else if (mag > 0.05f) {
            targetVx = (desiredDirX / mag) * targetSpeed * mag
            targetVz = (desiredDirZ / mag) * targetSpeed * mag
        } else {
            targetVx = 0f
            targetVz = 0f
        }

        val accelRate = if (mag > 0.05f || isSliding) 13.5f else 15.0f
        val blend = 1f - exp(-accelRate * dt)
        playerVx += (targetVx - playerVx) * blend
        playerVz += (targetVz - playerVz) * blend

        // Kill tiny residual drift when stopped
        if (mag <= 0.05f && !isSliding && hypot(playerVx, playerVz) < 0.04f) {
            playerVx = 0f
            playerVz = 0f
        }

        val prevX = playerX
        val prevZ = playerZ
        moveWithCollisions(playerVx * dt, playerVz * dt, 0.55f)
        val actualSpeed = hypot(playerX - prevX, playerZ - prevZ) / dt
        moveSpeed = actualSpeed

        // Tie walkCycle strictly to real displacement so boots never slide on ground
        if (actualSpeed > 0.12f && isGrounded) {
            val strideFreq = if (isSprinting) 1.55f else 1.45f
            walkCycle += actualSpeed * strideFreq * dt
        }

        // Synchronized smooth player facing rotation
        if (isAiming || inputFiring) {
            playerYaw = lerpAngle(playerYaw, camYaw, 1f - exp(-18f * dt))
        } else if (mag > 0.08f && !isSliding) {
            val moveYaw = atan2(-desiredDirX, -desiredDirZ)
            playerYaw = lerpAngle(playerYaw, moveYaw, 1f - exp(-12f * dt))
        }

        // Gravity & jumping (cleanly grounded at y=0)
        if (!isGrounded) {
            playerVy -= 21f * dt
            playerY += playerVy * dt
            if (playerY <= 0f) {
                playerY = 0f
                playerVy = 0f
                isGrounded = true
            }
        } else {
            playerY = 0f
            playerVy = 0f
        }
    }

    private fun updateVehicleDriving(v: VehicleEntity, dt: Float) {
        val throttle = inputMoveY
        val steerInput = -inputMoveX
        v.steer = v.steer + (steerInput - v.steer) * (dt * 7f).coerceAtMost(1f)

        if (v.fuel > 0f && abs(throttle) > 0.05f) {
            v.speed += throttle * v.type.acceleration * dt
            v.fuel = (v.fuel - dt * 0.42f * abs(throttle)).coerceAtLeast(0f)
        } else {
            v.speed *= (1f - dt * 3.0f).coerceAtLeast(0f)
        }
        v.speed = v.speed.coerceIn(-v.type.maxSpeed * 0.42f, v.type.maxSpeed)

        val turnFactor = (v.speed / 8f).coerceIn(-1f, 1f)
        v.yaw += v.steer * v.type.turnRate * turnFactor * dt
        val dx = -sin(v.yaw) * v.speed * dt
        val dz = -cos(v.yaw) * v.speed * dt

        val oldX = v.x; val oldZ = v.z
        val nx = (v.x + dx).coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
        val nz = (v.z + dz).coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
        val rad = v.type.width * 0.52f
        if (!collidesWorld(nx, nz, rad)) {
            v.x = nx; v.z = nz
        } else {
            v.speed *= -0.35f
            v.hull = (v.hull - abs(v.speed) * 0.6f).coerceAtLeast(10f)
            screenShake = (screenShake + 0.35f).coerceAtMost(0.9f)
        }

        // Sync player & follow camera smoothly behind car
        playerX = v.x; playerZ = v.z; playerY = 0f; playerYaw = v.yaw
        camYaw = lerpAngle(camYaw, v.yaw, dt * 4.5f)
        moveSpeed = abs(v.speed)

        // Ramming zombies!
        if (abs(v.speed) > 4.5f) {
            for (z in zombies) {
                if (!z.alive) continue
                val d = hypot(z.x - v.x, z.z - v.z)
                if (d < v.type.width * 0.72f + z.type.scale * 0.55f) {
                    val dmg = abs(v.speed) * 9.5f
                    val kbX = (z.x - oldX); val kbZ = (z.z - oldZ)
                    val kl = hypot(kbX, kbZ).coerceAtLeast(0.01f)
                    z.knockVx = (kbX / kl) * abs(v.speed) * 0.9f
                    z.knockVz = (kbZ / kl) * abs(v.speed) * 0.9f
                    damageZombie(z, dmg, false)
                    v.hull = (v.hull - (if (z.type.isBoss) 14f else 2.2f)).coerceAtLeast(10f)
                    screenShake = (screenShake + 0.2f).coerceAtMost(0.8f)
                }
            }
        }
    }

    private fun moveWithCollisions(dx: Float, dz: Float, radius: Float) {
        val (rx, rz) = resolveCirclePosition(playerX + dx, playerZ + dz, radius)
        playerX = rx
        playerZ = rz
    }

    /**
     * Smooth circle-vs-AABB push-out solver: lets players, zombies & exiting passengers
     * glide cleanly around building corners without snagging or clipping through walls.
     */
    fun resolveCirclePosition(startX: Float, startZ: Float, radius: Float): Pair<Float, Float> {
        var x = startX.coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
        var z = startZ.coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
        repeat(2) {
            for (c in colliders) {
                val closestX = x.coerceIn(c.minX, c.maxX)
                val closestZ = z.coerceIn(c.minZ, c.maxZ)
                val dx = x - closestX
                val dz = z - closestZ
                val distSq = dx * dx + dz * dz
                if (distSq < radius * radius) {
                    if (distSq > 0.00001f) {
                        val dist = sqrt(distSq)
                        val push = radius - dist
                        x += (dx / dist) * push
                        z += (dz / dist) * push
                    } else {
                        // Center slipped inside AABB — push out along shallowest axis
                        val pushLeft = abs(x - c.minX) + radius
                        val pushRight = abs(c.maxX - x) + radius
                        val pushBack = abs(z - c.minZ) + radius
                        val pushFwd = abs(c.maxZ - z) + radius
                        val m = minOf(pushLeft, pushRight, pushBack, pushFwd)
                        when (m) {
                            pushLeft -> x = c.minX - radius
                            pushRight -> x = c.maxX + radius
                            pushBack -> z = c.minZ - radius
                            else -> z = c.maxZ + radius
                        }
                    }
                }
            }
            x = x.coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
            z = z.coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
        }
        return x to z
    }

    /**
     * Ray-marched camera wall collision prevention so the third-person camera never clips inside buildings.
     */
    fun resolveCameraCollision(
        pivotX: Float, pivotY: Float, pivotZ: Float,
        idealX: Float, idealY: Float, idealZ: Float,
        margin: Float = 0.48f
    ): Triple<Float, Float, Float> {
        val dx = idealX - pivotX
        val dy = idealY - pivotY
        val dz = idealZ - pivotZ
        val steps = 10
        var bestT = 1f
        for (s in 1..steps) {
            val t = s.toFloat() / steps
            val sx = pivotX + dx * t
            val sy = pivotY + dy * t
            val sz = pivotZ + dz * t
            var hit = false
            for (c in colliders) {
                if (sy < c.maxY + 0.35f && c.contains(sx, sz, margin)) {
                    hit = true
                    break
                }
            }
            if (hit) {
                bestT = ((s - 1).toFloat() / steps).coerceAtLeast(0.24f)
                break
            }
        }
        return Triple(
            pivotX + dx * bestT,
            (pivotY + dy * bestT).coerceAtLeast(0.85f),
            pivotZ + dz * bestT
        )
    }

    private fun collidesWorld(x: Float, z: Float, radius: Float): Boolean {
        for (c in colliders) {
            if (c.contains(x, z, radius)) return true
        }
        return false
    }

    private fun hasEnemyNearCrosshair(maxRange: Float): Boolean {
        val dirX = -sin(camYaw) * cos(camPitch)
        val dirZ = -cos(camYaw) * cos(camPitch)
        val ox = playerX; val oz = playerZ
        for (z in zombies) {
            if (!z.alive) continue
            val tx = z.x - ox; val tz = z.z - oz
            val proj = tx * dirX + tz * dirZ
            if (proj <= 0.5f || proj > maxRange) continue
            val perpSq = tx * tx + tz * tz - proj * proj
            val hitR = 0.95f * z.type.scale
            if (perpSq < hitR * hitR) return true
        }
        return false
    }

    fun tryFireWeapon() {
        if (playerDead || activeVehicle != null || isReloading || fireCooldown > 0f) return
        val spec = WeaponCatalog.get(currentWeaponId)

        if (spec.isExplosive) {
            if (grenadeCount <= 0) {
                showBanner("NO GRENADES LEFT", 1.5f)
                return
            }
            grenadeCount--
            fireCooldown = 0.85f
            val fx = -sin(camYaw) * cos(camPitch)
            val fy = sin(camPitch) + 0.36f
            val fz = -cos(camYaw) * cos(camPitch)
            grenades.add(GrenadeProjectile(playerX + fx * 0.8f, playerY + 1.5f, playerZ + fz * 0.8f, fx * 19f, fy * 11f, fz * 19f))
            soundEngine.playWeaponFire(WeaponCatalog.get("knife"))
            return
        }

        if (spec.isMelee) {
            fireCooldown = 60f / spec.fireRateRpm
            meleeSwingTimer = 0.28f
            soundEngine.playWeaponFire(spec)
            performMeleeCleave(spec)
            return
        }

        val mag = magAmmoMap[spec.id] ?: 0
        if (mag <= 0) {
            startReload()
            return
        }

        magAmmoMap[spec.id] = mag - 1
        fireCooldown = 60f / spec.fireRateRpm
        recoilKick = (recoilKick + spec.recoilPitch * 2.2f).coerceAtMost(0.22f)
        screenShake = (screenShake + spec.recoilPitch * 4.5f).coerceAtMost(0.45f)
        camPitch = (camPitch - spec.recoilPitch * 0.35f).coerceIn(-0.42f, 0.72f)
        soundEngine.playWeaponFire(spec)

        // Muzzle flash light
        val muzzleX = playerX - sin(playerYaw) * 0.9f
        val muzzleY = playerY + (if (isCrouching) 1.05f else 1.48f)
        val muzzleZ = playerZ - cos(playerYaw) * 0.9f
        flashX = muzzleX; flashY = muzzleY; flashZ = muzzleZ
        flashR = 1.0f; flashG = if (spec.isFlame) 0.45f else 0.78f; flashB = if (spec.isFlame) 0.1f else 0.38f
        flashStrength = if (spec.isFlame) 3.5f else 5.2f

        // Alert zombies by gunfire sound
        alertZombiesBySound(playerX, playerZ, spec.hearingRadius)

        val level = upgradeMap[spec.id] ?: 1
        val dmgPerHit = WeaponCatalog.upgradedDamage(spec, level)

        // Ray origin slightly right of player head (over-the-shoulder feel)
        val baseDirX = -sin(camYaw) * cos(camPitch)
        val baseDirY = -sin(camPitch) * 0.25f // gentle level bias for crisp mobile shooting
        val baseDirZ = -cos(camYaw) * cos(camPitch)

        repeat(spec.pellets) {
            val spread = if (isAiming) spec.recoilSpread * 0.42f else spec.recoilSpread
            val sx = baseDirX + (Random.nextFloat() - 0.5f) * spread * 2f
            val sy = baseDirY + (Random.nextFloat() - 0.5f) * spread
            val sz = baseDirZ + (Random.nextFloat() - 0.5f) * spread * 2f
            val sl = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(0.001f)
            fireSingleRay(muzzleX, muzzleY, muzzleZ, sx / sl, sy / sl, sz / sl, spec, dmgPerHit)
        }

        if ((magAmmoMap[spec.id] ?: 0) <= 0) {
            startReload()
        }
    }

    private fun fireSingleRay(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        spec: WeaponSpec, dmg: Float
    ) {
        var bestT = spec.range
        var hitZombie: ZombieEntity? = null
        var isHeadshot = false
        var hitBarrel: BarrelEntity? = null

        // Check zombies (head sphere + torso cylinder approximation)
        for (z in zombies) {
            if (!z.alive) continue
            val tx = z.x - ox
            val tz = z.z - oz
            val tProj = tx * dx + tz * dz
            if (tProj < 0.2f || tProj >= bestT) continue
            val hitX = ox + dx * tProj
            val hitZ = oz + dz * tProj
            val distXZ = hypot(hitX - z.x, hitZ - z.z)
            val bodyR = 0.68f * z.type.scale
            if (distXZ <= bodyR) {
                val hitY = oy + dy * tProj
                val headY = 1.68f * z.type.scale
                // Reward accurate aiming or close upper-center alignment with headshot!
                val headShotCheck = abs(hitY - headY) < 0.42f * z.type.scale || (isAiming && distXZ < 0.34f * z.type.scale)
                bestT = tProj
                hitZombie = z
                isHeadshot = headShotCheck
                hitBarrel = null
            }
        }

        // Check explosive barrels
        for (b in barrels) {
            if (!b.alive) continue
            val tProj = (b.x - ox) * dx + (b.z - oz) * dz
            if (tProj < 0.4f || tProj >= bestT) continue
            val distXZ = hypot(ox + dx * tProj - b.x, oz + dz * tProj - b.z)
            if (distXZ <= 0.65f) {
                bestT = tProj
                hitBarrel = b
                hitZombie = null
            }
        }

        val ex = ox + dx * bestT
        val ey = (oy + dy * bestT).coerceAtLeast(0.15f)
        val ez = oz + dz * bestT

        if (spec.isFlame) {
            for (k in 0 until 2) {
                particles.add(
                    ParticleDot(
                        ox + dx * 0.6f, oy, oz + dz * 0.6f,
                        dx * (11f + Random.nextFloat() * 5f), 0.6f + Random.nextFloat(), dz * (11f + Random.nextFloat() * 5f),
                        1.0f, 0.38f + Random.nextFloat() * 0.35f, 0.08f,
                        0.38f, 0.38f, 0.32f
                    )
                )
            }
        } else {
            tracers.add(TracerLine(ox, oy, oz, ex, ey, ez, spec.tracerColor, 0.08f, 0.08f))
        }

        if (hitZombie != null) {
            val armorMult = if (hitZombie.type == ZombieType.ARMORED && !isHeadshot) 0.55f else 1.0f
            val finalDmg = dmg * armorMult * (if (isHeadshot) 2.4f else 1.0f)
            damageZombie(hitZombie, finalDmg, isHeadshot)
            hitZombie.knockVx += dx * 2.2f
            hitZombie.knockVz += dz * 2.2f
            spawnBloodBurst(ex, ey, ez, if (isHeadshot) 10 else 6)
        } else if (hitBarrel != null) {
            detonateBarrel(hitBarrel)
        } else {
            // Dust spark on miss/surface
            particles.add(ParticleDot(ex, ey, ez, (Random.nextFloat() - 0.5f) * 2f, 2f, (Random.nextFloat() - 0.5f) * 2f, 0.85f, 0.78f, 0.55f, 0.25f, 0.25f, 0.14f))
        }
    }

    private fun performMeleeCleave(spec: WeaponSpec) {
        val level = upgradeMap[spec.id] ?: 1
        val dmg = WeaponCatalog.upgradedDamage(spec, level)
        val fx = -sin(playerYaw); val fz = -cos(playerYaw)
        for (z in zombies) {
            if (!z.alive) continue
            val tx = z.x - playerX; val tz = z.z - playerZ
            val d = hypot(tx, tz)
            if (d <= spec.range + z.type.scale * 0.5f) {
                val dot = (tx * fx + tz * fz) / d.coerceAtLeast(0.01f)
                if (dot > 0.25f || d < 1.6f) {
                    damageZombie(z, dmg, dot > 0.7f)
                    z.knockVx += (tx / d.coerceAtLeast(0.01f)) * 7f
                    z.knockVz += (tz / d.coerceAtLeast(0.01f)) * 7f
                    spawnBloodBurst(z.x, 1.2f, z.z, 8)
                }
            }
        }
    }

    private fun updateGrenades(dt: Float) {
        val it = grenades.iterator()
        while (it.hasNext()) {
            val g = it.next()
            g.vy -= 22f * dt
            g.x += g.vx * dt
            g.y += g.vy * dt
            g.z += g.vz * dt
            if (g.y < 0.15f) {
                g.y = 0.15f
                g.vy = -g.vy * 0.35f
                g.vx *= 0.65f
                g.vz *= 0.65f
            }
            g.fuse -= dt
            if (g.fuse <= 0f) {
                triggerExplosion(g.x, g.z, 10.5f, 280f)
                it.remove()
            }
        }
    }

    private fun detonateBarrel(barrel: BarrelEntity) {
        if (!barrel.alive) return
        barrel.alive = false
        triggerExplosion(barrel.x, barrel.z, 11.5f, 295f)
    }

    private fun triggerExplosion(cx: Float, cz: Float, radius: Float, maxDmg: Float) {
        soundEngine.playExplosion()
        screenShake = 0.85f
        flashX = cx; flashY = 2.0f; flashZ = cz
        flashR = 1.0f; flashG = 0.55f; flashB = 0.12f; flashStrength = 18f
        alertZombiesBySound(cx, cz, 140f)

        // Fireball particle burst
        for (i in 0 until 26) {
            val a = Random.nextFloat() * 6.28f
            val sp = 4f + Random.nextFloat() * 14f
            particles.add(
                ParticleDot(
                    cx, 0.7f, cz,
                    cos(a) * sp, 3f + Random.nextFloat() * 9f, sin(a) * sp,
                    1.0f, 0.35f + Random.nextFloat() * 0.5f, 0.08f,
                    0.55f + Random.nextFloat() * 0.3f, 0.85f, 0.48f
                )
            )
        }

        // Damage zombies
        for (z in zombies) {
            if (!z.alive) continue
            val d = hypot(z.x - cx, z.z - cz)
            if (d < radius) {
                val factor = (1f - d / radius).coerceIn(0.25f, 1f)
                damageZombie(z, maxDmg * factor, false)
                val nx = (z.x - cx) / d.coerceAtLeast(0.1f)
                val nz = (z.z - cz) / d.coerceAtLeast(0.1f)
                z.knockVx += nx * 12f * factor
                z.knockVz += nz * 12f * factor
            }
        }
        // Chain barrels
        for (b in barrels) {
            if (b.alive && hypot(b.x - cx, b.z - cz) < radius * 0.85f) {
                detonateBarrel(b)
            }
        }
        // Slight player blast damage if too close
        val pd = hypot(playerX - cx, playerZ - cz)
        if (pd < radius * 0.55f) {
            damagePlayer(22f * (1f - pd / (radius * 0.55f)))
        }
    }

    private fun damageZombie(z: ZombieEntity, amount: Float, isHeadshot: Boolean) {
        if (!z.alive) return
        z.hp -= amount
        z.hitFlash = 0.16f
        z.alertTimer = 28f
        z.targetX = playerX
        z.targetZ = playerZ
        hitMarkerAlpha = 1.0f
        hitMarkerCrit = isHeadshot
        if (isHeadshot) soundEngine.playHeadshot()

        if (z.hp <= 0f) {
            z.alive = false
            kills++
            if (isHeadshot) headshots++
            score += z.type.xpValue + if (isHeadshot) 25 else 0
            scrap += if (z.type.isBoss) 120 else if (Random.nextFloat() < 0.45f) 4 else 1

            if (z.type == ZombieType.EXPLOSIVE) {
                triggerExplosion(z.x, z.z, 7.5f, 160f)
            }

            if (hordeActive) {
                hordeRemaining = (hordeRemaining - 1).coerceAtLeast(0)
            }

            val ch = StoryCatalog.chapters.getOrNull(chapterIndex)
            if (ch != null) {
                when (ch.kind) {
                    ObjectiveKind.KILL_ZOMBIES, ObjectiveKind.HORDE_SURVIVE -> {
                        objectiveProgress++
                        if (objectiveProgress >= ch.targetCount) advanceChapter()
                    }
                    ObjectiveKind.DEFEAT_BOSS -> {
                        if (z.type.isBoss) {
                            objectiveProgress = 1
                            gameVictoryEvent = true
                            showBanner("PATIENT ZERO ELIMINATED", 4.5f)
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun damagePlayer(amount: Float) {
        if (activeVehicle != null) {
            activeVehicle?.let { it.hull = (it.hull - amount * 0.45f).coerceAtLeast(0f) }
            if ((activeVehicle?.hull ?: 1f) <= 0f) {
                exitVehicle()
            } else {
                screenShake = (screenShake + 0.18f).coerceAtMost(0.7f)
                return
            }
        }
        health = (health - amount).coerceAtLeast(0f)
        damageFlashAlpha = 0.85f
        screenShake = (screenShake + 0.3f).coerceAtMost(0.85f)
        soundEngine.playPlayerHit()
        if (health <= 0f) {
            playerDead = true
            inputFiring = false
        }
    }

    private fun alertZombiesBySound(sx: Float, sz: Float, radius: Float) {
        for (z in zombies) {
            if (!z.alive) continue
            if (hypot(z.x - sx, z.z - sz) <= radius) {
                z.alertTimer = 18f
                z.targetX = sx
                z.targetZ = sz
            }
        }
    }

    private fun updateZombies(dt: Float) {
        val isNight = timeOfDayHours < 6f || timeOfDayHours >= 19.5f
        val nightAggroMult = if (isNight) 1.32f else 1.0f

        for (i in zombies.indices) {
            val z = zombies[i]
            if (!z.alive) {
                z.deathTimer = (z.deathTimer + dt).coerceAtMost(4.5f)
                continue
            }
            z.hitFlash = (z.hitFlash - dt).coerceAtLeast(0f)
            z.attackCooldown = (z.attackCooldown - dt).coerceAtLeast(0f)

            // Apply knockback decay
            if (abs(z.knockVx) > 0.1f || abs(z.knockVz) > 0.1f) {
                val kx = z.x + z.knockVx * dt
                val kz = z.z + z.knockVz * dt
                if (!collidesWorld(kx, kz, 0.45f * z.type.scale)) { z.x = kx; z.z = kz }
                z.knockVx *= (1f - dt * 8f).coerceAtLeast(0f)
                z.knockVz *= (1f - dt * 8f).coerceAtLeast(0f)
            }

            val dx = playerX - z.x
            val dz = playerZ - z.z
            val dist = hypot(dx, dz)

            // Distance-tiered AI tick optimization for smooth 60 FPS mobile play
            val aiInterval = when {
                dist < 35f -> 0.04f
                dist < 85f -> 0.16f
                else -> 0.45f
            }
            z.aiTimer -= dt
            if (z.aiTimer <= 0f) {
                z.aiTimer = aiInterval
                val visionRange = (if (isNight) 32f else 26f) * (if (isCrouching) 0.72f else 1.0f)
                if (dist < visionRange || z.type.isBoss) {
                    z.alertTimer = 14f
                    z.targetX = playerX
                    z.targetZ = playerZ
                }
            }

            if (z.alertTimer > 0f) {
                z.alertTimer -= dt
                if (z.type == ZombieType.SCREAMER && dist < 34f) {
                    z.screamCooldown -= dt
                    if (z.screamCooldown <= 0f) {
                        z.screamCooldown = 14f
                        soundEngine.playZombieScream()
                        alertZombiesBySound(z.x, z.z, 75f)
                        showRadio("ALERT", "Screamer alerted nearby infected!", urgent = true, duration = 2.8f)
                    }
                }

                // Move toward target with gentle separation so hordes surround naturally
                val tx = z.targetX - z.x
                val tz = z.targetZ - z.z
                val td = hypot(tx, tz)
                if (td > 1.2f * z.type.scale) {
                    var mx = tx / td
                    var mz = tz / td
                    // Flanking separation from close neighbors
                    if (dist < 42f) {
                        val checkStart = (i - 3).coerceAtLeast(0)
                        val checkEnd = (i + 3).coerceAtMost(zombies.lastIndex)
                        for (j in checkStart..checkEnd) {
                            if (i == j) continue
                            val o = zombies[j]
                            if (!o.alive) continue
                            val ox = z.x - o.x; val oz = z.z - o.z
                            val od = hypot(ox, oz)
                            if (od in 0.05f..1.6f) {
                                mx += (ox / od) * 0.55f
                                mz += (oz / od) * 0.55f
                            }
                        }
                        val ml = hypot(mx, mz).coerceAtLeast(0.01f)
                        mx /= ml; mz /= ml
                    }
                    val sp = z.type.speed * nightAggroMult
                    val (zx, zz) = resolveCirclePosition(z.x + mx * sp * dt, z.z + mz * sp * dt, 0.45f * z.type.scale)
                    val zDisp = hypot(zx - z.x, zz - z.z)
                    z.x = zx; z.z = zz
                    val targetZombieYaw = atan2(-mx, -mz)
                    z.yaw = lerpAngle(z.yaw, targetZombieYaw, 1f - exp(-10f * dt))
                    z.animPhase += zDisp * 1.9f
                }

                // Attack!
                val reach = 1.65f * z.type.scale
                if (dist <= reach && z.attackCooldown <= 0f) {
                    z.attackCooldown = if (z.type == ZombieType.RUNNER) 0.85f else 1.25f
                    if (z.type == ZombieType.EXPLOSIVE) {
                        z.alive = false
                        triggerExplosion(z.x, z.z, 7.5f, 120f)
                    } else {
                        damagePlayer(z.type.damage * (if (isNight) 1.15f else 1f))
                    }
                }
            }
        }

        // Remove long-fallen corpses if pool grows large
        if (zombies.size > 110) {
            zombies.removeAll { !it.alive && it.deathTimer > 3.5f }
        }
    }

    private fun updateLootPickup() {
        for (l in lootItems) {
            if (l.collected) continue
            if (hypot(l.x - playerX, l.z - playerZ) < 2.6f) {
                l.collected = true
                soundEngine.playLootPickup()
                when (l.type) {
                    LootType.AMMO -> {
                        unlockedWeapons.forEach { wid ->
                            val w = WeaponCatalog.get(wid)
                            if (!w.isMelee && !w.isExplosive) {
                                reserveAmmoMap[wid] = (reserveAmmoMap[wid] ?: 0) + w.magSize * 2
                            }
                        }
                        showBanner("+AMMO RESUPPLIED", 1.8f)
                    }
                    LootType.MEDKIT -> { medkits++; showBanner("+1 MEDKIT", 1.8f) }
                    LootType.FOOD -> { rations++; showBanner("+1 RATION PACK", 1.8f) }
                    LootType.WATER -> { waterBottles++; showBanner("+1 CLEAN WATER", 1.8f) }
                    LootType.FUEL -> { fuelCans++; showBanner("+1 FUEL CAN", 1.8f) }
                    LootType.SCRAP -> { scrap += 20; showBanner("+20 SALVAGE SCRAP", 1.8f) }
                    LootType.WEAPON_DROP -> {
                        val locked = WeaponCatalog.all.firstOrNull { it.id !in unlockedWeapons }
                        if (locked != null) {
                            unlockedWeapons.add(locked.id)
                            currentWeaponId = locked.id
                            showBanner("UNLOCKED: ${locked.name}", 3.0f)
                        } else {
                            scrap += 40
                            grenadeCount += 2
                            showBanner("SUPPLY DROP: +40 SCRAP +2 FRAGS", 2.5f)
                        }
                    }
                }
            }
        }
    }

    private fun updateTracersAndParticles(dt: Float) {
        val tIt = tracers.iterator()
        while (tIt.hasNext()) {
            val t = tIt.next()
            t.life -= dt
            if (t.life <= 0f) tIt.remove()
        }
        val pIt = particles.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            p.life -= dt
            if (p.life <= 0f) {
                pIt.remove()
            } else {
                p.vy -= 14f * dt
                p.x += p.vx * dt
                p.y = (p.y + p.vy * dt).coerceAtLeast(0.08f)
                p.z += p.vz * dt
            }
        }
    }

    private fun updateMissionAndEvents(dt: Float) {
        val ch = StoryCatalog.chapters.getOrNull(chapterIndex)
        if (ch != null && ch.kind == ObjectiveKind.REACH_AREA) {
            if (hypot(playerX - ch.targetX, playerZ - ch.targetZ) < 16f) {
                objectiveProgress = 1
                advanceChapter()
            }
        }

        // Dynamic Horde completion
        if (hordeActive && zombies.count { it.alive && hypot(it.x - playerX, it.z - playerZ) < 65f } == 0) {
            hordeActive = false
            hordeRemaining = 0
            showBanner("HORDE CLEARED!", 2.5f)
        }

        // Periodic nearby ambient zombie respawn so world stays alive & tense
        worldSpawnTimer -= dt
        if (worldSpawnTimer <= 0f) {
            worldSpawnTimer = 11f
            val aliveCount = zombies.count { it.alive }
            if (aliveCount < settings.graphicsPreset.maxActiveZombies - 8) {
                val a = Random.nextFloat() * 6.28f
                val d = 42f + Random.nextFloat() * 28f
                val sx = (playerX + cos(a) * d).coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
                val sz = (playerZ + sin(a) * d).coerceIn(-WorldRegions.PLAYABLE_LIMIT, WorldRegions.PLAYABLE_LIMIT)
                val t = if (timeOfDayHours < 6f || timeOfDayHours >= 19.5f) {
                    listOf(ZombieType.RUNNER, ZombieType.WALKER, ZombieType.SCREAMER, ZombieType.EXPLOSIVE).random()
                } else {
                    listOf(ZombieType.WALKER, ZombieType.WALKER, ZombieType.RUNNER, ZombieType.CRAWLER).random()
                }
                zombies.add(ZombieEntity(nextEntityId++, t, sx, sz, Random.nextFloat() * 6.28f))
            }
        }

        // Random military supply drop event
        supplyDropTimer -= dt
        if (supplyDropTimer <= 0f) {
            supplyDropTimer = 95f
            val a = Random.nextFloat() * 6.28f
            val sx = (playerX + cos(a) * 34f).coerceIn(-WorldRegions.PLAYABLE_LIMIT + 10f, WorldRegions.PLAYABLE_LIMIT - 10f)
            val sz = (playerZ + sin(a) * 34f).coerceIn(-WorldRegions.PLAYABLE_LIMIT + 10f, WorldRegions.PLAYABLE_LIMIT - 10f)
            lootItems.add(LootEntity(nextEntityId++, LootType.WEAPON_DROP, sx, sz, isSupplyDrop = true))
            showRadio("OVERWATCH", "Military supply drop flaring nearby!", urgent = false, duration = 4.5f)
        }
    }

    private fun advanceChapter() {
        val finished = StoryCatalog.chapters.getOrNull(chapterIndex) ?: return
        scrap += finished.rewardScrap
        score += 250
        finished.unlockWeaponId?.let { wid ->
            unlockedWeapons.add(wid)
            currentWeaponId = wid
        }
        chapterIndex++
        objectiveProgress = 0
        sideMissionIdx = (sideMissionIdx + 1) % StoryCatalog.sideMissions.size

        val next = StoryCatalog.chapters.getOrNull(chapterIndex)
        if (next != null) {
            chapterCompletedEvent = true
            showBanner("CHAPTER ${next.number}: ${next.title}", 4.0f)
            showRadio(next.speaker, next.radioLine, urgent = true, duration = 7f)
            if (next.triggerHordeOnStart) triggerHorde(next.targetCount, next.targetX, next.targetZ)
            if (next.spawnBoss) spawnBoss()
        } else {
            gameVictoryEvent = true
        }
        pushHudSnapshot()
    }

    private fun spawnBloodBurst(x: Float, y: Float, z: Float, count: Int) {
        repeat(count) {
            particles.add(
                ParticleDot(
                    x, y, z,
                    (Random.nextFloat() - 0.5f) * 6f, 1.5f + Random.nextFloat() * 4f, (Random.nextFloat() - 0.5f) * 6f,
                    0.68f, 0.08f, 0.09f, 0.35f, 0.35f, 0.2f
                )
            )
        }
    }

    fun startReload() {
        if (isReloading) return
        val spec = WeaponCatalog.get(currentWeaponId)
        if (spec.isMelee || spec.isExplosive) return
        val level = upgradeMap[spec.id] ?: 1
        val maxMag = WeaponCatalog.upgradedMag(spec, level)
        val cur = magAmmoMap[spec.id] ?: 0
        val res = reserveAmmoMap[spec.id] ?: 0
        if (cur >= maxMag || res <= 0) return
        isReloading = true
        reloadTotal = spec.reloadSeconds
        reloadTimer = spec.reloadSeconds
        soundEngine.playReload()
    }

    private fun completeReload() {
        isReloading = false
        val spec = WeaponCatalog.get(currentWeaponId)
        val level = upgradeMap[spec.id] ?: 1
        val maxMag = WeaponCatalog.upgradedMag(spec, level)
        val cur = magAmmoMap[spec.id] ?: 0
        val res = reserveAmmoMap[spec.id] ?: 0
        val need = maxMag - cur
        val take = need.coerceAtMost(res)
        magAmmoMap[spec.id] = cur + take
        reserveAmmoMap[spec.id] = res - take
    }

    fun switchWeapon(weaponId: String) {
        if (weaponId !in unlockedWeapons) return
        currentWeaponId = weaponId
        isReloading = false
        fireCooldown = 0.12f
        pushHudSnapshot()
    }

    fun cycleWeapon() {
        val list = unlockedWeapons.toList()
        if (list.isEmpty()) return
        val idx = list.indexOf(currentWeaponId)
        currentWeaponId = list[(idx + 1) % list.size]
        isReloading = false
        pushHudSnapshot()
    }

    fun toggleAim() { isAiming = !isAiming; pushHudSnapshot() }
    fun toggleCrouch() { isCrouching = !isCrouching; pushHudSnapshot() }
    fun toggleSprint() { isSprinting = !isSprinting; pushHudSnapshot() }
    fun toggleFlashlight() {
        if (flashlightBattery > 2f) flashlightOn = !flashlightOn
        pushHudSnapshot()
    }

    fun jumpOrSlide() {
        if (activeVehicle != null) return
        if (isSprinting && isGrounded && !isSliding) {
            isSliding = true
            slideTimer = 0.55f
            isCrouching = true
        } else if (isGrounded) {
            playerVy = 8.4f
            isGrounded = false
            isCrouching = false
        }
    }

    fun triggerQuickMelee() {
        if (activeVehicle != null || fireCooldown > 0f) return
        val knife = WeaponCatalog.get("knife")
        meleeSwingTimer = 0.28f
        fireCooldown = 0.42f
        soundEngine.playWeaponFire(knife)
        performMeleeCleave(knife)
    }

    fun throwQuickGrenade() {
        if (activeVehicle != null || grenadeCount <= 0 || fireCooldown > 0f) return
        grenadeCount--
        fireCooldown = 0.7f
        val fx = -sin(camYaw) * cos(camPitch)
        val fy = 0.48f
        val fz = -cos(camYaw) * cos(camPitch)
        grenades.add(GrenadeProjectile(playerX + fx * 0.8f, playerY + 1.5f, playerZ + fz * 0.8f, fx * 20f, fy * 12f, fz * 20f))
        soundEngine.playWeaponFire(WeaponCatalog.get("knife"))
        pushHudSnapshot()
    }

    fun interactVehicle() {
        if (activeVehicle != null) {
            exitVehicle()
            return
        }
        val near = findNearestVehicle(6.5f)
        if (near != null) {
            activeVehicle = near
            if (near.fuel <= 5f && fuelCans > 0) {
                fuelCans--
                near.fuel = 100f
                showBanner("REFUELED ${near.type.displayName}", 2.0f)
            } else {
                showBanner("DRIVING: ${near.type.displayName}", 2.0f)
            }
            pushHudSnapshot()
        }
    }

    private fun exitVehicle() {
        val v = activeVehicle ?: return
        activeVehicle = null
        val (sx, sz) = resolveCirclePosition(
            v.x + cos(v.yaw) * (v.type.width * 0.9f + 0.8f),
            v.z - sin(v.yaw) * (v.type.width * 0.9f + 0.8f),
            0.55f
        )
        playerX = sx
        playerZ = sz
        playerVx = 0f
        playerVz = 0f
        v.speed = 0f
        pushHudSnapshot()
    }

    fun useMedkit(): Boolean {
        if (medkits <= 0 || health >= maxHealth) return false
        medkits--
        health = (health + 55f).coerceAtMost(maxHealth)
        soundEngine.playLootPickup()
        showBanner("+55 HEALTH", 1.8f)
        pushHudSnapshot()
        return true
    }

    fun useRation(): Boolean {
        if (rations <= 0) return false
        rations--
        hunger = (hunger + 55f).coerceAtMost(100f)
        health = (health + 12f).coerceAtMost(maxHealth)
        soundEngine.playLootPickup()
        pushHudSnapshot()
        return true
    }

    fun useWater(): Boolean {
        if (waterBottles <= 0) return false
        waterBottles--
        thirst = (thirst + 60f).coerceAtMost(100f)
        stamina = 100f
        soundEngine.playLootPickup()
        pushHudSnapshot()
        return true
    }

    fun craftItem(recipe: String): Boolean {
        val ok = when (recipe) {
            "medkit" -> if (scrap >= 20) { scrap -= 20; medkits++; true } else false
            "ammo" -> if (scrap >= 15) {
                scrap -= 15
                unlockedWeapons.forEach { wid ->
                    val w = WeaponCatalog.get(wid)
                    if (!w.isMelee && !w.isExplosive) {
                        reserveAmmoMap[wid] = (reserveAmmoMap[wid] ?: 0) + w.magSize * 2
                    }
                }
                true
            } else false
            "grenade" -> if (scrap >= 25) { scrap -= 25; grenadeCount += 2; true } else false
            "fuel" -> if (scrap >= 18) { scrap -= 18; fuelCans++; true } else false
            else -> false
        }
        if (ok) {
            soundEngine.playLootPickup()
            showBanner("CRAFTED: ${recipe.uppercase()}", 1.8f)
            pushHudSnapshot()
        }
        return ok
    }

    fun upgradeWeapon(weaponId: String): Boolean {
        val cur = upgradeMap[weaponId] ?: 1
        val cost = cur * 35
        if (cur >= 3 || scrap < cost) return false
        scrap -= cost
        upgradeMap[weaponId] = cur + 1
        soundEngine.playHeadshot()
        showBanner("${WeaponCatalog.get(weaponId).name} → LVL ${cur + 1}", 2.2f)
        pushHudSnapshot()
        return true
    }

    fun unlockWeaponWithScrap(weaponId: String, cost: Int): Boolean {
        if (weaponId in unlockedWeapons || scrap < cost) return false
        scrap -= cost
        unlockedWeapons.add(weaponId)
        currentWeaponId = weaponId
        soundEngine.playLootPickup()
        showBanner("ACQUIRED: ${WeaponCatalog.get(weaponId).name}", 2.5f)
        pushHudSnapshot()
        return true
    }

    fun applyCameraDrag(dx: Float, dy: Float) {
        val s = 0.0042f * settings.cameraSensitivity
        val ySign = if (settings.invertY) -1f else 1f
        synchronized(camDragLock) {
            pendingYawDelta -= dx * s
            pendingPitchDelta += dy * s * ySign
        }
    }

    private fun consumePendingCameraDrag() {
        val dyaw: Float
        val dpitch: Float
        synchronized(camDragLock) {
            dyaw = pendingYawDelta
            dpitch = pendingPitchDelta
            pendingYawDelta = 0f
            pendingPitchDelta = 0f
        }
        if (dyaw != 0f) camYaw += dyaw
        if (dpitch != 0f) camPitch = (camPitch + dpitch).coerceIn(-0.42f, 0.72f)
    }

    fun fastTravelToRegion(regionId: String) {
        val r = WorldRegions.get(regionId)
        activeVehicle = null
        playerX = r.centerX
        playerZ = r.centerZ + 12f
        showBanner("ARRIVED: ${r.name}", 2.5f)
        pushHudSnapshot()
    }

    private fun findNearestVehicle(maxDist: Float): VehicleEntity? =
        vehicles.minByOrNull { hypot(it.x - playerX, it.z - playerZ) }
            ?.takeIf { hypot(it.x - playerX, it.z - playerZ) <= maxDist }

    private fun nearCampfire(): Boolean = campfires.any { hypot(it.x - playerX, it.z - playerZ) < 6.0f }

    private fun showBanner(text: String, duration: Float) {
        activeBanner = text
        bannerTimer = duration
    }

    private fun showRadio(speaker: String, text: String, urgent: Boolean = false, duration: Float = 5f) {
        radioMessage = RadioMessage(speaker, text, urgent)
        radioTimer = duration
    }

    fun pushHudSnapshot() {
        val spec = WeaponCatalog.get(currentWeaponId)
        val lvl = upgradeMap[spec.id] ?: 1
        val region = WorldRegions.regionAt(playerX, playerZ)
        val ch = StoryCatalog.chapters.getOrNull(chapterIndex) ?: StoryCatalog.chapters.last()
        val distObj = hypot(ch.targetX - playerX, ch.targetZ - playerZ).toInt()
        val nearVeh = if (activeVehicle == null) findNearestVehicle(6.5f)?.type?.displayName else null
        val boss = zombies.firstOrNull { it.alive && it.type.isBoss }

        val mini = ArrayList<MinimapEntity>(64)
        for (z in zombies) {
            if (!z.alive) continue
            if (hypot(z.x - playerX, z.z - playerZ) < 95f || z.type.isBoss) {
                mini.add(MinimapEntity(z.x, z.z, if (z.type.isBoss) 1 else 0))
            }
        }
        for (v in vehicles) {
            if (hypot(v.x - playerX, v.z - playerZ) < 110f) mini.add(MinimapEntity(v.x, v.z, 2))
        }
        for (l in lootItems) {
            if (!l.collected && (l.isSupplyDrop || hypot(l.x - playerX, l.z - playerZ) < 95f)) {
                mini.add(MinimapEntity(l.x, l.z, if (l.isSupplyDrop) 6 else 3))
            }
        }
        for (c in campfires) mini.add(MinimapEntity(c.x, c.z, 5))
        mini.add(MinimapEntity(ch.targetX, ch.targetZ, 4))

        hudSnapshot = GameHudState(
            isPlaying = !inputPaused && !playerDead,
            health = health, maxHealth = maxHealth, stamina = stamina,
            hunger = hunger, thirst = thirst,
            flashlightOn = flashlightOn, flashlightBattery = flashlightBattery,
            isAiming = isAiming, isCrouching = isCrouching, isSprinting = isSprinting,
            isSliding = isSliding, isReloading = isReloading,
            reloadProgress = if (isReloading) (1f - reloadTimer / reloadTotal).coerceIn(0f, 1f) else 0f,
            inVehicle = activeVehicle != null,
            vehicleName = activeVehicle?.type?.displayName ?: "",
            vehicleSpeedKmh = ((activeVehicle?.speed ?: 0f) * 3.6f).toInt().let { abs(it) },
            vehicleHull = activeVehicle?.hull ?: 100f,
            vehicleMaxHull = activeVehicle?.maxHull ?: 100f,
            vehicleFuel = activeVehicle?.fuel ?: 100f,
            nearVehiclePrompt = nearVeh,
            nearSafeHousePrompt = nearCampfire(),
            currentWeaponId = spec.id,
            currentWeaponName = spec.name,
            magAmmo = if (spec.isExplosive) grenadeCount else magAmmoMap[spec.id] ?: 0,
            magSize = WeaponCatalog.upgradedMag(spec, lvl),
            reserveAmmo = if (spec.isExplosive) grenadeCount else reserveAmmoMap[spec.id] ?: 0,
            weaponUpgradeLevel = lvl,
            unlockedWeaponIds = unlockedWeapons.toSet(),
            weaponAmmoReserve = reserveAmmoMap.toMap(),
            weaponUpgradeLevels = upgradeMap.toMap(),
            medkits = medkits, rations = rations, waterBottles = waterBottles,
            fuelCans = fuelCans, scrap = scrap, grenadeCount = grenadeCount,
            regionName = region.name, regionDangerLevel = region.dangerLevel,
            playerX = playerX, playerZ = playerZ,
            playerYawDeg = (camYaw * 180f / PI.toFloat()),
            timeOfDayHours = timeOfDayHours, dayNumber = dayNumber, weather = weather,
            chapterIndex = chapterIndex, chapterTitle = ch.title,
            objectiveText = ch.objectiveText,
            objectiveProgress = objectiveProgress.coerceAtMost(ch.targetCount),
            objectiveTarget = ch.targetCount,
            objectiveX = ch.targetX, objectiveZ = ch.targetZ,
            distanceToObjective = distObj,
            kills = kills, headshots = headshots, score = score,
            hordeActive = hordeActive, hordeRemaining = hordeRemaining,
            bossHpFraction = boss?.let { (it.hp / it.maxHp).coerceIn(0f, 1f) } ?: 0f,
            bossName = boss?.type?.displayName ?: "",
            hitMarkerAlpha = hitMarkerAlpha, hitMarkerCrit = hitMarkerCrit,
            damageFlashAlpha = damageFlashAlpha,
            activeBanner = activeBanner, radioMessage = radioMessage,
            fps = footFpsSmoothed.toInt().coerceIn(1, 120),
            frameTimeMs = lastFrameTimeMs,
            drawCalls = lastDrawCalls,
            activeZombies = zombies.count { it.alive },
            memoryUsedMb = ((Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024)).toInt(),
            minimapEntities = mini,
            sideMissionText = StoryCatalog.sideMissions[sideMissionIdx]
        )
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return a + diff * t.coerceIn(0f, 1f)
    }
}

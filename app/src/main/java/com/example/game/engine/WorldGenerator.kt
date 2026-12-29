package com.example.game.engine

import com.example.game.data.LootType
import com.example.game.data.VehicleType
import com.example.game.data.WorldRegions
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class ColliderBox(
    val minX: Float, val maxX: Float,
    val minZ: Float, val maxZ: Float,
    val maxY: Float = 8f
) {
    fun contains(x: Float, z: Float, radius: Float = 0f): Boolean =
        x + radius > minX && x - radius < maxX && z + radius > minZ && z - radius < maxZ
}

data class VehicleSpawn(val type: VehicleType, val x: Float, val z: Float, val yaw: Float)
data class BarrelSpawn(val x: Float, val z: Float)
data class LootSpawn(val type: LootType, val x: Float, val z: Float)
data class CampfirePos(val x: Float, val z: Float)
data class LampPostPos(val x: Float, val z: Float)

data class GeneratedWorldData(
    val materialMeshes: Map<WorldMaterial, GpuMesh>,
    val shadowMesh: GpuMesh,
    val colliders: List<ColliderBox>,
    val vehicleSpawns: List<VehicleSpawn>,
    val barrelSpawns: List<BarrelSpawn>,
    val lootSpawns: List<LootSpawn>,
    val campfires: List<CampfirePos>,
    val lampPosts: List<LampPostPos>
)

object WorldGenerator {
    fun generateGpuWorld(): GeneratedWorldData {
        val builders = WorldMaterial.entries.associateWith { MeshBuilder(2048) }
        val shadowBuilder = MeshBuilder(512)
        fun m(mat: WorldMaterial) = builders.getValue(mat)

        val colliders = ArrayList<ColliderBox>(320)
        val vehicleSpawns = ArrayList<VehicleSpawn>()
        val barrelSpawns = ArrayList<BarrelSpawn>()
        val lootSpawns = ArrayList<LootSpawn>()
        val campfires = ArrayList<CampfirePos>()
        val lampPosts = ArrayList<LampPostPos>()
        val rng = Random(42077)

        fun addSolidCollider(cx: Float, cz: Float, w: Float, d: Float, h: Float = 8f) {
            colliders.add(ColliderBox(cx - w * 0.5f, cx + w * 0.5f, cz - d * 0.5f, cz + d * 0.5f, h))
        }

        fun addModernBuilding(cx: Float, cz: Float, w: Float, h: Float, d: Float, tintHex: Long = 0xFFD8D6D0L) {
            // Ground-floor storefront podium + protruding steel awning canopy
            val podH = (h * 0.28f).coerceIn(4.2f, 6.2f)
            m(WorldMaterial.FACADE).addTexturedBuildingWalls(cx, cz, w + 0.9f, podH, d + 0.9f, tintHex, 10.5f, baseY = 0f)
            m(WorldMaterial.METAL).addBox(cx, podH + 0.22f, cz, w + 2.4f, 0.36f, d + 2.4f, 0xFF3E454C)
            // Recessed main tower shaft starts cleanly at podH (zero overlapping walls with podium!)
            m(WorldMaterial.FACADE).addTexturedBuildingWalls(cx, cz, w, h, d, tintHex, 10.5f, baseY = podH + 0.02f)
            // Penthouse crown setback on taller skyscrapers starts cleanly at h
            if (h >= 20f) {
                val crownH = 3.8f
                m(WorldMaterial.FACADE).addTexturedBuildingWalls(cx, cz, w * 0.66f, h + crownH, d * 0.66f, tintHex, 9.5f, baseY = h + 0.04f)
                m(WorldMaterial.CONCRETE).addBox(cx, h + crownH + 0.3f, cz, w * 0.68f + 0.4f, 0.6f, d * 0.68f + 0.4f, 0xFF8C8E89)
                // Exterior steel fire-escape balconies along street-facing edge
                val sideX = if (cx < 0f) cx + w * 0.5f + 0.65f else cx - w * 0.5f - 0.65f
                var fy = 7.5f
                while (fy < h - 3f) {
                    m(WorldMaterial.METAL).addBox(sideX, fy, cz, 1.1f, 0.14f, d * 0.55f, 0xFF343B42)
                    m(WorldMaterial.METAL).addBox(sideX, fy + 0.55f, cz, 1.1f, 0.08f, d * 0.55f, 0xFF282E34)
                    fy += 5.5f
                }
                // Rooftop water tower on steel stilts + antenna spire
                val wx = cx - w * 0.18f; val wz = cz + d * 0.16f
                m(WorldMaterial.WOOD).addCylinder(wx, h + 1.8f, wz, 1.3f, 1.3f, 2.4f, 8, 0xFF5D4B3B)
                m(WorldMaterial.METAL).addCylinder(wx, h + 4.2f, wz, 1.45f, 0.15f, 1.2f, 8, 0xFF42484E)
                m(WorldMaterial.METAL).addCylinder(cx, h + crownH + 0.62f, cz, 0.14f, 0.05f, 9.0f, 6, 0xFF6A7075)
                // Subtle glowing amber rooftop aviation beacon
                m(WorldMaterial.SOLID).addBox(cx, h + crownH + 9.8f, cz, 0.35f, 0.35f, 0.35f, 0xFFEF4444)
            }
            // Concrete roof slab, parapet ledge & AC boxes (offset above wall top to avoid Z-fighting)
            m(WorldMaterial.CONCRETE).addBox(cx, h + 0.34f, cz, w + 0.5f, 0.64f, d + 0.5f, 0xFF8C8E89)
            m(WorldMaterial.CONCRETE).addBox(cx + w * 0.2f, h + 1.26f, cz - d * 0.18f, 2.2f, 1.2f, 2.2f, 0xFF7D807E)
            // Soft cast shadow placed in dedicated alpha-blended offset shadow pass
            val shLen = (h * 0.72f).coerceIn(8f, 28f)
            shadowBuilder.addGroundPlane(
                cx + w * 0.48f, cz - d * 0.5f + 2f,
                cx + w * 0.48f + shLen, cz + d * 0.5f + 5.5f,
                0.08f, 0xFF0A0D10, 0f, 0f, 1f, 1f
            )
            addSolidCollider(cx, cz, w + 0.9f, d + 0.9f, h)
        }

        fun addHouse(cx: Float, cz: Float, w: Float, h: Float, d: Float, wallHex: Long, roofHex: Long) {
            m(WorldMaterial.CONCRETE).addBox(cx, h * 0.5f, cz, w, h, d, wallHex, 0.22f)
            m(WorldMaterial.WOOD).addSlopedRoof(cx, h, cz, w, 2.3f, d, roofHex)
            m(WorldMaterial.WOOD).addBox(cx, 1.25f, cz + d * 0.5f + 0.06f, 1.25f, 2.3f, 0.12f, 0xFF5A402E)
            m(WorldMaterial.METAL).addBox(cx - w * 0.28f, h * 0.55f, cz + d * 0.5f + 0.06f, 1.4f, 1.3f, 0.12f, 0xFF28343E)
            m(WorldMaterial.METAL).addBox(cx + w * 0.28f, h * 0.55f, cz + d * 0.5f + 0.06f, 1.4f, 1.3f, 0.12f, 0xFF28343E)
            addSolidCollider(cx, cz, w, d, h)
        }

        fun addStreetLamp(x: Float, z: Float, armDirZ: Float) {
            m(WorldMaterial.METAL).addCylinder(x, 0f, z, 0.15f, 0.11f, 7.2f, 6, 0xFF424A50)
            m(WorldMaterial.METAL).addBox(x, 7.05f, z + armDirZ * 1.1f, 0.22f, 0.16f, 2.4f, 0xFF424A50)
            m(WorldMaterial.SOLID).addBox(x, 6.90f, z + armDirZ * 2.0f, 0.45f, 0.12f, 0.65f, 0xFFFFD885)
            lampPosts.add(LampPostPos(x, z + armDirZ * 2.0f))
        }

        fun addUtilityPole(x: Float, z: Float) {
            m(WorldMaterial.WOOD).addCylinder(x, 0f, z, 0.18f, 0.14f, 9.2f, 6, 0xFF5D4632)
            m(WorldMaterial.WOOD).addBox(x, 8.2f, z, 2.8f, 0.18f, 0.18f, 0xFF523E2D)
            m(WorldMaterial.METAL).addBox(x, 7.5f, z + 0.35f, 0.55f, 0.85f, 0.55f, 0xFF4F555B) // transformer drum
        }

        fun addTrafficSignal(x: Float, z: Float, redLit: Boolean) {
            m(WorldMaterial.METAL).addCylinder(x, 0f, z, 0.18f, 0.15f, 6.2f, 6, 0xFF3E4448)
            m(WorldMaterial.METAL).addBox(x + 2.4f, 5.9f, z, 5.2f, 0.22f, 0.22f, 0xFF3E4448)
            m(WorldMaterial.METAL).addBox(x + 3.8f, 5.5f, z, 0.48f, 1.25f, 0.42f, 0xFF232629)
            m(WorldMaterial.SOLID).addBox(
                x + 3.8f, if (redLit) 5.85f else 5.5f, z + 0.23f, 0.28f, 0.28f, 0.08f,
                if (redLit) 0xFFEF4444 else 0xFFF59E0B
            )
        }

        fun addWreckedCar(x: Float, z: Float, yawDeg: Float, bodyHex: Long) {
            val rad = yawDeg * PI.toFloat() / 180f
            val c = cos(rad); val s = sin(rad)
            // Compact wrecked chassis + roof + wheels oriented cleanly along axis
            val isEW = abs(c) > 0.7f
            val sx = if (isEW) 4.4f else 2.0f
            val sz = if (isEW) 2.0f else 4.4f
            m(WorldMaterial.METAL).addBox(x, 0.58f, z, sx, 0.68f, sz, bodyHex)
            m(WorldMaterial.METAL).addBox(x, 1.15f, z, sx * 0.56f, 0.52f, sz * 0.86f, 0xFF2D3338)
            // Wheels
            val wx = if (isEW) 1.35f else 0.96f
            val wz = if (isEW) 0.96f else 1.35f
            m(WorldMaterial.CONCRETE).addBox(x - wx, 0.30f, z - wz, 0.52f, 0.56f, 0.30f, 0xFF1A1C1E)
            m(WorldMaterial.CONCRETE).addBox(x + wx, 0.30f, z - wz, 0.52f, 0.56f, 0.30f, 0xFF1A1C1E)
            m(WorldMaterial.CONCRETE).addBox(x - wx, 0.30f, z + wz, 0.52f, 0.56f, 0.30f, 0xFF1A1C1E)
            m(WorldMaterial.CONCRETE).addBox(x + wx, 0.30f, z + wz, 0.52f, 0.56f, 0.30f, 0xFF1A1C1E)
            addSolidCollider(x, z, sx, sz, 1.5f)
        }

        fun addBrokenBus(x: Float, z: Float, isNS: Boolean) {
            val sx = if (isNS) 2.65f else 10.6f
            val sz = if (isNS) 10.6f else 2.65f
            m(WorldMaterial.METAL).addBox(x, 1.48f, z, sx, 2.55f, sz, 0xFF6B6554)
            m(WorldMaterial.CONCRETE).addBox(x, 2.86f, z, sx * 0.96f, 0.25f, sz * 0.96f, 0xFF7D7B72) // roof
            // Dark shattered window band widened clearly outside bus shell to prevent Z-fighting
            m(WorldMaterial.SOLID).addBox(x, 1.88f, z, sx + 0.14f, 0.85f, sz * 0.84f, 0xFF18222B)
            // Front bumper
            m(WorldMaterial.CONCRETE).addBox(x, 0.45f, z + sz * 0.54f, sx * 0.98f, 0.38f, 0.24f, 0xFF282C30)
            // Bus wheels
            m(WorldMaterial.CONCRETE).addBox(x - sx * 0.50f, 0.45f, z - sz * 0.30f, 0.38f, 0.88f, 0.88f, 0xFF141618)
            m(WorldMaterial.CONCRETE).addBox(x + sx * 0.50f, 0.45f, z - sz * 0.30f, 0.38f, 0.88f, 0.88f, 0xFF141618)
            m(WorldMaterial.CONCRETE).addBox(x - sx * 0.50f, 0.45f, z + sz * 0.30f, 0.38f, 0.88f, 0.88f, 0xFF141618)
            m(WorldMaterial.CONCRETE).addBox(x + sx * 0.50f, 0.45f, z + sz * 0.30f, 0.38f, 0.88f, 0.88f, 0xFF141618)
            addSolidCollider(x, z, sx, sz, 3.0f)
        }

        fun addPineTree(cx: Float, cz: Float, scale: Float, seed: Int) {
            val trunkH = 3.2f * scale
            m(WorldMaterial.WOOD).addCylinder(cx, 0f, cz, 0.36f * scale, 0.22f * scale, trunkH, 6, 0xFF6A5440)
            val tint = if (seed % 2 == 0) 0xFF9AB08E else 0xFF8AA482
            m(WorldMaterial.FOLIAGE).addCylinder(cx, trunkH * 0.65f, cz, 2.8f * scale, 0.38f * scale, 4.0f * scale, 7, tint)
            m(WorldMaterial.FOLIAGE).addCylinder(cx, trunkH * 1.35f, cz, 2.15f * scale, 0.28f * scale, 3.6f * scale, 7, tint)
            m(WorldMaterial.FOLIAGE).addCylinder(cx, trunkH * 2.0f, cz, 1.35f * scale, 0.08f, 3.0f * scale, 6, tint)
            addSolidCollider(cx, cz, 1.0f * scale, 1.0f * scale, 7f)
        }

        // ─── 1. TEXTURED BASE GROUND (Real mipmapped dead grass & soil across entire world) ───
        val half = WorldRegions.WORLD_HALF_SIZE + 40f
        m(WorldMaterial.GROUND).addGroundPlane(-half, -half, half, half, 0f, 0xFF9A9C92, 0f, 0f, 52f, 52f)
        // River water channel along outer boundaries (above ground plane to avoid occlusion/Z-fighting)
        m(WorldMaterial.SOLID).addGroundPlane(-360f, 250f, 360f, 360f, 0.045f, 0xFF1F384A, 0f, 0f, 1f, 1f)
        m(WorldMaterial.SOLID).addGroundPlane(-360f, -360f, -298f, 249.9f, 0.045f, 0xFF1F384A, 0f, 0f, 1f, 1f)

        // ─── 2. NON-OVERLAPPING PHOTOGRAPHIC ASPHALT ROADS + MARKINGS + SPLIT SIDEWALKS ───
        // Main North-South Avenue (single continuous sheet at y=0.06f)
        m(WorldMaterial.ROAD_MARKED).addGroundPlane(-7.5f, -252f, 7.5f, 195f, 0.06f, 0xFFCCCCCC, 0f, 0f, 1f, 32f)
        // Raised concrete sidewalks flanking N-S road (top at y=0.28f; split around E-W roads cleanly)
        m(WorldMaterial.SIDEWALK).addBox(-10.8f, 0.14f, -70f, 6.2f, 0.28f, 114f, 0xFFB8BAB2, 0.3f)
        m(WorldMaterial.SIDEWALK).addBox(-10.8f, 0.14f, 99f, 6.2f, 0.28f, 178f, 0xFFB8BAB2, 0.3f)
        m(WorldMaterial.SIDEWALK).addBox(-10.8f, 0.14f, -197f, 6.2f, 0.28f, 109f, 0xFFB8BAB2, 0.3f)
        m(WorldMaterial.SIDEWALK).addBox(10.8f, 0.14f, -70f, 6.2f, 0.28f, 114f, 0xFFB8BAB2, 0.3f)
        m(WorldMaterial.SIDEWALK).addBox(10.8f, 0.14f, 99f, 6.2f, 0.28f, 178f, 0xFFB8BAB2, 0.3f)
        m(WorldMaterial.SIDEWALK).addBox(10.8f, 0.14f, -197f, 6.2f, 0.28f, 109f, 0xFFB8BAB2, 0.3f)

        // Main East-West Boulevard (split strictly around N-S avenue & Eastern arterial — zero overlap!)
        m(WorldMaterial.ASPHALT).addGroundPlane(-165f, -7.5f, -7.55f, 7.5f, 0.06f, 0xFFCCCCCC, 0f, 0f, 13f, 1.5f)
        m(WorldMaterial.ASPHALT).addGroundPlane(7.55f, -7.5f, 99.95f, 7.5f, 0.06f, 0xFFCCCCCC, 0f, 0f, 8f, 1.5f)
        m(WorldMaterial.ASPHALT).addGroundPlane(114.05f, -7.5f, 198f, 7.5f, 0.06f, 0xFFCCCCCC, 0f, 0f, 7f, 1.5f)

        // Faded crosswalk stripes clearly lifted 5cm above asphalt (y=0.11f)
        for (i in -3..3) {
            m(WorldMaterial.CONCRETE).addGroundPlane(i * 1.9f - 0.5f, -11.5f, i * 1.9f + 0.5f, -8.2f, 0.11f, 0xFFC8C5B8, 0f, 0f, 1f, 1f)
            m(WorldMaterial.CONCRETE).addGroundPlane(i * 1.9f - 0.5f, 8.2f, i * 1.9f + 0.5f, 11.5f, 0.11f, 0xFFC8C5B8, 0f, 0f, 1f, 1f)
        }
        // Raised sidewalks along E-W avenue (stopped outside N-S sidewalk edges — zero corner overlap!)
        m(WorldMaterial.SIDEWALK).addBox(-89.5f, 0.14f, -10.5f, 150f, 0.28f, 5.2f, 0xFFB8BAB2, 0.3f)
        m(WorldMaterial.SIDEWALK).addBox(-89.5f, 0.14f, 10.5f, 150f, 0.28f, 5.2f, 0xFFB8BAB2, 0.3f)
        m(WorldMaterial.SIDEWALK).addBox(56.8f, 0.14f, -10.5f, 85f, 0.28f, 5.2f, 0xFFB8BAB2, 0.3f)
        m(WorldMaterial.SIDEWALK).addBox(56.8f, 0.14f, 10.5f, 85f, 0.28f, 5.2f, 0xFFB8BAB2, 0.3f)
        m(WorldMaterial.SIDEWALK).addBox(156f, 0.14f, -10.5f, 83f, 0.28f, 5.2f, 0xFFB8BAB2, 0.3f)
        m(WorldMaterial.SIDEWALK).addBox(156f, 0.14f, 10.5f, 83f, 0.28f, 5.2f, 0xFFB8BAB2, 0.3f)

        // Northern Crossroad (split cleanly around N-S avenue & Eastern arterial)
        m(WorldMaterial.ASPHALT).addGroundPlane(-135f, -142f, -7.55f, -128f, 0.06f, 0xFFCCCCCC, 0f, 0f, 11f, 1.2f)
        m(WorldMaterial.ASPHALT).addGroundPlane(7.55f, -142f, 99.95f, -128f, 0.06f, 0xFFCCCCCC, 0f, 0f, 8f, 1.2f)
        m(WorldMaterial.ASPHALT).addGroundPlane(114.05f, -142f, 165f, -128f, 0.06f, 0xFFCCCCCC, 0f, 0f, 4.5f, 1.2f)
        // Eastern Arterial
        m(WorldMaterial.ROAD_MARKED).addGroundPlane(100f, -165f, 114f, 145f, 0.06f, 0xFFCCCCCC, 0f, 0f, 1f, 24f)

        // ─── 3. ST. MERCY HOSPITAL + IMMEDIATE HERO CITY VISTA (Frame 1 richness!) ───
        addModernBuilding(-24f, -28f, 22f, 16f, 16f, 0xFFE6ECEB)
        addModernBuilding(24f, -28f, 20f, 22f, 16f, 0xFFD2D4D0)
        // Tall skyline flanking the avenue behind the hospital
        addModernBuilding(-26f, -54f, 18f, 34f, 16f, 0xFFBFC4C8)
        addModernBuilding(26f, -58f, 18f, 38f, 18f, 0xFFBCC0C4)
        addModernBuilding(-28f, 28f, 16f, 18f, 14f, 0xFFCFC8C0)
        addModernBuilding(28f, 28f, 16f, 14f, 14f, 0xFFC7C4BE)
        // Hospital red quarantine cross offset clearly in front of facade wall (z=-19.4f)
        m(WorldMaterial.SOLID).addBox(-24f, 10.5f, -19.38f, 1.2f, 4.2f, 0.25f, 0xFFD93025)
        m(WorldMaterial.SOLID).addBox(-24f, 10.5f, -19.28f, 4.2f, 1.2f, 0.25f, 0xFFD93025)
        // Streetlights, traffic signals & electricity poles lining spawn boulevard!
        for (sz in listOf(-46f, -24f, -2f, 20f, 42f)) {
            addStreetLamp(-10.2f, sz, 1f)
            addStreetLamp(10.2f, sz - 10f, -1f)
        }
        addTrafficSignal(-9.5f, -12.5f, redLit = true)
        addTrafficSignal(9.5f, 12.5f, redLit = false)
        for (pz in listOf(-58f, -32f, -4f, 24f)) {
            addUtilityPole(-13.6f, pz)
        }
        // Hanging overhead catenary power cables between utility poles
        val poleZs = listOf(-58f, -32f, -4f, 24f)
        for (i in 0 until poleZs.lastIndex) {
            val z0 = poleZs[i]; val z1 = poleZs[i + 1]
            val segs = 6
            for (s in 0 until segs) {
                val t0 = s.toFloat() / segs; val t1 = (s + 1).toFloat() / segs
                val zz = (z0 + (z1 - z0) * (t0 + t1) * 0.5f)
                val sag = kotlin.math.sin((t0 + t1) * 0.5f * PI.toFloat()) * 1.15f
                m(WorldMaterial.METAL).addBox(-14.3f, 8.15f - sag, zz, 0.06f, 0.06f, (z1 - z0) / segs + 0.1f, 0xFF1A1D20)
                m(WorldMaterial.METAL).addBox(-12.9f, 8.15f - sag, zz, 0.06f, 0.06f, (z1 - z0) / segs + 0.1f, 0xFF1A1D20)
            }
        }
        // Roadside debris, abandoned furniture, pallets & broken glass rubble
        m(WorldMaterial.WOOD).addBox(-11.8f, 0.25f, 4.5f, 1.4f, 0.35f, 1.4f, 0xFF6E573F)
        m(WorldMaterial.WOOD).addBox(-11.5f, 0.58f, 4.8f, 1.2f, 0.28f, 1.2f, 0xFF624D38)
        m(WorldMaterial.CONCRETE).addBox(12.2f, 0.45f, -4.5f, 1.6f, 0.9f, 1.6f, 0xFF8C8E89) // planter
        m(WorldMaterial.FOLIAGE).addGrassClump(12.2f, -4.5f, 1.1f, 0xFF6C8A58)
        m(WorldMaterial.SOLID).addBox(-3.6f, 0.35f, 6.2f, 0.35f, 0.7f, 0.35f, 0xFFEA580C) // traffic cone
        m(WorldMaterial.SOLID).addBox(-2.8f, 0.35f, 2.4f, 0.35f, 0.7f, 0.35f, 0xFFEA580C)
        m(WorldMaterial.SOLID).addBox(2.8f, 0.35f, -14.8f, 0.35f, 0.7f, 0.35f, 0xFFEA580C)
        // Broken city bus & wrecked abandoned cars right on the avenue!
        addBrokenBus(4.0f, -34f, isNS = true)
        shadowBuilder.addGroundPlane(5.2f, -39.5f, 11.4f, -28.0f, 0.08f, 0xFF0A0D10, 0f, 0f, 1f, 1f)
        addWreckedCar(-4.2f, -18f, 0f, 0xFF6B322C)
        addWreckedCar(4.2f, -4f, 90f, 0xFF3E4A52)
        addWreckedCar(-4.6f, 24f, 90f, 0xFF565E52)
        // Concrete jersey barriers & roadside dumpsters
        m(WorldMaterial.CONCRETE).addBox(-2.2f, 0.55f, 16f, 3.6f, 1.1f, 0.9f, 0xFF9A9C96)
        m(WorldMaterial.METAL).addBox(12.8f, 0.7f, -18f, 1.4f, 1.4f, 2.2f, 0xFF344B3C)
        // Spawn safe house campfire
        campfires.add(CampfirePos(-7.2f, 12.5f))
        m(WorldMaterial.CONCRETE).addCylinder(-7.2f, 0f, 12.5f, 0.95f, 0.8f, 0.32f, 7, 0xFF686B6E)

        // ─── 4. DOWNTOWN DISTRICT (Dense Ruined Modern Skyscrapers) ───
        val downtown = listOf(
            Triple(78f, -34f, 36f), Triple(132f, -34f, 44f), Triple(80f, 26f, 26f),
            Triple(134f, 28f, 38f), Triple(168f, -30f, 30f), Triple(168f, 26f, 24f),
            Triple(56f, 26f, 19f), Triple(56f, -26f, 25f)
        )
        for ((bx, bz, bh) in downtown) {
            addModernBuilding(bx, bz, 16f, bh, 15f, if (bx.toInt() % 2 == 0) 0xFFC8CCC8 else 0xFFD6CEC2)
        }
        addBrokenBus(92f, -1.5f, isNS = false)
        addWreckedCar(126f, 2.5f, 0f, 0xFF5A3B32)
        addStreetLamp(68f, -9.8f, 1f); addStreetLamp(116f, 9.8f, -1f); addStreetLamp(148f, -9.8f, 1f)

        // ─── 5. OAKRIDGE RESIDENTIAL (Pitched-Roof Suburban Houses) ───
        val houses = listOf(
            Triple(-72f, 24f, 0xFFB5ABA0L), Triple(-98f, 24f, 0xFF9EA69EL),
            Triple(-126f, 24f, 0xFFBA9E8EL), Triple(-74f, 54f, 0xFFA2ACB0L),
            Triple(-104f, 56f, 0xFFB5A496L), Triple(-132f, 52f, 0xFF969E92L),
            Triple(-76f, -26f, 0xFFB2A99EL), Triple(-106f, -28f, 0xFF9AA4A8L)
        )
        for ((i, h) in houses.withIndex()) {
            addHouse(h.first, h.second, 10.5f, 5.4f, 9f, h.third, if (i % 2 == 0) 0xFF4C3A32 else 0xFF3E464C)
        }

        // ─── 6. ASH CREEK VILLAGE (Survivor Settlement) ───
        addHouse(-92f, -158f, 9f, 4.6f, 8f, 0xFFA68F76, 0xFF4A3A2E)
        addHouse(-118f, -158f, 9f, 4.6f, 8f, 0xFF98826E, 0xFF43352B)
        addHouse(-118f, -116f, 8.5f, 4.2f, 7.5f, 0xFFA0907E, 0xFF4E3F33)
        addHouse(-72f, -114f, 10f, 6.2f, 14f, 0xFFB2ACA2, 0xFF42454A)
        campfires.add(CampfirePos(-104f, -135f))
        m(WorldMaterial.CONCRETE).addCylinder(-104f, 0f, -135f, 1.15f, 0.95f, 0.36f, 7, 0xFF686A6C)
        m(WorldMaterial.WOOD).addBox(-104f, 1.0f, -148f, 16f, 2.0f, 0.9f, 0xFF8C6E4E)
        addSolidCollider(-104f, -148f, 16f, 0.9f, 2f)

        // ─── 7. FORT VANCE MILITARY BASE ───
        addModernBuilding(148f, -178f, 28f, 10f, 14f, 0xFFAEB4A0)
        addModernBuilding(176f, -152f, 12f, 8f, 20f, 0xFFA4AA98)
        m(WorldMaterial.CONCRETE).addBox(148f, 2.0f, -124f, 32f, 4.0f, 1.4f, 0xFF8E948C)
        addSolidCollider(148f, -124f, 32f, 1.4f, 4f)
        m(WorldMaterial.CONCRETE).addBox(122f, 2.0f, -158f, 1.4f, 4.0f, 38f, 0xFF8E948C)
        addSolidCollider(122f, -158f, 1.4f, 38f, 4f)
        m(WorldMaterial.ASPHALT).addGroundPlane(134f, -162f, 162f, -136f, 0.06f, 0xFFBBBBBB, 0f, 0f, 2f, 2f)
        m(WorldMaterial.SOLID).addGroundPlane(142f, -150f, 154f, -148f, 0.11f, 0xFFD9B236, 0f, 0f, 1f, 1f)

        // ─── 8. REDLINE INDUSTRIAL FACTORY ───
        addModernBuilding(138f, 114f, 30f, 14f, 18f, 0xFFC0A08E)
        addModernBuilding(168f, 146f, 18f, 11f, 22f, 0xFFB09A8E)
        m(WorldMaterial.METAL).addCylinder(126f, 0f, 152f, 2.2f, 1.35f, 30f, 10, 0xFF6B5D54)
        m(WorldMaterial.METAL).addCylinder(136f, 0f, 152f, 2.2f, 1.35f, 30f, 10, 0xFF6B5D54)
        m(WorldMaterial.METAL).addBox(112f, 1.4f, 134f, 3.0f, 2.8f, 8.2f, 0xFF9C4634)
        addSolidCollider(112f, 134f, 3.0f, 8.2f, 2.8f)
        m(WorldMaterial.METAL).addBox(118f, 1.4f, 140f, 3.0f, 2.8f, 8.2f, 0xFF3E6278)
        addSolidCollider(118f, 140f, 3.0f, 8.2f, 2.8f)

        // ─── 9. DEAD HIGHWAY WRECKS & RESEARCH LAB BUNKER ───
        addBrokenBus(2.5f, -96f, isNS = true)
        addWreckedCar(-4.2f, -112f, 90f, 0xFF564B44)
        addWreckedCar(4.2f, -124f, 90f, 0xFF3F4C54)
        addModernBuilding(-16f, -258f, 32f, 12f, 14f, 0xFFB8C4C8)
        m(WorldMaterial.CONCRETE).addBox(-42f, 2.2f, -236f, 2.0f, 4.4f, 28f, 0xFF8C9498)
        addSolidCollider(-42f, -236f, 2.0f, 28f, 4.4f)
        m(WorldMaterial.CONCRETE).addBox(10f, 2.2f, -236f, 2.0f, 4.4f, 28f, 0xFF8C9498)
        addSolidCollider(10f, -236f, 2.0f, 28f, 4.4f)
        m(WorldMaterial.SOLID).addBox(-16f, 5.2f, -250.8f, 12f, 1.2f, 0.4f, 0xFFF59E0B)

        // ─── 10. BLACKWOOD FOREST, GRASS TUFTS & BUSHES ───
        for (i in 0 until 85) {
            val fx = -260f + rng.nextFloat() * 130f
            val fz = -90f + rng.nextFloat() * 175f
            if (abs(fz) < 15f) continue
            addPineTree(fx, fz, 0.9f + rng.nextFloat() * 0.65f, i)
        }
        // Roadside grass clumps & overgrown weeds breaking up flat curbs/asphalt!
        for (i in 0 until 220) {
            val gx = -120f + rng.nextFloat() * 260f
            val gz = -160f + rng.nextFloat() * 260f
            m(WorldMaterial.FOLIAGE).addGrassClump(gx, gz, 0.7f + rng.nextFloat() * 0.85f, if (i % 3 == 0) 0xFF9EA274 else 0xFF7D9268)
        }
        // Extra hero grass clumps along spawn sidewalks & asphalt cracks
        for (i in 0 until 45) {
            val side = if (i % 2 == 0) -8.2f else 8.2f
            m(WorldMaterial.FOLIAGE).addGrassClump(side + (rng.nextFloat() - 0.5f) * 3f, -45f + i * 2.1f, 0.85f, 0xFF8EA06E)
        }
        // Mountain peaks forming finite natural boundary
        val peaks = 44
        for (i in 0 until peaks) {
            val a = i.toFloat() / peaks * 2f * PI.toFloat()
            val rxP = cos(a) * 316f
            val rzP = sin(a) * 316f
            val rad = 28f + (i % 4) * 7f
            val ht = 28f + (i % 5) * 9f
            m(WorldMaterial.CONCRETE).addCylinder(rxP, -1f, rzP, rad, rad * 0.36f, ht, 7, if (i % 2 == 0) 0xFF6B7074 else 0xFF767B7E)
        }

        // ─── VEHICLES, BARRELS & LOOT ───
        vehicleSpawns.addAll(
            listOf(
                VehicleSpawn(VehicleType.SUV, 14f, 15f, 1.57f),
                VehicleSpawn(VehicleType.POLICE, 42f, 3f, 1.57f),
                VehicleSpawn(VehicleType.SPORTS, 118f, -12f, 0f),
                VehicleSpawn(VehicleType.PICKUP, -84f, -135f, 1.57f),
                VehicleSpawn(VehicleType.MOTORCYCLE, 108f, 120f, 3.14f),
                VehicleSpawn(VehicleType.MILITARY_JEEP, 134f, -140f, 3.14f),
                VehicleSpawn(VehicleType.ARMORED_APC, 156f, -142f, 3.14f),
                VehicleSpawn(VehicleType.PICKUP, -44f, 3f, 1.57f)
            )
        )
        listOf(
            -6f to -14f, 16f to -12f, 24f to 4f, 92f to -16f, 116f to 16f,
            122f to 124f, 132f to 126f, 146f to 132f, -98f to -144f, 138f to -130f,
            -12f to -228f, -24f to -228f, -6f to -94f, 6f to -118f
        ).forEach { (bx, bz) -> barrelSpawns.add(BarrelSpawn(bx, bz)) }

        listOf(
            LootSpawn(LootType.AMMO, 8f, -8f), LootSpawn(LootType.MEDKIT, -12f, -6f),
            LootSpawn(LootType.FOOD, 14f, 6f), LootSpawn(LootType.WATER, -22f, 8f),
            LootSpawn(LootType.FUEL, 26f, 14f), LootSpawn(LootType.SCRAP, 64f, -6f),
            LootSpawn(LootType.AMMO, 102f, -22f), LootSpawn(LootType.WEAPON_DROP, 126f, -6f),
            LootSpawn(LootType.MEDKIT, -100f, -128f), LootSpawn(LootType.AMMO, 148f, -148f),
            LootSpawn(LootType.WEAPON_DROP, 142f, -162f), LootSpawn(LootType.MEDKIT, -16f, -214f),
            LootSpawn(LootType.AMMO, -6f, -218f), LootSpawn(LootType.FUEL, -4f, -138f)
        ).forEach { lootSpawns.add(it) }

        val meshes = builders.mapValues { (_, mb) -> mb.buildGpuMesh() }.filterValues { it.vertexCount > 0 }
        return GeneratedWorldData(meshes, shadowBuilder.buildGpuMesh(), colliders, vehicleSpawns, barrelSpawns, lootSpawns, campfires, lampPosts)
    }
}

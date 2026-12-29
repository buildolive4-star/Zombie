package com.example.game.data

import kotlin.math.hypot

data class WorldRegion(
    val id: String,
    val name: String,
    val centerX: Float,
    val centerZ: Float,
    val radius: Float,
    val dangerLevel: String,
    val mapColorHex: Long,
    val description: String
)

object WorldRegions {
    // Finite interconnected world playable radius (640m x 640m bounded by mountain cliffs & river)
    const val WORLD_HALF_SIZE = 320f
    const val PLAYABLE_LIMIT = 294f

    val regions = listOf(
        WorldRegion(
            "hospital", "ST. MERCY HOSPITAL", 0f, 0f, 52f, "LOW",
            0xFF38BDF8, "Quarantine epicenter & safe courtyard."
        ),
        WorldRegion(
            "downtown", "DOWNTOWN DISTRICT", 108f, -18f, 76f, "HIGH",
            0xFF64748B, "Skyscrapers, shattered shops & nests."
        ),
        WorldRegion(
            "residential", "OAKRIDGE SUBURBS", -96f, 22f, 66f, "MEDIUM",
            0xFF78716C, "Quiet houses hiding loot and crawlers."
        ),
        WorldRegion(
            "village", "ASH CREEK VILLAGE", -104f, -135f, 68f, "MEDIUM",
            0xFF4ADE80, "Survivor settlement with safe campfire."
        ),
        WorldRegion(
            "forest", "BLACKWOOD FOREST", -182f, -15f, 82f, "MEDIUM",
            0xFF22C55E, "Dense pines, mist & ambushing runners."
        ),
        WorldRegion(
            "highway", "DEAD HIGHWAY", 16f, -130f, 80f, "HIGH",
            0xFFF59E0B, "Wrecked overpass choked with infected."
        ),
        WorldRegion(
            "military", "FORT VANCE BASE", 148f, -158f, 74f, "EXTREME",
            0xFFEF4444, "Bunkers, armored vehicles & heavy arms."
        ),
        WorldRegion(
            "factory", "REDLINE FACTORY", 136f, 134f, 74f, "HIGH",
            0xFFFB923C, "Fuel drums, smokestacks & volatile hives."
        ),
        WorldRegion(
            "lab", "RESEARCH LAB", -16f, -238f, 58f, "EXTREME",
            0xFFA855F7, "Underground bunker entrance & bio-vault."
        ),
        WorldRegion(
            "mountain", "IRON RIDGE PEAKS", -168f, 168f, 90f, "HIGH",
            0xFF94A3B8, "Towering boundary cliffs & river gorge."
        )
    )

    fun regionAt(x: Float, z: Float): WorldRegion {
        var best = regions.first()
        var bestScore = Float.MAX_VALUE
        for (r in regions) {
            val d = hypot(x - r.centerX, z - r.centerZ) / r.radius
            if (d < bestScore) {
                bestScore = d
                best = r
            }
        }
        return best
    }

    fun get(id: String): WorldRegion = regions.firstOrNull { it.id == id } ?: regions.first()
}

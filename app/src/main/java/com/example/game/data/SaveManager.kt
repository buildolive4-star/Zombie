package com.example.game.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class SaveManager(context: Context) {
    private val prefs = context.getSharedPreferences("dead_zone_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): GameSettings {
        val presetName = prefs.getString("gfx_preset", GraphicsPreset.MEDIUM.name) ?: GraphicsPreset.MEDIUM.name
        val preset = GraphicsPreset.entries.firstOrNull { it.name == presetName } ?: GraphicsPreset.MEDIUM
        return GameSettings(
            graphicsPreset = preset,
            cameraSensitivity = prefs.getFloat("cam_sens", 1.0f),
            invertY = prefs.getBoolean("invert_y", false),
            sfxEnabled = prefs.getBoolean("sfx", true),
            ambienceEnabled = prefs.getBoolean("ambience", true),
            autoFireAssist = prefs.getBoolean("auto_fire", true),
            targetFps60 = prefs.getBoolean("fps60", true),
            showPerfMonitor = prefs.getBoolean("perf_hud", true)
        )
    }

    fun saveSettings(settings: GameSettings) {
        prefs.edit()
            .putString("gfx_preset", settings.graphicsPreset.name)
            .putFloat("cam_sens", settings.cameraSensitivity)
            .putBoolean("invert_y", settings.invertY)
            .putBoolean("sfx", settings.sfxEnabled)
            .putBoolean("ambience", settings.ambienceEnabled)
            .putBoolean("auto_fire", settings.autoFireAssist)
            .putBoolean("fps60", settings.targetFps60)
            .putBoolean("perf_hud", settings.showPerfMonitor)
            .apply()
    }

    fun hasSave(): Boolean = prefs.contains("save_json")

    fun loadSave(): SaveSnapshot {
        val raw = prefs.getString("save_json", null) ?: return SaveSnapshot()
        return runCatching {
            val j = JSONObject(raw)
            val weaponsArr = j.optJSONArray("weapons") ?: JSONArray()
            val weapons = buildSet {
                for (i in 0 until weaponsArr.length()) add(weaponsArr.getString(i))
            }.ifEmpty { setOf("m9", "m4", "shotgun", "knife", "axe", "grenade") }
            val upgradesObj = j.optJSONObject("upgrades") ?: JSONObject()
            val upgrades = buildMap {
                val keys = upgradesObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, upgradesObj.optInt(k, 1))
                }
            }
            SaveSnapshot(
                hasSave = true,
                chapterIndex = j.optInt("chapterIndex", 0).coerceIn(0, StoryCatalog.chapters.lastIndex),
                dayNumber = j.optInt("dayNumber", 1),
                kills = j.optInt("kills", 0),
                headshots = j.optInt("headshots", 0),
                score = j.optInt("score", 0),
                health = j.optDouble("health", 100.0).toFloat(),
                hunger = j.optDouble("hunger", 100.0).toFloat(),
                thirst = j.optDouble("thirst", 100.0).toFloat(),
                scrap = j.optInt("scrap", 30),
                medkits = j.optInt("medkits", 2),
                rations = j.optInt("rations", 2),
                waterBottles = j.optInt("waterBottles", 2),
                fuelCans = j.optInt("fuelCans", 1),
                grenades = j.optInt("grenades", 4),
                unlockedWeapons = weapons,
                upgradeLevels = upgrades,
                playerX = j.optDouble("playerX", 0.0).toFloat(),
                playerZ = j.optDouble("playerZ", 10.0).toFloat(),
                timeOfDayHours = j.optDouble("timeOfDayHours", 16.5).toFloat()
            )
        }.getOrElse { SaveSnapshot() }
    }

    fun writeSave(snapshot: SaveSnapshot) {
        val j = JSONObject().apply {
            put("chapterIndex", snapshot.chapterIndex)
            put("dayNumber", snapshot.dayNumber)
            put("kills", snapshot.kills)
            put("headshots", snapshot.headshots)
            put("score", snapshot.score)
            put("health", snapshot.health.toDouble())
            put("hunger", snapshot.hunger.toDouble())
            put("thirst", snapshot.thirst.toDouble())
            put("scrap", snapshot.scrap)
            put("medkits", snapshot.medkits)
            put("rations", snapshot.rations)
            put("waterBottles", snapshot.waterBottles)
            put("fuelCans", snapshot.fuelCans)
            put("grenades", snapshot.grenades)
            put("weapons", JSONArray(snapshot.unlockedWeapons.toList()))
            val up = JSONObject()
            snapshot.upgradeLevels.forEach { (k, v) -> up.put(k, v) }
            put("upgrades", up)
            put("playerX", snapshot.playerX.toDouble())
            put("playerZ", snapshot.playerZ.toDouble())
            put("timeOfDayHours", snapshot.timeOfDayHours.toDouble())
        }
        prefs.edit().putString("save_json", j.toString()).apply()
    }

    fun clearSave() {
        prefs.edit().remove("save_json").apply()
    }
}

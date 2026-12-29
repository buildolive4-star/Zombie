package com.example.game.data

enum class ObjectiveKind {
    REACH_AREA,
    KILL_ZOMBIES,
    COLLECT_LOOT,
    HORDE_SURVIVE,
    DEFEAT_BOSS
}

data class StoryChapter(
    val number: Int,
    val title: String,
    val speaker: String,
    val briefing: String,
    val radioLine: String,
    val objectiveText: String,
    val kind: ObjectiveKind,
    val targetX: Float,
    val targetZ: Float,
    val targetCount: Int,
    val rewardScrap: Int,
    val unlockWeaponId: String? = null,
    val triggerHordeOnStart: Boolean = false,
    val spawnBoss: Boolean = false
)

object StoryCatalog {
    val chapters: List<StoryChapter> = listOf(
        StoryChapter(
            number = 1,
            title = "CODE BLACK",
            speaker = "COLE (SURVIVOR)",
            briefing = "You wake in St. Mercy Hospital's shattered courtyard as emergency sirens fade into rain. Your family left an evacuation note pointing toward Downtown.",
            radioLine = "Static... anyone out there? Clear the courtyard infected before moving east.",
            objectiveText = "Eliminate courtyard infected",
            kind = ObjectiveKind.KILL_ZOMBIES,
            targetX = 0f, targetZ = 0f, targetCount = 6,
            rewardScrap = 35, unlockWeaponId = "bat"
        ),
        StoryChapter(
            number = 2,
            title = "ASHEN STREETS",
            speaker = "MARA (RADIO)",
            briefing = "A survivor broadcast flickers from Downtown District. The main avenue is swarming with walkers and fast runners blocking the east checkpoint.",
            radioLine = "MARA: Stay low in Downtown. Grab the tactical carbine near the plaza and reach the intersection.",
            objectiveText = "Reach Downtown District",
            kind = ObjectiveKind.REACH_AREA,
            targetX = 104f, targetZ = -18f, targetCount = 1,
            rewardScrap = 50, unlockWeaponId = "scar"
        ),
        StoryChapter(
            number = 3,
            title = "SAFE HAVEN",
            speaker = "SGT. KOWALSKI",
            briefing = "Ash Creek Village is holding behind makeshift barricades—and a night-time horde just broke the northern fence.",
            radioLine = "KOWALSKI: Camp perimeter is failing! Put down the horde before they breach the fire!",
            objectiveText = "Survive the Ash Creek horde",
            kind = ObjectiveKind.HORDE_SURVIVE,
            targetX = -104f, targetZ = -135f, targetCount = 14,
            rewardScrap = 75, unlockWeaponId = "crossbow",
            triggerHordeOnStart = true
        ),
        StoryChapter(
            number = 4,
            title = "BROKEN CHAIN",
            speaker = "MARA (RADIO)",
            briefing = "An evacuation convoy stalled on Dead Highway before the bridges blew. Recover supplies and push north toward the armored checkpoint.",
            radioLine = "MARA: Look for military crates by the wrecked overpass. Armored units are still walking.",
            objectiveText = "Clear Dead Highway infected",
            kind = ObjectiveKind.KILL_ZOMBIES,
            targetX = 16f, targetZ = -130f, targetCount = 12,
            rewardScrap = 85, unlockWeaponId = "heavy44"
        ),
        StoryChapter(
            number = 5,
            title = "BLACKOUT PROTOCOL",
            speaker = "COMMAND BLACKBOX",
            briefing = "Fort Vance wasn't overrun—it was locked down from the inside. Reach the base helipad to uncover the outbreak directive.",
            radioLine = "ALERT: Directive Blackout active. Heavy weapons unlocked in Sector North-East.",
            objectiveText = "Infiltrate Fort Vance Base",
            kind = ObjectiveKind.REACH_AREA,
            targetX = 148f, targetZ = -158f, targetCount = 1,
            rewardScrap = 110, unlockWeaponId = "lmg"
        ),
        StoryChapter(
            number = 6,
            title = "INDUSTRIAL PLAGUE",
            speaker = "DR. REYES",
            briefing = "Volatile infected are breeding around Redline Factory's fuel tanks. Use red barrels and fire to purge the industrial hive.",
            radioLine = "REYES: Shoot the red fuel drums! Don't let those glowing Volatiles close the gap.",
            objectiveText = "Purge the factory horde",
            kind = ObjectiveKind.HORDE_SURVIVE,
            targetX = 136f, targetZ = 134f, targetCount = 16,
            rewardScrap = 130, unlockWeaponId = "flamethrower",
            triggerHordeOnStart = true
        ),
        StoryChapter(
            number = 7,
            title = "BENEATH THE ICE",
            speaker = "DR. REYES",
            briefing = "The Research Lab bunker holds the original viral samples—and the key to your missing family's evacuation flight manifest.",
            radioLine = "REYES: I'm pinned outside the northern bunker. Fight through the sniper lane and reach me!",
            objectiveText = "Reach the Research Lab Bunker",
            kind = ObjectiveKind.REACH_AREA,
            targetX = -16f, targetZ = -238f, targetCount = 1,
            rewardScrap = 160, unlockWeaponId = "sniper"
        ),
        StoryChapter(
            number = 8,
            title = "PATIENT ZERO",
            speaker = "DR. REYES",
            briefing = "The bunker vault opens. Patient Zero—an apex armored mutant—emerges beneath the storm. End this and decide the fate of the Dead Zone.",
            radioLine = "REYES: Aim for the head! Break its armor and drop Patient Zero!",
            objectiveText = "Defeat Patient Zero",
            kind = ObjectiveKind.DEFEAT_BOSS,
            targetX = -16f, targetZ = -224f, targetCount = 1,
            rewardScrap = 300, unlockWeaponId = "revolver",
            spawnBoss = true
        )
    )

    val sideMissions = listOf(
        "Scavenge 2 supply crates nearby",
        "Eliminate 8 infected with headshots or rifles",
        "Secure an abandoned vehicle on the road",
        "Reach the next military supply drop flare",
        "Purge Volatiles in Redline Industrial Yard"
    )
}

package com.example

import com.example.game.audio.SoundEngine
import com.example.game.engine.GameSimulation
import com.example.game.engine.GlbSkeletalModel
import com.example.game.engine.SurvivorAnimClips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SurvivorGlbAnimationTest {

    private fun locateSurvivorGlb(): File {
        val candidates = listOf(
            File("src/main/assets/survivor_animated.glb"),
            File("app/src/main/assets/survivor_animated.glb")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not find survivor_animated.glb in candidates: $candidates")
    }

    @Test
    fun test01_survivorGlbContainsAll15ExactClipsAndFitsEs30UniformBudget() {
        val bytes = locateSurvivorGlb().readBytes()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("GLB magic must be glTF", 0x46546C67, buf.int)
        assertEquals("GLB version must be 2", 2, buf.int)
        buf.int // total length

        val jsonLen = buf.int
        assertEquals("First chunk must be JSON", 0x4E4F534A, buf.int)
        val jsonStr = String(bytes, buf.position(), jsonLen, Charsets.UTF_8)

        val jointsMatch = Regex(""""skins"\s*:\s*\[\s*\{[^}]*"joints"\s*:\s*\[([^\]]+)\]""").find(jsonStr)
        assertTrue("GLB JSON must contain skin[0].joints", jointsMatch != null)
        val jointCount = jointsMatch!!.groupValues[1].split(",").count { it.trim().isNotEmpty() }
        assertTrue("Joint count $jointCount must fit MAX_JOINTS=${GlbSkeletalModel.MAX_JOINTS}", jointCount <= GlbSkeletalModel.MAX_JOINTS)

        val animSectionIdx = jsonStr.indexOf("\"animations\"")
        assertTrue("GLB JSON must contain animations section", animSectionIdx >= 0)
        val animSection = jsonStr.substring(animSectionIdx)

        assertEquals("SurvivorAnimClips.allNames must have 15 entries", 15, SurvivorAnimClips.allNames.size)
        for (expected in SurvivorAnimClips.allNames) {
            assertTrue(
                "Missing survivor GLB clip: $expected",
                animSection.contains("\"name\":\"$expected\"") || animSection.contains("\"name\": \"$expected\"")
            )
        }
    }

    @Test
    fun test02_playerLocomotionAndCombatTransitionsCoverAll15Animations() {
        val sim = GameSimulation(SoundEngine())
        sim.inputPaused = false
        val triggered = LinkedHashSet<String>()

        // 1. Idle
        repeat(10) { sim.stepFixed(1f / 60f) }
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.IDLE, sim.playerAnimClip)

        // 2. Aim (standing)
        sim.isAiming = true
        sim.stepFixed(1f / 60f)
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.AIM, sim.playerAnimClip)

        // 3. Walk (aiming + moving forward)
        sim.inputMoveY = 1f
        repeat(25) { sim.stepFixed(1f / 60f) }
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.WALK, sim.playerAnimClip)

        // 4. Walk Back (aiming + backward)
        sim.inputMoveY = -1f
        repeat(35) { sim.stepFixed(1f / 60f) }
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.WALK_BACK, sim.playerAnimClip)

        // 5. Strafe Left & Strafe Right (aiming + sideways)
        sim.inputMoveY = 0f
        sim.inputMoveX = -1f
        repeat(35) { sim.stepFixed(1f / 60f) }
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.STRAFE_LEFT, sim.playerAnimClip)

        sim.inputMoveX = 1f
        repeat(45) { sim.stepFixed(1f / 60f) }
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.STRAFE_RIGHT, sim.playerAnimClip)

        // 6. Run (release aim, move forward)
        sim.isAiming = false
        sim.inputMoveX = 0f
        sim.inputMoveY = 1f
        repeat(35) { sim.stepFixed(1f / 60f) }
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.RUN, sim.playerAnimClip)

        // 7. Sprint
        sim.isSprinting = true
        repeat(35) { sim.stepFixed(1f / 60f) }
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.SPRINT, sim.playerAnimClip)

        // 8. Crouch Walk & Crouch Idle
        sim.isSprinting = false
        sim.isCrouching = true
        repeat(25) { sim.stepFixed(1f / 60f) }
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.CROUCH_WALK, sim.playerAnimClip)

        sim.inputMoveY = 0f
        repeat(40) { sim.stepFixed(1f / 60f) }
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.CROUCH_IDLE, sim.playerAnimClip)

        // 9. Jump
        sim.isCrouching = false
        sim.jumpOrSlide()
        sim.stepFixed(1f / 60f)
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.JUMP, sim.playerAnimClip)

        // Land cleanly
        repeat(90) { sim.stepFixed(1f / 60f) }

        // 10. Shoot
        sim.tryFireWeapon()
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.SHOOT, sim.playerAnimClip)
        repeat(30) { sim.stepFixed(1f / 60f) }

        // 11. Reload
        sim.startReload()
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.RELOAD, sim.playerAnimClip)
        repeat(140) { sim.stepFixed(1f / 60f) }

        // 12. Hit React & Death
        sim.playPlayerAnim(SurvivorAnimClips.HIT_REACT, loop = false, lockSec = 0.42f, forceRestart = true)
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.HIT_REACT, sim.playerAnimClip)

        sim.playPlayerAnim(SurvivorAnimClips.DEATH, loop = false, lockSec = 2.5f, forceRestart = true)
        triggered.add(sim.playerAnimClip)
        assertEquals(SurvivorAnimClips.DEATH, sim.playerAnimClip)

        assertEquals("All 15 survivor animations must be covered", SurvivorAnimClips.allNames.toSet(), triggered)
    }
}

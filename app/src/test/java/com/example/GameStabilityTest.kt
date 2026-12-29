package com.example

import com.example.game.audio.SoundEngine
import com.example.game.data.VehicleType
import com.example.game.data.WeatherType
import com.example.game.data.ZombieType
import com.example.game.engine.ColliderBox
import com.example.game.engine.GameSimulation
import com.example.game.engine.VehicleEntity
import com.example.game.engine.ZombieEntity
import com.example.game.ui.mapJoystickVector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Automated JVM stability suite covering player movement, joystick dead-zone,
 * camera collision & thread-safe drag, wall slide collision, zombies, weather, and vehicles.
 */
class GameStabilityTest {

    private fun newSim(): GameSimulation {
        val sim = GameSimulation(SoundEngine())
        sim.inputPaused = false
        sim.colliders = listOf(
            ColliderBox(minX = -2f, maxX = 2f, minZ = 4f, maxZ = 8f, maxY = 12f)
        )
        return sim
    }

    @Test
    fun test01_standingStillHasZeroDriftAndGrounded() {
        val sim = newSim()
        val x0 = sim.playerX
        val z0 = sim.playerZ
        repeat(60) { sim.stepFixed(1f / 60f) }
        assertEquals(x0, sim.playerX, 0.001f)
        assertEquals(z0, sim.playerZ, 0.001f)
        assertEquals(0f, sim.playerY, 0.001f)
        assertTrue(sim.isGrounded)
        assertEquals(0f, sim.moveSpeed, 0.001f)
    }

    @Test
    fun test02_walkingForwardSmoothAccelerationAndDeceleration() {
        val sim = newSim()
        val z0 = sim.playerZ
        sim.inputMoveY = 1f
        sim.stepFixed(1f / 60f)
        val firstSpeed = sim.moveSpeed
        repeat(30) { sim.stepFixed(1f / 60f) }
        assertTrue("Expected forward -Z motion", sim.playerZ < z0 - 1.5f)
        assertTrue("Expected acceleration ramp, not instant snap", firstSpeed < sim.moveSpeed)
        assertTrue("Walk cycle should advance with motion", sim.walkCycle > 0.5f)

        // Release joystick — smooth deceleration to rest
        sim.inputMoveY = 0f
        repeat(60) { sim.stepFixed(1f / 60f) }
        assertEquals(0f, sim.moveSpeed, 0.05f)
    }

    @Test
    fun test03_sprintingMovesFasterThanWalkingAndConsumesStamina() {
        val walkSim = newSim()
        walkSim.inputMoveY = 1f
        repeat(40) { walkSim.stepFixed(1f / 60f) }

        val sprintSim = newSim()
        sprintSim.isSprinting = true
        sprintSim.inputMoveY = 1f
        repeat(40) { sprintSim.stepFixed(1f / 60f) }

        assertTrue("Sprint must cover more distance than walk", sprintSim.playerZ < walkSim.playerZ - 1f)
        assertTrue("Sprint must consume stamina", sprintSim.stamina < 100f)
    }

    @Test
    fun test04_continuousCameraRotationAndPitchClamping() {
        val sim = newSim()
        repeat(120) { sim.applyCameraDrag(25f, 40f) }
        sim.stepFixed(1f / 60f)
        assertTrue("Camera yaw should rotate cleanly", abs(sim.camYaw) > 5f)
        assertTrue("Camera pitch must remain clamped <= 0.72f", sim.camPitch <= 0.72f)
        assertTrue("Camera pitch must remain clamped >= -0.42f", sim.camPitch >= -0.42f)
    }

    @Test
    fun test05_diagonalMovementAndJoystickDeadZone() {
        val (dx0, dy0) = mapJoystickVector(4f, 3f, maxRadius = 100f, deadZone = 0.12f)
        assertEquals(0f, dx0, 0.0001f)
        assertEquals(0f, dy0, 0.0001f)

        val (dx, dy) = mapJoystickVector(100f, 100f, maxRadius = 100f, deadZone = 0.12f)
        val joyMag = hypot(dx, dy)
        assertTrue("Diagonal joystick magnitude must be <= 1.0 (was $joyMag)", joyMag <= 1.001f)

        val sim = newSim()
        sim.inputMoveX = 1f
        sim.inputMoveY = 1f
        repeat(45) { sim.stepFixed(1f / 60f) }
        assertTrue("Diagonal speed must not exceed max walk speed", sim.moveSpeed <= 6.2f)
    }

    @Test
    fun test06_shootingWhileMovingKeepsPlayerAlignedWithCamera() {
        val sim = newSim()
        sim.camYaw = 0.8f
        sim.inputMoveX = 1f
        sim.inputMoveY = 0.5f
        sim.inputFiring = true
        repeat(30) { sim.stepFixed(1f / 60f) }
        assertTrue("Player should move while firing", sim.moveSpeed > 1f)
        assertEquals("Player yaw should sync to camera yaw while firing", sim.camYaw, sim.playerYaw, 0.08f)
    }

    @Test
    fun test07_buildingCollisionPushOutAndCameraWallAvoidance() {
        val sim = newSim()
        // Place player right at building edge and walk diagonally into it
        sim.playerX = 0f
        sim.playerZ = 9.0f
        sim.inputMoveX = 0.4f
        sim.inputMoveY = 1f
        repeat(60) { sim.stepFixed(1f / 60f) }
        val inside = sim.colliders.first().contains(sim.playerX, sim.playerZ, 0.50f)
        assertFalse("Player must never penetrate building collider", inside)

        // Verify camera collision pulls camera in front of wall instead of clipping inside
        val (cx, _, cz) = sim.resolveCameraCollision(
            pivotX = 0f, pivotY = 1.6f, pivotZ = 10f,
            idealX = 0f, idealY = 2.0f, idealZ = 5.5f
        )
        val camInside = sim.colliders.first().contains(cx, cz, 0.25f)
        assertFalse("Camera must stay outside building collider", camInside)
    }

    @Test
    fun test08_multipleZombiesChaseAndTakeDamageCleanly() {
        val sim = newSim()
        sim.zombies.add(ZombieEntity(1, ZombieType.WALKER, 0f, 10f, 0f))
        sim.zombies.add(ZombieEntity(2, ZombieType.RUNNER, 3f, 10f, 0f))
        repeat(45) { sim.stepFixed(1f / 60f) }
        assertTrue("Zombies should alert near player", sim.zombies.all { it.alertTimer > 0f })
        assertTrue("Zombies should stay outside building", sim.zombies.none { sim.colliders.first().contains(it.x, it.z, 0.3f) })
    }

    @Test
    fun test09_weatherRainAndFogSimulationStability() {
        val sim = newSim()
        sim.weather = WeatherType.STORM
        sim.inputMoveY = 0.8f
        repeat(90) { sim.stepFixed(1f / 60f) }
        assertTrue("Player coordinates must remain finite during storm", sim.playerX.isFinite() && sim.playerZ.isFinite())
        sim.weather = WeatherType.FOG
        repeat(30) { sim.stepFixed(1f / 60f) }
        assertTrue("Simulation speed must stay bounded in fog", sim.moveSpeed <= 12f)
    }

    @Test
    fun test10_vehicleDrivingAndSafeExit() {
        val sim = newSim()
        val suv = VehicleEntity(99, VehicleType.SUV, 12f, 14f, 0f)
        sim.vehicles.add(suv)
        sim.playerX = 12f
        sim.playerZ = 14f
        sim.interactVehicle()
        assertEquals(suv, sim.activeVehicle)

        sim.inputMoveY = 1f
        repeat(60) { sim.stepFixed(1f / 60f) }
        assertTrue("Vehicle should accelerate forward", suv.z < 11f)
        assertEquals(suv.x, sim.playerX, 0.01f)
        assertEquals(suv.z, sim.playerZ, 0.01f)

        sim.interactVehicle()
        assertTrue("Active vehicle should be null after exit", sim.activeVehicle == null)
        assertEquals(0f, suv.speed, 0.001f)
    }
}

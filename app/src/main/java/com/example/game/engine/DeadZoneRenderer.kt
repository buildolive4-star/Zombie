package com.example.game.engine

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.data.StoryCatalog
import com.example.game.data.VehicleType
import com.example.game.data.WeatherType
import com.example.game.data.ZombieType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class DeadZoneRenderer(
    private val context: Context,
    private val sim: GameSimulation
) : GLSurfaceView.Renderer {

    private var worldProgram = 0
    private var skyProgram = 0
    private var particleProgram = 0
    private var skinnedProgram = 0

    private lateinit var textures: TextureManager
    private lateinit var worldData: GeneratedWorldData
    private lateinit var survivorRig: ArticulatedRig
    private lateinit var zombieNormalRig: ArticulatedRig
    private lateinit var zombieArmoredRig: ArticulatedRig
    private var zombieGlb: GlbSkeletalModel? = null
    private var survivorGlb: GlbSkeletalModel? = null
    private lateinit var vehicleMeshes: Map<VehicleType, GpuMesh>
    private lateinit var unitBox: GpuMesh
    private lateinit var skyDome: GpuMesh
    private val jointRowsBuf = FloatArray(GlbSkeletalModel.MAX_JOINTS * 12)
    private val visibleZombieCandidates = ArrayList<Pair<ZombieEntity, Float>>(64)

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val playerModelMatrix = FloatArray(16)
    private val partNodeMatrix = FloatArray(16)

    // Uniform locations
    private var uMVP = 0; private var uModel = 0; private var uTex = 0; private var uCamPos = 0
    private var uSunDir = 0; private var uSunColor = 0; private var uSkyColor = 0
    private var uHorizonColor = 0; private var uGroundColor = 0; private var uFogColor = 0
    private var uFogDensity = 0; private var uWetness = 0; private var uAmbientBoost = 0
    private var uTime = 0; private var uMatProps = 0; private var uTint = 0; private var uAlpha = 0
    private var uSpotOn = 0; private var uSpotPos = 0; private var uSpotDir = 0; private var uSpotColor = 0
    private var uFlashPos = 0; private var uFlashColor = 0; private var uFlashStrength = 0
    // Cached sky & particle uniforms (avoids glGetUniformLocation string lookups every frame)
    private var uSkyMvp = 0; private var uSkyZenith = 0; private var uSkyHorizon = 0
    private var uSkySunDir = 0; private var uSkySunGlow = 0; private var uSkyLightning = 0
    private var uParticleMvp = 0
    // Cached skeletal zombie shader uniforms
    private var uSkMvp = 0; private var uSkModel = 0; private var uSkJointRows = 0
    private var uSkTex = 0; private var uSkCamPos = 0; private var uSkSunDir = 0
    private var uSkSunColor = 0; private var uSkSkyColor = 0; private var uSkGroundColor = 0
    private var uSkFogColor = 0; private var uSkFogDensity = 0; private var uSkAmbientBoost = 0
    private var uSkZombieTint = 0; private var uSkHitFlash = 0
    private var uSkFlashPos = 0; private var uSkFlashColor = 0; private var uSkFlashStrength = 0

    // Dynamic line/particle buffer
    private val maxDynVerts = 2800
    private val dynData = FloatArray(maxDynVerts * 7)
    private lateinit var dynBuffer: FloatBuffer
    private var dynVao = 0; private var dynVbo = 0

    private val rainOffsets = FloatArray(520 * 3)
    private var animTime = 0f
    private var lastFrameNs = System.nanoTime()
    private var aspect = 1.77f
    private var camFov = 56f

    // Synchronized camera smoothing state (zero out-of-phase jitter!)
    private var smoothPivotX = 0f; private var smoothPivotY = 1.52f; private var smoothPivotZ = 14f
    private var smoothCamYaw = 0f; private var smoothCamPitch = 0.14f
    private var smoothCamDist = 5.2f; private var smoothCamHeight = 2.02f; private var smoothRightOff = 0.58f
    private var smoothAnimSpeed = 0f; private var smoothTorsoPitch = 0f
    private var camInitialized = false
    private val camPosArr = FloatArray(3)
    private val lookAtArr = FloatArray(3)
    private var menuOrbitAngle = 0f
    private var drawCalls = 0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glClearColor(0.08f, 0.10f, 0.13f, 1f)

        worldProgram = GlShaders.compileProgram(GlShaders.WORLD_VERT, GlShaders.WORLD_FRAG)
        skyProgram = GlShaders.compileProgram(GlShaders.SKY_VERT, GlShaders.SKY_FRAG)
        particleProgram = GlShaders.compileProgram(GlShaders.PARTICLE_VERT, GlShaders.PARTICLE_FRAG)
        skinnedProgram = GlShaders.compileProgram(GlShaders.SKINNED_VERT, GlShaders.SKINNED_FRAG)

        uMVP = GLES30.glGetUniformLocation(worldProgram, "uMVP")
        uModel = GLES30.glGetUniformLocation(worldProgram, "uModel")
        uTex = GLES30.glGetUniformLocation(worldProgram, "uTex")
        uCamPos = GLES30.glGetUniformLocation(worldProgram, "uCamPos")
        uSunDir = GLES30.glGetUniformLocation(worldProgram, "uSunDir")
        uSunColor = GLES30.glGetUniformLocation(worldProgram, "uSunColor")
        uSkyColor = GLES30.glGetUniformLocation(worldProgram, "uSkyColor")
        uHorizonColor = GLES30.glGetUniformLocation(worldProgram, "uHorizonColor")
        uGroundColor = GLES30.glGetUniformLocation(worldProgram, "uGroundColor")
        uFogColor = GLES30.glGetUniformLocation(worldProgram, "uFogColor")
        uFogDensity = GLES30.glGetUniformLocation(worldProgram, "uFogDensity")
        uWetness = GLES30.glGetUniformLocation(worldProgram, "uWetness")
        uAmbientBoost = GLES30.glGetUniformLocation(worldProgram, "uAmbientBoost")
        uTime = GLES30.glGetUniformLocation(worldProgram, "uTime")
        uMatProps = GLES30.glGetUniformLocation(worldProgram, "uMatProps")
        uTint = GLES30.glGetUniformLocation(worldProgram, "uTint")
        uAlpha = GLES30.glGetUniformLocation(worldProgram, "uAlpha")
        uSpotOn = GLES30.glGetUniformLocation(worldProgram, "uSpotOn")
        uSpotPos = GLES30.glGetUniformLocation(worldProgram, "uSpotPos")
        uSpotDir = GLES30.glGetUniformLocation(worldProgram, "uSpotDir")
        uSpotColor = GLES30.glGetUniformLocation(worldProgram, "uSpotColor")
        uFlashPos = GLES30.glGetUniformLocation(worldProgram, "uFlashPos")
        uFlashColor = GLES30.glGetUniformLocation(worldProgram, "uFlashColor")
        uFlashStrength = GLES30.glGetUniformLocation(worldProgram, "uFlashStrength")

        uSkyMvp = GLES30.glGetUniformLocation(skyProgram, "uMVP")
        uSkyZenith = GLES30.glGetUniformLocation(skyProgram, "uZenithColor")
        uSkyHorizon = GLES30.glGetUniformLocation(skyProgram, "uHorizonColor")
        uSkySunDir = GLES30.glGetUniformLocation(skyProgram, "uSunDir")
        uSkySunGlow = GLES30.glGetUniformLocation(skyProgram, "uSunGlowColor")
        uSkyLightning = GLES30.glGetUniformLocation(skyProgram, "uLightning")
        uParticleMvp = GLES30.glGetUniformLocation(particleProgram, "uMVP")

        uSkMvp = GLES30.glGetUniformLocation(skinnedProgram, "uMVP")
        uSkModel = GLES30.glGetUniformLocation(skinnedProgram, "uModel")
        uSkJointRows = GLES30.glGetUniformLocation(skinnedProgram, "uJointRows")
        uSkTex = GLES30.glGetUniformLocation(skinnedProgram, "uTex")
        uSkCamPos = GLES30.glGetUniformLocation(skinnedProgram, "uCamPos")
        uSkSunDir = GLES30.glGetUniformLocation(skinnedProgram, "uSunDir")
        uSkSunColor = GLES30.glGetUniformLocation(skinnedProgram, "uSunColor")
        uSkSkyColor = GLES30.glGetUniformLocation(skinnedProgram, "uSkyColor")
        uSkGroundColor = GLES30.glGetUniformLocation(skinnedProgram, "uGroundColor")
        uSkFogColor = GLES30.glGetUniformLocation(skinnedProgram, "uFogColor")
        uSkFogDensity = GLES30.glGetUniformLocation(skinnedProgram, "uFogDensity")
        uSkAmbientBoost = GLES30.glGetUniformLocation(skinnedProgram, "uAmbientBoost")
        uSkZombieTint = GLES30.glGetUniformLocation(skinnedProgram, "uZombieTint")
        uSkHitFlash = GLES30.glGetUniformLocation(skinnedProgram, "uHitFlash")
        uSkFlashPos = GLES30.glGetUniformLocation(skinnedProgram, "uFlashPos")
        uSkFlashColor = GLES30.glGetUniformLocation(skinnedProgram, "uFlashColor")
        uSkFlashStrength = GLES30.glGetUniformLocation(skinnedProgram, "uFlashStrength")

        textures = TextureManager(context)
        textures.loadAll()

        worldData = WorldGenerator.generateGpuWorld()
        sim.attachWorld(worldData)

        survivorRig = SculptedMeshes.buildSurvivorRig()
        zombieNormalRig = SculptedMeshes.buildZombieRig(armored = false)
        zombieArmoredRig = SculptedMeshes.buildZombieRig(armored = true)
        zombieGlb = GlbSkeletalModel.loadFromAssets(context, "zombie_girl.glb")
        survivorGlb = GlbSkeletalModel.loadFromAssets(context, "survivor_animated.glb")
        vehicleMeshes = VehicleType.entries.associateWith { SculptedMeshes.buildVehicleMesh(it) }
        unitBox = MeshBuilder.buildUnitBoxMesh()
        skyDome = MeshBuilder.buildSkyDomeMesh()

        dynBuffer = ByteBuffer.allocateDirect(maxDynVerts * 7 * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        val vao = IntArray(1); val vbo = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)
        dynVao = vao[0]; dynVbo = vbo[0]
        GLES30.glBindVertexArray(dynVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, dynVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, maxDynVerts * 7 * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 7 * 4, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, 7 * 4, 3 * 4)
        GLES30.glBindVertexArray(0)

        for (i in 0 until 520) {
            rainOffsets[i * 3] = (Random.nextFloat() - 0.5f) * 32f
            rainOffsets[i * 3 + 1] = Random.nextFloat() * 17f
            rainOffsets[i * 3 + 2] = (Random.nextFloat() - 0.5f) * 32f
        }
        camInitialized = false
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        drawCalls = 0

        sim.stepFixed(dt)
        animTime += dt

        val gfx = sim.settings.graphicsPreset
        val maxDistSq = gfx.drawDistance * gfx.drawDistance
        val targetFov = when {
            sim.activeVehicle != null -> 64f
            sim.isAiming -> 38f
            sim.isSprinting && sim.moveSpeed > 2.5f -> 62f
            else -> 56f
        }
        camFov += (targetFov - camFov) * (1f - exp(-10f * dt))
        // Higher near plane (0.55f) sharply improves 24-bit depth buffer precision across the open world
        Matrix.perspectiveM(projMatrix, 0, camFov, aspect, 0.55f, gfx.drawDistance)

        if (sim.inputPaused) {
            menuOrbitAngle += dt * 0.14f
            camPosArr[0] = sin(menuOrbitAngle) * 26f
            camPosArr[1] = 8.5f
            camPosArr[2] = cos(menuOrbitAngle) * 26f - 6f
            lookAtArr[0] = 0f; lookAtArr[1] = 3.2f; lookAtArr[2] = -18f
            camInitialized = false
        } else {
            val targetDist = if (sim.activeVehicle != null) 9.8f else if (sim.isAiming) 2.75f else 5.2f
            val targetHeight = if (sim.activeVehicle != null) 3.1f else if (sim.isCrouching) 1.50f else 1.88f
            val targetRight = if (sim.activeVehicle != null) 0f else if (sim.isAiming) 0.78f else 0.56f
            val targetPivotY = sim.playerY + (if (sim.isCrouching) 1.12f else 1.48f)

            if (!camInitialized) {
                smoothPivotX = sim.playerX; smoothPivotY = targetPivotY; smoothPivotZ = sim.playerZ
                smoothCamYaw = sim.camYaw; smoothCamPitch = sim.camPitch
                smoothCamDist = targetDist; smoothCamHeight = targetHeight; smoothRightOff = targetRight
                camInitialized = true
            } else {
                val followT = 1f - exp(-16f * dt)
                val rotT = 1f - exp(-22f * dt)
                val modeT = 1f - exp(-10f * dt)
                smoothPivotX += (sim.playerX - smoothPivotX) * followT
                smoothPivotY += (targetPivotY - smoothPivotY) * followT
                smoothPivotZ += (sim.playerZ - smoothPivotZ) * followT
                smoothCamYaw = lerpAngleRad(smoothCamYaw, sim.camYaw, rotT)
                smoothCamPitch += (sim.camPitch - smoothCamPitch) * rotT
                smoothCamDist += (targetDist - smoothCamDist) * modeT
                smoothCamHeight += (targetHeight - smoothCamHeight) * modeT
                smoothRightOff += (targetRight - smoothRightOff) * modeT
            }

            // Compute BOTH camera position and lookAt from the SAME smoothed pivot & angles (kills jitter!)
            val pitch = (smoothCamPitch - sim.recoilKick).coerceIn(-0.40f, 0.70f)
            val yaw = smoothCamYaw
            val hBack = cos(pitch) * smoothCamDist
            val vBack = sin(pitch) * smoothCamDist
            val shoulderX = smoothPivotX + cos(yaw) * smoothRightOff
            val shoulderZ = smoothPivotZ - sin(yaw) * smoothRightOff
            val idealX = shoulderX + sin(yaw) * hBack
            val idealY = (smoothPivotY + (smoothCamHeight - 1.48f) + vBack).coerceAtLeast(0.88f)
            val idealZ = shoulderZ + cos(yaw) * hBack

            // Prevent camera clipping inside buildings/walls
            val (colX, colY, colZ) = sim.resolveCameraCollision(shoulderX, smoothPivotY + 0.15f, shoulderZ, idealX, idealY, idealZ)

            // Smooth deterministic trauma shake applied AFTER collision & follow smoothing
            val shakeAmt = sim.screenShake * 0.18f
            val shakeX = sin(animTime * 57f) * shakeAmt
            val shakeY = cos(animTime * 49f) * shakeAmt * 0.7f

            camPosArr[0] = colX + shakeX
            camPosArr[1] = (colY + shakeY).coerceAtLeast(0.85f)
            camPosArr[2] = colZ
            lookAtArr[0] = shoulderX - sin(yaw) * 18f
            lookAtArr[1] = smoothPivotY - sin(pitch) * 14f
            lookAtArr[2] = shoulderZ - cos(yaw) * 18f
        }
        val camPos = camPosArr
        val lookAt = lookAtArr

        Matrix.setLookAtM(viewMatrix, 0, camPos[0], camPos[1], camPos[2], lookAt[0], lookAt[1], lookAt[2], 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Cinematic Golden-Hour Low-Angle Sun + Dynamic Day-Night Cycle
        val h = sim.timeOfDayHours
        val dayFactor = ((sin((h - 6f) / 12f * PI.toFloat())).coerceIn(-1f, 1f) * 0.5f + 0.5f)
        val goldenHour = (1f - kotlin.math.abs(h - 17.85f) / 2.2f).coerceIn(0f, 1f)
        val wet = when (sim.weather) {
            WeatherType.RAIN -> 0.85f
            WeatherType.STORM -> 1.0f
            WeatherType.FOG -> 0.45f
            else -> 0.30f // subtle damp puddles even in overcast dusk!
        }
        val fogMult = when (sim.weather) {
            WeatherType.FOG -> 1.45f
            WeatherType.STORM -> 1.18f
            WeatherType.RAIN -> 1.04f
            else -> 0.85f
        }

        val zenithR = lerp(0.06f, 0.24f, dayFactor) + goldenHour * 0.14f
        val zenithG = lerp(0.08f, 0.34f, dayFactor) + goldenHour * 0.05f
        val zenithB = lerp(0.14f, 0.48f, dayFactor)
        val horizonR = lerp(0.12f, 0.52f, dayFactor) + goldenHour * 0.42f
        val horizonG = lerp(0.14f, 0.54f, dayFactor) + goldenHour * 0.16f
        val horizonB = lerp(0.20f, 0.58f, dayFactor)

        // Low-angle diagonal sun sweeping warm amber light across wet street & skyscrapers
        val sunX = -0.82f
        val sunY = (0.28f + dayFactor * 0.28f)
        val sunZ = -0.44f
        val sunR = lerp(0.45f, 1.15f, dayFactor) + goldenHour * 0.38f
        val sunG = lerp(0.48f, 0.94f, dayFactor) + goldenHour * 0.08f
        val sunB = lerp(0.62f, 0.78f, dayFactor) - goldenHour * 0.16f

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1. Sky Dome (opaque depth-write off, blending off)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(skyProgram)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camPos[0], camPos[1], camPos[2])
        Matrix.scaleM(modelMatrix, 0, gfx.drawDistance * 0.85f, gfx.drawDistance * 0.85f, gfx.drawDistance * 0.85f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uSkyMvp, 1, false, mvpMatrix, 0)
        GLES30.glUniform3f(uSkyZenith, zenithR, zenithG, zenithB)
        GLES30.glUniform3f(uSkyHorizon, horizonR, horizonG, horizonB)
        GLES30.glUniform3f(uSkySunDir, sunX, sunY, sunZ)
        GLES30.glUniform3f(uSkySunGlow, 1.0f, 0.66f + dayFactor * 0.18f, 0.34f + dayFactor * 0.28f)
        GLES30.glUniform1f(uSkyLightning, sim.lightningFlash)
        skyDome.draw(); drawCalls++
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_CULL_FACE)

        // 2. World PBR Shader Uniforms (opaque pass — GL_BLEND stays off for stability & speed)
        GLES30.glUseProgram(worldProgram)
        GLES30.glUniform1i(uTex, 0)
        GLES30.glUniform3f(uTint, 1f, 1f, 1f)
        GLES30.glUniform1f(uAlpha, 1f)
        GLES30.glUniform3f(uCamPos, camPos[0], camPos[1], camPos[2])
        GLES30.glUniform3f(uSunDir, sunX, sunY, sunZ)
        GLES30.glUniform3f(uSunColor, sunR, sunG, sunB.coerceAtLeast(0.32f))
        GLES30.glUniform3f(uSkyColor, horizonR * 0.92f, horizonG * 0.95f, horizonB * 1.04f)
        GLES30.glUniform3f(uHorizonColor, horizonR, horizonG, horizonB)
        GLES30.glUniform3f(uGroundColor, 0.16f + dayFactor * 0.14f, 0.16f + dayFactor * 0.12f, 0.14f + dayFactor * 0.08f)
        GLES30.glUniform3f(uFogColor, horizonR, horizonG, horizonB)
        GLES30.glUniform1f(uFogDensity, gfx.fogDensity * fogMult)
        GLES30.glUniform1f(uWetness, wet)
        GLES30.glUniform1f(uAmbientBoost, sim.lightningFlash * 0.9f)
        GLES30.glUniform1f(uTime, animTime)

        val spotOn = gfx.enableDynamicLights && (sim.flashlightOn || sim.activeVehicle != null)
        GLES30.glUniform1f(uSpotOn, if (spotOn) 1f else 0f)
        GLES30.glUniform3f(uSpotPos, sim.playerX - sin(sim.camYaw) * 0.6f, sim.playerY + (if (sim.activeVehicle != null) 1.0f else 1.55f), sim.playerZ - cos(sim.camYaw) * 0.6f)
        GLES30.glUniform3f(uSpotDir, -sin(sim.camYaw), -0.18f, -cos(sim.camYaw))
        GLES30.glUniform3f(uSpotColor, 1.0f, 0.94f, 0.78f)

        if (sim.flashStrength > 0.05f) {
            GLES30.glUniform3f(uFlashPos, sim.flashX, sim.flashY, sim.flashZ)
            GLES30.glUniform3f(uFlashColor, sim.flashR, sim.flashG, sim.flashB)
            GLES30.glUniform1f(uFlashStrength, sim.flashStrength)
        } else {
            val fire = sim.campfires.firstOrNull { distSq(it.x, it.z, sim.playerX, sim.playerZ) < 780f }
            if (fire != null && gfx.enableDynamicLights) {
                GLES30.glUniform3f(uFlashPos, fire.x, 1.4f, fire.z)
                GLES30.glUniform3f(uFlashColor, 1.0f, 0.54f, 0.16f)
                GLES30.glUniform1f(uFlashStrength, 3.4f + sin(animTime * 11f) * 0.45f)
            } else {
                GLES30.glUniform1f(uFlashStrength, 0f)
            }
        }

        // Static world batches with true per-material PBR properties
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        for ((mat, mesh) in worldData.materialMeshes) {
            when (mat) {
                WorldMaterial.ROAD_MARKED, WorldMaterial.ASPHALT -> GLES30.glUniform3f(uMatProps, 0.05f, 0.62f, 1.0f) // wet puddles + reflections!
                WorldMaterial.FACADE -> GLES30.glUniform3f(uMatProps, 0.18f, 0.52f, 2.0f) // glossy glass windows + matte concrete!
                WorldMaterial.METAL -> GLES30.glUniform3f(uMatProps, 0.85f, 0.34f, 0.0f) // realistic weathered steel!
                WorldMaterial.SIDEWALK, WorldMaterial.CONCRETE -> GLES30.glUniform3f(uMatProps, 0.04f, 0.82f, 0.0f)
                WorldMaterial.WOOD, WorldMaterial.GROUND, WorldMaterial.FOLIAGE -> GLES30.glUniform3f(uMatProps, 0.02f, 0.90f, 0.0f)
                WorldMaterial.CLOTH -> GLES30.glUniform3f(uMatProps, 0.02f, 0.86f, 3.0f)
                WorldMaterial.SOLID -> GLES30.glUniform3f(uMatProps, 0.05f, 0.72f, 0.0f)
            }
            if (mat == WorldMaterial.FOLIAGE) GLES30.glDisable(GLES30.GL_CULL_FACE)
            textures.bind(mat)
            mesh.draw(); drawCalls++
            if (mat == WorldMaterial.FOLIAGE) GLES30.glEnable(GLES30.GL_CULL_FACE)
        }

        // 3. Articulated & Rigged GLB Characters (Survivor + Zombies)
        val activeFlashStrength: Float
        val activeFlashX: Float
        val activeFlashY: Float
        val activeFlashZ: Float
        val activeFlashR: Float
        val activeFlashG: Float
        val activeFlashB: Float
        if (sim.flashStrength > 0.05f) {
            activeFlashX = sim.flashX; activeFlashY = sim.flashY; activeFlashZ = sim.flashZ
            activeFlashR = sim.flashR; activeFlashG = sim.flashG; activeFlashB = sim.flashB
            activeFlashStrength = sim.flashStrength
        } else {
            val fire = sim.campfires.firstOrNull { distSq(it.x, it.z, sim.playerX, sim.playerZ) < 780f }
            if (fire != null && gfx.enableDynamicLights) {
                activeFlashX = fire.x; activeFlashY = 1.4f; activeFlashZ = fire.z
                activeFlashR = 1.0f; activeFlashG = 0.54f; activeFlashB = 0.16f
                activeFlashStrength = 3.4f + sin(animTime * 11f) * 0.45f
            } else {
                activeFlashX = 0f; activeFlashY = 0f; activeFlashZ = 0f
                activeFlashR = 0f; activeFlashG = 0f; activeFlashB = 0f
                activeFlashStrength = 0f
            }
        }

        val surv = survivorGlb
        var survivorDrawnSkinned = false
        if (sim.activeVehicle == null && (surv == null || skinnedProgram == 0)) {
            textures.bind(WorldMaterial.CLOTH)
            GLES30.glUniform3f(uMatProps, 0.04f, 0.82f, 3.0f)
            GLES30.glUniform3f(uTint, 1f, 1f, 1f)
            GLES30.glUniform1f(uAlpha, 1f)

            val targetAnimSpeed = (sim.moveSpeed / 6.5f).coerceIn(0f, 1.25f)
            smoothAnimSpeed += (targetAnimSpeed - smoothAnimSpeed) * (1f - exp(-12f * dt))
            val targetTorsoPitch = when {
                sim.isSliding -> -28f
                sim.isReloading -> -12f
                sim.recoilKick > 0.02f -> sim.recoilKick * 48f
                sim.isSprinting && smoothAnimSpeed > 0.2f -> 10f
                else -> sin(animTime * 2.2f) * 1.4f
            }
            smoothTorsoPitch += (targetTorsoPitch - smoothTorsoPitch) * (1f - exp(-14f * dt))

            val yawDeg = sim.playerYaw * 180f / PI.toFloat()
            val strideDeg = sin(sim.walkCycle) * 28f * smoothAnimSpeed
            val bobY = kotlin.math.abs(sin(sim.walkCycle)) * 0.048f * smoothAnimSpeed
            val crouchScaleY = if (sim.isCrouching) 0.78f else 1.0f
            drawArticulatedRig(survivorRig, sim.playerX, sim.playerY + bobY, sim.playerZ, yawDeg, smoothTorsoPitch, strideDeg, 1f, crouchScaleY, 1f, 0f)
        }

        val glb = zombieGlb
        visibleZombieCandidates.clear()
        if (glb != null && skinnedProgram != 0) {
            for (z in sim.zombies) {
                val dSq = distSq(z.x, z.z, camPos[0], camPos[2])
                if (dSq > maxDistSq) continue
                if (!z.alive && z.deathTimer > 4.0f) continue
                visibleZombieCandidates.add(z to dSq)
            }
            if (visibleZombieCandidates.size > 1) {
                visibleZombieCandidates.sortBy { it.second }
            }
        }
        val maxGlbZombies = gfx.maxActiveZombies.coerceAtMost(24)
        val zombieRenderCount = if (glb != null && skinnedProgram != 0) visibleZombieCandidates.size.coerceAtMost(maxGlbZombies) else 0
        val drawPlayerSkinned = (sim.activeVehicle == null && surv != null && skinnedProgram != 0)

        if ((drawPlayerSkinned || zombieRenderCount > 0) && skinnedProgram != 0) {
            GLES30.glUseProgram(skinnedProgram)
            GLES30.glUniform1i(uSkTex, 0)
            GLES30.glUniform3f(uSkCamPos, camPos[0], camPos[1], camPos[2])
            GLES30.glUniform3f(uSkSunDir, sunX, sunY, sunZ)
            GLES30.glUniform3f(uSkSunColor, sunR, sunG, sunB.coerceAtLeast(0.32f))
            GLES30.glUniform3f(uSkSkyColor, horizonR * 0.92f, horizonG * 0.95f, horizonB * 1.04f)
            GLES30.glUniform3f(uSkGroundColor, 0.16f + dayFactor * 0.14f, 0.16f + dayFactor * 0.12f, 0.14f + dayFactor * 0.08f)
            GLES30.glUniform3f(uSkFogColor, horizonR, horizonG, horizonB)
            GLES30.glUniform1f(uSkFogDensity, gfx.fogDensity * fogMult)
            GLES30.glUniform1f(uSkAmbientBoost, sim.lightningFlash * 0.9f)
            GLES30.glUniform3f(uSkFlashPos, activeFlashX, activeFlashY, activeFlashZ)
            GLES30.glUniform3f(uSkFlashColor, activeFlashR, activeFlashG, activeFlashB)
            GLES30.glUniform1f(uSkFlashStrength, activeFlashStrength)

            if (drawPlayerSkinned && surv != null) {
                survivorDrawnSkinned = true
                surv.bindTexture()
                GLES30.glUniform3f(uSkZombieTint, 1.0f, 1.0f, 1.0f)
                GLES30.glUniform1f(uSkHitFlash, (sim.damageFlashAlpha * 0.25f).coerceIn(0f, 0.22f))

                surv.evaluatePose(
                    sim.playerAnimClip, sim.playerAnimTime, sim.playerAnimLoop,
                    sim.playerPrevAnimClip, sim.playerPrevAnimTime, sim.playerPrevAnimLoop,
                    sim.playerAnimBlendAlpha, jointRowsBuf
                )
                GLES30.glUniform4fv(uSkJointRows, surv.jointCount * 3, jointRowsBuf, 0)

                // Survivor GLB faces +Z; game playerYaw=0 faces -Z, so add +180 degrees; unit height = 1.0 -> 1.78m
                val pYawDeg = sim.playerYaw * 180f / PI.toFloat() + 180f
                val pScale = 1.78f
                Matrix.setIdentityM(playerModelMatrix, 0)
                Matrix.translateM(playerModelMatrix, 0, sim.playerX, sim.playerY, sim.playerZ)
                Matrix.rotateM(playerModelMatrix, 0, pYawDeg, 0f, 1f, 0f)
                Matrix.scaleM(playerModelMatrix, 0, pScale, pScale, pScale)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, playerModelMatrix, 0)
                GLES30.glUniformMatrix4fv(uSkMvp, 1, false, mvpMatrix, 0)
                GLES30.glUniformMatrix4fv(uSkModel, 1, false, playerModelMatrix, 0)
                surv.draw(); drawCalls++
            }

            if (zombieRenderCount > 0 && glb != null) {
                GLES30.glDisable(GLES30.GL_CULL_FACE) // zombie_girl.glb material is doubleSided
                glb.bindTexture()

                for (idx in 0 until zombieRenderCount) {
                    val z = visibleZombieCandidates[idx].first
                    // GLB toes point +Z; game yaw=0 faces -Z, so add +180 degrees
                    val yawDeg = z.yaw * 180f / PI.toFloat() + 180f
                    // Uniform 1.78m height scale — do NOT squash Crawler Y; the Crawl clip puts her flat on ground
                    val baseScale = 1.78f * z.type.scale

                    when (z.type) {
                        ZombieType.WALKER -> GLES30.glUniform3f(uSkZombieTint, 1.00f, 1.00f, 1.00f)
                        ZombieType.RUNNER -> GLES30.glUniform3f(uSkZombieTint, 1.18f, 0.72f, 0.68f)
                        ZombieType.TANK -> GLES30.glUniform3f(uSkZombieTint, 0.76f, 0.90f, 0.72f)
                        ZombieType.CRAWLER -> GLES30.glUniform3f(uSkZombieTint, 0.86f, 0.84f, 0.72f)
                        ZombieType.SCREAMER -> GLES30.glUniform3f(uSkZombieTint, 1.12f, 0.96f, 0.62f)
                        ZombieType.ARMORED -> GLES30.glUniform3f(uSkZombieTint, 0.72f, 0.86f, 1.06f)
                        ZombieType.EXPLOSIVE -> GLES30.glUniform3f(uSkZombieTint, 1.22f, 0.74f, 0.48f)
                        ZombieType.MUTANT -> GLES30.glUniform3f(uSkZombieTint, 0.96f, 0.68f, 1.15f)
                        ZombieType.BOSS -> GLES30.glUniform3f(uSkZombieTint, 1.28f, 0.52f, 0.50f)
                    }
                    GLES30.glUniform1f(uSkHitFlash, z.hitFlash)

                    glb.evaluatePose(
                        z.animClip, z.animTime, z.animLoop,
                        z.prevAnimClip, z.prevAnimTime, z.prevAnimLoop,
                        z.blendAlpha, jointRowsBuf
                    )
                    GLES30.glUniform4fv(uSkJointRows, glb.jointCount * 3, jointRowsBuf, 0)

                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, z.x, 0f, z.z)
                    Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, baseScale, baseScale, baseScale)
                    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                    GLES30.glUniformMatrix4fv(uSkMvp, 1, false, mvpMatrix, 0)
                    GLES30.glUniformMatrix4fv(uSkModel, 1, false, modelMatrix, 0)
                    glb.draw(); drawCalls++
                }
                GLES30.glEnable(GLES30.GL_CULL_FACE)
            }

            // Restore worldProgram cleanly for attached rifle parts & vehicles/props
            GLES30.glUseProgram(worldProgram)
            GLES30.glUniform1i(uTex, 0)
        }

        // Draw Survivor's attached rifle parts in Hand_R using exact evaluated bone transform
        if (survivorDrawnSkinned && surv != null && surv.attachedParts.isNotEmpty()) {
            textures.bind(WorldMaterial.SOLID)
            GLES30.glUniform1f(uAlpha, 1f)
            for (part in surv.attachedParts) {
                surv.getNodeWorldMatrix(part.nodeIndex, partNodeMatrix)
                Matrix.multiplyMM(modelMatrix, 0, playerModelMatrix, 0, partNodeMatrix, 0)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES30.glUniform3f(uTint, part.colorR, part.colorG, part.colorB)
                GLES30.glUniform3f(uMatProps, part.metallic, part.roughness, 0f)
                GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
                GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
                surv.drawAttachedPart(part); drawCalls++
            }
            GLES30.glUniform3f(uTint, 1f, 1f, 1f)
        }

        if (glb == null || skinnedProgram == 0) {
            // Fallback procedural rig if GLB fails to load
            textures.bind(WorldMaterial.CLOTH)
            GLES30.glUniform3f(uMatProps, 0.04f, 0.82f, 3.0f)
            GLES30.glUniform3f(uTint, 1f, 1f, 1f)
            GLES30.glUniform1f(uAlpha, 1f)
            for (z in sim.zombies) {
                val dSq = distSq(z.x, z.z, camPos[0], camPos[2])
                if (dSq > maxDistSq) continue
                if (!z.alive && z.deathTimer > 3.2f) continue

                val yawDeg = z.yaw * 180f / PI.toFloat()
                val s = z.type.scale
                val sy = if (z.type == ZombieType.CRAWLER) s * 0.48f else s
                val rig = if (z.type == ZombieType.ARMORED || z.type.isBoss) zombieArmoredRig else zombieNormalRig

                if (!z.alive) {
                    val fallAngle = (z.deathTimer / 0.55f).coerceIn(0f, 1f) * 88f
                    drawEntityMesh(rig.lodFull, z.x, 0.08f, z.z, yawDeg, fallAngle, s, sy, s)
                    continue
                }

                if (dSq > 1444f) {
                    drawEntityMesh(rig.lodFull, z.x, 0f, z.z, yawDeg, if (z.type == ZombieType.RUNNER) 16f else 6f, s, sy, s)
                } else {
                    val strideDeg = sin(z.animPhase) * (if (z.type == ZombieType.RUNNER) 34f else 22f)
                    val hitTilt = if (z.hitFlash > 0f) -22f else 0f
                    val atkLunge = if (z.attackCooldown > 0.85f) 24f else 0f
                    val baseLean = if (z.type == ZombieType.RUNNER) 18f else if (z.type == ZombieType.CRAWLER) 54f else 7f
                    drawArticulatedRig(rig, z.x, 0f, z.z, yawDeg, baseLean + atkLunge + hitTilt, strideDeg, s, sy, s, hitTilt)
                }
            }
        }

        // 4. Sculpted Metallic Vehicles
        textures.bind(WorldMaterial.SOLID)
        GLES30.glUniform3f(uMatProps, 0.72f, 0.28f, 0.0f) // automotive painted clearcoat steel!
        for (v in sim.vehicles) {
            if (distSq(v.x, v.z, camPos[0], camPos[2]) > maxDistSq) continue
            val yawDeg = v.yaw * 180f / PI.toFloat()
            val mesh = vehicleMeshes[v.type] ?: continue
            drawEntityMesh(mesh, v.x, 0f, v.z, yawDeg, 0f, 1f, 1f, 1f)
        }

        // Props (barrels, loot crates, campfires, grenades) — properly tinted via uTint (no VAO corruption!)
        GLES30.glUniform3f(uMatProps, 0.35f, 0.45f, 0.0f)
        for (b in sim.barrels) {
            if (!b.alive || distSq(b.x, b.z, camPos[0], camPos[2]) > maxDistSq) continue
            drawUnitBox(b.x, 0.55f, b.z, 0.68f, 1.1f, 0.68f, 0f, 0.84f, 0.16f, 0.14f)
        }
        val bob = sin(animTime * 3.2f) * 0.12f
        for (l in sim.lootItems) {
            if (l.collected) continue
            if (!l.isSupplyDrop && distSq(l.x, l.z, camPos[0], camPos[2]) > maxDistSq) continue
            val col = l.type.colorHex
            drawUnitBox(l.x, 0.48f + bob, l.z, 0.85f, 0.62f, 0.85f, animTime * 36f, ((col shr 16) and 0xFF) / 255f, ((col shr 8) and 0xFF) / 255f, (col and 0xFF) / 255f)
        }
        for (f in sim.campfires) {
            val fl = 0.65f + sin(animTime * 13f + f.x) * 0.2f
            drawUnitBox(f.x, 0.52f, f.z, 0.42f, fl, 0.42f, animTime * 75f, 1f, 0.50f, 0.12f)
        }
        for (g in sim.grenades) {
            drawUnitBox(g.x, g.y, g.z, 0.26f, 0.26f, 0.26f, animTime * 220f, 0.34f, 0.44f, 0.26f)
        }

        // 4b. Dedicated alpha-blended shadow pass with polygon offset (ZERO Z-fighting!)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL)
        GLES30.glPolygonOffset(-2f, -2f)
        GLES30.glDepthMask(false)
        textures.bind(WorldMaterial.SOLID)
        GLES30.glUniform3f(uMatProps, 0f, 1f, 4.0f) // fast flat shadow mode
        GLES30.glUniform3f(uTint, 0.04f, 0.05f, 0.07f)
        GLES30.glUniform1f(uAlpha, 0.36f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        if (worldData.shadowMesh.vertexCount > 0) {
            worldData.shadowMesh.draw(); drawCalls++
        }
        if (sim.activeVehicle == null) {
            drawUnitBox(sim.playerX + 0.30f, 0.12f, sim.playerZ + 0.14f, 1.05f, 0.01f, 1.25f, 22f, 0.04f, 0.05f, 0.07f, 0.42f)
        }
        GLES30.glUniform3f(uTint, 1f, 1f, 1f)
        GLES30.glUniform1f(uAlpha, 1f)
        GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)

        // 5. Tracers, flares, rain streaks, blood & explosion particles (depth write off)
        drawDynamicEffects(camPos)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)

        // Report real draw-call telemetry to profiler
        sim.lastDrawCalls = drawCalls
    }

    private fun drawArticulatedRig(
        rig: ArticulatedRig,
        x: Float, y: Float, z: Float,
        yawDeg: Float, upperLeanDeg: Float, legSwingDeg: Float,
        sx: Float, sy: Float, sz: Float,
        unused: Float
    ) {
        // Upper body (breathing, aiming, recoil, attack lunge, hit flinch)
        drawEntityMesh(rig.upperBody, x, y, z, yawDeg, upperLeanDeg, sx, sy, sz)

        // Left leg pivoting around hip height (HIP_Y * sy)
        val hipY = SculptedMeshes.HIP_Y * sy
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + hipY, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, legSwingDeg, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        rig.leftLeg.draw(); drawCalls++

        // Right leg opposite phase
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + hipY, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, -legSwingDeg, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        rig.rightLeg.draw(); drawCalls++
    }

    private fun drawEntityMesh(
        mesh: GpuMesh,
        x: Float, y: Float, z: Float,
        yawDeg: Float, leanDeg: Float,
        sx: Float, sy: Float, sz: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (leanDeg != 0f) Matrix.rotateM(modelMatrix, 0, -leanDeg, 1f, 0f, 0f)
        if (sx != 1f || sy != 1f || sz != 1f) Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        mesh.draw(); drawCalls++
    }

    private fun drawUnitBox(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        yawDeg: Float, r: Float, g: Float, b: Float,
        alpha: Float = 1f
    ) {
        GLES30.glUniform3f(uTint, r, g, b)
        GLES30.glUniform1f(uAlpha, alpha)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        unitBox.draw(); drawCalls++
    }

    private fun drawDynamicEffects(camPos: FloatArray) {
        var count = 0
        fun put(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, a: Float) {
            if (count >= maxDynVerts) return
            var i = count * 7
            dynData[i++] = x; dynData[i++] = y; dynData[i++] = z
            dynData[i++] = r; dynData[i++] = g; dynData[i++] = b; dynData[i] = a
            count++
        }
        for (t in sim.tracers) {
            val a = (t.life / t.maxLife).coerceIn(0f, 1f)
            val r = ((t.colorInt shr 16) and 0xFF) / 255f
            val g = ((t.colorInt shr 8) and 0xFF) / 255f
            val b = (t.colorInt and 0xFF) / 255f
            put(t.x0, t.y0, t.z0, r, g, b, a)
            put(t.x1, t.y1, t.z1, r, g, b, a * 0.6f)
        }
        val ch = StoryCatalog.chapters.getOrNull(sim.chapterIndex)
        if (ch != null) {
            put(ch.targetX, 0.2f, ch.targetZ, 1f, 0.62f, 0.08f, 0.85f)
            put(ch.targetX, 42f, ch.targetZ, 1f, 0.62f, 0.08f, 0.0f)
        }
        for (l in sim.lootItems) {
            if (!l.collected && l.isSupplyDrop) {
                put(l.x, 0.2f, l.z, 0.96f, 0.24f, 0.20f, 0.9f)
                put(l.x, 38f, l.z, 0.96f, 0.24f, 0.20f, 0.0f)
            }
        }
        if (sim.weather == WeatherType.RAIN || sim.weather == WeatherType.STORM) {
            val n = sim.settings.graphicsPreset.rainParticles.coerceAtMost(500)
            val fall = animTime * (if (sim.weather == WeatherType.STORM) 22f else 15f)
            for (i in 0 until n) {
                val rx = camPos[0] + rainOffsets[i * 3]
                val ry = ((rainOffsets[i * 3 + 1] - fall) % 17f + 17f) % 17f
                val rz = camPos[2] + rainOffsets[i * 3 + 2]
                put(rx, ry, rz, 0.72f, 0.78f, 0.86f, 0.34f)
                put(rx - 0.14f, ry - 0.85f, rz, 0.72f, 0.78f, 0.86f, 0.08f)
            }
        }
        val lineVerts = count
        for (p in sim.particles) {
            val a = (p.life / p.maxLife).coerceIn(0f, 1f)
            put(p.x, p.y, p.z, p.r, p.g, p.b, a)
        }
        if (count == 0) return

        dynBuffer.position(0)
        dynBuffer.put(dynData, 0, count * 7)
        dynBuffer.position(0)
        GLES30.glUseProgram(particleProgram)
        GLES30.glUniformMatrix4fv(uParticleMvp, 1, false, vpMatrix, 0)
        GLES30.glBindVertexArray(dynVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, dynVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, count * 7 * 4, dynBuffer)
        if (lineVerts > 0) { GLES30.glDrawArrays(GLES30.GL_LINES, 0, lineVerts); drawCalls++ }
        if (count > lineVerts) { GLES30.glDrawArrays(GLES30.GL_POINTS, lineVerts, count - lineVerts); drawCalls++ }
        GLES30.glBindVertexArray(0)
    }

    private fun distSq(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = ax - bx; val dz = az - bz
        return dx * dx + dz * dz
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    private fun lerpAngleRad(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return a + diff * t.coerceIn(0f, 1f)
    }
}

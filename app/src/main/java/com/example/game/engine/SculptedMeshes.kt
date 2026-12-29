package com.example.game.engine

import com.example.game.data.VehicleType

/**
 * 3-part fast articulated character rig:
 * Pivoting leftLeg & rightLeg around hip height (0.90m) gives smooth walk/run/sprint animation
 * with zero ground sliding, while upperBody handles breathing, aim, recoil, reload, & attack lunges!
 */
class ArticulatedRig(
    val upperBody: GpuMesh,
    val leftLeg: GpuMesh,
    val rightLeg: GpuMesh,
    val lodFull: GpuMesh
)

object SculptedMeshes {
    const val HIP_Y = 0.90f

    fun buildSurvivorRig(): ArticulatedRig {
        // Upper body (relative to world origin, pelvis @ HIP_Y=0.90)
        val upper = MeshBuilder(640)
        upper.addTaperedLimb(0f, 0.88f, 1.02f, 0f, 0.23f, 0.15f, 0.22f, 0.15f, 8, 0xFF3E342A) // tactical belt
        upper.addTaperedLimb(0f, 1.00f, 1.46f, 0f, 0.22f, 0.15f, 0.29f, 0.18f, 10, 0xFF425241) // jacket
        upper.addBox(0f, 1.24f, -0.14f, 0.34f, 0.33f, 0.08f, 0xFF282D32) // armor plate
        // Sculpted survivor backpack + bedroll
        upper.addBox(0f, 1.21f, 0.22f, 0.35f, 0.44f, 0.19f, 0xFF5D4D3B)
        upper.addWheelX(0f, 1.48f, 0.22f, 0.08f, 0.36f, 0xFF3E483A, 0xFF2C3329)
        // Shoulders, bent arms & hands
        upper.addSphere(-0.27f, 1.38f, 0f, 0.11f, 0.11f, 0.11f, 5, 7, 0xFF425241)
        upper.addSphere(0.27f, 1.38f, 0f, 0.11f, 0.11f, 0.11f, 5, 7, 0xFF425241)
        upper.addTaperedLimb(-0.26f, 1.12f, 1.38f, -0.06f, 0.068f, 0.068f, 0.082f, 0.082f, 7, 0xFF3C4B3B)
        upper.addTaperedLimb(0.26f, 1.14f, 1.38f, -0.09f, 0.068f, 0.068f, 0.082f, 0.082f, 7, 0xFF3C4B3B)
        upper.addBox(0.18f, 1.16f, -0.29f, 0.10f, 0.10f, 0.28f, 0xFF363E38)
        upper.addBox(-0.10f, 1.16f, -0.26f, 0.10f, 0.10f, 0.32f, 0xFF363E38)
        upper.addSphere(0.18f, 1.16f, -0.44f, 0.06f, 0.055f, 0.065f, 4, 6, 0xFFCBA084)
        upper.addSphere(-0.04f, 1.16f, -0.43f, 0.06f, 0.055f, 0.065f, 4, 6, 0xFFCBA084)
        // Neck, head, jaw & tactical combat helmet
        upper.addTaperedLimb(0f, 1.44f, 1.56f, 0f, 0.08f, 0.08f, 0.075f, 0.075f, 7, 0xFFBA8F74)
        upper.addSphere(0f, 1.66f, -0.01f, 0.135f, 0.165f, 0.145f, 6, 9, 0xFFCBA084)
        upper.addSphere(0f, 1.72f, 0.00f, 0.158f, 0.135f, 0.168f, 5, 9, 0xFF282E2B)
        upper.addBox(0f, 1.68f, -0.15f, 0.18f, 0.06f, 0.04f, 0xFF1A1D20)
        // Detailed rifle in hands
        upper.addBox(0.15f, 1.18f, -0.48f, 0.07f, 0.13f, 0.68f, 0xFF22272B)
        upper.addBox(0.15f, 1.20f, -0.92f, 0.03f, 0.03f, 0.34f, 0xFF171B1E)
        upper.addBox(0.15f, 1.07f, -0.44f, 0.05f, 0.18f, 0.09f, 0xFF2E3338)
        upper.addBox(0.15f, 1.28f, -0.42f, 0.04f, 0.06f, 0.14f, 0xFF3A4147)

        // Left & Right Legs built in hip-pivot local coords (0 = hip, -HIP_Y = boot sole)
        val legL = buildLegMesh(-0.14f, 0xFF30373E, 0xFF1E1B19)
        val legR = buildLegMesh(0.14f, 0xFF30373E, 0xFF1E1B19)

        return ArticulatedRig(upper.buildGpuMesh(), legL, legR, buildSurvivorLodMesh())
    }

    fun buildZombieRig(armored: Boolean = false): ArticulatedRig {
        val torsoCol = if (armored) 0xFF4F5E6BL else 0xFF7B8579L
        val skinCol = 0xFF9AA696L
        val upper = MeshBuilder(540)
        upper.addTaperedLimb(0f, 0.88f, 1.44f, -0.04f, 0.20f, 0.14f, 0.26f, 0.17f, 8, torsoCol)
        upper.addSphere(-0.26f, 1.38f, -0.06f, 0.10f, 0.10f, 0.10f, 4, 6, torsoCol)
        upper.addSphere(0.26f, 1.38f, -0.06f, 0.10f, 0.10f, 0.10f, 4, 6, torsoCol)
        upper.addTaperedLimb(-0.29f, 1.18f, 1.36f, -0.22f, 0.062f, 0.065f, 0.078f, 0.078f, 6, skinCol)
        upper.addBox(-0.29f, 1.24f, -0.44f, 0.10f, 0.10f, 0.44f, skinCol)
        upper.addTaperedLimb(0.29f, 1.16f, 1.36f, -0.24f, 0.062f, 0.065f, 0.078f, 0.078f, 6, skinCol)
        upper.addBox(0.29f, 1.22f, -0.46f, 0.10f, 0.10f, 0.46f, skinCol)
        upper.addTaperedLimb(0f, 1.42f, 1.54f, -0.10f, 0.075f, 0.075f, 0.07f, 0.07f, 6, skinCol)
        upper.addSphere(0f, 1.63f, -0.14f, 0.135f, 0.16f, 0.15f, 6, 8, skinCol)
        upper.addBox(0f, 1.54f, -0.24f, 0.12f, 0.08f, 0.08f, 0xFF722020)
        // Subtle glowing infected eyes
        upper.addBox(-0.055f, 1.67f, -0.275f, 0.045f, 0.025f, 0.02f, 0xFFEA4335)
        upper.addBox(0.055f, 1.67f, -0.275f, 0.045f, 0.025f, 0.02f, 0xFFEA4335)
        if (armored) {
            upper.addSphere(0f, 1.69f, -0.13f, 0.165f, 0.13f, 0.175f, 5, 8, 0xFF28323C)
            upper.addBox(0f, 1.22f, -0.18f, 0.34f, 0.30f, 0.10f, 0xFF26303A)
        }
        val legL = buildLegMesh(-0.14f, 0xFF4D524F, 0xFF2C2825)
        val legR = buildLegMesh(0.14f, 0xFF4D524F, 0xFF2C2825)

        // Single-mesh LOD for distant zombies (>38m)
        val lod = MeshBuilder(320)
        lod.addTaperedLimb(-0.14f, 0f, 0.90f, 0f, 0.08f, 0.09f, 0.11f, 0.12f, 6, 0xFF4D524F)
        lod.addTaperedLimb(0.14f, 0f, 0.90f, 0f, 0.08f, 0.09f, 0.11f, 0.12f, 6, 0xFF4D524F)
        lod.addTaperedLimb(0f, 0.88f, 1.44f, -0.04f, 0.20f, 0.14f, 0.26f, 0.17f, 6, torsoCol)
        lod.addBox(-0.29f, 1.24f, -0.34f, 0.11f, 0.11f, 0.48f, skinCol)
        lod.addBox(0.29f, 1.24f, -0.34f, 0.11f, 0.11f, 0.48f, skinCol)
        lod.addSphere(0f, 1.63f, -0.12f, 0.135f, 0.16f, 0.15f, 4, 6, skinCol)

        return ArticulatedRig(upper.buildGpuMesh(), legL, legR, lod.buildGpuMesh())
    }

    private fun buildLegMesh(hipX: Float, pantHex: Long, bootHex: Long): GpuMesh {
        val mb = MeshBuilder(160)
        // Upper thigh (0 down to -0.38)
        mb.addTaperedLimb(hipX, -0.38f, 0.04f, 0f, 0.10f, 0.105f, 0.12f, 0.125f, 7, pantHex)
        // Lower calf (-0.74 up to -0.36)
        mb.addTaperedLimb(hipX, -0.74f, -0.36f, 0f, 0.08f, 0.09f, 0.098f, 0.102f, 7, pantHex)
        // Boot sole (-0.90 up to -0.74)
        mb.addBox(hipX, -0.82f, -0.05f, 0.14f, 0.16f, 0.27f, bootHex)
        return mb.buildGpuMesh()
    }

    private fun buildSurvivorLodMesh(): GpuMesh {
        val mb = MeshBuilder(260)
        mb.addTaperedLimb(-0.14f, 0f, 0.90f, 0f, 0.09f, 0.09f, 0.12f, 0.12f, 6, 0xFF30373E)
        mb.addTaperedLimb(0.14f, 0f, 0.90f, 0f, 0.09f, 0.09f, 0.12f, 0.12f, 6, 0xFF30373E)
        mb.addTaperedLimb(0f, 0.88f, 1.46f, 0f, 0.22f, 0.15f, 0.28f, 0.18f, 6, 0xFF425241)
        mb.addSphere(0f, 1.66f, 0f, 0.15f, 0.17f, 0.15f, 4, 6, 0xFF282E2B)
        return mb.buildGpuMesh()
    }

    fun buildVehicleMesh(type: VehicleType): GpuMesh {
        val mb = MeshBuilder(950)
        val w = type.width; val l = type.length; val h = type.height
        val col = type.bodyColorHex
        val glass = 0xFF1A2530L
        val trim = 0xFF202428L

        val wr = if (type == VehicleType.ARMORED_APC) 0.54f else 0.36f
        val ww = if (type == VehicleType.MOTORCYCLE) 0.20f else 0.30f
        if (type == VehicleType.MOTORCYCLE) {
            mb.addWheelX(0f, wr, -l * 0.34f, wr, ww, 0xFF141618, 0xFF707C88)
            mb.addWheelX(0f, wr, l * 0.34f, wr, ww, 0xFF141618, 0xFF707C88)
            mb.addBox(0f, 0.72f, 0f, 0.38f, 0.44f, l * 0.56f, col)
            mb.addBox(0f, 1.05f, -l * 0.24f, 0.76f, 0.08f, 0.10f, 0xFF3A4248)
            return mb.buildGpuMesh()
        }

        mb.addWheelX(-w * 0.48f, wr, -l * 0.32f, wr, ww, 0xFF141618, 0xFF78828A)
        mb.addWheelX(w * 0.48f, wr, -l * 0.32f, wr, ww, 0xFF141618, 0xFF78828A)
        mb.addWheelX(-w * 0.48f, wr, l * 0.32f, wr, ww, 0xFF141618, 0xFF78828A)
        mb.addWheelX(w * 0.48f, wr, l * 0.32f, wr, ww, 0xFF141618, 0xFF78828A)

        mb.addBox(0f, 0.40f, 0f, w * 0.94f, 0.22f, l * 0.96f, 0xFF16181A)
        mb.addBox(0f, 0.48f, -l * 0.51f, w * 0.98f, 0.24f, 0.18f, trim)
        mb.addBox(0f, 0.48f, l * 0.51f, w * 0.98f, 0.24f, 0.18f, trim)
        mb.addBox(0f, 0.48f + h * 0.24f, 0f, w, h * 0.46f, l, col)
        mb.addBox(0f, 0.48f + h * 0.42f, -l * 0.30f, w * 0.94f, h * 0.16f, l * 0.36f, col)

        val cabZ = if (type == VehicleType.PICKUP) -0.25f else 0.18f
        val cabLen = if (type == VehicleType.PICKUP) l * 0.38f else l * 0.56f
        mb.addBox(0f, 0.46f + h * 0.68f, cabZ, w * 0.86f, h * 0.40f, cabLen, col)
        mb.addBox(0f, 0.48f + h * 0.67f, cabZ, w * 0.89f, h * 0.25f, cabLen * 0.88f, glass)

        mb.addBox(-w * 0.33f, 0.72f, -l * 0.505f, 0.36f, 0.16f, 0.08f, 0xFFFFF2C2)
        mb.addBox(w * 0.33f, 0.72f, -l * 0.505f, 0.36f, 0.16f, 0.08f, 0xFFFFF2C2)
        mb.addBox(-w * 0.33f, 0.74f, l * 0.505f, 0.34f, 0.15f, 0.08f, 0xFFC92820)
        mb.addBox(w * 0.33f, 0.74f, l * 0.505f, 0.34f, 0.15f, 0.08f, 0xFFC92820)

        if (type == VehicleType.POLICE) {
            mb.addBox(-0.32f, h + 0.30f, 0.1f, 0.46f, 0.14f, 0.24f, 0xFFEF4444)
            mb.addBox(0.32f, h + 0.30f, 0.1f, 0.46f, 0.14f, 0.24f, 0xFF3B82F6)
        }
        if (type == VehicleType.ARMORED_APC) {
            mb.addTaperedLimb(0f, h + 0.14f, h + 0.66f, 0f, 0.72f, 0.78f, 0.55f, 0.62f, 8, 0xFF3D4540)
            mb.addBox(0f, h + 0.44f, -1.2f, 0.16f, 0.16f, 1.9f, 0xFF1F2428)
        }
        return mb.buildGpuMesh()
    }
}

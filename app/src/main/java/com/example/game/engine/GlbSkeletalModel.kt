package com.example.game.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin OpenGL ES 3.0 glTF 2.0 / GLB skeletal mesh & animation player.
 * Supports:
 * - Uncompressed GLB v2 binary assets (POSITION, NORMAL, TEXCOORD_0, JOINTS_0 ubyte/ushort, WEIGHTS_0)
 * - Hierarchical 65-joint Mixamo-style skinning exported as compact 3x4 row vec4 uniforms (195 vec4 < ES 3.0 256 limit)
 * - Smooth keyframe LINEAR/SLERP sampling and cross-fade blending between any two clips
 * - Zero runtime heap allocations during frame pose evaluation
 */
class GlbSkeletalModel(
    val vaoId: Int,
    private val vboIds: IntArray,
    val indexCount: Int,
    val textureId: Int,
    val jointCount: Int,
    private val nodeCount: Int,
    private val jointNodeIndices: IntArray,
    private val topoOrder: IntArray,
    private val nodeParents: IntArray,
    private val baseT: FloatArray, // nodeCount * 3
    private val baseR: FloatArray, // nodeCount * 4 (x,y,z,w)
    private val baseS: FloatArray, // nodeCount * 3
    private val inverseBindMatrices: FloatArray, // jointCount * 16 (column-major)
    private val clips: Map<String, AnimClip>
) {
    class AnimChannel(
        val nodeIndex: Int,
        val isRotation: Boolean, // true = rotation (4 floats), false = translation (3 floats)
        val times: FloatArray,
        val values: FloatArray
    )

    class AnimClip(
        val name: String,
        val duration: Float,
        val channels: Array<AnimChannel>
    )

    // Reusable scratch buffers for zero-GC evaluation
    private val poseTA = FloatArray(nodeCount * 3)
    private val poseRA = FloatArray(nodeCount * 4)
    private val poseSA = FloatArray(nodeCount * 3)
    private val poseTB = FloatArray(nodeCount * 3)
    private val poseRB = FloatArray(nodeCount * 4)
    private val poseSB = FloatArray(nodeCount * 3)
    private val localMat = FloatArray(16)
    private val worldMats = FloatArray(nodeCount * 16)
    private val skinMat = FloatArray(16)

    fun hasClip(name: String): Boolean = clips.containsKey(name)

    fun clipDuration(name: String): Float = clips[name]?.duration ?: 1.0f

    fun clipNames(): Set<String> = clips.keys

    /**
     * Evaluates either a single clip or a smooth cross-fade blend between prevClip -> clip,
     * packing top 3 affine rows of each joint skin matrix into [outJointRows] (size >= jointCount * 12).
     */
    fun evaluatePose(
        clipName: String,
        timeSec: Float,
        loop: Boolean,
        prevClipName: String?,
        prevTimeSec: Float,
        prevLoop: Boolean,
        blendAlpha: Float,
        outJointRows: FloatArray
    ) {
        System.arraycopy(baseT, 0, poseTA, 0, poseTA.size)
        System.arraycopy(baseR, 0, poseRA, 0, poseRA.size)
        System.arraycopy(baseS, 0, poseSA, 0, poseSA.size)

        val clip = clips[clipName] ?: clips.values.firstOrNull()
        if (clip != null) {
            sampleClipInto(clip, timeSec, loop, poseTA, poseRA)
        }

        val useBlend = prevClipName != null && blendAlpha < 0.995f
        val prevClip = if (useBlend) clips[prevClipName] else null
        if (prevClip != null) {
            System.arraycopy(baseT, 0, poseTB, 0, poseTB.size)
            System.arraycopy(baseR, 0, poseRB, 0, poseRB.size)
            System.arraycopy(baseS, 0, poseSB, 0, poseSB.size)
            sampleClipInto(prevClip, prevTimeSec, prevLoop, poseTB, poseRB)
            val w = blendAlpha.coerceIn(0f, 1f)
            val inv = 1f - w
            for (n in 0 until nodeCount) {
                val tOff = n * 3
                poseTA[tOff] = poseTB[tOff] * inv + poseTA[tOff] * w
                poseTA[tOff + 1] = poseTB[tOff + 1] * inv + poseTA[tOff + 1] * w
                poseTA[tOff + 2] = poseTB[tOff + 2] * inv + poseTA[tOff + 2] * w

                val rOff = n * 4
                slerpQuat(
                    poseRB[rOff], poseRB[rOff + 1], poseRB[rOff + 2], poseRB[rOff + 3],
                    poseRA[rOff], poseRA[rOff + 1], poseRA[rOff + 2], poseRA[rOff + 3],
                    w, poseRA, rOff
                )
            }
        }

        // Compute world matrices in topological parent -> child order
        for (idx in topoOrder.indices) {
            val n = topoOrder[idx]
            val tOff = n * 3
            val rOff = n * 4
            composeTRS(
                poseTA[tOff], poseTA[tOff + 1], poseTA[tOff + 2],
                poseRA[rOff], poseRA[rOff + 1], poseRA[rOff + 2], poseRA[rOff + 3],
                poseSA[tOff], poseSA[tOff + 1], poseSA[tOff + 2],
                localMat
            )
            val p = nodeParents[n]
            val outOff = n * 16
            if (p >= 0) {
                Matrix.multiplyMM(worldMats, outOff, worldMats, p * 16, localMat, 0)
            } else {
                System.arraycopy(localMat, 0, worldMats, outOff, 16)
            }
        }

        // Multiply world[jointNode] * inverseBindMatrix and pack 3 affine rows into vec4[3] per joint
        for (j in 0 until jointCount) {
            val nIdx = jointNodeIndices[j]
            Matrix.multiplyMM(skinMat, 0, worldMats, nIdx * 16, inverseBindMatrices, j * 16)
            val rowOff = j * 12
            // Row 0 of column-major skinMat
            outJointRows[rowOff + 0] = skinMat[0]
            outJointRows[rowOff + 1] = skinMat[4]
            outJointRows[rowOff + 2] = skinMat[8]
            outJointRows[rowOff + 3] = skinMat[12]
            // Row 1
            outJointRows[rowOff + 4] = skinMat[1]
            outJointRows[rowOff + 5] = skinMat[5]
            outJointRows[rowOff + 6] = skinMat[9]
            outJointRows[rowOff + 7] = skinMat[13]
            // Row 2
            outJointRows[rowOff + 8] = skinMat[2]
            outJointRows[rowOff + 9] = skinMat[6]
            outJointRows[rowOff + 10] = skinMat[10]
            outJointRows[rowOff + 11] = skinMat[14]
        }
    }

    fun bindTexture() {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
    }

    fun draw() {
        if (indexCount <= 0) return
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteBuffers(vboIds.size, vboIds, 0)
        GLES30.glDeleteVertexArrays(1, intArrayOf(vaoId), 0)
        if (textureId != 0) GLES30.glDeleteTextures(1, intArrayOf(textureId), 0)
    }

    private fun sampleClipInto(clip: AnimClip, rawTime: Float, loop: Boolean, outT: FloatArray, outR: FloatArray) {
        val dur = clip.duration
        val t = when {
            dur <= 0.0001f -> 0f
            loop -> {
                val m = rawTime % dur
                if (m < 0f) m + dur else m
            }
            else -> rawTime.coerceIn(0f, dur)
        }
        for (ch in clip.channels) {
            val times = ch.times
            val n = times.size
            if (n == 0) continue
            val i0: Int
            val i1: Int
            val f: Float
            if (n == 1 || t <= times[0]) {
                i0 = 0; i1 = 0; f = 0f
            } else if (t >= times[n - 1]) {
                i0 = n - 1; i1 = n - 1; f = 0f
            } else {
                // Binary search keyframe bracket
                var lo = 0
                var hi = n - 1
                while (hi - lo > 1) {
                    val mid = (lo + hi) ushr 1
                    if (times[mid] <= t) lo = mid else hi = mid
                }
                i0 = lo
                i1 = hi
                val span = times[i1] - times[i0]
                f = if (span > 0.00001f) ((t - times[i0]) / span).coerceIn(0f, 1f) else 0f
            }

            if (ch.isRotation) {
                val a = i0 * 4
                val b = i1 * 4
                val dst = ch.nodeIndex * 4
                slerpQuat(
                    ch.values[a], ch.values[a + 1], ch.values[a + 2], ch.values[a + 3],
                    ch.values[b], ch.values[b + 1], ch.values[b + 2], ch.values[b + 3],
                    f, outR, dst
                )
            } else {
                val a = i0 * 3
                val b = i1 * 3
                val dst = ch.nodeIndex * 3
                val inv = 1f - f
                outT[dst] = ch.values[a] * inv + ch.values[b] * f
                outT[dst + 1] = ch.values[a + 1] * inv + ch.values[b + 1] * f
                outT[dst + 2] = ch.values[a + 2] * inv + ch.values[b + 2] * f
            }
        }
    }

    private fun slerpQuat(
        ax: Float, ay: Float, az: Float, aw: Float,
        bxIn: Float, byIn: Float, bzIn: Float, bwIn: Float,
        t: Float, out: FloatArray, outOff: Int
    ) {
        var bx = bxIn; var by = byIn; var bz = bzIn; var bw = bwIn
        var dot = ax * bx + ay * by + az * bz + aw * bw
        if (dot < 0f) {
            dot = -dot
            bx = -bx; by = -by; bz = -bz; bw = -bw
        }
        val rx: Float; val ry: Float; val rz: Float; val rw: Float
        if (dot > 0.9995f) {
            rx = ax + (bx - ax) * t
            ry = ay + (by - ay) * t
            rz = az + (bz - az) * t
            rw = aw + (bw - aw) * t
        } else {
            val theta0 = acos(dot.coerceIn(-1f, 1f))
            val theta = theta0 * t
            val sinTheta = sin(theta)
            val sinTheta0 = sin(theta0).coerceAtLeast(0.0001f)
            val s0 = cos(theta) - dot * sinTheta / sinTheta0
            val s1 = sinTheta / sinTheta0
            rx = s0 * ax + s1 * bx
            ry = s0 * ay + s1 * by
            rz = s0 * az + s1 * bz
            rw = s0 * aw + s1 * bw
        }
        val invLen = 1f / sqrt(rx * rx + ry * ry + rz * rz + rw * rw).coerceAtLeast(0.00001f)
        out[outOff] = rx * invLen
        out[outOff + 1] = ry * invLen
        out[outOff + 2] = rz * invLen
        out[outOff + 3] = rw * invLen
    }

    private fun composeTRS(
        tx: Float, ty: Float, tz: Float,
        qx: Float, qy: Float, qz: Float, qw: Float,
        sx: Float, sy: Float, sz: Float,
        m: FloatArray
    ) {
        val x2 = qx + qx; val y2 = qy + qy; val z2 = qz + qz
        val xx = qx * x2; val xy = qx * y2; val xz = qx * z2
        val yy = qy * y2; val yz = qy * z2; val zz = qz * z2
        val wx = qw * x2; val wy = qw * y2; val wz = qw * z2

        m[0] = (1f - (yy + zz)) * sx
        m[1] = (xy + wz) * sx
        m[2] = (xz - wy) * sx
        m[3] = 0f

        m[4] = (xy - wz) * sy
        m[5] = (1f - (xx + zz)) * sy
        m[6] = (yz + wx) * sy
        m[7] = 0f

        m[8] = (xz + wy) * sz
        m[9] = (yz - wx) * sz
        m[10] = (1f - (xx + yy)) * sz
        m[11] = 0f

        m[12] = tx
        m[13] = ty
        m[14] = tz
        m[15] = 1f
    }

    companion object {
        private const val TAG = "GlbSkeletalModel"
        const val MAX_JOINTS = 65

        fun loadFromAssets(context: Context, assetPath: String): GlbSkeletalModel? {
            return try {
                val bytes = context.assets.open(assetPath).use { it.readBytes() }
                parseAndUpload(bytes)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load GLB $assetPath: ${e.message}", e)
                null
            }
        }

        private fun parseAndUpload(bytes: ByteArray): GlbSkeletalModel? {
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val magic = buf.int
            val version = buf.int
            buf.int // total length
            if (magic != 0x46546C67 || version != 2) {
                Log.e(TAG, "Invalid GLB header magic=$magic version=$version")
                return null
            }

            // Chunk 0: JSON
            val jsonLen = buf.int
            val jsonType = buf.int
            if (jsonType != 0x4E4F534A) {
                Log.e(TAG, "First chunk is not JSON")
                return null
            }
            val jsonStr = String(bytes, buf.position(), jsonLen, Charsets.UTF_8)
            buf.position(buf.position() + jsonLen)

            // Chunk 1: BIN
            val binLen = buf.int
            val binType = buf.int
            if (binType != 0x004E4942) {
                Log.e(TAG, "Second chunk is not BIN")
                return null
            }
            val binStart = buf.position()
            val root = JSONObject(jsonStr)
            val bufferViews = root.getJSONArray("bufferViews")
            val accessors = root.getJSONArray("accessors")

            fun accessorByteRange(accIdx: Int): Triple<Int, Int, Int> {
                val acc = accessors.getJSONObject(accIdx)
                val bv = bufferViews.getJSONObject(acc.getInt("bufferView"))
                val offset = binStart + bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
                val count = acc.getInt("count")
                val compType = acc.getInt("componentType")
                return Triple(offset, count, compType)
            }

            // Mesh primitive 0
            val prim = root.getJSONArray("meshes").getJSONObject(0).getJSONArray("primitives").getJSONObject(0)
            val attrs = prim.getJSONObject("attributes")
            val posAcc = accessorByteRange(attrs.getInt("POSITION"))
            val normAcc = accessorByteRange(attrs.getInt("NORMAL"))
            val uvAcc = accessorByteRange(attrs.getInt("TEXCOORD_0"))
            val jointsAcc = accessorByteRange(attrs.getInt("JOINTS_0"))
            val weightsAcc = accessorByteRange(attrs.getInt("WEIGHTS_0"))
            val idxAcc = accessorByteRange(prim.getInt("indices"))

            val vertCount = posAcc.second
            val indexCount = idxAcc.second

            fun makeDirectFloat(off: Int, floats: Int): ByteBuffer {
                val out = ByteBuffer.allocateDirect(floats * 4).order(ByteOrder.nativeOrder())
                out.put(bytes, off, floats * 4)
                out.position(0)
                return out
            }

            fun makeDirectBytes(off: Int, byteCount: Int): ByteBuffer {
                val out = ByteBuffer.allocateDirect(byteCount).order(ByteOrder.nativeOrder())
                out.put(bytes, off, byteCount)
                out.position(0)
                return out
            }

            // Convert indices to uint32 if source is uint16
            val indexBuf = when (idxAcc.third) {
                5125 -> makeDirectBytes(idxAcc.first, indexCount * 4)
                5123 -> {
                    val out = ByteBuffer.allocateDirect(indexCount * 4).order(ByteOrder.nativeOrder())
                    val src = ByteBuffer.wrap(bytes, idxAcc.first, indexCount * 2).order(ByteOrder.LITTLE_ENDIAN)
                    repeat(indexCount) { out.putInt(src.short.toInt() and 0xFFFF) }
                    out.position(0)
                    out
                }
                else -> return null
            }

            val jointsGlType = when (jointsAcc.third) {
                5121 -> GLES30.GL_UNSIGNED_BYTE
                5123 -> GLES30.GL_UNSIGNED_SHORT
                else -> return null
            }
            val jointsStride = if (jointsAcc.third == 5121) 4 else 8

            // Upload VAO + VBOs
            val vao = IntArray(1)
            val vbos = IntArray(6) // pos, norm, uv, joints, weights, indices
            GLES30.glGenVertexArrays(1, vao, 0)
            GLES30.glGenBuffers(6, vbos, 0)
            GLES30.glBindVertexArray(vao[0])

            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[0])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertCount * 12, makeDirectFloat(posAcc.first, vertCount * 3), GLES30.GL_STATIC_DRAW)
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, 0)

            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[1])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertCount * 12, makeDirectFloat(normAcc.first, vertCount * 3), GLES30.GL_STATIC_DRAW)
            GLES30.glEnableVertexAttribArray(1)
            GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 12, 0)

            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[2])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertCount * 8, makeDirectFloat(uvAcc.first, vertCount * 2), GLES30.GL_STATIC_DRAW)
            GLES30.glEnableVertexAttribArray(2)
            GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 8, 0)

            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[3])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertCount * jointsStride, makeDirectBytes(jointsAcc.first, vertCount * jointsStride), GLES30.GL_STATIC_DRAW)
            GLES30.glEnableVertexAttribArray(3)
            GLES30.glVertexAttribIPointer(3, 4, jointsGlType, jointsStride, 0)

            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[4])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertCount * 16, makeDirectFloat(weightsAcc.first, vertCount * 4), GLES30.GL_STATIC_DRAW)
            GLES30.glEnableVertexAttribArray(4)
            GLES30.glVertexAttribPointer(4, 4, GLES30.GL_FLOAT, false, 16, 0)

            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, vbos[5])
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indexCount * 4, indexBuf, GLES30.GL_STATIC_DRAW)
            GLES30.glBindVertexArray(0)

            // Decode embedded base color texture (img[0]) downsampled to max 1024px for mobile VRAM speed
            val texId = uploadEmbeddedBaseColorTexture(root, bytes, binStart)

            // Parse nodes hierarchy
            val nodesArr = root.getJSONArray("nodes")
            val nodeCount = nodesArr.length()
            val parents = IntArray(nodeCount) { -1 }
            val baseT = FloatArray(nodeCount * 3)
            val baseR = FloatArray(nodeCount * 4)
            val baseS = FloatArray(nodeCount * 3)
            for (i in 0 until nodeCount) {
                val n = nodesArr.getJSONObject(i)
                baseR[i * 4 + 3] = 1f
                baseS[i * 3] = 1f; baseS[i * 3 + 1] = 1f; baseS[i * 3 + 2] = 1f
                n.optJSONArray("translation")?.let {
                    baseT[i * 3] = it.getDouble(0).toFloat()
                    baseT[i * 3 + 1] = it.getDouble(1).toFloat()
                    baseT[i * 3 + 2] = it.getDouble(2).toFloat()
                }
                n.optJSONArray("rotation")?.let {
                    baseR[i * 4] = it.getDouble(0).toFloat()
                    baseR[i * 4 + 1] = it.getDouble(1).toFloat()
                    baseR[i * 4 + 2] = it.getDouble(2).toFloat()
                    baseR[i * 4 + 3] = it.getDouble(3).toFloat()
                }
                n.optJSONArray("scale")?.let {
                    baseS[i * 3] = it.getDouble(0).toFloat()
                    baseS[i * 3 + 1] = it.getDouble(1).toFloat()
                    baseS[i * 3 + 2] = it.getDouble(2).toFloat()
                }
                n.optJSONArray("children")?.let { ch ->
                    for (k in 0 until ch.length()) {
                        parents[ch.getInt(k)] = i
                    }
                }
            }

            // Build parent-before-child topological traversal order
            val topoList = ArrayList<Int>(nodeCount)
            val queue = ArrayDeque<Int>()
            for (i in 0 until nodeCount) {
                if (parents[i] == -1) queue.add(i)
            }
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                topoList.add(cur)
                nodesArr.getJSONObject(cur).optJSONArray("children")?.let { ch ->
                    for (k in 0 until ch.length()) queue.add(ch.getInt(k))
                }
            }
            val topoOrder = topoList.toIntArray()

            // Parse skin 0
            val skin = root.getJSONArray("skins").getJSONObject(0)
            val jointsJson = skin.getJSONArray("joints")
            val jointCount = jointsJson.length().coerceAtMost(MAX_JOINTS)
            val jointNodeIndices = IntArray(jointCount) { jointsJson.getInt(it) }
            val ibmAcc = accessorByteRange(skin.getInt("inverseBindMatrices"))
            val ibmSrc = ByteBuffer.wrap(bytes, ibmAcc.first, jointCount * 64).order(ByteOrder.LITTLE_ENDIAN)
            val ibm = FloatArray(jointCount * 16)
            for (i in ibm.indices) ibm[i] = ibmSrc.float

            // Parse all animations
            val clips = LinkedHashMap<String, AnimClip>()
            val animsArr = root.optJSONArray("animations")
            if (animsArr != null) {
                for (ai in 0 until animsArr.length()) {
                    val animObj = animsArr.getJSONObject(ai)
                    val animName = animObj.optString("name", "anim_$ai")
                    val samplers = animObj.getJSONArray("samplers")
                    val channelsJson = animObj.getJSONArray("channels")
                    val channelList = ArrayList<AnimChannel>(channelsJson.length())
                    var maxDur = 0f

                    for (ci in 0 until channelsJson.length()) {
                        val chObj = channelsJson.getJSONObject(ci)
                        val target = chObj.getJSONObject("target")
                        val path = target.getString("path")
                        if (path != "rotation" && path != "translation") continue
                        val nodeIdx = target.getInt("node")
                        val sampler = samplers.getJSONObject(chObj.getInt("sampler"))
                        val timeAcc = accessorByteRange(sampler.getInt("input"))
                        val valAcc = accessorByteRange(sampler.getInt("output"))
                        val tBuf = ByteBuffer.wrap(bytes, timeAcc.first, timeAcc.second * 4).order(ByteOrder.LITTLE_ENDIAN)
                        val times = FloatArray(timeAcc.second) { tBuf.float }
                        if (times.isNotEmpty() && times.last() > maxDur) maxDur = times.last()
                        val strideFloats = if (path == "rotation") 4 else 3
                        val vBuf = ByteBuffer.wrap(bytes, valAcc.first, valAcc.second * strideFloats * 4).order(ByteOrder.LITTLE_ENDIAN)
                        val values = FloatArray(valAcc.second * strideFloats) { vBuf.float }
                        channelList.add(AnimChannel(nodeIdx, path == "rotation", times, values))
                    }
                    clips[animName] = AnimClip(animName, maxDur, channelList.toTypedArray())
                }
            }

            Log.i(TAG, "Loaded GLB: verts=$vertCount tris=${indexCount / 3} joints=$jointCount clips=${clips.keys}")
            return GlbSkeletalModel(
                vao[0], vbos, indexCount, texId, jointCount, nodeCount,
                jointNodeIndices, topoOrder, parents, baseT, baseR, baseS, ibm, clips
            )
        }

        private fun uploadEmbeddedBaseColorTexture(root: JSONObject, bytes: ByteArray, binStart: Int): Int {
            val ids = IntArray(1)
            GLES30.glGenTextures(1, ids, 0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)

            val images = root.optJSONArray("images")
            val bufferViews = root.getJSONArray("bufferViews")
            var bmp: Bitmap? = null
            if (images != null && images.length() > 0) {
                val img0 = images.getJSONObject(0)
                val bvIdx = img0.optInt("bufferView", -1)
                if (bvIdx >= 0) {
                    val bv = bufferViews.getJSONObject(bvIdx)
                    val off = binStart + bv.optInt("byteOffset", 0)
                    val len = bv.getInt("byteLength")
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = 2 // 2K -> crisp 1K mobile texture (4x lower VRAM, fast load)
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    bmp = BitmapFactory.decodeByteArray(bytes, off, len, opts)
                }
            }
            if (bmp == null) {
                bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF7B8579.toInt()) }
            }
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
            GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
            bmp.recycle()
            return ids[0]
        }
    }
}

package com.example.game.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class GpuMesh(
    val vaoId: Int,
    private val vboIds: IntArray,
    val vertexCount: Int
) {
    fun draw(mode: Int = GLES30.GL_TRIANGLES) {
        if (vertexCount <= 0) return
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawArrays(mode, 0, vertexCount)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteBuffers(vboIds.size, vboIds, 0)
        GLES30.glDeleteVertexArrays(1, intArrayOf(vaoId), 0)
    }
}

/**
 * Interleaved vertex layout: x,y,z (3), nx,ny,nz (3), u,v (2), r,g,b (3) = 11 floats
 */
class MeshBuilder(initialVertices: Int = 1024) {
    private var data = FloatArray(initialVertices * 11)
    var vertexCount = 0
        private set

    private fun ensureCapacity(extraVerts: Int) {
        val needed = (vertexCount + extraVerts) * 11
        if (needed > data.size) {
            var newSize = data.size * 2
            while (newSize < needed) newSize *= 2
            data = data.copyOf(newSize)
        }
    }

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        r: Float, g: Float, b: Float
    ) {
        ensureCapacity(1)
        var i = vertexCount * 11
        data[i++] = x; data[i++] = y; data[i++] = z
        data[i++] = nx; data[i++] = ny; data[i++] = nz
        data[i++] = u; data[i++] = v
        data[i++] = r; data[i++] = g; data[i] = b
        vertexCount++
    }

    fun addQuadUv(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float
    ) {
        addVertex(x0, y0, z0, nx, ny, nz, u0, v0, r, g, b)
        addVertex(x1, y1, z1, nx, ny, nz, u1, v1, r, g, b)
        addVertex(x2, y2, z2, nx, ny, nz, u2, v2, r, g, b)
        addVertex(x0, y0, z0, nx, ny, nz, u0, v0, r, g, b)
        addVertex(x2, y2, z2, nx, ny, nz, u2, v2, r, g, b)
        addVertex(x3, y3, z3, nx, ny, nz, u3, v3, r, g, b)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        colorHex: Long,
        uvScale: Float = 0.25f,
        darkenBottom: Float = 0.72f
    ) {
        val r = ((colorHex shr 16) and 0xFF) / 255f
        val g = ((colorHex shr 8) and 0xFF) / 255f
        val b = (colorHex and 0xFF) / 255f
        addBoxRgb(cx, cy, cz, sx, sy, sz, r, g, b, uvScale, darkenBottom)
    }

    fun addBoxRgb(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        uvScale: Float = 0.25f,
        darkenBottom: Float = 0.72f
    ) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        val ux = sx * uvScale; val uy = sy * uvScale; val uz = sz * uvScale

        // Top
        addQuadUv(x0, y1, z1, 0f, uz, x1, y1, z1, ux, uz, x1, y1, z0, ux, 0f, x0, y1, z0, 0f, 0f, 0f, 1f, 0f, r * 1.04f, g * 1.04f, b * 1.04f)
        // Bottom
        addQuadUv(x0, y0, z0, 0f, 0f, x1, y0, z0, ux, 0f, x1, y0, z1, ux, uz, x0, y0, z1, 0f, uz, 0f, -1f, 0f, r * darkenBottom, g * darkenBottom, b * darkenBottom)
        // Front (+Z)
        addQuadUv(x0, y0, z1, 0f, uy, x1, y0, z1, ux, uy, x1, y1, z1, ux, 0f, x0, y1, z1, 0f, 0f, 0f, 0f, 1f, r, g, b)
        // Back (-Z)
        addQuadUv(x1, y0, z0, 0f, uy, x0, y0, z0, ux, uy, x0, y1, z0, ux, 0f, x1, y1, z0, 0f, 0f, 0f, 0f, -1f, r * 0.92f, g * 0.92f, b * 0.92f)
        // Right (+X)
        addQuadUv(x1, y0, z1, 0f, uy, x1, y0, z0, uz, uy, x1, y1, z0, uz, 0f, x1, y1, z1, 0f, 0f, 1f, 0f, 0f, r * 0.88f, g * 0.88f, b * 0.88f)
        // Left (-X)
        addQuadUv(x0, y0, z0, 0f, uy, x0, y0, z1, uz, uy, x0, y1, z1, uz, 0f, x0, y1, z0, 0f, 0f, -1f, 0f, 0f, r * 0.84f, g * 0.84f, b * 0.84f)
    }

    /**
     * Adds a tapered rounded prism (used for realistic anatomical limbs, torsos, helmets, car hoods & trees).
     */
    fun addTaperedLimb(
        cx: Float, y0: Float, y1: Float, cz: Float,
        rxBottom: Float, rzBottom: Float,
        rxTop: Float, rzTop: Float,
        segments: Int,
        colorHex: Long
    ) {
        val r = ((colorHex shr 16) and 0xFF) / 255f
        val g = ((colorHex shr 8) and 0xFF) / 255f
        val b = (colorHex and 0xFF) / 255f
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step; val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val nx = (c0 + c1) * 0.5f; val nz = (s0 + s1) * 0.5f
            val bx0 = cx + c0 * rxBottom; val bz0 = cz + s0 * rzBottom
            val bx1 = cx + c1 * rxBottom; val bz1 = cz + s1 * rzBottom
            val tx0 = cx + c0 * rxTop; val tz0 = cz + s0 * rzTop
            val tx1 = cx + c1 * rxTop; val tz1 = cz + s1 * rzTop
            val shade = 0.88f + 0.12f * nx
            addQuadUv(
                bx1, y0, bz1, (i + 1).toFloat() / segments, 1f,
                bx0, y0, bz0, i.toFloat() / segments, 1f,
                tx0, y1, tz0, i.toFloat() / segments, 0f,
                tx1, y1, tz1, (i + 1).toFloat() / segments, 0f,
                nx, 0.1f, nz, r * shade, g * shade, b * shade
            )
            // Top cap (+Y normal CCW)
            addVertex(cx, y1, cz, 0f, 1f, 0f, 0.5f, 0.5f, r * 1.04f, g * 1.04f, b * 1.04f)
            addVertex(tx1, y1, tz1, 0f, 1f, 0f, 1f, 0f, r * 1.04f, g * 1.04f, b * 1.04f)
            addVertex(tx0, y1, tz0, 0f, 1f, 0f, 0f, 0f, r * 1.04f, g * 1.04f, b * 1.04f)
            // Bottom cap (-Y normal CCW)
            addVertex(cx, y0, cz, 0f, -1f, 0f, 0.5f, 0.5f, r * 0.72f, g * 0.72f, b * 0.72f)
            addVertex(bx0, y0, bz0, 0f, -1f, 0f, 0f, 1f, r * 0.72f, g * 0.72f, b * 0.72f)
            addVertex(bx1, y0, bz1, 0f, -1f, 0f, 1f, 1f, r * 0.72f, g * 0.72f, b * 0.72f)
        }
    }

    fun addSphere(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        rings: Int, sectors: Int,
        colorHex: Long
    ) {
        val r = ((colorHex shr 16) and 0xFF) / 255f
        val g = ((colorHex shr 8) and 0xFF) / 255f
        val b = (colorHex and 0xFF) / 255f
        for (ri in 0 until rings) {
            val t0 = (-PI * 0.5 + PI * ri / rings).toFloat()
            val t1 = (-PI * 0.5 + PI * (ri + 1) / rings).toFloat()
            val y0 = sin(t0); val r0 = cos(t0)
            val y1 = sin(t1); val r1 = cos(t1)
            for (se in 0 until sectors) {
                val p0 = (2.0 * PI * se / sectors).toFloat()
                val p1 = (2.0 * PI * (se + 1) / sectors).toFloat()
                val x00 = cos(p0) * r0; val z00 = sin(p0) * r0
                val x01 = cos(p1) * r0; val z01 = sin(p1) * r0
                val x10 = cos(p0) * r1; val z10 = sin(p0) * r1
                val x11 = cos(p1) * r1; val z11 = sin(p1) * r1
                val ny = (y0 + y1) * 0.5f
                val shade = 0.85f + 0.15f * ny
                addQuadUv(
                    cx + x01 * rx, cy + y0 * ry, cz + z01 * rz, (se + 1).toFloat() / sectors, 1f - ri.toFloat() / rings,
                    cx + x00 * rx, cy + y0 * ry, cz + z00 * rz, se.toFloat() / sectors, 1f - ri.toFloat() / rings,
                    cx + x10 * rx, cy + y1 * ry, cz + z10 * rz, se.toFloat() / sectors, 1f - (ri + 1).toFloat() / rings,
                    cx + x11 * rx, cy + y1 * ry, cz + z11 * rz, (se + 1).toFloat() / sectors, 1f - (ri + 1).toFloat() / rings,
                    (x00 + x11) * 0.5f, ny, (z00 + z11) * 0.5f, r * shade, g * shade, b * shade
                )
            }
        }
    }

    /**
     * Adds an architectural skyscraper/building facade using crisp repeating UV tiling of tex_facade!
     */
    fun addTexturedBuildingWalls(
        cx: Float, cz: Float, w: Float, h: Float, d: Float,
        tintHex: Long, tileMeters: Float = 10.5f, baseY: Float = 0f
    ) {
        val r = ((tintHex shr 16) and 0xFF) / 255f
        val g = ((tintHex shr 8) and 0xFF) / 255f
        val b = (tintHex and 0xFF) / 255f
        val hx = w * 0.5f; val hz = d * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val z0 = cz - hz; val z1 = cz + hz
        val wallH = (h - baseY).coerceAtLeast(0.5f)
        val ux = (w / tileMeters).coerceAtLeast(1f)
        val uz = (d / tileMeters).coerceAtLeast(1f)
        val uy = (wallH / tileMeters).coerceAtLeast(0.5f)

        addQuadUv(x0, baseY, z1, 0f, uy, x1, baseY, z1, ux, uy, x1, h, z1, ux, 0f, x0, h, z1, 0f, 0f, 0f, 0f, 1f, r, g, b)
        addQuadUv(x1, baseY, z0, 0f, uy, x0, baseY, z0, ux, uy, x0, h, z0, ux, 0f, x1, h, z0, 0f, 0f, 0f, 0f, -1f, r * 0.90f, g * 0.90f, b * 0.90f)
        addQuadUv(x1, baseY, z1, 0f, uy, x1, baseY, z0, uz, uy, x1, h, z0, uz, 0f, x1, h, z1, 0f, 0f, 1f, 0f, 0f, r * 0.86f, g * 0.86f, b * 0.86f)
        addQuadUv(x0, baseY, z0, 0f, uy, x0, baseY, z1, uz, uy, x0, h, z1, uz, 0f, x0, h, z0, 0f, 0f, -1f, 0f, 0f, r * 0.82f, g * 0.82f, b * 0.82f)
    }

    fun addCylinder(
        cx: Float, baseY: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float,
        segments: Int, colorHex: Long
    ) {
        addTaperedLimb(cx, baseY, baseY + height, cz, radiusBottom, radiusBottom, radiusTop, radiusTop, segments, colorHex)
    }

    fun addWheelX(cx: Float, cy: Float, cz: Float, radius: Float, width: Float, tireHex: Long, rimHex: Long) {
        val segs = 10
        val step = (2.0 * PI / segs).toFloat()
        val r = ((tireHex shr 16) and 0xFF) / 255f
        val g = ((tireHex shr 8) and 0xFF) / 255f
        val b = (tireHex and 0xFF) / 255f
        val rr = ((rimHex shr 16) and 0xFF) / 255f
        val rg = ((rimHex shr 8) and 0xFF) / 255f
        val rb = (rimHex and 0xFF) / 255f
        val x0 = cx - width * 0.5f; val x1 = cx + width * 0.5f
        for (i in 0 until segs) {
            val a0 = i * step; val a1 = (i + 1) * step
            val y0 = cy + cos(a0) * radius; val z0 = cz + sin(a0) * radius
            val y1 = cy + cos(a1) * radius; val z1 = cz + sin(a1) * radius
            val ny = (cos(a0) + cos(a1)) * 0.5f; val nz = (sin(a0) + sin(a1)) * 0.5f
            addQuadUv(x0, y0, z0, 0f, 0f, x0, y1, z1, 1f, 0f, x1, y1, z1, 1f, 1f, x1, y0, z0, 0f, 1f, 0f, ny, nz, r, g, b)
            // Side rim caps
            addVertex(x1, cy, cz, 1f, 0f, 0f, 0.5f, 0.5f, rr, rg, rb)
            addVertex(x1, y0, z0, 1f, 0f, 0f, 0f, 0f, r * 0.9f, g * 0.9f, b * 0.9f)
            addVertex(x1, y1, z1, 1f, 0f, 0f, 1f, 1f, r * 0.9f, g * 0.9f, b * 0.9f)
            addVertex(x0, cy, cz, -1f, 0f, 0f, 0.5f, 0.5f, rr, rg, rb)
            addVertex(x0, y1, z1, -1f, 0f, 0f, 1f, 1f, r * 0.9f, g * 0.9f, b * 0.9f)
            addVertex(x0, y0, z0, -1f, 0f, 0f, 0f, 0f, r * 0.9f, g * 0.9f, b * 0.9f)
        }
    }

    fun addGroundPlane(
        x0: Float, z0: Float, x1: Float, z1: Float, y: Float, colorHex: Long,
        u0: Float, v0: Float, u1: Float, v1: Float
    ) {
        val r = ((colorHex shr 16) and 0xFF) / 255f
        val g = ((colorHex shr 8) and 0xFF) / 255f
        val b = (colorHex and 0xFF) / 255f
        addQuadUv(x0, y, z1, u0, v1, x1, y, z1, u1, v1, x1, y, z0, u1, v0, x0, y, z0, u0, v0, 0f, 1f, 0f, r, g, b)
    }

    fun addGrassClump(cx: Float, cz: Float, scale: Float, tintHex: Long) {
        val r = ((tintHex shr 16) and 0xFF) / 255f
        val g = ((tintHex shr 8) and 0xFF) / 255f
        val b = (tintHex and 0xFF) / 255f
        val w = 0.65f * scale; val h = 0.58f * scale
        // Crossed tufted grass blades for natural ground clutter
        addQuadUv(cx - w, 0f, cz, 0f, 1f, cx + w, 0f, cz, 1f, 1f, cx + w * 0.7f, h, cz, 1f, 0f, cx - w * 0.7f, h, cz, 0f, 0f, 0f, 0.8f, 0.6f, r, g, b)
        addQuadUv(cx, 0f, cz - w, 0f, 1f, cx, 0f, cz + w, 1f, 1f, cx, h, cz + w * 0.7f, 1f, 0f, cx, h, cz - w * 0.7f, 0f, 0f, 0.6f, 0.8f, 0f, r * 0.9f, g * 0.9f, b * 0.9f)
    }

    fun addSlopedRoof(cx: Float, baseY: Float, cz: Float, w: Float, peakH: Float, d: Float, colorHex: Long) {
        val r = ((colorHex shr 16) and 0xFF) / 255f
        val g = ((colorHex shr 8) and 0xFF) / 255f
        val b = (colorHex and 0xFF) / 255f
        val hw = w * 0.5f + 0.45f; val hd = d * 0.5f + 0.45f
        val x0 = cx - hw; val x1 = cx + hw
        val z0 = cz - hd; val z1 = cz + hd
        val py = baseY + peakH
        // Two sloped eaves planes
        addQuadUv(x0, baseY, z1, 0f, 1f, x1, baseY, z1, 2f, 1f, x1, py, cz, 2f, 0f, x0, py, cz, 0f, 0f, 0f, 0.72f, 0.68f, r, g, b)
        addQuadUv(x1, baseY, z0, 0f, 1f, x0, baseY, z0, 2f, 1f, x0, py, cz, 2f, 0f, x1, py, cz, 0f, 0f, 0f, 0.72f, -0.68f, r * 0.88f, g * 0.88f, b * 0.88f)
        // Gable triangles
        addVertex(x0, baseY, z0, -1f, 0f, 0f, 0f, 1f, r * 0.8f, g * 0.8f, b * 0.8f)
        addVertex(x0, baseY, z1, -1f, 0f, 0f, 1f, 1f, r * 0.8f, g * 0.8f, b * 0.8f)
        addVertex(x0, py, cz, -1f, 0f, 0f, 0.5f, 0f, r * 0.8f, g * 0.8f, b * 0.8f)
        addVertex(x1, baseY, z1, 1f, 0f, 0f, 0f, 1f, r * 0.84f, g * 0.84f, b * 0.84f)
        addVertex(x1, baseY, z0, 1f, 0f, 0f, 1f, 1f, r * 0.84f, g * 0.84f, b * 0.84f)
        addVertex(x1, py, cz, 1f, 0f, 0f, 0.5f, 0f, r * 0.84f, g * 0.84f, b * 0.84f)
    }

    fun buildGpuMesh(): GpuMesh {
        if (vertexCount == 0) return GpuMesh(0, IntArray(0), 0)
        val stride = 11 * 4
        val buf: FloatBuffer = ByteBuffer.allocateDirect(vertexCount * stride)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        buf.put(data, 0, vertexCount * 11)
        buf.position(0)

        val vao = IntArray(1)
        val vbo = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)
        GLES30.glBindVertexArray(vao[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertexCount * stride, buf, GLES30.GL_STATIC_DRAW)

        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, stride, 8 * 4)

        GLES30.glBindVertexArray(0)
        return GpuMesh(vao[0], vbo, vertexCount)
    }

    companion object {
        fun buildUnitBoxMesh(): GpuMesh {
            val mb = MeshBuilder(36)
            mb.addBoxRgb(0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, 0.78f)
            return mb.buildGpuMesh()
        }

        fun buildSkyDomeMesh(): GpuMesh {
            val rings = 8; val sectors = 16
            val verts = rings * sectors * 6
            val buf = ByteBuffer.allocateDirect(verts * 3 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            for (r in 0 until rings) {
                val lat0 = (PI * (-0.5 + r.toDouble() / rings)).toFloat()
                val lat1 = (PI * (-0.5 + (r + 1).toDouble() / rings)).toFloat()
                val y0 = sin(lat0); val yr0 = cos(lat0)
                val y1 = sin(lat1); val yr1 = cos(lat1)
                for (s in 0 until sectors) {
                    val lng0 = (2.0 * PI * s.toDouble() / sectors).toFloat()
                    val lng1 = (2.0 * PI * (s + 1).toDouble() / sectors).toFloat()
                    val x00 = cos(lng0) * yr0; val z00 = sin(lng0) * yr0
                    val x01 = cos(lng1) * yr0; val z01 = sin(lng1) * yr0
                    val x10 = cos(lng0) * yr1; val z10 = sin(lng0) * yr1
                    val x11 = cos(lng1) * yr1; val z11 = sin(lng1) * yr1
                    buf.put(x00).put(y0).put(z00).put(x10).put(y1).put(z10).put(x11).put(y1).put(z11)
                    buf.put(x00).put(y0).put(z00).put(x11).put(y1).put(z11).put(x01).put(y0).put(z01)
                }
            }
            buf.position(0)
            val vao = IntArray(1); val vbo = IntArray(1)
            GLES30.glGenVertexArrays(1, vao, 0)
            GLES30.glGenBuffers(1, vbo, 0)
            GLES30.glBindVertexArray(vao[0])
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts * 3 * 4, buf, GLES30.GL_STATIC_DRAW)
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 3 * 4, 0)
            GLES30.glBindVertexArray(0)
            return GpuMesh(vao[0], vbo, verts)
        }
    }
}

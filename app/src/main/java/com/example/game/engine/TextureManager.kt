package com.example.game.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES30
import android.opengl.GLUtils
import com.example.R
import kotlin.random.Random

enum class WorldMaterial {
    GROUND,
    ASPHALT,
    ROAD_MARKED,
    SIDEWALK,
    FACADE,
    CONCRETE,
    METAL,
    WOOD,
    FOLIAGE,
    CLOTH,
    SOLID
}

class TextureManager(private val context: Context) {
    private val texIds = HashMap<WorldMaterial, Int>()
    private var maxAnisotropy = 1f

    fun loadAll() {
        val exts = GLES30.glGetString(GLES30.GL_EXTENSIONS) ?: ""
        if (exts.contains("GL_EXT_texture_filter_anisotropic")) {
            val out = FloatArray(1)
            GLES30.glGetFloatv(GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT, out, 0)
            maxAnisotropy = out[0].coerceIn(1f, 4f)
        }
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val asphaltBmp = BitmapFactory.decodeResource(context.resources, R.drawable.tex_asphalt, opts)
        val facadeBmp = BitmapFactory.decodeResource(context.resources, R.drawable.tex_facade, opts)

        texIds[WorldMaterial.ASPHALT] = uploadTexture(asphaltBmp, mipmap = true)
        texIds[WorldMaterial.ROAD_MARKED] = uploadTexture(buildMarkedRoadBitmap(asphaltBmp), mipmap = true)
        texIds[WorldMaterial.FACADE] = uploadTexture(facadeBmp, mipmap = true)
        texIds[WorldMaterial.GROUND] = uploadTexture(buildGroundBitmap(256), mipmap = true)
        texIds[WorldMaterial.SIDEWALK] = uploadTexture(buildSidewalkBitmap(256), mipmap = true)
        texIds[WorldMaterial.CONCRETE] = uploadTexture(buildConcreteBitmap(256), mipmap = true)
        texIds[WorldMaterial.METAL] = uploadTexture(buildMetalBitmap(256), mipmap = true)
        texIds[WorldMaterial.WOOD] = uploadTexture(buildWoodBitmap(128), mipmap = true)
        texIds[WorldMaterial.FOLIAGE] = uploadTexture(buildFoliageBitmap(128), mipmap = true)
        texIds[WorldMaterial.CLOTH] = uploadTexture(buildClothBitmap(128), mipmap = true)
        texIds[WorldMaterial.SOLID] = uploadTexture(buildWhiteBitmap(), mipmap = false)

        asphaltBmp.recycle()
        facadeBmp.recycle()
    }

    fun bind(material: WorldMaterial) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texIds[material] ?: texIds[WorldMaterial.SOLID] ?: 0)
    }

    private fun uploadTexture(bmp: Bitmap, mipmap: Boolean): Int {
        val id = IntArray(1)
        GLES30.glGenTextures(1, id, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(
            GLES30.GL_TEXTURE_2D,
            GLES30.GL_TEXTURE_MIN_FILTER,
            if (mipmap) GLES30.GL_LINEAR_MIPMAP_LINEAR else GLES30.GL_LINEAR
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        if (mipmap && maxAnisotropy > 1f) {
            GLES30.glTexParameterf(GLES30.GL_TEXTURE_2D, GL_TEXTURE_MAX_ANISOTROPY_EXT, maxAnisotropy)
        }
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        if (mipmap) GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        return id[0]
    }

    private fun buildMarkedRoadBitmap(asphaltSrc: Bitmap): Bitmap {
        val size = 512
        val bmp = Bitmap.createScaledBitmap(asphaltSrc, size, size, true).copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(101)

        // Subtle dark tire wear tracks
        paint.color = Color.argb(58, 12, 14, 16)
        c.drawRect(size * 0.16f, 0f, size * 0.30f, size.toFloat(), paint)
        c.drawRect(size * 0.70f, 0f, size * 0.84f, size.toFloat(), paint)

        // Faded chipped double-yellow centerline
        paint.color = Color.argb(195, 204, 162, 54)
        c.drawRect(size * 0.478f, 0f, size * 0.494f, size.toFloat(), paint)
        c.drawRect(size * 0.506f, 0f, size * 0.522f, size.toFloat(), paint)

        // Worn shoulder white lines
        paint.color = Color.argb(165, 210, 214, 216)
        c.drawRect(size * 0.045f, 0f, size * 0.064f, size.toFloat(), paint)
        c.drawRect(size * 0.936f, 0f, size * 0.955f, size.toFloat(), paint)

        // Scrape/weather holes through paint for authentic aged look
        paint.color = Color.argb(160, 55, 57, 58)
        for (i in 0 until 75) {
            val sx = size * (0.46f + rng.nextFloat() * 0.08f)
            val sy = rng.nextFloat() * size
            c.drawRect(sx, sy, sx + 4f + rng.nextFloat() * 10f, sy + 6f + rng.nextFloat() * 18f, paint)
        }
        return bmp
    }

    private fun buildGroundBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        val rng = Random(202)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val n = kotlin.math.sin(x * 0.085) * kotlin.math.cos(y * 0.085) * 0.5 +
                    kotlin.math.sin((x + y) * 0.17) * 0.25 +
                    (rng.nextFloat() - 0.5f) * 0.25
                val r = (74 + n * 24).toInt().coerceIn(32, 130)
                val g = (84 + n * 26).toInt().coerceIn(38, 138)
                val b = (60 + n * 18).toInt().coerceIn(28, 102)
                pixels[y * size + x] = Color.rgb(r, g, b)
            }
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        val c = Canvas(bmp)
        val p = Paint()
        // Scattered dead leaves & dry grass blades
        for (i in 0 until 320) {
            p.color = if (i % 3 == 0) Color.argb(110, 106, 94, 58) else Color.argb(100, 48, 64, 38)
            val bx = rng.nextFloat() * size
            val by = rng.nextFloat() * size
            c.drawLine(bx, by, bx + (rng.nextFloat() - 0.5f) * 6f, by - 2f - rng.nextFloat() * 5f, p)
        }
        return bmp
    }

    private fun buildSidewalkBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rng = Random(303)
        c.drawColor(Color.rgb(122, 124, 120))
        val p = Paint()
        // Expansion slab joints
        p.color = Color.argb(175, 48, 50, 48)
        p.strokeWidth = 3f
        val step = size / 4f
        for (i in 0..4) {
            c.drawLine(0f, i * step, size.toFloat(), i * step, p)
            c.drawLine(i * step, 0f, i * step, size.toFloat(), p)
        }
        // Subtle moss/grime speckles
        for (i in 0 until 450) {
            p.color = when (i % 3) {
                0 -> Color.argb(55, 58, 72, 46)
                1 -> Color.argb(42, 34, 36, 36)
                else -> Color.argb(42, 152, 150, 144)
            }
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            c.drawCircle(x, y, 1.5f + rng.nextFloat() * 4f, p)
        }
        return bmp
    }

    private fun buildConcreteBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rng = Random(404)
        c.drawColor(Color.rgb(128, 129, 125))
        val p = Paint()
        for (i in 0 until 520) {
            val shade = 86 + rng.nextInt(72)
            p.color = Color.argb(48, shade, shade, (shade - 4).coerceAtLeast(0))
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            c.drawRect(x, y, x + 4f + rng.nextFloat() * 14f, y + 4f + rng.nextFloat() * 14f, p)
        }
        // Water streak grime & panel seams
        p.color = Color.argb(90, 52, 50, 44)
        for (i in 0 until 18) {
            val sx = rng.nextFloat() * size
            c.drawRect(sx, 0f, sx + 2f + rng.nextFloat() * 5f, rng.nextFloat() * size, p)
        }
        p.color = Color.argb(120, 42, 44, 42)
        p.strokeWidth = 2f
        c.drawLine(0f, size * 0.5f, size.toFloat(), size * 0.5f, p)
        c.drawLine(size * 0.5f, 0f, size * 0.5f, size.toFloat(), p)
        return bmp
    }

    private fun buildMetalBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rng = Random(505)
        c.drawColor(Color.rgb(94, 100, 106))
        val p = Paint()
        // Corrugated ribs
        for (x in 0 until size step 16) {
            p.color = Color.argb(55, 180, 188, 196)
            c.drawRect(x.toFloat(), 0f, (x + 5).toFloat(), size.toFloat(), p)
            p.color = Color.argb(75, 28, 32, 36)
            c.drawRect((x + 8).toFloat(), 0f, (x + 14).toFloat(), size.toFloat(), p)
        }
        // Rust blotches
        for (i in 0 until 130) {
            p.color = Color.argb(72, 126, 68, 38)
            val rx = rng.nextFloat() * size
            val ry = rng.nextFloat() * size
            c.drawCircle(rx, ry, 2f + rng.nextFloat() * 8f, p)
        }
        return bmp
    }

    private fun buildWoodBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rng = Random(606)
        c.drawColor(Color.rgb(86, 64, 46))
        val p = Paint()
        for (i in 0 until 90) {
            p.color = if (i % 2 == 0) Color.argb(70, 48, 34, 22) else Color.argb(60, 118, 92, 66)
            val x = rng.nextFloat() * size
            c.drawRect(x, 0f, x + 2f + rng.nextFloat() * 3f, size.toFloat(), p)
        }
        return bmp
    }

    private fun buildFoliageBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rng = Random(707)
        c.drawColor(Color.rgb(42, 64, 40))
        val p = Paint()
        for (i in 0 until 320) {
            p.color = when (i % 3) {
                0 -> Color.argb(140, 58, 92, 48)
                1 -> Color.argb(120, 34, 52, 32)
                else -> Color.argb(110, 86, 102, 54)
            }
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            c.drawCircle(x, y, 2f + rng.nextFloat() * 6f, p)
        }
        return bmp
    }

    private fun buildClothBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rng = Random(808)
        c.drawColor(Color.rgb(196, 198, 192))
        val p = Paint()
        // Crisp woven ripstop fabric crosshatch
        for (i in 0 until size step 4) {
            p.color = Color.argb(36, 40, 42, 38)
            c.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), p)
            c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), p)
        }
        for (i in 0 until 200) {
            p.color = if (i % 2 == 0) Color.argb(26, 65, 58, 48) else Color.argb(24, 230, 232, 224)
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            c.drawRect(x, y, x + 5f, y + 5f, p)
        }
        return bmp
    }

    private fun buildWhiteBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        return bmp
    }

    fun release() {
        val ids = texIds.values.toIntArray()
        if (ids.isNotEmpty()) GLES30.glDeleteTextures(ids.size, ids, 0)
        texIds.clear()
    }

    companion object {
        private const val GL_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FE
        private const val GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FF
    }
}

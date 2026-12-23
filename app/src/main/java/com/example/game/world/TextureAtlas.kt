package com.example.game.world

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.R
import kotlin.random.Random

class TextureAtlas(context: Context) {
    val concrete: Int
    val woodFloor: Int
    val plasterWall: Int
    val kitchenTile: Int
    val darkWood: Int
    val fabric: Int
    val metal: Int
    val crtScreen: Int
    val radioFace: Int
    val wallMap: Int
    val familyPhoto: Int
    val windowGlass: Int
    val white: Int

    init {
        white = createWhiteTexture()
        concrete = uploadBitmap(createConcreteTexture())
        woodFloor = uploadBitmap(createWoodFloorTexture())
        plasterWall = uploadBitmap(createPlasterTexture())
        kitchenTile = uploadBitmap(createKitchenTileTexture())
        darkWood = uploadBitmap(createDarkWoodTexture())
        fabric = uploadBitmap(createFabricTexture())
        metal = uploadBitmap(createMetalTexture())
        crtScreen = uploadBitmap(createCrtScreenTexture())
        radioFace = uploadBitmap(createRadioFaceTexture())
        wallMap = uploadDrawable(context, R.drawable.img_wall_map)
        familyPhoto = uploadDrawable(context, R.drawable.img_family_photo)
        windowGlass = uploadBitmap(createWindowTexture())
    }

    private fun uploadDrawable(context: Context, resId: Int): Int {
        val opts = BitmapFactory.Options().apply {
            inSampleSize = 2 // Optimize VRAM for smooth performance
        }
        val bmp = BitmapFactory.decodeResource(context.resources, resId, opts)
        return if (bmp != null) {
            val id = uploadBitmap(bmp)
            bmp.recycle()
            id
        } else {
            white
        }
    }

    private fun uploadBitmap(bitmap: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        return texId
    }

    private fun createWhiteTexture(): Int = 0.let {
        val b = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        b.eraseColor(Color.WHITE)
        val id = uploadBitmap(b)
        b.recycle()
        return id
    }

    private fun createConcreteTexture(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(66, 76, 86))
        val p = Paint()
        val rng = Random(99)
        for (i in 0 until 2400) {
            val v = 50 + rng.nextInt(40)
            p.color = Color.argb(65, v, v + 5, v + 11)
            val x = rng.nextFloat() * s
            val y = rng.nextFloat() * s
            c.drawRect(x, y, x + 4f + rng.nextInt(6), y + 4f + rng.nextInt(6), p)
        }
        // Subtle cinder block lines
        p.color = Color.argb(90, 30, 38, 46)
        p.strokeWidth = 3f
        for (row in 0..4) {
            val y = row * 64f
            c.drawLine(0f, y, s.toFloat(), y, p)
            val offset = if (row % 2 == 0) 0f else 64f
            c.drawLine(offset, y, offset, y + 64f, p)
            c.drawLine(offset + 128f, y, offset + 128f, y + 64f, p)
        }
        return bmp
    }

    private fun createWoodFloorTexture(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val rng = Random(42)
        val plankH = 32f
        for (row in 0 until 8) {
            val tone = 56 + rng.nextInt(26)
            p.color = Color.rgb(tone + 14, tone + 5, tone - 4)
            c.drawRect(0f, row * plankH, s.toFloat(), (row + 1) * plankH, p)
            // Wood grain streaks
            p.color = Color.argb(45, 20, 16, 12)
            for (g in 0 until 8) {
                val gy = row * plankH + rng.nextFloat() * plankH
                c.drawLine(0f, gy, s.toFloat(), gy + (rng.nextFloat() - 0.5f) * 3f, p)
            }
            p.color = Color.argb(130, 18, 16, 16)
            c.drawLine(0f, row * plankH, s.toFloat(), row * plankH, p)
        }
        return bmp
    }

    private fun createDarkWoodTexture(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(72, 54, 42))
        val p = Paint()
        val rng = Random(7)
        for (i in 0 until 65) {
            val y = rng.nextFloat() * s
            p.color = Color.argb(55, 34, 24, 18)
            c.drawLine(0f, y, s.toFloat(), y + (rng.nextFloat() - 0.5f) * 4f, p)
        }
        return bmp
    }

    private fun createPlasterTexture(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(112, 124, 134))
        val p = Paint()
        val rng = Random(13)
        for (i in 0 until 1500) {
            val v = 90 + rng.nextInt(40)
            p.color = Color.argb(35, v, v + 6, v + 12)
            val x = rng.nextFloat() * s
            val y = rng.nextFloat() * s
            c.drawCircle(x, y, 2f + rng.nextInt(6), p)
        }
        // Subtle baseboard shadow
        p.shader = LinearGradient(0f, s * 0.85f, 0f, s.toFloat(), Color.TRANSPARENT, Color.argb(90, 20, 28, 36), Shader.TileMode.CLAMP)
        c.drawRect(0f, s * 0.85f, s.toFloat(), s.toFloat(), p)
        return bmp
    }

    private fun createKitchenTileTexture(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val tile = 64f
        for (r in 0 until 4) {
            for (col in 0 until 4) {
                p.color = if ((r + col) % 2 == 0) Color.rgb(122, 134, 142) else Color.rgb(68, 78, 88)
                c.drawRect(col * tile, r * tile, (col + 1) * tile, (r + 1) * tile, p)
                p.color = Color.argb(90, 28, 34, 42)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2f
                c.drawRect(col * tile, r * tile, (col + 1) * tile, (r + 1) * tile, p)
                p.style = Paint.Style.FILL
            }
        }
        return bmp
    }

    private fun createFabricTexture(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(54, 68, 84))
        val p = Paint()
        for (i in 0 until s step 4) {
            p.color = Color.argb(30, 20, 28, 38)
            c.drawLine(i.toFloat(), 0f, i.toFloat(), s.toFloat(), p)
            c.drawLine(0f, i.toFloat(), s.toFloat(), i.toFloat(), p)
        }
        return bmp
    }

    private fun createMetalTexture(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.shader = LinearGradient(0f, 0f, s.toFloat(), s.toFloat(), Color.rgb(66, 78, 88), Color.rgb(38, 46, 54), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), p)
        p.shader = null
        p.color = Color.argb(40, 200, 220, 235)
        for (y in 0 until s step 6) {
            c.drawLine(0f, y.toFloat(), s.toFloat(), y.toFloat(), p)
        }
        return bmp
    }

    private fun createCrtScreenTexture(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(8, 28, 32))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Waveform lines
        p.color = Color.rgb(103, 232, 216)
        p.strokeWidth = 3f
        var prevX = 16f
        var prevY = 128f
        val rng = Random(99)
        for (x in 24..240 step 8) {
            val y = 128f + (rng.nextFloat() - 0.5f) * 90f
            c.drawLine(prevX, prevY, x.toFloat(), y, p)
            prevX = x.toFloat()
            prevY = y
        }
        p.textSize = 24f
        p.color = Color.rgb(140, 250, 235)
        c.drawText("FREQ 99.0 MHz", 32f, 48f, p)
        p.textSize = 18f
        p.color = Color.rgb(239, 68, 68)
        c.drawText("● SIGNAL LOCK", 32f, 220f, p)
        // Scanlines
        p.color = Color.argb(55, 0, 0, 0)
        for (y in 0 until s step 4) {
            c.drawLine(0f, y.toFloat(), s.toFloat(), y.toFloat(), p)
        }
        return bmp
    }

    private fun createRadioFaceTexture(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(22, 26, 30))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Frequency display
        p.color = Color.rgb(12, 18, 20)
        c.drawRect(20f, 30f, 236f, 100f, p)
        p.color = Color.rgb(239, 68, 68)
        p.textSize = 46f
        c.drawText("99.0", 52f, 82f, p)
        // VU meter
        p.color = Color.rgb(245, 166, 35)
        c.drawRect(28f, 125f, 130f, 168f, p)
        p.color = Color.rgb(20, 20, 20)
        p.strokeWidth = 3f
        c.drawLine(75f, 165f, 98f, 130f, p)
        // Dials
        p.color = Color.rgb(75, 86, 98)
        c.drawCircle(190f, 150f, 30f, p)
        p.color = Color.rgb(190, 210, 225)
        c.drawCircle(190f, 150f, 6f, p)
        // Equalizer ticks
        for (i in 0 until 8) {
            p.color = if (i > 5) Color.rgb(239, 68, 68) else Color.rgb(103, 232, 216)
            c.drawRect(28f + i * 24f, 195f, 44f + i * 24f, 225f, p)
        }
        return bmp
    }

    private fun createWindowTexture(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(26, 42, 62))
        val p = Paint()
        p.color = Color.rgb(16, 22, 28)
        p.strokeWidth = 6f
        c.drawLine(s / 2f, 0f, s / 2f, s.toFloat(), p)
        c.drawLine(0f, s / 2f, s.toFloat(), s / 2f, p)
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), p.apply { style = Paint.Style.STROKE })
        return bmp
    }
}

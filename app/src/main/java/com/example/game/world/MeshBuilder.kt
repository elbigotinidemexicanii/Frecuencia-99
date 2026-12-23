package com.example.game.world

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin

data class GpuMesh(
    val vertexBuffer: FloatBuffer,
    val vertexCount: Int,
    val textureId: Int,
    val r: Float,
    val g: Float,
    val b: Float,
    val emissive: Float = 0.0f,
    val shininess: Float = 0.12f
)

/**
 * Interleaved vertex layout: [x, y, z, nx, ny, nz, u, v] (8 floats = 32 bytes)
 */
class MeshAccumulator {
    private val data = ArrayList<Float>(1024)

    fun addVertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float) {
        data.add(x); data.add(y); data.add(z)
        data.add(nx); data.add(ny); data.add(nz)
        data.add(u); data.add(v)
    }

    fun addQuad(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        nx: Float, ny: Float, nz: Float
    ) {
        // Two CCW triangles
        addVertex(x0, y0, z0, nx, ny, nz, u0, v0)
        addVertex(x1, y1, z1, nx, ny, nz, u1, v1)
        addVertex(x2, y2, z2, nx, ny, nz, u2, v2)

        addVertex(x0, y0, z0, nx, ny, nz, u0, v0)
        addVertex(x2, y2, z2, nx, ny, nz, u2, v2)
        addVertex(x3, y3, z3, nx, ny, nz, u3, v3)
    }

    fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, uvScale: Float = 1f) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        val ux = sx * uvScale
        val uy = sy * uvScale
        val uz = sz * uvScale

        // Front (+Z)
        addQuad(
            x0, y0, z1, 0f, uy,
            x1, y0, z1, ux, uy,
            x1, y1, z1, ux, 0f,
            x0, y1, z1, 0f, 0f,
            0f, 0f, 1f
        )
        // Back (-Z)
        addQuad(
            x1, y0, z0, 0f, uy,
            x0, y0, z0, ux, uy,
            x0, y1, z0, ux, 0f,
            x1, y1, z0, 0f, 0f,
            0f, 0f, -1f
        )
        // Left (-X)
        addQuad(
            x0, y0, z0, 0f, uy,
            x0, y0, z1, uz, uy,
            x0, y1, z1, uz, 0f,
            x0, y1, z0, 0f, 0f,
            -1f, 0f, 0f
        )
        // Right (+X)
        addQuad(
            x1, y0, z1, 0f, uy,
            x1, y0, z0, uz, uy,
            x1, y1, z0, uz, 0f,
            x1, y1, z1, 0f, 0f,
            1f, 0f, 0f
        )
        // Top (+Y)
        addQuad(
            x0, y1, z1, 0f, uz,
            x1, y1, z1, ux, uz,
            x1, y1, z0, ux, 0f,
            x0, y1, z0, 0f, 0f,
            0f, 1f, 0f
        )
        // Bottom (-Y)
        addQuad(
            x0, y0, z0, 0f, uz,
            x1, y0, z0, ux, uz,
            x1, y0, z1, ux, 0f,
            x0, y0, z1, 0f, 0f,
            0f, -1f, 0f
        )
    }

    fun addCylinder(
        cx: Float, cy: Float, cz: Float,
        radius: Float, height: Float,
        segments: Int = 10,
        axis: Char = 'Y'
    ) {
        val hh = height * 0.5f
        val step = (Math.PI * 2.0 / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments

            when (axis) {
                'Y' -> {
                    addQuad(
                        cx + c0 * radius, cy - hh, cz + s0 * radius, u0, 1f,
                        cx + c1 * radius, cy - hh, cz + s1 * radius, u1, 1f,
                        cx + c1 * radius, cy + hh, cz + s1 * radius, u1, 0f,
                        cx + c0 * radius, cy + hh, cz + s0 * radius, u0, 0f,
                        (c0 + c1) * 0.5f, 0f, (s0 + s1) * 0.5f
                    )
                    // Top cap
                    addVertex(cx, cy + hh, cz, 0f, 1f, 0f, 0.5f, 0.5f)
                    addVertex(cx + c1 * radius, cy + hh, cz + s1 * radius, 0f, 1f, 0f, u1, 0f)
                    addVertex(cx + c0 * radius, cy + hh, cz + s0 * radius, 0f, 1f, 0f, u0, 0f)
                }
                'Z' -> {
                    addQuad(
                        cx + c0 * radius, cy + s0 * radius, cz - hh, u0, 1f,
                        cx + c1 * radius, cy + s1 * radius, cz - hh, u1, 1f,
                        cx + c1 * radius, cy + s1 * radius, cz + hh, u1, 0f,
                        cx + c0 * radius, cy + s0 * radius, cz + hh, u0, 0f,
                        (c0 + c1) * 0.5f, (s0 + s1) * 0.5f, 0f
                    )
                }
                'X' -> {
                    addQuad(
                        cx - hh, cy + c0 * radius, cz + s0 * radius, u0, 1f,
                        cx - hh, cy + c1 * radius, cz + s1 * radius, u1, 1f,
                        cx + hh, cy + c1 * radius, cz + s1 * radius, u1, 0f,
                        cx + hh, cy + c0 * radius, cz + s0 * radius, u0, 0f,
                        0f, (c0 + c1) * 0.5f, (s0 + s1) * 0.5f
                    )
                }
            }
        }
    }

    fun toGpuMesh(
        textureId: Int,
        r: Float,
        g: Float,
        b: Float,
        emissive: Float = 0.0f,
        shininess: Float = 0.12f
    ): GpuMesh {
        val arr = data.toFloatArray()
        val bb = ByteBuffer.allocateDirect(arr.size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(arr).position(0)
        return GpuMesh(fb, arr.size / 8, textureId, r, g, b, emissive, shininess)
    }
}

package com.example.render

import android.opengl.GLES30
import com.example.game.CaveDef
import com.example.game.TerrainWorld
import com.example.game.WaterfallDef
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

class GlMesh(
    private val floatsPerVertex: Int,
    vertices: FloatArray,
    indices: IntArray
) {
    private val vboId: Int
    private val iboId: Int
    val indexCount: Int = indices.size

    init {
        val ids = IntArray(2)
        GLES30.glGenBuffers(2, ids, 0)
        vboId = ids[0]
        iboId = ids[1]

        val vb: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(vertices)
        vb.position(0)

        val ib: IntBuffer = ByteBuffer.allocateDirect(indices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asIntBuffer()
            .put(indices)
        ib.position(0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, vb, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboId)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 4, ib, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun drawWorld() {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboId)
        val stride = floatsPerVertex * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 24)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
    }

    fun drawWater() {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboId)
        val stride = floatsPerVertex * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
    }

    fun dispose() {
        GLES30.glDeleteBuffers(2, intArrayOf(vboId, iboId), 0)
    }
}

object MeshBuilders {

    fun buildTerrainMesh(world: TerrainWorld, gridRes: Int): GlMesh {
        val half = world.level.worldBound + 18f
        val step = (half * 2f) / gridRes
        val count = (gridRes + 1) * (gridRes + 1)
        val verts = FloatArray(count * 9)
        var vi = 0

        for (iz in 0..gridRes) {
            val z = -half + iz * step
            for (ix in 0..gridRes) {
                val x = -half + ix * step
                val y = world.getHeight(x, z)
                val n = world.getNormal(x, z)
                val slope = 1f - n.y

                // Tropical elevation & slope coloring
                val r: Float
                val g: Float
                val b: Float
                when {
                    world.isInsideCave(x, y + 0.5f, z) -> {
                        r = 0.24f; g = 0.23f; b = 0.25f
                    }
                    y < -3.2f -> {
                        r = 0.16f; g = 0.35f; b = 0.42f
                    }
                    y < -0.35f -> {
                        // Bright underwater coral sand
                        r = 0.72f; g = 0.73f; b = 0.54f
                    }
                    y < 1.65f -> {
                        // Warm golden sandy beach
                        r = 0.94f; g = 0.85f; b = 0.61f
                    }
                    slope > 0.26f -> {
                        // Steep climbable cliff rock
                        r = 0.44f; g = 0.42f; b = 0.39f
                    }
                    y > 14.5f -> {
                        // High mountain ridge stone & moss
                        r = 0.48f; g = 0.52f; b = 0.42f
                    }
                    else -> {
                        // Lush tropical foliage green
                        val shade = 0.88f + 0.12f * sin(x * 0.22f + z * 0.18f)
                        r = 0.22f * shade; g = 0.64f * shade; b = 0.28f * shade
                    }
                }

                verts[vi++] = x
                verts[vi++] = y
                verts[vi++] = z
                verts[vi++] = n.x
                verts[vi++] = n.y
                verts[vi++] = n.z
                verts[vi++] = r
                verts[vi++] = g
                verts[vi++] = b
            }
        }

        val indices = IntArray(gridRes * gridRes * 6)
        var ii = 0
        val row = gridRes + 1
        for (iz in 0 until gridRes) {
            for (ix in 0 until gridRes) {
                val a = iz * row + ix
                val b = a + 1
                val c = a + row
                val d = c + 1
                indices[ii++] = a; indices[ii++] = c; indices[ii++] = b
                indices[ii++] = b; indices[ii++] = c; indices[ii++] = d
            }
        }
        return GlMesh(9, verts, indices)
    }

    fun buildWaterMesh(world: TerrainWorld, gridRes: Int): GlMesh {
        val half = world.level.worldBound + 34f
        val step = (half * 2f) / gridRes
        val count = (gridRes + 1) * (gridRes + 1)
        val verts = FloatArray(count * 4)
        var vi = 0

        for (iz in 0..gridRes) {
            val z = -half + iz * step
            for (ix in 0..gridRes) {
                val x = -half + ix * step
                verts[vi++] = x
                verts[vi++] = 0f
                verts[vi++] = z
                verts[vi++] = world.getHeight(x, z)
            }
        }

        val indices = IntArray(gridRes * gridRes * 6)
        var ii = 0
        val row = gridRes + 1
        for (iz in 0 until gridRes) {
            for (ix in 0 until gridRes) {
                val a = iz * row + ix
                val b = a + 1
                val c = a + row
                val d = c + 1
                indices[ii++] = a; indices[ii++] = c; indices[ii++] = b
                indices[ii++] = b; indices[ii++] = c; indices[ii++] = d
            }
        }
        return GlMesh(4, verts, indices)
    }

    fun buildCaveArchMesh(cave: CaveDef, world: TerrainWorld): GlMesh {
        val segsAlong = 10
        val segsArc = 12
        val verts = mutableListOf<Float>()
        val indices = mutableListOf<Int>()

        val perpX = -cave.dirZ
        val perpZ = cave.dirX

        for (i in 0..segsAlong) {
            val t = i.toFloat() / segsAlong
            val along = t * cave.length
            val cx = cave.entranceX + cave.dirX * along
            val cz = cave.entranceZ + cave.dirZ * along
            val floorY = world.getHeight(cx, cz)

            for (j in 0..segsArc) {
                val u = j.toFloat() / segsArc
                val angle = u * PI.toFloat() // 0..PI arch
                val archOffset = cos(angle) * (cave.width * 0.62f)
                val heightOffset = sin(angle) * cave.height
                val px = cx + perpX * archOffset
                val pz = cz + perpZ * archOffset
                val py = floorY - 0.8f + heightOffset

                val nx = -perpX * cos(angle)
                val ny = -sin(angle)
                val nz = -perpZ * cos(angle)

                verts.addAll(listOf(px, py, pz, nx, max(-1f, ny), nz, 0.34f, 0.32f, 0.30f))
            }
        }

        val ring = segsArc + 1
        for (i in 0 until segsAlong) {
            for (j in 0 until segsArc) {
                val a = i * ring + j
                val b = a + 1
                val c = a + ring
                val d = c + 1
                indices.addAll(listOf(a, b, c, b, d, c))
            }
        }
        return GlMesh(9, verts.toFloatArray(), indices.toIntArray())
    }

    fun buildWaterfallMesh(wf: WaterfallDef): GlMesh {
        val segs = 12
        val verts = mutableListOf<Float>()
        val indices = mutableListOf<Int>()
        val dx = wf.bottomX - wf.topX
        val dz = wf.bottomZ - wf.topZ
        val len = kotlin.math.sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
        val perpX = (-dz / len) * (wf.width * 0.5f)
        val perpZ = (dx / len) * (wf.width * 0.5f)

        for (i in 0..segs) {
            val t = i.toFloat() / segs
            val curve = t * t
            val cx = wf.topX + dx * t
            val cz = wf.topZ + dz * t
            val cy = wf.topY * (1f - curve) + 0.1f * curve

            val r = 0.45f + 0.48f * t
            val g = 0.84f + 0.14f * t
            val b = 0.98f

            verts.addAll(listOf(cx - perpX, cy, cz - perpZ, 0f, 0.4f, 0.9f, r, g, b))
            verts.addAll(listOf(cx + perpX, cy, cz + perpZ, 0f, 0.4f, 0.9f, r, g, b))
        }

        for (i in 0 until segs) {
            val a = i * 2
            val b = a + 1
            val c = a + 2
            val d = a + 3
            indices.addAll(listOf(a, c, b, b, c, d))
        }
        return GlMesh(9, verts.toFloatArray(), indices.toIntArray())
    }

    fun buildUnitCubeMesh(): GlMesh {
        val p = 0.5f
        val raw = arrayOf(
            // Front (+Z)
            floatArrayOf(-p, -p, p, 0f, 0f, 1f), floatArrayOf(p, -p, p, 0f, 0f, 1f),
            floatArrayOf(p, p, p, 0f, 0f, 1f), floatArrayOf(-p, p, p, 0f, 0f, 1f),
            // Back (-Z)
            floatArrayOf(p, -p, -p, 0f, 0f, -1f), floatArrayOf(-p, -p, -p, 0f, 0f, -1f),
            floatArrayOf(-p, p, -p, 0f, 0f, -1f), floatArrayOf(p, p, -p, 0f, 0f, -1f),
            // Left (-X)
            floatArrayOf(-p, -p, -p, -1f, 0f, 0f), floatArrayOf(-p, -p, p, -1f, 0f, 0f),
            floatArrayOf(-p, p, p, -1f, 0f, 0f), floatArrayOf(-p, p, -p, -1f, 0f, 0f),
            // Right (+X)
            floatArrayOf(p, -p, p, 1f, 0f, 0f), floatArrayOf(p, -p, -p, 1f, 0f, 0f),
            floatArrayOf(p, p, -p, 1f, 0f, 0f), floatArrayOf(p, p, p, 1f, 0f, 0f),
            // Top (+Y)
            floatArrayOf(-p, p, p, 0f, 1f, 0f), floatArrayOf(p, p, p, 0f, 1f, 0f),
            floatArrayOf(p, p, -p, 0f, 1f, 0f), floatArrayOf(-p, p, -p, 0f, 1f, 0f),
            // Bottom (-Y)
            floatArrayOf(-p, -p, -p, 0f, -1f, 0f), floatArrayOf(p, -p, -p, 0f, -1f, 0f),
            floatArrayOf(p, -p, p, 0f, -1f, 0f), floatArrayOf(-p, -p, p, 0f, -1f, 0f)
        )
        val verts = FloatArray(raw.size * 9)
        var vi = 0
        for (v in raw) {
            verts[vi++] = v[0]; verts[vi++] = v[1]; verts[vi++] = v[2]
            verts[vi++] = v[3]; verts[vi++] = v[4]; verts[vi++] = v[5]
            verts[vi++] = 1f; verts[vi++] = 1f; verts[vi++] = 1f
        }
        val idx = IntArray(36)
        var ii = 0
        for (f in 0 until 6) {
            val base = f * 4
            idx[ii++] = base; idx[ii++] = base + 1; idx[ii++] = base + 2
            idx[ii++] = base; idx[ii++] = base + 2; idx[ii++] = base + 3
        }
        return GlMesh(9, verts, idx)
    }

    fun buildSphereMesh(stacks: Int = 10, slices: Int = 14): GlMesh {
        val verts = mutableListOf<Float>()
        val indices = mutableListOf<Int>()
        for (i in 0..stacks) {
            val phi = PI.toFloat() * i / stacks
            val y = cos(phi)
            val r = sin(phi)
            for (j in 0..slices) {
                val theta = 2f * PI.toFloat() * j / slices
                val x = r * cos(theta)
                val z = r * sin(theta)
                verts.addAll(listOf(x * 0.5f, y * 0.5f, z * 0.5f, x, y, z, 1f, 1f, 1f))
            }
        }
        val ring = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = i * ring + j
                val b = a + 1
                val c = a + ring
                val d = c + 1
                indices.addAll(listOf(a, c, b, b, c, d))
            }
        }
        return GlMesh(9, verts.toFloatArray(), indices.toIntArray())
    }

    fun buildCylinderMesh(segments: Int = 12): GlMesh {
        val verts = mutableListOf<Float>()
        val indices = mutableListOf<Int>()
        for (i in 0..segments) {
            val theta = 2f * PI.toFloat() * i / segments
            val x = cos(theta) * 0.5f
            val z = sin(theta) * 0.5f
            val nx = cos(theta)
            val nz = sin(theta)
            verts.addAll(listOf(x, 0f, z, nx, 0f, nz, 1f, 1f, 1f))
            verts.addAll(listOf(x, 1f, z, nx, 0f, nz, 1f, 1f, 1f))
        }
        for (i in 0 until segments) {
            val a = i * 2
            val b = a + 1
            val c = a + 2
            val d = a + 3
            indices.addAll(listOf(a, c, b, b, c, d))
        }
        return GlMesh(9, verts.toFloatArray(), indices.toIntArray())
    }

    fun buildPalmFrondMesh(): GlMesh {
        val segs = 5
        val verts = mutableListOf<Float>()
        val indices = mutableListOf<Int>()
        for (i in 0..segs) {
            val t = i.toFloat() / segs
            val z = t * 2.4f
            val y = sin(t * PI.toFloat() * 0.72f) * 0.45f - t * t * 0.75f
            val halfW = (1f - t * 0.78f) * 0.45f
            verts.addAll(listOf(-halfW, y, z, 0f, 1f, 0.2f, 0.18f, 0.66f, 0.24f))
            verts.addAll(listOf(halfW, y, z, 0f, 1f, 0.2f, 0.24f, 0.76f, 0.28f))
        }
        for (i in 0 until segs) {
            val a = i * 2
            val b = a + 1
            val c = a + 2
            val d = a + 3
            indices.addAll(listOf(a, c, b, b, c, d))
        }
        return GlMesh(9, verts.toFloatArray(), indices.toIntArray())
    }
}

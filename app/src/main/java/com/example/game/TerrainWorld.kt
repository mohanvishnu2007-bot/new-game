package com.example.game

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class TreeInstance(
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
    val leanAngle: Float,
    val rotY: Float
)

data class RockInstance(
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float,
    val height: Float,
    val rotY: Float
)

data class CoralInstance(
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
    val colorIndex: Int
)

data class FishInstance(
    val centerX: Float,
    val centerY: Float,
    val centerZ: Float,
    val orbitRadius: Float,
    val speed: Float,
    val phase: Float,
    val colorIndex: Int
)

data class Vec3(val x: Float, val y: Float, val z: Float)

class TerrainWorld(val level: LevelDefinition) {

    val trees: List<TreeInstance>
    val rocks: List<RockInstance>
    val corals: List<CoralInstance>
    val fishes: List<FishInstance>

    init {
        val treeList = mutableListOf<TreeInstance>()
        val rockList = mutableListOf<RockInstance>()
        val coralList = mutableListOf<CoralInstance>()
        val fishList = mutableListOf<FishInstance>()

        // Deterministic seeded placement per level
        var seed = level.levelNumber * 9301 + 49297
        fun nextRand(): Float {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            return (seed % 10000) / 10000f
        }

        // Place palm trees on beaches & grassy slopes
        for (i in 0 until 72) {
            val angle = nextRand() * 2f * PI.toFloat()
            val island = level.islands[i % level.islands.size]
            val dist = (0.28f + nextRand() * 0.56f) * island.radius
            val tx = island.centerX + cos(angle) * dist
            val tz = island.centerZ + sin(angle) * dist
            val ty = getHeight(tx, tz)
            if (ty in 0.9f..11.5f && !isInsideCave(tx, ty + 1f, tz)) {
                val slope = getSlope(tx, tz)
                if (slope < 0.65f) {
                    treeList.add(
                        TreeInstance(
                            x = tx,
                            y = ty,
                            z = tz,
                            scale = 0.85f + nextRand() * 0.45f,
                            leanAngle = 0.08f + nextRand() * 0.16f,
                            rotY = nextRand() * 360f
                        )
                    )
                }
            }
        }

        // Place coastal & mountain boulders
        for (i in 0 until 45) {
            val angle = nextRand() * 2f * PI.toFloat()
            val island = level.islands[i % level.islands.size]
            val dist = (0.15f + nextRand() * 0.78f) * island.radius
            val rx = island.centerX + cos(angle) * dist
            val rz = island.centerZ + sin(angle) * dist
            val ry = getHeight(rx, rz)
            // Keep spawn area clear
            val dxSpawn = rx - level.spawnX
            val dzSpawn = rz - level.spawnZ
            if (dxSpawn * dxSpawn + dzSpawn * dzSpawn > 36f && !isInsideCave(rx, ry + 1f, rz)) {
                val rad = 0.8f + nextRand() * 1.4f
                rockList.add(
                    RockInstance(
                        x = rx,
                        y = ry - rad * 0.25f,
                        z = rz,
                        radius = rad,
                        height = rad * (0.7f + nextRand() * 0.6f),
                        rotY = nextRand() * 360f
                    )
                )
            }
        }

        // Place vibrant underwater coral reefs
        for (reef in level.reefs) {
            for (i in 0 until 26) {
                val angle = nextRand() * 2f * PI.toFloat()
                val dist = nextRand() * reef.radius * 0.85f
                val cx = reef.centerX + cos(angle) * dist
                val cz = reef.centerZ + sin(angle) * dist
                val cy = getHeight(cx, cz)
                if (cy < -1.1f) {
                    coralList.add(
                        CoralInstance(
                            x = cx,
                            y = cy,
                            z = cz,
                            scale = 0.65f + nextRand() * 0.9f,
                            colorIndex = i % 5
                        )
                    )
                }
            }
            for (f in 0 until 14) {
                val angle = nextRand() * 2f * PI.toFloat()
                val dist = 2f + nextRand() * reef.radius * 0.75f
                fishList.add(
                    FishInstance(
                        centerX = reef.centerX + cos(angle) * dist * 0.4f,
                        centerY = -1.3f - nextRand() * 2.2f,
                        centerZ = reef.centerZ + sin(angle) * dist * 0.4f,
                        orbitRadius = 2.5f + nextRand() * 4.5f,
                        speed = 0.7f + nextRand() * 0.9f,
                        phase = nextRand() * 6.28f,
                        colorIndex = f % 4
                    )
                )
            }
        }

        trees = treeList
        rocks = rockList
        corals = coralList
        fishes = fishList
    }

    fun getHeight(x: Float, z: Float): Float {
        // Base deep ocean floor
        var h = -5.5f + 0.7f * sin(x * 0.06f) * cos(z * 0.06f)

        // Blend coral reef shelves
        for (reef in level.reefs) {
            val dx = x - reef.centerX
            val dz = z - reef.centerZ
            val d = sqrt(dx * dx + dz * dz)
            if (d < reef.radius * 1.4f) {
                val t = exp(-(d * d) / (reef.radius * reef.radius * 0.65f))
                val reefBump = 0.45f * sin(x * 0.35f) * cos(z * 0.35f)
                h = max(h, reef.depth * t + (-5.5f) * (1f - t) + reefBump * t)
            }
        }

        // Accumulate island terrain
        var islandContribution = -6.0f
        for (isl in level.islands) {
            val dx = x - isl.centerX
            val dz = z - isl.centerZ
            val dist = sqrt(dx * dx + dz * dz)
            val normDist = dist / isl.radius

            if (normDist < 1.35f) {
                // Organic coastline wobble
                val coastWobble = 0.12f * sin(x * isl.ridgeFrequency + z * 0.05f) +
                    0.08f * cos(z * isl.ridgeFrequency * 1.3f - x * 0.04f)
                val effective = max(0f, normDist + coastWobble)

                // Smooth island dome + beach shelf
                val falloff = exp(-effective * effective * 2.35f)
                // Peak height concentrated near peakOffset
                val pdx = x - (isl.centerX + isl.peakOffsetX)
                val pdz = z - (isl.centerZ + isl.peakOffsetZ)
                val pDist = sqrt(pdx * pdx + pdz * pdz) / (isl.radius * 0.52f)
                val peakBoost = exp(-pDist * pDist * 1.9f) * isl.maxHeight * 0.68f

                val ridgeNoise = (0.5f + 0.5f * sin(x * 0.14f + 1.2f) * cos(z * 0.14f - 0.7f)) *
                    isl.maxHeight * 0.22f * falloff

                val ih = -4.2f + (isl.maxHeight * 0.46f + 4.2f) * falloff + peakBoost + ridgeNoise
                islandContribution = max(islandContribution, ih)
            }
        }

        h = max(h, islandContribution)

        // Carve cave floor corridor so player can walk cleanly inside caves
        for (cave in level.caves) {
            val relX = x - cave.entranceX
            val relZ = z - cave.entranceZ
            val along = relX * cave.dirX + relZ * cave.dirZ
            val perp = -relX * cave.dirZ + relZ * cave.dirX
            if (along in -2f..(cave.length + 2f) && kotlin.math.abs(perp) < cave.width * 0.75f) {
                val lateralFactor = 1f - (kotlin.math.abs(perp) / (cave.width * 0.75f))
                val targetFloor = 1.15f + 0.35f * (along / cave.length).coerceIn(0f, 1f)
                val blend = lateralFactor.coerceIn(0f, 1f)
                h = min(h, targetFloor * blend + h * (1f - blend))
            }
        }

        return h
    }

    fun getNormal(x: Float, z: Float): Vec3 {
        val eps = 0.45f
        val hL = getHeight(x - eps, z)
        val hR = getHeight(x + eps, z)
        val hD = getHeight(x, z - eps)
        val hU = getHeight(x, z + eps)
        val nx = hL - hR
        val ny = 2f * eps
        val nz = hD - hU
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)
        return Vec3(nx / len, ny / len, nz / len)
    }

    fun getSlope(x: Float, z: Float): Float {
        val n = getNormal(x, z)
        return (1f - n.y).coerceIn(0f, 1f)
    }

    fun isInsideCave(x: Float, y: Float, z: Float): Boolean {
        for (cave in level.caves) {
            val relX = x - cave.entranceX
            val relZ = z - cave.entranceZ
            val along = relX * cave.dirX + relZ * cave.dirZ
            val perp = -relX * cave.dirZ + relZ * cave.dirX
            if (along in 0f..cave.length && kotlin.math.abs(perp) < cave.width * 0.55f && y < cave.height + 1.5f) {
                return true
            }
        }
        return false
    }

    fun getWaveHeight(x: Float, z: Float, timeSec: Float): Float {
        return 0.14f * sin(x * 0.38f + timeSec * 1.9f) +
            0.10f * cos(z * 0.44f + timeSec * 1.45f) +
            0.06f * sin((x + z) * 0.25f - timeSec * 2.2f)
    }

    fun resolveCollisions(x: Float, y: Float, z: Float, playerRadius: Float): Pair<Float, Float> {
        var px = x
        var pz = z

        // World bounds clamp
        val bound = level.worldBound
        px = px.coerceIn(-bound, bound)
        pz = pz.coerceIn(-bound, bound)

        // Palm tree trunk collision
        for (tree in trees) {
            val trunkR = 0.42f * tree.scale + playerRadius
            val dx = px - tree.x
            val dz = pz - tree.z
            val d2 = dx * dx + dz * dz
            if (d2 < trunkR * trunkR && y < tree.y + 5f) {
                val d = sqrt(d2).coerceAtLeast(0.001f)
                val push = trunkR - d
                px += (dx / d) * push
                pz += (dz / d) * push
            }
        }

        // Boulder collision (can stand on top if y >= rock top)
        for (rock in rocks) {
            if (y < rock.y + rock.height * 0.85f) {
                val minR = rock.radius + playerRadius
                val dx = px - rock.x
                val dz = pz - rock.z
                val d2 = dx * dx + dz * dz
                if (d2 < minR * minR) {
                    val d = sqrt(d2).coerceAtLeast(0.001f)
                    val push = minR - d
                    px += (dx / d) * push
                    pz += (dz / d) * push
                }
            }
        }

        return px to pz
    }

    fun getZoneName(x: Float, y: Float, z: Float): String {
        if (y < -1.1f) {
            for (reef in level.reefs) {
                val dx = x - reef.centerX
                val dz = z - reef.centerZ
                if (dx * dx + dz * dz <= reef.radius * reef.radius * 1.3f) {
                    return "${reef.name} (Underwater)"
                }
            }
            return "Deep Ocean"
        }
        if (isInsideCave(x, y, z)) {
            for (cave in level.caves) {
                val dx = x - cave.entranceX
                val dz = z - cave.entranceZ
                if (dx * dx + dz * dz < (cave.length + 4f) * (cave.length + 4f)) {
                    return cave.name
                }
            }
        }
        for (zone in level.zones) {
            val dx = x - zone.x
            val dz = z - zone.z
            if (dx * dx + dz * dz <= zone.radius * zone.radius) {
                return zone.name
            }
        }
        return if (y > 8f) "Mountain Ridge" else if (y < 0.25f) "Tropical Sea" else level.title
    }
}

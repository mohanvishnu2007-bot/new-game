package com.example.game

import com.example.data.WeatherPreference
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

interface GameAudioEvents {
    fun onJump()
    fun onSplash()
    fun onCollectTreasure()
    fun onMapFound()
    fun onRescueExplorer()
    fun onMissionComplete()
}

class GameSimulation(
    val level: LevelDefinition,
    initialCollectedIds: Set<String> = emptySet(),
    initialDiscoveredZones: Set<String> = emptySet(),
    spawnOverride: Triple<Float, Float, Float>? = null,
    private val audioEvents: GameAudioEvents? = null
) {
    val world = TerrainWorld(level)

    // Synchronized state lock between GL render thread and UI ticker
    val lock = Any()

    // Player physics
    var playerX = spawnOverride?.first ?: level.spawnX
    var playerZ = spawnOverride?.third ?: level.spawnZ
    var playerY = spawnOverride?.second ?: (world.getHeight(playerX, playerZ) + 0.05f)
    var velX = 0f
    var velY = 0f
    var velZ = 0f
    var playerYaw = 0f // radians
    var animPhase = 0f
    var movementState = MovementState.IDLE

    // Vitals
    var health = 100f
    var stamina = 100f
    var oxygen = 100f

    // Camera orbit (radians)
    var cameraYaw = 0f
    var cameraPitch = 0.38f
    var cameraDistance = 9.5f

    // Controls
    @Volatile var joyX = 0f
    @Volatile var joyY = 0f
    @Volatile var isRunningToggle = false
    @Volatile var isDiveHeld = false
    private var jumpQueued = false
    private var interactQueued = false

    // World time & weather
    var simTime = 0f
    var timeOfDay = level.defaultTimeOfDay
    var weatherPreference = WeatherPreference.DYNAMIC
    var currentWeather = if (level.defaultStormy) WeatherState.RAIN else WeatherState.CLEAR

    // Mission state
    val interactables = level.interactables.map {
        val groundY = world.getHeight(it.x, it.z)
        it.copy(
            collected = initialCollectedIds.contains(it.id),
            underwaterDepthOffset = groundY
        )
    }.toMutableList()
    val discoveredZoneIds = initialDiscoveredZones.toMutableSet()
    val particles = mutableListOf<Particle3D>()

    var elapsedTime = 0f
    var levelCompleted = false
    var playerDefeated = false
    var earnedStars = 0
    var currentZoneName = world.getZoneName(playerX, playerY, playerZ)
    var toastMessage: String? = null
    private var toastTimer = 0f
    private var wasInWater = playerY < 0f
    private var paused = false

    private var nearbyIndex = -1

    fun setPaused(isPaused: Boolean) {
        synchronized(lock) { paused = isPaused }
    }

    fun requestJump() {
        synchronized(lock) { jumpQueued = true }
    }

    fun requestInteract() {
        synchronized(lock) { interactQueued = true }
    }

    fun rotateCamera(deltaYaw: Float, deltaPitch: Float) {
        synchronized(lock) {
            cameraYaw += deltaYaw
            cameraPitch = (cameraPitch + deltaPitch).coerceIn(-0.18f, 1.15f)
        }
    }

    fun respawnPlayer() {
        synchronized(lock) {
            playerX = level.spawnX
            playerZ = level.spawnZ
            playerY = world.getHeight(playerX, playerZ) + 0.5f
            velX = 0f
            velY = 0f
            velZ = 0f
            health = 100f
            stamina = 100f
            oxygen = 100f
            playerDefeated = false
            showToast("Respawned at ${level.zones.firstOrNull()?.name ?: "Base Camp"}")
        }
    }

    private fun showToast(msg: String) {
        toastMessage = msg
        toastTimer = 3.2f
    }

    fun step(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        synchronized(lock) {
            if (paused || playerDefeated) return

            simTime += dt
            if (!levelCompleted) elapsedTime += dt

            if (toastTimer > 0f) {
                toastTimer -= dt
                if (toastTimer <= 0f) toastMessage = null
            }

            // Update dynamic sky / weather
            updateEnvironment(dt)

            // Calculate movement vector relative to cameraYaw
            val inputMag = sqrt(joyX * joyX + joyY * joyY).coerceAtMost(1f)
            val forwardX = sin(cameraYaw)
            val forwardZ = -cos(cameraYaw)
            val rightX = cos(cameraYaw)
            val rightZ = sin(cameraYaw)

            // joyY is up-positive (-1..1 in screen coords mapped to forward)
            val moveDirX = rightX * joyX + forwardX * joyY
            val moveDirZ = rightZ * joyX + forwardZ * joyY
            val moveLen = sqrt(moveDirX * moveDirX + moveDirZ * moveDirZ)
            val normX = if (moveLen > 0.02f) moveDirX / moveLen else 0f
            val normZ = if (moveLen > 0.02f) moveDirZ / moveLen else 0f

            val waveY = world.getWaveHeight(playerX, playerZ, simTime)
            val terrainY = world.getHeight(playerX, playerZ)
            val inWater = (playerY < waveY - 0.12f) || (terrainY < waveY - 0.45f && playerY <= waveY + 0.1f)
            val isSubmerged = playerY < waveY - 0.65f

            val wantsRun = isRunningToggle && stamina > 5f && inputMag > 0.15f
            val speedMult = if (wantsRun) 1.65f else 1.0f

            // Check climbing against steep terrain ahead
            val lookX = playerX + normX * 0.9f
            val lookZ = playerZ + normZ * 0.9f
            val aheadHeight = world.getHeight(lookX, lookZ)
            val isSteepAhead = !inWater && inputMag > 0.35f &&
                (aheadHeight - playerY) in 0.45f..3.6f &&
                world.getSlope(lookX, lookZ) > 0.32f &&
                stamina > 6f

            if (inWater) {
                if (!wasInWater && velY < -2.5f) {
                    audioEvents?.onSplash()
                    spawnSplash(playerX, waveY, playerZ, 12)
                }
                val swimSpeed = (6.2f * speedMult) * inputMag
                velX = normX * swimSpeed
                velZ = normZ * swimSpeed

                if (isDiveHeld) {
                    velY = -4.2f
                    movementState = MovementState.DIVING
                } else if (jumpQueued) {
                    if (playerY >= waveY - 0.55f) {
                        velY = 8.4f
                        jumpQueued = false
                        audioEvents?.onJump()
                        spawnSplash(playerX, waveY, playerZ, 8)
                    } else {
                        velY = 4.5f
                        jumpQueued = false
                        movementState = MovementState.SWIMMING
                    }
                } else {
                    // Gentle buoyancy towards surface unless diving
                    val targetSurface = waveY - 0.35f
                    val diff = targetSurface - playerY
                    velY = (diff * 4.5f).coerceIn(-2.5f, 3.8f)
                    movementState = if (isSubmerged) MovementState.DIVING else MovementState.SWIMMING
                }

                if (wantsRun) stamina = max(0f, stamina - 11f * dt)
                else stamina = min(100f, stamina + 14f * dt)
            } else if (isSteepAhead && (jumpQueued || aheadHeight > playerY + 0.6f)) {
                // Climbing rock face / mountain
                jumpQueued = false
                movementState = MovementState.CLIMBING
                velX = normX * 3.8f
                velZ = normZ * 3.8f
                velY = 5.4f
                stamina = max(0f, stamina - 16f * dt)
            } else {
                // Ground / airborne movement
                val groundSpeed = 7.4f * speedMult * inputMag
                velX = normX * groundSpeed
                velZ = normZ * groundSpeed

                val onGround = playerY <= terrainY + 0.14f
                if (jumpQueued && onGround) {
                    velY = 9.4f
                    jumpQueued = false
                    audioEvents?.onJump()
                } else {
                    jumpQueued = false
                }

                velY -= 22.0f * dt // gravity

                if (!onGround || velY > 0.5f) {
                    movementState = MovementState.JUMPING
                } else if (inputMag > 0.15f) {
                    movementState = if (wantsRun) MovementState.RUNNING else MovementState.WALKING
                    if (wantsRun) stamina = max(0f, stamina - 14f * dt)
                    else stamina = min(100f, stamina + 18f * dt)
                } else {
                    movementState = MovementState.IDLE
                    stamina = min(100f, stamina + 24f * dt)
                }
            }

            wasInWater = inWater

            // Integrate position
            val nextX = playerX + velX * dt
            val nextZ = playerZ + velZ * dt
            val (resolvedX, resolvedZ) = world.resolveCollisions(nextX, playerY, nextZ, 0.45f)
            playerX = resolvedX
            playerZ = resolvedZ
            playerY += velY * dt

            // Clamp to terrain floor
            val floorY = world.getHeight(playerX, playerZ)
            if (playerY < floorY) {
                playerY = floorY
                if (velY < 0f) velY = 0f
            }

            // Face direction of movement
            if (inputMag > 0.12f) {
                val targetYaw = atan2(normX, -normZ)
                var diff = targetYaw - playerYaw
                while (diff > PI) diff -= (2f * PI).toFloat()
                while (diff < -PI) diff += (2f * PI).toFloat()
                playerYaw += diff * min(1f, dt * 10f)
                animPhase += dt * (if (wantsRun) 11f else 7.2f) * inputMag
            } else {
                animPhase += dt * 2.0f
            }

            // Oxygen & health management
            if (playerY < waveY - 0.72f) {
                oxygen = max(0f, oxygen - 7.5f * dt)
                if (oxygen <= 0f) {
                    health = max(0f, health - 10f * dt)
                }
                if (simTime % 0.35f < dt) {
                    particles.add(
                        Particle3D(
                            playerX + (Math.random().toFloat() - 0.5f) * 0.3f,
                            playerY + 1.2f,
                            playerZ + (Math.random().toFloat() - 0.5f) * 0.3f,
                            0f, 1.4f, 0f, 1.4f, 1.4f, 0.7f, 0.95f, 1f, 0.12f
                        )
                    )
                }
            } else {
                oxygen = min(100f, oxygen + 38f * dt)
                if (health < 100f && oxygen > 25f) {
                    health = min(100f, health + 3.5f * dt)
                }
            }

            if (health <= 0f) {
                playerDefeated = true
            }

            // Discovery zones
            currentZoneName = world.getZoneName(playerX, playerY, playerZ)
            for (zone in level.zones) {
                val dx = playerX - zone.x
                val dz = playerZ - zone.z
                if (dx * dx + dz * dz <= zone.radius * zone.radius) {
                    if (discoveredZoneIds.add(zone.id)) {
                        showToast("Discovered: ${zone.name}!")
                    }
                }
            }

            // Interactables proximity check & auto/manual collection
            updateInteractables()

            // Waterfall & rain particles
            updateParticles(dt)
        }
    }

    private fun updateEnvironment(dt: Float) {
        when (weatherPreference) {
            WeatherPreference.DYNAMIC -> {
                timeOfDay = (timeOfDay + dt * 0.08f) % 24f
                currentWeather = when {
                    timeOfDay in 17.2f..19.5f -> WeatherState.SUNSET
                    timeOfDay >= 20.0f || timeOfDay < 5.3f -> WeatherState.NIGHT
                    level.defaultStormy && (simTime % 45f) > 22f -> WeatherState.RAIN
                    else -> WeatherState.CLEAR
                }
            }
            WeatherPreference.SUNNY -> {
                timeOfDay = 12.0f
                currentWeather = WeatherState.CLEAR
            }
            WeatherPreference.SUNSET -> {
                timeOfDay = 18.1f
                currentWeather = WeatherState.SUNSET
            }
            WeatherPreference.RAIN -> {
                timeOfDay = 14.5f
                currentWeather = WeatherState.RAIN
            }
            WeatherPreference.NIGHT -> {
                timeOfDay = 23.0f
                currentWeather = WeatherState.NIGHT
            }
        }
    }

    private fun updateInteractables() {
        var bestIdx = -1
        var bestDist2 = 16.0f // 4.0m interaction radius
        for (i in interactables.indices) {
            val item = interactables[i]
            if (item.collected && item.type != InteractableType.OXYGEN_BUBBLE) continue
            val iy = item.underwaterDepthOffset + 0.7f
            val dx = playerX - item.x
            val dy = (playerY + 0.8f) - iy
            val dz = playerZ - item.z
            val d2 = dx * dx + dy * dy * 0.5f + dz * dz
            if (d2 < bestDist2) {
                bestDist2 = d2
                bestIdx = i
            }
            // Auto-refill oxygen near air vents
            if (item.type == InteractableType.OXYGEN_BUBBLE && d2 < 9.0f) {
                oxygen = min(100f, oxygen + 3.5f)
            }
        }
        nearbyIndex = bestIdx

        if (interactQueued && bestIdx >= 0) {
            interactQueued = false
            collectItemAt(bestIdx)
        } else {
            interactQueued = false
        }
    }

    private fun collectItemAt(idx: Int) {
        val item = interactables[idx]
        if (item.type == InteractableType.OXYGEN_BUBBLE) {
            oxygen = 100f
            showToast("Oxygen Tank Refilled!")
            spawnSparkles(item.x, item.underwaterDepthOffset + 1f, item.z, 0.3f, 0.95f, 1f)
            return
        }
        if (item.collected) return
        interactables[idx] = item.copy(collected = true)

        when (item.type) {
            InteractableType.TREASURE_CHEST -> {
                audioEvents?.onCollectTreasure()
                showToast("Found ${item.title}!")
                spawnSparkles(item.x, item.underwaterDepthOffset + 1f, item.z, 1f, 0.82f, 0.25f)
            }
            InteractableType.RARE_RELIC -> {
                audioEvents?.onCollectTreasure()
                showToast("Collected Relic: ${item.title}!")
                spawnSparkles(item.x, item.underwaterDepthOffset + 1f, item.z, 0.4f, 0.95f, 0.85f)
            }
            InteractableType.TREASURE_MAP -> {
                audioEvents?.onMapFound()
                showToast("Treasure Map Revealed: ${item.title}!")
                spawnSparkles(item.x, item.underwaterDepthOffset + 1f, item.z, 1f, 0.92f, 0.65f)
            }
            InteractableType.STRANDED_EXPLORER -> {
                audioEvents?.onRescueExplorer()
                showToast("Rescued ${item.title}!")
                spawnSparkles(item.x, item.underwaterDepthOffset + 1.2f, item.z, 0.35f, 1f, 0.55f)
            }
            InteractableType.ISLAND_SHRINE -> {
                audioEvents?.onMapFound()
                health = 100f
                stamina = 100f
                showToast("Shrine Activated: ${item.title}!")
                spawnSparkles(item.x, item.underwaterDepthOffset + 1.5f, item.z, 0.95f, 0.7f, 1f)
            }
            InteractableType.OXYGEN_BUBBLE -> Unit
        }

        // Check if all primary mission objectives are complete (treasures + explorers + maps)
        val remainingCore = interactables.count {
            !it.collected && it.type != InteractableType.OXYGEN_BUBBLE && it.type != InteractableType.ISLAND_SHRINE
        }
        if (remainingCore == 0 && !levelCompleted) {
            levelCompleted = true
            earnedStars = when {
                elapsedTime < 150f -> 3
                elapsedTime < 260f -> 2
                else -> 1
            }
            audioEvents?.onMissionComplete()
            showToast("Island Conquered! All objectives complete!")
        }
    }

    private fun spawnSplash(x: Float, y: Float, z: Float, count: Int) {
        for (i in 0 until count) {
            val a = (i.toFloat() / count) * 6.28f
            val spd = 1.5f + (i % 3) * 0.7f
            particles.add(
                Particle3D(
                    x, y + 0.1f, z,
                    cos(a) * spd, 2.5f + (i % 2) * 1.1f, sin(a) * spd,
                    0.55f, 0.55f, 0.85f, 0.96f, 1f, 0.16f
                )
            )
        }
    }

    private fun spawnSparkles(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float) {
        for (i in 0 until 18) {
            val a = (i.toFloat() / 18f) * 6.28f
            particles.add(
                Particle3D(
                    x, y, z,
                    cos(a) * 2.2f, 2.2f + (i % 4) * 0.6f, sin(a) * 2.2f,
                    0.95f, 0.95f, r, g, b, 0.22f
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        // Waterfall mist particles
        for (wf in level.waterfalls) {
            if (particles.size < 160 && Math.random() < 0.45) {
                val baseH = world.getHeight(wf.bottomX, wf.bottomZ)
                particles.add(
                    Particle3D(
                        wf.bottomX + (Math.random().toFloat() - 0.5f) * wf.width,
                        max(0.1f, baseH + 0.3f),
                        wf.bottomZ + (Math.random().toFloat() - 0.5f) * 2f,
                        (Math.random().toFloat() - 0.5f) * 1.4f,
                        1.8f + Math.random().toFloat() * 1.5f,
                        (Math.random().toFloat() - 0.5f) * 1.4f,
                        0.7f, 0.7f, 0.9f, 0.97f, 1f, 0.26f
                    )
                )
            }
        }

        // Tropical rain particles
        if (currentWeather == WeatherState.RAIN && particles.size < 200) {
            for (r in 0 until 4) {
                particles.add(
                    Particle3D(
                        playerX + (Math.random().toFloat() - 0.5f) * 26f,
                        playerY + 12f + Math.random().toFloat() * 4f,
                        playerZ + (Math.random().toFloat() - 0.5f) * 26f,
                        -1.5f, -18f, 0.5f,
                        0.85f, 0.85f, 0.75f, 0.88f, 1f, 0.11f
                    )
                )
            }
        }

        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            if (p.life <= 0f) {
                it.remove()
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
                p.vy -= 4.5f * dt
            }
        }
    }

    fun getCollectedIds(): List<String> = synchronized(lock) {
        interactables.filter { it.collected }.map { it.id }
    }

    fun getDiscoveredZones(): List<String> = synchronized(lock) {
        discoveredZoneIds.toList()
    }

    fun snapshotHud(): HudSnapshot = synchronized(lock) {
        val near = if (nearbyIndex in interactables.indices) interactables[nearbyIndex] else null
        val treasuresCount = interactables.count {
            it.collected && (it.type == InteractableType.TREASURE_CHEST || it.type == InteractableType.RARE_RELIC)
        }
        val explorersCount = interactables.count {
            it.collected && it.type == InteractableType.STRANDED_EXPLORER
        }
        val mapsCount = interactables.count {
            it.collected && it.type == InteractableType.TREASURE_MAP
        }
        val markers = interactables
            .filter { !it.collected && it.type != InteractableType.OXYGEN_BUBBLE }
            .map { MiniMapMarker(it.x, it.z, it.type) }

        HudSnapshot(
            levelNumber = level.levelNumber,
            levelTitle = level.title,
            playerX = playerX,
            playerY = playerY,
            playerZ = playerZ,
            playerYawDeg = (playerYaw * 180f / PI.toFloat()),
            movementState = movementState,
            health = health,
            stamina = stamina,
            oxygen = oxygen,
            isUnderwater = playerY < -0.45f,
            isSprinting = isRunningToggle,
            isDiving = isDiveHeld,
            treasuresCollected = treasuresCount,
            treasuresTotal = level.treasuresTotal,
            explorersRescued = explorersCount,
            explorersTotal = level.explorersTotal,
            mapsFound = mapsCount,
            mapsTotal = level.mapsTotal,
            currentZone = currentZoneName,
            nearbyPrompt = near?.let { "${it.type.actionLabel}: ${it.title}" },
            nearbyType = near?.type,
            toastMessage = toastMessage,
            elapsedSeconds = elapsedTime.toInt(),
            timeOfDay = timeOfDay,
            weather = currentWeather,
            levelCompleted = levelCompleted,
            playerDefeated = playerDefeated,
            earnedStars = earnedStars,
            markers = markers,
            islandCenters = level.islands.map { Triple(it.centerX, it.centerZ, it.radius) },
            worldBound = level.worldBound
        )
    }
}

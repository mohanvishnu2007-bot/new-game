package com.example.render

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.CharacterAppearance
import com.example.game.GameSimulation
import com.example.game.InteractableType
import com.example.game.MovementState
import com.example.game.WeatherState
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class SeaShoreRenderer(
    private val simulation: GameSimulation,
    @Volatile var appearance: CharacterAppearance,
    @Volatile var terrainGridRes: Int = 72,
    @Volatile var waterGridRes: Int = 46,
    private val turntablePreview: Boolean = false
) : GLSurfaceView.Renderer {

    private lateinit var worldShader: ShaderProgram
    private lateinit var waterShader: ShaderProgram

    private lateinit var terrainMesh: GlMesh
    private lateinit var waterMesh: GlMesh
    private lateinit var cubeMesh: GlMesh
    private lateinit var sphereMesh: GlMesh
    private lateinit var cylinderMesh: GlMesh
    private lateinit var frondMesh: GlMesh
    private val caveMeshes = mutableListOf<GlMesh>()
    private val waterfallMeshes = mutableListOf<GlMesh>()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val normalMatrix = FloatArray(9)

    private var lastNanoTime = System.nanoTime()
    private var previewAngle = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        worldShader = ShaderProgram(ShaderProgram.WORLD_VERTEX, ShaderProgram.WORLD_FRAGMENT)
        waterShader = ShaderProgram(ShaderProgram.WATER_VERTEX, ShaderProgram.WATER_FRAGMENT)

        terrainMesh = MeshBuilders.buildTerrainMesh(simulation.world, terrainGridRes)
        waterMesh = MeshBuilders.buildWaterMesh(simulation.world, waterGridRes)
        cubeMesh = MeshBuilders.buildUnitCubeMesh()
        sphereMesh = MeshBuilders.buildSphereMesh()
        cylinderMesh = MeshBuilders.buildCylinderMesh()
        frondMesh = MeshBuilders.buildPalmFrondMesh()

        caveMeshes.clear()
        for (cave in simulation.level.caves) {
            caveMeshes.add(MeshBuilders.buildCaveArchMesh(cave, simulation.world))
        }
        waterfallMeshes.clear()
        for (wf in simulation.level.waterfalls) {
            waterfallMeshes.add(MeshBuilders.buildWaterfallMesh(wf))
        }
        lastNanoTime = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / max(1, height).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 56f, aspect, 0.25f, 260f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastNanoTime) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastNanoTime = now

        if (turntablePreview) {
            previewAngle += dt * 38f
        } else {
            simulation.step(dt)
        }

        // Snapshot camera & environment
        val px: Float
        val py: Float
        val pz: Float
        val pYaw: Float
        val animPhase: Float
        val moveState: MovementState
        val camYaw: Float
        val camPitch: Float
        val camDist: Float
        val simTime: Float
        val timeOfDay: Float
        val weather: WeatherState

        synchronized(simulation.lock) {
            px = simulation.playerX
            py = simulation.playerY
            pz = simulation.playerZ
            pYaw = simulation.playerYaw
            animPhase = simulation.animPhase
            moveState = simulation.movementState
            camYaw = simulation.cameraYaw
            camPitch = simulation.cameraPitch
            camDist = simulation.cameraDistance
            simTime = simulation.simTime
            timeOfDay = simulation.timeOfDay
            weather = simulation.currentWeather
        }

        val camX: Float
        val camY: Float
        val camZ: Float
        val lookX: Float
        val lookY: Float
        val lookZ: Float

        if (turntablePreview) {
            camX = 0f
            camY = 1.65f
            camZ = 4.3f
            lookX = 0f
            lookY = 1.1f
            lookZ = 0f
        } else {
            val horiz = cos(camPitch) * camDist
            val rawCamX = px - sin(camYaw) * horiz
            val rawCamZ = pz + cos(camYaw) * horiz
            var rawCamY = py + 1.4f + sin(camPitch) * camDist
            val groundAtCam = simulation.world.getHeight(rawCamX, rawCamZ)
            if (rawCamY < groundAtCam + 0.65f) {
                rawCamY = groundAtCam + 0.65f
            }
            camX = rawCamX
            camY = rawCamY
            camZ = rawCamZ
            lookX = px
            lookY = py + 1.25f
            lookZ = pz
        }

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Compute dynamic sun/moon, sky & fog colors
        val underwaterCam = camY < -0.1f
        val skyColor = computeSkyColor(timeOfDay, weather, underwaterCam)
        val fogColor = if (underwaterCam) floatArrayOf(0.04f, 0.34f, 0.45f) else skyColor
        val fogDensity = when {
            underwaterCam -> 0.036f
            weather == WeatherState.RAIN -> 0.011f
            else -> 0.0052f
        }

        val sunAngle = ((timeOfDay - 6f) / 12f) * PI.toFloat()
        val sunDir = if (weather == WeatherState.NIGHT) {
            floatArrayOf(-0.35f, 0.7f, -0.45f)
        } else {
            floatArrayOf(cos(sunAngle) * 0.6f, max(0.18f, sin(sunAngle)), -0.55f)
        }
        val sunColor = when (weather) {
            WeatherState.SUNSET -> floatArrayOf(1.0f, 0.56f, 0.28f)
            WeatherState.NIGHT -> floatArrayOf(0.32f, 0.42f, 0.65f)
            WeatherState.RAIN -> floatArrayOf(0.55f, 0.62f, 0.70f)
            WeatherState.CLEAR -> floatArrayOf(1.0f, 0.94f, 0.80f)
        }
        val ambientSky = when (weather) {
            WeatherState.SUNSET -> floatArrayOf(0.52f, 0.35f, 0.42f)
            WeatherState.NIGHT -> floatArrayOf(0.14f, 0.18f, 0.30f)
            WeatherState.RAIN -> floatArrayOf(0.34f, 0.40f, 0.48f)
            WeatherState.CLEAR -> floatArrayOf(0.45f, 0.60f, 0.72f)
        }
        val ambientGround = floatArrayOf(0.22f, 0.20f, 0.18f)

        GLES30.glClearColor(skyColor[0], skyColor[1], skyColor[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        worldShader.use()
        GLES30.glUniform3fv(worldShader.uniform("uSunDir"), 1, sunDir, 0)
        GLES30.glUniform3fv(worldShader.uniform("uSunColor"), 1, sunColor, 0)
        GLES30.glUniform3fv(worldShader.uniform("uAmbientSky"), 1, ambientSky, 0)
        GLES30.glUniform3fv(worldShader.uniform("uAmbientGround"), 1, ambientGround, 0)
        GLES30.glUniform3f(worldShader.uniform("uCameraPos"), camX, camY, camZ)
        GLES30.glUniform3fv(worldShader.uniform("uFogColor"), 1, fogColor, 0)
        GLES30.glUniform1f(worldShader.uniform("uFogDensity"), fogDensity)
        GLES30.glUniform1f(worldShader.uniform("uTime"), simTime)
        GLES30.glUniform1f(worldShader.uniform("uAlpha"), 1f)

        if (turntablePreview) {
            drawTurntableStage(simTime)
            drawCharacter(0f, 0.1f, 0f, previewAngle, simTime * 2.2f, MovementState.IDLE)
            return
        }

        // 1. Terrain & Caves
        Matrix.setIdentityM(modelMatrix, 0)
        drawWorldMesh(terrainMesh, null, 0f, 1f)
        for (cm in caveMeshes) {
            Matrix.setIdentityM(modelMatrix, 0)
            drawWorldMesh(cm, null, 0f, 1f)
        }

        // 2. Palm Trees (swaying gently)
        for (tree in simulation.world.trees) {
            drawPalmTree(tree.x, tree.y, tree.z, tree.scale, tree.leanAngle, tree.rotY, simTime)
        }

        // 3. Rocks
        for (rock in simulation.world.rocks) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, rock.x, rock.y + rock.height * 0.35f, rock.z)
            Matrix.rotateM(modelMatrix, 0, rock.rotY, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, rock.radius * 1.9f, rock.height * 1.3f, rock.radius * 1.7f)
            drawWorldMesh(sphereMesh, floatArrayOf(0.42f, 0.41f, 0.40f), 1f, 1f)
        }

        // 4. Underwater Corals & Swimming Tropical Fish
        for (coral in simulation.world.corals) {
            val c = coralPalette[coral.colorIndex % coralPalette.size]
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, coral.x, coral.y, coral.z)
            Matrix.scaleM(modelMatrix, 0, 0.35f * coral.scale, 1.3f * coral.scale, 0.35f * coral.scale)
            drawWorldMesh(cylinderMesh, c, 1f, 1f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, coral.x + 0.25f * coral.scale, coral.y + 0.55f * coral.scale, coral.z)
            Matrix.rotateM(modelMatrix, 0, 28f, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.22f * coral.scale, 0.85f * coral.scale, 0.22f * coral.scale)
            drawWorldMesh(cylinderMesh, c, 1f, 1f)
        }

        for (fish in simulation.world.fishes) {
            val a = simTime * fish.speed + fish.phase
            val fx = fish.centerX + cos(a) * fish.orbitRadius
            val fz = fish.centerZ + sin(a) * fish.orbitRadius
            val fy = fish.centerY + sin(simTime * 2f + fish.phase) * 0.22f
            val fc = fishPalette[fish.colorIndex % fishPalette.size]
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, fx, fy, fz)
            Matrix.rotateM(modelMatrix, 0, (-a * 180f / PI.toFloat()), 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.24f, 0.18f, 0.52f)
            drawWorldMesh(sphereMesh, fc, 1f, 1f)
        }

        // 5. Interactables (Chests, Maps, Relics, Stranded Explorers, Shrines, Air Vents)
        synchronized(simulation.lock) {
            for (item in simulation.interactables) {
                if (item.collected && item.type != InteractableType.OXYGEN_BUBBLE) continue
                val iy = item.underwaterDepthOffset
                when (item.type) {
                    InteractableType.TREASURE_CHEST -> drawChest(item.x, iy, item.z, simTime)
                    InteractableType.TREASURE_MAP -> drawMapScroll(item.x, iy + 0.8f, item.z, simTime)
                    InteractableType.RARE_RELIC -> drawRelic(item.x, iy + 0.85f, item.z, simTime)
                    InteractableType.STRANDED_EXPLORER -> drawStrandedExplorer(item.x, iy, item.z, simTime)
                    InteractableType.ISLAND_SHRINE -> drawShrine(item.x, iy, item.z, simTime)
                    InteractableType.OXYGEN_BUBBLE -> drawOxygenVent(item.x, iy, item.z, simTime)
                }
            }
        }

        // 6. Sun / Moon orb & Clouds in sky
        drawSkyObjects(sunDir, weather, camX, camZ)

        // 7. Player 3D Character & Ground Shadow
        drawPlayerShadow(px, simulation.world.getHeight(px, pz), pz)
        drawCharacter(px, py, pz, pYaw * 180f / PI.toFloat(), animPhase, moveState)

        // 8. Waterfalls
        for (wf in waterfallMeshes) {
            Matrix.setIdentityM(modelMatrix, 0)
            drawWorldMesh(wf, null, 0f, 0.82f)
        }

        // 9. Particles (splashes, sparkles, bubbles, rain)
        synchronized(simulation.lock) {
            for (p in simulation.particles) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                val s = p.size * (p.life / p.maxLife).coerceIn(0.3f, 1f)
                Matrix.scaleM(modelMatrix, 0, s, if (p.vy < -8f) s * 4.5f else s, s)
                drawWorldMesh(sphereMesh, floatArrayOf(p.r, p.g, p.b), 1f, 0.85f)
            }
        }

        // 10. Animated Translucent Ocean Water Surface (rendered last for alpha blending!)
        GLES30.glDepthMask(false)
        waterShader.use()
        GLES30.glUniformMatrix4fv(waterShader.uniform("uMVP"), 1, false, vpMatrix, 0)
        GLES30.glUniform1f(waterShader.uniform("uTime"), simTime)
        GLES30.glUniform3fv(waterShader.uniform("uSunDir"), 1, sunDir, 0)
        GLES30.glUniform3fv(waterShader.uniform("uSunColor"), 1, sunColor, 0)
        GLES30.glUniform3fv(waterShader.uniform("uSkyColor"), 1, skyColor, 0)
        GLES30.glUniform3f(waterShader.uniform("uCameraPos"), camX, camY, camZ)
        GLES30.glUniform3fv(waterShader.uniform("uFogColor"), 1, fogColor, 0)
        GLES30.glUniform1f(waterShader.uniform("uFogDensity"), fogDensity)
        waterMesh.drawWater()
        GLES30.glDepthMask(true)
    }

    private fun drawWorldMesh(mesh: GlMesh, tint: FloatArray?, tintMix: Float, alpha: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        // Upper-left 3x3 of modelMatrix (uniform scale/rotation safe enough via inverse-transpose or normalize)
        normalMatrix[0] = modelMatrix[0]; normalMatrix[1] = modelMatrix[1]; normalMatrix[2] = modelMatrix[2]
        normalMatrix[3] = modelMatrix[4]; normalMatrix[4] = modelMatrix[5]; normalMatrix[5] = modelMatrix[6]
        normalMatrix[6] = modelMatrix[8]; normalMatrix[7] = modelMatrix[9]; normalMatrix[8] = modelMatrix[10]

        GLES30.glUniformMatrix4fv(worldShader.uniform("uMVP"), 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(worldShader.uniform("uModel"), 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix3fv(worldShader.uniform("uNormalMat"), 1, false, normalMatrix, 0)
        if (tint != null) {
            GLES30.glUniform3fv(worldShader.uniform("uTintOverride"), 1, tint, 0)
        } else {
            GLES30.glUniform3f(worldShader.uniform("uTintOverride"), 1f, 1f, 1f)
        }
        GLES30.glUniform1f(worldShader.uniform("uTintMix"), tintMix)
        GLES30.glUniform1f(worldShader.uniform("uAlpha"), alpha)
        mesh.drawWorld()
    }

    private fun drawTurntableStage(time: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, -0.35f, 0f)
        Matrix.scaleM(modelMatrix, 0, 3.2f, 0.7f, 3.2f)
        drawWorldMesh(cylinderMesh, floatArrayOf(0.92f, 0.82f, 0.56f), 1f, 1f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, -0.45f, 0f)
        Matrix.scaleM(modelMatrix, 0, 12f, 0.25f, 12f)
        drawWorldMesh(cylinderMesh, floatArrayOf(0.06f, 0.52f, 0.65f), 1f, 0.85f)

        drawPalmTree(-1.8f, 0.1f, -1.5f, 0.62f, 0.15f, 35f, time)
    }

    private fun drawPalmTree(x: Float, y: Float, z: Float, scale: Float, lean: Float, rotY: Float, time: Float) {
        val sway = sin(time * 1.4f + x * 0.5f) * 3.0f
        // Trunk in 3 curved segments
        var curX = x
        var curY = y
        var curZ = z
        for (seg in 0..2) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, curX, curY, curZ)
            Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, (lean * 45f) + sway * (seg + 1) * 0.4f, 1f, 0f, 0f)
            val segH = 1.6f * scale
            val thick = (0.34f - seg * 0.06f) * scale
            Matrix.scaleM(modelMatrix, 0, thick, segH, thick)
            drawWorldMesh(cylinderMesh, floatArrayOf(0.48f, 0.33f, 0.20f), 1f, 1f)

            val rad = rotY * PI.toFloat() / 180f
            val tiltRad = ((lean * 45f) + sway * (seg + 1) * 0.4f) * PI.toFloat() / 180f
            curY += cos(tiltRad) * segH * 0.92f
            curX += sin(rad) * sin(tiltRad) * segH * 0.9f
            curZ += cos(rad) * sin(tiltRad) * segH * 0.9f
        }

        // 6 arched palm fronds
        for (f in 0 until 6) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, curX, curY, curZ)
            Matrix.rotateM(modelMatrix, 0, f * 60f + rotY, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, sway * 1.4f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
            drawWorldMesh(frondMesh, null, 0f, 1f)
        }
    }

    private fun drawPlayerShadow(x: Float, groundY: Float, z: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, groundY + 0.04f, z)
        Matrix.scaleM(modelMatrix, 0, 0.85f, 0.05f, 0.85f)
        drawWorldMesh(sphereMesh, floatArrayOf(0.05f, 0.08f, 0.12f), 1f, 0.42f)
    }

    private fun drawCharacter(x: Float, y: Float, z: Float, yawDeg: Float, phase: Float, state: MovementState) {
        val skin = skinTones[appearance.skinToneIndex.coerceIn(0, skinTones.lastIndex)]
        val outfit = outfitColors[appearance.outfitIndex.coerceIn(0, outfitColors.lastIndex)]
        val pants = pantsColors[appearance.outfitIndex.coerceIn(0, pantsColors.lastIndex)]
        val packColor = backpackColors[appearance.backpackIndex.coerceIn(0, backpackColors.lastIndex)]

        val limbSwing = when (state) {
            MovementState.IDLE -> sin(phase) * 4f
            MovementState.WALKING -> sin(phase) * 32f
            MovementState.RUNNING -> sin(phase) * 52f
            MovementState.JUMPING -> 35f
            MovementState.SWIMMING, MovementState.DIVING -> sin(phase * 1.2f) * 42f
            MovementState.CLIMBING -> sin(phase * 1.5f) * 48f
        }
        val bodyPitch = when (state) {
            MovementState.SWIMMING -> 58f
            MovementState.DIVING -> 78f
            MovementState.RUNNING -> 14f
            MovementState.CLIMBING -> -12f
            else -> 0f
        }
        val bobY = if (state == MovementState.WALKING || state == MovementState.RUNNING) {
            kotlin.math.abs(sin(phase)) * 0.09f
        } else 0f

        fun drawPart(ox: Float, oy: Float, oz: Float, rx: Float, sx: Float, sy: Float, sz: Float, mesh: GlMesh, col: FloatArray) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, y + bobY + 0.95f, z)
            Matrix.rotateM(modelMatrix, 0, -yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, bodyPitch, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, ox, oy - 0.95f, oz)
            Matrix.rotateM(modelMatrix, 0, rx, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            drawWorldMesh(mesh, col, 1f, 1f)
        }

        // Legs
        drawPart(-0.14f, 0.35f, 0f, limbSwing, 0.21f, 0.62f, 0.22f, cubeMesh, pants)
        drawPart(0.14f, 0.35f, 0f, -limbSwing, 0.21f, 0.62f, 0.22f, cubeMesh, pants)

        // Torso
        drawPart(0f, 0.96f, 0f, 0f, 0.52f, 0.66f, 0.30f, cubeMesh, outfit)

        // Backpack
        drawPart(0f, 0.98f, 0.21f, 0f, 0.38f, 0.46f, 0.18f, cubeMesh, packColor)

        // Arms
        val armOffset = if (state == MovementState.CLIMBING) -50f else 0f
        drawPart(-0.36f, 0.98f, 0f, -limbSwing + armOffset, 0.17f, 0.56f, 0.18f, cubeMesh, skin)
        drawPart(0.36f, 0.98f, 0f, limbSwing + armOffset, 0.17f, 0.56f, 0.18f, cubeMesh, skin)

        // Head
        drawPart(0f, 1.50f, 0f, 0f, 0.40f, 0.40f, 0.40f, sphereMesh, skin)

        // Headwear
        when (appearance.hatIndex) {
            1 -> { // Straw Sun Hat
                drawPart(0f, 1.66f, 0f, 0f, 0.68f, 0.08f, 0.68f, cylinderMesh, floatArrayOf(0.91f, 0.78f, 0.44f))
                drawPart(0f, 1.72f, 0f, 0f, 0.38f, 0.16f, 0.38f, cylinderMesh, floatArrayOf(0.84f, 0.68f, 0.32f))
            }
            2 -> { // Captain Cap
                drawPart(0f, 1.68f, 0f, 0f, 0.42f, 0.15f, 0.42f, cylinderMesh, floatArrayOf(0.10f, 0.22f, 0.42f))
                drawPart(0f, 1.66f, -0.22f, 0f, 0.34f, 0.05f, 0.18f, cubeMesh, floatArrayOf(0.95f, 0.75f, 0.22f))
            }
            3 -> { // Explorer Bandana
                drawPart(0f, 1.60f, 0f, 0f, 0.43f, 0.14f, 0.43f, cylinderMesh, floatArrayOf(0.88f, 0.26f, 0.22f))
            }
        }
    }

    private fun drawChest(x: Float, y: Float, z: Float, time: Float) {
        val pulse = 0.06f * sin(time * 3f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + 0.35f + pulse, z)
        Matrix.scaleM(modelMatrix, 0, 0.9f, 0.62f, 0.62f)
        drawWorldMesh(cubeMesh, floatArrayOf(0.55f, 0.30f, 0.14f), 1f, 1f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + 0.68f + pulse, z)
        Matrix.scaleM(modelMatrix, 0, 0.94f, 0.14f, 0.66f)
        drawWorldMesh(cubeMesh, floatArrayOf(0.98f, 0.78f, 0.20f), 1f, 1f)
    }

    private fun drawMapScroll(x: Float, y: Float, z: Float, time: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + 0.15f * sin(time * 2.5f), z)
        Matrix.rotateM(modelMatrix, 0, time * 55f, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, 25f, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, 0.22f, 0.75f, 0.22f)
        drawWorldMesh(cylinderMesh, floatArrayOf(0.96f, 0.89f, 0.66f), 1f, 1f)
    }

    private fun drawRelic(x: Float, y: Float, z: Float, time: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + 0.18f * sin(time * 3f), z)
        Matrix.rotateM(modelMatrix, 0, time * 70f, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, 0.55f, 0.55f, 0.55f)
        drawWorldMesh(sphereMesh, floatArrayOf(0.32f, 0.94f, 0.88f), 1f, 1f)
    }

    private fun drawStrandedExplorer(x: Float, y: Float, z: Float, time: Float) {
        val waveArm = 135f + sin(time * 5f) * 28f
        fun part(ox: Float, oy: Float, oz: Float, rz: Float, sx: Float, sy: Float, sz: Float, mesh: GlMesh, col: FloatArray) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x + ox, y + oy, z + oz)
            Matrix.rotateM(modelMatrix, 0, rz, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            drawWorldMesh(mesh, col, 1f, 1f)
        }
        part(-0.13f, 0.35f, 0f, 0f, 0.2f, 0.6f, 0.2f, cubeMesh, floatArrayOf(0.24f, 0.35f, 0.52f))
        part(0.13f, 0.35f, 0f, 0f, 0.2f, 0.6f, 0.2f, cubeMesh, floatArrayOf(0.24f, 0.35f, 0.52f))
        part(0f, 0.96f, 0f, 0f, 0.5f, 0.65f, 0.28f, cubeMesh, floatArrayOf(0.98f, 0.45f, 0.22f))
        part(-0.35f, 1.05f, 0f, waveArm, 0.16f, 0.55f, 0.16f, cubeMesh, floatArrayOf(0.86f, 0.67f, 0.52f))
        part(0.35f, 1.05f, 0f, -waveArm, 0.16f, 0.55f, 0.16f, cubeMesh, floatArrayOf(0.86f, 0.67f, 0.52f))
        part(0f, 1.50f, 0f, 0f, 0.38f, 0.38f, 0.38f, sphereMesh, floatArrayOf(0.86f, 0.67f, 0.52f))
    }

    private fun drawShrine(x: Float, y: Float, z: Float, time: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, 0.9f, 2.2f, 0.9f)
        drawWorldMesh(cylinderMesh, floatArrayOf(0.62f, 0.66f, 0.70f), 1f, 1f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + 2.55f + 0.18f * sin(time * 2.5f), z)
        Matrix.rotateM(modelMatrix, 0, time * 50f, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, 0.65f, 0.65f, 0.65f)
        drawWorldMesh(sphereMesh, floatArrayOf(0.95f, 0.72f, 0.98f), 1f, 1f)
    }

    private fun drawOxygenVent(x: Float, y: Float, z: Float, time: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + 0.1f, z)
        Matrix.scaleM(modelMatrix, 0, 0.85f, 0.35f, 0.85f)
        drawWorldMesh(cylinderMesh, floatArrayOf(0.18f, 0.52f, 0.62f), 1f, 1f)

        for (b in 0..2) {
            val cycle = ((time * 0.85f + b * 0.33f) % 1.0f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, y + 0.4f + cycle * 2.6f, z)
            val s = 0.25f + (1f - cycle) * 0.16f
            Matrix.scaleM(modelMatrix, 0, s, s, s)
            drawWorldMesh(sphereMesh, floatArrayOf(0.55f, 0.96f, 1f), 1f, 0.72f)
        }
    }

    private fun drawSkyObjects(sunDir: FloatArray, weather: WeatherState, camX: Float, camZ: Float) {
        val orbColor = when (weather) {
            WeatherState.NIGHT -> floatArrayOf(0.88f, 0.92f, 1.0f)
            WeatherState.SUNSET -> floatArrayOf(1.0f, 0.48f, 0.20f)
            else -> floatArrayOf(1.0f, 0.95f, 0.72f)
        }
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camX + sunDir[0] * 140f, sunDir[1] * 140f, camZ + sunDir[2] * 140f)
        Matrix.scaleM(modelMatrix, 0, 9f, 9f, 9f)
        drawWorldMesh(sphereMesh, orbColor, 1f, 1f)
    }

    private fun computeSkyColor(timeOfDay: Float, weather: WeatherState, underwater: Boolean): FloatArray {
        if (underwater) return floatArrayOf(0.03f, 0.30f, 0.42f)
        return when (weather) {
            WeatherState.NIGHT -> floatArrayOf(0.04f, 0.07f, 0.16f)
            WeatherState.RAIN -> floatArrayOf(0.24f, 0.32f, 0.40f)
            WeatherState.SUNSET -> floatArrayOf(0.88f, 0.48f, 0.34f)
            WeatherState.CLEAR -> {
                val noonFactor = sin(((timeOfDay - 6f) / 12f).coerceIn(0f, 1f) * PI.toFloat())
                floatArrayOf(
                    0.35f + 0.12f * (1f - noonFactor),
                    0.72f - 0.12f * (1f - noonFactor),
                    0.96f - 0.15f * (1f - noonFactor)
                )
            }
        }
    }

    companion object {
        val skinTones = listOf(
            floatArrayOf(0.96f, 0.82f, 0.72f),
            floatArrayOf(0.92f, 0.74f, 0.58f),
            floatArrayOf(0.84f, 0.62f, 0.46f),
            floatArrayOf(0.69f, 0.47f, 0.32f),
            floatArrayOf(0.51f, 0.33f, 0.22f),
            floatArrayOf(0.36f, 0.22f, 0.14f)
        )
        val outfitColors = listOf(
            floatArrayOf(0.08f, 0.72f, 0.74f), // Tropical Teal
            floatArrayOf(0.14f, 0.34f, 0.65f), // Mariner Blue
            floatArrayOf(0.96f, 0.44f, 0.30f), // Coral Diver
            floatArrayOf(0.24f, 0.58f, 0.34f)  // Island Ranger
        )
        val pantsColors = listOf(
            floatArrayOf(0.84f, 0.75f, 0.56f),
            floatArrayOf(0.16f, 0.22f, 0.32f),
            floatArrayOf(0.18f, 0.26f, 0.30f),
            floatArrayOf(0.28f, 0.24f, 0.18f)
        )
        val backpackColors = listOf(
            floatArrayOf(0.86f, 0.56f, 0.20f),
            floatArrayOf(0.78f, 0.24f, 0.24f),
            floatArrayOf(0.18f, 0.54f, 0.72f),
            floatArrayOf(0.28f, 0.64f, 0.36f),
            floatArrayOf(0.46f, 0.32f, 0.62f),
            floatArrayOf(0.24f, 0.26f, 0.30f)
        )
        val coralPalette = listOf(
            floatArrayOf(0.98f, 0.42f, 0.52f),
            floatArrayOf(0.98f, 0.65f, 0.22f),
            floatArrayOf(0.68f, 0.38f, 0.94f),
            floatArrayOf(0.22f, 0.92f, 0.74f),
            floatArrayOf(0.96f, 0.88f, 0.32f)
        )
        val fishPalette = listOf(
            floatArrayOf(1.0f, 0.62f, 0.18f),
            floatArrayOf(0.24f, 0.84f, 0.96f),
            floatArrayOf(0.98f, 0.88f, 0.24f),
            floatArrayOf(0.96f, 0.36f, 0.58f)
        )
    }
}

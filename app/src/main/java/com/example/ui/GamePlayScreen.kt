package com.example.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScubaDiving
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.GameSettings
import com.example.game.CharacterAppearance
import com.example.game.GameSimulation
import com.example.game.HudSnapshot
import com.example.game.InteractableType
import com.example.game.MovementState
import com.example.render.SeaShoreRenderer
import com.example.ui.theme.AbyssNavy
import com.example.ui.theme.AmberSunset
import com.example.ui.theme.CoastalCard
import com.example.ui.theme.CoralRed
import com.example.ui.theme.EmeraldPalm
import com.example.ui.theme.LagoonTeal
import com.example.ui.theme.MistBlue
import com.example.ui.theme.SandIvory
import com.example.ui.theme.SeafoamMint
import com.example.ui.theme.SunlitGold
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun GamePlayScreen(
    simulation: GameSimulation,
    hud: HudSnapshot,
    appearance: CharacterAppearance,
    settings: GameSettings,
    isPaused: Boolean,
    saveBanner: String?,
    onTogglePause: (Boolean) -> Unit,
    onRestartLevel: () -> Unit,
    onSaveAndQuit: () -> Unit,
    onNextLevel: (Int) -> Unit
) {
    BackHandler {
        onTogglePause(!isPaused)
    }

    val renderer = remember(simulation) {
        SeaShoreRenderer(
            simulation = simulation,
            appearance = appearance,
            terrainGridRes = settings.graphicsQuality.terrainGridRes,
            waterGridRes = settings.graphicsQuality.waterGridRes,
            turntablePreview = false
        )
    }
    renderer.appearance = appearance

    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    DisposableEffect(simulation) {
        onDispose { glViewRef?.onPause() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 3D OpenGL ES Viewport
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Full-screen touch camera orbit gesture layer (behind HUD buttons)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(settings.cameraSensitivity) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val sens = 0.0065f * settings.cameraSensitivity
                        simulation.rotateCamera(
                            deltaYaw = dragAmount.x * sens,
                            deltaPitch = dragAmount.y * sens * 0.75f
                        )
                    }
                }
        )

        // HUD Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // Top Left: Health, Stamina, Oxygen & Zone Badge
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .widthIn(max = 220.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VitalsCard(hud = hud)
                Text(
                    text = "${hud.currentZone} • ${hud.movementState.name.lowercase().replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SandIvory,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(AbyssNavy.copy(alpha = 0.68f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            // Top Center: Toast & Save Banner
            Column(
                modifier = Modifier.align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(
                    visible = hud.toastMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Text(
                        text = hud.toastMessage.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        color = AbyssNavy,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(SunlitGold)
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
                if (saveBanner != null) {
                    Text(
                        text = saveBanner,
                        style = MaterialTheme.typography.labelSmall,
                        color = SeafoamMint,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(AbyssNavy.copy(alpha = 0.78f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Top Right: Counters, Weather, Mini-Map & Pause
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(AbyssNavy.copy(alpha = 0.72f))
                            .border(1.dp, LagoonTeal.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HudCounter(Icons.Filled.WorkspacePremium, "${hud.treasuresCollected}/${hud.treasuresTotal}", SunlitGold)
                        HudCounter(Icons.Filled.Groups, "${hud.explorersRescued}/${hud.explorersTotal}", EmeraldPalm)
                        HudCounter(Icons.Filled.Map, "${hud.mapsFound}/${hud.mapsTotal}", LagoonTeal)
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(AbyssNavy.copy(alpha = 0.68f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.WbSunny, contentDescription = null, tint = SunlitGold, modifier = Modifier.size(14.dp))
                        Text(
                            text = "${hud.weather.label} • ${formatTime(hud.timeOfDay)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MistBlue
                        )
                    }
                }

                MiniMapView(hud = hud)

                FilledIconButton(
                    onClick = { onTogglePause(true) },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = AbyssNavy.copy(alpha = 0.8f),
                        contentColor = SandIvory
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("pause_button")
                ) {
                    Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.cd_pause_button))
                }
            }

            // Bottom Left: Virtual Joystick
            VirtualJoystick(
                onMove = { jx, jy ->
                    simulation.joyX = jx
                    simulation.joyY = jy
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            )

            // Bottom Right: Action Controls (Interact, Swim/Dive, Run, Jump/Climb)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hud.nearbyPrompt != null) {
                    Button(
                        onClick = { simulation.requestInteract() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SunlitGold,
                            contentColor = AbyssNavy
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("interact_button")
                    ) {
                        Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(hud.nearbyPrompt, style = MaterialTheme.typography.labelLarge)
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Run Toggle Button
                    ActionRoundButton(
                        label = stringResource(R.string.btn_run),
                        icon = Icons.Filled.DirectionsRun,
                        active = hud.isSprinting,
                        containerColor = if (hud.isSprinting) AmberSunset else CoastalCard.copy(alpha = 0.86f),
                        onClick = { simulation.isRunningToggle = !simulation.isRunningToggle },
                        testTag = "run_button"
                    )

                    // Swim / Dive Hold Button
                    HoldActionButton(
                        label = stringResource(R.string.btn_swim),
                        icon = Icons.Filled.ScubaDiving,
                        active = hud.isDiving,
                        onHoldChanged = { held -> simulation.isDiveHeld = held },
                        testTag = "swim_button"
                    )

                    // Jump / Climb Primary Button
                    ActionRoundButton(
                        label = if (hud.movementState == MovementState.CLIMBING) "Climb" else stringResource(R.string.btn_jump),
                        icon = Icons.Filled.ArrowUpward,
                        active = false,
                        sizeDp = 72,
                        containerColor = LagoonTeal,
                        contentColor = AbyssNavy,
                        onClick = { simulation.requestJump() },
                        testTag = "jump_button"
                    )
                }
            }
        }

        // Pause Modal
        if (isPaused && !hud.levelCompleted && !hud.playerDefeated) {
            PauseModal(
                levelTitle = "Level ${hud.levelNumber}: ${hud.levelTitle}",
                onResume = { onTogglePause(false) },
                onRestart = onRestartLevel,
                onSaveAndQuit = onSaveAndQuit
            )
        }

        // Level Complete Modal
        if (hud.levelCompleted) {
            LevelCompleteModal(
                hud = hud,
                hasNextLevel = hud.levelNumber < 5,
                onNextLevel = { onNextLevel(hud.levelNumber + 1) },
                onReplay = onRestartLevel,
                onExit = onSaveAndQuit
            )
        }

        // Defeated / Respawn Modal
        if (hud.playerDefeated) {
            DefeatedModal(
                onRespawn = { simulation.respawnPlayer() },
                onExit = onSaveAndQuit
            )
        }
    }
}

@Composable
private fun VitalsCard(hud: HudSnapshot) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(AbyssNavy.copy(alpha = 0.74f))
            .border(1.dp, LagoonTeal.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        VitalBar("HP", hud.health / 100f, CoralRed)
        VitalBar("STM", hud.stamina / 100f, SunlitGold)
        if (hud.isUnderwater || hud.oxygen < 99f) {
            VitalBar("O2", hud.oxygen / 100f, LagoonTeal)
        }
    }
}

@Composable
private fun VitalBar(label: String, progress: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SandIvory,
            modifier = Modifier.width(30.dp)
        )
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = color,
            trackColor = Color.White.copy(alpha = 0.16f),
            modifier = Modifier
                .weight(1f)
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun HudCounter(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = SandIvory)
    }
}

@Composable
private fun MiniMapView(hud: HudSnapshot) {
    Box(
        modifier = Modifier
            .size(94.dp)
            .clip(CircleShape)
            .background(AbyssNavy.copy(alpha = 0.78f))
            .border(2.dp, LagoonTeal.copy(alpha = 0.65f), CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val center = Offset(r, r)
            val scale = r / (hud.worldBound * 1.05f)

            // Islands
            for ((ix, iz, ir) in hud.islandCenters) {
                val mx = center.x + ix * scale
                val mz = center.y + iz * scale
                drawCircle(
                    color = Color(0xFF2B6B4F),
                    radius = ir * scale,
                    center = Offset(mx, mz)
                )
            }

            // Objectives
            for (m in hud.markers) {
                val mx = center.x + m.x * scale
                val mz = center.y + m.z * scale
                val col = when (m.type) {
                    InteractableType.TREASURE_CHEST, InteractableType.RARE_RELIC -> SunlitGold
                    InteractableType.STRANDED_EXPLORER -> EmeraldPalm
                    InteractableType.TREASURE_MAP -> LagoonTeal
                    else -> Color.White
                }
                drawCircle(color = col, radius = 3.5.dp.toPx(), center = Offset(mx, mz))
            }

            // Player position & heading arrow
            val px = center.x + hud.playerX * scale
            val pz = center.y + hud.playerZ * scale
            rotate(degrees = hud.playerYawDeg, pivot = Offset(px, pz)) {
                val path = Path().apply {
                    moveTo(px, pz - 6.dp.toPx())
                    lineTo(px + 4.dp.toPx(), pz + 4.dp.toPx())
                    lineTo(px - 4.dp.toPx(), pz + 4.dp.toPx())
                    close()
                }
                drawPath(path, color = CoralRed)
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val maxRadiusPx = 110f

    Box(
        modifier = modifier
            .size(134.dp)
            .clip(CircleShape)
            .background(AbyssNavy.copy(alpha = 0.45f))
            .border(2.dp, LagoonTeal.copy(alpha = 0.5f), CircleShape)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val downEvent = awaitPointerEvent()
                        val downChange = downEvent.changes.firstOrNull { it.pressed } ?: continue
                        val center = Offset(size.width / 2f, size.height / 2f)
                        while (true) {
                            val event = awaitPointerEvent()
                            val active = event.changes.firstOrNull { it.id == downChange.id }
                            if (active == null || !active.pressed) {
                                knobOffset = Offset.Zero
                                onMove(0f, 0f)
                                break
                            }
                            active.consume()
                            val delta = active.position - center
                            val dist = sqrt(delta.x * delta.x + delta.y * delta.y)
                            val clampedDist = min(dist, maxRadiusPx)
                            val angle = atan2(delta.y, delta.x)
                            val kx = cos(angle) * clampedDist
                            val ky = sin(angle) * clampedDist
                            knobOffset = Offset(kx, ky)
                            // Screen up is -Y, map to forward +Y
                            onMove(kx / maxRadiusPx, -ky / maxRadiusPx)
                        }
                    }
                }
            }
            .testTag("virtual_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = SeafoamMint.copy(alpha = 0.25f),
                radius = 22.dp.toPx(),
                center = c + knobOffset
            )
            drawCircle(
                color = SandIvory.copy(alpha = 0.85f),
                radius = 18.dp.toPx(),
                center = c + knobOffset
            )
        }
    }
}

@Composable
private fun ActionRoundButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    sizeDp: Int = 60,
    containerColor: Color = CoastalCard.copy(alpha = 0.86f),
    contentColor: Color = SandIvory,
    onClick: () -> Unit,
    testTag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Button(
            onClick = onClick,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = containerColor,
                contentColor = contentColor
            ),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            modifier = Modifier
                .size(sizeDp.dp)
                .border(
                    width = if (active) 2.dp else 1.dp,
                    color = if (active) SunlitGold else LagoonTeal.copy(alpha = 0.45f),
                    shape = CircleShape
                )
                .testTag(testTag)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size((sizeDp * 0.44f).dp))
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = SandIvory)
    }
}

@Composable
private fun HoldActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onHoldChanged: (Boolean) -> Unit,
    testTag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(if (active) LagoonTeal else CoastalCard.copy(alpha = 0.86f))
                .border(
                    width = if (active) 2.dp else 1.dp,
                    color = if (active) SunlitGold else LagoonTeal.copy(alpha = 0.45f),
                    shape = CircleShape
                )
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.any { it.pressed }
                            onHoldChanged(pressed)
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) AbyssNavy else SandIvory,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = SandIvory)
    }
}

@Composable
private fun PauseModal(
    levelTitle: String,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onSaveAndQuit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssNavy.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CoastalCard),
            modifier = Modifier.widthIn(min = 290.dp, max = 380.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.paused_title), style = MaterialTheme.typography.headlineMedium, color = SunlitGold)
                Text(levelTitle, style = MaterialTheme.typography.bodyMedium, color = MistBlue)
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = SunlitGold, contentColor = AbyssNavy),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.resume_game))
                }
                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restart_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = MistBlue)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.restart_island), color = SandIvory)
                }
                OutlinedButton(
                    onClick = onSaveAndQuit,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_and_quit_button")
                ) {
                    Text(stringResource(R.string.save_and_quit), color = SandIvory)
                }
            }
        }
    }
}

@Composable
private fun LevelCompleteModal(
    hud: HudSnapshot,
    hasNextLevel: Boolean,
    onNextLevel: () -> Unit,
    onReplay: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssNavy.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CoastalCard),
            modifier = Modifier.widthIn(min = 300.dp, max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.mission_complete),
                    style = MaterialTheme.typography.headlineMedium,
                    color = SunlitGold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = hud.levelTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = SandIvory
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (s in 1..3) {
                        Icon(
                            imageVector = if (s <= hud.earnedStars) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = null,
                            tint = SunlitGold,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Text(
                    text = "Time: ${hud.elapsedSeconds}s  •  Treasures: ${hud.treasuresCollected}/${hud.treasuresTotal}  •  Rescued: ${hud.explorersRescued}/${hud.explorersTotal}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistBlue,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (hasNextLevel) {
                    Button(
                        onClick = onNextLevel,
                        colors = ButtonDefaults.buttonColors(containerColor = SunlitGold, contentColor = AbyssNavy),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("next_island_button")
                    ) {
                        Text(stringResource(R.string.next_island), fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = onReplay,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Replay Island", color = SandIvory)
                }
                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Return to Menu", color = MistBlue)
                }
            }
        }
    }
}

@Composable
private fun DefeatedModal(
    onRespawn: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssNavy.copy(alpha = 0.8f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CoastalCard),
            modifier = Modifier.widthIn(min = 280.dp, max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Filled.Favorite, contentDescription = null, tint = CoralRed, modifier = Modifier.size(38.dp))
                Text("Out of Breath!", style = MaterialTheme.typography.headlineMedium, color = CoralRed)
                Text(
                    "The ocean waves swept you back to shore. Ready to dive back in?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistBlue,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onRespawn,
                    colors = ButtonDefaults.buttonColors(containerColor = LagoonTeal, contentColor = AbyssNavy),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Respawn at Camp")
                }
                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Return to Menu", color = SandIvory)
                }
            }
        }
    }
}

private fun formatTime(hourFloat: Float): String {
    val totalMin = ((hourFloat % 24f) * 60f).toInt()
    val h = (totalMin / 60) % 24
    val m = totalMin % 60
    return String.format("%02d:%02d", h, m)
}

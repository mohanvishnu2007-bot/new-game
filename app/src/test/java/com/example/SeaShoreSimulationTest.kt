package com.example

import com.example.game.GameSimulation
import com.example.game.InteractableType
import com.example.game.LevelCatalog
import com.example.game.MovementState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeaShoreSimulationTest {

    @Test
    fun allFiveLevelsHaveValidTerrainAndObjectives() {
        assertEquals(5, LevelCatalog.levels.size)
        for (level in LevelCatalog.levels) {
            val sim = GameSimulation(level)
            val spawnHeight = sim.world.getHeight(level.spawnX, level.spawnZ)
            assertTrue("Spawn for level ${level.levelNumber} should be near or above water", spawnHeight > -1.0f)
            assertTrue(level.treasuresTotal >= 3)
            assertTrue(level.explorersTotal >= 1)
            assertTrue(level.mapsTotal >= 1)
        }
    }

    @Test
    fun playerCanWalkJumpSwimAndCompleteMission() {
        val level = LevelCatalog.getLevel(1)
        val sim = GameSimulation(level)
        val startX = sim.playerX
        val startZ = sim.playerZ

        // Move forward using virtual joystick
        sim.joyX = 0.8f
        sim.joyY = 0.6f
        sim.isRunningToggle = true
        repeat(20) { sim.step(0.03f) }

        val movedDist = kotlin.math.hypot(sim.playerX - startX, sim.playerZ - startZ)
        assertTrue("Player should move across island", movedDist > 1.5f)
        assertTrue(sim.stamina < 100f)

        // Jump from current spot
        sim.joyX = 0f
        sim.joyY = 0f
        sim.requestJump()
        sim.step(0.02f)
        assertTrue(sim.velY > 0f)
        assertEquals(MovementState.JUMPING, sim.movementState)
        val coreItems = sim.interactables.filter {
            it.type != InteractableType.OXYGEN_BUBBLE && it.type != InteractableType.ISLAND_SHRINE
        }
        for (item in coreItems) {
            synchronized(sim.lock) {
                sim.playerX = item.x
                sim.playerZ = item.z
                sim.playerY = item.underwaterDepthOffset + 0.5f
            }
            sim.requestInteract()
            sim.step(0.02f)
        }

        val snap = sim.snapshotHud()
        assertTrue("Level 1 should complete when all core objectives collected", snap.levelCompleted)
        assertTrue("Stars should be awarded", snap.earnedStars in 1..3)
    }
}

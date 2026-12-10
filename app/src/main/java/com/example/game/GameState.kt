package com.example.game

import androidx.compose.runtime.Immutable

enum class MovementState {
    IDLE,
    WALKING,
    RUNNING,
    JUMPING,
    SWIMMING,
    DIVING,
    CLIMBING
}

enum class WeatherState(val label: String) {
    CLEAR("Clear Breeze"),
    SUNSET("Golden Dusk"),
    RAIN("Tropical Storm"),
    NIGHT("Starlit Night")
}

@Immutable
data class CharacterAppearance(
    val explorerName: String = "Captain Kai",
    val skinToneIndex: Int = 2,
    val outfitIndex: Int = 0,
    val hatIndex: Int = 1,
    val backpackIndex: Int = 0
)

@Immutable
data class MiniMapMarker(
    val x: Float,
    val z: Float,
    val type: InteractableType
)

@Immutable
data class HudSnapshot(
    val levelNumber: Int = 1,
    val levelTitle: String = "Welcome to Sea Shore",
    val playerX: Float = 0f,
    val playerY: Float = 2f,
    val playerZ: Float = 0f,
    val playerYawDeg: Float = 0f,
    val movementState: MovementState = MovementState.IDLE,
    val health: Float = 100f,
    val stamina: Float = 100f,
    val oxygen: Float = 100f,
    val isUnderwater: Boolean = false,
    val isSprinting: Boolean = false,
    val isDiving: Boolean = false,
    val treasuresCollected: Int = 0,
    val treasuresTotal: Int = 3,
    val explorersRescued: Int = 0,
    val explorersTotal: Int = 1,
    val mapsFound: Int = 0,
    val mapsTotal: Int = 1,
    val currentZone: String = "Golden Beach",
    val nearbyPrompt: String? = null,
    val nearbyType: InteractableType? = null,
    val toastMessage: String? = null,
    val elapsedSeconds: Int = 0,
    val timeOfDay: Float = 11f,
    val weather: WeatherState = WeatherState.CLEAR,
    val levelCompleted: Boolean = false,
    val playerDefeated: Boolean = false,
    val earnedStars: Int = 0,
    val markers: List<MiniMapMarker> = emptyList(),
    val islandCenters: List<Triple<Float, Float, Float>> = emptyList(),
    val worldBound: Float = 90f
)

data class Particle3D(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var life: Float,
    var maxLife: Float,
    var r: Float,
    var g: Float,
    var b: Float,
    var size: Float
)

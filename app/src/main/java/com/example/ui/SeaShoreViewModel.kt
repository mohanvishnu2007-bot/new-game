package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SeaShoreAudioEngine
import com.example.data.GameRepository
import com.example.data.GameSettings
import com.example.data.HatStyle
import com.example.data.LevelProgress
import com.example.data.LevelStatus
import com.example.data.OutfitStyle
import com.example.data.PlayerProfile
import com.example.data.SettingsRepository
import com.example.game.CharacterAppearance
import com.example.game.GameSimulation
import com.example.game.HudSnapshot
import com.example.game.LevelCatalog
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

sealed interface ScreenRoute {
    data object MainMenu : ScreenRoute
    data object Missions : ScreenRoute
    data object Character : ScreenRoute
    data object Settings : ScreenRoute
    data class Playing(val levelNumber: Int) : ScreenRoute
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class SeaShoreViewModel(
    private val gameRepository: GameRepository,
    private val settingsRepository: SettingsRepository,
    private val currentUserId: String,
    private val initialDisplayName: String?
) : ViewModel() {

    val audioEngine = SeaShoreAudioEngine()

    private val _currentRoute = MutableStateFlow<ScreenRoute>(ScreenRoute.MainMenu)
    val currentRoute: StateFlow<ScreenRoute> = _currentRoute.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _saveBanner = MutableStateFlow<String?>(null)
    val saveBanner: StateFlow<String?> = _saveBanner.asStateFlow()

    val settings: StateFlow<GameSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, GameSettings())

    val profileState: StateFlow<UiState<PlayerProfile?>> = gameRepository.observeProfile(currentUserId)
        .map<PlayerProfile?, UiState<PlayerProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load explorer profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val progressState: StateFlow<UiState<List<LevelProgress>>> = gameRepository.observeLevelProgress(currentUserId)
        .map<List<LevelProgress>, UiState<List<LevelProgress>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing level progress", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load level progress"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _activeSimulation = MutableStateFlow<GameSimulation?>(null)
    val activeSimulation: StateFlow<GameSimulation?> = _activeSimulation.asStateFlow()

    private val _hudSnapshot = MutableStateFlow(HudSnapshot())
    val hudSnapshot: StateFlow<HudSnapshot> = _hudSnapshot.asStateFlow()

    private var hudTickerJob: Job? = null
    private var autoSaveJob: Job? = null
    private var lastSavedComplete = false

    init {
        viewModelScope.launch {
            gameRepository.ensureProfileExists(currentUserId, initialDisplayName)
        }
        audioEngine.startAmbientLoop()
        viewModelScope.launch {
            settings.collect { s ->
                audioEngine.musicEnabled = s.musicEnabled
                audioEngine.sfxEnabled = s.sfxEnabled
                _activeSimulation.value?.weatherPreference = s.weatherPreference
            }
        }
    }

    fun currentAppearance(): CharacterAppearance {
        val prof = (profileState.value as? UiState.Success)?.data
        return if (prof != null) {
            CharacterAppearance(
                explorerName = prof.explorerName,
                skinToneIndex = prof.skinToneIndex,
                outfitIndex = OutfitStyle.safeValueOf(prof.outfitStyle).ordinal,
                hatIndex = HatStyle.safeValueOf(prof.hatStyle).ordinal,
                backpackIndex = prof.backpackColorIndex
            )
        } else CharacterAppearance()
    }

    fun navigateTo(route: ScreenRoute) {
        _currentRoute.value = route
        audioEngine.isPlayingGame = route is ScreenRoute.Playing
    }

    fun startLevel(levelNumber: Int, resetProgress: Boolean = false) {
        val levelDef = LevelCatalog.getLevel(levelNumber)
        val existingList = (progressState.value as? UiState.Success)?.data.orEmpty()
        val existing = existingList.firstOrNull { it.levelNumber == levelNumber }

        val collected = if (!resetProgress && existing != null && existing.status != LevelStatus.COMPLETED.name) {
            existing.collectedItemIds.toSet()
        } else emptySet()

        val discovered = if (!resetProgress && existing != null) {
            existing.discoveredLocations.toSet()
        } else emptySet()

        val spawnOverride = if (!resetProgress && existing != null && existing.status == LevelStatus.IN_PROGRESS.name) {
            Triple(
                existing.lastPlayerX.toFloat(),
                existing.lastPlayerY.toFloat().coerceAtLeast(0.5f),
                existing.lastPlayerZ.toFloat()
            )
        } else null

        val sim = GameSimulation(
            level = levelDef,
            initialCollectedIds = collected,
            initialDiscoveredZones = discovered,
            spawnOverride = spawnOverride,
            audioEvents = audioEngine
        )
        sim.weatherPreference = settings.value.weatherPreference
        lastSavedComplete = false
        _activeSimulation.value = sim
        _isPaused.value = false
        audioEngine.isPaused = false
        audioEngine.isPlayingGame = true
        _hudSnapshot.value = sim.snapshotHud()
        _currentRoute.value = ScreenRoute.Playing(levelNumber)

        startHudAndSaveLoops(sim)
    }

    private fun startHudAndSaveLoops(sim: GameSimulation) {
        hudTickerJob?.cancel()
        autoSaveJob?.cancel()

        hudTickerJob = viewModelScope.launch {
            while (isActive) {
                val snap = sim.snapshotHud()
                _hudSnapshot.value = snap
                audioEngine.isUnderwater = snap.isUnderwater
                if (snap.levelCompleted && !lastSavedComplete) {
                    lastSavedComplete = true
                    persistCurrentSimulation(markCompleted = true)
                }
                delay(50L)
            }
        }

        autoSaveJob = viewModelScope.launch {
            while (isActive) {
                delay(15000L)
                if (!_isPaused.value && _currentRoute.value is ScreenRoute.Playing) {
                    persistCurrentSimulation(markCompleted = false)
                }
            }
        }
    }

    fun setPaused(paused: Boolean) {
        _isPaused.value = paused
        audioEngine.isPaused = paused
        _activeSimulation.value?.setPaused(paused)
    }

    fun saveAndExitToMenu() {
        viewModelScope.launch {
            persistCurrentSimulation(markCompleted = false)
            stopGameplayLoop()
            _currentRoute.value = ScreenRoute.MainMenu
        }
    }

    fun finishLevelAndReturnToMissions() {
        viewModelScope.launch {
            persistCurrentSimulation(markCompleted = true)
            stopGameplayLoop()
            _currentRoute.value = ScreenRoute.Missions
        }
    }

    private fun stopGameplayLoop() {
        hudTickerJob?.cancel()
        autoSaveJob?.cancel()
        _activeSimulation.value = null
        _isPaused.value = false
        audioEngine.isPaused = false
        audioEngine.isPlayingGame = false
        audioEngine.isUnderwater = false
    }

    fun persistCurrentSimulation(markCompleted: Boolean) {
        val sim = _activeSimulation.value ?: return
        val snap = sim.snapshotHud()
        val existingList = (progressState.value as? UiState.Success)?.data.orEmpty()
        val prev = existingList.firstOrNull { it.levelNumber == snap.levelNumber }
        val completed = markCompleted || snap.levelCompleted || prev?.status == LevelStatus.COMPLETED.name

        val newStatus = if (completed) LevelStatus.COMPLETED.name else LevelStatus.IN_PROGRESS.name
        val bestTime = when {
            !snap.levelCompleted -> prev?.bestTimeSeconds ?: 0
            prev == null || prev.bestTimeSeconds == 0 -> snap.elapsedSeconds.coerceAtLeast(1)
            else -> minOf(prev.bestTimeSeconds, snap.elapsedSeconds.coerceAtLeast(1))
        }
        val stars = maxOf(prev?.stars ?: 0, snap.earnedStars)

        val progress = LevelProgress(
            userId = currentUserId,
            levelNumber = snap.levelNumber,
            levelTitle = snap.levelTitle,
            status = newStatus,
            treasuresCollected = maxOf(prev?.treasuresCollected ?: 0, snap.treasuresCollected),
            treasuresTotal = snap.treasuresTotal,
            explorersRescued = maxOf(prev?.explorersRescued ?: 0, snap.explorersRescued),
            explorersTotal = snap.explorersTotal,
            mapsFound = maxOf(prev?.mapsFound ?: 0, snap.mapsFound),
            mapsTotal = snap.mapsTotal,
            bestTimeSeconds = bestTime,
            stars = stars,
            lastPlayerX = snap.playerX.toDouble(),
            lastPlayerY = snap.playerY.toDouble(),
            lastPlayerZ = snap.playerZ.toDouble(),
            discoveredLocations = sim.getDiscoveredZones(),
            collectedItemIds = sim.getCollectedIds()
        )

        viewModelScope.launch {
            val res = gameRepository.saveLevelProgress(currentUserId, progress, existingList)
            _saveBanner.value = if (res.isSuccess) "Progress saved to cloud" else "Offline — cloud sync pending"
            delay(2500L)
            _saveBanner.value = null
        }
    }

    fun saveCharacter(
        explorerName: String,
        skinToneIndex: Int,
        outfitStyle: OutfitStyle,
        hatStyle: HatStyle,
        backpackColorIndex: Int,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            val res = gameRepository.saveCharacterCustomization(
                userId = currentUserId,
                explorerName = explorerName,
                skinToneIndex = skinToneIndex,
                outfitStyle = outfitStyle,
                hatStyle = hatStyle,
                backpackColorIndex = backpackColorIndex
            )
            _saveBanner.value = if (res.isSuccess) "Explorer saved!" else "Could not sync explorer"
            onComplete()
            delay(2500L)
            _saveBanner.value = null
        }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        viewModelScope.launch {
            settingsRepository.updateSettings(transform)
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
    }

    private companion object {
        const val TAG = "SeaShoreVM"
    }
}

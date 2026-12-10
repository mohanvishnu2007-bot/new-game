package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GameRepository
import com.example.data.OrientationMode
import com.example.data.SettingsRepository
import com.example.ui.AuthScreen
import com.example.ui.CharacterScreen
import com.example.ui.GamePlayScreen
import com.example.ui.MainMenuScreen
import com.example.ui.MissionSelectScreen
import com.example.ui.ScreenRoute
import com.example.ui.SeaShoreViewModel
import com.example.ui.SettingsScreen
import com.example.ui.UiState
import com.example.ui.theme.SeaShoreTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Default to landscape orientation as required, customizable in Settings
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        setContent {
            SeaShoreTheme {
                SeaShoreRoot(
                    onOrientationChanged = { mode ->
                        requestedOrientation = when (mode) {
                            OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                            OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SeaShoreRoot(
    onOrientationChanged: (OrientationMode) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            SeaShoreAuthenticatedApp(
                currentUserId = user.uid,
                displayName = user.displayName,
                onOrientationChanged = onOrientationChanged,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun SeaShoreAuthenticatedApp(
    currentUserId: String,
    displayName: String?,
    onOrientationChanged: (OrientationMode) -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val vm: SeaShoreViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val gameRepo = GameRepository(db)
                val settingsRepo = SettingsRepository(app)
                SeaShoreViewModel(gameRepo, settingsRepo, currentUserId, displayName)
            }
        }
    )

    val route by vm.currentRoute.collectAsStateWithLifecycle()
    val profileUi by vm.profileState.collectAsStateWithLifecycle()
    val progressUi by vm.progressState.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val activeSim by vm.activeSimulation.collectAsStateWithLifecycle()
    val hud by vm.hudSnapshot.collectAsStateWithLifecycle()
    val isPaused by vm.isPaused.collectAsStateWithLifecycle()
    val saveBanner by vm.saveBanner.collectAsStateWithLifecycle()

    LaunchedEffect(settings.orientationMode) {
        onOrientationChanged(settings.orientationMode)
    }

    val profile = (profileUi as? UiState.Success)?.data
    val progressList = (progressUi as? UiState.Success)?.data.orEmpty()

    when (route) {
        ScreenRoute.MainMenu -> {
            MainMenuScreen(
                profile = profile,
                levelProgress = progressList,
                onPlayClick = { levelNum -> vm.startLevel(levelNum, resetProgress = false) },
                onMissionsClick = { vm.navigateTo(ScreenRoute.Missions) },
                onCharacterClick = { vm.navigateTo(ScreenRoute.Character) },
                onSettingsClick = { vm.navigateTo(ScreenRoute.Settings) },
                onSignedOut = onSignedOut
            )
        }
        ScreenRoute.Missions -> {
            MissionSelectScreen(
                highestUnlockedLevel = profile?.highestUnlockedLevel ?: 1,
                progressList = progressList,
                onStartLevel = { levelNum, reset -> vm.startLevel(levelNum, resetProgress = reset) },
                onBack = { vm.navigateTo(ScreenRoute.MainMenu) }
            )
        }
        ScreenRoute.Character -> {
            CharacterScreen(
                profile = profile,
                onSave = { name, skin, outfit, hat, backpack ->
                    vm.saveCharacter(name, skin, outfit, hat, backpack) {
                        vm.navigateTo(ScreenRoute.MainMenu)
                    }
                },
                onBack = { vm.navigateTo(ScreenRoute.MainMenu) }
            )
        }
        ScreenRoute.Settings -> {
            SettingsScreen(
                settings = settings,
                onUpdateSettings = vm::updateSettings,
                onBack = { vm.navigateTo(ScreenRoute.MainMenu) }
            )
        }
        is ScreenRoute.Playing -> {
            val sim = activeSim
            if (sim != null) {
                GamePlayScreen(
                    simulation = sim,
                    hud = hud,
                    appearance = vm.currentAppearance(),
                    settings = settings,
                    isPaused = isPaused,
                    saveBanner = saveBanner,
                    onTogglePause = vm::setPaused,
                    onRestartLevel = { vm.startLevel(sim.level.levelNumber, resetProgress = true) },
                    onSaveAndQuit = vm::saveAndExitToMenu,
                    onNextLevel = { nextNum -> vm.startLevel(nextNum, resetProgress = false) }
                )
            }
        }
    }
}

package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.signOutUser
import com.example.data.LevelProgress
import com.example.data.LevelStatus
import com.example.data.PlayerProfile
import com.example.ui.theme.AbyssNavy
import com.example.ui.theme.CoastalCard
import com.example.ui.theme.EmeraldPalm
import com.example.ui.theme.LagoonTeal
import com.example.ui.theme.MistBlue
import com.example.ui.theme.SandIvory
import com.example.ui.theme.SeafoamMint
import com.example.ui.theme.SunlitGold

@Composable
fun MainMenuScreen(
    profile: PlayerProfile?,
    levelProgress: List<LevelProgress>,
    onPlayClick: (Int) -> Unit,
    onMissionsClick: () -> Unit,
    onCharacterClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val activeLevel = remember(levelProgress, profile) {
        val inProgress = levelProgress.firstOrNull { it.status == LevelStatus.IN_PROGRESS.name }
        inProgress?.levelNumber ?: (profile?.highestUnlockedLevel ?: 1).coerceIn(1, 5)
    }
    val hasInProgress = levelProgress.any { it.status == LevelStatus.IN_PROGRESS.name }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_seashore_hero_1796881598613),
            contentDescription = stringResource(R.string.cd_hero_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            AbyssNavy.copy(alpha = 0.88f),
                            AbyssNavy.copy(alpha = 0.52f),
                            AbyssNavy.copy(alpha = 0.78f)
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            val isLandscape = maxWidth > maxHeight
            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center
                    ) {
                        MenuLogoHeader()
                        Spacer(modifier = Modifier.height(16.dp))
                        ExplorerStatsCard(
                            profile = profile,
                            onSignOut = {
                                signOutUser(credentialManager, scope, onSignedOut)
                            }
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.9f)
                            .widthIn(max = 380.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MenuButtonsColumn(
                            activeLevel = activeLevel,
                            hasInProgress = hasInProgress,
                            onPlayClick = onPlayClick,
                            onMissionsClick = onMissionsClick,
                            onCharacterClick = onCharacterClick,
                            onSettingsClick = onSettingsClick
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    MenuLogoHeader()
                    ExplorerStatsCard(
                        profile = profile,
                        onSignOut = { signOutUser(credentialManager, scope, onSignedOut) }
                    )
                    Column(
                        modifier = Modifier.widthIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MenuButtonsColumn(
                            activeLevel = activeLevel,
                            hasInProgress = hasInProgress,
                            onPlayClick = onPlayClick,
                            onMissionsClick = onMissionsClick,
                            onCharacterClick = onCharacterClick,
                            onSettingsClick = onSettingsClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuLogoHeader() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(id = R.drawable.ic_seashore_icon_1796881597102),
            contentDescription = stringResource(R.string.cd_game_logo),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .border(2.5.dp, SunlitGold, CircleShape)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(
                text = stringResource(R.string.game_title),
                style = MaterialTheme.typography.displayLarge,
                color = SunlitGold
            )
            Text(
                text = stringResource(R.string.game_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = SeafoamMint
            )
        }
    }
}

@Composable
private fun ExplorerStatsCard(
    profile: PlayerProfile?,
    onSignOut: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CoastalCard.copy(alpha = 0.85f)),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LagoonTeal.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = profile?.explorerName ?: "Captain Kai",
                        style = MaterialTheme.typography.titleLarge,
                        color = SandIvory
                    )
                    Text(
                        text = "Island ${profile?.highestUnlockedLevel ?: 1} of 5 Unlocked",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistBlue
                    )
                }
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = stringResource(R.string.sign_out),
                        tint = MistBlue
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatChip(
                    icon = Icons.Filled.WorkspacePremium,
                    label = "Treasures",
                    value = "${profile?.totalTreasures ?: 0}",
                    tint = SunlitGold,
                    modifier = Modifier.weight(1f)
                )
                StatChip(
                    icon = Icons.Filled.Groups,
                    label = "Rescued",
                    value = "${profile?.explorersRescued ?: 0}",
                    tint = EmeraldPalm,
                    modifier = Modifier.weight(1f)
                )
                StatChip(
                    icon = Icons.Filled.Explore,
                    label = "Island",
                    value = "${profile?.highestUnlockedLevel ?: 1}/5",
                    tint = LagoonTeal,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StatChip(
    icon: ImageVector,
    label: String,
    value: String,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AbyssNavy.copy(alpha = 0.65f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(value, style = MaterialTheme.typography.labelLarge, color = SandIvory)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MistBlue)
        }
    }
}

@Composable
private fun MenuButtonsColumn(
    activeLevel: Int,
    hasInProgress: Boolean,
    onPlayClick: (Int) -> Unit,
    onMissionsClick: () -> Unit,
    onCharacterClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Button(
        onClick = { onPlayClick(activeLevel) },
        colors = ButtonDefaults.buttonColors(
            containerColor = SunlitGold,
            contentColor = AbyssNavy
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .testTag("play_button")
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (hasInProgress) "Continue Island $activeLevel" else stringResource(R.string.play_adventure),
            style = MaterialTheme.typography.titleMedium
        )
    }

    FilledTonalButton(
        onClick = onMissionsClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = CoastalCard.copy(alpha = 0.9f),
            contentColor = SandIvory
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("missions_button")
    ) {
        Icon(Icons.Filled.Map, contentDescription = null, tint = LagoonTeal)
        Spacer(modifier = Modifier.width(10.dp))
        Text(stringResource(R.string.missions_title), style = MaterialTheme.typography.labelLarge)
    }

    FilledTonalButton(
        onClick = onCharacterClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = CoastalCard.copy(alpha = 0.9f),
            contentColor = SandIvory
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("character_button")
    ) {
        Icon(Icons.Filled.Face, contentDescription = null, tint = SeafoamMint)
        Spacer(modifier = Modifier.width(10.dp))
        Text(stringResource(R.string.customize_explorer), style = MaterialTheme.typography.labelLarge)
    }

    OutlinedButton(
        onClick = onSettingsClick,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("settings_button")
    ) {
        Icon(Icons.Filled.Settings, contentDescription = null, tint = MistBlue)
        Spacer(modifier = Modifier.width(10.dp))
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.labelLarge, color = SandIvory)
    }
}

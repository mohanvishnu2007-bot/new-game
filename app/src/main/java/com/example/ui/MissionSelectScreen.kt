package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LevelProgress
import com.example.data.LevelStatus
import com.example.game.LevelCatalog
import com.example.game.LevelDefinition
import com.example.ui.theme.AbyssNavy
import com.example.ui.theme.CoastalCard
import com.example.ui.theme.DeepOcean
import com.example.ui.theme.EmeraldPalm
import com.example.ui.theme.LagoonTeal
import com.example.ui.theme.MistBlue
import com.example.ui.theme.OutlineOcean
import com.example.ui.theme.SandIvory
import com.example.ui.theme.SunlitGold

@Composable
fun MissionSelectScreen(
    highestUnlockedLevel: Int,
    progressList: List<LevelProgress>,
    onStartLevel: (Int, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val progressMap = progressList.associateBy { it.levelNumber }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(AbyssNavy, DeepOcean, AbyssNavy))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("missions_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_button),
                        tint = SandIvory
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = stringResource(R.string.missions_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = SunlitGold
                    )
                    Text(
                        text = "Complete islands to unlock uncharted waters",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistBlue
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(LevelCatalog.levels, key = { it.levelNumber }) { level ->
                    val prog = progressMap[level.levelNumber]
                    val unlocked = level.levelNumber <= highestUnlockedLevel || prog != null
                    LevelCard(
                        level = level,
                        progress = prog,
                        unlocked = unlocked,
                        onPlay = { reset -> onStartLevel(level.levelNumber, reset) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LevelCard(
    level: LevelDefinition,
    progress: LevelProgress?,
    unlocked: Boolean,
    onPlay: (Boolean) -> Unit
) {
    val isCompleted = progress?.status == LevelStatus.COMPLETED.name
    val isInProgress = progress?.status == LevelStatus.IN_PROGRESS.name
    val stars = progress?.stars ?: 0

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (unlocked) CoastalCard else DeepOcean.copy(alpha = 0.7f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (unlocked) 1f else 0.65f)
            .border(
                width = 1.dp,
                color = if (isCompleted) EmeraldPalm.copy(alpha = 0.6f) else OutlineOcean,
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "LEVEL ${level.levelNumber}",
                            style = MaterialTheme.typography.labelMedium,
                            color = LagoonTeal
                        )
                        if (isCompleted) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = "Completed",
                                tint = EmeraldPalm,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = level.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = SandIvory
                    )
                    Text(
                        text = level.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SunlitGold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    for (s in 1..3) {
                        Icon(
                            imageVector = if (s <= stars) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = null,
                            tint = if (s <= stars) SunlitGold else MistBlue.copy(alpha = 0.4f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = level.briefing,
                style = MaterialTheme.typography.bodyMedium,
                color = MistBlue
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ObjectiveBadge(
                        icon = Icons.Filled.WorkspacePremium,
                        text = "${progress?.treasuresCollected ?: 0}/${level.treasuresTotal}"
                    )
                    ObjectiveBadge(
                        icon = Icons.Filled.Groups,
                        text = "${progress?.explorersRescued ?: 0}/${level.explorersTotal}"
                    )
                    ObjectiveBadge(
                        icon = Icons.Filled.Map,
                        text = "${progress?.mapsFound ?: 0}/${level.mapsTotal}"
                    )
                }

                if (unlocked) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isInProgress) {
                            OutlinedButton(
                                onClick = { onPlay(true) },
                                modifier = Modifier.testTag("restart_level_${level.levelNumber}_button")
                            ) {
                                Text("Restart", color = MistBlue)
                            }
                        }
                        Button(
                            onClick = { onPlay(false) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SunlitGold,
                                contentColor = AbyssNavy
                            ),
                            modifier = Modifier.testTag("play_level_${level.levelNumber}_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isInProgress) "Resume" else if (isCompleted) "Replay" else "Explore")
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = MistBlue, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Locked", style = MaterialTheme.typography.labelLarge, color = MistBlue)
                    }
                }
            }
        }
    }
}

@Composable
private fun ObjectiveBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = LagoonTeal, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = SandIvory)
    }
}

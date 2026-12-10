package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameSettings
import com.example.data.GraphicsQuality
import com.example.data.OrientationMode
import com.example.data.WeatherPreference
import com.example.ui.theme.AbyssNavy
import com.example.ui.theme.CoastalCard
import com.example.ui.theme.DeepOcean
import com.example.ui.theme.MistBlue
import com.example.ui.theme.SandIvory
import com.example.ui.theme.SunlitGold

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: GameSettings,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AbyssNavy, DeepOcean)))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_button),
                        tint = SandIvory
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = SunlitGold
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SettingsSectionCard(title = "Audio & Ambience") {
                        SettingToggleRow(
                            label = "Adventure Music",
                            subtitle = "Tropical marimba score",
                            checked = settings.musicEnabled,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(musicEnabled = checked) }
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingToggleRow(
                            label = "Ocean, Birds & SFX",
                            subtitle = "Wave surf, underwater ambience & chimes",
                            checked = settings.sfxEnabled,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(sfxEnabled = checked) }
                            }
                        )
                    }

                    SettingsSectionCard(title = "3D Graphics & Sky") {
                        Text("Render Detail", style = MaterialTheme.typography.titleMedium, color = SandIvory)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GraphicsQuality.entries.forEach { quality ->
                                FilterChip(
                                    selected = settings.graphicsQuality == quality,
                                    onClick = { onUpdateSettings { it.copy(graphicsQuality = quality) } },
                                    label = { Text(quality.label) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Time & Tropical Weather", style = MaterialTheme.typography.titleMedium, color = SandIvory)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WeatherPreference.entries.forEach { weather ->
                                FilterChip(
                                    selected = settings.weatherPreference == weather,
                                    onClick = { onUpdateSettings { it.copy(weatherPreference = weather) } },
                                    label = { Text(weather.label) }
                                )
                            }
                        }
                    }

                    SettingsSectionCard(title = "Controls & Display") {
                        Text(
                            text = "Camera Touch Sensitivity (${String.format("%.1fx", settings.cameraSensitivity)})",
                            style = MaterialTheme.typography.titleMedium,
                            color = SandIvory
                        )
                        Slider(
                            value = settings.cameraSensitivity,
                            onValueChange = { v -> onUpdateSettings { it.copy(cameraSensitivity = v) } },
                            valueRange = 0.5f..2.0f
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Screen Orientation", style = MaterialTheme.typography.titleMedium, color = SandIvory)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OrientationMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.orientationMode == mode,
                                    onClick = { onUpdateSettings { it.copy(orientationMode = mode) } },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CoastalCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = SunlitGold)
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = SandIvory)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MistBlue)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

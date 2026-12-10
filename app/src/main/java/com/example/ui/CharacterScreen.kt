package com.example.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.HatStyle
import com.example.data.OutfitStyle
import com.example.data.PlayerProfile
import com.example.game.CharacterAppearance
import com.example.game.GameSimulation
import com.example.game.LevelCatalog
import com.example.render.SeaShoreRenderer
import com.example.ui.theme.AbyssNavy
import com.example.ui.theme.CoastalCard
import com.example.ui.theme.DeepOcean
import com.example.ui.theme.LagoonTeal
import com.example.ui.theme.MistBlue
import com.example.ui.theme.SandIvory
import com.example.ui.theme.SunlitGold

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterScreen(
    profile: PlayerProfile?,
    onSave: (
        explorerName: String,
        skinToneIndex: Int,
        outfitStyle: OutfitStyle,
        hatStyle: HatStyle,
        backpackColorIndex: Int
    ) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var explorerName by remember(profile?.explorerName) {
        mutableStateOf(profile?.explorerName ?: "Captain Kai")
    }
    var skinIdx by remember(profile?.skinToneIndex) {
        mutableIntStateOf(profile?.skinToneIndex ?: 2)
    }
    var outfit by remember(profile?.outfitStyle) {
        mutableStateOf(OutfitStyle.safeValueOf(profile?.outfitStyle))
    }
    var hat by remember(profile?.hatStyle) {
        mutableStateOf(HatStyle.safeValueOf(profile?.hatStyle))
    }
    var backpackIdx by remember(profile?.backpackColorIndex) {
        mutableIntStateOf(profile?.backpackColorIndex ?: 0)
    }

    val previewSim = remember { GameSimulation(LevelCatalog.getLevel(1)) }
    val previewRenderer = remember {
        SeaShoreRenderer(
            simulation = previewSim,
            appearance = CharacterAppearance(explorerName, skinIdx, outfit.ordinal, hat.ordinal, backpackIdx),
            terrainGridRes = 24,
            waterGridRes = 16,
            turntablePreview = true
        )
    }
    previewRenderer.appearance = CharacterAppearance(explorerName, skinIdx, outfit.ordinal, hat.ordinal, backpackIdx)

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("character_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_button),
                            tint = SandIvory
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.customize_explorer),
                        style = MaterialTheme.typography.headlineMedium,
                        color = SunlitGold
                    )
                }

                Button(
                    onClick = { onSave(explorerName, skinIdx, outfit, hat, backpackIdx) },
                    colors = ButtonDefaults.buttonColors(containerColor = SunlitGold, contentColor = AbyssNavy),
                    modifier = Modifier.testTag("save_character_button")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Explorer")
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                val isLandscape = maxWidth > maxHeight
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        PreviewStageCard(
                            renderer = previewRenderer,
                            explorerName = explorerName,
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxSize()
                        )
                        CustomizationControls(
                            explorerName = explorerName,
                            onNameChange = { explorerName = it.take(30) },
                            skinIdx = skinIdx,
                            onSkinChange = { skinIdx = it },
                            outfit = outfit,
                            onOutfitChange = { outfit = it },
                            hat = hat,
                            onHatChange = { hat = it },
                            backpackIdx = backpackIdx,
                            onBackpackChange = { backpackIdx = it },
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxSize()
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        PreviewStageCard(
                            renderer = previewRenderer,
                            explorerName = explorerName,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        )
                        CustomizationControls(
                            explorerName = explorerName,
                            onNameChange = { explorerName = it.take(30) },
                            skinIdx = skinIdx,
                            onSkinChange = { skinIdx = it },
                            outfit = outfit,
                            onOutfitChange = { outfit = it },
                            hat = hat,
                            onHatChange = { hat = it },
                            backpackIdx = backpackIdx,
                            onBackpackChange = { backpackIdx = it },
                            scrollable = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewStageCard(
    renderer: SeaShoreRenderer,
    explorerName: String,
    modifier: Modifier = Modifier
) {
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    DisposableEffect(Unit) {
        onDispose { glViewRef?.onPause() }
    }

    Card(
        modifier = modifier.border(1.dp, LagoonTeal.copy(alpha = 0.45f), RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CoastalCard)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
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
            Text(
                text = explorerName.ifBlank { "Captain Kai" },
                style = MaterialTheme.typography.titleLarge,
                color = SandIvory,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AbyssNavy.copy(alpha = 0.72f))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomizationControls(
    explorerName: String,
    onNameChange: (String) -> Unit,
    skinIdx: Int,
    onSkinChange: (Int) -> Unit,
    outfit: OutfitStyle,
    onOutfitChange: (OutfitStyle) -> Unit,
    hat: HatStyle,
    onHatChange: (HatStyle) -> Unit,
    backpackIdx: Int,
    onBackpackChange: (Int) -> Unit,
    scrollable: Boolean = true,
    modifier: Modifier = Modifier
) {
    val skinUiColors = listOf(
        Color(0xFFF5D1B8), Color(0xFFEABD94), Color(0xFFD69E75),
        Color(0xFFB07852), Color(0xFF825438), Color(0xFF5C3824)
    )
    val packUiColors = listOf(
        Color(0xFFDB8F33), Color(0xFFC73D3D), Color(0xFF2E8AB8),
        Color(0xFF47A35C), Color(0xFF75529E), Color(0xFF3D424D)
    )

    val colModifier = if (scrollable) {
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(CoastalCard.copy(alpha = 0.7f))
            .verticalScroll(rememberScrollState())
            .padding(18.dp)
    } else {
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(CoastalCard.copy(alpha = 0.7f))
            .padding(18.dp)
    }

    Column(
        modifier = colModifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OutlinedTextField(
            value = explorerName,
            onValueChange = onNameChange,
            label = { Text("Explorer Name") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("explorer_name_input")
        )

        Text("Skin Tone", style = MaterialTheme.typography.titleMedium, color = SandIvory)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            skinUiColors.forEachIndexed { index, color ->
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (skinIdx == index) 3.dp else 1.dp,
                            color = if (skinIdx == index) SunlitGold else MistBlue.copy(alpha = 0.4f),
                            shape = CircleShape
                        )
                        .clickable { onSkinChange(index) }
                )
            }
        }

        Text("Adventure Outfit", style = MaterialTheme.typography.titleMedium, color = SandIvory)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutfitStyle.entries.forEach { style ->
                FilterChip(
                    selected = outfit == style,
                    onClick = { onOutfitChange(style) },
                    label = { Text(style.label) }
                )
            }
        }

        Text("Headwear", style = MaterialTheme.typography.titleMedium, color = SandIvory)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HatStyle.entries.forEach { h ->
                FilterChip(
                    selected = hat == h,
                    onClick = { onHatChange(h) },
                    label = { Text(h.label) }
                )
            }
        }

        Text("Backpack Color", style = MaterialTheme.typography.titleMedium, color = SandIvory)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            packUiColors.forEachIndexed { index, color ->
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (backpackIdx == index) 3.dp else 1.dp,
                            color = if (backpackIdx == index) SunlitGold else MistBlue.copy(alpha = 0.4f),
                            shape = CircleShape
                        )
                        .clickable { onBackpackChange(index) }
                )
            }
        }
    }
}

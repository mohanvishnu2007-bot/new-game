package com.example.game

import kotlin.math.sqrt

enum class InteractableType(val actionLabel: String) {
    TREASURE_CHEST("Open Chest"),
    TREASURE_MAP("Take Map"),
    RARE_RELIC("Collect Relic"),
    STRANDED_EXPLORER("Rescue"),
    ISLAND_SHRINE("Activate Shrine"),
    OXYGEN_BUBBLE("Breathe")
}

data class IslandDef(
    val name: String,
    val centerX: Float,
    val centerZ: Float,
    val radius: Float,
    val maxHeight: Float,
    val peakOffsetX: Float = 0f,
    val peakOffsetZ: Float = 0f,
    val ridgeFrequency: Float = 0.08f
)

data class CaveDef(
    val name: String,
    val entranceX: Float,
    val entranceZ: Float,
    val dirX: Float,
    val dirZ: Float,
    val length: Float,
    val width: Float,
    val height: Float
)

data class WaterfallDef(
    val name: String,
    val topX: Float,
    val topY: Float,
    val topZ: Float,
    val bottomX: Float,
    val bottomZ: Float,
    val width: Float
)

data class CoralReefDef(
    val name: String,
    val centerX: Float,
    val centerZ: Float,
    val radius: Float,
    val depth: Float
)

data class WorldInteractable(
    val id: String,
    val type: InteractableType,
    val title: String,
    val x: Float,
    val z: Float,
    val underwaterDepthOffset: Float = 0f,
    val collected: Boolean = false
)

data class DiscoveryZone(
    val id: String,
    val name: String,
    val x: Float,
    val z: Float,
    val radius: Float
)

data class LevelDefinition(
    val levelNumber: Int,
    val title: String,
    val subtitle: String,
    val briefing: String,
    val worldBound: Float,
    val spawnX: Float,
    val spawnZ: Float,
    val defaultTimeOfDay: Float,
    val defaultStormy: Boolean,
    val islands: List<IslandDef>,
    val caves: List<CaveDef>,
    val waterfalls: List<WaterfallDef>,
    val reefs: List<CoralReefDef>,
    val interactables: List<WorldInteractable>,
    val zones: List<DiscoveryZone>
) {
    val treasuresTotal: Int get() = interactables.count { it.type == InteractableType.TREASURE_CHEST || it.type == InteractableType.RARE_RELIC }
    val explorersTotal: Int get() = interactables.count { it.type == InteractableType.STRANDED_EXPLORER }
    val mapsTotal: Int get() = interactables.count { it.type == InteractableType.TREASURE_MAP }
}

object LevelCatalog {
    val levels: List<LevelDefinition> = listOf(
        // LEVEL 1: Welcome to Sea Shore
        LevelDefinition(
            levelNumber = 1,
            title = "Welcome to Sea Shore",
            subtitle = "Coral Lagoon & Whispering Cave",
            briefing = "Explore the sunlit shoreline, climb the waterfall ridge, find the hidden treasure map inside Whispering Cave, and rescue stranded explorer Leo.",
            worldBound = 88f,
            spawnX = 0f,
            spawnZ = 22f,
            defaultTimeOfDay = 10.5f,
            defaultStormy = false,
            islands = listOf(
                IslandDef("Lagoon Haven", 0f, 0f, 38f, 16f, peakOffsetX = -4f, peakOffsetZ = -10f, ridgeFrequency = 0.09f),
                IslandDef("Sunlit Sandbar", 40f, 14f, 16f, 4.2f, ridgeFrequency = 0.06f)
            ),
            caves = listOf(
                CaveDef("Whispering Cave", entranceX = 16f, entranceZ = -8f, dirX = -0.8f, dirZ = -0.6f, length = 14f, width = 6.5f, height = 5.5f)
            ),
            waterfalls = listOf(
                WaterfallDef("Emerald Cascade", topX = -6f, topY = 12.5f, topZ = -7f, bottomX = -10f, bottomZ = 5f, width = 3.6f)
            ),
            reefs = listOf(
                CoralReefDef("Turquoise Coral Garden", 26f, 24f, 16f, -3.5f)
            ),
            interactables = listOf(
                WorldInteractable("l1_chest_1", InteractableType.TREASURE_CHEST, "Driftwood Chest", 14f, 16f),
                WorldInteractable("l1_chest_2", InteractableType.TREASURE_CHEST, "Waterfall Gold", -11f, 6f),
                WorldInteractable("l1_chest_3", InteractableType.TREASURE_CHEST, "Reef Sunken Chest", 27f, 23f, underwaterDepthOffset = 0.2f),
                WorldInteractable("l1_map_1", InteractableType.TREASURE_MAP, "Lagoon Chart", 10f, -12f),
                WorldInteractable("l1_explorer_1", InteractableType.STRANDED_EXPLORER, "Explorer Leo", 41f, 15f),
                WorldInteractable("l1_shrine_1", InteractableType.ISLAND_SHRINE, "Beacon of Dawn", -5f, -12f),
                WorldInteractable("l1_bubble_1", InteractableType.OXYGEN_BUBBLE, "Coral Air Vent", 24f, 20f)
            ),
            zones = listOf(
                DiscoveryZone("z1_beach", "Golden Beach", 0f, 22f, 12f),
                DiscoveryZone("z1_waterfall", "Emerald Cascade", -9f, 2f, 10f),
                DiscoveryZone("z1_cave", "Whispering Cave", 12f, -11f, 9f),
                DiscoveryZone("z1_reef", "Turquoise Coral Garden", 26f, 24f, 14f),
                DiscoveryZone("z1_sandbar", "Sunlit Sandbar", 40f, 14f, 13f)
            )
        ),

        // LEVEL 2: Mystery Island
        LevelDefinition(
            levelNumber = 2,
            title = "Mystery Island",
            subtitle = "Twin Peaks & Smuggler's Vault",
            briefing = "Scale the twin basalt ridges, brave the sea cavern at dusk, collect rare black pearls, and rescue Maya and Finn.",
            worldBound = 94f,
            spawnX = -18f,
            spawnZ = 18f,
            defaultTimeOfDay = 17.6f,
            defaultStormy = false,
            islands = listOf(
                IslandDef("Twin Peak Isle", 0f, -4f, 42f, 21f, peakOffsetX = 10f, peakOffsetZ = -12f, ridgeFrequency = 0.11f),
                IslandDef("Smuggler's Rock", -36f, -18f, 18f, 9f, ridgeFrequency = 0.08f)
            ),
            caves = listOf(
                CaveDef("Smuggler's Vault", entranceX = -14f, entranceZ = 6f, dirX = 0.7f, dirZ = -0.7f, length = 16f, width = 7f, height = 6f)
            ),
            waterfalls = listOf(
                WaterfallDef("Misty Falls", topX = 12f, topY = 16f, topZ = -10f, bottomX = 22f, bottomZ = 2f, width = 4f)
            ),
            reefs = listOf(
                CoralReefDef("Dusk Reef", -24f, -8f, 15f, -4.2f)
            ),
            interactables = listOf(
                WorldInteractable("l2_chest_1", InteractableType.TREASURE_CHEST, "Basalt Cove Chest", -18f, 22f),
                WorldInteractable("l2_chest_2", InteractableType.TREASURE_CHEST, "Vault Spoils", -6f, -2f),
                WorldInteractable("l2_chest_3", InteractableType.TREASURE_CHEST, "Peak Summit Chest", 11f, -12f),
                WorldInteractable("l2_relic_1", InteractableType.RARE_RELIC, "Midnight Pearl", -25f, -9f),
                WorldInteractable("l2_relic_2", InteractableType.RARE_RELIC, "Obsidian Compass", 23f, 3f),
                WorldInteractable("l2_map_1", InteractableType.TREASURE_MAP, "Smuggler's Chart", -36f, -17f),
                WorldInteractable("l2_explorer_1", InteractableType.STRANDED_EXPLORER, "Navigator Maya", -34f, -15f),
                WorldInteractable("l2_explorer_2", InteractableType.STRANDED_EXPLORER, "Diver Finn", 28f, -16f),
                WorldInteractable("l2_bubble_1", InteractableType.OXYGEN_BUBBLE, "Reef Vent", -22f, -6f)
            ),
            zones = listOf(
                DiscoveryZone("z2_landing", "Driftwood Landing", -18f, 18f, 11f),
                DiscoveryZone("z2_vault", "Smuggler's Vault", -8f, 0f, 10f),
                DiscoveryZone("z2_falls", "Misty Falls", 19f, -2f, 11f),
                DiscoveryZone("z2_rock", "Smuggler's Rock", -36f, -18f, 14f)
            )
        ),

        // LEVEL 3: Hidden Treasure
        LevelDefinition(
            levelNumber = 3,
            title = "Hidden Treasure",
            subtitle = "Crescent Atoll Archipelago",
            briefing = "Swim across turquoise channels between three atoll islands, gather two ancient chart halves, and unlock the Crescent Chests.",
            worldBound = 98f,
            spawnX = -38f,
            spawnZ = 18f,
            defaultTimeOfDay = 13.5f,
            defaultStormy = false,
            islands = listOf(
                IslandDef("West Atoll", -34f, 12f, 24f, 10f, ridgeFrequency = 0.08f),
                IslandDef("North Crown", 4f, -28f, 28f, 17f, peakOffsetX = 2f, peakOffsetZ = -4f, ridgeFrequency = 0.1f),
                IslandDef("East Sanctuary", 36f, 16f, 25f, 12f, ridgeFrequency = 0.09f)
            ),
            caves = listOf(
                CaveDef("Atoll Sea Arch", entranceX = 8f, entranceZ = -14f, dirX = -0.3f, dirZ = -0.95f, length = 14f, width = 6.5f, height = 5.5f)
            ),
            waterfalls = listOf(
                WaterfallDef("Crown Cascade", topX = 6f, topY = 13.5f, topZ = -30f, bottomX = 16f, bottomZ = -20f, width = 3.5f)
            ),
            reefs = listOf(
                CoralReefDef("Center Lagoon Reef", 0f, 8f, 20f, -4.5f)
            ),
            interactables = listOf(
                WorldInteractable("l3_chest_1", InteractableType.TREASURE_CHEST, "Atoll Cache", -32f, 6f),
                WorldInteractable("l3_chest_2", InteractableType.TREASURE_CHEST, "Lagoon Sunken Chest", 1f, 9f),
                WorldInteractable("l3_chest_3", InteractableType.TREASURE_CHEST, "Archway Gold", 5f, -22f),
                WorldInteractable("l3_chest_4", InteractableType.TREASURE_CHEST, "Sanctuary Vault", 38f, 14f),
                WorldInteractable("l3_relic_1", InteractableType.RARE_RELIC, "Golden Astrolabe", 16f, -19f),
                WorldInteractable("l3_map_1", InteractableType.TREASURE_MAP, "Northern Chart", -28f, 18f),
                WorldInteractable("l3_map_2", InteractableType.TREASURE_MAP, "Eastern Chart", 4f, -31f),
                WorldInteractable("l3_explorer_1", InteractableType.STRANDED_EXPLORER, "Scout Elena", 33f, 22f),
                WorldInteractable("l3_explorer_2", InteractableType.STRANDED_EXPLORER, "Scholar Milo", -38f, 2f),
                WorldInteractable("l3_shrine_1", InteractableType.ISLAND_SHRINE, "Sun Dial Totem", 36f, 10f),
                WorldInteractable("l3_bubble_1", InteractableType.OXYGEN_BUBBLE, "Lagoon Air Vent", 0f, 6f)
            ),
            zones = listOf(
                DiscoveryZone("z3_west", "West Atoll", -34f, 12f, 16f),
                DiscoveryZone("z3_lagoon", "Center Lagoon Reef", 0f, 8f, 16f),
                DiscoveryZone("z3_north", "North Crown", 4f, -28f, 18f),
                DiscoveryZone("z3_east", "East Sanctuary", 36f, 16f, 16f)
            )
        ),

        // LEVEL 4: Deep Ocean
        LevelDefinition(
            levelNumber = 4,
            title = "Deep Ocean",
            subtitle = "Sunken Galleon & Coral Abyss",
            briefing = "Dive beneath crystal waves to explore deep coral trenches! Use thermal air vents to replenish oxygen while recovering sunken relics.",
            worldBound = 96f,
            spawnX = -28f,
            spawnZ = 24f,
            defaultTimeOfDay = 15.0f,
            defaultStormy = false,
            islands = listOf(
                IslandDef("Lighthouse Crag", -28f, 22f, 18f, 11f, ridgeFrequency = 0.09f),
                IslandDef("Sea Stack", 34f, -22f, 17f, 13f, ridgeFrequency = 0.1f)
            ),
            caves = listOf(
                CaveDef("Sunken Grotto", entranceX = 30f, entranceZ = -14f, dirX = 0.2f, dirZ = -0.98f, length = 12f, width = 6f, height = 5.2f)
            ),
            waterfalls = emptyList(),
            reefs = listOf(
                CoralReefDef("Great Barrier Trench", 0f, 0f, 34f, -7.5f),
                CoralReefDef("Luminous Reef", 18f, 20f, 18f, -5.8f)
            ),
            interactables = listOf(
                WorldInteractable("l4_chest_1", InteractableType.TREASURE_CHEST, "Galleon Bow Chest", -6f, 6f),
                WorldInteractable("l4_chest_2", InteractableType.TREASURE_CHEST, "Trench Strongbox", 4f, -8f),
                WorldInteractable("l4_chest_3", InteractableType.TREASURE_CHEST, "Luminous Cache", 19f, 21f),
                WorldInteractable("l4_relic_1", InteractableType.RARE_RELIC, "Abyssal Nautilus", -12f, -12f),
                WorldInteractable("l4_relic_2", InteractableType.RARE_RELIC, "Sapphire Trident", 12f, -14f),
                WorldInteractable("l4_relic_3", InteractableType.RARE_RELIC, "Coral Crown", 33f, -24f),
                WorldInteractable("l4_map_1", InteractableType.TREASURE_MAP, "Wreckage Logbook", -26f, 18f),
                WorldInteractable("l4_map_2", InteractableType.TREASURE_MAP, "Abyssal Chart", 2f, 14f),
                WorldInteractable("l4_explorer_1", InteractableType.STRANDED_EXPLORER, "Diver Nora", 36f, -17f),
                WorldInteractable("l4_explorer_2", InteractableType.STRANDED_EXPLORER, "Captain Zane", -31f, 25f),
                WorldInteractable("l4_bubble_1", InteractableType.OXYGEN_BUBBLE, "Thermal Air Vent West", -8f, 2f),
                WorldInteractable("l4_bubble_2", InteractableType.OXYGEN_BUBBLE, "Thermal Air Vent East", 10f, -6f),
                WorldInteractable("l4_bubble_3", InteractableType.OXYGEN_BUBBLE, "Reef Bubble Stream", 16f, 18f)
            ),
            zones = listOf(
                DiscoveryZone("z4_crag", "Lighthouse Crag", -28f, 22f, 14f),
                DiscoveryZone("z4_trench", "Great Barrier Trench", 0f, 0f, 22f),
                DiscoveryZone("z4_luminous", "Luminous Reef", 18f, 20f, 14f),
                DiscoveryZone("z4_stack", "Sea Stack", 34f, -22f, 14f)
            )
        ),

        // LEVEL 5: Lost Paradise
        LevelDefinition(
            levelNumber = 5,
            title = "Lost Paradise",
            subtitle = "Emerald Citadel & Crystal Reef",
            briefing = "The ultimate expedition! Brave shifting tropical weather across the ancient paradise archipelago, climb Emerald Citadel, and rescue the full crew.",
            worldBound = 104f,
            spawnX = 0f,
            spawnZ = 20f,
            defaultTimeOfDay = 16.5f,
            defaultStormy = true,
            islands = listOf(
                IslandDef("Emerald Citadel", 0f, -8f, 44f, 26f, peakOffsetX = 0f, peakOffsetZ = -10f, ridgeFrequency = 0.11f),
                IslandDef("Palm Crescent", -42f, 20f, 20f, 8f, ridgeFrequency = 0.08f),
                IslandDef("Oracle Atoll", 42f, 18f, 21f, 10f, ridgeFrequency = 0.08f)
            ),
            caves = listOf(
                CaveDef("Crystal Sanctuary", entranceX = 16f, entranceZ = 6f, dirX = -0.8f, dirZ = -0.6f, length = 18f, width = 7.5f, height = 6.5f)
            ),
            waterfalls = listOf(
                WaterfallDef("Twin Paradise Falls", topX = -8f, topY = 21f, topZ = -12f, bottomX = -18f, bottomZ = 8f, width = 4.5f),
                WaterfallDef("Citadel Silver Drop", topX = 10f, topY = 18f, topZ = -16f, bottomX = 24f, bottomZ = -12f, width = 3.5f)
            ),
            reefs = listOf(
                CoralReefDef("Paradise Reef Temple", 0f, 28f, 22f, -5.5f)
            ),
            interactables = listOf(
                WorldInteractable("l5_chest_1", InteractableType.TREASURE_CHEST, "Shoreline Offering", -4f, 32f),
                WorldInteractable("l5_chest_2", InteractableType.TREASURE_CHEST, "Crystal Vault Chest", 6f, -3f),
                WorldInteractable("l5_chest_3", InteractableType.TREASURE_CHEST, "Reef Temple Chest", 2f, 28f),
                WorldInteractable("l5_chest_4", InteractableType.TREASURE_CHEST, "Citadel Summit Gold", 0f, -18f),
                WorldInteractable("l5_relic_1", InteractableType.RARE_RELIC, "Heart of the Sea", -43f, 21f),
                WorldInteractable("l5_relic_2", InteractableType.RARE_RELIC, "Sunburst Idol", 44f, 17f),
                WorldInteractable("l5_map_1", InteractableType.TREASURE_MAP, "Citadel Blueprint", -19f, 9f),
                WorldInteractable("l5_map_2", InteractableType.TREASURE_MAP, "Oracle Chart", 40f, 22f),
                WorldInteractable("l5_explorer_1", InteractableType.STRANDED_EXPLORER, "Captain Sora", -40f, 16f),
                WorldInteractable("l5_explorer_2", InteractableType.STRANDED_EXPLORER, "Botanist Ivy", 23f, -10f),
                WorldInteractable("l5_explorer_3", InteractableType.STRANDED_EXPLORER, "Historian Reed", 42f, 13f),
                WorldInteractable("l5_shrine_1", InteractableType.ISLAND_SHRINE, "Heart of Paradise", 0f, -14f),
                WorldInteractable("l5_bubble_1", InteractableType.OXYGEN_BUBBLE, "Temple Air Vent", 0f, 26f)
            ),
            zones = listOf(
                DiscoveryZone("z5_shore", "Paradise Landing", 0f, 20f, 14f),
                DiscoveryZone("z5_temple", "Paradise Reef Temple", 0f, 28f, 15f),
                DiscoveryZone("z5_crystal", "Crystal Sanctuary", 8f, 0f, 11f),
                DiscoveryZone("z5_citadel", "Emerald Citadel", 0f, -14f, 18f),
                DiscoveryZone("z5_crescent", "Palm Crescent", -42f, 20f, 15f),
                DiscoveryZone("z5_oracle", "Oracle Atoll", 42f, 18f, 15f)
            )
        )
    )

    fun getLevel(levelNumber: Int): LevelDefinition =
        levels.firstOrNull { it.levelNumber == levelNumber } ?: levels.first()
}

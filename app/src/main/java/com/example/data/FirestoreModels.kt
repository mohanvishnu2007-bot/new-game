package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class OutfitStyle(val label: String) {
    TROPICAL("Tropical Explorer"),
    MARINER("Deep Mariner"),
    CORAL_DIVER("Coral Diver"),
    SHADOW_SCOUT("Island Ranger");

    companion object {
        fun safeValueOf(raw: String?): OutfitStyle =
            entries.firstOrNull { it.name == raw } ?: TROPICAL
    }
}

enum class HatStyle(val label: String) {
    NONE("No Hat"),
    STRAW_HAT("Straw Sun Hat"),
    CAPTAIN_CAP("Captain Cap"),
    BANDANA("Explorer Bandana");

    companion object {
        fun safeValueOf(raw: String?): HatStyle =
            entries.firstOrNull { it.name == raw } ?: STRAW_HAT
    }
}

enum class LevelStatus {
    UNLOCKED,
    IN_PROGRESS,
    COMPLETED;

    companion object {
        fun safeValueOf(raw: String?): LevelStatus =
            entries.firstOrNull { it.name == raw } ?: UNLOCKED
    }
}

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Explorer",
    val explorerName: String = "Captain Kai",
    val skinToneIndex: Int = 2,
    val outfitStyle: String = OutfitStyle.TROPICAL.name,
    val hatStyle: String = HatStyle.STRAW_HAT.name,
    val backpackColorIndex: Int = 0,
    val totalTreasures: Int = 0,
    val highestUnlockedLevel: Int = 1,
    val explorersRescued: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName.take(60).ifBlank { "Explorer" },
        "explorerName" to explorerName.take(30).ifBlank { "Captain Kai" },
        "skinToneIndex" to skinToneIndex.coerceIn(0, 5),
        "outfitStyle" to OutfitStyle.safeValueOf(outfitStyle).name,
        "hatStyle" to HatStyle.safeValueOf(hatStyle).name,
        "backpackColorIndex" to backpackColorIndex.coerceIn(0, 5),
        "totalTreasures" to totalTreasures.coerceIn(0, 10000),
        "highestUnlockedLevel" to highestUnlockedLevel.coerceIn(1, 5),
        "explorersRescued" to explorersRescued.coerceIn(0, 1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class LevelProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val levelNumber: Int = 1,
    val levelTitle: String = "Welcome to Sea Shore",
    val status: String = LevelStatus.UNLOCKED.name,
    val treasuresCollected: Int = 0,
    val treasuresTotal: Int = 3,
    val explorersRescued: Int = 0,
    val explorersTotal: Int = 1,
    val mapsFound: Int = 0,
    val mapsTotal: Int = 1,
    val bestTimeSeconds: Int = 0,
    val stars: Int = 0,
    val lastPlayerX: Double = 0.0,
    val lastPlayerY: Double = 2.0,
    val lastPlayerZ: Double = 0.0,
    val discoveredLocations: List<String> = emptyList(),
    val collectedItemIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "levelNumber" to levelNumber.coerceIn(1, 5),
        "levelTitle" to levelTitle.take(60).ifBlank { "Island $levelNumber" },
        "status" to LevelStatus.safeValueOf(status).name,
        "treasuresCollected" to treasuresCollected.coerceIn(0, 100),
        "treasuresTotal" to treasuresTotal.coerceIn(1, 100),
        "explorersRescued" to explorersRescued.coerceIn(0, 20),
        "explorersTotal" to explorersTotal.coerceIn(0, 20),
        "mapsFound" to mapsFound.coerceIn(0, 10),
        "mapsTotal" to mapsTotal.coerceIn(0, 10),
        "bestTimeSeconds" to bestTimeSeconds.coerceIn(0, 999999),
        "stars" to stars.coerceIn(0, 3),
        "lastPlayerX" to lastPlayerX.coerceIn(-2000.0, 2000.0),
        "lastPlayerY" to lastPlayerY.coerceIn(-500.0, 500.0),
        "lastPlayerZ" to lastPlayerZ.coerceIn(-2000.0, 2000.0),
        "discoveredLocations" to discoveredLocations.take(30),
        "collectedItemIds" to collectedItemIds.take(60),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "levelTitle" to levelTitle.take(60).ifBlank { "Island $levelNumber" },
        "status" to LevelStatus.safeValueOf(status).name,
        "treasuresCollected" to treasuresCollected.coerceIn(0, 100),
        "treasuresTotal" to treasuresTotal.coerceIn(1, 100),
        "explorersRescued" to explorersRescued.coerceIn(0, 20),
        "explorersTotal" to explorersTotal.coerceIn(0, 20),
        "mapsFound" to mapsFound.coerceIn(0, 10),
        "mapsTotal" to mapsTotal.coerceIn(0, 10),
        "bestTimeSeconds" to bestTimeSeconds.coerceIn(0, 999999),
        "stars" to stars.coerceIn(0, 3),
        "lastPlayerX" to lastPlayerX.coerceIn(-2000.0, 2000.0),
        "lastPlayerY" to lastPlayerY.coerceIn(-500.0, 500.0),
        "lastPlayerZ" to lastPlayerZ.coerceIn(-2000.0, 2000.0),
        "discoveredLocations" to discoveredLocations.take(30),
        "collectedItemIds" to collectedItemIds.take(60),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

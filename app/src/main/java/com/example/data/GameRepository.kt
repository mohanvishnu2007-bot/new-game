package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

class GameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProfile(userId: String): Flow<PlayerProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PlayerProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeLevelProgress(userId: String): Flow<List<LevelProgress>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/level_progress"
        emitAll(
            db.collection("users").document(uid).collection("level_progress")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LevelProgress::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.levelNumber }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(userId: String, displayName: String?): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = (displayName ?: "Explorer").trim().take(60).ifBlank { "Explorer" }
                val profile = PlayerProfile(
                    userId = uid,
                    displayName = safeName,
                    explorerName = safeName.take(24)
                )
                docRef.set(profile.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCharacterCustomization(
        userId: String,
        explorerName: String,
        skinToneIndex: Int,
        outfitStyle: OutfitStyle,
        hatStyle: HatStyle,
        backpackColorIndex: Int
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val cleanName = explorerName.trim().take(30).ifBlank { "Captain Kai" }
            val docRef = db.collection("users").document(uid)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    val profile = PlayerProfile(
                        userId = uid,
                        displayName = auth.currentUser?.displayName ?: "Explorer",
                        explorerName = cleanName,
                        skinToneIndex = skinToneIndex.coerceIn(0, 5),
                        outfitStyle = outfitStyle.name,
                        hatStyle = hatStyle.name,
                        backpackColorIndex = backpackColorIndex.coerceIn(0, 5)
                    )
                    tx.set(docRef, profile.toCreateMap())
                } else {
                    tx.update(
                        docRef,
                        mapOf(
                            "explorerName" to cleanName,
                            "skinToneIndex" to skinToneIndex.coerceIn(0, 5),
                            "outfitStyle" to outfitStyle.name,
                            "hatStyle" to hatStyle.name,
                            "backpackColorIndex" to backpackColorIndex.coerceIn(0, 5),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveLevelProgress(
        userId: String,
        progress: LevelProgress,
        allExistingProgress: List<LevelProgress>
    ): Result<Unit> {
        val levelDocId = "level_${progress.levelNumber.coerceIn(1, 5)}"
        val path = "users/$userId/level_progress/$levelDocId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val levelRef = db.collection("users").document(uid)
                .collection("level_progress").document(levelDocId)
            val profileRef = db.collection("users").document(uid)

            val mergedByLevel = allExistingProgress.associateBy { it.levelNumber }.toMutableMap()
            mergedByLevel[progress.levelNumber] = progress
            val totalTreasures = mergedByLevel.values.sumOf { it.treasuresCollected }.coerceIn(0, 10000)
            val totalRescued = mergedByLevel.values.sumOf { it.explorersRescued }.coerceIn(0, 1000)
            val completedMax = mergedByLevel.values
                .filter { it.status == LevelStatus.COMPLETED.name }
                .maxOfOrNull { it.levelNumber } ?: 0
            val highestUnlocked = (completedMax + 1).coerceIn(1, 5)

            db.runTransaction { tx ->
                val levelSnap = tx.get(levelRef)
                val profileSnap = tx.get(profileRef)

                val normalized = progress.copy(userId = uid)
                if (!levelSnap.exists()) {
                    tx.set(levelRef, normalized.toCreateMap())
                } else {
                    tx.update(levelRef, normalized.toUpdateMap())
                }

                if (!profileSnap.exists()) {
                    val newProfile = PlayerProfile(
                        userId = uid,
                        displayName = auth.currentUser?.displayName ?: "Explorer",
                        totalTreasures = totalTreasures,
                        highestUnlockedLevel = highestUnlocked,
                        explorersRescued = totalRescued
                    )
                    tx.set(profileRef, newProfile.toCreateMap())
                } else {
                    val prevUnlocked = (profileSnap.getLong("highestUnlockedLevel") ?: 1L).toInt()
                    tx.update(
                        profileRef,
                        mapOf(
                            "totalTreasures" to totalTreasures,
                            "highestUnlockedLevel" to maxOf(prevUnlocked, highestUnlocked).coerceIn(1, 5),
                            "explorersRescued" to totalRescued,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}

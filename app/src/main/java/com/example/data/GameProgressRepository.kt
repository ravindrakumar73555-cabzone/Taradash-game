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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GameProgressRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeProfile(userId: String): Flow<PlayerProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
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
                    val logErr = firestoreError ?: (error as? Exception)
                    if (logErr != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(logErr, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeLevelProgress(userId: String): Flow<List<LevelProgress>> = flow {
        val path = "users/$userId/levelProgress"
        emitAll(
            db.collection("users").document(userId).collection("levelProgress")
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
                    val logErr = firestoreError ?: (error as? Exception)
                    if (logErr != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(logErr, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(defaultDisplayName: String): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = defaultDisplayName.trim().ifBlank { "SparkHero" }.take(40)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "totalScore" to 0L,
                    "totalStars" to 0L,
                    "highestUnlockedLevel" to 1L,
                    "musicEnabled" to true,
                    "sfxEnabled" to true,
                    "showDpad" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        musicEnabled: Boolean,
        sfxEnabled: Boolean,
        showDpad: Boolean
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "musicEnabled" to musicEnabled,
                    "sfxEnabled" to sfxEnabled,
                    "showDpad" to showDpad,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(newName: String): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val clean = newName.trim()
            require(clean.length in 1..40) { "Name must be 1 to 40 characters" }
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordLevelCompletion(
        levelNumber: Int,
        starsEarned: Int,
        score: Int,
        moves: Int,
        elapsedMs: Long,
        existingProgressMap: Map<Int, LevelProgress>,
        currentHighestUnlocked: Int
    ): Result<Unit> {
        var path = "users/unknown/levelProgress/level_$levelNumber"
        return try {
            val uid = requireUserId()
            require(levelNumber in 1..15) { "Level number out of range" }
            val clampedStars = starsEarned.coerceIn(1, 3).toLong()
            val clampedScore = score.coerceIn(0, 100000).toLong()
            val clampedMoves = moves.coerceIn(1, 9999).toLong()
            val clampedTime = elapsedMs.coerceIn(100L, 3600000L)

            val docId = "level_$levelNumber"
            val levelRef = db.collection("users").document(uid)
                .collection("levelProgress").document(docId)
            path = levelRef.path

            val prev = existingProgressMap[levelNumber]
            val bestStars = maxOf(prev?.stars ?: 0L, clampedStars)
            val bestScore = maxOf(prev?.bestScore ?: 0L, clampedScore)
            val bestMoves = if (prev != null && prev.completed) minOf(prev.bestMoves, clampedMoves) else clampedMoves
            val bestTime = if (prev != null && prev.completed) minOf(prev.bestTimeMs, clampedTime) else clampedTime

            if (prev == null) {
                levelRef.set(
                    mapOf(
                        "levelNumber" to levelNumber.toLong(),
                        "stars" to bestStars,
                        "bestScore" to bestScore,
                        "bestMoves" to bestMoves,
                        "bestTimeMs" to bestTime,
                        "completed" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                levelRef.update(
                    mapOf(
                        "stars" to bestStars,
                        "bestScore" to bestScore,
                        "bestMoves" to bestMoves,
                        "bestTimeMs" to bestTime,
                        "completed" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Recompute aggregates across all levels and update player profile
            val updatedMap = existingProgressMap.toMutableMap()
            updatedMap[levelNumber] = LevelProgress(
                levelNumber = levelNumber.toLong(),
                stars = bestStars,
                bestScore = bestScore,
                bestMoves = bestMoves,
                bestTimeMs = bestTime,
                completed = true
            )
            val newTotalScore = updatedMap.values.sumOf { it.bestScore }.coerceIn(0L, 10000000L)
            val newTotalStars = updatedMap.values.sumOf { it.stars }.coerceIn(0L, 45L)
            val nextUnlocked = maxOf(currentHighestUnlocked, (levelNumber + 1).coerceAtMost(15)).toLong()

            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "totalScore" to newTotalScore,
                    "totalStars" to newTotalStars,
                    "highestUnlockedLevel" to nextUnlocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}

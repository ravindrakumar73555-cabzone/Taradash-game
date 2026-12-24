package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "SparkHero",
    val totalScore: Long = 0L,
    val totalStars: Long = 0L,
    val highestUnlockedLevel: Long = 1L,
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val showDpad: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LevelProgress(
    @DocumentId val id: String = "",
    val levelNumber: Long = 1L,
    val stars: Long = 1L,
    val bestScore: Long = 0L,
    val bestMoves: Long = 999L,
    val bestTimeMs: Long = 999000L,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

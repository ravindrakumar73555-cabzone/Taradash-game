package com.example.data

import android.content.Context
import androidx.core.content.edit

/**
 * Device-local SharedPreferences store used exclusively in Offline Play mode
 * (never touches Firebase Firestore or Firebase Auth).
 */
class LocalProgressStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadProfile(): PlayerProfile {
        val all = loadAllLevelProgress()
        val totalStars = all.values.sumOf { it.stars }
        val totalScore = all.values.sumOf { it.bestScore }
        return PlayerProfile(
            userId = "local",
            displayName = prefs.getString(KEY_NAME, "TaraHero") ?: "TaraHero",
            totalScore = totalScore,
            totalStars = totalStars,
            highestUnlockedLevel = prefs.getInt(KEY_HIGHEST_LEVEL, 1).coerceIn(1, 15).toLong(),
            musicEnabled = prefs.getBoolean(KEY_MUSIC, true),
            sfxEnabled = prefs.getBoolean(KEY_SFX, true),
            showDpad = prefs.getBoolean(KEY_DPAD, true)
        )
    }

    fun loadAllLevelProgress(): Map<Int, LevelProgress> {
        val result = mutableMapOf<Int, LevelProgress>()
        for (levelNum in 1..15) {
            if (prefs.getBoolean(levelKey(levelNum, "done"), false)) {
                result[levelNum] = LevelProgress(
                    id = "level_$levelNum",
                    levelNumber = levelNum.toLong(),
                    stars = prefs.getInt(levelKey(levelNum, "stars"), 1).coerceIn(1, 3).toLong(),
                    bestScore = prefs.getLong(levelKey(levelNum, "score"), 0L),
                    bestMoves = prefs.getInt(levelKey(levelNum, "moves"), 999).toLong(),
                    bestTimeMs = prefs.getLong(levelKey(levelNum, "time"), 999000L),
                    completed = true
                )
            }
        }
        return result
    }

    fun savePreferences(music: Boolean, sfx: Boolean, dpad: Boolean) {
        prefs.edit {
            putBoolean(KEY_MUSIC, music)
            putBoolean(KEY_SFX, sfx)
            putBoolean(KEY_DPAD, dpad)
        }
    }

    fun saveDisplayName(name: String) {
        val clean = name.trim().ifBlank { "TaraHero" }.take(40)
        prefs.edit { putString(KEY_NAME, clean) }
    }

    fun recordLevelWin(
        levelNumber: Int,
        starsEarned: Int,
        score: Int,
        moves: Int,
        elapsedMs: Long
    ) {
        val prevDone = prefs.getBoolean(levelKey(levelNumber, "done"), false)
        val prevStars = prefs.getInt(levelKey(levelNumber, "stars"), 0)
        val prevScore = prefs.getLong(levelKey(levelNumber, "score"), 0L)
        val prevMoves = prefs.getInt(levelKey(levelNumber, "moves"), Int.MAX_VALUE)
        val prevTime = prefs.getLong(levelKey(levelNumber, "time"), Long.MAX_VALUE)
        val prevHighest = prefs.getInt(KEY_HIGHEST_LEVEL, 1)

        prefs.edit {
            putBoolean(levelKey(levelNumber, "done"), true)
            putInt(levelKey(levelNumber, "stars"), maxOf(prevStars, starsEarned.coerceIn(1, 3)))
            putLong(levelKey(levelNumber, "score"), maxOf(prevScore, score.toLong().coerceAtLeast(0L)))
            putInt(levelKey(levelNumber, "moves"), if (prevDone) minOf(prevMoves, moves) else moves)
            putLong(levelKey(levelNumber, "time"), if (prevDone) minOf(prevTime, elapsedMs) else elapsedMs)
            putInt(KEY_HIGHEST_LEVEL, maxOf(prevHighest, (levelNumber + 1).coerceAtMost(15)))
        }
    }

    private fun levelKey(levelNum: Int, field: String): String = "lvl_${levelNum}_$field"

    private companion object {
        const val PREFS_NAME = "taradash_local_progress"
        const val KEY_NAME = "display_name"
        const val KEY_HIGHEST_LEVEL = "highest_unlocked_level"
        const val KEY_MUSIC = "music_enabled"
        const val KEY_SFX = "sfx_enabled"
        const val KEY_DPAD = "show_dpad"
    }
}

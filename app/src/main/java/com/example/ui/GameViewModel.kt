package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameProgressRepository
import com.example.data.LevelProgress
import com.example.data.PlayerProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class GameViewModel(
    private val repository: GameProgressRepository,
    private val currentUserId: String,
    defaultDisplayName: String
) : ViewModel() {

    val profileState: StateFlow<UiState<PlayerProfile?>> = repository.observeProfile(currentUserId)
        .map<PlayerProfile?, UiState<PlayerProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Profile observe error", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load player profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val levelsState: StateFlow<UiState<Map<Int, LevelProgress>>> = repository.observeLevelProgress(currentUserId)
        .map<List<LevelProgress>, UiState<Map<Int, LevelProgress>>> { list ->
            UiState.Success(list.associateBy { it.levelNumber.toInt() })
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Levels observe error", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load level progress"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _transientError = MutableStateFlow<String?>(null)
    val transientError: StateFlow<String?> = _transientError.asStateFlow()

    init {
        ensureProfile(defaultDisplayName)
    }

    fun ensureProfile(defaultDisplayName: String) {
        viewModelScope.launch {
            val result = repository.ensureProfileExists(defaultDisplayName)
            result.onFailure {
                _transientError.value = it.localizedMessage ?: "Could not initialize player profile"
            }
        }
    }

    fun updatePreferences(musicEnabled: Boolean, sfxEnabled: Boolean, showDpad: Boolean) {
        viewModelScope.launch {
            val result = repository.updatePreferences(musicEnabled, sfxEnabled, showDpad)
            result.onFailure {
                _transientError.value = "Could not save settings right now."
            }
        }
    }

    fun updateDisplayName(newName: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.updateDisplayName(newName)
            result.onSuccess { onSuccess() }
            result.onFailure {
                _transientError.value = it.localizedMessage ?: "Could not update player name."
            }
        }
    }

    fun recordLevelWin(
        levelNumber: Int,
        starsEarned: Int,
        score: Int,
        moves: Int,
        elapsedMs: Long
    ) {
        val currentMap = (levelsState.value as? UiState.Success)?.data.orEmpty()
        val highest = (profileState.value as? UiState.Success)?.data?.highestUnlockedLevel?.toInt() ?: 1
        viewModelScope.launch {
            val result = repository.recordLevelCompletion(
                levelNumber = levelNumber,
                starsEarned = starsEarned,
                score = score,
                moves = moves,
                elapsedMs = elapsedMs,
                existingProgressMap = currentMap,
                currentHighestUnlocked = highest
            )
            result.onFailure {
                _transientError.value = "Could not sync progress right now."
            }
        }
    }

    fun clearError() {
        _transientError.value = null
    }

    private companion object {
        const val TAG = "GameViewModel"
    }
}

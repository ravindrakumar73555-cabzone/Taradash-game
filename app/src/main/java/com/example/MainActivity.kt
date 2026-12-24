package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.audio.MusicTrack
import com.example.audio.SfxType
import com.example.audio.SoundEngine
import com.example.auth.performSignOut
import com.example.data.GameProgressRepository
import com.example.data.LevelProgress
import com.example.data.LocalProgressStore
import com.example.data.PlayerProfile
import com.example.ui.GameViewModel
import com.example.ui.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GameScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LevelSelectScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.AquaMint
import com.example.ui.theme.MidnightPlum
import com.example.ui.theme.MintCream
import com.example.ui.theme.SparkQuestTheme
import com.example.ui.theme.StarlightIndigo
import com.example.ui.theme.SunGold
import com.example.ui.theme.TwilightCard
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private object Routes {
    const val HOME = "home"
    const val LEVELS = "levels"
    const val PROFILE = "profile"
    const val GAME = "game/{levelNumber}"
    fun game(levelNumber: Int) = "game/$levelNumber"
}

class MainActivity : ComponentActivity() {
    private val soundEngine = SoundEngine()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SparkQuestTheme {
                AppRoot(soundEngine = soundEngine)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        soundEngine.setForeground(true)
    }

    override fun onPause() {
        super.onPause()
        soundEngine.setForeground(false)
    }

    override fun onDestroy() {
        super.onDestroy()
        soundEngine.release()
    }
}

@Composable
private fun AppRoot(soundEngine: SoundEngine) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var offlineMode by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) offlineMode = false
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                SparkQuestShell(
                    currentUserId = user.uid,
                    defaultDisplayName = user.displayName ?: "TaraHero",
                    soundEngine = soundEngine
                )
            }
        }
        offlineMode -> {
            OfflineTaraDashShell(
                soundEngine = soundEngine,
                onExitOffline = { offlineMode = false }
            )
        }
        else -> {
            LaunchedEffect(Unit) {
                soundEngine.setTrack(MusicTrack.MENU)
                soundEngine.startMusic()
            }
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onPlayOffline = {
                    soundEngine.playSfx(SfxType.POP)
                    offlineMode = true
                }
            )
        }
    }
}

@Composable
private fun OfflineTaraDashShell(
    soundEngine: SoundEngine,
    onExitOffline: () -> Unit
) {
    val context = LocalContext.current
    val store = remember(context) { LocalProgressStore(context) }
    var profile by remember { mutableStateOf(store.loadProfile()) }
    var levelProgress by remember { mutableStateOf(store.loadAllLevelProgress()) }

    TaraDashScaffold(
        profile = profile,
        levelProgress = levelProgress,
        isLoading = false,
        transientError = null,
        onClearError = {},
        soundEngine = soundEngine,
        onUpdatePreferences = { m, s, d ->
            store.savePreferences(m, s, d)
            profile = store.loadProfile()
        },
        onUpdateName = { newName ->
            store.saveDisplayName(newName)
            profile = store.loadProfile()
        },
        onRecordLevelWin = { num, stars, score, moves, elapsedMs ->
            store.recordLevelWin(num, stars, score, moves, elapsedMs)
            levelProgress = store.loadAllLevelProgress()
            profile = store.loadProfile()
        },
        onSignOut = onExitOffline
    )
}

@Composable
private fun SparkQuestShell(
    currentUserId: String,
    defaultDisplayName: String,
    soundEngine: SoundEngine
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: GameViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                GameViewModel(
                    repository = GameProgressRepository(db),
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName
                )
            }
        }
    )

    val profileUiState by vm.profileState.collectAsStateWithLifecycle()
    val levelsUiState by vm.levelsState.collectAsStateWithLifecycle()
    val transientError by vm.transientError.collectAsStateWithLifecycle()

    val profile = (profileUiState as? UiState.Success)?.data
    val levelProgress = (levelsUiState as? UiState.Success)?.data.orEmpty()
    val isLoading = profileUiState is UiState.Loading && levelsUiState is UiState.Loading

    TaraDashScaffold(
        profile = profile,
        levelProgress = levelProgress,
        isLoading = isLoading,
        transientError = transientError,
        onClearError = { vm.clearError() },
        soundEngine = soundEngine,
        onUpdatePreferences = { m, s, d -> vm.updatePreferences(m, s, d) },
        onUpdateName = { newName -> vm.updateDisplayName(newName) },
        onRecordLevelWin = { num, stars, score, moves, elapsedMs ->
            vm.recordLevelWin(num, stars, score, moves, elapsedMs)
        },
        onSignOut = { performSignOut(credentialManager, scope) }
    )
}

@Composable
private fun TaraDashScaffold(
    profile: PlayerProfile?,
    levelProgress: Map<Int, LevelProgress>,
    isLoading: Boolean,
    transientError: String?,
    onClearError: () -> Unit,
    soundEngine: SoundEngine,
    onUpdatePreferences: (music: Boolean, sfx: Boolean, dpad: Boolean) -> Unit,
    onUpdateName: (String) -> Unit,
    onRecordLevelWin: (Int, Int, Int, Int, Long) -> Unit,
    onSignOut: () -> Unit
) {
    val highestUnlocked = (profile?.highestUnlockedLevel?.toInt() ?: 1).coerceIn(1, 15)
    val musicOn = profile?.musicEnabled ?: true
    val sfxOn = profile?.sfxEnabled ?: true
    val showDpad = profile?.showDpad ?: true

    LaunchedEffect(musicOn, sfxOn) {
        soundEngine.setPreferences(music = musicOn, sfx = sfxOn)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(transientError) {
        transientError?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearError()
        }
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val isInGame = currentRoute?.startsWith("game/") == true

    LaunchedEffect(isInGame) {
        if (!isInGame) {
            soundEngine.setTrack(MusicTrack.MENU)
        }
    }

    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MidnightPlum),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = SunGold)
                Text(
                    text = stringResource(R.string.loading_cloud),
                    style = MaterialTheme.typography.titleMedium,
                    color = MintCream
                )
            }
        }
        return
    }

    Scaffold(
        containerColor = MidnightPlum,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!isInGame) {
                NavigationBar(
                    containerColor = TwilightCard,
                    contentColor = MintCream,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    NavigationBarItem(
                        selected = currentRoute == Routes.HOME,
                        onClick = {
                            soundEngine.playSfx(SfxType.POP)
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.HOME) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_play)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = StarlightIndigo,
                            selectedTextColor = SunGold,
                            indicatorColor = SunGold,
                            unselectedIconColor = MintCream.copy(0.65f),
                            unselectedTextColor = MintCream.copy(0.65f)
                        ),
                        modifier = Modifier.testTag("nav_play")
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.LEVELS,
                        onClick = {
                            soundEngine.playSfx(SfxType.POP)
                            navController.navigate(Routes.LEVELS) {
                                popUpTo(Routes.HOME) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.GridView, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_levels)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = StarlightIndigo,
                            selectedTextColor = AquaMint,
                            indicatorColor = AquaMint,
                            unselectedIconColor = MintCream.copy(0.65f),
                            unselectedTextColor = MintCream.copy(0.65f)
                        ),
                        modifier = Modifier.testTag("nav_levels")
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.PROFILE,
                        onClick = {
                            soundEngine.playSfx(SfxType.POP)
                            navController.navigate(Routes.PROFILE) {
                                popUpTo(Routes.HOME) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_trophies)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = StarlightIndigo,
                            selectedTextColor = SunGold,
                            indicatorColor = SunGold,
                            unselectedIconColor = MintCream.copy(0.65f),
                            unselectedTextColor = MintCream.copy(0.65f)
                        ),
                        modifier = Modifier.testTag("nav_trophies")
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = if (isInGame) Modifier.fillMaxSize() else Modifier.padding(innerPadding)
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    profile = profile,
                    levelProgress = levelProgress,
                    onPlayLevel = { num ->
                        soundEngine.playSfx(SfxType.POP)
                        navController.navigate(Routes.game(num))
                    },
                    onOpenLevels = {
                        soundEngine.playSfx(SfxType.POP)
                        navController.navigate(Routes.LEVELS) { launchSingleTop = true }
                    },
                    onToggleMusic = {
                        onUpdatePreferences(!musicOn, sfxOn, showDpad)
                    },
                    onToggleSfx = {
                        onUpdatePreferences(musicOn, !sfxOn, showDpad)
                    }
                )
            }

            composable(Routes.LEVELS) {
                LevelSelectScreen(
                    highestUnlockedLevel = highestUnlocked,
                    levelProgress = levelProgress,
                    onSelectLevel = { num ->
                        soundEngine.playSfx(SfxType.POP)
                        navController.navigate(Routes.game(num))
                    }
                )
            }

            composable(Routes.PROFILE) {
                ProfileScreen(
                    profile = profile,
                    levelProgress = levelProgress,
                    onUpdatePreferences = onUpdatePreferences,
                    onUpdateName = onUpdateName,
                    onSignOut = onSignOut
                )
            }

            composable(
                route = Routes.GAME,
                arguments = listOf(navArgument("levelNumber") { type = NavType.IntType })
            ) { entry ->
                val lvlNum = entry.arguments?.getInt("levelNumber") ?: 1
                GameScreen(
                    levelNumber = lvlNum,
                    showDpad = showDpad,
                    musicEnabled = musicOn,
                    soundEngine = soundEngine,
                    onToggleMusic = {
                        onUpdatePreferences(!musicOn, sfxOn, showDpad)
                    },
                    onLevelWin = onRecordLevelWin,
                    onNextLevel = { nextNum ->
                        navController.navigate(Routes.game(nextNum)) {
                            popUpTo(Routes.GAME) { inclusive = true }
                        }
                    },
                    onBack = {
                        navController.popBackStack()
                    }
                )
            }
        }
    }
}

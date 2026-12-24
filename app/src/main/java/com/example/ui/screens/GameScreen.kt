package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.SfxType
import com.example.audio.SoundEngine
import com.example.game.Direction
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.LevelCatalog
import com.example.game.WorldId
import com.example.ui.components.GameBoardCanvas
import com.example.ui.theme.AquaMint
import com.example.ui.theme.CitadelSkyBottom
import com.example.ui.theme.CitadelSkyTop
import com.example.ui.theme.CoralPop
import com.example.ui.theme.LagoonSkyBottom
import com.example.ui.theme.LagoonSkyTop
import com.example.ui.theme.MeadowSkyBottom
import com.example.ui.theme.MeadowSkyTop
import com.example.ui.theme.MidnightPlum
import com.example.ui.theme.MintCream
import com.example.ui.theme.StarlightIndigo
import com.example.ui.theme.SunGold
import com.example.ui.theme.TwilightCard
import kotlin.math.abs

@Composable
fun GameScreen(
    levelNumber: Int,
    showDpad: Boolean,
    musicEnabled: Boolean,
    soundEngine: SoundEngine,
    onToggleMusic: () -> Unit,
    onLevelWin: (levelNumber: Int, stars: Int, score: Int, moves: Int, elapsedMs: Long) -> Unit,
    onNextLevel: (Int) -> Unit,
    onBack: () -> Unit
) {
    val level = remember(levelNumber) { LevelCatalog.byNumber(levelNumber) }
    val engine = remember(levelNumber) {
        GameEngine(level) { sfx, combo -> soundEngine.playSfx(sfx, combo) }
    }
    var snapshot by remember(levelNumber) { mutableStateOf(engine.snapshot()) }
    var winReported by remember(levelNumber) { mutableStateOf(false) }
    var hintMessage by remember(levelNumber) { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    // Switch music track dynamically to match the world!
    LaunchedEffect(level.world) {
        soundEngine.setTrack(level.world.musicTrack)
    }

    // 60fps real-time simulation loop
    LaunchedEffect(levelNumber) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    engine.step(dt)
                    val nextSnap = engine.snapshot()
                    snapshot = nextSnap
                    if (nextSnap.phase == GamePhase.WON && !winReported) {
                        winReported = true
                        onLevelWin(
                            level.number,
                            nextSnap.starsEarned,
                            nextSnap.score,
                            nextSnap.moves,
                            nextSnap.elapsedMs
                        )
                    }
                }
                lastNanos = nanos
            }
        }
    }

    val bgGradient = when (level.world) {
        WorldId.SUNNY_MEADOW -> listOf(MeadowSkyTop, MeadowSkyBottom.copy(alpha = 0.7f), MidnightPlum)
        WorldId.CORAL_LAGOON -> listOf(LagoonSkyTop, LagoonSkyBottom.copy(alpha = 0.55f), MidnightPlum)
        WorldId.STARLIGHT_CITADEL -> listOf(CitadelSkyTop, CitadelSkyBottom.copy(alpha = 0.8f), MidnightPlum)
    }

    var totalDragX by remember { mutableStateOf(0f) }
    var totalDragY by remember { mutableStateOf(0f) }
    var dragTriggered by remember { mutableStateOf(false) }

    val hintUsedText = stringResource(R.string.hint_used)
    val noHintText = stringResource(R.string.no_hint)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(bgGradient))
            .pointerInput(levelNumber) {
                detectDragGestures(
                    onDragStart = {
                        totalDragX = 0f
                        totalDragY = 0f
                        dragTriggered = false
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (dragTriggered) return@detectDragGestures
                        totalDragX += dragAmount.x
                        totalDragY += dragAmount.y
                        val threshold = 42f
                        if (abs(totalDragX) > threshold || abs(totalDragY) > threshold) {
                            dragTriggered = true
                            val dir = if (abs(totalDragX) > abs(totalDragY)) {
                                if (totalDragX > 0) Direction.RIGHT else Direction.LEFT
                            } else {
                                if (totalDragY > 0) Direction.DOWN else Direction.UP
                            }
                            hintMessage = null
                            engine.requestDash(dir)
                        }
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Action HUD
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = CircleShape,
                        color = StarlightIndigo.copy(alpha = 0.78f)
                    ) {
                        IconButton(
                            onClick = {
                                soundEngine.playSfx(SfxType.POP)
                                onBack()
                            },
                            modifier = Modifier.testTag("game_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = MintCream
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = StarlightIndigo.copy(alpha = 0.82f),
                        modifier = Modifier.border(1.5.dp, SunGold.copy(alpha = 0.65f), RoundedCornerShape(50))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "L${level.number} · ${level.title}",
                                style = MaterialTheme.typography.titleMedium,
                                color = SunGold
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(shape = CircleShape, color = StarlightIndigo.copy(alpha = 0.78f)) {
                            IconButton(
                                onClick = {
                                    val dir = engine.requestHint()
                                    hintMessage = if (dir != null) hintUsedText else noHintText
                                },
                                modifier = Modifier.testTag("game_hint_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = stringResource(R.string.cd_hint),
                                    tint = SunGold
                                )
                            }
                        }
                        Surface(shape = CircleShape, color = StarlightIndigo.copy(alpha = 0.78f)) {
                            IconButton(
                                onClick = onToggleMusic,
                                modifier = Modifier.testTag("game_music_button")
                            ) {
                                Icon(
                                    imageVector = if (musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                                    contentDescription = stringResource(R.string.cd_music_toggle),
                                    tint = if (musicEnabled) AquaMint else MintCream.copy(0.45f)
                                )
                            }
                        }
                        Surface(shape = CircleShape, color = StarlightIndigo.copy(alpha = 0.78f)) {
                            IconButton(
                                onClick = {
                                    soundEngine.playSfx(SfxType.POP)
                                    winReported = false
                                    hintMessage = null
                                    engine.restart()
                                    snapshot = engine.snapshot()
                                },
                                modifier = Modifier.testTag("game_restart_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.cd_restart),
                                    tint = MintCream
                                )
                            }
                        }
                    }
                }

                // Metric chips bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    HudPill(
                        label = if (snapshot.portalUnlocked) {
                            stringResource(R.string.portal_open)
                        } else {
                            "★ ${snapshot.collectedGems}/${snapshot.totalGems}"
                        },
                        accent = if (snapshot.portalUnlocked) AquaMint else SunGold
                    )
                    HudPill(
                        label = "${snapshot.moves} / ${level.parMoves} moves",
                        accent = if (snapshot.moves <= level.parMoves + 1) AquaMint else CoralPop
                    )
                    val secs = snapshot.elapsedMs / 1000L
                    val tenths = (snapshot.elapsedMs % 1000L) / 100L
                    HudPill(
                        label = stringResource(R.string.time_fmt, secs.toInt(), tenths.toInt()),
                        accent = MintCream
                    )
                    if (snapshot.combo > 1) {
                        HudPill(
                            label = stringResource(R.string.combo_label, snapshot.combo),
                            accent = CoralPop
                        )
                    }
                }
            }

            // Center Canvas Arena
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                GameBoardCanvas(
                    snapshot = snapshot,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(level.width.toFloat() / level.height.toFloat(), matchHeightConstraintsFirst = false)
                )
            }

            // Tip or Hint Banner + Optional D-Pad
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StarlightIndigo.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = hintMessage ?: level.tip,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (hintMessage != null) AquaMint else MintCream,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                if (showDpad) {
                    CompactDpad(
                        onDirection = { dir ->
                            hintMessage = null
                            engine.requestDash(dir)
                        }
                    )
                } else {
                    Text(
                        text = stringResource(R.string.swipe_tip),
                        style = MaterialTheme.typography.labelMedium,
                        color = MintCream.copy(alpha = 0.75f),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            }
        }

        // Level Complete Victory Overlay
        AnimatedVisibility(
            visible = snapshot.phase == GamePhase.WON,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut()
        ) {
            VictoryOverlay(
                levelNumber = level.number,
                stars = snapshot.starsEarned,
                score = snapshot.score,
                moves = snapshot.moves,
                parMoves = level.parMoves,
                elapsedMs = snapshot.elapsedMs,
                hasNext = level.number < 15,
                onReplay = {
                    winReported = false
                    hintMessage = null
                    engine.restart()
                    snapshot = engine.snapshot()
                },
                onNext = { onNextLevel(level.number + 1) },
                onLevels = onBack
            )
        }

        // Oops / Try Again Overlay
        AnimatedVisibility(
            visible = snapshot.phase == GamePhase.LOST,
            enter = fadeIn() + scaleIn(initialScale = 0.88f),
            exit = fadeOut()
        ) {
            RetryOverlay(
                onRetry = {
                    soundEngine.playSfx(SfxType.POP)
                    hintMessage = null
                    engine.restart()
                    snapshot = engine.snapshot()
                },
                onBack = onBack
            )
        }
    }
}

@Composable
private fun HudPill(label: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = StarlightIndigo.copy(alpha = 0.8f),
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(50))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = accent,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun CompactDpad(onDirection: (Direction) -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.padding(bottom = 4.dp)
    ) {
        DpadButton(
            icon = Icons.Rounded.KeyboardArrowUp,
            contentDescription = stringResource(R.string.cd_dpad_up),
            testTag = "dpad_up",
            onClick = { onDirection(Direction.UP) }
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(42.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DpadButton(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.cd_dpad_left),
                testTag = "dpad_left",
                onClick = { onDirection(Direction.LEFT) }
            )
            DpadButton(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.cd_dpad_right),
                testTag = "dpad_right",
                onClick = { onDirection(Direction.RIGHT) }
            )
        }
        DpadButton(
            icon = Icons.Rounded.KeyboardArrowDown,
            contentDescription = stringResource(R.string.cd_dpad_down),
            testTag = "dpad_down",
            onClick = { onDirection(Direction.DOWN) }
        )
    }
}

@Composable
private fun DpadButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    FilledTonalIconButton(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = StarlightIndigo.copy(alpha = 0.85f),
            contentColor = SunGold
        ),
        modifier = Modifier
            .size(58.dp)
            .border(1.5.dp, SunGold.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(34.dp))
    }
}

@Composable
private fun VictoryOverlay(
    levelNumber: Int,
    stars: Int,
    score: Int,
    moves: Int,
    parMoves: Int,
    elapsedMs: Long,
    hasNext: Boolean,
    onReplay: () -> Unit,
    onNext: () -> Unit,
    onLevels: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightPlum.copy(alpha = 0.78f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = TwilightCard,
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .border(2.5.dp, SunGold, RoundedCornerShape(32.dp))
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_victory_banner_1798036967745),
                        contentDescription = stringResource(R.string.cd_victory_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (hasNext) {
                            stringResource(R.string.level_complete)
                        } else {
                            stringResource(R.string.quest_complete)
                        },
                        style = MaterialTheme.typography.displayMedium,
                        color = SunGold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (i in 1..3) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = if (i <= stars) SunGold else Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.size(46.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    val secs = elapsedMs / 1000L
                    val tenths = (elapsedMs % 1000L) / 100L
                    Text(
                        text = stringResource(R.string.score_breakdown_fmt, score),
                        style = MaterialTheme.typography.headlineMedium,
                        color = AquaMint
                    )
                    Text(
                        text = "Level $levelNumber · $moves/$parMoves moves · ${secs}.${tenths}s",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(20.dp))

                    if (hasNext) {
                        Button(
                            onClick = onNext,
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SunGold, contentColor = StarlightIndigo),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("next_level_button")
                        ) {
                            Text(stringResource(R.string.next_level), style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onReplay,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("victory_replay_button")
                        ) {
                            Text(stringResource(R.string.replay), color = MintCream)
                        }
                        OutlinedButton(
                            onClick = onLevels,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("victory_levels_button")
                        ) {
                            Text(stringResource(R.string.back_to_levels), color = AquaMint)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RetryOverlay(
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightPlum.copy(alpha = 0.78f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = TwilightCard,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .border(2.dp, CoralPop, RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.try_again),
                    style = MaterialTheme.typography.headlineLarge,
                    color = CoralPop
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.try_again_sub),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SunGold, contentColor = StarlightIndigo),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("retry_level_button")
                ) {
                    Text(stringResource(R.string.replay), style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onBack,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("retry_back_button")
                ) {
                    Text(stringResource(R.string.back_to_levels), color = MintCream)
                }
            }
        }
    }
}

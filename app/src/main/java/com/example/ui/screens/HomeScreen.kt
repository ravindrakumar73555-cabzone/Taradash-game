package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LevelProgress
import com.example.data.PlayerProfile
import com.example.game.LevelCatalog
import com.example.game.WorldId
import com.example.ui.theme.AquaMint
import com.example.ui.theme.BerryViolet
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

@Composable
fun HomeScreen(
    profile: PlayerProfile?,
    levelProgress: Map<Int, LevelProgress>,
    onPlayLevel: (Int) -> Unit,
    onOpenLevels: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit
) {
    val highestUnlocked = (profile?.highestUnlockedLevel?.toInt() ?: 1).coerceIn(1, 15)
    val totalStars = profile?.totalStars?.toInt() ?: levelProgress.values.sumOf { it.stars.toInt() }
    val totalScore = profile?.totalScore ?: levelProgress.values.sumOf { it.bestScore }
    val clearedCount = levelProgress.values.count { it.completed }
    val musicOn = profile?.musicEnabled ?: true
    val sfxOn = profile?.sfxEnabled ?: true

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(StarlightIndigo, MidnightPlum))
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar with player greeting and quick audio toggles
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.img_spark_icon_1798036966697),
                            contentDescription = stringResource(R.string.cd_spark_mascot),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .border(2.dp, SunGold, CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = SunGold
                            )
                            Text(
                                text = profile?.displayName ?: "SparkHero",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = TwilightCard,
                            modifier = Modifier.border(1.dp, if (musicOn) AquaMint else Color.White.copy(0.2f), CircleShape)
                        ) {
                            IconButton(
                                onClick = onToggleMusic,
                                modifier = Modifier.testTag("home_music_toggle")
                            ) {
                                Icon(
                                    imageVector = if (musicOn) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                                    contentDescription = stringResource(R.string.cd_music_toggle),
                                    tint = if (musicOn) AquaMint else Color.White.copy(0.5f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = TwilightCard,
                            modifier = Modifier.border(1.dp, if (sfxOn) SunGold else Color.White.copy(0.2f), CircleShape)
                        ) {
                            IconButton(
                                onClick = onToggleSfx,
                                modifier = Modifier.testTag("home_sfx_toggle")
                            ) {
                                Icon(
                                    imageVector = if (sfxOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                    contentDescription = stringResource(R.string.cd_sfx_toggle),
                                    tint = if (sfxOn) SunGold else Color.White.copy(0.5f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Hero Action Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(2.dp, SunGold.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_hero_world_1798036967422),
                        contentDescription = stringResource(R.string.cd_hero_world),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to MidnightPlum.copy(alpha = 0.88f),
                                    0.65f to StarlightIndigo.copy(alpha = 0.45f),
                                    1f to Color.Transparent
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            val activeLevel = LevelCatalog.byNumber(highestUnlocked)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = CoralPop.copy(alpha = 0.9f)
                            ) {
                                Text(
                                    text = "Level ${activeLevel.number} · ${activeLevel.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MintCream,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.tagline),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MintCream,
                                modifier = Modifier.fillMaxWidth(0.85f)
                            )
                        }

                        Button(
                            onClick = { onPlayLevel(highestUnlocked) },
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SunGold,
                                contentColor = StarlightIndigo
                            ),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("play_continue_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (clearedCount >= 15) {
                                    stringResource(R.string.all_worlds_cleared)
                                } else {
                                    stringResource(R.string.continue_quest, highestUnlocked)
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }
                }
            }

            // Stats Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatBadge(
                        label = stringResource(R.string.total_stars),
                        value = "$totalStars / 45",
                        accent = SunGold,
                        modifier = Modifier.weight(1f)
                    )
                    StatBadge(
                        label = stringResource(R.string.total_score),
                        value = totalScore.toString(),
                        accent = AquaMint,
                        modifier = Modifier.weight(1f)
                    )
                    StatBadge(
                        label = stringResource(R.string.levels_cleared),
                        value = "$clearedCount / 15",
                        accent = BerryViolet,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Section Title
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Adventure Worlds",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MintCream
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = TwilightCard,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenLevels)
                            .testTag("see_all_levels_chip")
                    ) {
                        Text(
                            text = "All 15 →",
                            style = MaterialTheme.typography.labelLarge,
                            color = AquaMint,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // World Cards
            items(WorldId.entries) { world ->
                val levels = LevelCatalog.worldLevels(world)
                val firstLevelNum = levels.first().number
                val unlocked = highestUnlocked >= firstLevelNum
                val worldStars = levels.sumOf { levelProgress[it.number]?.stars?.toInt() ?: 0 }
                val worldCleared = levels.count { levelProgress[it.number]?.completed == true }
                val nextInWorld = levels.firstOrNull {
                    it.number <= highestUnlocked && levelProgress[it.number]?.completed != true
                }?.number ?: firstLevelNum

                WorldCard(
                    world = world,
                    starsEarned = worldStars,
                    maxStars = levels.size * 3,
                    cleared = worldCleared,
                    total = levels.size,
                    unlocked = unlocked,
                    onClick = { if (unlocked) onPlayLevel(nextInWorld) else onOpenLevels() }
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun StatBadge(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = TwilightCard,
        tonalElevation = 4.dp,
        modifier = modifier.border(1.5.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WorldCard(
    world: WorldId,
    starsEarned: Int,
    maxStars: Int,
    cleared: Int,
    total: Int,
    unlocked: Boolean,
    onClick: () -> Unit
) {
    val (nameRes, descRes, gradient, icon) = when (world) {
        WorldId.SUNNY_MEADOW -> WorldMeta(
            R.string.world_1_name,
            R.string.world_1_desc,
            listOf(MeadowSkyTop, MeadowSkyBottom),
            Icons.Rounded.WbSunny
        )
        WorldId.CORAL_LAGOON -> WorldMeta(
            R.string.world_2_name,
            R.string.world_2_desc,
            listOf(LagoonSkyTop, LagoonSkyBottom),
            Icons.Rounded.Waves
        )
        WorldId.STARLIGHT_CITADEL -> WorldMeta(
            R.string.world_3_name,
            R.string.world_3_desc,
            listOf(CitadelSkyTop, CitadelSkyBottom),
            Icons.Rounded.AutoAwesome
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.horizontalGradient(gradient))
            .border(1.5.dp, Color.White.copy(alpha = if (unlocked) 0.35f else 0.12f), RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(18.dp)
            .testTag("world_card_${world.index}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (unlocked) icon else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (unlocked) SunGold else MintCream.copy(alpha = 0.65f),
                    modifier = Modifier.size(30.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(nameRes),
                    style = MaterialTheme.typography.titleLarge,
                    color = MintCream
                )
                Text(
                    text = stringResource(descRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MintCream.copy(alpha = 0.88f)
                )
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (cleared.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                    color = SunGold,
                    trackColor = Color.Black.copy(alpha = 0.25f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = SunGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "$starsEarned/$maxStars",
                        style = MaterialTheme.typography.labelLarge,
                        color = MintCream
                    )
                }
                Text(
                    text = "$cleared/$total",
                    style = MaterialTheme.typography.labelMedium,
                    color = MintCream.copy(alpha = 0.8f)
                )
            }
        }
    }
}

private data class WorldMeta(
    val nameRes: Int,
    val descRes: Int,
    val gradient: List<Color>,
    val icon: ImageVector
)

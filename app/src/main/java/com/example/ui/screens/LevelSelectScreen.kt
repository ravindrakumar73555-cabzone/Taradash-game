package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LevelProgress
import com.example.game.LevelCatalog
import com.example.game.LevelDef
import com.example.game.WorldId
import com.example.ui.theme.AquaMint
import com.example.ui.theme.BerryViolet
import com.example.ui.theme.CoralPop
import com.example.ui.theme.MeadowSkyBottom
import com.example.ui.theme.MidnightPlum
import com.example.ui.theme.MintCream
import com.example.ui.theme.StarlightIndigo
import com.example.ui.theme.SunGold
import com.example.ui.theme.TwilightCard
import com.example.ui.theme.TwilightCardElevated

@Composable
fun LevelSelectScreen(
    highestUnlockedLevel: Int,
    levelProgress: Map<Int, LevelProgress>,
    onSelectLevel: (Int) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(StarlightIndigo, MidnightPlum)))
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Text(
                    text = "Select Level",
                    style = MaterialTheme.typography.headlineLarge,
                    color = SunGold
                )
                Text(
                    text = "Collect all star gems & beat Par moves for 3 stars!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            WorldId.entries.forEach { world ->
                val (titleRes, accent) = when (world) {
                    WorldId.SUNNY_MEADOW -> R.string.world_1_name to MeadowSkyBottom
                    WorldId.CORAL_LAGOON -> R.string.world_2_name to CoralPop
                    WorldId.STARLIGHT_CITADEL -> R.string.world_3_name to BerryViolet
                }
                val worldLevels = LevelCatalog.worldLevels(world)
                item(key = "world_${world.index}") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(accent)
                            )
                            Text(
                                text = "World ${world.index}: ${stringResource(titleRes)}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MintCream
                            )
                        }

                        worldLevels.chunked(2).forEach { rowLevels ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowLevels.forEach { lvl ->
                                    val unlocked = lvl.number <= highestUnlockedLevel
                                    LevelTileCard(
                                        level = lvl,
                                        progress = levelProgress[lvl.number],
                                        unlocked = unlocked,
                                        accent = accent,
                                        onClick = { if (unlocked) onSelectLevel(lvl.number) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowLevels.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun LevelTileCard(
    level: LevelDef,
    progress: LevelProgress?,
    unlocked: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stars = progress?.stars?.toInt() ?: 0
    val completed = progress?.completed == true

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (unlocked) TwilightCardElevated else TwilightCard.copy(alpha = 0.55f),
        tonalElevation = if (unlocked) 6.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = if (completed) 2.dp else 1.2.dp,
                color = when {
                    completed -> SunGold.copy(alpha = 0.8f)
                    unlocked -> accent.copy(alpha = 0.7f)
                    else -> Color.White.copy(alpha = 0.1f)
                },
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(enabled = unlocked, onClick = onClick)
            .testTag("level_tile_${level.number}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (unlocked) accent else Color.White.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "#${level.number}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MintCream,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                if (unlocked) {
                    Row {
                        for (i in 1..3) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = if (i <= stars) SunGold else Color.White.copy(alpha = 0.22f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = stringResource(R.string.locked_level_desc),
                        tint = Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = level.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (unlocked) MintCream else Color.White.copy(alpha = 0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Difficulty pips
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (d in 1..5) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (d <= level.difficulty && unlocked) {
                                        if (level.difficulty >= 4) CoralPop else AquaMint
                                    } else {
                                        Color.White.copy(alpha = 0.16f)
                                    }
                                )
                        )
                    }
                }

                Text(
                    text = if (completed) {
                        stringResource(R.string.best_moves_fmt, progress.bestMoves.toInt())
                    } else {
                        stringResource(R.string.par_label, level.parMoves)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (completed) SunGold else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

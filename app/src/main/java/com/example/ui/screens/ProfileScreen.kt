package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.ui.theme.AquaMint
import com.example.ui.theme.CoralPop
import com.example.ui.theme.MidnightPlum
import com.example.ui.theme.MintCream
import com.example.ui.theme.StarlightIndigo
import com.example.ui.theme.SunGold
import com.example.ui.theme.TwilightCard

@Composable
fun ProfileScreen(
    profile: PlayerProfile?,
    levelProgress: Map<Int, LevelProgress>,
    onUpdatePreferences: (music: Boolean, sfx: Boolean, dpad: Boolean) -> Unit,
    onUpdateName: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val totalStars = profile?.totalStars?.toInt() ?: levelProgress.values.sumOf { it.stars.toInt() }
    val totalScore = profile?.totalScore ?: levelProgress.values.sumOf { it.bestScore }
    val cleared = levelProgress.values.count { it.completed }
    val musicOn = profile?.musicEnabled ?: true
    val sfxOn = profile?.sfxEnabled ?: true
    val showDpad = profile?.showDpad ?: true

    val rankText = when {
        totalStars >= 35 -> stringResource(R.string.profile_rank_master)
        totalStars >= 15 -> stringResource(R.string.profile_rank_hero)
        else -> stringResource(R.string.profile_rank_starter)
    }

    var showEditDialog by remember { mutableStateOf(false) }
    var nameDraft by remember(profile?.displayName) {
        mutableStateOf(profile?.displayName ?: "SparkHero")
    }
    var nameError by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(StarlightIndigo, MidnightPlum)))
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(2.dp, SunGold.copy(alpha = 0.6f), RoundedCornerShape(28.dp))
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_victory_banner_1798036967745),
                        contentDescription = stringResource(R.string.cd_victory_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to MidnightPlum.copy(alpha = 0.25f),
                                    1f to MidnightPlum.copy(alpha = 0.9f)
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.img_spark_icon_1798036966697),
                                contentDescription = stringResource(R.string.cd_spark_mascot),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .border(3.dp, SunGold, CircleShape)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = profile?.displayName ?: "SparkHero",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MintCream
                                )
                                Text(
                                    text = rankText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SunGold
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                nameDraft = profile?.displayName ?: "SparkHero"
                                nameError = false
                                showEditDialog = true
                            },
                            modifier = Modifier.testTag("edit_name_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.rename_player),
                                tint = MintCream,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TrophyCard(
                        icon = Icons.Rounded.Star,
                        value = "$totalStars / 45",
                        label = stringResource(R.string.total_stars),
                        color = SunGold,
                        modifier = Modifier.weight(1f)
                    )
                    TrophyCard(
                        icon = Icons.Rounded.Gamepad,
                        value = totalScore.toString(),
                        label = stringResource(R.string.total_score),
                        color = AquaMint,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = TwilightCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Audio & Controls",
                            style = MaterialTheme.typography.titleLarge,
                            color = MintCream
                        )
                        ToggleSettingRow(
                            icon = Icons.Rounded.MusicNote,
                            title = stringResource(R.string.settings_music),
                            checked = musicOn,
                            accent = AquaMint,
                            testTag = "settings_music_switch",
                            onCheckedChange = { onUpdatePreferences(it, sfxOn, showDpad) }
                        )
                        ToggleSettingRow(
                            icon = Icons.Rounded.VolumeUp,
                            title = stringResource(R.string.settings_sfx),
                            checked = sfxOn,
                            accent = SunGold,
                            testTag = "settings_sfx_switch",
                            onCheckedChange = { onUpdatePreferences(musicOn, it, showDpad) }
                        )
                        ToggleSettingRow(
                            icon = Icons.Rounded.Gamepad,
                            title = stringResource(R.string.settings_dpad),
                            checked = showDpad,
                            accent = CoralPop,
                            testTag = "settings_dpad_switch",
                            onCheckedChange = { onUpdatePreferences(musicOn, sfxOn, it) }
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = TwilightCard,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Mastery",
                            style = MaterialTheme.typography.titleLarge,
                            color = MintCream
                        )
                        Text(
                            text = "$cleared of 15 levels completed · ${levelProgress.values.count { it.stars == 3L }} perfected with 3 stars!",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = CoralPop,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.sign_out),
                        style = MaterialTheme.typography.labelLarge,
                        color = CoralPop
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.rename_player),
                    style = MaterialTheme.typography.headlineMedium
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = {
                            nameDraft = it.take(40)
                            nameError = false
                        },
                        singleLine = true,
                        label = { Text(stringResource(R.string.player_name_label)) },
                        isError = nameError,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (nameError) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.invalid_name_error),
                            color = CoralPop,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = nameDraft.trim()
                        if (trimmed.isEmpty() || trimmed.length > 40) {
                            nameError = true
                        } else {
                            onUpdateName(trimmed)
                            showEditDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SunGold, contentColor = StarlightIndigo)
                ) {
                    Text(stringResource(R.string.save_name))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun TrophyCard(
    icon: ImageVector,
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = TwilightCard,
        modifier = modifier.border(1.5.dp, color.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MintCream)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ToggleSettingRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    accent: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MintCream)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = accent),
            modifier = Modifier.testTag(testTag)
        )
    }
}

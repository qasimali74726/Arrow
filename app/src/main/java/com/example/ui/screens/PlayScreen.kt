package com.example.ui.screens

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.audio.GameAudioEngine
import com.example.data.local.AppPreferences
import com.example.data.local.AppStrings
import com.example.data.model.GameCatalog
import com.example.data.model.LevelProgress
import com.example.data.model.UserProfile
import com.example.domain.puzzle.CellContent
import com.example.ui.components.ArrowVectorGraphic
import com.example.ui.components.WalletStatusBar
import com.example.ui.viewmodel.GameSessionState
import com.example.util.ShareHelper

@Composable
fun PlayScreen(
    profile: UserProfile,
    session: GameSessionState,
    levelHistory: List<LevelProgress>,
    preferences: AppPreferences,
    strings: AppStrings,
    isOnline: Boolean,
    audioEngine: GameAudioEngine,
    onCellTap: (Int, Int, (Int) -> Unit, () -> Unit, () -> Unit) -> Unit,
    onSelectLevel: (Int) -> Unit,
    onUndo: () -> Unit,
    onHint: () -> Unit,
    onRestart: () -> Unit,
    onLaunchTutorial: () -> Unit,
    onAdvanceTutorial: () -> Unit,
    onDismissTutorial: () -> Unit
) {
    val context = LocalContext.current
    val boardTheme = GameCatalog.findBoardTheme(profile.equippedBoardTheme)
    val levelStarsMap = levelHistory.associate { it.levelNumber to it.stars }

    fun triggerHaptic(heavy: Boolean) {
        if (!preferences.hapticsEnabled) return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(
                    VibrationEffect.createOneShot(if (heavy) 45L else 18L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            }
        } catch (_: Exception) {
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 620.dp)) {
            WalletStatusBar(
                coins = profile.coins,
                gems = profile.gems,
                streak = profile.loginStreak,
                isOnline = isOnline
            )

            if (!isOnline) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.offlineNotice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Compact Hero Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_banner),
                    contentDescription = "Arrow Drift header",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xE6070B14), Color(0x88070B14))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "${strings.levelLabel} ${session.board.levelNumber}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = "${session.board.difficultyLabel} • ${session.board.gridSize}x${session.board.gridSize} Grid",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onLaunchTutorial,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tutorial_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HelpOutline,
                            contentDescription = "Tutorial",
                            tint = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Level Selector Strip
            val maxSelectable = maxOf(profile.highestLevel, session.board.levelNumber)
            val levelRange = (1..maxSelectable).toList().reversed()
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(levelRange) { lvl ->
                    val stars = levelStarsMap[lvl] ?: 0
                    val selected = lvl == session.board.levelNumber
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectLevel(lvl) },
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("L$lvl", style = MaterialTheme.typography.labelLarge)
                                if (stars > 0) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = "$stars stars",
                                        tint = Color(0xFFFFB300),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text("$stars", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        },
                        modifier = Modifier.testTag("level_chip_$lvl")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live Gameplay HUD
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HudMetric(
                        label = strings.movesLabel,
                        value = "${session.movesUsed}/${session.board.parMoves}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    HudMetric(
                        label = "Time",
                        value = "${session.elapsedSec}s",
                        tint = MaterialTheme.colorScheme.onSurface,
                        icon = Icons.Filled.Timer
                    )
                    HudMetric(
                        label = "Combo",
                        value = "x${session.currentCombo}",
                        tint = MaterialTheme.colorScheme.secondary,
                        icon = Icons.Filled.Bolt
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Interactive Tutorial Banner
            AnimatedVisibility(visible = session.showTutorialOverlay) {
                val tipBody = when (session.tutorialStep) {
                    0 -> strings.tutorialTip
                    1 -> "Arrows blocked by another arrow or stone block cannot move yet. Clear the front arrows first!"
                    else -> "Tap Hint anytime for a highlighted valid move, and earn 3 stars by matching Par moves!"
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "${strings.tutorialTitle} (${session.tutorialStep + 1}/3)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tipBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismissTutorial) {
                                Text("Skip")
                            }
                            TextButton(onClick = onAdvanceTutorial) {
                                Text(if (session.tutorialStep < 2) "Next Tip" else "Got It")
                            }
                        }
                    }
                }
            }

            // Puzzle Board Grid
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(boardTheme.primaryColor, boardTheme.accentColor)
                        )
                    )
                    .border(
                        1.5.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        RoundedCornerShape(22.dp)
                    )
                    .padding(10.dp)
            ) {
                val n = session.board.gridSize
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (r in 0 until n) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (c in 0 until n) {
                                val cell = session.board.cells[r][c]
                                val isHint = session.hintCell == (r to c)
                                val isBlocked = session.blockedCell == (r to c)
                                val scale by animateFloatAsState(
                                    targetValue = if (isBlocked) 0.88f else if (isHint) 1.06f else 1f,
                                    animationSpec = spring(dampingRatio = 0.5f),
                                    label = "cell_scale"
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .scale(scale)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            when {
                                                cell is CellContent.StoneBlocker -> Color(0xFF334155)
                                                cell is CellContent.Empty -> Color.Black.copy(alpha = 0.22f)
                                                isBlocked -> MaterialTheme.colorScheme.error.copy(alpha = 0.32f)
                                                isHint -> Color(0xFF10B981).copy(alpha = 0.32f)
                                                else -> Color(0xFF1E293B).copy(alpha = 0.78f)
                                            }
                                        )
                                        .border(
                                            width = if (isHint || isBlocked) 2.dp else 1.dp,
                                            color = when {
                                                isHint -> Color(0xFF10B981)
                                                isBlocked -> MaterialTheme.colorScheme.error
                                                cell is CellContent.Arrow && cell.isGoldenBonus -> Color(0xFFFFB300)
                                                else -> Color.White.copy(alpha = 0.1f)
                                            },
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable(enabled = cell is CellContent.Arrow) {
                                            onCellTap(
                                                r,
                                                c,
                                                { combo ->
                                                    triggerHaptic(false)
                                                    audioEngine.playLaunch(combo)
                                                },
                                                {
                                                    triggerHaptic(true)
                                                    audioEngine.playBlocked()
                                                },
                                                {
                                                    triggerHaptic(true)
                                                    audioEngine.playVictory()
                                                }
                                            )
                                        }
                                        .testTag("puzzle_cell_${r}_${c}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when (cell) {
                                        is CellContent.Empty -> Unit
                                        is CellContent.StoneBlocker -> {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0xFF64748B).copy(alpha = 0.65f))
                                            )
                                        }
                                        is CellContent.Arrow -> {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                ArrowVectorGraphic(
                                                    direction = cell.direction,
                                                    skinId = profile.equippedArrowSkin,
                                                    isGoldenBonus = cell.isGoldenBonus,
                                                    highContrast = preferences.highContrastMode
                                                )
                                                if (cell.lockRemaining > 0) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = Color(0xDD0F172A),
                                                        border = androidx.compose.foundation.BorderStroke(
                                                            1.dp,
                                                            MaterialTheme.colorScheme.secondary
                                                        ),
                                                        modifier = Modifier.align(Alignment.BottomEnd)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.Lock,
                                                                contentDescription = "Locked for ${cell.lockRemaining} clears",
                                                                tint = MaterialTheme.colorScheme.secondary,
                                                                modifier = Modifier.size(10.dp)
                                                            )
                                                            Text(
                                                                text = "${cell.lockRemaining}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = Color.White
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Controls Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onUndo,
                    enabled = session.undoStack.isNotEmpty() && session.victorySummary == null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("undo_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = strings.undoAction, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.undoAction, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onHint,
                    enabled = session.victorySummary == null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hint_button")
                ) {
                    Icon(Icons.Filled.Lightbulb, contentDescription = strings.hintAction, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.hintAction, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("restart_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = strings.restartAction, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.restartAction, maxLines = 1)
                }
            }
        }
    }

    // Victory Modal Dialog
    val summary = session.victorySummary
    if (summary != null) {
        AlertDialog(
            onDismissRequest = {},
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(3) { idx ->
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = if (idx < summary.stars) Color(0xFFFFB300) else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${strings.levelLabel} ${summary.levelNumber} Cleared!",
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center
                    )
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "+${summary.scoreEarned} Score • +${summary.coinsEarned} Coins • +${summary.gemsEarned} Gems",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Moves: ${summary.movesUsed} (Par ${summary.parMoves}) • Time: ${summary.elapsedSec}s • +${summary.seasonalEarned} Frost XP",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.antiCheatVerified,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF10B981)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onSelectLevel((summary.levelNumber + 1).coerceAtMost(500)) },
                    modifier = Modifier.testTag("next_level_button")
                ) {
                    Text(strings.nextLevel)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        ShareHelper.shareText(
                            context = context,
                            title = "Arrow Drift Result",
                            message = "I just cleared Level ${summary.levelNumber} in Arrow Drift with ${summary.stars}/3 stars and +${summary.scoreEarned} points (${summary.movesUsed} moves in ${summary.elapsedSec}s)! Try beating my score!"
                        )
                    },
                    modifier = Modifier.testTag("share_result_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.shareResult)
                }
            }
        )
    }
}

@Composable
private fun HudMetric(
    label: String,
    value: String,
    tint: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = tint
            )
        }
    }
}

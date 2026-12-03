package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppStrings
import com.example.data.model.GameCatalog
import com.example.data.model.Guild
import com.example.data.model.GuildMessage
import com.example.data.model.LeaderboardEntry
import com.example.data.model.UserProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.viewmodel.UiState
import com.example.util.ShareHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompeteScreen(
    profile: UserProfile,
    strings: AppStrings,
    leaderboardState: UiState<List<LeaderboardEntry>>,
    guildsState: UiState<List<Guild>>,
    guildMessages: List<GuildMessage>,
    onCreateGuild: (String, String, String) -> Unit,
    onJoinGuild: (Guild) -> Unit,
    onSendGuildMessage: (Guild, String) -> Unit,
    onClaimSeasonTier: (Int) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Leaderboard", "Guilds", "Season")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 680.dp).fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, style = MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.testTag("compete_tab_$idx")
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            when (selectedTab) {
                0 -> LeaderboardSection(profile, strings, leaderboardState)
                1 -> GuildsSection(
                    profile = profile,
                    guildsState = guildsState,
                    guildMessages = guildMessages,
                    onCreateGuild = onCreateGuild,
                    onJoinGuild = onJoinGuild,
                    onSendGuildMessage = onSendGuildMessage
                )
                2 -> SeasonEventSection(profile, strings, onClaimSeasonTier)
            }
        }
    }
}

@Composable
private fun LeaderboardSection(
    profile: UserProfile,
    strings: AppStrings,
    state: UiState<List<LeaderboardEntry>>
) {
    val context = LocalContext.current

    when (state) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> EmptyStateCard(Icons.Filled.EmojiEvents, "Leaderboard Unavailable", state.message)
        is UiState.Success -> {
            val entries = state.data
            val myRank = entries.indexOfFirst { it.userId == profile.userId }.let { if (it >= 0) it + 1 else null }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = strings.leaderboardTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (myRank != null) "Your Global Rank: #$myRank • ${profile.totalScore} pts"
                                    else "Your Score: ${profile.totalScore} pts • Level ${profile.highestLevel}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            IconButton(
                                onClick = {
                                    ShareHelper.shareText(
                                        context,
                                        "Arrow Drift Global Rank",
                                        "I'm ranked ${myRank?.let { "#$it" } ?: "on the board"} in Arrow Drift with ${profile.totalScore} points at Level ${profile.highestLevel}!"
                                    )
                                },
                                modifier = Modifier.testTag("share_rank_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "Share rank")
                            }
                        }
                    }
                }

                if (entries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.EmojiEvents,
                            title = "No Rankings Yet",
                            subtitle = "Clear a level to claim the #1 global spot!"
                        )
                    }
                } else {
                    itemsIndexed(entries) { idx, entry ->
                        val rank = idx + 1
                        val isMe = entry.userId == profile.userId
                        val rankColor = when (rank) {
                            1 -> Color(0xFFFFD700)
                            2 -> Color(0xFFC0C0C0)
                            3 -> Color(0xFFCD7F32)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isMe) MaterialTheme.colorScheme.surfaceVariant
                                else MaterialTheme.colorScheme.surface
                            ),
                            border = if (isMe) androidx.compose.foundation.BorderStroke(
                                1.5.dp,
                                MaterialTheme.colorScheme.primary
                            ) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#$rank",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = rankColor,
                                    modifier = Modifier.width(44.dp)
                                )
                                AvatarBadge(avatarId = entry.avatarId, size = 40.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = entry.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (!entry.guildTag.isNullOrBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = "[${entry.guildTag}]",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.Filled.Shield,
                                            contentDescription = "Verified score",
                                            tint = Color(0xFF10B981),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = "${entry.titleBadge} • L${entry.highestLevel} • ${entry.perfectSolves}★",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${entry.totalScore}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuildsSection(
    profile: UserProfile,
    guildsState: UiState<List<Guild>>,
    guildMessages: List<GuildMessage>,
    onCreateGuild: (String, String, String) -> Unit,
    onJoinGuild: (Guild) -> Unit,
    onSendGuildMessage: (Guild, String) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var chatInput by remember { mutableStateOf("") }

    when (guildsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> EmptyStateCard(Icons.Filled.Groups, "Guilds Offline", guildsState.message)
        is UiState.Success -> {
            val guilds = guildsState.data
            val myGuild = guilds.firstOrNull { it.id == profile.guildId }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Guild Coordination", style = MaterialTheme.typography.titleLarge)
                        if (myGuild == null) {
                            Button(
                                onClick = { showCreateDialog = true },
                                modifier = Modifier.testTag("create_guild_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Create Guild")
                            }
                        }
                    }
                }

                if (myGuild != null) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "[${myGuild.tag}] ${myGuild.name}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${myGuild.memberIds.size}/30 Members • Team Score: ${myGuild.totalGuildScore}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (myGuild.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = myGuild.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Guild Real-Time Chat", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                if (guildMessages.isEmpty()) {
                                    Text(
                                        text = "No messages yet. Say hello to your squad!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        guildMessages.takeLast(12).forEach { msg ->
                                            Row(
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                AvatarBadge(avatarId = msg.senderAvatar, size = 26.dp)
                                                Column {
                                                    Text(
                                                        text = msg.senderName,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(text = msg.text, style = MaterialTheme.typography.bodyMedium)
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = chatInput,
                                        onValueChange = { chatInput = it.take(300) },
                                        placeholder = { Text("Message guild...") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("guild_chat_input")
                                    )
                                    IconButton(
                                        onClick = {
                                            if (chatInput.isNotBlank()) {
                                                onSendGuildMessage(myGuild, chatInput)
                                                chatInput = ""
                                            }
                                        },
                                        modifier = Modifier.testTag("send_guild_message_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message")
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text("All Guilds", style = MaterialTheme.typography.titleMedium)
                }

                if (guilds.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Groups,
                            title = "No Guilds Found",
                            subtitle = "Be the first captain to form an Arrow Drift squad!"
                        )
                    }
                } else {
                    items(guilds) { g ->
                        val isMember = profile.userId in g.memberIds
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("[${g.tag}] ${g.name}", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${g.memberIds.size}/30 members • ${g.totalGuildScore} pts",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isMember) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "Joined",
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { onJoinGuild(g) },
                                        modifier = Modifier.testTag("join_guild_${g.tag}")
                                    ) {
                                        Text("Join")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var tag by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create a Guild") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        label = { Text("Guild Name (3-40)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = tag,
                        onValueChange = { tag = it.uppercase().take(6) },
                        label = { Text("Tag (2-6 chars)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it.take(200) },
                        label = { Text("Squad Motto") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateGuild(name, tag, desc)
                        showCreateDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SeasonEventSection(
    profile: UserProfile,
    strings: AppStrings,
    onClaimSeasonTier: (Int) -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_seasonal_banner),
                    contentDescription = "Aurora Frost seasonal event banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD070B14))))
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.AcUnit, contentDescription = null, tint = Color(0xFF2DD4BF))
                        Text(strings.seasonTitle, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    }
                    Text(
                        text = "Frost XP: ${profile.seasonalPoints} / 1000 • Solve levels to unlock Aurora exclusives!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFA7F3D0)
                    )
                }
            }
        }

        item {
            LinearProgressIndicator(
                progress = { (profile.seasonalPoints / 1000f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
            )
        }

        items(GameCatalog.seasonalTiers) { tier ->
            val unlocked = profile.seasonalPoints >= tier.pointsRequired
            val claimed = tier.tier in profile.claimedSeasonTiers
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tier ${tier.tier}: ${tier.rewardName}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${tier.pointsRequired} Frost XP • +${tier.coins} Coins • +${tier.gems} Gems",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    when {
                        claimed -> Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Claimed",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        unlocked -> Button(
                            onClick = { onClaimSeasonTier(tier.tier) },
                            modifier = Modifier.testTag("claim_season_tier_${tier.tier}")
                        ) {
                            Text("Claim")
                        }
                        else -> OutlinedButton(onClick = {}, enabled = false) {
                            Text("${tier.pointsRequired} XP")
                        }
                    }
                }
            }
        }
    }
}

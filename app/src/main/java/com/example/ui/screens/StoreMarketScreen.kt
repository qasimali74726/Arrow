package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppStrings
import com.example.data.model.CosmeticType
import com.example.data.model.GameCatalog
import com.example.data.model.MarketplaceListing
import com.example.data.model.UserProfile
import com.example.domain.puzzle.Direction
import com.example.ui.components.ArrowVectorGraphic
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.WalletStatusBar
import com.example.ui.viewmodel.UiState
import com.example.util.ShareHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreMarketScreen(
    profile: UserProfile,
    strings: AppStrings,
    isOnline: Boolean,
    marketplaceState: UiState<List<MarketplaceListing>>,
    onPurchaseOrEquip: (String, Boolean, Int, Int) -> Unit,
    onListOnMarketplace: (String, Int) -> Unit,
    onBuyListing: (MarketplaceListing) -> Unit,
    onCancelListing: (String) -> Unit,
    onClaimDailyReward: () -> Unit,
    onClaimReferral: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Store", "Marketplace", "Daily & Invite")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 680.dp).fillMaxSize()) {
            WalletStatusBar(
                coins = profile.coins,
                gems = profile.gems,
                streak = profile.loginStreak,
                isOnline = isOnline
            )
            Spacer(modifier = Modifier.height(8.dp))
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, style = MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.testTag("economy_tab_$idx")
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            when (selectedTab) {
                0 -> CosmeticStoreSection(profile, strings, onPurchaseOrEquip)
                1 -> MarketplaceSection(
                    profile = profile,
                    strings = strings,
                    state = marketplaceState,
                    onListOnMarketplace = onListOnMarketplace,
                    onBuyListing = onBuyListing,
                    onCancelListing = onCancelListing
                )
                2 -> DailyAndReferralSection(profile, strings, onClaimDailyReward, onClaimReferral)
            }
        }
    }
}

@Composable
private fun CosmeticStoreSection(
    profile: UserProfile,
    strings: AppStrings,
    onPurchaseOrEquip: (String, Boolean, Int, Int) -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(strings.storeTitle, style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Unlock special directional arrow skins & tactical board themes using earned Coins and Gems.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(GameCatalog.allCosmetics) { item ->
            val owned = item.id in profile.ownedSkins
            val isBoard = item.type == CosmeticType.BOARD_THEME
            val equipped = if (isBoard) profile.equippedBoardTheme == item.id else profile.equippedArrowSkin == item.id

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = if (equipped) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(item.primaryColor.copy(alpha = 0.28f), item.accentColor.copy(alpha = 0.25f))))
                            .border(1.dp, item.primaryColor.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!isBoard) {
                            ArrowVectorGraphic(
                                direction = Direction.UP,
                                skinId = item.id
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Brush.linearGradient(listOf(item.primaryColor, item.accentColor)))
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = item.rarity,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    when {
                        equipped -> Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Equipped",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        owned -> OutlinedButton(
                            onClick = { onPurchaseOrEquip(item.id, isBoard, 0, 0) },
                            modifier = Modifier.testTag("equip_skin_${item.id}")
                        ) { Text("Equip") }
                        else -> Button(
                            onClick = { onPurchaseOrEquip(item.id, isBoard, item.coinPrice, item.gemPrice) },
                            modifier = Modifier.testTag("buy_skin_${item.id}")
                        ) {
                            val label = buildString {
                                if (item.coinPrice > 0) append("${item.coinPrice}C")
                                if (item.gemPrice > 0) {
                                    if (isNotEmpty()) append(" ")
                                    append("${item.gemPrice}G")
                                }
                            }
                            Text(label)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketplaceSection(
    profile: UserProfile,
    strings: AppStrings,
    state: UiState<List<MarketplaceListing>>,
    onListOnMarketplace: (String, Int) -> Unit,
    onBuyListing: (MarketplaceListing) -> Unit,
    onCancelListing: (String) -> Unit
) {
    var showListDialog by remember { mutableStateOf(false) }

    when (state) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> EmptyStateCard(Icons.Filled.Storefront, "Marketplace Offline", state.message)
        is UiState.Success -> {
            val listings = state.data
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.marketplaceTitle, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "Trade unlocked cosmetic blueprints with global players.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { showListDialog = true },
                            modifier = Modifier.testTag("create_listing_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sell")
                        }
                    }
                }

                if (listings.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Storefront,
                            title = "Marketplace Empty",
                            subtitle = "List one of your unlocked skin blueprints to kick off trading!"
                        )
                    }
                } else {
                    items(listings) { item ->
                        val isMine = item.sellerId == profile.userId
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
                                    Text("${item.skinName} (${item.rarity})", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Seller: ${item.sellerName} • ${item.priceCoins} Coins",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isMine) {
                                    OutlinedButton(onClick = { onCancelListing(item.id) }) {
                                        Text("Cancel")
                                    }
                                } else {
                                    Button(
                                        onClick = { onBuyListing(item) },
                                        enabled = profile.coins >= item.priceCoins,
                                        modifier = Modifier.testTag("buy_listing_${item.id}")
                                    ) {
                                        Text("Buy ${item.priceCoins}C")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showListDialog) {
        var selectedSkin by remember { mutableStateOf(profile.ownedSkins.firstOrNull() ?: "neon_cyan") }
        var priceText by remember { mutableStateOf("250") }
        AlertDialog(
            onDismissRequest = { showListDialog = false },
            title = { Text("List Cosmetic Blueprint") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Select Owned Skin:", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        profile.ownedSkins.take(3).forEach { skinId ->
                            val item = GameCatalog.allCosmetics.firstOrNull { it.id == skinId }
                            FilterChip(
                                selected = selectedSkin == skinId,
                                onClick = { selectedSkin = skinId },
                                label = { Text(item?.name ?: skinId, maxLines = 1) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("Price (50 - 50000 Coins)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val price = priceText.toIntOrNull() ?: 250
                        onListOnMarketplace(selectedSkin, price)
                        showListDialog = false
                    }
                ) { Text("List Item") }
            },
            dismissButton = {
                TextButton(onClick = { showListDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DailyAndReferralSection(
    profile: UserProfile,
    strings: AppStrings,
    onClaimDailyReward: () -> Unit,
    onClaimReferral: (String) -> Unit
) {
    val context = LocalContext.current
    val todayEpoch = (System.currentTimeMillis() / 86_400_000L).toInt()
    val canClaimToday = profile.lastDailyClaimDay != todayEpoch
    val currentDaySlot = ((profile.loginStreak) % 7).let { if (it == 0) 7 else it }
    var referralInput by remember { mutableStateOf("") }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = Color(0xFFFF6D00))
                        Text("${strings.rewardsTitle} (${profile.loginStreak}d Streak)", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(Modifier.height(10.dp))
                    GameCatalog.dailyRewards.forEach { tier ->
                        val active = tier.day == currentDaySlot
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tier.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(15.dp))
                                    Text(" ${tier.coins}", style = MaterialTheme.typography.labelLarge)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Diamond, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(15.dp))
                                    Text(" ${tier.gems}", style = MaterialTheme.typography.labelLarge)
                                }
                                if (active && !canClaimToday) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Claimed", tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onClaimDailyReward,
                        enabled = canClaimToday,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("claim_daily_reward_button")
                    ) {
                        Icon(Icons.Filled.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (canClaimToday) strings.dailyClaimReady else strings.dailyClaimed)
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Referral Community Program", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Your Code: ${profile.referralCode} • Share to invite friends or redeem a friend's code for +350 Coins & +25 Gems!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            ShareHelper.shareText(
                                context,
                                "Join me on Arrow Drift!",
                                "Solve directional puzzles with me in Arrow Drift! Use my referral code ${profile.referralCode} for +350 Coins & +25 Gems!"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Invite Friends (${profile.referralCode})")
                    }

                    if (profile.referredBy.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = referralInput,
                                onValueChange = { referralInput = it.uppercase().take(20) },
                                label = { Text("Friend's Code") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    onClaimReferral(referralInput)
                                    referralInput = ""
                                },
                                enabled = referralInput.length >= 4,
                                modifier = Modifier.testTag("claim_referral_button")
                            ) { Text("Redeem") }
                        }
                    } else {
                        Text(
                            text = "Referral redeemed: ${profile.referredBy}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF10B981)
                        )
                    }
                }
            }
        }
    }
}

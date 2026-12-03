package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "VectorPlayer",
    val avatarId: String = "cyber_fox",
    val titleBadge: String = "Vector Initiate",
    val currentLevel: Int = 1,
    val highestLevel: Int = 1,
    val totalScore: Int = 0,
    val coins: Int = 250,
    val gems: Int = 25,
    val loginStreak: Int = 1,
    val lastDailyClaimDay: Int = 0,
    val equippedArrowSkin: String = "neon_cyan",
    val equippedBoardTheme: String = "obsidian_grid",
    val ownedSkins: List<String> = listOf("neon_cyan", "obsidian_grid"),
    val totalMoves: Int = 0,
    val totalSolves: Int = 0,
    val perfectSolves: Int = 0,
    val totalSolveTimeSec: Int = 0,
    val bestCombo: Int = 0,
    val referralCode: String = "AD-0000",
    val referredBy: String? = null,
    val referralsCount: Int = 0,
    val guildId: String? = null,
    val seasonalPoints: Int = 0,
    val claimedSeasonTiers: List<Int> = emptyList(),
    val integrityDigest: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LevelProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val levelNumber: Int = 1,
    val bestMoves: Int = 1,
    val bestScore: Int = 0,
    val bestTimeSec: Int = 0,
    val stars: Int = 1,
    val solutionProof: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val avatarId: String = "cyber_fox",
    val titleBadge: String = "Vector Initiate",
    val equippedArrowSkin: String = "neon_cyan",
    val guildTag: String? = null,
    val totalScore: Int = 0,
    val highestLevel: Int = 1,
    val perfectSolves: Int = 0,
    val integrityHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatar: String = "cyber_fox",
    val category: String = "Strategy",
    val title: String = "",
    val body: String = "",
    val likesCount: Int = 0,
    val likedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Guild(
    @DocumentId val id: String = "",
    val name: String = "",
    val tag: String = "",
    val description: String = "",
    val emblemId: String = "prism_shield",
    val leaderId: String = "",
    val memberIds: List<String> = emptyList(),
    val totalGuildScore: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GuildMessage(
    @DocumentId val id: String = "",
    val guildId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderAvatar: String = "cyber_fox",
    val text: String = "",
    val memberIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MarketplaceListing(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val skinId: String = "",
    val skinName: String = "",
    val rarity: String = "Rare",
    val priceCoins: Int = 100,
    val status: String = "ACTIVE",
    val buyerId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FeedbackReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "Bug Report",
    val subject: String = "",
    val description: String = "",
    val appVersion: String = "1.0",
    val deviceModel: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- COSMETIC & PROGRESSION CATALOG ---

enum class CosmeticType { ARROW_SKIN, BOARD_THEME }

data class CosmeticItem(
    val id: String,
    val name: String,
    val description: String,
    val type: CosmeticType,
    val rarity: String,
    val coinPrice: Int,
    val gemPrice: Int,
    val primaryColor: Color,
    val accentColor: Color,
    val seasonalExclusive: Boolean = false
)

data class AvatarOption(
    val id: String,
    val label: String,
    val badgeSymbol: String,
    val tint: Color
)

data class DailyRewardTier(
    val day: Int,
    val coins: Int,
    val gems: Int,
    val label: String
)

data class SeasonalTier(
    val tier: Int,
    val pointsRequired: Int,
    val rewardName: String,
    val rewardSkinId: String?,
    val coins: Int,
    val gems: Int
)

object GameCatalog {
    val arrowSkins = listOf(
        CosmeticItem(
            id = "neon_cyan",
            name = "Neon Pulse",
            description = "Signature electric cyan tactical vectors.",
            type = CosmeticType.ARROW_SKIN,
            rarity = "Starter",
            coinPrice = 0,
            gemPrice = 0,
            primaryColor = Color(0xFF00E5FF),
            accentColor = Color(0xFF0284C7)
        ),
        CosmeticItem(
            id = "solar_flare",
            name = "Solar Flare",
            description = "Superheated amber & molten gold chevrons.",
            type = CosmeticType.ARROW_SKIN,
            rarity = "Rare",
            coinPrice = 200,
            gemPrice = 0,
            primaryColor = Color(0xFFFFB300),
            accentColor = Color(0xFFFF6D00)
        ),
        CosmeticItem(
            id = "crimson_katana",
            name = "Crimson Edge",
            description = "Sharp ruby laser blades with high-contrast core.",
            type = CosmeticType.ARROW_SKIN,
            rarity = "Rare",
            coinPrice = 350,
            gemPrice = 10,
            primaryColor = Color(0xFFFF3B6B),
            accentColor = Color(0xFFBE123C)
        ),
        CosmeticItem(
            id = "void_prism",
            name = "Void Prism",
            description = "Ultraviolet phase-shifted tactical arrows.",
            type = CosmeticType.ARROW_SKIN,
            rarity = "Epic",
            coinPrice = 600,
            gemPrice = 25,
            primaryColor = Color(0xFFA855F7),
            accentColor = Color(0xFF6366F1)
        ),
        CosmeticItem(
            id = "aurora_crystal",
            name = "Aurora Crystal",
            description = "Seasonal Frost exclusive emerald-teal prism.",
            type = CosmeticType.ARROW_SKIN,
            rarity = "Mythic",
            coinPrice = 900,
            gemPrice = 40,
            primaryColor = Color(0xFF10B981),
            accentColor = Color(0xFF2DD4BF),
            seasonalExclusive = true
        ),
        CosmeticItem(
            id = "golden_apex",
            name = "Apex Sovereign",
            description = "Championship platinum & royal gold vectors.",
            type = CosmeticType.ARROW_SKIN,
            rarity = "Mythic",
            coinPrice = 1200,
            gemPrice = 60,
            primaryColor = Color(0xFFFDE047),
            accentColor = Color(0xFFF59E0B)
        )
    )

    val boardThemes = listOf(
        CosmeticItem(
            id = "obsidian_grid",
            name = "Obsidian Matrix",
            description = "Deep midnight slate tactical board.",
            type = CosmeticType.BOARD_THEME,
            rarity = "Starter",
            coinPrice = 0,
            gemPrice = 0,
            primaryColor = Color(0xFF0F172A),
            accentColor = Color(0xFF1E293B)
        ),
        CosmeticItem(
            id = "cyber_indigo",
            name = "Cyber Indigo",
            description = "Illuminated deep indigo grid lines.",
            type = CosmeticType.BOARD_THEME,
            rarity = "Rare",
            coinPrice = 300,
            gemPrice = 15,
            primaryColor = Color(0xFF1A103D),
            accentColor = Color(0xFF4C1D95)
        ),
        CosmeticItem(
            id = "emerald_circuit",
            name = "Emerald Circuit",
            description = "Bio-digital forest circuit grid.",
            type = CosmeticType.BOARD_THEME,
            rarity = "Epic",
            coinPrice = 500,
            gemPrice = 25,
            primaryColor = Color(0xFF062822),
            accentColor = Color(0xFF047857)
        )
    )

    val allCosmetics = arrowSkins + boardThemes

    val avatars = listOf(
        AvatarOption("cyber_fox", "Cyber Fox", "FX", Color(0xFF00E5FF)),
        AvatarOption("neon_owl", "Neon Owl", "OW", Color(0xFFA855F7)),
        AvatarOption("prism_hawk", "Prism Hawk", "HK", Color(0xFFFFB300)),
        AvatarOption("void_knight", "Void Knight", "VK", Color(0xFFFF3B6B)),
        AvatarOption("solar_lynx", "Solar Lynx", "LX", Color(0xFF10B981)),
        AvatarOption("pulse_bot", "Pulse Core", "PC", Color(0xFF38BDF8))
    )

    val titles = listOf(
        "Vector Initiate",
        "Grid Tactician",
        "Chain Architect",
        "Aurora Pathfinder",
        "Apex Grandmaster"
    )

    val dailyRewards = listOf(
        DailyRewardTier(1, 100, 5, "Day 1"),
        DailyRewardTier(2, 150, 8, "Day 2"),
        DailyRewardTier(3, 220, 12, "Day 3"),
        DailyRewardTier(4, 300, 15, "Day 4"),
        DailyRewardTier(5, 420, 20, "Day 5"),
        DailyRewardTier(6, 550, 30, "Day 6"),
        DailyRewardTier(7, 1000, 60, "Day 7 Jackpot")
    )

    val seasonalTiers = listOf(
        SeasonalTier(1, 100, "Frost Boost Pack", null, 250, 10),
        SeasonalTier(2, 300, "Emerald Circuit Board", "emerald_circuit", 400, 15),
        SeasonalTier(3, 600, "Aurora Crystal Arrows", "aurora_crystal", 600, 35),
        SeasonalTier(4, 1000, "Apex Sovereign Bundle", "golden_apex", 1000, 75)
    )

    fun findSkin(id: String): CosmeticItem =
        arrowSkins.firstOrNull { it.id == id } ?: arrowSkins.first()

    fun findBoardTheme(id: String): CosmeticItem =
        boardThemes.firstOrNull { it.id == id } ?: boardThemes.first()

    fun findAvatar(id: String): AvatarOption =
        avatars.firstOrNull { it.id == id } ?: avatars.first()
}

package com.example.data.remote

import android.content.Context
import android.os.Build
import com.example.R
import com.example.data.model.CommunityPost
import com.example.data.model.FeedbackReport
import com.example.data.model.GameCatalog
import com.example.data.model.Guild
import com.example.data.model.GuildMessage
import com.example.data.model.LeaderboardEntry
import com.example.data.model.LevelProgress
import com.example.data.model.MarketplaceListing
import com.example.data.model.UserProfile
import com.example.domain.puzzle.PuzzleEngine
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max

class GameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(context.applicationContext)
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // --- USER PROFILE & CLOUD SAVE ---

    suspend fun ensureUserProfile(userId: String, defaultDisplayName: String): Result<UserProfile> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(userId = uid)
                return Result.success(existing)
            }
            val safeName = defaultDisplayName.trim().ifBlank { "VectorPlayer" }.take(32)
            val refCode = "AD-${uid.take(6).uppercase()}"
            val digest = PuzzleEngine.computeProfileIntegrityDigest(uid, 0, 1, 250, 25)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "avatarId" to "cyber_fox",
                "titleBadge" to "Vector Initiate",
                "currentLevel" to 1,
                "highestLevel" to 1,
                "totalScore" to 0,
                "coins" to 250,
                "gems" to 25,
                "loginStreak" to 1,
                "lastDailyClaimDay" to 0,
                "equippedArrowSkin" to "neon_cyan",
                "equippedBoardTheme" to "obsidian_grid",
                "ownedSkins" to listOf("neon_cyan", "obsidian_grid"),
                "totalMoves" to 0,
                "totalSolves" to 0,
                "perfectSolves" to 0,
                "totalSolveTimeSec" to 0,
                "bestCombo" to 0,
                "referralCode" to refCode,
                "referralsCount" to 0,
                "seasonalPoints" to 0,
                "claimedSeasonTiers" to emptyList<Int>(),
                "integrityDigest" to digest,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val lbPayload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "avatarId" to "cyber_fox",
                "titleBadge" to "Vector Initiate",
                "equippedArrowSkin" to "neon_cyan",
                "totalScore" to 0,
                "highestLevel" to 1,
                "perfectSolves" to 0,
                "integrityHash" to digest,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("leaderboard").document(uid).set(lbPayload).await()

            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = safeName,
                    referralCode = refCode,
                    integrityDigest = digest
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user observation blocked." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeLevelHistory(userId: String): Flow<List<LevelProgress>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/level_history"
        emitAll(
            db.collection("users").document(uid).collection("level_history")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LevelProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.levelNumber }
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun recordLevelCompletion(
        profile: UserProfile,
        levelNumber: Int,
        movesUsed: Int,
        elapsedSec: Int,
        stars: Int,
        scoreEarned: Int,
        bestCombo: Int,
        coinsEarned: Int,
        gemsEarned: Int,
        seasonalEarned: Int,
        solutionProof: String,
        guildTag: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val userPath = "users/$uid"
        return try {
            val newHighest = max(profile.highestLevel, (levelNumber + 1).coerceAtMost(500))
            val newCurrent = (levelNumber + 1).coerceAtMost(500)
            val newTotalScore = (profile.totalScore + scoreEarned).coerceAtMost(10_000_000)
            val newCoins = (profile.coins + coinsEarned).coerceAtMost(1_000_000)
            val newGems = (profile.gems + gemsEarned).coerceAtMost(100_000)
            val newPerfect = profile.perfectSolves + if (stars == 3) 1 else 0
            val newBestCombo = max(profile.bestCombo, bestCombo).coerceAtMost(1000)
            val newDigest = PuzzleEngine.computeProfileIntegrityDigest(
                uid, newTotalScore, newHighest, newCoins, newGems
            )

            db.collection("users").document(uid).update(
                mapOf(
                    "currentLevel" to newCurrent,
                    "highestLevel" to newHighest,
                    "totalScore" to newTotalScore,
                    "coins" to newCoins,
                    "gems" to newGems,
                    "totalMoves" to profile.totalMoves + movesUsed,
                    "totalSolves" to profile.totalSolves + 1,
                    "perfectSolves" to newPerfect,
                    "totalSolveTimeSec" to profile.totalSolveTimeSec + elapsedSec.coerceAtLeast(1),
                    "bestCombo" to newBestCombo,
                    "seasonalPoints" to (profile.seasonalPoints + seasonalEarned).coerceAtMost(1_000_000),
                    "integrityDigest" to newDigest,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val levelDocRef = db.collection("users").document(uid)
                .collection("level_history").document("level_$levelNumber")
            val existingLevelSnap = levelDocRef.get().await()
            if (existingLevelSnap.exists()) {
                val prevMoves = (existingLevelSnap.getLong("bestMoves") ?: 999L).toInt()
                val prevScore = (existingLevelSnap.getLong("bestScore") ?: 0L).toInt()
                val prevTime = (existingLevelSnap.getLong("bestTimeSec") ?: 999L).toInt()
                val prevStars = (existingLevelSnap.getLong("stars") ?: 1L).toInt()
                levelDocRef.update(
                    mapOf(
                        "bestMoves" to kotlin.math.min(prevMoves, movesUsed).coerceAtLeast(1),
                        "bestScore" to max(prevScore, scoreEarned),
                        "bestTimeSec" to kotlin.math.min(prevTime, elapsedSec).coerceAtLeast(0),
                        "stars" to max(prevStars, stars),
                        "solutionProof" to solutionProof,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                levelDocRef.set(
                    mapOf(
                        "userId" to uid,
                        "levelNumber" to levelNumber,
                        "bestMoves" to movesUsed.coerceAtLeast(1),
                        "bestScore" to scoreEarned,
                        "bestTimeSec" to elapsedSec.coerceAtLeast(0),
                        "stars" to stars.coerceIn(1, 3),
                        "solutionProof" to solutionProof,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            syncLeaderboardEntry(
                uid = uid,
                displayName = profile.displayName,
                avatarId = profile.avatarId,
                titleBadge = profile.titleBadge,
                equippedArrowSkin = profile.equippedArrowSkin,
                guildTag = guildTag,
                totalScore = newTotalScore,
                highestLevel = newHighest,
                perfectSolves = newPerfect,
                integrityHash = newDigest
            )

            // Contribute score to user's guild if joined
            val gId = profile.guildId
            if (!gId.isNullOrBlank()) {
                try {
                    db.collection("guilds").document(gId).update(
                        mapOf(
                            "totalGuildScore" to FieldValue.increment(scoreEarned.toLong()),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (_: Exception) {
                    // Guild might have been disbanded; ignore non-critical sync error
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userPath)
            Result.failure(e)
        }
    }

    private suspend fun syncLeaderboardEntry(
        uid: String,
        displayName: String,
        avatarId: String,
        titleBadge: String,
        equippedArrowSkin: String,
        guildTag: String?,
        totalScore: Int,
        highestLevel: Int,
        perfectSolves: Int,
        integrityHash: String
    ) {
        val ref = db.collection("leaderboard").document(uid)
        val snap = ref.get().await()
        if (snap.exists()) {
            val updateMap = mutableMapOf<String, Any?>(
                "displayName" to displayName,
                "avatarId" to avatarId,
                "titleBadge" to titleBadge,
                "equippedArrowSkin" to equippedArrowSkin,
                "guildTag" to guildTag?.take(10),
                "totalScore" to totalScore,
                "highestLevel" to highestLevel,
                "perfectSolves" to perfectSolves,
                "integrityHash" to integrityHash,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            ref.update(updateMap).await()
        } else {
            val createMap = mutableMapOf<String, Any?>(
                "userId" to uid,
                "displayName" to displayName,
                "avatarId" to avatarId,
                "titleBadge" to titleBadge,
                "equippedArrowSkin" to equippedArrowSkin,
                "guildTag" to guildTag?.take(10),
                "totalScore" to totalScore,
                "highestLevel" to highestLevel,
                "perfectSolves" to perfectSolves,
                "integrityHash" to integrityHash,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            ref.set(createMap).await()
        }
    }

    suspend fun updateProfileCustomization(
        profile: UserProfile,
        displayName: String,
        avatarId: String,
        titleBadge: String,
        guildTag: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = displayName.trim().take(40)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Name cannot be empty"))
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "avatarId" to avatarId,
                    "titleBadge" to titleBadge,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncLeaderboardEntry(
                uid = uid,
                displayName = cleanName,
                avatarId = avatarId,
                titleBadge = titleBadge,
                equippedArrowSkin = profile.equippedArrowSkin,
                guildTag = guildTag,
                totalScore = profile.totalScore,
                highestLevel = profile.highestLevel,
                perfectSolves = profile.perfectSolves,
                integrityHash = profile.integrityDigest.ifBlank {
                    PuzzleEngine.computeProfileIntegrityDigest(
                        uid, profile.totalScore, profile.highestLevel, profile.coins, profile.gems
                    )
                }
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun claimDailyReward(profile: UserProfile, todayEpochDay: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (profile.lastDailyClaimDay == todayEpochDay) {
            return Result.failure(IllegalStateException("Daily reward already claimed today"))
        }
        val nextStreak = if (profile.lastDailyClaimDay == todayEpochDay - 1) {
            profile.loginStreak + 1
        } else {
            1
        }.coerceIn(1, 3650)
        val tierIdx = ((nextStreak - 1) % GameCatalog.dailyRewards.size)
        val tier = GameCatalog.dailyRewards[tierIdx]
        val newCoins = (profile.coins + tier.coins).coerceAtMost(1_000_000)
        val newGems = (profile.gems + tier.gems).coerceAtMost(100_000)
        val newDigest = PuzzleEngine.computeProfileIntegrityDigest(
            uid, profile.totalScore, profile.highestLevel, newCoins, newGems
        )
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to newCoins,
                    "gems" to newGems,
                    "loginStreak" to nextStreak,
                    "lastDailyClaimDay" to todayEpochDay,
                    "integrityDigest" to newDigest,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun purchaseAndEquipCosmetic(
        profile: UserProfile,
        skinId: String,
        isBoardTheme: Boolean,
        coinCost: Int,
        gemCost: Int,
        guildTag: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val alreadyOwned = skinId in profile.ownedSkins
        if (!alreadyOwned && (profile.coins < coinCost || profile.gems < gemCost)) {
            return Result.failure(IllegalStateException("Insufficient coins or gems"))
        }
        val newCoins = if (alreadyOwned) profile.coins else profile.coins - coinCost
        val newGems = if (alreadyOwned) profile.gems else profile.gems - gemCost
        val newOwned = if (alreadyOwned) profile.ownedSkins else (profile.ownedSkins + skinId).distinct().take(50)
        val newArrowSkin = if (!isBoardTheme) skinId else profile.equippedArrowSkin
        val newBoardTheme = if (isBoardTheme) skinId else profile.equippedBoardTheme
        val newDigest = PuzzleEngine.computeProfileIntegrityDigest(
            uid, profile.totalScore, profile.highestLevel, newCoins, newGems
        )
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to newCoins,
                    "gems" to newGems,
                    "ownedSkins" to newOwned,
                    "equippedArrowSkin" to newArrowSkin,
                    "equippedBoardTheme" to newBoardTheme,
                    "integrityDigest" to newDigest,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (!isBoardTheme) {
                syncLeaderboardEntry(
                    uid = uid,
                    displayName = profile.displayName,
                    avatarId = profile.avatarId,
                    titleBadge = profile.titleBadge,
                    equippedArrowSkin = newArrowSkin,
                    guildTag = guildTag,
                    totalScore = profile.totalScore,
                    highestLevel = profile.highestLevel,
                    perfectSolves = profile.perfectSolves,
                    integrityHash = newDigest
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun claimSeasonTier(profile: UserProfile, tierIndex: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val tier = GameCatalog.seasonalTiers.firstOrNull { it.tier == tierIndex }
            ?: return Result.failure(IllegalArgumentException("Invalid tier"))
        if (profile.seasonalPoints < tier.pointsRequired) {
            return Result.failure(IllegalStateException("Not enough seasonal points"))
        }
        if (tierIndex in profile.claimedSeasonTiers) {
            return Result.failure(IllegalStateException("Tier already claimed"))
        }
        val newCoins = (profile.coins + tier.coins).coerceAtMost(1_000_000)
        val newGems = (profile.gems + tier.gems).coerceAtMost(100_000)
        val newOwned = if (tier.rewardSkinId != null) {
            (profile.ownedSkins + tier.rewardSkinId).distinct().take(50)
        } else {
            profile.ownedSkins
        }
        val newTiers = (profile.claimedSeasonTiers + tierIndex).distinct().take(20)
        val newDigest = PuzzleEngine.computeProfileIntegrityDigest(
            uid, profile.totalScore, profile.highestLevel, newCoins, newGems
        )
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to newCoins,
                    "gems" to newGems,
                    "ownedSkins" to newOwned,
                    "claimedSeasonTiers" to newTiers,
                    "integrityDigest" to newDigest,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    // --- LEADERBOARD ---

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection(path)
                .whereGreaterThanOrEqualTo("totalScore", 0)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.totalScore }
                        .take(50)
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    // --- COMMUNITY FORUM ---

    fun observeCommunityPosts(): Flow<List<CommunityPost>> = flow {
        requireUserId()
        val path = "community_posts"
        emitAll(
            db.collection(path)
                .whereGreaterThanOrEqualTo("likesCount", 0)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommunityPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createCommunityPost(
        profile: UserProfile,
        category: String,
        title: String,
        body: String
    ): Result<Unit> {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.length !in 3..80 || cleanBody.length !in 3..600) {
            return Result.failure(IllegalArgumentException("Title (3-80 chars) and message (3-600 chars) required."))
        }
        return try {
            val uid = requireUserId()
            val ref = db.collection("community_posts").document()
            ref.set(
                mapOf(
                    "authorId" to uid,
                    "authorName" to profile.displayName.take(40),
                    "authorAvatar" to profile.avatarId,
                    "category" to category,
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "likesCount" to 0,
                    "likedBy" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "community_posts")
            Result.failure(e)
        }
    }

    suspend fun togglePostLike(post: CommunityPost): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (post.id.isBlank()) return Result.failure(IllegalArgumentException("Invalid post"))
        val alreadyLiked = uid in post.likedBy
        val newLikedBy = if (alreadyLiked) {
            post.likedBy - uid
        } else {
            (post.likedBy + uid).distinct().take(200)
        }
        val newLikesCount = newLikedBy.size
        return try {
            db.collection("community_posts").document(post.id).update(
                mapOf(
                    "likesCount" to newLikesCount,
                    "likedBy" to newLikedBy,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "community_posts/${post.id}")
            Result.failure(e)
        }
    }

    // --- GUILDS & REAL-TIME GUILD CHAT ---

    fun observeGuilds(): Flow<List<Guild>> = flow {
        requireUserId()
        val path = "guilds"
        emitAll(
            db.collection(path)
                .whereGreaterThanOrEqualTo("totalGuildScore", 0)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Guild::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.totalGuildScore }
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createGuild(
        profile: UserProfile,
        name: String,
        tag: String,
        description: String
    ): Result<String> {
        val cleanName = name.trim()
        val cleanTag = tag.trim().uppercase().take(6)
        val cleanDesc = description.trim().take(200)
        if (cleanName.length !in 3..40 || cleanTag.length !in 2..6) {
            return Result.failure(IllegalArgumentException("Guild name (3-40) and tag (2-6) required."))
        }
        return try {
            val uid = requireUserId()
            val ref = db.collection("guilds").document()
            ref.set(
                mapOf(
                    "name" to cleanName,
                    "tag" to cleanTag,
                    "description" to cleanDesc,
                    "emblemId" to "prism_shield",
                    "leaderId" to uid,
                    "memberIds" to listOf(uid),
                    "totalGuildScore" to profile.totalScore,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("users").document(uid).update(
                mapOf(
                    "guildId" to ref.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "guilds")
            Result.failure(e)
        }
    }

    suspend fun joinGuild(profile: UserProfile, guild: Guild): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid in guild.memberIds) return Result.success(Unit)
        if (guild.memberIds.size >= 30) return Result.failure(IllegalStateException("Guild is full"))
        val newMembers = (guild.memberIds + uid).distinct()
        return try {
            db.collection("guilds").document(guild.id).update(
                mapOf(
                    "memberIds" to newMembers,
                    "totalGuildScore" to guild.totalGuildScore + profile.totalScore,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("users").document(uid).update(
                mapOf(
                    "guildId" to guild.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "guilds/${guild.id}")
            Result.failure(e)
        }
    }

    fun observeGuildMessages(guildId: String, currentUserId: String): Flow<List<GuildMessage>> = flow {
        val uid = requireUserId()
        check(uid == currentUserId)
        val path = "guilds/$guildId/messages"
        emitAll(
            db.collection("guilds").document(guildId).collection("messages")
                .whereArrayContains("memberIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GuildMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendGuildMessage(
        profile: UserProfile,
        guild: Guild,
        text: String
    ): Result<Unit> {
        val cleanText = text.trim()
        if (cleanText.isEmpty() || cleanText.length > 300) {
            return Result.failure(IllegalArgumentException("Message must be 1-300 chars"))
        }
        return try {
            val uid = requireUserId()
            val ref = db.collection("guilds").document(guild.id).collection("messages").document()
            ref.set(
                mapOf(
                    "guildId" to guild.id,
                    "senderId" to uid,
                    "senderName" to profile.displayName.take(40),
                    "senderAvatar" to profile.avatarId,
                    "text" to cleanText,
                    "memberIds" to guild.memberIds.take(30),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "guilds/${guild.id}/messages")
            Result.failure(e)
        }
    }

    // --- MARKETPLACE ---

    fun observeMarketplaceListings(): Flow<List<MarketplaceListing>> = flow {
        requireUserId()
        val path = "marketplace"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "ACTIVE")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MarketplaceListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createMarketplaceListing(
        profile: UserProfile,
        skinId: String,
        priceCoins: Int
    ): Result<Unit> {
        val item = GameCatalog.allCosmetics.firstOrNull { it.id == skinId }
            ?: return Result.failure(IllegalArgumentException("Unknown skin"))
        if (skinId !in profile.ownedSkins) {
            return Result.failure(IllegalStateException("You can only trade blueprints for owned skins"))
        }
        if (priceCoins !in 50..50000) {
            return Result.failure(IllegalArgumentException("Price must be between 50 and 50,000 coins"))
        }
        return try {
            val uid = requireUserId()
            val ref = db.collection("marketplace").document()
            ref.set(
                mapOf(
                    "sellerId" to uid,
                    "sellerName" to profile.displayName.take(40),
                    "skinId" to item.id,
                    "skinName" to item.name.take(40),
                    "rarity" to if (item.rarity == "Starter") "Rare" else item.rarity,
                    "priceCoins" to priceCoins,
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "marketplace")
            Result.failure(e)
        }
    }

    suspend fun buyMarketplaceListing(profile: UserProfile, listing: MarketplaceListing): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (listing.sellerId == uid) return Result.failure(IllegalStateException("Cannot buy your own listing"))
        if (profile.coins < listing.priceCoins) {
            return Result.failure(IllegalStateException("Not enough coins"))
        }
        return try {
            db.collection("marketplace").document(listing.id).update(
                mapOf(
                    "status" to "SOLD",
                    "buyerId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val newCoins = profile.coins - listing.priceCoins
            val newOwned = (profile.ownedSkins + listing.skinId).distinct().take(50)
            val newDigest = PuzzleEngine.computeProfileIntegrityDigest(
                uid, profile.totalScore, profile.highestLevel, newCoins, profile.gems
            )
            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to newCoins,
                    "ownedSkins" to newOwned,
                    "integrityDigest" to newDigest,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "marketplace/${listing.id}")
            Result.failure(e)
        }
    }

    suspend fun cancelMarketplaceListing(listingId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("marketplace").document(listingId).update(
                mapOf(
                    "status" to "CANCELLED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "marketplace/$listingId")
            Result.failure(e)
        }
    }

    // --- FEEDBACK & BUG REPORTS ---

    fun observeMyFeedbackReports(userId: String): Flow<List<FeedbackReport>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "feedback_reports"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FeedbackReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitFeedbackReport(
        category: String,
        subject: String,
        description: String
    ): Result<Unit> {
        val cleanSub = subject.trim()
        val cleanDesc = description.trim()
        if (cleanSub.length !in 3..80 || cleanDesc.length !in 5..800) {
            return Result.failure(IllegalArgumentException("Subject (3-80) and details (5-800) required"))
        }
        return try {
            val uid = requireUserId()
            val ref = db.collection("feedback_reports").document()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "category" to category,
                    "subject" to cleanSub,
                    "description" to cleanDesc,
                    "appVersion" to "1.0",
                    "deviceModel" to "${Build.MANUFACTURER} ${Build.MODEL}".take(60),
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "feedback_reports")
            Result.failure(e)
        }
    }

    // --- REFERRAL SYSTEM ---

    suspend fun claimReferralCode(profile: UserProfile, code: String): Result<Unit> {
        val cleanCode = code.trim().uppercase()
        if (cleanCode.length !in 4..20) {
            return Result.failure(IllegalArgumentException("Enter a valid referral code (4-20 chars)"))
        }
        if (cleanCode == profile.referralCode) {
            return Result.failure(IllegalArgumentException("Cannot claim your own referral code"))
        }
        if (!profile.referredBy.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Referral bonus already claimed"))
        }
        return try {
            val uid = requireUserId()
            db.collection("referral_claims").document(uid).set(
                mapOf(
                    "claimerId" to uid,
                    "referrerCode" to cleanCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val newCoins = (profile.coins + 350).coerceAtMost(1_000_000)
            val newGems = (profile.gems + 25).coerceAtMost(100_000)
            val newDigest = PuzzleEngine.computeProfileIntegrityDigest(
                uid, profile.totalScore, profile.highestLevel, newCoins, newGems
            )
            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to newCoins,
                    "gems" to newGems,
                    "referredBy" to cleanCode,
                    "integrityDigest" to newDigest,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "referral_claims")
            Result.failure(e)
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    companion object {
        fun createConfiguredFirestore(context: Context): FirebaseFirestore {
            val dbId = context.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(dbId)
            try {
                instance.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                }
            } catch (_: Exception) {
                // Settings already initialized
            }
            return instance
        }
    }
}

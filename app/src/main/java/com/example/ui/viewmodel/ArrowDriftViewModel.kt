package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.PreferencesManager
import com.example.data.model.CommunityPost
import com.example.data.model.FeedbackReport
import com.example.data.model.GameCatalog
import com.example.data.model.Guild
import com.example.data.model.GuildMessage
import com.example.data.model.LeaderboardEntry
import com.example.data.model.LevelProgress
import com.example.data.model.MarketplaceListing
import com.example.data.model.UserProfile
import com.example.data.remote.GameRepository
import com.example.domain.puzzle.CellContent
import com.example.domain.puzzle.MoveStep
import com.example.domain.puzzle.PuzzleBoard
import com.example.domain.puzzle.PuzzleEngine
import com.example.ui.theme.ThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class GameSessionState(
    val board: PuzzleBoard = PuzzleEngine.generateLevel(1),
    val undoStack: List<PuzzleBoard> = emptyList(),
    val moveHistory: List<MoveStep> = emptyList(),
    val movesUsed: Int = 0,
    val misTaps: Int = 0,
    val elapsedSec: Int = 0,
    val currentCombo: Int = 0,
    val bestCombo: Int = 0,
    val goldenCleared: Int = 0,
    val hintCell: Pair<Int, Int>? = null,
    val blockedCell: Pair<Int, Int>? = null,
    val victorySummary: VictorySummary? = null,
    val tutorialStep: Int = 0,
    val showTutorialOverlay: Boolean = false
)

data class VictorySummary(
    val levelNumber: Int,
    val movesUsed: Int,
    val parMoves: Int,
    val elapsedSec: Int,
    val stars: Int,
    val scoreEarned: Int,
    val coinsEarned: Int,
    val gemsEarned: Int,
    val seasonalEarned: Int
)

class ArrowDriftViewModel(
    private val repository: GameRepository,
    private val preferencesManager: PreferencesManager,
    private val currentUserId: String,
    initialDisplayName: String
) : ViewModel() {

    private val _session = MutableStateFlow(GameSessionState())
    val session: StateFlow<GameSessionState> = _session.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val preferences: StateFlow<AppPreferences> = preferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppPreferences())

    val cachedProfile: StateFlow<UserProfile?> = preferencesManager.cachedProfileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val profileState: StateFlow<UiState<UserProfile>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            if (profile != null) {
                preferencesManager.cacheUserProfile(profile)
                UiState.Success(profile)
            } else {
                UiState.Loading
            }
        }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            val fallback = cachedProfile.value
            if (fallback != null) {
                emit(UiState.Success(fallback))
            } else {
                emit(UiState.Error((fsErr ?: error).message ?: "Failed to load profile"))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val levelHistory: StateFlow<List<LevelProgress>> = repository.observeLevelHistory(currentUserId)
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard()
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Unable to load leaderboard"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val communityPosts: StateFlow<UiState<List<CommunityPost>>> = repository.observeCommunityPosts()
        .map<List<CommunityPost>, UiState<List<CommunityPost>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Unable to load forum"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val guildsState: StateFlow<UiState<List<Guild>>> = repository.observeGuilds()
        .map<List<Guild>, UiState<List<Guild>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Unable to load guilds"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeGuildMessages: StateFlow<List<GuildMessage>> = profileState
        .flatMapLatest { state ->
            val guildId = (state as? UiState.Success)?.data?.guildId
            if (guildId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeGuildMessages(guildId, currentUserId)
                    .catch { error ->
                        val fsErr = unwrapFirestoreError(error)
                        if (fsErr == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val marketplaceState: StateFlow<UiState<List<MarketplaceListing>>> = repository.observeMarketplaceListings()
        .map<List<MarketplaceListing>, UiState<List<MarketplaceListing>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Unable to load marketplace"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myFeedbackReports: StateFlow<List<FeedbackReport>> = repository.observeMyFeedbackReports(currentUserId)
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            val ensure = repository.ensureUserProfile(currentUserId, initialDisplayName)
            ensure.onSuccess { prof ->
                preferencesManager.cacheUserProfile(prof)
                loadLevel(prof.currentLevel.coerceAtLeast(1))
            }
        }
        viewModelScope.launch {
            val prefs = preferencesManager.preferencesFlow
            prefs.collect { appPrefs ->
                if (!appPrefs.tutorialCompleted && _session.value.board.levelNumber == 1 && _session.value.movesUsed == 0) {
                    _session.update { it.copy(showTutorialOverlay = true) }
                }
            }
        }
        // Puzzle timer loop
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val s = _session.value
                if (s.victorySummary == null && !s.showTutorialOverlay) {
                    _session.update { it.copy(elapsedSec = it.elapsedSec + 1) }
                }
            }
        }
    }

    fun loadLevel(levelNumber: Int) {
        val board = PuzzleEngine.generateLevel(levelNumber)
        _session.update {
            it.copy(
                board = board,
                undoStack = emptyList(),
                moveHistory = emptyList(),
                movesUsed = 0,
                misTaps = 0,
                elapsedSec = 0,
                currentCombo = 0,
                bestCombo = 0,
                goldenCleared = 0,
                hintCell = null,
                blockedCell = null,
                victorySummary = null
            )
        }
    }

    fun onCellTapped(
        row: Int,
        col: Int,
        onArrowLaunched: (combo: Int) -> Unit,
        onBlocked: () -> Unit,
        onVictory: () -> Unit
    ) {
        val current = _session.value
        if (current.victorySummary != null) return
        val cell = current.board.cells.getOrNull(row)?.getOrNull(col) as? CellContent.Arrow ?: return

        val launched = PuzzleEngine.launchArrow(current.board, row, col)
        if (launched == null) {
            onBlocked()
            _session.update {
                it.copy(
                    misTaps = it.misTaps + 1,
                    currentCombo = 0,
                    blockedCell = row to col
                )
            }
            viewModelScope.launch {
                delay(280L)
                _session.update { if (it.blockedCell == (row to col)) it.copy(blockedCell = null) else it }
            }
            return
        }

        val (nextBoard, clearedArrow) = launched
        val nextCombo = current.currentCombo + 1
        val nextBestCombo = maxOf(current.bestCombo, nextCombo)
        val nextMoves = current.movesUsed + 1
        val nextGolden = current.goldenCleared + if (clearedArrow.isGoldenBonus) 1 else 0
        val nextHistory = current.moveHistory + MoveStep(row, col, cell.direction)

        onArrowLaunched(nextCombo)

        val remaining = PuzzleEngine.remainingArrowsCount(nextBoard)
        if (remaining == 0) {
            onVictory()
            val stars = PuzzleEngine.calculateStars(current.board.parMoves, nextMoves)
            val scoreEarned = PuzzleEngine.calculateScore(
                levelNumber = current.board.levelNumber,
                parMoves = current.board.parMoves,
                movesUsed = nextMoves,
                elapsedSec = current.elapsedSec,
                bestCombo = nextBestCombo,
                goldenCleared = nextGolden
            )
            val coinsEarned = 35 + stars * 15 + nextGolden * 30
            val gemsEarned = if (stars == 3) 3 else 1
            val seasonalEarned = 25 + stars * 10
            val summary = VictorySummary(
                levelNumber = current.board.levelNumber,
                movesUsed = nextMoves,
                parMoves = current.board.parMoves,
                elapsedSec = current.elapsedSec,
                stars = stars,
                scoreEarned = scoreEarned,
                coinsEarned = coinsEarned,
                gemsEarned = gemsEarned,
                seasonalEarned = seasonalEarned
            )

            _session.update {
                it.copy(
                    board = nextBoard,
                    undoStack = it.undoStack + current.board,
                    moveHistory = nextHistory,
                    movesUsed = nextMoves,
                    currentCombo = nextCombo,
                    bestCombo = nextBestCombo,
                    goldenCleared = nextGolden,
                    hintCell = null,
                    blockedCell = null,
                    victorySummary = summary
                )
            }
            if (current.showTutorialOverlay) {
                completeTutorial()
            }
            persistVictory(summary, nextHistory)
        } else {
            _session.update {
                it.copy(
                    board = nextBoard,
                    undoStack = it.undoStack + current.board,
                    moveHistory = nextHistory,
                    movesUsed = nextMoves,
                    currentCombo = nextCombo,
                    bestCombo = nextBestCombo,
                    goldenCleared = nextGolden,
                    hintCell = null,
                    blockedCell = null
                )
            }
        }
    }

    private fun persistVictory(summary: VictorySummary, history: List<MoveStep>) {
        val profile = currentProfileOrNull() ?: return
        val proof = PuzzleEngine.computeSolutionProof(
            userId = currentUserId,
            levelNumber = summary.levelNumber,
            movesUsed = summary.movesUsed,
            elapsedSec = summary.elapsedSec,
            moveHistory = history
        )
        val guildTag = currentGuildTag(profile.guildId)
        viewModelScope.launch {
            val result = repository.recordLevelCompletion(
                profile = profile,
                levelNumber = summary.levelNumber,
                movesUsed = summary.movesUsed,
                elapsedSec = summary.elapsedSec,
                stars = summary.stars,
                scoreEarned = summary.scoreEarned,
                bestCombo = _session.value.bestCombo,
                coinsEarned = summary.coinsEarned,
                gemsEarned = summary.gemsEarned,
                seasonalEarned = summary.seasonalEarned,
                solutionProof = proof,
                guildTag = guildTag
            )
            result.onFailure {
                _bannerMessage.value = "Saved locally — cloud sync queued"
            }
        }
    }

    fun undoMove() {
        val s = _session.value
        if (s.undoStack.isEmpty() || s.victorySummary != null) return
        val prev = s.undoStack.last()
        _session.update {
            it.copy(
                board = prev,
                undoStack = it.undoStack.dropLast(1),
                moveHistory = it.moveHistory.dropLast(1),
                currentCombo = 0,
                hintCell = null
            )
        }
    }

    fun restartLevel() {
        loadLevel(_session.value.board.levelNumber)
    }

    fun showHint() {
        val hint = PuzzleEngine.findHintMove(_session.value.board)
        _session.update { it.copy(hintCell = hint) }
    }

    fun launchTutorial() {
        loadLevel(1)
        _session.update { it.copy(showTutorialOverlay = true, tutorialStep = 0) }
    }

    fun advanceTutorialStep() {
        val step = _session.value.tutorialStep
        if (step >= 2) {
            completeTutorial()
        } else {
            _session.update { it.copy(tutorialStep = step + 1) }
        }
    }

    fun completeTutorial() {
        _session.update { it.copy(showTutorialOverlay = false) }
        viewModelScope.launch { preferencesManager.setTutorialCompleted(true) }
    }

    fun claimDailyReward() {
        val profile = currentProfileOrNull() ?: return
        val today = (System.currentTimeMillis() / 86_400_000L).toInt()
        viewModelScope.launch {
            _isBusy.value = true
            repository.claimDailyReward(profile, today)
                .onSuccess { _bannerMessage.value = "Daily streak reward claimed!" }
                .onFailure { _bannerMessage.value = it.message ?: "Already claimed today" }
            _isBusy.value = false
        }
    }

    fun purchaseOrEquipCosmetic(skinId: String, isBoardTheme: Boolean, coinCost: Int, gemCost: Int) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.purchaseAndEquipCosmetic(
                profile = profile,
                skinId = skinId,
                isBoardTheme = isBoardTheme,
                coinCost = coinCost,
                gemCost = gemCost,
                guildTag = currentGuildTag(profile.guildId)
            ).onSuccess {
                _bannerMessage.value = "Equipped ${GameCatalog.allCosmetics.firstOrNull { it.id == skinId }?.name ?: skinId}!"
            }.onFailure {
                _bannerMessage.value = it.message ?: "Unable to unlock cosmetic"
            }
            _isBusy.value = false
        }
    }

    fun claimSeasonTier(tierIndex: Int) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.claimSeasonTier(profile, tierIndex)
                .onSuccess { _bannerMessage.value = "Seasonal reward unlocked!" }
                .onFailure { _bannerMessage.value = it.message ?: "Unable to claim tier" }
            _isBusy.value = false
        }
    }

    fun saveProfileCustomization(displayName: String, avatarId: String, titleBadge: String) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfileCustomization(
                profile = profile,
                displayName = displayName,
                avatarId = avatarId,
                titleBadge = titleBadge,
                guildTag = currentGuildTag(profile.guildId)
            ).onSuccess {
                _bannerMessage.value = "Profile synced to cloud!"
            }.onFailure {
                _bannerMessage.value = it.message ?: "Profile update failed"
            }
            _isBusy.value = false
        }
    }

    fun createForumPost(category: String, title: String, body: String) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.createCommunityPost(profile, category, title, body)
                .onSuccess { _bannerMessage.value = "Posted to community forum!" }
                .onFailure { _bannerMessage.value = it.message ?: "Post failed" }
            _isBusy.value = false
        }
    }

    fun togglePostLike(post: CommunityPost) {
        viewModelScope.launch {
            repository.togglePostLike(post)
                .onFailure { _bannerMessage.value = it.message }
        }
    }

    fun createGuild(name: String, tag: String, description: String) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.createGuild(profile, name, tag, description)
                .onSuccess { _bannerMessage.value = "Guild created!" }
                .onFailure { _bannerMessage.value = it.message ?: "Failed to create guild" }
            _isBusy.value = false
        }
    }

    fun joinGuild(guild: Guild) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.joinGuild(profile, guild)
                .onSuccess { _bannerMessage.value = "Joined [${guild.tag}] ${guild.name}!" }
                .onFailure { _bannerMessage.value = it.message ?: "Failed to join guild" }
            _isBusy.value = false
        }
    }

    fun sendGuildMessage(guild: Guild, text: String) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.sendGuildMessage(profile, guild, text)
                .onFailure { _bannerMessage.value = it.message }
        }
    }

    fun listSkinOnMarketplace(skinId: String, priceCoins: Int) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.createMarketplaceListing(profile, skinId, priceCoins)
                .onSuccess { _bannerMessage.value = "Blueprint listed on marketplace!" }
                .onFailure { _bannerMessage.value = it.message ?: "Listing failed" }
            _isBusy.value = false
        }
    }

    fun buyMarketplaceListing(listing: MarketplaceListing) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.buyMarketplaceListing(profile, listing)
                .onSuccess { _bannerMessage.value = "Purchased ${listing.skinName}!" }
                .onFailure { _bannerMessage.value = it.message ?: "Purchase failed" }
            _isBusy.value = false
        }
    }

    fun cancelMarketplaceListing(listingId: String) {
        viewModelScope.launch {
            repository.cancelMarketplaceListing(listingId)
                .onSuccess { _bannerMessage.value = "Listing cancelled" }
                .onFailure { _bannerMessage.value = it.message }
        }
    }

    fun submitFeedback(category: String, subject: String, description: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitFeedbackReport(category, subject, description)
                .onSuccess { _bannerMessage.value = "Feedback submitted! Thank you." }
                .onFailure { _bannerMessage.value = it.message ?: "Submit failed" }
            _isBusy.value = false
        }
    }

    fun claimReferral(code: String) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.claimReferralCode(profile, code)
                .onSuccess { _bannerMessage.value = "Referral bonus +350 Coins & +25 Gems!" }
                .onFailure { _bannerMessage.value = it.message ?: "Invalid referral code" }
            _isBusy.value = false
        }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferencesManager.setThemeMode(mode) }
    fun setMusicEnabled(enabled: Boolean) = viewModelScope.launch { preferencesManager.setMusicEnabled(enabled) }
    fun setMusicVolume(vol: Float) = viewModelScope.launch { preferencesManager.setMusicVolume(vol) }
    fun setSfxEnabled(enabled: Boolean) = viewModelScope.launch { preferencesManager.setSfxEnabled(enabled) }
    fun setSfxVolume(vol: Float) = viewModelScope.launch { preferencesManager.setSfxVolume(vol) }
    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch { preferencesManager.setHapticsEnabled(enabled) }
    fun setHighContrast(enabled: Boolean) = viewModelScope.launch { preferencesManager.setHighContrastMode(enabled) }
    fun setReducedMotion(enabled: Boolean) = viewModelScope.launch { preferencesManager.setReducedMotion(enabled) }
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { preferencesManager.setNotificationsEnabled(enabled) }
    fun setLanguage(code: String) = viewModelScope.launch { preferencesManager.setLanguageCode(code) }
    fun showBanner(message: String) { _bannerMessage.value = message }
    fun clearBanner() { _bannerMessage.value = null }

    fun currentProfileOrNull(): UserProfile? =
        (profileState.value as? UiState.Success)?.data ?: cachedProfile.value

    private fun currentGuildTag(guildId: String?): String? {
        if (guildId.isNullOrBlank()) return null
        val guilds = (guildsState.value as? UiState.Success)?.data ?: return null
        return guilds.firstOrNull { it.id == guildId }?.tag
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }
}

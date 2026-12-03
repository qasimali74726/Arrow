package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.UserProfile
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "arrow_drift_prefs")

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val musicEnabled: Boolean = true,
    val musicVolume: Float = 0.55f,
    val sfxEnabled: Boolean = true,
    val sfxVolume: Float = 0.8f,
    val hapticsEnabled: Boolean = true,
    val highContrastMode: Boolean = false,
    val reducedMotion: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val dailyReminderHour: Int = 19,
    val languageCode: String = "en",
    val tutorialCompleted: Boolean = false,
    val localBestLevel: Int = 1
)

class PreferencesManager(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SFX_ENABLED = booleanPreferencesKey("sfx_enabled")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DAILY_REMINDER_HOUR = intPreferencesKey("daily_reminder_hour")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val TUTORIAL_COMPLETED = booleanPreferencesKey("tutorial_completed")
        val LOCAL_BEST_LEVEL = intPreferencesKey("local_best_level")
        val CACHED_PROFILE_JSON = stringPreferencesKey("cached_profile_json")
    }

    val preferencesFlow: Flow<AppPreferences> = appContext.dataStore.data.map { prefs ->
        AppPreferences(
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] }
                ?: ThemeMode.DARK,
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.55f,
            sfxEnabled = prefs[Keys.SFX_ENABLED] ?: true,
            sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.8f,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            highContrastMode = prefs[Keys.HIGH_CONTRAST] ?: false,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            dailyReminderHour = prefs[Keys.DAILY_REMINDER_HOUR] ?: 19,
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            tutorialCompleted = prefs[Keys.TUTORIAL_COMPLETED] ?: false,
            localBestLevel = prefs[Keys.LOCAL_BEST_LEVEL] ?: 1
        )
    }

    val cachedProfileFlow: Flow<UserProfile?> = appContext.dataStore.data.map { prefs ->
        val json = prefs[Keys.CACHED_PROFILE_JSON] ?: return@map null
        decodeProfileJson(json)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.MUSIC_ENABLED] = enabled }
    }

    suspend fun setMusicVolume(volume: Float) {
        appContext.dataStore.edit { it[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setSfxEnabled(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.SFX_ENABLED] = enabled }
    }

    suspend fun setSfxVolume(volume: Float) {
        appContext.dataStore.edit { it[Keys.SFX_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setHighContrastMode(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.HIGH_CONTRAST] = enabled }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setDailyReminderHour(hour: Int) {
        appContext.dataStore.edit { it[Keys.DAILY_REMINDER_HOUR] = hour.coerceIn(0, 23) }
    }

    suspend fun setLanguageCode(code: String) {
        appContext.dataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun setTutorialCompleted(done: Boolean) {
        appContext.dataStore.edit { it[Keys.TUTORIAL_COMPLETED] = done }
    }

    suspend fun cacheUserProfile(profile: UserProfile) {
        val json = JSONObject().apply {
            put("userId", profile.userId)
            put("displayName", profile.displayName)
            put("avatarId", profile.avatarId)
            put("titleBadge", profile.titleBadge)
            put("currentLevel", profile.currentLevel)
            put("highestLevel", profile.highestLevel)
            put("totalScore", profile.totalScore)
            put("coins", profile.coins)
            put("gems", profile.gems)
            put("loginStreak", profile.loginStreak)
            put("lastDailyClaimDay", profile.lastDailyClaimDay)
            put("equippedArrowSkin", profile.equippedArrowSkin)
            put("equippedBoardTheme", profile.equippedBoardTheme)
            put("ownedSkins", JSONArray(profile.ownedSkins))
            put("totalMoves", profile.totalMoves)
            put("totalSolves", profile.totalSolves)
            put("perfectSolves", profile.perfectSolves)
            put("totalSolveTimeSec", profile.totalSolveTimeSec)
            put("bestCombo", profile.bestCombo)
            put("referralCode", profile.referralCode)
            put("referralsCount", profile.referralsCount)
            put("seasonalPoints", profile.seasonalPoints)
            put("claimedSeasonTiers", JSONArray(profile.claimedSeasonTiers))
            put("integrityDigest", profile.integrityDigest)
        }.toString()

        appContext.dataStore.edit {
            it[Keys.CACHED_PROFILE_JSON] = json
            it[Keys.LOCAL_BEST_LEVEL] = profile.highestLevel
        }
    }

    private fun decodeProfileJson(raw: String): UserProfile? = try {
        val obj = JSONObject(raw)
        val skinsArr = obj.optJSONArray("ownedSkins")
        val ownedSkins = buildList {
            if (skinsArr != null) {
                for (i in 0 until skinsArr.length()) add(skinsArr.getString(i))
            }
        }.ifEmpty { listOf("neon_cyan", "obsidian_grid") }
        val tiersArr = obj.optJSONArray("claimedSeasonTiers")
        val claimedTiers = buildList {
            if (tiersArr != null) {
                for (i in 0 until tiersArr.length()) add(tiersArr.getInt(i))
            }
        }
        UserProfile(
            userId = obj.optString("userId", ""),
            displayName = obj.optString("displayName", "VectorPlayer"),
            avatarId = obj.optString("avatarId", "cyber_fox"),
            titleBadge = obj.optString("titleBadge", "Vector Initiate"),
            currentLevel = obj.optInt("currentLevel", 1),
            highestLevel = obj.optInt("highestLevel", 1),
            totalScore = obj.optInt("totalScore", 0),
            coins = obj.optInt("coins", 250),
            gems = obj.optInt("gems", 25),
            loginStreak = obj.optInt("loginStreak", 1),
            lastDailyClaimDay = obj.optInt("lastDailyClaimDay", 0),
            equippedArrowSkin = obj.optString("equippedArrowSkin", "neon_cyan"),
            equippedBoardTheme = obj.optString("equippedBoardTheme", "obsidian_grid"),
            ownedSkins = ownedSkins,
            totalMoves = obj.optInt("totalMoves", 0),
            totalSolves = obj.optInt("totalSolves", 0),
            perfectSolves = obj.optInt("perfectSolves", 0),
            totalSolveTimeSec = obj.optInt("totalSolveTimeSec", 0),
            bestCombo = obj.optInt("bestCombo", 0),
            referralCode = obj.optString("referralCode", "AD-0000"),
            referralsCount = obj.optInt("referralsCount", 0),
            seasonalPoints = obj.optInt("seasonalPoints", 0),
            claimedSeasonTiers = claimedTiers,
            integrityDigest = obj.optString("integrityDigest", "")
        )
    } catch (_: Exception) {
        null
    }
}

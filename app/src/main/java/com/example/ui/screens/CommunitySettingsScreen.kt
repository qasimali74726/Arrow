package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppLanguage
import com.example.data.local.AppPreferences
import com.example.data.local.AppStrings
import com.example.data.model.CommunityPost
import com.example.data.model.FeedbackReport
import com.example.data.model.UserProfile
import com.example.data.notifications.NotificationHelper
import com.example.ui.components.AvatarBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunitySettingsScreen(
    profile: UserProfile,
    strings: AppStrings,
    preferences: AppPreferences,
    postsState: UiState<List<CommunityPost>>,
    feedbackReports: List<FeedbackReport>,
    onCreatePost: (String, String, String) -> Unit,
    onToggleLike: (CommunityPost) -> Unit,
    onSubmitFeedback: (String, String, String) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetMusicEnabled: (Boolean) -> Unit,
    onSetMusicVolume: (Float) -> Unit,
    onSetSfxEnabled: (Boolean) -> Unit,
    onSetSfxVolume: (Float) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetHighContrast: (Boolean) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onSetLanguage: (String) -> Unit,
    onLaunchTutorial: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Forum", "Settings", "Feedback")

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
                        modifier = Modifier.testTag("hub_tab_$idx")
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            when (selectedTab) {
                0 -> CommunityForumSection(profile, strings, postsState, onCreatePost, onToggleLike)
                1 -> SettingsSection(
                    strings = strings,
                    preferences = preferences,
                    onSetThemeMode = onSetThemeMode,
                    onSetMusicEnabled = onSetMusicEnabled,
                    onSetMusicVolume = onSetMusicVolume,
                    onSetSfxEnabled = onSetSfxEnabled,
                    onSetSfxVolume = onSetSfxVolume,
                    onSetHapticsEnabled = onSetHapticsEnabled,
                    onSetHighContrast = onSetHighContrast,
                    onSetReducedMotion = onSetReducedMotion,
                    onSetNotificationsEnabled = onSetNotificationsEnabled,
                    onSetLanguage = onSetLanguage,
                    onLaunchTutorial = onLaunchTutorial,
                    onShowMessage = onShowMessage
                )
                2 -> FeedbackSection(strings, feedbackReports, onSubmitFeedback)
            }
        }
    }
}

@Composable
private fun CommunityForumSection(
    profile: UserProfile,
    strings: AppStrings,
    state: UiState<List<CommunityPost>>,
    onCreatePost: (String, String, String) -> Unit,
    onToggleLike: (CommunityPost) -> Unit
) {
    var showNewPostDialog by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("All") }
    val categories = listOf("All", "Strategy", "Level Help", "Showcase", "Guild Recruitment")

    when (state) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> EmptyStateCard(Icons.Filled.Forum, "Forum Offline", state.message)
        is UiState.Success -> {
            val filtered = if (selectedCategory == "All") state.data
            else state.data.filter { it.category == selectedCategory }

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
                        Text(strings.communityTitle, style = MaterialTheme.typography.titleLarge)
                        Button(
                            onClick = { showNewPostDialog = true },
                            modifier = Modifier.testTag("new_forum_post_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Post")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categories) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Forum,
                            title = "No Discussions Yet",
                            subtitle = "Start a strategy thread or share your best puzzle clear!"
                        )
                    }
                } else {
                    items(filtered) { post ->
                        val liked = profile.userId in post.likedBy
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AvatarBadge(avatarId = post.authorAvatar, size = 32.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(post.authorName, style = MaterialTheme.typography.labelLarge)
                                        Text(post.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = { onToggleLike(post) },
                                        modifier = Modifier.testTag("like_post_${post.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                            contentDescription = "Like post",
                                            tint = if (liked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text("${post.likesCount}", style = MaterialTheme.typography.labelLarge)
                                }
                                Text(post.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(post.body, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewPostDialog) {
        var category by remember { mutableStateOf("Strategy") }
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewPostDialog = false },
            title = { Text("New Forum Post") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Strategy", "Level Help", "Showcase", "Guild Recruitment")) { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(80) },
                        label = { Text("Title (3-80 chars)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it.take(600) },
                        label = { Text("Discussion (3-600 chars)") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreatePost(category, title, body)
                    showNewPostDialog = false
                }) { Text("Publish") }
            },
            dismissButton = {
                TextButton(onClick = { showNewPostDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    strings: AppStrings,
    preferences: AppPreferences,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetMusicEnabled: (Boolean) -> Unit,
    onSetMusicVolume: (Float) -> Unit,
    onSetSfxEnabled: (Boolean) -> Unit,
    onSetSfxVolume: (Float) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetHighContrast: (Boolean) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onSetLanguage: (String) -> Unit,
    onLaunchTutorial: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onSetNotificationsEnabled(true)
            NotificationHelper.scheduleDailyReminder(context, preferences.dailyReminderHour)
            onShowMessage("Daily challenge notifications enabled!")
        } else {
            onSetNotificationsEnabled(false)
            onShowMessage("Notification permission denied.")
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(strings.settingsTitle, style = MaterialTheme.typography.titleLarge)
        }

        // Theme & Accessibility
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Appearance & Accessibility", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                    ToggleRow("High-Contrast Colorblind Mode", preferences.highContrastMode, onSetHighContrast)
                    ToggleRow("Reduced Motion", preferences.reducedMotion, onSetReducedMotion)
                    ToggleRow("Tactile Haptics", preferences.hapticsEnabled, onSetHapticsEnabled)
                }
            }
        }

        // Audio
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Audio & Background Music", style = MaterialTheme.typography.titleMedium)
                    ToggleRow("Ambient Synth Music", preferences.musicEnabled, onSetMusicEnabled)
                    if (preferences.musicEnabled) {
                        Slider(
                            value = preferences.musicVolume,
                            onValueChange = onSetMusicVolume
                        )
                    }
                    ToggleRow("Sound Effects (SFX)", preferences.sfxEnabled, onSetSfxEnabled)
                    if (preferences.sfxEnabled) {
                        Slider(
                            value = preferences.sfxVolume,
                            onValueChange = onSetSfxVolume
                        )
                    }
                }
            }
        }

        // Localization
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Language / زبان", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AppLanguage.entries) { lang ->
                            FilterChip(
                                selected = preferences.languageCode == lang.code,
                                onClick = { onSetLanguage(lang.code) },
                                label = { Text(lang.label) },
                                modifier = Modifier.testTag("lang_${lang.code}")
                            )
                        }
                    }
                }
            }
        }

        // Notifications & Tutorial
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Reminders & Onboarding", style = MaterialTheme.typography.titleMedium)
                    ToggleRow("Daily Streak & Challenge Reminders", preferences.notificationsEnabled) { enable ->
                        if (enable) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !NotificationHelper.hasNotificationPermission(context)
                            ) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSetNotificationsEnabled(true)
                                NotificationHelper.scheduleDailyReminder(context, preferences.dailyReminderHour)
                                onShowMessage("Daily challenge reminder scheduled!")
                            }
                        } else {
                            onSetNotificationsEnabled(false)
                            NotificationHelper.cancelDailyReminder(context)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (NotificationHelper.hasNotificationPermission(context)) {
                                    NotificationHelper.showChallengeNotification(
                                        context,
                                        "Arrow Drift Challenge Live!",
                                        "Aurora Frost bonus XP active now — clear 3 levels today!"
                                    )
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Test Alert", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onLaunchTutorial,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tutorial", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun FeedbackSection(
    strings: AppStrings,
    reports: List<FeedbackReport>,
    onSubmitFeedback: (String, String, String) -> Unit
) {
    var category by remember { mutableStateOf("Bug Report") }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.feedbackTitle, style = MaterialTheme.typography.titleLarge)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Bug Report", "Balance", "Feature Idea", "Anti-Cheat")) { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it.take(80) },
                        label = { Text("Subject (3-80 chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("feedback_subject_input")
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(800) },
                        label = { Text("Describe issue or suggestion (5-800 chars)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("feedback_body_input")
                    )
                    Button(
                        onClick = {
                            onSubmitFeedback(category, subject, description)
                            subject = ""
                            description = ""
                        },
                        enabled = subject.trim().length >= 3 && description.trim().length >= 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("submit_feedback_button")
                    ) {
                        Text("Submit Report")
                    }
                }
            }
        }

        if (reports.isNotEmpty()) {
            item { Text("Your Submitted Reports", style = MaterialTheme.typography.titleMedium) }
            items(reports) { rep ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rep.subject, style = MaterialTheme.typography.titleMedium)
                            Text("${rep.category} • ${rep.deviceModel}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(rep.status, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

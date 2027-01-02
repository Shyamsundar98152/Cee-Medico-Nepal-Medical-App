package com.example.feature.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.datastore.AccentPreset
import com.example.core.datastore.ThemeMode
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.ModuleSelectorChips
import androidx.compose.material.icons.rounded.SystemUpdate
import com.example.BuildConfig
import com.example.domain.model.AppUpdateConfig
import com.example.domain.model.ExamModule
import com.example.feature.session.SessionState

data class MoreMenuItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
fun MoreHubScreen(
    session: SessionState,
    onOpenDailyPyq: () -> Unit,
    onOpenPyqBank: () -> Unit,
    onOpenMistakes: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSubscription: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val items = listOf(
        MoreMenuItem("Daily PYQ", "Today's NST challenge & rules", Icons.Rounded.AutoAwesome, onOpenDailyPyq),
        MoreMenuItem("PYQ Bank", "Year-wise & subject-wise previous questions", Icons.Rounded.HistoryEdu, onOpenPyqBank),
        MoreMenuItem("Wrong Questions", "${session.stats.wrongQuestionsCount} items awaiting revision", Icons.Rounded.ErrorOutline, onOpenMistakes),
        MoreMenuItem("Bookmarks & Notes", "${session.stats.bookmarkedCount} saved items", Icons.Rounded.Bookmark, onOpenBookmarks),
        MoreMenuItem("Performance Analytics", "Charts, subject accuracy & streak", Icons.Rounded.AutoGraph, onOpenAnalytics),
        MoreMenuItem("Leaderboard", "Daily, weekly & mock rankings", Icons.Rounded.Leaderboard, onOpenLeaderboard),
        MoreMenuItem("Exam Schedule", "Upcoming weekly mocks in NST", Icons.Rounded.CalendarMonth, onOpenSchedule),
        MoreMenuItem("Exam History", "${session.stats.totalExamsAttempted} completed attempts", Icons.Rounded.History, onOpenHistory),
        MoreMenuItem("Subscription & Plans", "Plans starting NPR 199 • WhatsApp & eSewa", Icons.Rounded.WorkspacePremium, onOpenSubscription),
        MoreMenuItem("Profile", session.profile.email.ifBlank { "Student account" }, Icons.Rounded.Person, onOpenProfile),
        MoreMenuItem("Settings", "7 Themes, font size, notifications & sync", Icons.Rounded.Settings, onOpenSettings)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("More Tools & Account", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "CEE Medico Nepal • ${session.selectedModule.displayName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(items, key = { it.title }) { menu ->
            CeeCard(
                onClick = menu.onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("more_item_${menu.title.lowercase().replace(" ", "_")}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = menu.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(menu.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            menu.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    session: SessionState,
    lastSyncedLabel: String,
    onSelectModule: (ExamModule) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentPresetChange: (AccentPreset) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onNotificationPrefChange: (Boolean?, Boolean?, Boolean?, Boolean?) -> Unit,
    onAutoSyncChange: (Boolean) -> Unit,
    onStudyPathOverrideChange: (String) -> Unit,
    onSyncNow: () -> Unit,
    onCheckForUpdate: (onResult: (String) -> Unit) -> Unit = {},
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var studyPathInput by remember(session.settings.studyCardsPathOverride) {
        mutableStateOf(session.settings.studyCardsPathOverride)
    }
    var updateCheckMessage by remember { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { _ -> }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Theme & Appearance", style = MaterialTheme.typography.titleMedium)
                        Text("Brightness Mode", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = session.settings.themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                        Text("Color Theme (Website Parity)", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AccentPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = session.settings.accentPreset == preset,
                                    onClick = { onAccentPresetChange(preset) },
                                    label = { Text(preset.label) },
                                    modifier = Modifier.testTag("theme_preset_${preset.name.lowercase()}")
                                )
                            }
                        }
                        Text("Study Reader Font Scale: ${(session.settings.readerFontScale * 100).toInt()}%")
                        Slider(
                            value = session.settings.readerFontScale,
                            onValueChange = onFontScaleChange,
                            valueRange = 0.85f..1.45f
                        )
                    }
                }
            }

            item {
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Active Examination Module", style = MaterialTheme.typography.titleMedium)
                        ModuleSelectorChips(
                            selectedModule = session.selectedModule,
                            onSelectModule = onSelectModule
                        )
                    }
                }
            }

            item {
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Notifications", style = MaterialTheme.typography.titleMedium)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            OutlinedButton(
                                onClick = {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Enable System Notification Permission")
                            }
                        }
                        SettingSwitchRow("Daily PYQ Available", session.settings.notifyDailyPyq) {
                            onNotificationPrefChange(it, null, null, null)
                        }
                        SettingSwitchRow("Upcoming Mock Exams", session.settings.notifyExamSchedule) {
                            onNotificationPrefChange(null, it, null, null)
                        }
                        SettingSwitchRow("Subscription Alerts", session.settings.notifySubscription) {
                            onNotificationPrefChange(null, null, it, null)
                        }
                        SettingSwitchRow("Announcements & Notes", session.settings.notifyAnnouncements) {
                            onNotificationPrefChange(null, null, null, it)
                        }
                    }
                }
            }

            item {
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Offline Sync & Study Cards Path", style = MaterialTheme.typography.titleMedium)
                        Text("Last synced: $lastSyncedLabel", style = MaterialTheme.typography.bodySmall)
                        SettingSwitchRow("Background Auto-Sync", session.settings.autoSyncEnabled, onAutoSyncChange)
                        Button(onClick = onSyncNow, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Sync, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (session.isSyncing) "Syncing..." else "Sync Offline Cache Now")
                        }
                        OutlinedTextField(
                            value = studyPathInput,
                            onValueChange = { studyPathInput = it },
                            label = { Text("Custom Study Cards Firebase Path (optional)") },
                            placeholder = { Text("study_notes") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { onStudyPathOverrideChange(studyPathInput) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Study Cards Path")
                        }
                    }
                }
            }

            item {
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("App Updates", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Installed Version: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!updateCheckMessage.isNullOrBlank()) {
                            Text(
                                text = updateCheckMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(
                            onClick = {
                                updateCheckMessage = "Checking Firebase for latest version..."
                                onCheckForUpdate { msg -> updateCheckMessage = msg }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_check_update_button")
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Check for Updates")
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdateConfig.DEFAULT_DOWNLOAD_URL))
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Download Latest APK")
                        }
                    }
                }
            }

            item {
                CeeCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Legal & Support", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://ceemediconepal.xyz")))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Visit ceemediconepal.xyz (Help & Support)")
                        }
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://ceemediconepal.xyz/privacy-policy")))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Privacy Policy & Terms")
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CeeColors.Error)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out (${session.profile.email})")
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

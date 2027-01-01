package com.example.feature.profile

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.common.NepalTime
import com.example.core.design.AccountStatusBadge
import com.example.core.design.CeeCard
import com.example.core.design.CeeColors
import com.example.core.design.ModuleSelectorChips
import com.example.domain.model.AccountStatus
import com.example.domain.model.ExamModule
import com.example.feature.session.SessionState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    session: SessionState,
    onSelectModule: (ExamModule) -> Unit,
    onUpdatePublicName: (String) -> Unit,
    onRefreshAccess: () -> Unit,
    onDeleteAccount: ((String) -> Unit) -> Unit,
    onClearActionMessage: () -> Unit,
    onOpenSubscription: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    var publicNameInput by remember(session.profile.publicName, session.profile.name) {
        mutableStateOf(session.profile.effectivePublicName())
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(session.actionMessage) {
        val msg = session.actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearActionMessage()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Student Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRefreshAccess, modifier = Modifier.testTag("profile_refresh_btn")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh account status")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CeeCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (session.profile.photoUrl.isNotBlank()) {
                        AsyncImage(
                            model = session.profile.photoUrl,
                            contentDescription = "Profile photo",
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Student avatar",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = session.profile.name.ifBlank { "CEE Medico Aspirant" },
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = session.profile.email.ifBlank { "Signed in via Google" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AccountStatusBadge(status = session.access.status)
                    }
                }
            }

            CeeCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Public Leaderboard Name", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Shown on Daily Ranking and National Leaderboard (2–24 characters). Updates existing leaderboard rows you own.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = publicNameInput,
                        onValueChange = { if (it.length <= 24) publicNameInput = it },
                        label = { Text("Public display name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_public_name_input")
                    )
                    Button(
                        onClick = { onUpdatePublicName(publicNameInput) },
                        enabled = publicNameInput.trim().length in 2..24,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_save_public_name_btn")
                    ) {
                        Text("Save Public Name")
                    }
                }
            }

            CeeCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Selected Examination Course",
                        style = MaterialTheme.typography.titleMedium
                    )
                    ModuleSelectorChips(
                        selectedModule = session.selectedModule,
                        onSelectModule = onSelectModule
                    )
                    Text(
                        text = "${session.selectedModule.displayName}: ${session.selectedModule.subtitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            CeeCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Account & Subscription", style = MaterialTheme.typography.titleMedium)
                    ProfileDetailRow("Account Status", session.access.status.label)
                    ProfileDetailRow(
                        "Plan",
                        session.profile.subscriptionPlan.ifBlank {
                            if (session.access.status == AccountStatus.DEMO) "1-Day Free Demo" else "Standard"
                        }
                    )
                    ProfileDetailRow(
                        "Valid Until",
                        if (session.access.expiresAtMillis > 0L) {
                            NepalTime.formatDateTime(session.access.expiresAtMillis)
                        } else {
                            "—"
                        }
                    )
                    ProfileDetailRow("Detail", session.access.statusBannerMessage)

                    if (session.access.status != AccountStatus.PREMIUM) {
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onOpenSubscription,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_subscription_btn")
                        ) {
                            Icon(Icons.Rounded.WorkspacePremium, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (session.access.status == AccountStatus.PENDING) {
                                    "View Subscription Status"
                                } else {
                                    "Upgrade / Activate via WhatsApp"
                                }
                            )
                        }
                    }
                }
            }

            CeeCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Study Statistics (${session.selectedModule.shortName})", style = MaterialTheme.typography.titleMedium)
                    ProfileDetailRow("Exams Completed", "${session.stats.totalExamsAttempted}")
                    ProfileDetailRow("MCQs Attempted", "${session.stats.totalMcqsAttempted}")
                    ProfileDetailRow("Overall Accuracy", "${session.stats.overallAccuracy.toInt()}%")
                    ProfileDetailRow("Study Streak", "${session.stats.currentStreakDays} day(s)")
                    ProfileDetailRow("Bookmarks", "${session.stats.bookmarkedCount}")
                    ProfileDetailRow("Wrong Notebook", "${session.stats.wrongQuestionsCount}")
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_signout_btn"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_delete_account_btn"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CeeColors.Error)
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Delete Account & Data", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account & Data") },
            text = {
                Text("Delete your account data (bookmarks, personal notes, exam history, selected course, study progress, and leaderboard entries)? This cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount { _ -> }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ProfileDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
